package dev.aetherui.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import org.joml.Matrix3x2fc;
import org.lwjgl.system.MemoryUtil;
import java.nio.*;
import java.util.*;

/** One instance record per quad. The screen transform occupies a separate uniform buffer. */
final class GpuMesh implements AutoCloseable {
    static final int STRIDE=68;
    private GpuBuffer instances,view;
    private ByteBuffer scratch;
    private List<GpuCanvas.Quad> last=List.of();
    private final float[] matrix=new float[8];
    long writes,bytes,transforms;

    record Range(int first,int end) {}
    // Coalesce small holes and cap the number of driver submissions for scattered edits.
    static List<Range> spans(List<GpuCanvas.Quad> old,List<GpuCanvas.Quad> next) {
        Range outer=changes(old,next);
        if(outer.first==outer.end)return List.of();
        if(outer.end-outer.first<18 || old.isEmpty())return List.of(outer);
        List<Range> result=new ArrayList<>(4);
        int first=outer.first;
        for(int i=first+1;i<Math.min(old.size(),outer.end) && result.size()<3;){
            if(!Objects.equals(old.get(i),next.get(i))){i++;continue;}
            int gap=i;
            while(i<old.size() && i<outer.end && Objects.equals(old.get(i),next.get(i)))i++;
            if(i-gap>=16){result.add(new Range(first,gap));first=i;}
        }
        if(first<outer.end)result.add(new Range(first,outer.end));
        return result;
    }
    static Range changes(List<GpuCanvas.Quad> before,List<GpuCanvas.Quad> after) {
        int first=0,end=after.size();
        while(first<end && first<before.size() && Objects.equals(before.get(first),after.get(first))) first++;
        while(end>first && end<=before.size() && Objects.equals(before.get(end-1),after.get(end-1))) end--;
        return new Range(first,end);
    }
    private static void color(ByteBuffer dst,int argb) {
        dst.put((byte)(argb>>16)).put((byte)(argb>>8)).put((byte)argb).put((byte)(argb>>24));
    }
    static void pack(ByteBuffer dst,GpuCanvas.Quad q) {
        dst.putFloat(q.x()).putFloat(q.y()).putFloat(q.right()).putFloat(q.bottom());
        dst.putFloat(q.u()).putFloat(q.v()).putFloat(q.u2()).putFloat(q.v2());
        color(dst,q.topColor());color(dst,q.bottomColor());
        dst.putFloat(q.tag());
        var m=q.mask();
        if(m==null)dst.putLong(0).putLong(0).putFloat(0);
        else dst.putFloat(m.x()).putFloat(m.y()).putFloat(m.w()).putFloat(m.h()).putFloat(m.radius());
        dst.putFloat(q.opacity());
    }
    private ByteBuffer buffer(int size) {
        if(scratch==null || scratch.capacity()<size) {
            if(scratch!=null)MemoryUtil.memFree(scratch);
            scratch=MemoryUtil.memAlloc(size).order(ByteOrder.nativeOrder());
        }
        return scratch.clear();
    }
    void sync(List<GpuCanvas.Quad> quads) {
        if(last==quads)return;
        int size=Math.multiplyExact(STRIDE,quads.size());
        if(instances==null || instances.size()<size) {
            if(instances!=null)instances.close();
            instances=RenderSystem.getDevice().createBuffer(()->"Aether instances",GpuBuffer.USAGE_VERTEX|GpuBuffer.USAGE_COPY_DST,
                Math.max(64L*STRIDE,size+size/2L));
            last=List.of();
        }
        var ranges=spans(last,quads);
        if(!ranges.isEmpty()){
            var encoder=RenderSystem.getDevice().createCommandEncoder();
            for(var range:ranges){
                int count=(range.end-range.first)*STRIDE;
                var data=buffer(count);
                for(int i=range.first;i<range.end;i++)pack(data,quads.get(i));
                encoder.writeToBuffer(instances.slice((long)range.first*STRIDE,count),data.flip());
                writes++;bytes+=count;
            }
        }
        last=quads;
    }
    void transform(Matrix3x2fc p,int width,int height) {
        if(view!=null && matrix[0]==p.m00() && matrix[1]==p.m01() && matrix[2]==p.m10() && matrix[3]==p.m11()
            && matrix[4]==p.m20() && matrix[5]==p.m21() && matrix[6]==width && matrix[7]==height)return;
        if(view==null)view=RenderSystem.getDevice().createBuffer(()->"Aether view",GpuBuffer.USAGE_UNIFORM|GpuBuffer.USAGE_COPY_DST,32);
        matrix[0]=p.m00();matrix[1]=p.m01();matrix[2]=p.m10();matrix[3]=p.m11();
        matrix[4]=p.m20();matrix[5]=p.m21();matrix[6]=width;matrix[7]=height;
        var data=buffer(32);
        for(float f:matrix)data.putFloat(f);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(view.slice(),data.flip());
        transforms++;
    }
    void draw(com.mojang.renderpearl.api.commands.RenderPass pass,int start,int end) {
        pass.setUniform("AetherView",view);
        pass.setVertexBuffer(0,instances.slice((long)start*STRIDE,(long)(end-start)*STRIDE));
        pass.draw(4,end-start,0,0);
    }
    long capacity(){return instances==null?0:instances.size();}
    @Override public void close() {
        if(instances!=null)instances.close();
        if(view!=null)view.close();
        if(scratch!=null)MemoryUtil.memFree(scratch);
        scratch=null;instances=view=null;last=List.of();
    }
}
