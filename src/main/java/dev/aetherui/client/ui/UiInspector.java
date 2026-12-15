package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import java.util.*;
import static dev.aetherui.client.ui.Ui.*;

/** A live view of a mounted tree. Never reads text fields or runs application suppliers. */
public final class UiInspector {
    public record Entry(int depth,String name,Bounds bounds,float padding,float gap,boolean visible,long paints) {}
    private record Item(int depth, Node node) {}
    private final List<Item> items=new ArrayList<>();
    private final Map<Node,float[]> original=new IdentityHashMap<>();
    private final UiTree target;
    private final State<Integer> selected=State.of(0),updates=State.of(0);
    private final State<Boolean> dirty=State.of(false);
    private long expires;
    private boolean pending;
    UiInspector(UiTree target){
        this.target=target;
        visit(target.root,0);
    }
    private void visit(Node n,int depth){
        items.add(new Item(depth,n));
        for(var child:n.children)visit(child,depth+1);
    }
    public int size(){return items.size();}
    public Entry entry(int index){
        Item item=items.get(index);
        var n=item.node;
        return new Entry(item.depth,n.id==null?n.kind.toString():n.id,n.box,n.padding,n.gap,n.displayed,n.paints);
    }
    public void spacing(int index,float padding,float gap){
        Node n=items.get(index).node;
        if(!Float.isFinite(gap)||!Float.isFinite(padding)||gap<0||padding<0)
            throw new IllegalArgumentException("Invalid spacing");
        original.computeIfAbsent(n,key->new float[]{key.padding,key.gap});
        n.padding(padding).gap(gap);
        changed();
    }
    public void restore(){
        original.forEach((node,s)->node.padding(s[0]).gap(s[1]));
        original.clear();
        changed();
    }
    private void changed(){
        target.layout.layout(target.layout.area(),false);
        target.touch();
        updates.update(v->v+1);
        pending=true;
    }
    public void highlightChanges(boolean enable){
        dirty.set(enable);
        target.markChanges=enable;
        pending=true;
    }
    boolean refresh(long now){
        if(dirty.get()!=target.markChanges)highlightChanges(dirty.get());
        if(expires!=0 && now>=expires){expires=0;pending=true;}
        boolean result=pending;pending=false;return result;
    }
    void paint(GpuCanvas c,long now,boolean open){
        if(dirty.get())for(var item:items){
            Node n=item.node;
            long end=n.lastPaint+350_000_000L;
            if(n.lastPaint!=0 && end>now && n.displayed){
                ring(c,n,0xffedb75d);
                if(expires==0 || end<expires)expires=end;
            }
        }
        if(open)ring(c,items.get(selected.get()).node,0xff74ddcd);
    }
    private void ring(GpuCanvas c,Node n,int argb){
        var b=n.box;
        if(n.displayed && b.w()>1 && b.h()>1)c.outline(b.x(),b.y(),b.w(),b.h(),2,2,argb);
    }
    private Entry current(){updates.get();return entry(selected.get());}
    private void adjust(int pad,int gap){
        var e=current();
        spacing(selected.get(),Math.clamp(e.padding+pad,0f,128f),Math.clamp(e.gap+gap,0f,128f));
    }
    private Node step(String name,int p,int g){
        return button(name,()->adjust(p,g)).height(36).grow(1);
    }
    Node panel(UiScreen screen,boolean ru){
        var sample=screen.profiler().snapshot();
        var vm=Runtime.getRuntime();
        String stats=String.format(Locale.ROOT,"CPU p95 %.2f ms   ·   Heap %d MiB",sample.p95Ms(),
            (vm.totalMemory()-vm.freeMemory())/1048576);
        String buffers="GPU "+sample.gpu().bufferBytes()/1024+" KiB   ·   Blur "+sample.gpu().blurBytes()/1024+" KiB";
        return column(
            row(label(ru?"Инспектор":"Inspector").font(21,true,0xffedf0f3).grow(1),
                button("L / R",screen::swapInspectorSide).width(60).height(32),
                button("F8",screen::dismissModal).width(56).height(32)).gap(8).align(Align.CENTER).height(36),
            label(stats).height(20),label(buffers).height(20),
            label("Inter "+dev.aetherui.client.render.UiBatch.interBytes()/1048576+" MiB   ·   "+
                dev.aetherui.client.render.UiBatch.interUsers()+(ru?" слоёв":" layers")).height(20),
            list(size(),i->{
                Entry e=entry(i);
                return "  ".repeat(Math.min(e.depth,10))+i+"   "+e.name+(e.visible?"":"   –");
            },selected).height(0).grow(1),
            label(()->{
                var b=current().bounds;
                return String.format(Locale.ROOT,"%.0f × %.0f    x %.0f   y %.0f",b.w(),b.h(),b.x(),b.y());
            }).height(22),
            label(()->"Padding "+(int)current().padding+"   ·   Gap "+(int)current().gap).height(22),
            row(step("P -",-2,0),step("P +",2,0),step("G -",0,-2),step("G +",0,2)).height(36).gap(8),
            toggle(ru?"Обновления узлов":"Show repaints",dirty).height(36),
            button(ru?"Вернуть отступы":"Restore spacing",this::restore).height(36)
        ).theme(new Theme(0xff27786f,0xff24282d,0xff34393f,0xffeef1f3,0xffb3bdc8,0xff14171b))
            .padding(16).gap(8).background(0xff1b1e22,12);
    }
}
