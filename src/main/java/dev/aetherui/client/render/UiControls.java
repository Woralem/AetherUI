package dev.aetherui.client.render;

import java.util.ArrayList;
import java.util.List;

import dev.aetherui.client.render.UiCanvas.Box;

/** Hit testing, press capture, keyboard focus and activation share the same layout. */
public final class UiControls {
    public record Button(Box box, Runnable action) {}
    private final List<Button> buttons = new ArrayList<>();
    private int hovered = -1, focused = -1, pressed = -1;
    private long revision;
    private UiTheme theme = UiTheme.IRIS;
    private long styleVersion;

    public void theme(UiTheme theme) {
        this.theme = java.util.Objects.requireNonNull(theme);
        styleVersion++;
        revision++;
    }
    public long styleVersion() { return styleVersion; }
    public boolean contains(double x, double y) { return hit(x, y) >= 0; }
    /** Stable key for a separately cached button or group of buttons. */
    public int state(Button button) {
        if (button == null) return 0;
        return (at(hovered) == button ? 1 : 0) | (at(focused) == button ? 2 : 0)
            | (down(button) ? 4 : 0);
    }

    public Button button(Box box, Runnable action) {
        Button button = new Button(box, action);
        buttons.add(button);
        return button;
    }

    public boolean hot(Button button) { return button != null && (at(hovered) == button || at(focused) == button); }
    public boolean down(Button button) { return button != null && at(pressed) == button && pressed == hovered; }
    public boolean pointing() { return hovered >= 0; }
    public int size() { return buttons.size(); }
    public long revision() { return revision; }

    private Button at(int index) { return index < 0 ? null : buttons.get(index); }
    private int hit(double x, double y) {
        for (int i = buttons.size() - 1; i >= 0; --i) if (buttons.get(i).box.contains(x, y)) return i;
        return -1;
    }

    public void hover(double x, double y) {
        int now = hit(x, y);
        if (now != hovered) {
            hovered = now;
            revision++;
        }
    }

    public void press(double x, double y) {
        hover(x, y);
        focused = -1;
        pressed = hovered;
        revision++;
    }

    public boolean release(double x, double y) {
        hover(x, y);
        int activate = pressed;
        pressed = -1;
        revision++;
        if (activate >= 0 && activate == hovered) buttons.get(activate).action.run();
        return activate >= 0;
    }

    public void focusNext(boolean backwards) {
        if (buttons.isEmpty()) return;
        focused = focused < 0 ? (backwards ? buttons.size() - 1 : 0) :
            Math.floorMod(focused + (backwards ? -1 : 1), buttons.size());
        revision++;
    }

    public boolean activate() {
        if (focused < 0) return false;
        buttons.get(focused).action.run();
        return true;
    }

    public void clear() { focused = pressed = hovered = -1; revision++; }

    public void paint(UiCanvas canvas, Button button, String label, boolean primary) {
        Box b = button.box;
        boolean hot = hot(button);
        if (primary) {
            canvas.gradient(b, 13, theme.accent(), theme.accentEnd());
            if (hot) canvas.rect(b, 13, down(button) ? 0x33000000 : 0x24ffffff);
        } else {
            canvas.rect(b, 12, hot ? theme.hover() : theme.surface());
            if (down(button)) canvas.rect(b, 12, 0x33000000);
        }
        canvas.stroke(b.inset(.5f).shape(primary ? 13 : 12), 1,
            at(focused) == button ? theme.focus() : hot ? 0x80cfc5ff : primary ? 0x55ffffff : 0x15ffffff);
        if (!label.isEmpty()) canvas.center(label, b.cx(), b.cy(), UiCanvas.Face.BOLD, 16, theme.text());
    }
}
