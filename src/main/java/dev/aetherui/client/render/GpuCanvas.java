package dev.aetherui.client.render;

import java.util.*;
import java.util.function.Consumer;

/** A retained mesh of SDF primitives. Straight-alpha ARGB, positions in logical pixels. */
public final class GpuCanvas {
    static final Object BACKDROP = new Object();
    private static final GlyphAtlas FONT = GlyphAtlas.INSTANCE;
    final List<Quad> commands;
    private float l, t, r, b;
    private final float density;
    private boolean sealed;
    private Mask mask;
    record Mask(float x,float y,float w,float h,float radius,UiImage image) {}
    /** One shaped mask at a time. Rectangular clips still nest freely. */
    public void roundedClip(float x,float y,float w,float h,float radius,Consumer<GpuCanvas> painter) {
        masked(new Mask(x,y,w,h,Math.clamp(radius,0,Math.max(0,Math.min(w,h)/2)),null),painter);
    }
    /** The alpha channel of an image defines the visible area. */
    public void mask(UiImage alpha,float x,float y,float w,float h,Consumer<GpuCanvas> painter) {
        masked(new Mask(x,y,w,h,-1,Objects.requireNonNull(alpha)),painter);
    }
    private void masked(Mask next,Consumer<GpuCanvas> painter) {
        writable();
        if(mask!=null)throw new IllegalStateException("Nested shaped masks are not supported");
        mask=next;
        try { clip(next.x,next.y,next.w,next.h,painter); } finally { mask=null; }
    }
    /** Transform only the commands emitted by painter, preserving the original region caches. */
    public void layer(float dx,float dy,float opacity,Consumer<GpuCanvas> painter) {
        writable();
        if(opacity<=0)return;
        int first=count();
        painter.accept(this);
        if(dx==0 && dy==0 && opacity>=1)return;
        for(int i=first;i<count();i++) {
            Quad q=commands.get(i);
            var m=q.mask;
            if(m!=null)m=new Mask(m.x+dx,m.y+dy,m.w,m.h,m.radius,m.image);
            commands.set(i,new Quad(q.x+dx,q.y+dy,q.right+dx,q.bottom+dy,q.u,q.v,q.u2,q.v2,
                q.topColor,q.bottomColor,q.tag,q.page,m,q.opacity*Math.min(opacity,1)));
        }
    }
    private int updated, reused;

    GpuCanvas(int w, int h, float density, int capacity) {
        this.density=density;
        r=w; b=h;
        commands=new ArrayList<>(capacity);
    }
    int count() { return commands.size(); }
    int updated() { return updated; }
    int reused() { return reused; }
    void seal() { sealed=true; }
    private void writable() { if(sealed) throw new IllegalStateException("Canvas escaped the draw callback"); }

    /** Retain a disjoint logical paint operation. Geometry is immutable after recording. */
    public static final class Region {
        private GpuCanvas last;
        private long revision;
        public void clear() { last=null; }
    }
    public void region(Region region,long revision,Consumer<GpuCanvas> painter) {
        writable();
        GpuCanvas old=region.last;
        if(old==null || region.revision!=revision || old.density!=density || old.l!=l || old.t!=t || old.r!=r || old.b!=b || !Objects.equals(old.mask,mask)) {
            var sub=new GpuCanvas(1,1,density,old==null?16:old.count()+4);
            sub.l=l; sub.t=t; sub.r=r; sub.b=b;sub.mask=mask;
            painter.accept(sub);
            sub.seal();
            region.last=sub;
            region.revision=revision;
            updated++;
        } else reused++;
        for(var q:region.last.commands) commands.add(q);
    }

    public static int mix(int a, int b, float amount) {
        float f = Math.clamp(amount, 0, 1);
        int out = 0;
        for (int shift=0;shift<32;shift+=8) {
            int av=(a>>>shift)&255, bv=(b>>>shift)&255;
            out |= Math.round(av+(bv-av)*f)<<shift;
        }
        return out;
    }
    public void clip(float x,float y,float w,float h,Consumer<GpuCanvas> painter) {
        float x0=l, x1=r, y0=t, y1=b;
        l=Math.max(l,x); t=Math.max(t,y); r=Math.min(r,x+w); b=Math.min(b,y+h);
        try { if(l<r && t<b) painter.accept(this); }
        finally { l=x0; t=y0; r=x1; b=y1; }
    }

    record Quad(float x,float y,float right,float bottom,float u,float v,float u2,float v2,
                int topColor,int bottomColor,int tag,Object page,Mask mask,float opacity) {}
    private static int packed(float size,float position) {
        return (Math.clamp(Math.round(size*2),1,4095)<<12) | Math.clamp(Math.round(position*4095),0,4095);
    }
    private void emit(int kind,float x,float y,float w,float h,float radius,float param,int from,int to,
                      Object page,float u,float v,float u2,float v2) {
        writable();
        float x0=Math.max(x,l), x1=Math.min(x+w,r), y0=Math.max(y,t), y1=Math.min(y+h,b);
        if(!(x1>x0 && y1>y0) || ((from|to)>>>24)==0 && kind!=8) return;
        float left=(x0-x)/w, right=(x1-x)/w, top=(y0-y)/h, bottom=(y1-y)/h;
        int a=from==to ? from : mix(from,to,kind==10?left:top);
        int z=from==to ? to : mix(from,to,kind==10?right:bottom);
        int tag=(kind<<20) | (Math.clamp(Math.round(radius*4),0,1023)<<10) | Math.clamp(Math.round(param),0,1023);
        if(kind==0 || kind==6) {
            commands.add(new Quad(x0,y0,x1,y1,u+left*(u2-u),v+top*(v2-v),u+right*(u2-u),v+bottom*(v2-v),a,z,tag,page,mask,1));
        } else {
            commands.add(new Quad(x0,y0,x1,y1,packed(w,left),packed(h,top),packed(w,right),packed(h,bottom),a,z,tag,page,mask,1));
        }
    }
    private void shape(int kind,float x,float y,float w,float h,float radius,float param,int from,int to) {
        emit(kind,x,y,w,h,Math.min(radius,Math.min(w,h)*.5f),param,from,to,kind==8?BACKDROP:null,0,0,1,1);
    }
    public void rect(float x,float y,float w,float h,float radius,int argb) {
        gradient(x,y,w,h,radius,argb,argb);
    }
    public void gradient(float x,float y,float w,float h,float radius,int from,int to) {
        shape(1,x,y,w,h,radius,0,from,to);
    }
    public void horizontal(float x,float y,float w,float h,float radius,int left,int right) {
        shape(10,x,y,w,h,radius,0,left,right);
    }
    /** Fill below a line in a chart strip. Endpoints are fractions from the top of the plot. */
    public void area(float x,float y,float w,float h,float left,float right,int from,int to) {
        emit(12,x,y,w,h,left*255.75f,right*1023f,from,to,null,0,0,1,1);
    }
    public void outline(float x,float y,float w,float h,float radius,float thickness,int color) {
        if(thickness>0) shape(2,x,y,w,h,radius,thickness*8,color,color);
    }
    public void circle(float cx,float cy,float radius,int color) {
        rect(cx-radius,cy-radius,2*radius,2*radius,radius,color);
    }
    public void shadow(float x,float y,float w,float h,float radius,float dx,float dy,float blur,float spread,int color) {
        float softness=Math.clamp(blur,.25f,128), pad=2*softness+spread;
        if(w+2*spread<=0 || h+2*spread<=0) return;
        shape(3,x+dx-pad,y+dy-pad,w+2*pad,h+2*pad,Math.min(radius,Math.min(w,h)*.5f)+spread,softness*4,color,color);
    }
    public void glow(float x,float y,float radius,int color) { shape(4,x-radius,y-radius,2*radius,2*radius,0,0,color,color); }
    public void shimmer(float x,float y,float w,float h,float radius,int from,int to,float phase) {
        shape(5,x,y,w,h,radius,(phase-(float)Math.floor(phase))*1023,from,to);
    }
    public void image(UiImage image,float x,float y,float w,float h) {
        emit(6,x,y,w,h,0,0,-1,-1,Objects.requireNonNull(image),0,0,1,1);
    }
    public void line(float x,float y,float endX,float endY,float weight,int color) {
        float r=weight/2;
        if(weight>0) shape(7,Math.min(x,endX)-r,Math.min(y,endY)-r,Math.abs(endX-x)+weight,
            Math.abs(endY-y)+weight,r,(endX-x)*(endY-y)<0 ? 1:0,color,color);
    }
    /** Interleaved logical x,y coordinates. Reuses SDF round line caps for the joins. */
    public void polyline(float[] xy,float weight,int color,boolean closed) {
        if(xy.length<4 || (xy.length&1)!=0)throw new IllegalArgumentException("Expected x,y pairs");
        for(int i=2;i<xy.length;i+=2)line(xy[i-2],xy[i-1],xy[i],xy[i+1],weight,color);
        if(closed)line(xy[xy.length-2],xy[xy.length-1],xy[0],xy[1],weight,color);
    }
    public void glass(float x,float y,float w,float h,float radius,float blur,int tint) {
        shape(8,x,y,w,h,radius,Math.clamp(blur,0,64)*4,tint,tint);
        outline(x,y,w,h,radius,1,0x46ffffff);
    }
    public void arc(float cx,float cy,float radius,float width,float fraction,int color) {
        arcSpan(9,cx,cy,radius,width,0,fraction,color);
    }

    /** One rounded ring sector. Absolute start and end in [0,1], clockwise from twelve o'clock. */
    public void sector(float cx,float cy,float radius,float width,double start,double end,int color) {
        arcSpan(11,cx,cy,radius,width,start,end,color);
    }

    private void arcSpan(int kind,float cx,float cy,float radius,float width,double start,double end,int color) {
        writable();
        if(!(radius>0 && width>0 && end>start) || (color>>>24)==0) return;
        // Use the same quantized endpoint for both neighbours. Coordinates stay local to the ring.
        final int turns=131071;
        int a=(int)Math.round(Math.clamp(start,0,1)*turns);
        int z=(int)Math.round(Math.clamp(end,0,1)*turns);
        if(a>=z) return;
        int thickness=Math.max(1,Math.round(Math.min(width/radius,1)*1023));
        int tag=(kind<<20) | (thickness<<10) | ((a&31)<<5) | (z&31);
        float inner=radius*(1-thickness/1023f);
        // Bound just this slice. Extrema occur at the two ends and at cardinal directions.
        float left=Float.POSITIVE_INFINITY,top=left,right=-left,bottom=-left;
        double first=a*4.0/turns,last=z*4.0/turns;
        for(double q=first;;q=Math.min(last,Math.floor(q)+1)) {
            double angle=q*(Math.PI*.5);
            float sx=(float)Math.sin(angle),sy=-(float)Math.cos(angle);
            left=Math.min(left,Math.min(sx*inner,sx*radius));
            right=Math.max(right,Math.max(sx*inner,sx*radius));
            top=Math.min(top,Math.min(sy*inner,sy*radius));
            bottom=Math.max(bottom,Math.max(sy*inner,sy*radius));
            if(q>=last)break;
        }
        float x0=Math.max(l,cx+left-2),x1=Math.min(r,cx+right+2);
        float y0=Math.max(t,cy+top-2),y1=Math.min(b,cy+bottom+2);
        // The angular endpoints occupy 12 high UV bits and 5 tag bits each.
        // Use a fixed padded UV space so that the fragment shader needs no absolute radius.
        float extent=radius*2.08f;
        x0=Math.max(x0,cx-extent*.5f); x1=Math.min(x1,cx+extent*.5f);
        y0=Math.max(y0,cy-extent*.5f); y1=Math.min(y1,cy+extent*.5f);
        if(!(x1>x0 && y1>y0))return;
        commands.add(new Quad(x0,y0,x1,y1,
            arcCoord(a,(x0-cx)/extent),arcCoord(z,(y0-cy)/extent),
            arcCoord(a,(x1-cx)/extent),arcCoord(z,(y1-cy)/extent),color,color,tag,null,mask,1));
    }
    private static int arcCoord(int angle,float offset) {
        return ((angle>>>5)<<12) | Math.clamp(Math.round((offset+.5f)*4095),0,4095);
    }
    public static float measure(String text,float size,boolean bold) {
        return FONT.measure(text,size,bold);
    }
    public void text(String text,float x,float y,float size,boolean bold,int argb) {
        text(FONT,text,x,y,size,bold,argb);
    }
    public void text(GlyphAtlas font,String text,float x,float y,float size,boolean bold,int argb) {
        float baseline=y+size*.355f;
        int face=bold?1:0;
        for(int i=0,prev=-1;i<text.length() && x<r;) {
            int cp=text.codePointAt(i);
            var g=font.at(face,cp);
            x+=font.kern(face,prev,cp)*size;
            if(g.right()>g.left()) emit(0,x+g.left()*size,baseline+g.top()*size,(g.right()-g.left())*size,
                (g.bottom()-g.top())*size,0,0,argb,argb,font,g.u(),g.v(),g.u2(),g.v2());
            x+=g.advance()*size;
            i+=Character.charCount(cp);prev=cp;
        }
    }
    public void center(String text,float x,float y,float size,boolean bold,int argb) {
        text(text,x-measure(text,size,bold)/2,y,size,bold,argb);
    }
}
