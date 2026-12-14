package dev.aetherui.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.*;
import net.minecraft.client.Minecraft;
import java.util.*;

/** Sample the scene before the GUI pass. The final upsample is fused with the glass shader. */
public final class Backdrop implements AutoCloseable {
    public enum Quality { FAST, KAWASE }
    private static final Set<Backdrop> pending=new LinkedHashSet<>();
    private GpuTextureView half,quarter;
    private int width,height;
    private long passes;

    static int half(int x) { return Math.max(1,(x+1)/2); }
    private static GpuTextureView target(int w,int h) {
        var device=RenderSystem.getDevice();
        var texture=device.createTexture("Aether blur",GpuTexture.USAGE_RENDER_ATTACHMENT|GpuTexture.USAGE_TEXTURE_BINDING,
            GpuFormat.RGBA8_UNORM,w,h,1,1);
        try { return device.createTextureView(texture); }
        catch(Throwable t) { texture.close();throw t; }
    }
    GpuTextureView request(Quality quality,int w,int h) {
        if(width!=w || height!=h || half==null || (quarter!=null)!=(quality==Quality.KAWASE)) {
            close();
            width=w;height=h;
            half=target(half(w),half(h));
            if(quality==Quality.KAWASE) quarter=target(half(half(w)),half(half(h)));
        }
        pending.add(this);
        return half;
    }
    public static void capture() {
        if(pending.isEmpty())return;
        var source=Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView();
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        try {
            for(var request:pending) {
                BatchPipeline.filter(encoder,source,request.half,false);
                request.passes++;
                if(request.quarter!=null) {
                    BatchPipeline.filter(encoder,request.half,request.quarter,false);
                    BatchPipeline.filter(encoder,request.quarter,request.half,true);
                    request.passes+=2;
                }
            }
        } finally { pending.clear(); }
    }
    private static long bytes(GpuTextureView v) { return v==null?0:4L*v.getWidth(0)*v.getHeight(0); }
    long bytes() { return bytes(half)+bytes(quarter); }
    long passes() { return passes; }
    private static void release(GpuTextureView v) {
        if(v!=null){var texture=v.texture();v.close();texture.close();}
    }
    @Override public void close() {
        pending.remove(this);
        release(quarter);release(half);half=quarter=null;
    }
}
