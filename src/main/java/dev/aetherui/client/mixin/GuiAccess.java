package dev.aetherui.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read access only. Aether submits its own mesh without replacing any game draw calls. */
@Mixin(GuiGraphicsExtractor.class)
public interface GuiAccess {
    @Accessor("guiRenderState") GuiRenderState aether$getGuiRenderState();
}
