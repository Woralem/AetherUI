package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import java.util.function.*;
import static dev.aetherui.client.ui.Ui.*;

/** Native client models on top of Aether surfaces. Suppliers run only in a loaded world. */
public final class GameViews {
    private GameViews(){}
    public static Node item(Supplier<ItemStack> source,Runnable select){
        return control(new Slot(Objects.requireNonNull(source),Objects.requireNonNull(select)))
            .width(64).height(64);
    }
    /** A grid reports logical indices. Only the host can decide whether to change inventory. */
    public static Node slots(int count,int columns,IntFunction<ItemStack> read,IntConsumer select,
                             BiConsumer<Integer,Integer> move){
        if(columns<1||columns>64||count<1||count>4096)throw new IllegalArgumentException("Invalid slot grid");
        Objects.requireNonNull(read);Objects.requireNonNull(select);
        var rows=new ArrayList<Node>();
        var prefix=UUID.randomUUID()+"/";
        for(int i=0;i<count;i+=columns){
            var cells=new Node[columns];
            for(int j=0;j<columns;j++){
                int index=i+j;
                if(index>=count){cells[j]=spacer();continue;}
                Node cell=item(()->read.apply(index),()->select.accept(index)).width(0).height(0).grow(1).id("Slot "+index);
                cell.dragLabel="#"+(index+1);
                if(move!=null)cell.drag(()->prefix+index).drop(value->{
                    if(value.startsWith(prefix)){
                        int from=Integer.parseInt(value.substring(prefix.length()));
                        if(from!=index)move.accept(from,index);
                    }
                });
                cells[j]=cell;
            }
            rows.add(row(cells).gap(8).grow(1));
        }
        return column(rows.toArray(Node[]::new)).gap(8);
    }
    /** The caller owns the stream and closes it on screen removal. */
    public static Node stream(dev.aetherui.client.render.FrameStream stream){
        var panel=canvas((c,b)->{});
        panel.video=Objects.requireNonNull(stream);
        return panel;
    }
    public static Node portrait(Supplier<? extends LivingEntity> subject){
        var panel=canvas((c,b)->{});
        panel.portrait=Objects.requireNonNull(subject);
        return panel;
    }
    static void drawPortrait(GuiGraphicsExtractor gui,Node n,float mx,float my){
        LivingEntity entity=n.portrait.get();
        if(entity==null)return;
        var b=n.box;var m=gui.pose();
        int x=Math.round(m.m20()+m.m00()*b.x()),y=Math.round(m.m21()+m.m11()*b.y());
        int w=Math.round(m.m00()*b.w()),h=Math.round(m.m11()*b.h());
        if(w<2||h<2)return;
        m.pushMatrix();
        try{
            m.identity();
            Portrait.draw(gui,entity,x,y,w,h,mx,my);
        }finally{m.popMatrix();}
    }
    static final class Slot implements Control{
        final Supplier<ItemStack> source;
        final Runnable action;
        ItemStack snapshot;
        Slot(Supplier<ItemStack> source,Runnable action){this.source=source;this.action=action;}
        void sync(Node n){
            ItemStack stack=Objects.requireNonNull(source.get());
            if(snapshot!=null && ItemStack.matches(stack,snapshot))return;
            snapshot=stack.copy();
            n.tooltip=stack.isEmpty()?null:stack.getHoverName().getString();
            n.invalidate();
        }
        void draw(GuiGraphicsExtractor gui,Bounds b){
            if(snapshot==null || snapshot.isEmpty())return;
            float side=Math.min(b.w(),b.h())*.64f;
            UiScreen.drawItem(gui,snapshot,new Bounds(b.midX()-side/2,b.midY()-side/2-2,side,side));
        }
        @Override public void click(Bounds b,float x,float y){action.run();}
        @Override public boolean key(int key,boolean shift){
            if(key!=com.mojang.blaze3d.platform.InputConstants.KEY_RETURN &&
                key!=com.mojang.blaze3d.platform.InputConstants.KEY_SPACE)return false;
            action.run();return true;
        }
        @Override public void paint(GpuCanvas c,Bounds b,int accent,boolean focus,float hover){
            c.rect(b.x(),b.y(),b.w(),b.h(),8,GpuCanvas.mix(0xff25292f,0xff3a4047,hover));
            if(focus)c.outline(b.x(),b.y(),b.w(),b.h(),8,2,accent);
            if(snapshot==null||snapshot.isEmpty())return;
            if(snapshot.isBarVisible()){
                float w=Math.max(0,b.w()-16);
                c.rect(b.x()+8,b.y()+b.h()-6,w,3,1.5f,0xff101115);
                c.rect(b.x()+8,b.y()+b.h()-6,w*snapshot.getBarWidth()/13f,3,1.5f,
                    0xff000000|snapshot.getBarColor());
            }
        }
        void count(GpuCanvas c,Bounds b){
            if(snapshot==null || snapshot.getCount()<=1 || b.h()<26 || b.w()<26)return;
            String text=Integer.toString(snapshot.getCount());
            float w=GpuCanvas.measure(text,13,true)+10,x=b.x()+b.w()-w-3,y=b.y()+b.h()-21;
            c.rect(x,y,w,18,5,0xee111316);c.center(text,x+w/2,y+9,13,true,-1);
        }
    }
}
