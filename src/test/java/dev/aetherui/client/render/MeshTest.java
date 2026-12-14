package dev.aetherui.client.render;

import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class MeshTest {
    public static void checkLineMarkers(Consumer<GpuCanvas> painter) {
        var c=new GpuCanvas(600,460,1,16);
        painter.accept(c);
        var strokes=c.commands.stream().filter(q->q.tag()>>>20==7).toList();
        var dots=c.commands.stream().filter(q->q.topColor()==0xfff1eaff).toList();
        assertEquals(3,dots.size());
        assertEquals(2,strokes.size());
        for(int i=0;i<2;i++) {
            var line=strokes.get(i);
            assertTrue(line.x()>dots.get(i).right());
            assertTrue(line.right()<dots.get(i+1).x());
            assertTrue(c.commands.indexOf(line)<c.commands.indexOf(dots.getFirst()));
        }
    }
    public static void paint(Consumer<GpuCanvas> painter) {
        try (var batch=new UiBatch(400,200)) { batch.prepare(1,1,painter); }
    }

    @Test void atlasMetricsAndMeshCache() {
        assertTrue(GpuCanvas.measure("Привет",20,true)>45);
        assertNotSame(GlyphAtlas.INSTANCE.at(1,'?'),GlyphAtlas.INSTANCE.at(1,'я'));
        var calls=new AtomicInteger();
        try(var batch=new UiBatch(400,200)) {
            Consumer<GpuCanvas> paint=c->{
                calls.incrementAndGet();
                c.clip(0,0,20,40,q->q.rect(30,0,10,10,2,-1));
                c.rect(0,0,300,120,22,0xffffffff);
            };
            for(int i=0;i<5000;i++) batch.prepare(1,3,paint);
            assertEquals(1,calls.get());assertEquals(1,batch.stats().quads());
            batch.prepare(1.5f,3,paint);
            batch.prepare(1.5f,4,paint);
            assertEquals(3,calls.get());
        }
    }
}
