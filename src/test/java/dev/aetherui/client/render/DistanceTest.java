package dev.aetherui.client.render;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DistanceTest {
    @Test void sectorsKeepSmallIntervalsAndShareTheirBoundaryEvenWhenClipped() {
        var c=new GpuCanvas(420,420,1,4);
        c.sector(210,210,180,40,0,.005,-1);
        c.clip(210,0,70,94,p->p.sector(210,210,180,40,.005,.8,-1));
        c.sector(210,210,180,40,.8,.8,-1);
        c.sector(210,210,180,40,.8,1,-1);
        assertEquals(3,c.count());
        int boundary=0;
        for(var q:c.commands) {
            assertEquals(11,q.tag()>>>20);
            int start=(((int)q.u()>>>12)<<5) | ((q.tag()>>>5)&31);
            int end=(((int)q.v()>>>12)<<5) | (q.tag()&31);
            assertEquals(boundary,start);
            assertTrue(end>start);
            boundary=end;
        }
        assertEquals(131071,boundary);
        assertTrue(c.commands.getFirst().right()-c.commands.getFirst().x()<12);
        assertTrue(c.commands.get(1).bottom()<=94);
    }

    @Test void completeArcHasNoAngularCutAndShadowIsCentredAtZeroOffset() {
        var c=new GpuCanvas(400,400,1,2);
        c.arc(200,200,100,23,1,-1);
        var q=c.commands.getFirst();
        assertEquals(0,(int)q.u()>>>12);
        assertEquals(4095,(int)q.v()>>>12);
        assertEquals(31,q.tag()&1023);
        c.shadow(100,144,200,112,20,0,0,22,0,0xbb815bf5);
        var s=c.commands.getLast();
        assertEquals(200,(s.x()+s.right())/2);
        assertEquals(200,(s.y()+s.bottom())/2);
    }
    @Test void multiChannelAtlasHasIndependentEdgeChannels() {
        var atlas=GlyphAtlas.INSTANCE;
        int unequal=0;
        for(int i=0;i<atlas.rgba.length;i+=4)
            if(atlas.rgba[i]!=atlas.rgba[i+1] && atlas.rgba[i+2]!=atlas.rgba[i+3])unequal++;
        assertTrue(unequal>5000);
        assertEquals(GpuCanvas.measure("Inter Ж",18,true)*4,GpuCanvas.measure("Inter Ж",72,true),.001);
    }
    @Test void oneQuadPerPrimitiveAndClippedRegion() {
        var b=new UiBatch(400,200);
        var region=new GpuCanvas.Region();
        for(int i=0;i<8;i++)b.prepare(1,i,c->c.region(region,1,p->{
            p.glass(1,1,350,180,12,5,0x70111111);
            p.shadow(32,32,60,20,8,0,1,14,0,0x80000000);
            p.circle(20,18,7,-1);
            p.shimmer(3,4,50,20,4,-1,-1,.5f);
            p.clip(20,20,10,10,q->q.outline(40,40,32,16,8,1,-1));
        }));
        assertEquals(5,b.stats().quads());assertEquals(1,b.regions().updated());
        assertEquals(7,b.regions().reused());
    }
    @Test void svgPathsAndRestrictedInput() {
        var image=SvgIcon.decode("<svg viewBox='0 0 24 24'><path d='M2 2h10v5q2 5 1 5a5 4 45 0 1 -5 4Z' fill='currentColor'/></svg>",96,96,-1);
        assertEquals(96,image.width());
        assertThrows(IllegalArgumentException.class,()->SvgIcon.decode("<svg><script/></svg>",10,10,-1));
        assertThrows(IllegalArgumentException.class,()->SvgIcon.decode("<svg><image href='outside'/></svg>",10,10,-1));
    }
}
