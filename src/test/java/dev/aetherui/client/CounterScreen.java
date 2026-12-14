package dev.aetherui.client;

import dev.aetherui.client.render.OverlayScreen;
import dev.aetherui.client.render.UiCanvas;
import dev.aetherui.client.render.UiTheme;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A standalone example. Copy into your own client sources and change the package. */
public final class CounterScreen extends OverlayScreen {
    private int clicks;

    public CounterScreen(Screen parent) {
        super(Component.literal("Счётчик"), 400, 200, parent);
        movable(90, 25);
        controls.theme(UiTheme.OCEAN);
        button(60, 108, 280, 54, "Добавить", true, () -> {
            clicks++;
            invalidate();
        });
    }

    @Override protected void paint(UiCanvas canvas) {
        var panel = new UiCanvas.Box(4, 4, 392, 192);
        canvas.gradient(panel, 26, 0xff292441, 0xff151524);
        canvas.center("Нажатий  " + clicks, panel.cx(), 60, UiCanvas.Face.BOLD, 26, 0xffffffff);
    }
}
