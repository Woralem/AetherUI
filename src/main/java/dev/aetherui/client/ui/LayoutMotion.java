package dev.aetherui.client.ui;

import dev.aetherui.client.ui.Ui.*;
import java.util.*;

/** Interpolate the same logical bounds used by painting, focus and hit tests. */
final class LayoutMotion {
    private final List<Item> items=new ArrayList<>();
    private Bounds area;
    private final Node root;
    private boolean hasVisibility;
    Spring spring;
    private static final class Item {
        final Node node;
        final Item parent;
        final Spring.Value progress=new Spring.Value(1),alpha=new Spring.Value(1);
        Bounds from,target;
        Item(Node n,Item p) {node=n;parent=p;}
        boolean displayed(){return (parent==null||parent.node.displayed) && (node.visible==null || node.visible.get());}
    }
    LayoutMotion(Node root,Bounds bounds) {
        this.root=root;visit(root,null);
        for(var i:items){
            i.node.displayed=i.displayed();
            i.node.opacity=i.node.displayed?1:0;
            i.alpha.snap(i.node.opacity);
        }
        layout(bounds,false);
    }
    private void visit(Node n,Item parent) {
        var i=new Item(n,parent);items.add(i);
        n.parent=parent==null?null:parent.node;
        hasVisibility|=n.visible!=null;
        for(var child:n.children)visit(child,i);
    }
    Bounds area(){return area;}
    void layout(Bounds bounds,boolean animate) {
        area=bounds;
        for(var i:items)i.from=i.node.box;
        Flex.layout(root,bounds);
        for(var i:items) {
            i.target=i.node.box;
            if(animate && spring!=null && i.node.displayed && !i.from.equals(i.target)
                && i.from.w()>0 && i.from.h()>0 && i.node.opacity>0) {
                i.progress.snap(0);i.node.box=i.from;
            } else i.progress.snap(1);
        }
    }
    boolean update(double seconds,boolean effects) {
        boolean changed=false;
        if(hasVisibility) for(var i:items) {
            boolean show=i.displayed();
            if(show!=i.node.displayed){ i.node.displayed=show;changed=true; }
        }
        if(changed)layout(area,effects);
        if(spring==null && !changed)return false;
        for(var i:items) {
            Node n=i.node;
            float goal=n.displayed?1:0;
            if(!effects||spring==null) {
                changed|=n.opacity!=goal || !n.box.equals(i.target);
                i.alpha.snap(goal);i.progress.snap(1);n.opacity=goal;n.box=i.target;
                continue;
            }
            if(i.alpha.advance(Spring.SMOOTH,goal,seconds)) {
                n.opacity=Math.clamp(i.alpha.get(),0,1);changed=true;
            }
            if(i.progress.advance(spring,1,seconds)) {
                float p=i.progress.get();
                var a=i.from;var b=i.target;
                n.box=p==1?b:new Bounds(a.x()+(b.x()-a.x())*p,a.y()+(b.y()-a.y())*p,
                    Math.max(0,a.w()+(b.w()-a.w())*p),Math.max(0,a.h()+(b.h()-a.h())*p));
                changed=true;
            }
        }
        return changed;
    }
}
