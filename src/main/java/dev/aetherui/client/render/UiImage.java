package dev.aetherui.client.render;

import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

/** Immutable decoded image. Supply trusted local inputs. Cached GPU copies belong to each UiBatch. */
public final class UiImage {
    private final int width, height;
    private final byte[] pixels;
    public UiImage(int width,int height,byte[] rgba) {
        if(width<1 || height<1 || (long)width*height>16777216 || rgba.length!=width*height*4)
            throw new IllegalArgumentException("Invalid RGBA dimensions");
        this.width=width; this.height=height; this.pixels=rgba.clone();
    }
    public static UiImage read(InputStream input) throws IOException {
        var image=ImageIO.read(input);
        if(image==null) throw new IOException("Unsupported image format");
        return of(image);
    }
    public static UiImage of(BufferedImage image) {
        int w=image.getWidth(),h=image.getHeight();
        if((long)w*h>16777216) throw new IllegalArgumentException("Image too large");
        byte[] bytes=new byte[w*h*4];
        int i=0;
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            int rgb=image.getRGB(x,y);
            bytes[i++]=(byte)(rgb>>>16); bytes[i++]=(byte)(rgb>>>8);
            bytes[i++]=(byte)rgb; bytes[i++]=(byte)(rgb>>>24);
        }
        return new UiImage(w,h,bytes);
    }
    public int width() { return width; }
    public int height() { return height; }
    UiTexture upload() { return UiTexture.rgba("Aether image",width,height,pixels); }
}
