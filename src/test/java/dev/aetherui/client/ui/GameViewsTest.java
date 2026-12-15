package dev.aetherui.client.ui;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

class GameViewsTest {
    @Test void slotsRouteOnlyWithinOneGrid(){
        var events=new ArrayList<String>();
        var grid=GameViews.slots(4,2,i->{throw new AssertionError("Read before world");},
            i->events.add("pick "+i),(a,b)->events.add(a+" to "+b));
        var tree=new UiTree(grid,200,200,State.of(-1),State.of(false));
        tree.press(50,50,false);tree.drag(156,156);tree.release(156,156);
        assertEquals("0 to 3",events.getFirst());
        assertSame(tree.inputs.get(3),tree.focus);
        assertTrue(tree.key(KEY_RETURN,false));
        assertEquals("pick 3",events.getLast());
        tree.inputs.getFirst().drop.accept("external");
        assertEquals(2,events.size());
        assertThrows(IllegalArgumentException.class,()->GameViews.slots(4,0,i->null,i->{},null));
    }
}
