package dev.aetherui.client.ui;

import dev.aetherui.client.render.MeshTest;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

class VirtualTableTest{
    @Test void readsOnlyVisibleRowsAndHandlesEnd(){
        var reads=new AtomicInteger();
        var selected=State.of(-1);
        var table=new VirtualTable(List.of("id","name"),new VirtualTable.Rows(){
            public int size(){return Integer.MAX_VALUE;}
            public String cell(int i,int col){reads.incrementAndGet();return ""+i;}
        },selected);
        var b=new Ui.Bounds(0,0,512,356);
        MeshTest.paint(c->table.paint(c,b,-1,false,0));
        assertEquals(20,reads.get());
        table.key(KEY_END,false);table.key(KEY_PAGEDOWN,false);
        assertEquals(Integer.MAX_VALUE-1,selected.get());
        assertEquals(Integer.MAX_VALUE-10,table.first());
        MeshTest.paint(c->table.paint(c,b,-1,false,0));assertEquals(40,reads.get());
        table.key(KEY_HOME,false);assertEquals(0,table.first());
        table.press(b,510,355);table.drag(b,510,356);
        assertEquals(Integer.MAX_VALUE-10,table.first());
    }
    @Test void chartPointSelection(){
        var index=State.of(0);
        var node=Components.lineChart(()->new double[]{1,4,9},State.of(-1),index);
        var tree=new UiTree(node,400,240,State.of(-1),State.of(false));
        tree.press(200,100,false);tree.release(200,100);
        assertEquals(1,index.get());tree.key(KEY_END,false);assertEquals(2,index.get());
        tree.key(KEY_HOME,false);assertEquals(0,index.get());
    }
}
