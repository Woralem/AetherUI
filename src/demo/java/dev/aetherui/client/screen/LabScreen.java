package dev.aetherui.client.screen;

import dev.aetherui.client.render.*;
import dev.aetherui.client.ui.*;
import net.minecraft.client.gui.screens.Screen;
import net.fabricmc.loader.api.FabricLoader;
import java.util.List;
import java.util.Locale;
import static dev.aetherui.client.ui.Ui.*;
import static dev.aetherui.client.ui.Components.*;
import static dev.aetherui.client.render.GpuCanvas.mix;

/** Interactive example of motion, masks, live styles, responsive layout and the public profiler. */
public final class LabScreen extends UiScreen {
    private static final UiWindow WINDOW=new UiWindow(940,632);
    private static final int WHITE=0xfff3f5f7,MUTED=0xffaeb4bc;
    private static final Style CARD=Style.DEFAULT.radius(16);
    private static final UiImage MARK=SvgIcon.decode("""
        <svg viewBox="0 0 100 100"><path fill="white"
        d="M6 31H26V77H6Z M40 8H60V92H40Z M74 21H94V81H74Z"/></svg>""",144,144,-1);
    private final State<Integer> palette=State.of(0),mode=State.of(2),pulse=State.of(0);
    private final State<Boolean> wide=State.of(true),live=State.of(true);
    static Backdrop.Quality quality=Backdrop.Quality.KAWASE;
    private final State<Boolean> glass;
    private static final Theme BASE=new Theme(0xff8175e9,0xff1e2125,0xff30343a,WHITE,MUTED,0xff131518);
    private static Theme tinted(int accent){return new Theme(accent,BASE.panel(),BASE.control(),WHITE,MUTED,BASE.surface());}
    private final Theme.Live custom=new Theme.Live(FabricLoader.getInstance().getConfigDir().resolve("aether-lab.properties"),BASE);
    private final Timeline phase=new Timeline(0).to(1,.48,Timeline.Curve.EASE_OUT);
    private int lastPalette=-1;
    private boolean moving;
    private final boolean ru;
    private double elapsed;
    private long baselineWrites;
    private int lastMode;

    public LabScreen(Screen parent,State<Boolean> glass,boolean ru) {
        super("Aether Lab",940,632,parent,WINDOW);
        developerTools(true,ru);
        this.glass=glass;this.ru=ru;
        mode.set(glass.get()?(quality==Backdrop.Quality.FAST?1:2):0);lastMode=mode.get();
        blurQuality(quality);
        responsive(470).transitions(Spring.SMOOTH).dragArea(74,20);
        profiler().enabled(true);
        Node hero=canvas(this::response).height(158).visibleWhen(wide).id("Spring response");
        var controls=column(
            title(t("Оформление","Appearance")),
            segments(palette,"Iris","Lagoon","Sakura").height(44).id("Theme"),
            hint(t("Размытие фона","Backdrop blur")),
            segments(mode,t("Выкл.","Off"),t("Лёгкое","Fast"),"Kawase").height(44).id("Backdrop"),
            toggle(t("Анимации","Motion"),animations())
        ).gap(12).padding(20).panel().style(CARD).grow(1).id("Style");
        var metrics=column(
            row(title(t("Профилировщик","Profiler")).grow(1),
                toggle(t("Запись","Record"),live).width(133)).align(Align.CENTER).height(36),
            canvas(this::graph).grow(1).id("Telemetry"),
            canvas(this::counters).height(50).id("Counters")
        ).gap(8).padding(20).panel().style(CARD).grow(1.16f);
        content(column(
            row(canvas(this::brand).grow(1).id("Header"),action(t("Назад","Back"),this::onClose,false).width(106))
                .align(Align.CENTER).height(46),
            hero,
            row(controls,metrics).gap(16).stackBelow(676).grow(1),
            row(action(t("Сброс","Reset"),()->{profiler().reset();baselineWrites=gpuStats().writes();refresh();},false).width(100),
                spacer(),action(t("Тест GPU","GPU test"),()->minecraft.gui.setScreen(new BenchmarkScreen(this,ru)),false).width(116),
                action(t("По узлам","By node"),this::details,true).width(160)).gap(8).align(Align.CENTER).height(46)
        ).padding(24).gap(16).theme(this::colors).backdrop(this::background).id("Window"));
    }
    private Theme colors(){
        return switch(palette.get()){case 1->tinted(0xff259c91);case 2->tinted(0xffca678c);default->custom.state().get();};
    }
    private Node action(String s,Runnable run,boolean primary){
        return button(s,run).height(40).background(primary?WHITE:BASE.control(),8).font(15,false,primary?BASE.surface():WHITE);
    }
    private Node title(String s){return label(s).font(20,false,WHITE).height(28);}
    private Node hint(String s){return label(s).font(14,false,MUTED).height(19);}
    private String t(String ruText,String en){return ru?ruText:en;}
    private void refresh(){pulse.set(pulse.get()+1);}
    @Override public void tick(){
        super.tick();
        custom.poll();
        if(mode.get()!=lastMode) {
            lastMode=mode.get();glass.set(lastMode!=0);
            if(lastMode!=0)quality=lastMode==1?Backdrop.Quality.FAST:Backdrop.Quality.KAWASE;
            blurQuality(quality);
            refresh();
        }
        profiler().enabled(live.get());
    }
    @Override protected void onFrame(double seconds){
        wide.set(viewportWidth()>=724);
        if(lastPalette!=palette.get() || moving!=animations().get()){
            moving=animations().get();lastPalette=palette.get();
            if(moving)phase.restart();else phase.finish();
        }
        if(wide.get() && moving && phase.get()<1)phase.advance(seconds);
        elapsed+=seconds;
        if(elapsed>=.4 && live.get()){refresh();elapsed=0;}
    }
    private void background(GpuCanvas c,Bounds b){
        var theme=colors();
        if(glass.get())c.glass(0,0,b.w(),b.h(),20,10,theme.surface()&0xffffff|0xed000000);
        else c.rect(0,0,b.w(),b.h(),20,theme.surface());
        for(int i=0;i<2;i++)c.line(b.w()-16-i*5,b.h()-12,b.w()-12,b.h()-16-i*5,1.5f,MUTED);
    }
    private void brand(GpuCanvas c,Bounds b) {
        float x=b.x(),y=b.midY();
        c.mask(MARK,x,y-16,32,32,p->p.rect(x,y-16,32,32,0,WHITE));
        c.text("Aether Lab",x+44,y,26,false,WHITE);
        c.text("2.8",x+196,y,16,false,MUTED);
        if(b.w()>470)c.text(custom.error().isEmpty()?t("Тема активна","Theme active"):t("Ошибка в теме","Invalid theme"),
            x+b.w()-148,y,14,false,custom.error().isEmpty()?MUTED:0xffff987e);
    }
    private void response(GpuCanvas c,Bounds b){
        float x=b.x(),y=b.y(),w=b.w(),h=b.h();
        int ink=mix(colors().accent(),WHITE,.38f);
        c.roundedClip(x,y,w,h,16,q->{
            q.rect(x,y,w,h,0,colors().panel());
            q.text(t("Движение","Motion"),x+24,y+44,28,false,WHITE);
            q.text("Spring.SMOOTH",x+24,y+84,16,false,ink);
            q.text(t("Отклик за 400 мс","Response over 400 ms"),x+24,y+112,14,false,MUTED);
            float left=x+256,width=w-288,top=y+24;
            for(int i=0;i<5;i++)q.rect(left+i*width/4,top,1,92,0,0x17ffffff);
            for(int i=0;i<3;i++)q.rect(left,top+i*46,width,1,0,0x17ffffff);
            var spring=new Spring.Value(0);
            float lastX=left,lastY=top+92;
            int n=Math.round(phase.get()*64);
            for(int i=1;i<=n;i++){
                spring.advance(Spring.SMOOTH,1,.4/64);
                float px=left+width*i/64,py=top+92*(1-spring.get());
                q.area(lastX,top,px-lastX,92,(lastY-top)/92,(py-top)/92,(ink&0xffffff)|0x45000000,ink&0xffffff);
                q.line(lastX,lastY,px,py,3,ink);
                lastX=px;lastY=py;
            }
            q.circle(lastX,lastY,7,colors().panel());
            q.circle(lastX,lastY,4,ink);
            for(int i=0;i<=4;i++)q.center(""+i*100,left+i*width/4,y+136,13,false,MUTED);
        });
    }
    private static String ms(double v){return String.format(Locale.ROOT,"%.2f ms",v);}
    private void graph(GpuCanvas c,Bounds b){
        pulse.get();var sample=profiler().snapshot();
        float x=b.x(),y=b.y(),w=b.w(),h=b.h();
        int a=colors().accent();
        c.text("CPU   "+ms(sample.medianMs()),x,y+16,18,false,WHITE);
        c.text("p95   "+ms(sample.p95Ms()),x+w-122,y+16,14,false,MUTED);
        if(h<50)return;
        y+=38;h-=42;
        for(int i=0;i<4;i++)c.rect(x,y+i*h/3,w,1,0,0x27ffffff);
        var points=profiler().historyMs();
        double high=Math.max(.25,sample.p95Ms()*1.4);
        int n=Math.min(60,points.length);
        float dx=w/60;
        for(int i=0;i<n;i++){
            double value=points[points.length-n+i];
            float height=(float)Math.max(2,Math.min(1,value/high)*h);
            c.gradient(x+(60-n+i)*dx,y+h-height,dx*.68f,height,2,
                value>high?0xffffb89a:mix(a,WHITE,.34f),mix(a,BASE.panel(),.35f));
        }
    }
    private void counters(GpuCanvas c,Bounds b){
        pulse.get();
        var g=gpuStats();
        float x=b.x(),y=b.midY();
        String[] labels={"Draws","Quads","Uploads","Blur"};
        String[] values={""+g.groups(),""+batchStats().quads(),""+(g.writes()-baselineWrites),
            String.format(Locale.ROOT,"%.1f MB",g.blurBytes()/1e6)};
        for(int i=0;i<4;i++) {
            float px=x+i*b.w()/4;
            c.text(labels[i],px,y-13,13,false,MUTED);
            c.text(values[i],px,y+10,16,false,WHITE);
        }
    }
    private void details() {
        var sample=profiler().snapshot();
        var list=sample.components();
        var rows=new java.util.ArrayList<Node>();
        rows.add(title(t("Подготовка компонентов","Component preparation")));
        rows.add(hint(t("Узел     /     вызовы     /     суммарно на CPU","Node     /     paints     /     total CPU")));
        for(int i=0;i<Math.min(6,list.size());i++){
            var entry=list.get(i);
            rows.add(row(label(entry.name()).grow(1),label(""+entry.paints()).width(68),
                label(ms(entry.nanos()/1e6)).width(108)).height(28));
        }
        modal(column(column(rows.toArray(Node[]::new)).gap(8).grow(1),action("OK",this::dismissModal,true)).theme(this::colors)
            .panel().padding(24).style(CARD),448,372);
    }
}
