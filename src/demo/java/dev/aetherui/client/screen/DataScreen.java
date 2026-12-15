package dev.aetherui.client.screen;

import dev.aetherui.client.render.GifClip;
import dev.aetherui.client.ui.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import java.nio.file.*;
import java.io.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import static dev.aetherui.client.ui.Ui.*;

public final class DataScreen extends UiScreen {
    private final State<Integer> active=State.of(0),point=State.of(11);
    private final State<Boolean> desc=State.of(false);
    private final State<String> status=State.of("");
    private final State<Boolean> playing=State.of(true);
    private final boolean ru;
    private final VirtualTable table;
    private GifClip.Playback player;
    private CompletableFuture<GifClip> pending;
    private long time;
    private static final int N=1_000_000;
    private static final Theme T=new Theme(0xff429c8e,0xff202429,0xff30343a,0xfff4f5f7,0xffb3bac3,0xff141619);
    private int id(int row){return desc.get()?N-row:row+1;}
    private static int price(int id,int day){return 100+Math.floorMod(17*id+day*day*3+day*id,87);}
    public DataScreen(Screen parent,boolean ru){
        super("Aether Data",936,596,parent);
        this.ru=ru;
        developerTools(true,ru);profiler().enabled(true);
        table=new VirtualTable(List.of("ID",t("Цена","Price"),t("Запас","Stock")),new VirtualTable.Rows(){
            public int size(){return N;}
            public String cell(int row,int column){
                int key=id(row);
                return Integer.toString(column==0?key:column==1?price(key,11):key*7%1500);
            }
            public boolean order(int column,boolean reverse){
                if(column!=0)return false;
                desc.set(reverse);return true;
            }
        },active);
        content(body());
    }
    private String t(String a,String b){return ru?a:b;}
    private Node body(){
        var data=State.derived(()->{
            int key=id(Math.max(0,active.get()));
            double[] samples=new double[12];
            for(int i=0;i<samples.length;i++)samples[i]=price(key,i);
            return samples;
        });
        Node media=player==null
            ?column(label(t("Локальный GIF","Local GIF")).font(18,true,T.text()),
                label("config/aether.gif").font(15,false,T.muted()),spacer(),
                label(status).font(14,false,T.muted()).height(20),
                button(t("Загрузить файл","Load file"),this::load))
            :column(GameViews.stream(player.stream()).grow(1),toggle(t("Воспроизведение","Playback"),playing));
        return column(
            row(label(t("Данные","Data")).font(26,true,T.text()).grow(1),
                button(t("Назад","Back"),this::onClose).height(40).width(112)).align(Align.CENTER).height(44),
            label(t("1 000 000 строк примера    ·    Сортировка по ID","1,000,000 sample rows    ·    Sort by ID"))
                .font(16,false,T.muted()).height(24),
            row(control(table).grow(1).height(0).id("Virtual table"),
                column(column(label(()->t("История цены","Price history")+"    /    "+
                        id(Math.max(0,active.get()))).font(18,true,T.text()),
                    Components.lineChart(data,State.of(0xff74ddcd),point).height(0).grow(1))
                    .gap(8).padding(16).panel().height(228),
                    media.gap(8).padding(16).panel().grow(1)).width(376).gap(16)
            ).gap(16).grow(1)
        ).gap(16).padding(24).theme(T).background(T.surface(),16);
    }
    private void load(){
        if(pending!=null)return;
        status.set(t("Чтение файла","Loading"));
        Path file=FabricLoader.getInstance().getConfigDir().resolve("aether.gif");
        pending=CompletableFuture.supplyAsync(()->{
            try(var in=Files.newInputStream(file)){return GifClip.read(in);}
            catch(IOException e){throw new UncheckedIOException(e);}
        });
    }
    @Override protected void onFrame(double seconds){
        if(pending!=null && pending.isDone() && !modalOpen()){
            try{player=pending.join().player();content(body());}
            catch(java.util.concurrent.CompletionException e){status.set(t("Проверьте файл и размер","Check file and size"));}
            pending=null;
        }
        if(active.get()<0)active.set(0);
        if(player!=null && playing.get() && !modalOpen()){
            time+=Math.round(seconds*1e9);player.seek(time/1_000_000);
        }
    }
    @Override public void removed(){
        if(player!=null)player.close();
        if(pending!=null)pending.cancel(false);
        super.removed();
    }
}
