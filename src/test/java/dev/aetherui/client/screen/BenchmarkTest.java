package dev.aetherui.client.screen;
import dev.aetherui.client.render.UiBatch;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BenchmarkTest {
    @Test void detectsLastFiveSecondsAtThirty(){
        long[] frames=new long[650];
        java.util.Arrays.fill(frames,0,500,10_000_000);
        java.util.Arrays.fill(frames,500,650,33_333_333);
        assertEquals(100,BenchmarkScreen.halfFps(frames,650,false),.001);
        assertEquals(30,BenchmarkScreen.halfFps(frames,650,true),.001);
    }
    @Test void slowestOnePercentIsNotPercentileFps(){
        long[] f=new long[200];
        java.util.Arrays.fill(f,10000000);
        f[10]=20000000;f[93]=30000000;
        var stats=new UiBatch.GpuStats(0,0,0,0,0,0,0,0,0);
        var r=BenchmarkScreen.summarize(f,f,200,stats,stats);
        assertEquals(40,r.low(),.0001);assertEquals(10,r.p95());assertEquals(20,r.p99());
        assertEquals(200/2.03,r.fps(),.0001);
    }
}
