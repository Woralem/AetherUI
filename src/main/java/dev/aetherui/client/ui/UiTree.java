package dev.aetherui.client.ui;

import dev.aetherui.client.ui.Ui.*;
import dev.aetherui.client.render.GpuCanvas;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

/** Mounted node tree. Input and drawing share the same layout and scroll position. */
final class UiTree {
    static final float ROW = 40;
    final Node root;
    final LayoutMotion layout;
    UiProfiler profiler;
    final List<Node> inputs = new ArrayList<>();
    private final DirtyRegions regions = new DirtyRegions();
    final Popups popups;
    final List<Node> models=new ArrayList<>();
    private String payload,dragLabel;
    private float originX,originY,dragX,dragY;
    private final State<Integer> accent;
    private final State<Boolean> effects;
    Node focus, hot, pressed;
    private Node pointed;
    private int downRow;
    private boolean scrolling;
    boolean keyboardFocus,markChanges;
    private float scrollGrab;
    private long lastTime, blinkStart;
    private boolean caret;
    private boolean dirty = true;

    UiTree(Node root, int w, int h, State<Integer> accent, State<Boolean> effects) {
        this.root = root;
        popups=new Popups(w,h);
        this.accent = accent;
        this.effects = effects;
        visit(root, Collections.newSetFromMap(new IdentityHashMap<>()));
        layout=new LayoutMotion(root,new Bounds(0,0,w,h));
    }

    private void visit(Node n, Set<Node> seen) {
        if (!seen.add(n)) throw new IllegalArgumentException("Each element needs its own Ui.Node");
        regions.add(n);
        if(n.control instanceof GameViews.Slot||n.portrait!=null||n.video!=null)models.add(n);
        if (n.interactive()) inputs.add(n);
        if (n.flag != null) n.thumb.snap(n.flag.get() ? 1 : 0);
        for (Node child : n.children) visit(child,seen);
    }
    boolean focusOn(String id){
        for(Node item:inputs)if(item.displayed && id.equals(item.id)){
            focus=item;keyboardFocus=true;touch();return true;
        }
        return false;
    }
    private Node hit(float x,float y) {
        for (int i=inputs.size()-1; i>=0; --i) {
            var n=inputs.get(i);
            if (n.displayed && n.box.contains(x,y)) return n;
        }
        return null;
    }
    void reset() { pressed = hot = focus = null; point(null,-1,-1); scrolling = false; dirty = true; payload=null; popups.close(); }
    private void point(Node next,float x,float y) {
        if(pointed!=null && pointed!=next && pointed.control.pointer(pointed.box,x,y,false)) {
            pointed.invalidate(); dirty=true;
        }
        pointed=next;
        if(next!=null && next.control.pointer(next.box,x,y,true)) {
            next.invalidate(); dirty=true;
        }
    }
    void touch() { dirty = true; blinkStart = System.nanoTime(); }
    boolean update(float x, float y, long now) {
        double delta = lastTime == 0 ? 0 : Math.clamp((now-lastTime)/1e9,0,.2);
        lastTime = now;
        dirty |= layout.update(delta,effects.get());
        if((focus!=null&&!focus.displayed)||(pressed!=null&&!pressed.displayed))reset();
        hot = popups.active()?null:hit(x,y);
        point(hot!=null && hot.control!=null?hot:null,x,y);
        dirty |= popups.update(x,y,now,pressed==null?hot:null);
        boolean show = focus != null && focus.edit != null && (!effects.get() || (now-blinkStart)/500_000_000L%2 == 0);
        dirty |= show != caret || regions.changed();
        caret = show;
        for (Node n : inputs) {
            float hover = hot == n ? 1 : 0;
            if(n.style!=null) {
                if(effects.get()) dirty |= n.lift.advance(n.style.spring(),hover,delta);
                else { dirty|=n.lift.get()!=hover;n.lift.snap(hover); }
            }
            double step = effects.get() ? delta : 5;
            dirty |= n.hover.advance(hover,step);
            if (n.flag != null) dirty |= n.thumb.advance(n.flag.get() ? 1 : 0,step);
            if (n.kind == Kind.LIST) {
                int selected = n.number.get();
                if (selected != n.lastSelection && selected >= 0 && selected < n.count) reveal(n,selected);
                n.lastSelection = selected;
                n.scrollTarget = Math.clamp(n.scrollTarget,0,n.maxScroll());
                if (n.thumb.value() > n.maxScroll()) n.thumb.snap(n.maxScroll());
                dirty |= n.thumb.advance(n.scrollTarget,step);
                int row = hot == n ? n.index(y) : -1;
                dirty |= row != n.hoverRow;
                n.hoverRow = row;
            }
        }
        boolean result = dirty;
        dirty = false;
        return result;
    }

    void paint(GpuCanvas c) {
        regions.paint(c,this,accent,caret);
        if(models.isEmpty())paintOverlay(c);
    }
    void paintOverlay(GpuCanvas c){
        for(var n:models)if(n.displayed && n.control instanceof GameViews.Slot slot)slot.count(c,n.box);
        if(payload!=null) {
            if(hot!=null && hot.drop!=null)
                c.outline(hot.box.x(),hot.box.y(),hot.box.w(),hot.box.h(),12,2,accent.get());
            c.rect(dragX+8,dragY+6,150,36,10,accent.get());
            c.clip(dragX+12,dragY+6,140,36,a->a.text(dragLabel,dragX+18,dragY+24,15,true,-1));
        }
        popups.paint(c,accent.get());
    }

    boolean context(float x,float y) {
        if(popups.active()) { popups.close(); return true; }
        Node n=hit(x,y);
        if(n==null || n.context.isEmpty()) return false;
        pressed=null; payload=null; focus=n;
        popups.open(new Bounds(x,y,0,0),n.context,false,false,null);
        return true;
    }
    private void activate(Node n,float x,float y) {
        if(n.control instanceof Choice choice) choice.open(n.box,popups);
        else if(n.control!=null) { n.control.click(n.box,x,y); n.invalidate(); }
        else if(n.action!=null) n.action.run();
    }
    boolean type(String s) {
        if(popups.active()) return popups.type(s);
        if(focus==null) return false;
        if(focus.edit!=null) { focus.edit.insert(s); touch();return true; }
        if(focus.control!=null && focus.control.type(s)) { focus.invalidate();touch();return true; }
        return false;
    }

    boolean press(float x, float y, boolean twice) {
        if(keyboardFocus)dirty=true;
        keyboardFocus=false;
        if(popups.active()) { popups.press(x,y); return true; }
        Node target=hit(x,y);
        if(target==null && editor()==null && pressed==null)return false;
        originX=x;originY=y;payload=null;
        pressed = focus = hot = target;
        scrolling = false;
        touch();
        if (focus == null) return false;
        Node n = focus;
        if(n.control!=null) { n.control.press(n.box,x,y); n.invalidate(); }
        if (n.edit != null) {
            if (twice) n.edit.all(); else n.edit.mouse(x-n.box.x()-14,false);
        }
        if (n.kind == Kind.SLIDER) drag(x,y);
        if (n.kind == Kind.LIST) {
            downRow = n.index(y);
            if (n.maxScroll() > 0 && x >= n.box.x()+n.box.w()-14) {
                scrolling = true;
                float top = Widgets.barTop(n);
                float len = Widgets.barHeight(n);
                scrollGrab = y >= top && y < top+len ? y-top : len/2;
                drag(x,y);
            }
        }
        return true;
    }
    boolean drag(float x, float y) {
        if(popups.active()) return true;
        Node n = pressed;
        if (n == null) return false;
        Bounds b = n.box;
        if(n.payload!=null && (payload!=null || Math.hypot(x-originX,y-originY)>5)) {
            if(payload==null){
                payload=n.payload.get();
                dragLabel=n.dragLabel==null?payload:n.tooltip==null?n.dragLabel:n.tooltip;
            }
            dragX=x;dragY=y;touch();return true;
        }
        if(n.control!=null) { n.control.drag(b,x,y); n.invalidate(); }
        if (n.kind == Kind.SLIDER) {
            float t = Math.clamp((x-b.x()-10) / Math.max(1,b.w()-20),0,1);
            n.number.set(n.min + (int)Math.round((double)t*(n.max-n.min)));
        } else if (scrolling) {
            float travel = Math.max(1,b.h()-Widgets.barHeight(n));
            n.scrollTarget = Math.clamp((y-b.y()-scrollGrab)/travel,0,1)*n.maxScroll();
            n.thumb.snap(n.scrollTarget);
        } else if (n.edit != null) n.edit.mouse(x-b.x()-14,true);
        touch();
        return true;
    }
    boolean release(float x, float y) {
        if(popups.active()) { popups.release(x,y); return true; }
        Node n = pressed;
        if (n == null) return false;
        pressed = null;
        touch();
        if(payload!=null) {
            Node target=hit(x,y);
            var value=payload; payload=null;
            if(target!=null && target.drop!=null){
                if(n.control instanceof GameViews.Slot && target.control instanceof GameViews.Slot)focus=target;
                target.drop.accept(value);
            }
            return true;
        }
        if (hit(x,y) == n) {
            if (n.kind == Kind.LIST && !scrolling && n.index(y)==downRow && downRow >= 0 && downRow<n.count)
                n.number.set(downRow);
            activate(n,x,y);
        }
        scrolling = false;
        return true;
    }
    boolean wheel(float x, float y, double amount) {
        if(popups.active()) { popups.wheel(amount); return true; }
        Node n = hit(x,y);
        if(n!=null && n.control!=null) { n.control.wheel(n.box,x,y,amount); n.invalidate(); return true; }
        if (n == null || n.kind != Kind.LIST) return false;
        n.scrollTarget = Math.clamp(n.scrollTarget - (float)amount*ROW*1.6f, 0, n.maxScroll());
        touch();
        return true;
    }

    LineEdit editor() { return focus == null ? null : focus.edit; }

    boolean key(int key, boolean shift) {
        if(popups.key(key)) return true;
        keyboardFocus=true;
        if(payload!=null && key==KEY_ESCAPE) { reset(); return true; }
        if (key == KEY_TAB && !inputs.isEmpty()) {
            int i = inputs.indexOf(focus);
            if(i<0 && shift)i=0;
            for(int k=0;k<inputs.size();k++){
                i=Math.floorMod(i+(shift?-1:1),inputs.size());
                if(inputs.get(i).displayed){focus=inputs.get(i);break;}
            }
            touch();
            return true;
        }
        Node n = focus;
        if (n == null) return false;
        touch();
        if(n.control!=null && n.control.key(key,shift)) { n.invalidate(); return true; }
        if(n.control instanceof Choice && (key==KEY_RETURN || key==KEY_SPACE)) {
            activate(n,n.box.midX(),n.box.midY()); return true;
        }
        var e = n.edit;
        if (e != null) {
            switch (key) {
                case KEY_LEFT -> e.move(-1,shift);
                case KEY_RIGHT -> e.move(1,shift);
                case KEY_HOME -> e.point(0,shift);
                case KEY_END -> e.point(Integer.MAX_VALUE,shift);
                case KEY_BACKSPACE -> e.erase(-1);
                case KEY_DELETE -> e.erase(1);
                case KEY_RETURN, KEY_ESCAPE -> focus = null;
                default -> { return true; }
            }
            return true;
        }
        if (n.action != null && (key == KEY_RETURN || key == KEY_SPACE)) {
            n.action.run();
            return true;
        }
        if (n.kind != Kind.LIST && n.kind != Kind.SLIDER) return false;
        boolean list = n.kind == Kind.LIST;
        int lo = list ? 0 : n.min, hi = list ? n.count - 1 : n.max;
        if (hi < lo) return false;
        int page = list ? Math.max(1,(int)(n.box.h()/ROW)) : Math.max(1,(hi-lo)/10);
        long v = n.number.get();
        switch (key) {
            case KEY_HOME -> v = lo;
            case KEY_END -> v = hi;
            case KEY_LEFT -> v--;
            case KEY_RIGHT -> v++;
            case KEY_UP -> v += list ? -1 : 1;
            case KEY_DOWN -> v += list ? 1 : -1;
            case KEY_PAGEUP -> v += list ? -page : page;
            case KEY_PAGEDOWN -> v += list ? page : -page;
            default -> { return false; }
        }
        int index = Math.clamp(v,lo,hi);
        n.number.set(index);
        if (list) reveal(n,index);
        return true;
    }
    private static void reveal(Node n, int index) {
        n.scrollTarget = Math.clamp(n.scrollTarget,
            Math.max(0,(index+1)*ROW-Math.max(ROW,n.box.h())),index*ROW);
    }
}
