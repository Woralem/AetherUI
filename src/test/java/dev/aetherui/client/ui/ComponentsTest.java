package dev.aetherui.client.ui;

import dev.aetherui.client.render.MeshTest;
import dev.aetherui.client.render.UiImage;
import dev.aetherui.client.ui.Ui.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static dev.aetherui.client.ui.Ui.*;
import static dev.aetherui.client.ui.Components.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

class ComponentsTest {
    @Test void segmentsNavigateByMouseAndKeyboard(){
        var index=State.of(0);
        var tree=mount(segments(index,"A","B","C"));
        click(tree,560,12);assertEquals(2,index.get());
        tree.key(KEY_RIGHT,false);assertEquals(0,index.get());
        tree.key(KEY_LEFT,false);assertEquals(2,index.get());
        assertThrows(IllegalArgumentException.class,()->segments(index));
    }
    @Test void lineStopsOutsideEachMarker() {
        var t=mount(chart(()->Plot.LINE,()->new double[]{1,1,1},State.of(0xff815bf5)));
        MeshTest.checkLineMarkers(t::paint);
    }
    private UiTree mount(Node n) {return new UiTree(n,600,460,State.of(0xff9871ff),State.of(true));}
    private void click(UiTree t,int x,int y) { t.press(x,y,false);t.release(x,y); }
    @Test void dirtyNodesAndIndependentReadSets() {
        var first=new AtomicInteger();var second=new AtomicInteger();
        var text=State.of("A");
        var tree=mount(column(canvas((c,b)->{first.incrementAndGet();c.text(text.get(),10,16,16,false,-1);}).height(100),
            canvas((c,b)->{second.incrementAndGet();c.circle(50,118,10,-1);}).height(100)));
        tree.update(-1,-1,0);
        MeshTest.paint(tree::paint);
        for(int i=0;i<50;i++) {
            text.set("label"+i);assertTrue(tree.update(-1,-1,1000L+i));MeshTest.paint(tree::paint);
        }
        assertEquals(51,first.get());assertEquals(1,second.get());
        assertFalse(tree.update(-1,-1,4567));
    }
    @Test void menusComboAndMultiSelect() {
        var select=State.of(0);
        var many=State.<Set<Integer>>of(Set.of());
        var names=List.of("Alfa","Bravo","Delta");
        var t=mount(column(dropdown(names,select),comboBox(names,select),multiSelect(names,many)));
        click(t,100,12);assertTrue(t.popups.active());
        t.key(KEY_DOWN,false); t.key(KEY_RETURN,false);assertEquals(1,select.get());
        click(t,100,65);assertTrue(t.type("elt"));t.key(KEY_RETURN,false);
        assertEquals(2,select.get());assertFalse(t.popups.active());
        click(t,100,112);t.key(KEY_RETURN,false);t.key(KEY_DOWN,false);t.key(KEY_RETURN,false);
        assertEquals(Set.of(0,1),many.get());assertTrue(t.popups.active());
        t.key(KEY_ESCAPE,false);assertFalse(t.popups.active());
    }
    @Test void modalCapturesInputAndContextActions() {
        var n=new AtomicInteger();
        var t=mount(button("Target",n::incrementAndGet).context(new Action("Add",()->n.addAndGet(2))));
        t.popups.confirm("Confirm",()->n.addAndGet(3));
        click(t,10,10);assertEquals(0,n.get());
        t.key(KEY_RIGHT,false);t.key(KEY_RETURN,false);assertEquals(3,n.get());
        assertTrue(t.context(100,100));t.key(KEY_RETURN,false);assertEquals(5,n.get());
        t.popups.toast("Done");assertTrue(t.update(-1,-1,System.nanoTime()));
    }
    @Test void dragDropOrClickNotBoth() {
        var result=State.of("");
        var t=mount(column(button("A",()->result.set("click")).drag(()->"payload"),button("B",()->{}).drop(result::set)));
        t.press(20,20,false); t.drag(75,75); t.release(75,75);
        assertEquals("payload",result.get());
        click(t,20,20);assertEquals("click",result.get());
    }
    @Test void tableSearchAndStableNumericSort() {
        var query=State.of("");
        var id=State.of(-1);
        var table=new DataTable(List.of("Name","Order"),
            List.of(List.of("Ирис","11"),List.of("Alfa","2"),List.of("Ива","11")),query,id);
        table.sortBy(1,false);assertEquals(1,table.sourceRow(0));
        assertEquals(0,table.sourceRow(1));assertEquals(2,table.sourceRow(2));
        query.set("ив");assertEquals(1,table.matches());
        table.click(new Bounds(0,0,300,120),100,45);assertEquals(2,id.get());
    }
    @Test void hsvRgbHexAndAlpha() {
        assertEquals(0xdd123456,ColorPicker.parse("#123456dd"));
        assertEquals("#123456DD",ColorPicker.hex(0xdd123456));
        assertEquals(0xff00ff00,ColorPicker.parse("00ff00"));
        var value=State.of(0xffff0000);
        var c=new ColorPicker(value);
        var b=new Bounds(0,0,408,410);
        c.press(b,142,230);assertEquals(0xff00ff00,value.get());
        c.press(b,42,382);assertEquals(0x0000ff00,value.get());
        c.press(b,342,80);assertEquals(0x00ffff00,value.get());
        c.press(b,155,23);c.type("FF11AA");c.key(KEY_RETURN,false);
        assertEquals(0xffff11aa,value.get());
    }
    @Test void chartSwitchNavigationAndImagePanZoom() {
        var page=State.of(0);
        var chart=chart(()->Plot.values()[page.get()],()->new double[]{1,2,5},State.of(0xff815bf5));
        var t=mount(column(tabs(List.of("A","B","C"),page),chart,markdown("# Title\n- **bold** and `code`")));
        for(int i=0;i<3;i++) {
            click(t,100+i*200,22);assertEquals(i,page.get()); MeshTest.paint(t::paint);
        }
        var viewer=new ImageView(new UiImage(1,1,new byte[4]));
        var b=new Bounds(0,0,500,350);
        viewer.wheel(b,120,50,100);assertEquals(16,viewer.zoom());
        viewer.press(b,30,20);viewer.drag(b,150,20);viewer.key(KEY_HOME,false);assertEquals(1,viewer.zoom());
    }
}
