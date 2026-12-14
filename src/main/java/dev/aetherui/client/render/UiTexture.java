package dev.aetherui.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;

/** Private texture. No entries in the game's texture registry. */
final class UiTexture implements AutoCloseable {
    private final GpuTexture gpu;
    private final GpuTextureView view;
    private NativeImage pixels;

    UiTexture(String label, int width, int height) {
        var device = RenderSystem.getDevice();
        gpu = device.createTexture(() -> label, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
            GpuFormat.RGBA8_UNORM, width, height, 1, 1);
        try { view = device.createTextureView(gpu); }
        catch (Throwable t) { gpu.close(); throw t; }
        try { pixels = new NativeImage(width, height, false); }
        catch (Throwable t) { view.close(); gpu.close(); throw t; }
    }

    static UiTexture rgba(String name,int w,int h,byte[] data) {
        var t=new UiTexture(name,w,h);
        try {
            t.pixels.getPixelBytes().put(0,data);
            t.upload();
            t.discardPixels();
            return t;
        } catch (Throwable failure) { t.close(); throw failure; }
    }
    NativeImage getPixels() { return pixels; }
    GpuTextureView getTextureView() { return view; }
    void upload() { BatchPipeline.upload(pixels, gpu); }
    void discardPixels() { if (pixels != null) { pixels.close(); pixels = null; } }
    @Override public void close() { discardPixels(); view.close(); gpu.close(); }
}
