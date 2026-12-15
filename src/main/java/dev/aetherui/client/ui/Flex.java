package dev.aetherui.client.ui;

import dev.aetherui.client.ui.Ui.*;

/** Single-line flex layout. Nested rows and columns, weighted free space, proportional shrink. */
public final class Flex {
    private Flex() {}
    public static void layout(Node parent, Bounds area) {
        if(parent.offsetX!=0||parent.offsetY!=0)
            area=new Bounds(area.x()+parent.offsetX,area.y()+parent.offsetY,area.w(),area.h());
        parent.box = area;
        int count = 0;
        for(Node n:parent.children)if(n.displayed) count++;
        if (count == 0) return;
        float pad = Math.min(Math.min(area.w(), area.h())/2,parent.padding);
        if(parent.minCell>0 || parent.wrap){
            rows(parent,new Bounds(area.x()+pad,area.y()+pad,area.w()-pad*2,area.h()-pad*2),count);
            return;
        }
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
    private static void rows(Node p,Bounds b,int count){
        Node[] children=p.children.stream().filter(n->n.displayed).toArray(Node[]::new);
        boolean grid=p.minCell>0;
        int cols=grid?Math.clamp((int)((b.w()+p.gap)/(p.minCell+p.gap)),1,count):count;
        float track=grid?(b.w()-(cols-1)*p.gap)/cols:0;
        int[] ends=new int[count];
        int lines=0;
        for(int i=0;i<count;){
            int start=i;
            float width=0;
            while(i<count && i-start<cols){
                float next=width+(i>start?p.gap:0)+children[i].width;
                if(!grid && i>start && next>b.w())break;
                width=next;i++;
            }
            ends[lines++]=i;
        }
        float gy=lines==1?0:Math.min(p.gap,b.h()/(lines-1));
        float height=(b.h()-gy*(lines-1))/lines;
        for(int line=0,i=0;line<lines;line++){
            float y=b.y()+line*(height+gy),x=b.x(),fixed=0,weight=0;
            int end=ends[line];
            for(int j=i;j<end;j++){fixed+=children[j].width;weight+=children[j].grow;}
            float free=Math.max(0,b.w()-(end-i-1)*p.gap-fixed);
            for(;i<end;i++){
                Node n=children[i];
                float width=grid?track:Math.min(b.w(),n.width+(weight==0?0:free*n.grow/weight));
                float h=n.height==0?height:Math.min(height,n.height);
                float dy=switch(p.align){case END->height-h;case CENTER->(height-h)/2;default->0;};
                layout(n,new Bounds(x,y+dy,width,h));
                x+=width+p.gap;
            }
        }
    }
}
