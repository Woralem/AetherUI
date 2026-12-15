package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import dev.aetherui.client.ui.Ui.*;
import java.util.ArrayList;
import java.util.List;

/** A node owns its commands and its State read set, independent of the parent or siblings. */
final class DirtyRegions {
    private final List<Part> parts=new ArrayList<>();
    void add(Node n) { if(n.kind!=Kind.SPACE) parts.add(new Part(n,parts.size())); }
    boolean changed() {
        for(Part p:parts)
            if(p.node.opacity>0 && (p.version!=p.node.version || p.reads.changed() || !p.node.box.equals(p.box))) return true;
        return false;
    }
    void paint(GpuCanvas c, UiTree tree, State<Integer> accent, boolean caret) {
        for(Part p:parts) p.draw(c,tree,accent,caret);
    }
    private static final class Part {
        final Node node;
        final GpuCanvas.Region region=new GpuCanvas.Region();
        final State.Reads reads=new State.Reads();
        long revision,version;
        Bounds box;
        int flags,row,start,end;
        float hover,thumb,lift;
        final String id;
        Part(Node node,int index) { this.node=node;id=node.id==null?node.kind+" "+index:node.id; }

        void draw(GpuCanvas c,UiTree tree,State<Integer> accent,boolean caret) {
            Node n=node;
            if(n.opacity<=0)return;
            int mode=(n==tree.focus?1:0) | (n==tree.pressed?2:0) | (n==tree.hot?4:0)
                | (caret && n==tree.focus ? 8:0) | (n==tree.focus && tree.keyboardFocus ? 16:0);
            boolean edit=n.edit!=null && (start!=n.edit.anchor || end!=n.edit.caret);
            if(!n.box.equals(box) || flags!=mode || n.version!=version || row!=n.hoverRow ||
                hover!=n.hover.value() || lift!=n.lift.get() || thumb!=n.thumb.value() || edit || reads.changed()) {
                box=n.box; flags=mode; row=n.hoverRow; version=n.version;
                hover=n.hover.value(); thumb=n.thumb.value(); lift=n.lift.get();
                if(n.edit!=null) { start=n.edit.anchor; end=n.edit.caret; }
                revision++;
            }
            if(n.opacity<1)c.layer(0,0,n.opacity,layer->paint(layer,tree,n,accent,caret));
            else paint(c,tree,n,accent,caret);
        }
        private void paint(GpuCanvas c,UiTree tree,Node n,State<Integer> accent,boolean caret) {
            c.region(region,revision,part->{
                n.paints++;
                if(tree.markChanges)n.lastPaint=System.nanoTime();
                boolean measure=tree.profiler!=null && tree.profiler.enabled();
                long start=measure?System.nanoTime():0;
                reads.track(()->{
                    Node parent=n;
                    while(parent!=null && parent.theme==null)parent=parent.parent;
                    Theme theme=parent==null?Theme.global():parent.theme.get();
                    int color=n.interactive()?(parent==null && accent.get()!=Theme.IRIS.accent()?accent.get():theme.accent()):0;
                    Widgets.paint(part,tree,n,color,caret,theme);
                });
                if(measure)tree.profiler.paint(id,System.nanoTime()-start);
            });
        }
    }
}
