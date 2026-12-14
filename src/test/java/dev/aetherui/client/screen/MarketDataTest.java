package dev.aetherui.client.screen;

import java.util.*;
import org.junit.jupiter.api.Test;
import static dev.aetherui.client.screen.MarketData.*;
import static org.junit.jupiter.api.Assertions.*;

class MarketDataTest {
    private final MarketData demo=MarketData.example(true);

    @Test void snapshotStaysPartial(){
        assertEquals(15,demo.lots().size());
        assertEquals(27,demo.total());
        assertNull(demo.summary().get(Period.HOUR));
        assertEquals(39.08,demo.summary().get(Period.WEEK).average());
        assertThrows(UnsupportedOperationException.class,()->demo.lots().clear());
    }
    @Test void filterIsCaseInsensitiveAndSortIsNumeric(){
        assertEquals("73 1 7",demo.filter("  SAHar",Sort.PRICE,false).getFirst().coords());
        assertEquals(1,demo.filter("45 1 -7",Sort.SELLER,false).size());
        assertFalse(demo.filter("НЕЗЕРИТ",Sort.PRICE,false).isEmpty());
        assertTrue(demo.filter("missing",Sort.AGE,false).isEmpty());
        assertEquals(27,demo.filter("",Sort.STOCK,true).getFirst().stock());
        assertEquals("1 мин",demo.filter("",Sort.AGE,false).getFirst().age(true));
    }
    @Test void conversionsKeepStockAndPrecision(){
        var l=demo.lots().getFirst();
        assertEquals(1920,l.cost(true));assertEquals(30,l.cost(false));
        assertEquals(3,l.stock());
        assertEquals("2501,12",number(39.08,64,true));
        assertEquals("40.5",number(40.50,1,false));
    }
    @Test void windowsNeverExtrapolate(){
        assertEquals(3,demo.window(24).size());
        assertEquals(18,demo.window(168).size());
        assertEquals(demo.window(168),demo.window(720));
        var first=demo.history().getFirst();
        assertThrows(IllegalArgumentException.class,()->new MarketData("a","b","c",Map.of(),
            List.of(first,first),List.of(),0));
    }
}
