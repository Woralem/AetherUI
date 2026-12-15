package dev.aetherui.client.ui;

import dev.aetherui.client.render.UiWindow;
import dev.aetherui.client.render.MeshTest;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.aetherui.client.ui.Ui.*;

class MenuTest {
    @Test void builderValidatesSizesAndBindsPalette(){
        var menu=Aether.menu("Tools",420,320).window(new UiWindow(420,320));
        assertThrows(IllegalArgumentException.class,()->menu.window(new UiWindow(421,320)));
        assertThrows(IllegalArgumentException.class,()->menu.minWidth(421));
        var palette=State.of(Theme.GRAPHITE);
        var node=button("OK",()->{}).id("apply");
        var root=menu.theme(palette).panel(column(node));
        var tree=new UiTree(root,420,320,State.of(Theme.IRIS.accent()),State.of(false));
        assertEquals(24,node.bounds().x());
        assertTrue(tree.focusOn("apply"));
        assertTrue(tree.keyboardFocus);
        assertFalse(tree.focusOn("absent"));
        tree.update(-1,-1,1);MeshTest.paint(tree::paint);
        palette.set(Theme.LAGOON);assertTrue(tree.update(-1,-1,2));
        MeshTest.paint(tree::paint);
        node.primary();assertTrue(tree.update(-1,-1,3));
    }
    @Test void hiddenControlsCannotCaptureFocus(){
        var tree=new UiTree(column(field("",State.of("")).id("query").visibleWhen(State.of(false))),
            320,240,State.of(-1),State.of(true));
        assertFalse(tree.focusOn("query"));assertNull(tree.focus);
    }
}
