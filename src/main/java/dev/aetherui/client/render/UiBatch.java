package dev.aetherui.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.*;
import dev.aetherui.client.mixin.GuiAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import java.util.*;
import java.util.function.Consumer;

/** One retained panel per batch. Submit once per frame on the client thread. */
public final class UiBatch implements AutoCloseable {
    public record Stats(long frames,long rebuilds,long uploads,int quads) {}
    public record Regions(long updated,long reused,long snapshots) {}
    public record GpuStats(long writes,long bytesWritten,long transforms,long bufferBytes,long draws,
                           int groups,long blurPasses,long blurBytes,int textures) {}
    private static final IdentityHashMap<TextureSetup,UiBatch> markers=new IdentityHashMap<>();
    private record Marker(TextureSetup textureSetup,ScreenRectangle bounds) implements BatchPipeline {
        @Override public ScreenRectangle scissorArea() { return bounds; }
        @Override public void buildVertices(VertexConsumer v) {
            for(int i=0;i<4;i++)v.addVertex(0,0,0).setUv(0,0).setColor(0);
        }
    }
    record Run(int first,int end,GlyphAtlas font,UiImage image,UiImage mask) {}
    private int width,height;
    private long key,frames,rebuilds,uploads,updated,reused,snapshots,draws;
    private float density;
    private GpuCanvas mesh;
    private final GpuMesh gpu=new GpuMesh();
    private final Backdrop backdrop=new Backdrop();
    private Backdrop.Quality quality=Backdrop.Quality.KAWASE;
    private final Map<Object,UiTexture> textures=new IdentityHashMap<>();
    private List<Run> runs=List.of();
    private boolean needsGlass;
    private GpuTextureView glass;
    // Unique marker views keep Minecraft from merging separate panel submissions.
    private TextureSetup marker;
    private UiTexture markerPixel;
    private static final SharedResource<UiTexture> inter=
        new SharedResource<>(()->GlyphAtlas.INTER.createTexture(),UiTexture::close);
    public static int interUsers(){return inter.references();}
    public static long interBytes(){
        return inter.references()==0?0:(long)GlyphAtlas.INTER.width*GlyphAtlas.INTER.height*4;
    }

    public UiBatch(int width,int height) { size(width,height); }
    public void size(int w,int h) {
        if(w<1 || h<1) throw new IllegalArgumentException("Invalid panel dimensions");
        if(width!=w || height!=h) { width=w;height=h;mesh=null; }
    }
    public void blurQuality(Backdrop.Quality value) { quality=Objects.requireNonNull(value); }
    public Stats stats() { return new Stats(frames,rebuilds,uploads,mesh==null?0:mesh.count()); }
    public Regions regions() { return new Regions(updated,reused,snapshots); }
    public GpuStats gpuStats() {
        return new GpuStats(gpu.writes,gpu.bytes,gpu.transforms,gpu.capacity(),draws,runs.size(),backdrop.passes(),backdrop.bytes(),textures.size());
    }
    /** Keep draw order. Colours, glyphs, glass and one image/mask pair may share a draw. */
    static List<Run> group(List<GpuCanvas.Quad> quads) {
        var out=new ArrayList<Run>();
        for(int i=0;i<quads.size();) {
            int first=i;
            UiImage image=null,mask=null;
            GlyphAtlas font=null;
            for(;i<quads.size();i++) {
                var q=quads.get(i);
                var next=q.mask()==null?null:q.mask().image();
                if(next!=null && mask!=null && next!=mask)break;
                if(q.page() instanceof GlyphAtlas face) {
                    if(font!=null && face!=font)break;
                    font=face;
                } else if(q.page() instanceof UiImage picture) {
                    if(image!=null && image!=picture)break;
                    image=picture;
                }
                if(next!=null)mask=next;
            }
            out.add(new Run(first,i,font==null?GlyphAtlas.INTER:font,image,mask));
        }
        return out;
    }
    void prepare(float density,long revision,Consumer<GpuCanvas> draw) {
        if(mesh!=null && key==revision && this.density==density) return;
        var next=new GpuCanvas(width,height,density,mesh==null?256:Math.max(64,mesh.count()+32));
        draw.accept(next);
        next.seal();
        runs=group(next.commands);
        needsGlass=false;
        for(var q:next.commands) if(q.page()==GpuCanvas.BACKDROP){needsGlass=true;break;}
        textures.entrySet().removeIf(entry -> {
            Object page=entry.getKey();
            if(page==GlyphAtlas.INTER)return false;
            for(var run:runs)if(run.image==page || run.mask==page || run.font==page)return false;
            entry.getValue().close();return true;
        });
        mesh=next;
        updated+=next.updated();reused+=next.reused();
        key=revision;this.density=density;rebuilds++;
    }
    private GpuTextureView texture(Object page) {
        if(page==null)page=GlyphAtlas.INTER;
        return textures.computeIfAbsent(page,k->{
            if(k==GlyphAtlas.INTER){
                if(inter.references()==0)uploads++;
                return inter.acquire();
            }
            uploads++;
            return k instanceof UiImage image?image.upload():((GlyphAtlas)k).createTexture();
        }).getTextureView();
    }
    public void draw(GuiGraphicsExtractor gui,float density,long revision,Consumer<GpuCanvas> draw) {
        prepare(density,revision,draw);
        if(!needsGlass){backdrop.close();glass=null;}
        if(mesh.count()==0)return;
        var target=Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTexture();
        int w=target.getWidth(0),h=target.getHeight(0);
        if(needsGlass){glass=backdrop.request(quality,w,h);snapshots++;}
        var pose=gui.pose();
        gpu.sync(mesh.commands);
        gpu.transform(pose,w,h);
        if(marker==null){
            if(markerPixel==null)markerPixel=UiTexture.rgba("Aether marker",1,1,new byte[4]);
            marker=TextureSetup.singleTexture(markerPixel.getTextureView(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        }
        for(var run:runs) {texture(run.font);texture(run.image);texture(run.mask);}
        var bounds=new ScreenRectangle(0,0,width,height).transformAxisAligned(pose);
        var state=((GuiAccess)(Object)gui).aether$getGuiRenderState();
        markers.put(marker,this);
        state.addGuiElement(new Marker(marker,bounds));
        frames++;
    }
    /** Called by the GUI hook. Identity comparison prevents interception of unrelated draws. */
    public static boolean renderMarker(TextureSetup setup,RenderPass pass) {
        var batch=markers.remove(setup);
        if(batch==null)return false;
        batch.render(pass);return true;
    }
    public static void endPass(){ markers.clear(); }
    private void render(RenderPass pass) {
        pass.disableScissor();
        BatchPipeline.bind(pass,BatchPipeline.Holder.MESH);
        var sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        pass.setUniform("WorldPage",glass==null?texture(null):glass,sampler);
        for(var run:runs) {
            pass.setUniform("Sampler0",texture(run.font),sampler);
            pass.setUniform("ImagePage",texture(run.image),sampler);
            pass.setUniform("MaskPage",texture(run.mask),sampler);
            gpu.draw(pass,run.first,run.end);
            draws++;
        }
    }
    @Override public void close() {
        if(marker!=null)markers.remove(marker);
        marker=null;glass=null;gpu.close();backdrop.close();
        if(markerPixel!=null){markerPixel.close();markerPixel=null;}
        if(textures.remove(GlyphAtlas.INTER)!=null)inter.release();
        textures.values().forEach(UiTexture::close);
        textures.clear();mesh=null;runs=List.of();
    }
}
