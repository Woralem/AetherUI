package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import dev.aetherui.client.ui.Ui.*;
import static dev.aetherui.client.render.GpuCanvas.mix;

/** Aether controls share one atlas, including the caret, track and focus rings. */
final class Widgets {
    private Widgets() {}

    static void paint(GpuCanvas c, UiTree tree, Node n, int accent, boolean caret,Theme theme) {
        var box=n.box;
        int WHITE=theme.text(),MUTED=theme.muted(),ink=n.explicitColor?n.color:WHITE;
        final Bounds b;
        if(n.kind==Kind.BUTTON && n.style!=null) {
            float factor=Math.clamp(1+n.lift.get()*(n.style.hoverScale()-1),.1f,3.5f);
            float w=box.w()*factor,h=box.h()*factor;
            b=new Bounds(box.midX()-w/2,box.midY()-h/2,w,h);
        } else b=box;
        float x=b.x(), y=b.y(), w=b.w(), h=b.h(), cy=b.midY();
        if (w <= 0 || h <= 0) return;
        boolean focus = n == tree.focus;
        float hover = n.hover.value();
        if(n.style!=null && n.style.shadow()!=0)
            c.shadow(x,y,w,h,n.radius,n.style.shadowX(),n.style.shadowY(),n.style.blur(),0,n.style.shadow());
        if(n.panel)c.rect(x,y,w,h,n.radius,theme.panel());
        if (n.interactive() && focus && (tree.keyboardFocus || n.edit!=null))
            c.outline(x-2,y-2,w+4,h+4,n.radius+2,2,mix(accent,WHITE,.36f));
        if (n.kind!=Kind.BUTTON && (n.from | n.to) != 0) c.gradient(x,y,w,h,n.radius,n.from,n.to);
        if (n.backdrop != null) c.clip(x,y,w,h,p -> n.backdrop.accept(p,b));
        switch (n.kind) {
            case ROW, COLUMN -> {}
            case CONTROL -> c.clip(x,y,w,h,p -> n.control.paint(p,b,accent,focus,hover));
            case SPACE -> {}
            case CANVAS -> c.clip(x,y,w,h, p -> n.draw.accept(p,b));
            case LABEL -> c.clip(x,y,w,h,p -> p.text(n.typeface,n.caption.get(),x,cy,n.size,n.bold,ink));
            case BUTTON -> {
                int color=n.primary?accent:theme.control();
                float light=n.style==null?.12f:n.style.highlight();
                float tone=hover*(tree.pressed==n?.035f:light);
                color=mix(color,WHITE,tone);
                float down=tree.pressed==n && tree.hot==n?1.5f:0;
                if((n.from|n.to)!=0)c.gradient(x,y+down,w,h-down,n.radius,mix(n.from,WHITE,tone),mix(n.to,WHITE,tone));
                else c.gradient(x,y+down,w,h-down,n.radius,mix(color,WHITE,.07f),mix(color,0xff131223,.12f));
                String s=n.caption.get();
                boolean bold=!n.explicitColor || n.bold;
                float len=n.typeface.measure(s,n.size,bold);
                float font=Math.min(n.size,n.size*(w-12)/Math.max(1,len));
                if(font>0)c.text(n.typeface,s,b.midX()-len*(font/n.size)/2,cy+down,font,bold,ink);
            }
            case FIELD -> {
                var e=n.edit;
                String value=e.sync();
                c.rect(x,y,w,h,n.radius,mix(theme.surface(),theme.panel(),hover));
                float pos = e.width(e.caret);
                e.offset = Math.clamp(e.offset, Math.max(0,pos-w+32),pos);
                c.clip(x+12,y,w-24,h,p -> {
                    float ox = x+14-e.offset;
                    if (focus && e.first()!=e.last())
                        p.rect(ox+e.width(e.first()),cy-12,e.width(e.last())-e.width(e.first()),24,3,accent);
                    if (value.isEmpty()) p.text(n.caption.get(),x+14,cy,16,false,MUTED);
                    else p.text(value,ox,cy,16,false,WHITE);
                    if (caret && focus) p.rect(ox+pos,cy-11,1.6f,22,0,WHITE);
                });
            }
            case TOGGLE -> {
                if (focus && tree.keyboardFocus) c.rect(x,y,w,h,n.radius,theme.panel());
                c.clip(x,y,w-58,h,p -> p.text(n.caption.get(),x+5,cy,16,false,WHITE));
                float f = n.thumb.value();
                c.rect(x+w-49,cy-13,46,26,13,mix(mix(theme.control(),MUTED,.23f),accent,f));
                c.rect(x+w-45+20*f,cy-9,18,18,9,WHITE);
            }
            case SLIDER -> {
                if (focus) c.rect(x,y,w,h,12,0xff24263b);
                float v = (Math.clamp(n.number.get(),n.min,n.max) - n.min)/(float)(n.max-n.min);
                float end = (w-20)*v;
                c.rect(x+7,cy-3,w-14,6,3,0xff3a3b54);
                c.rect(x+7,cy-3,end+6,6,3,accent);
                float radius = tree.pressed==n ? 10 : 8+hover;
                c.rect(x+10+end-radius,cy-radius,2*radius,2*radius,radius,WHITE);
            }
            case LIST -> {
                c.rect(x,y,w,h,12,theme.surface());
                c.clip(x+3,y+2,w-6,h-4,p -> {
                    float scroll=n.thumb.value();
                    int first=(int)(scroll/UiTree.ROW), selected=n.number.get();
                    for (int i=first; i<n.count; i++) {
                        float top=y+i*UiTree.ROW-scroll;
                        if (top>=y+h) break;
                        boolean active = i==selected;
                        if (active || i==n.hoverRow)
                            p.rect(x+3,top+2,w-16,UiTree.ROW-4,9,active?mix(0xff171729,accent,.42f):0xff262842);
                        String item = n.items.apply(i);
                        int inset = n.swatch == null ? 14 : 40;
                        if (n.swatch != null) p.rect(x+14,top+13,14,14,7,n.swatch.applyAsInt(i));
                        p.clip(x+inset,top,w-inset-33,UiTree.ROW, row ->
                            row.text(item,x+inset,top+20,15,active,active?WHITE:MUTED));
                        if (active) p.rect(x+w-30,top+16,8,8,4,mix(accent,WHITE,.36f));
                    }
                    if (n.maxScroll()>0) p.rect(x+w-8,barTop(n),4,barHeight(n),2,0xff686989);
                });
            }
        }
    }

    static float barHeight(Node n) {
        float h=n.box.h();
        return Math.min(h,Math.max(20,h*h/(n.count*UiTree.ROW)));
    }
    static float barTop(Node n) {
        return n.box.y()+n.thumb.value()/n.maxScroll()*(n.box.h()-barHeight(n));
    }
}
