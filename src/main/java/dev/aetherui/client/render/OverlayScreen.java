package dev.aetherui.client.render;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import static com.mojang.blaze3d.platform.InputConstants.*;

/** Non-pausing UI. Override paint for a single layer, or compose for independent layers and streams. */
public abstract class OverlayScreen extends ScreenBridge {
    protected final UiControls controls = new UiControls();
    protected final UiWindow window;
    protected final UiScene scene = new UiScene();
    protected final int designWidth, designHeight;
    private final UiScene.Part content;
    private final java.util.List<CachedButton> widgets = new java.util.ArrayList<>();
    private record CachedButton(UiControls.Button button, UiScene.Part part) {}
    private final Screen parent;
    private long revision;
    private int titleHeight, gripSize;
    private boolean interactable = true;

    protected OverlayScreen(Component title, int width, int height, Screen parent) {
        this(title, width, height, parent, new UiWindow(width, height));
    }

    protected OverlayScreen(Component title, int width, int height, Screen parent, UiWindow state) {
        super(title);
        this.parent = parent;
        designWidth = width;
        designHeight = height;
        window = state;
        content = scene.part(0, 0, width, height, this::paint);
    }

    /** Reserve a header for dragging and a bottom-right grip for resizing. Buttons have priority. */
    protected final void movable(int header, int grip) {
        titleHeight = header;
        gripSize = grip;
    }

    /** A separately cached button drawn above compose(). Only the affected button repaints on hover. */
    protected final UiControls.Button button(int x, int y, int w, int h, String text,
                                              boolean primary, Runnable action) {
        var button = controls.button(new UiCanvas.Box(x, y, w, h), action);
        var part = scene.part(x - 1, y - 1, w + 2, h + 2, c -> controls.paint(c, button, text, primary));
        widgets.add(new CachedButton(button, part));
        return button;
    }

    protected void paint(UiCanvas canvas) {}
    protected final void invalidate() { revision++; }
    protected long modelRevision() { return 0; }
    protected void compose(GuiGraphicsExtractor gui) {
        content.draw(gui, revision + modelRevision() + (widgets.size() < controls.size() ? controls.revision() : 0));
    }

    public final UiLayer.Stats stats() { return scene.stats(); }
    protected int dimColor() { return 0x74060714; }
    protected final int scale() { return Math.max(1, minecraft.getWindow().getGuiScale()); }
    public final UiLayer.Frame frame() { return window.layout(width, height, scale()); }
    protected final double localX(double x) { return frame().localX(x, window.logicalWidth()); }
    protected final double localY(double y) { return frame().localY(y, designHeight); }

    private UiWindow.Gesture gestureAt(double x, double y) {
        if (x < 0 || y < 0 || x >= window.logicalWidth() || y >= designHeight || controls.contains(x, y))
            return UiWindow.Gesture.NONE;
        if (x >= window.logicalWidth() - gripSize && y >= designHeight - gripSize) return UiWindow.Gesture.RESIZE;
        return y < titleHeight ? UiWindow.Gesture.MOVE : UiWindow.Gesture.NONE;
    }

    @Override protected void drawContent(GuiGraphicsExtractor gui) {
        var area = frame();
        var host = minecraft.getWindow();
        double x = area.localX(minecraft.mouseHandler.getScaledXPos(host), window.logicalWidth());
        double y = area.localY(minecraft.mouseHandler.getScaledYPos(host), designHeight);
        if (!minecraft.isWindowActive() && interactable) {
            controls.clear();
            window.end();
        }
        interactable = minecraft.isWindowActive();
        if (window.gesture() == UiWindow.Gesture.NONE && interactable) controls.hover(x, y);
        if (window.gesture() != UiWindow.Gesture.NONE || gestureAt(x, y) != UiWindow.Gesture.NONE)
            gui.requestCursor(CursorTypes.RESIZE_ALL);
        else if (controls.pointing()) gui.requestCursor(CursorTypes.POINTING_HAND);

        if (window.gesture() != UiWindow.Gesture.RESIZE) scene.density((double) area.w() * scale() / designWidth);
        gui.pose().pushMatrix();
        try {
            gui.pose().translate(area.x(), area.y()).scale((float) area.w() / window.logicalWidth(),
                                                         (float) area.h() / designHeight);
            compose(gui);
            for (var widget : widgets)
                widget.part.draw(gui, controls.styleVersion() * 8 + controls.state(widget.button));
        } finally {
            gui.pose().popMatrix();
        }
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
        double x = localX(event.x()), y = localY(event.y());
        var kind = gestureAt(x, y);
        if (kind != UiWindow.Gesture.NONE) {
            if (doubleClick && kind == UiWindow.Gesture.MOVE) window.reset();
            else window.begin(kind, event.x(), event.y());
            return true;
        }
        controls.press(x, y);
        return controls.pointing() || super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() == MOUSE_BUTTON_LEFT && window.gesture() != UiWindow.Gesture.NONE) {
            window.drag(event.x(), event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() != MOUSE_BUTTON_LEFT) return super.mouseReleased(event);
        if (window.gesture() != UiWindow.Gesture.NONE) {
            window.drag(event.x(), event.y());
            window.end();
            return true;
        }
        return controls.release(localX(event.x()), localY(event.y())) || super.mouseReleased(event);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (titleHeight > 0 && event.key() == KEY_HOME) { window.reset(); return true; }
        if (gripSize > 0 && (event.key() == KEY_EQUALS || event.key() == KEY_MINUS)) {
            window.scaleBy(event.key() == KEY_EQUALS ? 1.1 : 1 / 1.1);
            return true;
        }
        if (event.key() == KEY_TAB) {
            controls.focusNext(event.hasShiftDown());
            return true;
        }
        if (event.key() == KEY_RETURN && controls.activate()) return true;
        return super.keyPressed(event);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }

    @Override public void removed() {
        window.end();
        controls.clear();
        scene.close();
        super.removed();
    }
}
