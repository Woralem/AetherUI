package dev.aetherui.client.render;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InstancesTest {
    @Test void splitUpdatesAndNewGlyphs(){
        var c=canvas();
        c.polyline(new float[]{10,20,40,50,20,40},2,-1,true);
        assertEquals(3,c.count());
        var old=new java.util.ArrayList<>(java.util.Collections.nCopies(100,c.commands.getFirst()));
        var changed=new java.util.ArrayList<>(old);
        changed.set(2,c.commands.getLast());changed.set(92,c.commands.getLast());
        assertEquals(List.of(new GpuMesh.Range(2,3),new GpuMesh.Range(92,93)),GpuMesh.spans(old,changed));
        assertTrue(GpuMesh.spans(old,old).isEmpty());
        assertNotSame(GlyphAtlas.INTER.at(0,'?'),GlyphAtlas.INTER.at(0,'Ω'));
        assertNotSame(GlyphAtlas.INTER.at(1,'?'),GlyphAtlas.INTER.at(1,'Ł'));
    }
    @Test void areaStripPreservesEndpointsWhenClipped(){
        var c=canvas();
        c.clip(5,0,10,120,p->p.area(0,0,20,100,.25f,.75f,-1,0x00ffffff));
        var q=c.commands.getFirst();
        assertEquals(12,q.tag()>>>20);
        assertEquals(256,(q.tag()>>10)&1023);
        assertEquals(767,q.tag()&1023);
        assertEquals(5,q.x());assertEquals(15,q.right());
        assertEquals(1024,((int)q.u())&4095);
    }
    private GpuCanvas canvas(){return new GpuCanvas(300,200,1,10);}
    @Test void spanDiffAndPackedRecord() {
        var c=canvas();
        c.rect(1,2,20,20,3,0x803355aa);
        c.circle(35,10,4,-1);
        c.text("A",100,12,16,false,-1);
        var q=c.commands;
        var after=List.of(q.get(0),q.get(0),q.get(2));
        assertEquals(new GpuMesh.Range(1,2),GpuMesh.changes(q,after));
        assertEquals(new GpuMesh.Range(3,3),GpuMesh.changes(q,List.copyOf(q)));
        assertEquals(new GpuMesh.Range(0,3),GpuMesh.changes(List.of(),q));
        assertEquals(new GpuMesh.Range(2,2),GpuMesh.changes(q,q.subList(0,2)));
        var dst=ByteBuffer.allocate(GpuMesh.STRIDE);
        GpuMesh.pack(dst,q.getFirst());
        assertEquals(GpuMesh.STRIDE,dst.position());
        assertEquals(0x3355aa80,dst.getInt(32));
        assertEquals(1,dst.getFloat(64));
    }
    @Test void orderedRunsAllowIndependentMaskAndImage() {
        var c=canvas();
        var a=new UiImage(1,1,new byte[4]);var b=new UiImage(1,1,new byte[4]);
        c.glass(0,0,200,160,10,8,0x60111111);
        c.mask(b,0,0,50,50,p->p.image(a,0,0,100,100));
        c.text("Привет",20,20,15,true,-1);
        c.image(a,0,0,10,10);
        assertEquals(1,UiBatch.group(c.commands).size());
        c.image(b,4,4,8,8);c.image(a,0,0,12,12);
        var runs=UiBatch.group(c.commands);
        assertEquals(3,runs.size());
        assertSame(b,runs.getFirst().mask());
        assertSame(a,runs.getFirst().image());
        assertEquals(50,c.commands.get(2).right());
        assertSame(b,runs.get(1).image());
        assertSame(a,runs.get(2).image());
    }
    @Test void scopedMasksRestoreAfterExceptionAndRegionRechecksMask(){
        var c=canvas();var region=new GpuCanvas.Region();
        assertThrows(IllegalStateException.class,()->c.roundedClip(1,1,10,10,3,p->
            p.roundedClip(2,2,2,2,1,n->{})));
        for(int i:new int[]{5,5,10}) c.roundedClip(10,10,120,90,i,p->
            p.region(region,1,q->q.rect(0,0,200,100,4,-1)));
        assertEquals(2,c.updated());assertEquals(1,c.reused());
        c.layer(5,3,.5f,p->p.rect(8,7,10,10,0,-1));
        var q=c.commands.getLast();
        assertNull(q.mask());assertEquals(.5f,q.opacity());assertEquals(13,q.x());
    }
    @Test void interAndExternalKerningAgreeWithCursor() throws IOException {
        for(boolean bold:new boolean[]{true,false})
            assertTrue(GpuCanvas.measure("AV",20,bold)<GpuCanvas.measure("A",20,bold)+GpuCanvas.measure("V",20,bold));
        var face=GlyphAtlas.load(1,1,new ByteArrayInputStream(new byte[4]),
            input("63,1,0,0,1,1,0,0,1,1\n65,1,0,0,1,1,0,0,1,1\n"),input("65,65,-0.2"));
        assertEquals(18,face.measure("AA",10,false),.001);
        assertEquals(2,face.indexAt("AA",14.5f,10,false));
        var c=canvas();c.text(face,"AA",0,20,10,false,-1);
        assertEquals(8,c.commands.getLast().x(),.001);
        assertSame(face,UiBatch.group(c.commands).getFirst().font());
        assertThrows(IOException.class,()->GlyphAtlas.load(1,1,input("ab"),input(""),null));
        assertThrows(IOException.class,()->GlyphAtlas.load(1,1,input("abcd"),input(""),null));
    }
    private InputStream input(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
    @Test void reducedBackdropMemory(){
        int w=Backdrop.half(1920),h=Backdrop.half(1080);
        assertEquals(2592000,4*(w*h+Backdrop.half(w)*Backdrop.half(h)));
        assertEquals(1,Backdrop.half(1));assertEquals(591,Backdrop.half(1181));
    }
    @Test void responsiveResizeUsesConsistentHitCoordinates(){
        var window=new UiWindow(940,632);window.responsive(470);
        var before=window.layout(590,410,2);
        int full=window.logicalWidth();
        window.scaleBy(.6);
        var after=window.layout(590,410,2);
        assertTrue(window.logicalWidth()<full);
        assertEquals(before.h(),after.h(),1);
        assertEquals(window.logicalWidth()/2.0,after.localX(after.x()+after.w()/2.0,window.logicalWidth()),.01);
        window.reset();window.layout(590,410,2);assertEquals(full,window.logicalWidth());
    }
}
