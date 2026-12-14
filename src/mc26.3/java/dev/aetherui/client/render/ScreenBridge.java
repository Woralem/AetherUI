package dev.aetherui.client.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Version-specific callbacks are isolated from layout and drawing. */
abstract class ScreenBridge extends Screen {
    protected ScreenBridge(Component title) { super(title); }
    protected abstract int dimColor();
    protected abstract void drawContent(GuiGraphicsExtractor gui);

    @Override public void extractBackground(GuiGraphicsExtractor gui, int mx, int my, float partial) {
        if (minecraft.level == null) extractPanorama(gui, partial);
        gui.fill(0, 0, width, height, dimColor());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor gui, int mx, int my, float partial) {
        drawContent(gui);
        super.extractRenderState(gui, mx, my, partial);
    }
}
