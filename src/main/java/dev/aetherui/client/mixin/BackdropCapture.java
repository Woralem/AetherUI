package dev.aetherui.client.mixin;

import dev.aetherui.client.render.Backdrop;
import dev.aetherui.client.render.UiBatch;
import com.mojang.renderpearl.api.commands.RenderPass;
import org.spongepowered.asm.mixin.injection.Coerce;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderer.class)
abstract class BackdropCapture {
    @Inject(method="draw()V",at=@At("HEAD"))
    private void aether$capture(CallbackInfo info) { Backdrop.capture(); }

    @Inject(method="executeDraw",at=@At("HEAD"),cancellable=true)
    private void aether$instances(@Coerce Object draw,RenderPass pass,CallbackInfo info) {
        if(UiBatch.renderMarker(((DrawAccess)draw).aether$setup(),pass)) info.cancel();
    }

    @Inject(method="draw()V",at=@At("RETURN"))
    private void aether$finish(CallbackInfo info) { UiBatch.endPass(); }
}
