package dev.aetherui.client.ui;

import java.util.Objects;

/** Immutable, reusable decoration for a node. Lengths are logical pixels. */
public record Style(float radius,float shadowX,float shadowY,float blur,int shadow,
                    float hoverScale,float highlight,Spring spring) {
    public static final Style DEFAULT=new Style(12,0,0,0,0,1,.12f,Spring.SMOOTH);
    public Style {
        Objects.requireNonNull(spring);
        if(!(radius>=0&&hoverScale>0&&hoverScale<=3&&highlight>=0&&highlight<=1&&blur>=0)
            ||!Float.isFinite(radius+blur+shadowX+shadowY))throw new IllegalArgumentException("Invalid style");
    }
    public Style radius(float r){return new Style(r,shadowX,shadowY,blur,shadow,hoverScale,highlight,spring);}
    public Style shadow(float x,float y,float soft,int argb){return new Style(radius,x,y,soft,argb,hoverScale,highlight,spring);}
    public Style hover(float scale,float light){return new Style(radius,shadowX,shadowY,blur,shadow,scale,light,spring);}
    public Style transition(Spring s){return new Style(radius,shadowX,shadowY,blur,shadow,hoverScale,highlight,s);}
}
