package dev.aetherui.client.ui;

import dev.aetherui.client.render.*;
import dev.aetherui.client.ui.Ui.*;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static dev.aetherui.client.ui.Ui.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

class MotionTest {
    @Test void pointerMovesWithinControlAndExitsOnce(){
        var hits=new java.util.ArrayList<Integer>();
        var n=control(new Control(){
            public void paint(GpuCanvas c,Bounds b,int ink,boolean focused,float hover){}
            public boolean pointer(Bounds b,float x,float y,boolean inside){
                int i=inside?(int)x/10:-1;
                if(!hits.isEmpty()&&hits.getLast()==i)return false;
                hits.add(i);return true;
            }
        });
        var tree=new UiTree(n,120,40,State.of(-1),State.of(false));
        tree.update(10,5,1);tree.update(11,5,2);
        tree.update(20,5,3);tree.update(130,5,4);tree.reset();
        assertEquals(java.util.List.of(1,2,-1),hits);
        assertEquals(3,n.version);
    }
    @Test void timelineCarriesExcessTimeAcrossStepsAndLoops(){
        var t=new Timeline(0).to(1,1,Timeline.Curve.LINEAR).hold(.5).to(0,1,Timeline.Curve.SMOOTH).loop();
        t.advance(1.2);assertEquals(1,t.get());
        t.advance(.8);assertEquals(.5f,t.get());
        t.advance(5.75);assertEquals(.25f,t.get());
        t.restart();assertEquals(0,t.get());
        assertThrows(IllegalArgumentException.class,()->t.hold(-1));
    }
    @Test void analyticalSpringsPreserveVelocityAndSettle(){
        for(var spring:new Spring[]{Spring.SMOOTH,Spring.BOUNCY}){
            var a=new Spring.Value(0);var b=new Spring.Value(0);
            a.advance(spring,1,.125);
            for(int i=0;i<15;i++)b.advance(spring,1,1.0/120);
            assertEquals(a.get(),b.get(),.00001);
            a.advance(spring,0,.02);
            b.advance(spring,0,.01);b.advance(spring,0,.01);
            assertEquals(a.get(),b.get(),.00001);
            a.advance(spring,0,3);assertFalse(a.advance(spring,0,.03));
        }
        assertThrows(IllegalArgumentException.class,()->new Spring(2,0));
    }
    @Test void responsiveMotionAndHitTesting(){
        var clicks=new AtomicInteger();
        var a=button("A",()->{}).grow(1);var b=button("B",clicks::incrementAndGet).grow(1);
        var root=row(a,b).stackBelow(420).gap(10);
        var effects=State.of(true);
        var tree=new UiTree(root,600,200,State.of(-1),effects);
        tree.layout.spring=Spring.SMOOTH;
        tree.update(-1,-1,1);
        tree.layout.layout(new Bounds(0,0,330,200),true);
        assertTrue(tree.update(-1,-1,65000001));
        assertTrue(b.box.x()>0&&b.box.x()<305);
        tree.press(b.box.midX(),b.box.midY(),false);tree.release(b.box.midX(),b.box.midY());
        assertEquals(1,clicks.get());
        effects.set(false);tree.update(-1,-1,80000001);
        assertEquals(0,b.box.x());assertEquals(105,b.box.y());
        assertEquals(330,b.box.w());
    }
    @Test void hiddenControlsReleaseFocusAndReflow(){
        var flag=State.of(true);
        var a=button("A",()->{}).visibleWhen(flag);
        var b=button("B",()->{});
        var tree=new UiTree(column(a,b).gap(10),360,240,State.of(-1),State.of(true));
        tree.layout.spring=Spring.SMOOTH;
        tree.update(-1,-1,1);tree.key(KEY_TAB,false);assertSame(a,tree.focus);
        flag.set(false);tree.update(-1,-1,50000001);
        assertNull(tree.focus);assertTrue(a.opacity>0&&a.opacity<1);
        tree.key(KEY_TAB,false);assertSame(b,tree.focus);
        for(int i=1;i<=20;i++)tree.update(-1,-1,50000001L+50000000L*i);
        assertEquals(0,b.box.y());assertEquals(0,a.opacity);
        flag.set(true);tree.update(-1,-1,1100000001);assertTrue(a.displayed);
    }
    @Test void hotReloadIsAtomic(@TempDir Path dir) throws Exception {
        var path=dir.resolve("ui.properties");var live=new Theme.Live(path,Theme.IRIS);
        assertEquals(Theme.IRIS,live.state().get());
        Files.writeString(path,"accent=#ff336688\npanel=#315078\n");
        assertTrue(live.reload());var good=live.state().get();
        assertEquals(0x88ff3366,good.accent());assertEquals(0xff315078,good.panel());
        assertEquals(Theme.IRIS.text(),good.text());
        Files.writeString(path,"accent=#bad");assertFalse(live.reload());
        assertSame(good,live.state().get());assertFalse(live.error().isBlank());
        Files.writeString(path,"accent=#654321");assertTrue(live.reload());assertEquals("",live.error());
    }
    @Test void profilerRecordsDirtyRegionsAndRollsOver(){
        try(var batch=new UiBatch(300,180)) {
            var meter=new UiProfiler(batch);meter.enabled(true);
            var theme=State.of(Theme.IRIS);
            var tree=new UiTree(column(label("X").id("sample")).theme(theme),300,180,State.of(-1),State.of(true));
            tree.profiler=meter;
            tree.update(-1,-1,1);MeshTest.paint(tree::paint);MeshTest.paint(tree::paint);
            theme.set(Theme.LAGOON);assertTrue(tree.update(-1,-1,2));MeshTest.paint(tree::paint);
            for(int i=0;i<130;i++)meter.record(i*1_000_000L);
            var result=meter.snapshot();
            assertEquals(120,result.frames());assertEquals(70,result.medianMs());assertEquals(124,result.p95Ms());
            assertEquals(2,result.components().stream().filter(c->c.name().equals("sample")).findFirst().orElseThrow().paints());
            meter.reset();assertEquals(0,meter.snapshot().frames());
        }
    }
    @Test void roundTripColorMath(){
        float[] hsv=new float[3];
        for(int value=0;value<0xffffff;value+=1543){
            ColorPicker.toHsv(value,hsv);
            assertEquals(value,ColorPicker.fromHsv(hsv[0],hsv[1],hsv[2])&0xffffff);
        }
    }
}
