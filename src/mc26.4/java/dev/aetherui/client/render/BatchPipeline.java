package dev.aetherui.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.*;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.*;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import java.util.Optional;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiPipeline;

/** The vanilla state is a position in the GUI queue. Only Aether's own marker is replaced. */
interface BatchPipeline extends GuiElementRenderState {
    @Override default GuiPipeline pipeline() { return GuiPipeline.TEXTURED; }
    static void upload(NativeImage image,GpuTexture target) {
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        image.writeToGpuTexture(encoder,target);
    }
    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath("aether-ui",name); }
    private static RenderPipeline mesh() {
        var format=VertexFormat.builder(1)
            .addAttribute("Box",GpuFormat.RGBA32_FLOAT).addAttribute("Region",GpuFormat.RGBA32_FLOAT)
            .addAttribute("StartColor",GpuFormat.RGBA8_UNORM).addAttribute("EndColor",GpuFormat.RGBA8_UNORM)
            .addAttribute("Tag",GpuFormat.R32_FLOAT).addAttribute("ClipBox",GpuFormat.RGBA32_FLOAT)
            .addAttribute("ClipStyle",GpuFormat.RG32_FLOAT).build();
        var base=GuiPipeline.TEXTURED.pipeline();
        var builder=RenderPipeline.builder().withLocation(id("pipeline/instances"))
            .withVertexShader(id("core/aether")).withFragmentShader(id("core/aether"))
            .withVertexBinding(0,format).withPrimitiveTopology(PrimitiveTopology.TRIANGLE_STRIP)
            .withCull(false).withColorTargetState(base.getColorTargetStates().getFirst());
        for(var group:base.getBindGroupLayouts()) builder.withBindGroupLayout(group);
        builder.withBindGroupLayout(BindGroupLayout.builder()
            .withUniform("AetherView",UniformType.UNIFORM_BUFFER)
            .withUniform("ImagePage",UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("MaskPage",UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("WorldPage",UniformType.COMBINED_IMAGE_SAMPLER).build());
        if(base.getDepthStencilState()!=null) builder.withDepthStencilState(base.getDepthStencilState());
        return builder.build();
    }
    private static RenderPipeline blur(boolean up) {
        return RenderPipeline.builder().withLocation(id(up?"pipeline/up":"pipeline/down"))
            .withVertexShader(id("core/fullscreen")).withFragmentShader(id(up?"core/up":"core/down"))
            .withBindGroupLayout(BindGroupLayout.builder()
                .withUniform("Source",UniformType.COMBINED_IMAGE_SAMPLER).build())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withCull(false)
            .withColorTargetState(ColorTargetState.DEFAULT).build();
    }
    final class Holder {
        static final RenderPipeline MESH=mesh(),DOWN=blur(false),UP=blur(true);
        static final RenderPassLayout LAYOUT=RenderPassLayout.simple("Aether blur",GpuFormat.RGBA8_UNORM);
    }
    static void bind(RenderPass pass,RenderPipeline pipeline) {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline,pass.activeSubpass()));
    }
    static void filter(CommandEncoder encoder,GpuTextureView input,GpuTextureView output,boolean up) {
        try(var pass=encoder.createRenderPass(()->"Aether backdrop",Holder.LAYOUT,output,Optional.empty())) {
            bind(pass,up?Holder.UP:Holder.DOWN);
            pass.setUniform("Source",input,RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3,1,0,0);
        }
    }
}
