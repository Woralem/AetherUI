package dev.aetherui.client.screen;

import dev.aetherui.client.render.*;
import dev.aetherui.client.ui.*;
import net.minecraft.client.gui.screens.Screen;
import java.util.*;
import java.util.List;
import static dev.aetherui.client.ui.Ui.*;
import static dev.aetherui.client.ui.Components.*;

/** The component catalog uses only public library APIs. */
public final class GalleryScreen extends UiScreen {
    private static final UiWindow WINDOW=new UiWindow(968,680);
    private static final int WHITE=0xfff8f9ff, MUTED=0xffafb3d0;
    private static final UiImage MARK=SvgIcon.decode("""
        <svg viewBox="0 0 48 48" fill="none">
          <path fill="#b4a4ff" d="M24 2 46 20 24 46 2 20Z"/>
          <path fill="#7049e2" d="M2 20H46L24 46Z"/>
          <path fill="#efeaff" d="M24 2 34 20H14Z"/>
          <path fill="#a088fa" d="M14 20H34L24 46Z"/>
        </svg>""",112,112,-1);

    private final State<Integer> page=State.of(0),plot=State.of(0),theme=State.of(0),font=State.of(0);
    private final State<Integer> tint=State.of(0xff885cf4),blur=State.of(16),depth=State.of(0);
    private final State<Set<Integer>> flags=State.of(Set.of(0,2));
    private final State<Boolean> glass;
    private final State<String> target=State.of(""),query=State.of("");
    private final State<Integer> selected=State.of(-1);
    private final State<Integer> clock=State.of(0);
    private final boolean ru;
    private final DataTable table;
    private UiImage vista;
    private int shown=-1;
    private long start=System.nanoTime();

    public GalleryScreen(Screen parent,State<Boolean> glass,boolean ru) {
        super("Aether Gallery",968,680,parent,WINDOW);
        this.glass=glass;this.ru=ru;dragArea(78,25);
        blurQuality(LabScreen.quality);
        transitions(Spring.SMOOTH);
        var rows=new ArrayList<List<String>>();
        String[] names={"Arctic","Dune","Forest","Lunar","Nova","Coral","Dawn","Ocean","Iris","Amber","Plum","Sage"};
        for(int i=0;i<120;i++) rows.add(List.of(names[i%names.length]+" "+(i+1),List.of("Panel","Chart","Icon").get(i%3),
            ""+(i*31%207+4),""+(i*73%96+10)));
        table=new DataTable(List.of(t("Название","Name"),t("Тип","Type"),"KB",t("Слои","Layers")),rows,query,selected);
        mount();
    }

    private String t(String a,String b) { return ru?a:b; }
    private Node heading(String text) { return label(text).font(24,true,WHITE).height(34); }
    private Node small(String text) { return label(text).font(15,false,MUTED).height(22); }
    private void mount() {
        shown=page.get();
        var labels=ru?List.of("Обзор","Ввод и выбор","Таблица","Цвет и тени","Текст и фото"):
            List.of("Overview","Controls","Table","Color & shadow","Text & image");
        Node body=switch(shown) {
            case 1->inputs();
            case 2->table();
            case 3->colors();
            case 4->contentPage();
            default->overview();
        };
        Node nav=column(
            small(t("БИБЛИОТЕКА","LIBRARY")),
            sidebar(labels,page),
            spacer(),
            toggle(t("Стекло","Glass"),glass).tooltip(t("Размытие фона окна","Blur behind the window")),
            toggle(t("Анимация","Motion"),animations()),
            canvas(this::tag).height(48)
        ).width(218).padding(14).gap(12).background(0xe51c1e33,20);
        content(column(
            row(image(MARK).width(42),label("Aether Gallery").font(26,true,WHITE).height(44).width(215),
                spacer(),small("UI   /   2.7").width(96),button(t("Назад","Back"),this::onClose).width(112))
                .align(Align.CENTER).gap(12).height(50),
            row(nav,body.grow(1)).gap(18).grow(1)
        ).gap(18).padding(24).backdrop((c,b)->{
            if(glass.get())c.glass(0,0,b.w(),b.h(),26,10,0xc3111425);
            else c.gradient(0,0,b.w(),b.h(),26,0xff1c2037,0xff111324);
            for(int k=0;k<3;k++)for(int j=0;j<=k;j++)c.circle(951-j*5,655+k*5,1.6f,0x99ffffff);
        }));
    }
    private void tag(GpuCanvas c,Bounds b) {
        c.rect(b.x(),b.y(),b.w(),b.h(),12,0xff121424);
        c.circle(b.x()+18,b.midY(),4,0xff64edb1);
        c.text("MSDF   /   SDF",b.x()+33,b.midY(),14,true,0xffc2c9e6);
    }
    @Override public void tick() {
        super.tick();
        if(shown!=page.get())mount();
        if(shown==0 && animations().get()) clock.set((int)((System.nanoTime()-start)/50_000_000L));
    }
    private Node overview() {
        Node cover=canvas((c,b)->{
            float x=b.x(),y=b.y(),w=b.w(),h=b.h(),phase=clock.get()/86f;
            c.shimmer(x,y,w,h,22,0xff553bc4,0xff2a215f,phase);
            c.glow(x+w*.79f,b.midY(),210,0x8894deff);
            for(int i=0;i<4;i++) {
                float radius=65+i*21;
                c.outline(x+w-145-radius,b.midY()-radius,2*radius,2*radius,radius,1.4f,0x61f5edff);
            }
            for(int i=0;i<7;i++) {
                double a=6.283*(phase*(i%2==0?1:-1)+i*.29);
                float r=65+(i%4)*21;
                c.circle(x+w-145+(float)Math.cos(a)*r,b.midY()+(float)Math.sin(a)*r,4+i%3*2,i%2==0?0xffbdffed:-1);
            }
            c.image(MARK,x+w-181,b.midY()-36,72,72);
            c.text("Aether UI",x+28,y+53,37,true,-1);
            c.text(t("Компоненты и эффекты","Components and effects"),x+29,y+98,19,false,0xffeee9ff);
            c.rect(x+28,y+137,165,33,14,0x41080627);
            c.center("Inter   •   MSDF",x+110,y+153,15,true,WHITE);
        }).height(204);
        return column(cover,
            column(heading(t("Диаграммы","Charts")),
                tabs(ru?List.of("Линия","Столбцы","Кольцо"):List.of("Line","Bars","Ring"),plot),
                chart(()->Plot.values()[plot.get()],()->new double[]{22,34,28,61,42,58,82,67,94,72,89,104},accent()).height(0).grow(1)
            ).padding(22).gap(14).grow(1).background(0xf21e2137,20)
        ).gap(16);
    }
    private Node inputs() {
        var tags=ru?List.of("Тени","Контур","Свет","Текст","Иконка"):List.of("Shadows","Stroke","Light","Text","Icon");
        Runnable clear=()->{target.set("");toast(t("Область очищена","Cleared"));};
        var source=button(t("Перетащи меня","Drag me"),()->toast(t("Зажмите левую кнопку","Hold the left button")))
            .drag(()->"Aether UI").primary().tooltip(t("Перетащите вправо","Drag to the right")).grow(1);
        var destination=button(()->target.get().isEmpty()?t("Отпустить здесь","Drop here"):target.get(),()->{})
            .drop(value->{target.set(value);toast(t("Перенесено","Dropped"));})
            .context(new Action(t("Очистить","Clear"),clear),new Action(t("Помощь","Help"),()->modal(column(
                heading(t("Перетаскивание","Drag and drop")),
                small(t("Зажмите кнопку слева и перенесите вправо.","Drag the left button onto the right one.")),
                spacer(),button("OK",this::dismissModal).primary()
            ).padding(24).gap(10).background(0xff252840,22),472,198)))
            .grow(1);
        return column(
            heading(t("Ввод и выбор","Input controls")),
            small(t("Выпадающий список","Dropdown")),
            dropdown(List.of("Iris","Ocean","Mint","Coral","Dusk","Amber"),theme),
            small(t("Поиск по списку","Combo box")),
            comboBox(List.of("Inter","Inter Bold","Manrope","Noto Sans","Noto Serif","Roboto","Ubuntu","Verdana"),font),
            small(t("Множественный выбор","Multiple selection")),
            multiSelect(tags,flags),
            small(t("Перетащите слева направо. ПКМ откроет меню справа.","Drag to the right. Right-click the target for actions.")),
            row(source,destination).gap(12).height(44),
            spacer(),
            row(button(t("Уведомление","Toast"),()->toast(t("Готово  •  Выбрано пунктов   ","Selection count   ")+flags.get().size())).grow(1),
                button(t("Сбросить","Reset"),()->confirm(t("Сбросить выбор?","Reset selection?"),()->{
                    theme.set(0);font.set(0);flags.set(Set.of());clear.run();
                })).primary().grow(1)).gap(12).height(44)
        ).gap(12).padding(24).background(0xf21d2035,20);
    }
    private Node table() {
        return column(heading(t("Наборы данных","Data sets")),
            small(t("Нажмите на заголовок для сортировки","Click a header to change the sort order")),
            field(t("Поиск по 120 записям…","Search 120 rows…"),query),
            control(table).height(0).grow(1),
            label(()->t("Совпадений   ","Matches   ")+table.matches()+t("      Строка   ","      Source row   ")+
                (selected.get()<0?"—":selected.get()+1)).font(14,true,MUTED)
        ).padding(22).gap(14).background(0xf21e2137,20);
    }
    private Node colors() {
        Node preview=canvas((c,b)->{
            int color=tint.get();
            float x=b.x()+44,y=b.midY()-56,w=b.w()-88;
            int shadow=(color&0xffffff) | (Math.round((color>>>24)*.67f)<<24);
            c.shadow(x,y,w,112,20,0,depth.get(),blur.get(),0,shadow);
            c.rect(x,y,w,112,20,color);
            c.outline(x,y,w,112,20,1,0x66ffffff);
            c.center("Aa",b.midX(),b.midY()-18,38,true,WHITE);
            c.center(ColorPicker.hex(color),b.midX(),b.midY()+25,14,true,WHITE);
        }).height(224);
        return column(heading(t("Цвет и тени","Color and shadows")),
            small(t("Нажмите HEX, введите RRGGBB и Enter или RRGGBBAA","Click HEX, enter RRGGBB and Enter or RRGGBBAA")),
            row(colorPicker(tint).height(0).grow(1.3f),
                column(preview,small(t("Рассеивание","Softness")),slider(1,22,blur),
                    label(()->t("Смещение","Offset")+"   "+depth.get()).font(15,false,MUTED).height(22),
                    slider(-12,12,depth),
                    button(t("Применить цвет","Use accent"),()->accent().set(tint.get()|0xff000000)).primary()
                ).gap(11).grow(1)
            ).gap(16).grow(1)
        ).padding(22).gap(14).background(0xf2212339,20);
    }
    private Node contentPage() {
        if(vista==null)vista=SvgIcon.decode("""
            <svg viewBox="0 0 600 240">
              <rect width="600" height="240" fill="#202143"/>
              <circle cx="390" cy="102" r="78" fill="#443379"/>
              <circle cx="390" cy="102" r="57" fill="#aca2ff"/>
              <circle cx="390" cy="102" r="45" fill="#ffefd4"/>
              <g fill="#efeaff"><circle cx="222" cy="32" r="2"/><circle cx="309" cy="55" r="2"/>
                <circle cx="144" cy="79" r="3"/><circle cx="502" cy="34" r="2"/>
                <path d="M90 30l3 9 9 3-9 3-3 9-3-9-9-3 9-3Z"/></g>
              <path fill="#725dc4" d="M0 160L167 90 226 112 305 69 400 144 510 73 600 112V240H0Z"/>
              <path fill="#493d86" d="M0 105L193 173 295 112 365 173 490 94 600 167V240H0Z"/>
              <path fill="#976edd" d="M0 165Q280 193 600 150V240H0Z"/>
              <path fill="#c7b0ff" d="M285 178Q469 190 301 201T418 240H305Q152 219 273 198T285 178Z"/>
              <path fill="#191b33" d="M0 121Q58 169 216 197L285 240H0ZM600 110Q583 160 412 207L442 240H600Z"/>
            </svg>""",1200,480,-1);
        String article=ru?"""
            ## Векторная иллюстрация
            Колесо меняет **масштаб**, перетаскивание двигает картинку. Клавиша `Home` сбрасывает вид.

            > Рисунок загружен из локального SVG.

            - Один атлас Inter для текста
            - Прокрутка длинных документов
            - Строки с `кодом` и выделением

            ### Пример
            ```
            viewer(image).height(240)
            ```
            """:"""
            ## Vector illustration
            Scroll to **zoom** and drag to pan. Press `Home` to reset.

            > The image comes from an inline SVG.

            - Inter MSDF
            - Scrollable Markdown
            - Inline `code` and bold text
            """;
        return column(heading(t("Текст и изображения","Text and images")),viewer(vista).height(232),
            markdown(article).height(0).grow(1)).padding(22).gap(14).background(0xf21d2035,20);
    }
}
