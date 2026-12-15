package dev.aetherui.client.screen;

import dev.aetherui.client.render.*;
import dev.aetherui.client.ui.*;
import net.minecraft.client.gui.screens.Screen;

import static dev.aetherui.client.ui.Ui.*;

/** Interactive style editor and code export, built with the same public API as a consumer mod. */
public final class StudioScreen extends UiScreen {
    private static final State<Integer> savedPalette = State.of(0);
    private static final State<Boolean> glass = State.of(true);
    private static final UiWindow WINDOW = new UiWindow(960,696);
    private static final int TEXT=0xfff7f7ff, MUTED=0xffb1b3ce;
    private final State<String> notice = State.of("");
    private final StudioModel model;
    private final Node preview;
    private int interval;
    private long timeout;

    public StudioScreen(Screen parent, boolean ru) {
        super("Aether Studio",960,696,parent,WINDOW);
        dragArea(82,23);
        model = new StudioModel(ru);
        model.palette.set(savedPalette.get());
        accent().set(model.color());
        interval=model.gap.get();
        preview=column(
            label(model::name).font(25,true,TEXT).height(38),
            column(
                row(label(model.label()).grow(1), label(() -> model.volume.get()+" %").width(60)).height(26),
                slider(0,100,model.volume)
            ).gap(4).height(60),
            toggle(model.toggle(),model.enabled),
            spacer(),
            button(model::caption,() -> flash(t("Предпросмотр","Preview")+"   ·   "+model.volume.get()+" %   ·   "+
                (model.enabled.get() ? t("Звуки вкл.","Sounds on") : t("Звуки выкл.","Sounds off"))))
                .primary().height(48)
        ).padding(26).gap(interval).gradient(0xff2b2c46,0xff1c1e32,22).width(404).height(332);

        Node inspector=column(
            hint(t("Заголовок окна","Window title")),
            field(t("Название","Title"),model.title).height(44),
            hint(t("Текст кнопки","Button caption")),
            field("OK",model.action).height(44),
            hint(t("Палитра","Palette")),
            list(StudioModel.NAMES.length,i -> StudioModel.NAMES[i],model.palette)
                .swatches(i -> StudioModel.COLORS[i]).height(0).grow(1),
            row(hint(t("Интервал","Spacing")).grow(1),hint(() -> model.gap.get()+" px").width(54)).height(22),
            slider(4,22,model.gap),
            toggle(t("Анимации","Animations"),animations())
        ).padding(20).gap(10).background(0xff212237,20).width(322);

        Node stage=column(
            row(canvas(this::status).grow(1),hint("404 × 332").width(85)).height(26),
            spacer(), preview, spacer(),
            row(spacer(),canvas(this::swatches).width(156),spacer()).height(24)
        ).align(Align.CENTER).padding(20).grow(1).background(0xff111320,20).backdrop(this::surface);

        content(column(
            row(canvas(this::brand).grow(1),
                button("Aether Lab",()->minecraft.gui.setScreen(new LabScreen(this,glass,ru)))
                    .style(Style.DEFAULT.radius(8)).width(126),
                toggle(t("Стекло","Glass"),glass).width(144),
                button(t("Компоненты","Components"),()->minecraft.gui.setScreen(new GalleryScreen(this,glass,ru))).width(156),
                button(t("Назад","Back"),this::onClose).width(106)).gap(14).align(Align.CENTER).height(48),
            row(inspector,stage).gap(18).grow(1),
            row(label(() -> notice.get().isEmpty() ? t("Изменения сразу видны в примере","Changes appear in the preview") :
                    notice.get()).font(15,false,MUTED).grow(1),
                button(t("Ещё","More"),this::more).width(92),
                button(t("Цены","Prices"),()->{
                    var market=new MarketScreen(this,glass,ru);
                    market.blurQuality(LabScreen.quality);
                    minecraft.gui.setScreen(market);
                }).width(116),
                button(t("Сбросить","Reset"),this::reset).width(126),
                button(t("Копировать Java","Copy Java"),this::copy).primary().width(208)
            ).gap(12).align(Align.CENTER).height(48)
        ).padding(24).gap(18).backdrop(this::details));
    }

    private String t(String a,String b) { return model.t(a,b); }
    private void more(){
        modal(column(
            label(t("Инструменты","Tools")).font(22,false,TEXT).height(32),
            button(t("Форма настроек","Settings form"),()->{
                dismissModal();minecraft.gui.setScreen(new SettingsScreen(this,model.ru));
            }),
            button(t("Закрыть","Close"),this::dismissModal)
        ).padding(24).gap(12).background(0xff202328,16),368,192);
    }
    private static Node hint(String s) { return hint(() -> s); }
    private static Node hint(java.util.function.Supplier<String> s) {
        return label(s).font(15,true,MUTED).height(22);
    }
    private void brand(GpuCanvas c,Bounds b) {
        float x=b.x(), y=b.midY();
        int a=accent().get();
        for (int i=0;i<3;i++) {
            float h=i==0?22:i==1?37:28;
            c.gradient(x+6+12*i,y-h/2,8,h,4,0xffefeaff,GpuCanvas.mix(a,TEXT,.24f));
        }
        c.text("Aether Studio",x+58,y,27,true,TEXT);
        c.rect(x+252,y-13,54,26,10,0xff30314a);
        c.center("2.5",x+279,y,14,true,MUTED);
        for (int i=0;i<3;i++) for(int j=0;j<2;j++) c.rect(x+440+8*i,y-5+8*j,3,3,1.5f,0xff787b9a);
    }
    private void details(GpuCanvas c,Bounds b) {
        if(glass.get())c.glass(0,0,b.w(),b.h(),26,10,0xca101023);
        else c.gradient(0,0,b.w(),b.h(),26,0xff191a2c,0xff11121f);
        c.shadow(388,182,404,332,22,0,10,22,3,0x88030410);
        for(int row=0;row<3;row++) for(int col=0;col<=row;col++)
            c.rect(945-5*col,669+5*row,2.8f,2.8f,1.4f,0xff888ba8);
    }
    private void surface(GpuCanvas c,Bounds b) {
        c.glow(b.midX(),b.midY(),258,GpuCanvas.mix(0x0047519c,accent().get(),.72f));
        for(int i=-11;i<=11;i++) for(int j=-8;j<=8;j++) {
            if (Math.abs(i)<9 && Math.abs(j)<7) continue;
            c.rect(b.midX()+23*i,b.midY()+24*j,2,2,1,0x555f648b);
        }
    }
    private void status(GpuCanvas c,Bounds b) {
        c.rect(b.x()+1,b.midY()-4,8,8,4,0xff6fe2c2);
        c.text(t("Предпросмотр","Live preview"),b.x()+19,b.midY(),16,true,TEXT);
    }
    private void swatches(GpuCanvas c, Bounds b) {
        for (int i=0; i<5; i++)
            c.rect(b.x()+32*i,b.y()+7,27,10,5,GpuCanvas.mix(accent().get(),0xfff7f5ff,i*.2f));
    }
    private void reset() {
        var defaults = new StudioModel(model.ru);
        model.title.set(defaults.title.get()); model.action.set(defaults.action.get());
        model.palette.set(0); model.gap.set(16); model.enabled.set(true); model.volume.set(68);
        animations().set(true);
        flash(t("Настройки сброшены","Defaults restored"));
    }
    private void copy() {
        minecraft.keyboardHandler.setClipboard(model.export(animations().get()));
        flash(t("Код AudioScreen.java скопирован","Copied AudioScreen.java"));
    }
    private void flash(String text) { notice.set(text); timeout=System.nanoTime()+2_400_000_000L; }
    @Override public void tick() {
        super.tick();
        blurQuality(LabScreen.quality);
        if (System.nanoTime()>=timeout) notice.set("");
        if (interval != model.gap.get()) { interval=model.gap.get(); preview.gap(interval); reflow(); }
        savedPalette.set(model.palette.get());
        accent().set(model.color());
    }
}
