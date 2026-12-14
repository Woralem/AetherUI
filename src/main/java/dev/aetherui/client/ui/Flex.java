package dev.aetherui.client.ui;

import dev.aetherui.client.ui.Ui.*;

/** Single-line flex layout. Nested rows and columns, weighted free space, proportional shrink. */
public final class Flex {
    private Flex() {}
    public static void layout(Node parent, Bounds area) {
        parent.box = area;
        int count = 0;
        for(Node n:parent.children)if(n.displayed) count++;
        if (count == 0) return;
        float pad = Math.min(Math.min(area.w(), area.h())/2,parent.padding);
        boolean stack=parent.kind==Kind.ROW && area.w()-2*pad<parent.stackBelow;
        boolean row = parent.kind == Kind.ROW && !stack;
        float main = (row ? area.w() : area.h()) - 2*pad;
        float cross = (row ? area.h() : area.w()) - 2*pad;
        float gap = count <= 1 ? 0 : Math.min(parent.gap, main/(count-1));
        float free = Math.max(0, main-gap*(count-1)), fixed = 0, weight = 0;
        for (Node n : parent.children) {
            if(!n.displayed) continue;
            fixed += row ? n.width : n.height;
            weight += n.grow;
        }
        float shrink = fixed <= free ? 1 : free/fixed;
        float extra = weight > 0 ? Math.max(0,free-fixed)/weight : 0;
        float cursor = pad;
        for (Node n : parent.children) {
            if(!n.displayed) continue;
            float size = (row ? n.width : n.height)*shrink + extra*n.grow;
            float desired = row ? n.height : stack?0:n.width;
            float side = desired > 0 ? Math.min(desired,cross) : cross;
            float offset = pad + switch (parent.align) {
                case CENTER -> (cross-side)*.5f;
                case END -> cross-side;
                default -> 0;
            };
            layout(n, row ? new Bounds(area.x()+cursor,area.y()+offset,size,side)
                          : new Bounds(area.x()+offset,area.y()+cursor,side,size));
            cursor += size + gap;
        }
    }
}
