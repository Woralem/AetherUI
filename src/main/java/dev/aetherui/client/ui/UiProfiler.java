package dev.aetherui.client.ui;

import dev.aetherui.client.render.UiBatch;
import java.util.*;

/** Opt-in CPU timings and render counters. Reads never invalidate the measured screen. */
public final class UiProfiler {
    public record Component(String name,long paints,long nanos) {}
    public record Sample(double medianMs,double p95Ms,int frames,UiBatch.Stats batch,
                         UiBatch.Regions regions,UiBatch.GpuStats gpu,List<Component> components) {}
    private static class Count { long paints,nanos; }
    private final UiBatch batch;
    private final long[] times=new long[120];
    private int cursor,length;
    private boolean enabled;
    private final Map<String,Count> counts=new LinkedHashMap<>();

    UiProfiler(UiBatch batch){this.batch=batch;}
    public boolean enabled(){return enabled;}
    public void enabled(boolean value){enabled=value;}
    public void reset(){cursor=length=0;counts.clear();}
    void record(long ns){times[cursor++]=ns;if(cursor==times.length)cursor=0;length=Math.min(length+1,times.length);}
    void paint(String id,long ns){
        Count count=counts.computeIfAbsent(id,key->new Count());
        count.paints++;count.nanos+=ns;
    }
    public double[] historyMs(){
        double[] out=new double[length];
        for(int i=0;i<length;i++)out[i]=times[Math.floorMod(cursor-length+i,times.length)]/1e6;
        return out;
    }
    public Sample snapshot(){
        double[] window=historyMs();Arrays.sort(window);
        var list=new ArrayList<Component>();
        counts.forEach((name,c)->list.add(new Component(name,c.paints,c.nanos)));
        list.sort(Comparator.comparingLong(Component::nanos).reversed());
        return new Sample(length==0?0:window[length/2],length==0?0:window[(int)(length*.95)],length,
            batch.stats(),batch.regions(),batch.gpuStats(),List.copyOf(list));
    }
}
