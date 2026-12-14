package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import dev.aetherui.client.ui.Ui.*;
import java.util.*;
import java.util.function.*;

final class Choice implements Control {
    private final List<Action> actions;
    private final IntPredicate selected;
    private final boolean search,multiple;
    private final Supplier<String> caption;

    Choice(List<String> labels,IntPredicate selected,IntConsumer choose,boolean search,boolean multiple,Supplier<String> caption) {
        this.selected=selected;this.search=search;this.multiple=multiple;this.caption=caption;
        var items=new ArrayList<Action>();
        for(int i=0;i<labels.size();i++) {
            int k=i;
            items.add(new Action(labels.get(k),()->choose.accept(k)));
        }
        actions=List.copyOf(items);
    }
    void open(Bounds box,Popups menus) { menus.open(box,actions,search,multiple,selected); }

    @Override public void paint(GpuCanvas c,Bounds b,int accent,boolean focus,float hover) {
        c.rect(b.x(),b.y(),b.w(),b.h(),12,GpuCanvas.mix(0xff191c30,0xff303450,hover));
        c.outline(b.x(),b.y(),b.w(),b.h(),12,1,0x29ffffff);
        c.clip(b.x()+12,b.y(),b.w()-52,b.h(),p->p.text(caption.get(),b.x()+14,b.midY(),16,false,-1));
        float x=b.x()+b.w()-23;
        c.line(x-5,b.midY()-2,x,b.midY()+3,2,0xffcccee8);
        c.line(x,b.midY()+3,x+5,b.midY()-2,2,0xffcccee8);
    }
}
