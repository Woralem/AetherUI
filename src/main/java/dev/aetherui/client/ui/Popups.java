package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import dev.aetherui.client.ui.Ui.*;
import java.util.*;
import java.util.function.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

/** Topmost layer. While a menu or a confirmation is open input cannot reach the page below. */
final class Popups {
    private static final int WHITE=0xfff9f9ff;
    int width,height;
    private List<Action> items=List.of();
    private final List<Integer> matches=new ArrayList<>();
    private IntPredicate selected;
    private boolean multi, search;
    private String filter="",message="",tooltip="",toast="";
    private int cursor,first,visible;
    private Bounds box;
    private long expires,overSince;
    private Node over;
    private float pointerX,pointerY;
    private boolean dirty;
    private Runnable confirm;
    private int pressed=-1;

    Popups(int w,int h) { width=w; height=h; }
    boolean active() { return box!=null; }
    void close() { box=null; items=List.of(); confirm=null; selected=null; search=multi=false; filter=""; pressed=-1; dirty=true; }
    void toast(String text) { toast=text; expires=System.nanoTime()+2_800_000_000L; dirty=true; }
    void confirm(String text,Runnable accept) {
        close();
        message=text; confirm=Objects.requireNonNull(accept);
        float w=Math.min(430,width-16),h=Math.min(156,height-12);
        box=new Bounds((width-w)/2,(height-h)/2,w,h);
        cursor=0;
    }
    void open(Bounds anchor,List<Action> actions,boolean search,boolean multi,IntPredicate selected) {
        close();
        this.search=search; this.multi=multi; this.selected=selected; items=actions;
        float w=Math.min(width-12,Math.max(220,anchor.w()));
        float below=height-anchor.y()-anchor.h()-8, above=anchor.y()-8;
        visible=Math.clamp((int)((Math.max(below,above)-12-head())/36),1,Math.max(1,Math.min(7,items.size())));
        float h=visible*36+head()+12;
        float x=Math.clamp(anchor.x(),6,Math.max(6,width-w-6));
        float y=below>=h?anchor.y()+anchor.h()+4:anchor.y()-h-4;
        box=new Bounds(x,Math.clamp(y,4,Math.max(4,height-h-4)),w,h);
        refilter();
    }
    private int head() { return search?42:0; }
    private void refilter() {
        String q=filter.toLowerCase(Locale.ROOT);
        matches.clear();
        for(int i=0;i<items.size();i++) if(items.get(i).label().toLowerCase(Locale.ROOT).contains(q)) matches.add(i);
        first=cursor=0; dirty=true;
    }
    boolean type(String s) {
        if(!active()) return false;
        if(search) {
            var cleaned=new StringBuilder(filter);
            s.codePoints().filter(cp->!Character.isISOControl(cp)).limit(Math.max(0,64-filter.length())).forEach(cleaned::appendCodePoint);
            filter=cleaned.toString(); refilter();
        }
        return true;
    }
    private int index(float x,float y) {
        if(!box.contains(x,y)) return -1;
        if(confirm!=null) return y>=box.y()+box.h()-62 && y<=box.y()+box.h()-16 ? (x<box.midX()?0:1):-1;
        int row=(int)Math.floor((y-box.y()-6-head())/36);
        return row>=0 && row<visible && first+row<matches.size()?first+row:-1;
    }
    void press(float x,float y) {
        if(!box.contains(x,y)) { if(confirm==null) close(); return; }
        pressed=index(x,y);
    }
    void release(float x,float y) {
        int i=index(x,y);
        if(pressed>=0 && i==pressed) activate(i);
        pressed=-1;
    }
    private void activate(int i) {
        if(confirm!=null) {
            Runnable action=confirm;
            close();
            if(i==1) action.run();
        } else if(i>=0 && i<matches.size()) {
            var action=items.get(matches.get(i)).run();
            if(!multi) close();
            action.run(); dirty=true;
        }
    }
    boolean key(int key) {
        if(!active()) return false;
        if(key==KEY_ESCAPE) close();
        else if(key==KEY_RETURN || key==KEY_SPACE && !search) activate(cursor);
        else if(confirm!=null) {
            if(key==KEY_TAB || key==KEY_LEFT || key==KEY_RIGHT) cursor=1-cursor;
        } else if(key==KEY_BACKSPACE && !filter.isEmpty()) {
            filter=filter.substring(0,filter.offsetByCodePoints(filter.length(),-1)); refilter();
        } else if(!matches.isEmpty()) {
            if(key==KEY_DOWN || key==KEY_TAB) cursor=(cursor+1)%matches.size();
            if(key==KEY_UP) cursor=Math.floorMod(cursor-1,matches.size());
            first=Math.clamp(first,Math.max(0,cursor-visible+1),cursor);
        }
        dirty=true; return true;
    }
    void wheel(double amount) {
        if(confirm!=null) return;
        first=Math.clamp(first-(int)Math.signum(amount),0,Math.max(0,matches.size()-visible));
        cursor=first;dirty=true;
    }
    boolean update(float x,float y,long now,Node hovered) {
        if(now>expires && !toast.isEmpty()) { toast=""; dirty=true; }
        if(active() && (x!=pointerX || y!=pointerY)) {
            int at=index(x,y);
            if(at>=0 && cursor!=at) { cursor=at; dirty=true; }
        }
        if(hovered!=over) { over=hovered; overSince=now; }
        String tip=over!=null && !active() && over.tooltip!=null && now-overSince>450_000_000L?over.tooltip:"";
        if(!tip.equals(tooltip) || !tip.isEmpty() && (pointerX!=x||pointerY!=y)) dirty=true;
        pointerX=x;pointerY=y; tooltip=tip;
        boolean changed=dirty;dirty=false;return changed;
    }

    void paint(GpuCanvas c,int accent) {
        if(!tooltip.isEmpty() && !active()) {
            float w=Math.min(width-8,GpuCanvas.measure(tooltip,14,false)+26);
            float x=Math.clamp(pointerX+8,4,Math.max(4,width-w-4)),y=Math.clamp(pointerY+18,4,Math.max(4,height-44));
            c.rect(x,y,w,36,9,0xff393957); c.text(tooltip,x+12,y+18,14,false,WHITE);
        }
        if(active()) {
            float x=box.x(),y=box.y(),w=box.w(),h=box.h();
            if(confirm!=null) c.rect(0,0,width,height,22,0xaa060716);
            c.shadow(x,y,w,h,16,0,8,17,2,0x9c050613);
            c.rect(x,y,w,h,16,0xff22243a); c.outline(x,y,w,h,16,1,0x44ffffff);
            if(confirm!=null) {
                c.center(message,box.midX(),y+42,Math.min(19,19*(w-34)/Math.max(1,GpuCanvas.measure(message,19,true))),true,WHITE);
                for(int i=0;i<2;i++) {
                    float bx=x+14+i*(w/2-6);
                    c.rect(bx,y+h-62,w/2-22,46,11,i==1?accent:0xff363853);
                    if(cursor==i) c.outline(bx,y+h-62,w/2-22,46,11,1.5f,WHITE);
                    c.center(i==0?"Отмена":"OK",bx+w/4-11,y+h-39,16,true,WHITE);
                }
            } else {
                if(search) {
                    c.rect(x+6,y+6,w-12,36,10,0xff131522);
                    c.clip(x+12,y+6,w-24,36,a->a.text(filter.isEmpty()?"Поиск…":filter,x+16,y+24,15,false,WHITE));
                }
                if(matches.isEmpty()) c.text("Нет совпадений",x+16,y+head()+24,14,false,0xffa6abc7);
                for(int j=first;j<Math.min(first+visible,matches.size());j++) {
                    float top=y+6+head()+(j-first)*36;
                    int k=matches.get(j);
                    if(cursor==j) c.rect(x+6,top,w-12,35,8,0xff3c405b);
                    if(selected!=null && selected.test(k)) c.circle(x+w-23,top+18,5,accent);
                    c.clip(x+12,top,w-46,36,a->a.text(items.get(k).label(),x+16,top+18,15,false,WHITE));
                }
                if(matches.size()>visible) c.rect(x+w-5,y+head()+6+first*36f*visible/matches.size(),3,
                    36f*visible*visible/matches.size(),1.5f,accent);
            }
        }
        if(!toast.isEmpty()) {
            float w=Math.min(width-16,GpuCanvas.measure(toast,16,true)+52);
            float x=(width-w)/2;
            c.shadow(x,height-72,w,48,14,0,4,12,1,0x90040510);
            c.rect(x,height-72,w,48,14,0xff34374e);
            c.circle(x+20,height-48,5,0xff67e9bd);
            c.clip(x+32,height-72,w-38,48,p->p.text(toast,x+34,height-48,16,true,WHITE));
        }
    }
}
