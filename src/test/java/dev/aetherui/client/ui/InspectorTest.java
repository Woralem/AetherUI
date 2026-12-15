package dev.aetherui.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.aetherui.client.ui.Ui.*;

class InspectorTest{
    @Test void liveBoundsReflowAndRestore(){
        var root=column(label(()->{throw new AssertionError("Inspected content");}).id("Title"),
            button("Go",()->{})).gap(4).offset(2,3);
        var tree=new UiTree(root,320,200,State.of(-1),State.of(false));
        var view=new UiInspector(tree);
        assertEquals(3,view.size());
        assertEquals("Title",view.entry(1).name());
        assertEquals(33,view.entry(2).bounds().y());
        view.spacing(0,12,8);
        assertEquals(49,view.entry(2).bounds().y());
        assertEquals(14,view.entry(2).bounds().x());
        assertThrows(IllegalArgumentException.class,()->view.spacing(0,8,Float.NaN));
        assertEquals(12,view.entry(0).padding());
        view.restore();
        assertEquals(33,view.entry(2).bounds().y());
        view.highlightChanges(true);assertTrue(tree.markChanges);
        assertTrue(view.refresh(1));assertFalse(view.refresh(2));
    }
}
