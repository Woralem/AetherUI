package dev.aetherui.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.aetherui.client.render.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** One screen and one camera for all phases. The baseline emits no panel at all. */
public final class BenchmarkScreen extends OverlayScreen {
    private static final String[] PHASE={"baseline","static","motion","fast","kawase"};
    private static final long WARM=3_000_000_000L, SAMPLE=10_000_000_000L;
    private static final int FG=0xfff2f4f6,MUTED=0xffb5bbc3,ACCENT=0xff62dfc7;
    private final GpuCanvas.Region fixed=new GpuCanvas.Region();
    private final UiBatch panel=new UiBatch(800,500);
    private final boolean ru;
    private final long[] intervals=new long[100000], cpu=new long[100000];
    private final ArrayList<Result> rows=new ArrayList<>();
    private int phase,count,w,h,scale,pauses;
    private final int[] limits=new int[PHASE.length];
    private final String[] reasons=new String[PHASE.length];
    private final double[] first=new double[PHASE.length],second=new double[PHASE.length];
    static double halfFps(long[] samples,int count,boolean later){
        long elapsed=0,total=0;int n=0;
        for(int i=0;i<count;i++){
            elapsed+=samples[i];
            if((elapsed>SAMPLE/2)==later){n++;total+=samples[i];}
        }
        return total==0?0:n*1e9/total;
    }
    private long origin,previous,previousCpu,frame;
    private UiBatch.GpuStats start;
    private boolean done;
    private String result="";
    public BenchmarkScreen(Screen parent,boolean ru){
        super(Component.literal("Aether Benchmark"),800,500,parent,new UiWindow(800,500));
        this.ru=ru;
    }
    private String t(String a,String b){return ru?a:b;}
    record Result(int frames,double fps,double low,double p50,double p95,double p99,double cpu50,double cpu95,
                  long writes,long bytes,long blur,long groups) {}
    static Result summarize(long[] frames,long[] times,int n,UiBatch.GpuStats a,UiBatch.GpuStats b){
        if(n<1)throw new IllegalArgumentException("No samples");
        long[] sorted=Arrays.copyOf(frames,n),work=Arrays.copyOf(times,n);
        Arrays.sort(sorted);Arrays.sort(work);
        int tail=(n+99)/100;
        long sum=0,worst=0;
        for(int i=0;i<n;i++){sum+=sorted[i];if(i>=n-tail)worst+=sorted[i];}
        return new Result(n,1e9*n/sum,1e9*tail/worst,sorted[n/2]/1e6,sorted[(int)(n*.95)]/1e6,
            sorted[(int)(n*.99)]/1e6,work[n/2]/1e6,work[(int)(n*.95)]/1e6,
            b.writes()-a.writes(),b.bytesWritten()-a.bytesWritten(),b.blurBytes(),b.groups());
    }
    private void reset(){previous=origin=0;count=0;}
    @Override protected void compose(GuiGraphicsExtractor gui){
        if(done){panel.draw(gui,1,-5,this::report);return;}
        var tex=minecraft.gameRenderer.mainRenderTarget().getColorTexture();
        int width=tex.getWidth(0),height=tex.getHeight(0);
        if(!minecraft.isWindowActive() || minecraft.gui.overlay()!=null){
            if(origin!=0)pauses++;
            reset();
            panel.draw(gui,1,-2,c->{
                c.rect(0,0,800,500,20,0xff15171a);
                c.center(t("Вернитесь в окно игры","Focus the game to continue"),400,250,22,false,FG);
            });return;
        }
        if(width!=w||height!=h||scale!=scale()){
            if(w!=0)pauses++;
            phase=0;rows.clear();reset();w=width;h=height;scale=scale();
        }
        long now=System.nanoTime();
        var limiter=minecraft.getFramerateLimitTracker();
        if(origin==0){
            // Only while this focused test is running. Never change the player's options.
            limiter.onInputReceived();
            previousCpu=0;
            limits[phase]=limiter.getFramerateLimit();
            reasons[phase]=limiter.getThrottleReason().toString();
            origin=now;panel.blurQuality(phase==3?Backdrop.Quality.FAST:Backdrop.Quality.KAWASE);}
        long elapsed=now-origin;
        if(elapsed>=WARM){
            if(limiter.getFramerateLimit()!=limits[phase] || !limiter.getThrottleReason().toString().equals(reasons[phase])){
                pauses++;reset();return;
            }
            if(previous==0)start=panel.gpuStats();
            else if(count<intervals.length){
                intervals[count]=now-previous;cpu[count++]=previousCpu;
            }
            previous=now;
            if((elapsed>=WARM+SAMPLE || count==intervals.length) && count>0){
                first[phase]=halfFps(intervals,count,false);second[phase]=halfFps(intervals,count,true);
                var stats=summarize(intervals,cpu,count,start,panel.gpuStats());
                if(phase==0)stats=new Result(stats.frames,stats.fps,stats.low,stats.p50,stats.p95,stats.p99,0,0,0,0,0,0);
                rows.add(stats);
                phase++;reset();
                if(phase==PHASE.length){done=true;save();}
                return;
            }
        }
        if(phase==0)return;
        long key=phase==1?1:++frame+1;
        panel.draw(gui,1,key,c->workload(c,(elapsed-WARM)/1e9));
        previousCpu=System.nanoTime()-now;
    }
    private void labels(GpuCanvas c){
        if(phase>=3)c.glass(0,0,800,500,20,12,0xcf121418);
        else c.rect(0,0,800,500,20,0xff17191d);
        c.text("Aether UI",28,38,24,false,FG);
        c.text(phase+" / 4     "+PHASE[phase],590,38,16,false,MUTED);
        c.text(t("Подготовка интерфейса","Interface preparation"),28,86,17,false,FG);
        c.rect(28,116,744,144,12,0xff212429);
        for(int i=0;i<6;i++){
            float y=292+i*32;
            c.text("Inter   /   Медиана    ·    Αγορά    ·    Łódź",32,y,16,false,FG);
            c.rect(440,y-3,320,6,3,0xff363b41);
        }
    }
    private void workload(GpuCanvas c,double seconds){
        // Independent areas: keep stationary labels together, then update one continuous span.
        c.region(fixed,phase,this::labels);
        for(int i=0;i<88;i++){
            double angle=i*.18+(phase==1?0:seconds*3);
            float height=16+90*(float)Math.pow(Math.sin(angle)*.45+.55,2);
            c.rect(48+i*8,244-height,5,height,2,ACCENT);
        }
        for(int i=0;i<6;i++){
            float y=292+i*32;
            c.circle(600+148*(float)Math.sin(i+(phase==1?0:seconds*2)),y,7,ACCENT);
        }
    }
    private void save(){
        try{
            var loader=FabricLoader.getInstance();
            var device=RenderSystem.getDevice().getDeviceInfo();
            var dir=Files.createDirectories(loader.getGameDir().resolve("aether-bench"));
            String name="aether-"+System.currentTimeMillis()+".csv";
            String meta=String.join(",",quote(loader.getModContainer("aether-ui").orElseThrow().getMetadata().getVersion().getFriendlyString()),
                quote(loader.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString()),
                quote(device.backendName()),quote(device.name()),quote(device.driverInfo()),""+w,""+h,""+scale,
                ""+minecraft.options.enableVsync().get(),""+minecraft.options.framerateLimit().get(),minecraft.level==null?"menu":"world",""+pauses);
            StringBuilder csv=new StringBuilder("aether,minecraft,backend,device,driver,width,height,scale,vsync,limit,scene,restarts,phase,frames,fps,low1,p50_ms,p95_ms,p99_ms,cpu50_ms,cpu95_ms,writes,bytes,blur_bytes,groups,effective_limit,throttle,fps_first,fps_second\n");
            for(int i=0;i<rows.size();i++){
                var r=rows.get(i);
                csv.append(String.format(Locale.ROOT,"%s,%s,%d,%.3f,%.3f,%.5f,%.5f,%.5f,%.5f,%.5f,%d,%d,%d,%d,%d,%s,%.3f,%.3f%n",
                    meta,PHASE[i],r.frames,r.fps,r.low,r.p50,r.p95,r.p99,r.cpu50,r.cpu95,r.writes,r.bytes,r.blur,r.groups,limits[i],quote(reasons[i]),first[i],second[i]));
            }
            Files.writeString(dir.resolve(name),csv,StandardOpenOption.CREATE_NEW);
            result="aether-bench/"+name;
        }catch(IOException e){result=t("Не удалось записать CSV","Could not write CSV");}
    }
    private static String quote(String s){return "\""+s.replace("\"","\"\"")+"\"";}
    private void report(GpuCanvas c){
        c.rect(0,0,800,500,20,0xff17191d);
        c.text(t("Результаты","Results"),28,40,26,false,FG);
        var d=RenderSystem.getDevice().getDeviceInfo();
        c.text(d.backendName()+"    "+w+" × "+h+"    "+d.name(),28,80,15,false,MUTED);
        String[] headers={t("Сцена","Scene"),"FPS","1% low","p95 ms","CPU p50 ms"};
        for(int j=0;j<5;j++)c.text(headers[j],32+j*148,132,15,false,MUTED);
        for(int i=0;i<rows.size();i++){
            var r=rows.get(i);float y=174+42*i;
            c.rect(28,y-21,744,1,0,0x18ffffff);
            c.text(PHASE[i],32,y,16,false,FG);
            double[] numbers={r.fps,r.low,r.p95,r.cpu50};
            for(int j=0;j<4;j++)c.text(String.format(Locale.ROOT,"%.2f",numbers[j]),180+j*148,y,16,false,j==0?ACCENT:FG);
        }
        c.text(result,28,398,16,false,FG);
        String sync="VSync "+(minecraft.options.enableVsync().get()?"ON":"OFF");
        c.text(sync+"    ·    "+reasons[0]+"    ·    "+limits[0]+" FPS",28,428,15,false,
            minecraft.options.enableVsync().get()?0xffeabb7c:MUTED);
        c.text(t("Esc    Вернуться в Lab","Esc    Return to Lab"),28,460,15,false,MUTED);
    }
    @Override public void removed(){panel.close();super.removed();}
}
