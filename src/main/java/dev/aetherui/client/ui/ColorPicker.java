package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import dev.aetherui.client.ui.Ui.Bounds;
import java.util.Locale;
import static com.mojang.blaze3d.platform.InputConstants.*;

/** HSV editing preserves hue through gray and black. Textual colors use CSS #RRGGBBAA order. */
public final class ColorPicker implements Control {
    private final State<Integer> color;
    private final float[] hsv=new float[3];
    private int known,track=-1;
    private boolean editing;
    private String input="";
    public ColorPicker(State<Integer> color) { this.color=color; sync(true); }
    private void sync(boolean force) {
        int v=color.get();
        if(force || known!=v) {
            known=v;
            toHsv(v,hsv);
        }
    }
    static void toHsv(int color,float[] hsv) {
        int r=color>>>16&255,g=color>>>8&255,b=color&255;
        int high=Math.max(r,Math.max(g,b)),range=high-Math.min(r,Math.min(g,b));
        hsv[2]=high/255f;
        hsv[1]=high==0?0:range/(float)high;
        float h=range==0?0:high==r?(g-b)/(float)range:high==g?2+(b-r)/(float)range:4+(r-g)/(float)range;
        hsv[0]=(h<0?h+6:h)/6;
    }
    static int fromHsv(float h,float s,float v) {
        float u=(h-(float)Math.floor(h))*6;
        float fraction=u-(int)u;
        int a=Math.round(v*255),b=Math.round(v*(1-s)*255);
        int c=Math.round(v*(1-fraction*s)*255),d=Math.round(v*(1-(1-fraction)*s)*255);
        return 0xff000000 | switch((int)u) {
            case 0 -> a<<16|d<<8|b;
            case 1 -> c<<16|a<<8|b;
            case 2 -> b<<16|a<<8|d;
            case 3 -> b<<16|c<<8|a;
            case 4 -> d<<16|b<<8|a;
            default -> a<<16|b<<8|c;
        };
    }
    public static String hex(int argb) { return String.format(Locale.ROOT,"#%08X",Integer.rotateLeft(argb,8)); }
    public static int parse(String s) {
        s=s.strip();
        if(s.startsWith("#")) s=s.substring(1);
        if(!s.matches("[A-Fa-f0-9]{6}([A-Fa-f0-9]{2})?")) throw new IllegalArgumentException("Use #RRGGBB or #RRGGBBAA");
        int rgb=Integer.parseUnsignedInt(s,16);
        return s.length()==6?rgb|0xff000000:Integer.rotateRight(rgb,8);
    }
    private float value(int i) {
        return i<3 ? ((known>>(16-8*i))&255)/255f : i<6 ? hsv[i-3] : (known>>>24)/255f;
    }
    private static int rgba(int i,float t,float[] h) {
        if(i<3) return 0xff000000 | Math.round(255*t)<<(16-8*i);
        if(i==6) return 0xffeaeaff;
        return fromHsv(i==3?t:h[0], i==4?t:i==3?1:h[1], i==5?t:1);
    }
    public void paint(GpuCanvas c,Bounds b,int accent,boolean focus,float hover) {
        sync(false);
        float x=b.x(),y=b.y(),w=b.w(),step=(b.h()-60)/7;
        c.rect(x,y,w,b.h(),14,0xff1b1e32);
        for(int i=0;i<10;i++) for(int j=0;j<4;j++)
            c.rect(x+12+i*8,y+12+j*8,8,8,0,(i+j)%2==0?0xff9999ac:0xff4c5060);
        c.rect(x+12,y+12,80,32,4,known);
        c.rect(x+104,y+10,w-116,36,9,0xff101221);
        c.text(editing && focus?"#"+input+"|":hex(known),x+116,y+28,16,true,-1);
        for(int i=0;i<7;i++) {
            float pos=y+54+step*(i+.5f), size=w-108;
            c.text("RGBHSVA".substring(i,i+1),x+16,pos,15,true,0xffc1c6dc);
            int segments=i==3 ? 6 : 1;
            for(int j=0;j<segments;j++)
                c.horizontal(x+42+size*j/segments,pos-4,size/segments,8,segments==1?4:0,
                    i==6?0xff41425b:rgba(i,j/(float)segments,hsv),
                    i==6?known|0xff000000:rgba(i,(j+1f)/segments,hsv));
            c.circle(x+42+size*value(i),pos,7,-1);
            int scale=i==3?360:i<3?255:100;
            c.text(Integer.toString(Math.round(value(i)*scale)),x+w-50,pos,15,false,-1);
        }
    }
    public void press(Bounds b,float x,float y) {
        sync(false);
        editing=y<b.y()+54;
        if(editing) { input="";track=-1;return; }
        track=Math.clamp((int)((y-b.y()-54)*7/Math.max(1,b.h()-60)),0,6);
        drag(b,x,y);
    }
    public void drag(Bounds b,float x,float y) {
        if(track<0)return;
        float t=Math.clamp((x-b.x()-42)/Math.max(1,b.w()-108),0,1);
        if(track>=3 && track<6) {
            hsv[track-3]=t;
            known=known&0xff000000 | fromHsv(hsv[0],hsv[1],hsv[2])&0xffffff;
            color.set(known);
        } else {
            int shift=track==6?24:16-track*8;
            color.set((known&~(255<<shift)) | Math.round(t*255)<<shift);
            sync(false);
        }
    }
    public boolean type(String s) {
        if(!editing)return false;
        String clean=s.strip().replace("#","");
        if(clean.matches("[a-fA-F0-9]+") && input.length()+clean.length()<=8) input+=clean.toUpperCase(Locale.ROOT);
        if(input.length()==8) { color.set(parse(input)); editing=false; }
        return true;
    }
    public boolean key(int key,boolean shift) {
        if(!editing)return false;
        if(key==KEY_ESCAPE)editing=false;
        else if(key==KEY_BACKSPACE && !input.isEmpty())input=input.substring(0,input.length()-1);
        else if(key==KEY_RETURN && (input.length()==6 || input.length()==8)) {color.set(parse(input));editing=false;}
        return true;
    }
}
