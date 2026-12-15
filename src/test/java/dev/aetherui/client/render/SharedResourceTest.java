package dev.aetherui.client.render;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharedResourceTest {
    @Test void lifetimeIncludesAllBatchesAndRecoversFromFailedFactory(){
        AtomicInteger created=new AtomicInteger(),disposed=new AtomicInteger();
        var shared=new SharedResource<>(()->{
            if(created.getAndIncrement()==0)throw new IllegalStateException();
            return new Object();
        },o->disposed.incrementAndGet());
        assertThrows(IllegalStateException.class,shared::acquire);
        assertEquals(0,shared.references());
        Object first=shared.acquire();
        assertSame(first,shared.acquire());assertEquals(2,shared.references());
        shared.release();assertEquals(0,disposed.get());
        shared.release();assertEquals(1,disposed.get());
        assertThrows(IllegalStateException.class,shared::release);
        assertNotSame(first,shared.acquire());shared.release();assertEquals(2,disposed.get());
    }
    @Test void densityChangeRedrawsRegion(){
        var region=new GpuCanvas.Region();
        var calls=new AtomicInteger();
        for(int scale:new int[]{1,1,2,2,1}){
            var c=new GpuCanvas(40,40,scale,12);
            c.region(region,0,p->calls.incrementAndGet());
        }
        assertEquals(3,calls.get());
    }
}
