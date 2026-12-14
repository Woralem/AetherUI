package dev.aetherui.client.ui;

import dev.aetherui.client.render.*;
import dev.aetherui.client.ui.Ui.Bounds;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class ImageView implements Control {
    private final UiImage image;
    private float zoom=1,dx,dy,grabX,grabY;
    public ImageView(UiImage image) { this.image=java.util.Objects.requireNonNull(image); }
    public float zoom() { return zoom; }
    public void reset() { zoom=1; dx=dy=0; }
    private float scale(Bounds b) { return Math.min(b.w()/image.width(),b.h()/image.height())*zoom; }
    private void clamp(Bounds b) {
        float mx=Math.max(0,(image.width()*scale(b)-b.w())/2),my=Math.max(0,(image.height()*scale(b)-b.h())/2);
        dx=Math.clamp(dx,-mx,mx);dy=Math.clamp(dy,-my,my);
    }
    public void paint(GpuCanvas c,Bounds b,int accent,boolean focus,float hover) {
        clamp(b);
        float width=scale(b)*image.width(),height=scale(b)*image.height();
        c.rect(b.x(),b.y(),b.w(),b.h(),12,0xff101221);
        c.image(image,b.midX()-width/2+dx,b.midY()-height/2+dy,width,height);
        c.rect(b.x()+10,b.y()+10,78,30,9,0xda0a0e20);
        c.center(Math.round(100*zoom)+" %",b.x()+49,b.y()+25,14,true,-1);
    }
    public void wheel(Bounds b,float x,float y,double delta) {
        float next=Math.clamp((float)(zoom*Math.pow(1.22,delta)),1,16);
        dx=(dx+b.midX()-x)*next/zoom+x-b.midX();
        dy=(dy+b.midY()-y)*next/zoom+y-b.midY();
        zoom=next;clamp(b);
    }
    public void press(Bounds b,float x,float y) { grabX=x-dx;grabY=y-dy; }
    public void drag(Bounds b,float x,float y) { dx=x-grabX;dy=y-grabY;clamp(b); }
    public boolean key(int key,boolean shift) {
        if(key!=KEY_HOME && key!=KEY_0)return false;
        reset();return true;
    }
}
