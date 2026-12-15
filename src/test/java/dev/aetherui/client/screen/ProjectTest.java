package dev.aetherui.client.screen;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ProjectTest {
    @Test void projectRoundTripAndHistory(@TempDir Path tmp)throws Exception{
        var m=new StudioModel(true);
        var first=StudioProject.snapshot(m,false,-20,0);
        var h=new StudioProject.History(first);
        m.title.set("Студия");
        var next=StudioProject.snapshot(m,true,40,4);
        var f=tmp.resolve("example.json");next.save(f);
        assertEquals(next,StudioProject.load(f));
        h.record(next);h.record(next);
        assertEquals(first,h.step(false));
        assertEquals(next,h.step(true));
        assertEquals(first,h.step(false));
        var branched=StudioProject.snapshot(m,false,0,0);
        h.record(branched);assertEquals(branched,h.step(true));
        Files.writeString(f,"{}");
        assertThrows(java.io.IOException.class,()->StudioProject.load(f));
        assertThrows(IllegalArgumentException.class,()->StudioProject.snapshot(m,true,60,0));
    }
}
