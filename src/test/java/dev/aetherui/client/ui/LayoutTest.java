package dev.aetherui.client.ui;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static dev.aetherui.client.ui.Ui.*;

class LayoutTest {
    @Test void gridAndWrap(){
        var a=label("a").width(90);var b=label("b").width(90);var c=label("c").width(190);
        var grid=grid(100,a,b,c).gap(8);
        Flex.layout(grid,new Bounds(0,0,208,120));
        assertEquals(100,a.bounds().w());assertEquals(64,c.bounds().y());
        Flex.layout(grid,new Bounds(0,0,207,120));
        assertEquals(0,b.bounds().x());
        Flex.layout(row(a,b,c).wrap().gap(8),new Bounds(0,0,192,120));
        assertEquals(98,b.bounds().x());assertEquals(64,c.bounds().y());
    }
    @Test void derivedStateBindsEveryConsumer(){
        var v=State.of(3);var computed=State.derived(()->v.get()*2);
        var a=new State.Reads();var b=new State.Reads();
        a.track(computed::get);b.track(computed::get);
        v.update(x->x+1);assertTrue(a.changed());assertTrue(b.changed());assertEquals(8,computed.get());
    }
    @Test void settingsAreAtomic(@TempDir Path tmp)throws Exception{
        var form=new SettingsForm(SettingsForm.Option.flag("flag","On",false),SettingsForm.Option.range("n","N",0,100,40));
        var p=new Properties();p.setProperty("flag","true");p.setProperty("n","101");
        assertThrows(IllegalArgumentException.class,()->form.load(p));assertFalse(form.flag("flag").get());
        assertEquals(form.values(),SettingsForm.parse(form.schema()).values());
        form.save(tmp.resolve("sub/test.properties"));assertTrue(Files.exists(tmp.resolve("sub/test.properties")));
        var file=tmp.resolve("schema.json");
        Files.writeString(file,"invalid");
        var live=new SettingsForm.Live(file,5);
        assertSame(form,live.poll(form));assertFalse(live.error().get().isEmpty());
    }
}
