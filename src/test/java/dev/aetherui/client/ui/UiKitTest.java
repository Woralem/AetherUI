package dev.aetherui.client.ui;

import dev.aetherui.client.ui.Ui.*;
import dev.aetherui.client.render.MeshTest;
import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static dev.aetherui.client.ui.Ui.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

class UiKitTest {
    @Test void deleteWholeGraphemes(){
        var v=State.of("xе́👩‍💻");
        var e=new LineEdit(v);
        e.erase(-1);assertEquals("xе́",v.get());
        e.erase(-1);assertEquals("x",v.get());
    }
    static UiTree mount(Node n) { return new UiTree(n,400,200,State.of(0xff5680ef),State.of(true)); }

    @Test void layoutAndBoundedShrink() {
        Node a=label("A").width(60), b=spacer(), c=spacer().grow(2);
        var root=row(a,b,c).padding(10).gap(10).align(Align.CENTER);
        mount(root);
        assertEquals(60,a.bounds().w());
        assertEquals(100,b.bounds().w());
        assertEquals(200,c.bounds().w());
        assertEquals(87,a.bounds().y());
        for(int w=1;w<800;w++) {
            Flex.layout(root,new Bounds(0,0,w,100));
            assertTrue(c.box.x()+c.box.w()<=w+.001);
            assertTrue(a.box.w()>=0 && b.box.w()>=0 && c.box.w()>=0);
        }
        assertThrows(IllegalArgumentException.class, () -> mount(row(a,a)));
    }

    @Test void stateOnlyInvalidatesReaders() {
        var text=State.of("Меню");
        var other=State.of(42);
        var select=State.of(true);
        UiTree ui=mount(column(label(() -> select.get() ? text.get() : other.get().toString())));
        assertTrue(ui.update(0,0,0));
        MeshTest.paint(ui::paint);
        text.set("Меню"); other.set(3);
        assertFalse(ui.update(0,0,1));
        text.set("Кнопка");
        assertTrue(ui.update(0,0,2));
        select.set(false); MeshTest.paint(ui::paint);
        text.set("Скрыто");
        assertFalse(ui.update(0,0,3));
        other.set(4);
        assertTrue(ui.update(0,0,4));
    }

    @Test void listOnlyVisitsVisibleRowsAndHasKeyboardNavigation() {
        var selection=State.of(-1);
        var visits=new AtomicInteger();
        var list=list(100_000,i->{ visits.incrementAndGet(); return "Строка " + i; },selection);
        var tree=mount(list);
        tree.update(-1,-1,0);
        MeshTest.paint(tree::paint);
        assertEquals(5,visits.get());
        tree.press(11,44,false); tree.release(11,44);
        assertEquals(1,selection.get());
        tree.key(KEY_END,false);
        assertEquals(99_999,selection.get());
        assertEquals(list.maxScroll(),list.scrollTarget);
        assertTrue(tree.wheel(70,120,1));
        assertTrue(list.scrollTarget<list.maxScroll());
        tree.press(397,12,false);
        tree.drag(398,195);tree.release(398,195);
        assertEquals(list.maxScroll(),list.thumb.value());
        MeshTest.paint(tree::paint);
        assertEquals(10,visits.get());
    }

    @Test void lineEditorSelectionAndUnicode() {
        var text=State.of("я😀й");
        var e=new LineEdit(text);
        e.move(-1,false);
        e.move(-1,true);
        assertEquals("😀",e.selected());
        e.insert("е\n"); assertEquals("яей",text.get());
        e.erase(-1); assertEquals("яй",text.get());
        e.all(); e.insert("п".repeat(900)); assertEquals(256,e.caret);
        text.set("Test"); assertEquals("Test",e.sync()); assertEquals(4,e.caret);
    }

    @Test void focusDragCaptureAndEasing() {
        var value=State.of(11);var flag=State.of(false);
        var tree=mount(column(slider(0,100,value),toggle("Тема",flag)));
        tree.press(190,16,false);tree.drag(800,30);tree.release(800,30);
        assertEquals(100,value.get());
        tree.press(16,54,false);tree.release(16,4);assertFalse(flag.get());
        tree.key(KEY_SPACE,false);assertTrue(flag.get());
        tree.key(KEY_TAB,true);tree.key(KEY_HOME,false);assertEquals(0,value.get());
        Motion a=new Motion(0,.1f), b=new Motion(0,.1f);
        a.advance(1,.1);
        for(int i=0;i<10;i++) b.advance(1,.01);
        assertEquals(.5,a.value(),.0001);assertEquals(a.value(),b.value(),.0001);
    }
}
