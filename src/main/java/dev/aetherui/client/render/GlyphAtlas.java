package dev.aetherui.client.render;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.InflaterInputStream;

/** Immutable MSDF or MTSDF data. CSV coordinates use top origin, distances use an 8 px range. */
public final class GlyphAtlas {
    record Glyph(float advance,float left,float top,float right,float bottom,float u,float v,float u2,float v2) {}
    public static final GlyphAtlas INTER = new GlyphAtlas();
    static final GlyphAtlas INSTANCE = INTER;
    private static final class Face {
        final Glyph[] bmp=new Glyph[65536];
        final Map<Integer,Glyph> extended=new HashMap<>();
        final it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap pairs=new it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap();
        void put(int cp,Glyph g) {
            if(!Character.isValidCodePoint(cp)) throw new IllegalArgumentException("Invalid character");
            if(cp<bmp.length) bmp[cp]=g; else extended.put(cp,g);
        }
    }
    private final Face[] faces={new Face(),new Face()};
    final int width, height;
    final byte[] rgba;
    private GlyphAtlas() {
        try (var in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/aether-ui/interface.bin")))))) {
            width = in.readInt(); height = in.readInt();
            for (int cp; (cp = in.readUnsignedShort()) != 0;) {
                int face = in.readBoolean() ? 1 : 0;
                faces[face].put(cp,new Glyph(in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),
                    in.readFloat()/width,in.readFloat()/height,in.readFloat()/width,in.readFloat()/height));
            }
            rgba = new byte[width*height*4];
            in.readFully(rgba);
            for (var face:faces)
                for (int i=in.readInt();i>0;i--) face.pairs.put(key(in.readUnsignedShort(),in.readUnsignedShort()),in.readFloat());
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    /** One external MTSDF face for both weights. Streams belong to the caller. Kern CSV is optional. */
    public static GlyphAtlas load(int width,int height,InputStream rgba,InputStream csv,InputStream kern) throws IOException {
        return new GlyphAtlas(width,height,rgba,csv,kern);
    }
    private GlyphAtlas(int w,int h,InputStream data,InputStream csv,InputStream kern) throws IOException {
        if(w<1||h<1||w>4096||h>4096) throw new IOException("Invalid font page size");
        width=w;height=h;
        rgba=data.readNBytes(w*h*4);
        if(rgba.length!=w*h*4 || data.read()!=-1) throw new IOException("Expected RGBA8 page");
        faces[1]=faces[0];
        var input=new BufferedReader(new InputStreamReader(csv,StandardCharsets.UTF_8));
        try {
            for(String line;(line=input.readLine())!=null;) {
                String[] s=line.split(",");
                if(s.length!=10)throw new IOException("Expected msdf-atlas-gen CSV");
                float[] v=new float[10];
                for(int i=1;i<10;i++)v[i]=number(s[i]);
                faces[0].put(Integer.parseInt(s[0]),new Glyph(v[1],v[2],v[3],v[4],v[5],v[6]/w,v[7]/h,v[8]/w,v[9]/h));
            }
            if(faces[0].bmp['?']==null)throw new IOException("Font must include '?'");
            if(kern!=null) {
                input=new BufferedReader(new InputStreamReader(kern,StandardCharsets.UTF_8));
                for(String line;(line=input.readLine())!=null;) {
                    String[] s=line.split(",");
                    if(s.length!=3)throw new IOException("Expected left,right,advance");
                    faces[0].pairs.put(key(Integer.parseInt(s[0]),Integer.parseInt(s[1])),number(s[2]));
                }
            }
        } catch(IllegalArgumentException e) { throw new IOException("Invalid font metrics",e); }
    }
    private static float number(String s) {
        float v=Float.parseFloat(s);
        if(!Float.isFinite(v))throw new IllegalArgumentException("Invalid metric");
        return v;
    }
    private static long key(int a,int b) { return ((long)a<<21)|b; }
    float kern(int face,int a,int b) {
        if(a<0)return 0;
        return faces[face].pairs.get(key(a,b));
    }
    Glyph at(int face, int cp) {
        var f=faces[face];
        var g=cp<0?null:cp<65536?f.bmp[cp]:f.extended.get(cp);
        return g==null?f.bmp['?']:g;
    }
    public float measure(String text,float size,boolean bold) {
        int face=bold?1:0;
        float len=0;
        for(int i=0,prev=-1;i<text.length();) {
            int cp=text.codePointAt(i);
            len+=kern(face,prev,cp)+at(face,cp).advance();
            i+=Character.charCount(cp);prev=cp;
        }
        return len*size;
    }
    /** Nearest UTF-16 caret boundary, using the same advances as measure and paint. */
    public int indexAt(String text,float x,float size,boolean bold) {
        float pen=0;int face=bold?1:0;
        for(int i=0,prev=-1;i<text.length();) {
            int cp=text.codePointAt(i);
            float next=pen+(kern(face,prev,cp)+at(face,cp).advance())*size;
            if(x<(pen+next)*.5f)return i;
            pen=next;i+=Character.charCount(cp);prev=cp;
        }
        return text.length();
    }
    UiTexture createTexture() { return UiTexture.rgba("Aether MSDF",width,height,rgba); }
}
