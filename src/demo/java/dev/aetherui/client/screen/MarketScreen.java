package dev.aetherui.client.screen;

import dev.aetherui.client.render.*;
import dev.aetherui.client.ui.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.List;
import java.util.Objects;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.aetherui.client.ui.Ui.*;
import static dev.aetherui.client.screen.MarketData.*;
import static dev.aetherui.client.render.GpuCanvas.*;

/** Example of a consumer-owned market view. No web, world or server access in the data model. */
public final class MarketScreen extends UiScreen {
    public interface Actions {
        void locate(Lot lot);
        void website(String itemId);
    }
    private static final int TEXT=0xfff3f5f6, SUB=0xffb9bec5, MUTED=0xff989fa8, AQUA=0xff62dfd0;
    private static final int PAGE=0xff15171a, PANEL=0xff212428, RAISED=0xff303439, RULE=0x18ffffff;
    private static final Theme THEME=new Theme(0xff258478,PANEL,RAISED,TEXT,MUTED,0xff292c31);
    private static final Style INPUT=Style.DEFAULT.radius(8);
    private static final UiWindow WINDOW=new UiWindow(1040,780);
    private static final Identifier INGOT=Identifier.withDefaultNamespace("item/netherite_ingot");
    private final State<Boolean> glass, wide=State.of(true);
    private final State<Integer> units=State.of(0), period=State.of(1);
    private final State<String> query=State.of("");
    private final MarketData data;
    private final boolean ru;
    private final Actions actions;
    private final Listings listings;
    private final ItemStack item;
    private final Node itemSlot;

    public MarketScreen(Screen parent,State<Boolean> glass,boolean ru){
        this(parent,glass,ru,MarketData.example(ru),
            Minecraft.getInstance().level==null?ItemStack.EMPTY:new ItemStack(Items.NETHERITE_INGOT),null);
    }
    /** Pass a snapshot, the actual stack and callbacks owned by the host mod. */
    public MarketScreen(Screen parent,State<Boolean> glass,boolean ru,MarketData data,ItemStack item,Actions actions){
        super(data.name(),1040,780,parent,WINDOW);
        this.glass=Objects.requireNonNull(glass);
        this.data=data; this.ru=ru; this.actions=actions; this.item=item.copy();
        itemSlot=spacer().grow(0).width(64).height(56);
        responsive(592).dragArea(88,20);
        listings=new Listings();
        Node unit=Components.segments(units,t("За 1 шт.","Per item"),t("За 64 шт.","Per 64")).width(192);
        Node periodTabs=Components.segments(period,t("24 ч","24 h"),t("7 дн","7 d"),t("30 дн","30 d")).width(192);
        content(column(
            row(itemSlot,canvas(this::title).grow(1),unit).gap(12).align(Align.CENTER).height(56),
            gap(16), canvas(this::summary).height(100).id("Market summary"),
            gap(16), row(canvas(this::legend).grow(1),periodTabs).align(Align.CENTER).height(36),
            control(new History()).height(176).id("Price history"),
            gap(16),row(canvas(this::count).grow(1),
                field(t("Поиск по лотам","Search listings"),query).height(36).style(INPUT).width(232)
            ).align(Align.CENTER).height(36),gap(8),
            control(listings).height(224).style(INPUT).id("Listings"),
            gap(12),row(action(t("Назад","Back"),this::onClose,false).width(100),
                canvas(this::range).grow(1),
                action(t("На сайт","Website"),this::website,false).width(112),
                action(t("Найти бочку","Find barrel"),this::locate,true).width(152)
            ).gap(12).height(36)
        ).padding(24).theme(THEME).backdrop(this::background));
    }
    private static Node gap(int h){return spacer().grow(0).height(h);}
    private String t(String a,String b){return ru?a:b;}
    private int factor(){return units.get()==1?64:1;}
    private String price(double n){return number(n,factor(),ru);}
    private static Node action(String caption,Runnable go,boolean primary){
        return button(caption,go).style(INPUT).font(15,false,primary?PAGE:TEXT)
            .background(primary?0xffe9edef:RAISED,8).height(36);
    }
    private static void right(GpuCanvas c,String s,float x,float y,int size,int ink){
        c.text(s,x-measure(s,size,false),y,size,false,ink);
    }
    private static void gem(GpuCanvas c,float x,float y){
        c.line(x-8,y-2,x+8,y-2,1.5f,AQUA);
        for(int sign:new int[]{-1,1}){
            c.line(x,y+7,x+sign*8,y-2,1.5f,AQUA);
            c.line(x+sign*8,y-2,x+sign*4,y-6,1.5f,AQUA);
            c.line(x,y+7,x+sign*3,y-2,1,AQUA);
            c.line(x+sign*3,y-2,x,y-6,1,AQUA);
        }
        c.line(x-4,y-6,x+4,y-6,1.5f,AQUA);
    }
    private void background(GpuCanvas c,Bounds b){
        if(glass.get())c.glass(0,0,b.w(),b.h(),20,10,0xee0d0f12);
        else c.rect(0,0,b.w(),b.h(),20,PAGE);
        for(int i=0;i<2;i++)c.line(b.w()-16-i*5,b.h()-12,b.w()-12,b.h()-16-i*5,1.5f,MUTED);
    }
    @Override protected void compose(GuiGraphicsExtractor gui){
        super.compose(gui);
        if(modalOpen())return;
        var b=itemSlot.bounds();
        if(!item.isEmpty())drawItem(gui,item,b);
        else if(actions==null){
            // At the title screen the world has not bound item components yet.
            var sprite=minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS).getSprite(INGOT);
            int x=Math.round(b.midX()-28),y=Math.round(b.midY()-28);
            gui.blit(sprite.atlasLocation(),x,y,x+56,y+56,sprite.getU0(),sprite.getU1(),sprite.getV0(),sprite.getV1());
        }
    }
    private void title(GpuCanvas c,Bounds b){
        float x=b.x(),y=b.midY();
        float available=b.w()-(actions==null && wide.get()?128:0);
        float size=Math.min(28,28*available/Math.max(1,measure(data.name(),28,false)));
        c.text(data.name(),x,y-10,size,false,TEXT);
        c.text(data.category()+"   /   "+data.itemId(),x,y+18,14,false,SUB);
        if(actions==null && wide.get())right(c,t("Демо-данные","Demo data"),b.x()+b.w()-12,y,14,MUTED);
    }
    @Override protected void onFrame(double seconds){
        wide.set(viewportWidth()>=824);
        listings.sync();
    }
    private void summary(GpuCanvas c,Bounds b){
        float w=b.w(),x=b.x(),y=b.y();
        c.rect(x,y,w,100,12,0xff202327);
        c.outline(x,y,w,100,12,1,RULE);
        boolean full=wide.get();
        float first=w*(full?.22f:.23f),middle=(w-first)/2;
        for(int i=0;i<3;i++){
            float start=i==0?x:x+first+(i-1)*middle;
            if(i>0)c.rect(start,y+16,1,68,0,RULE);
            float left=start+(full?24:12);
            Summary s=data.summary().get(Period.values()[i]);
            String name=switch(i){case 0->t("За час","Last hour");case 1->t("За сутки","Last day");default->t("За неделю","Last week");};
            c.text(name,left,y+22,14,false,SUB);
            if(s==null){
                c.text(t("Нет данных","No data"),left,y+54,full?20:16,false,MUTED);
                continue;
            }
            String value=price(s.median());
            c.text(value,left,y+52,28,false,TEXT);
            float end=left+measure(value,28,false);
            gem(c,end+20,y+52);
            if(s.changePercent()!=null){
                String change=(s.changePercent()>0?"+":"")+number(s.changePercent(),1,ru)+"%";
                c.text(change,end+44,y+52,14,false,s.changePercent()>0?0xfff39a89:AQUA);
            }
            String low=price(s.minimum()),avg=price(s.average());
            if(full){
                String caption=t("Мин. ","Min. ")+low+t("    Сред. ","    Avg. ")+avg;
                c.text(caption,left,y+80,14,false,SUB);
                right(c,t("Лотов  ","Lots  ")+s.lots(),start+(i==0?first:middle)-20,y+22,14,MUTED);
            }else{
                right(c,"× "+s.lots(),start+(i==0?first:middle)-12,y+22,13,MUTED);
                c.text(t("Мин. ","Min. ")+low+t("  Ср. ","  Avg. ")+avg,left,y+80,12,false,SUB);
            }
        }
    }
    private void legend(GpuCanvas c,Bounds b){
        float x=b.x(),y=b.midY();
        c.text(t("История цен","Price history"),x,y,20,false,TEXT);
        if(wide.get()){
            c.line(x+172,y,x+192,y,3,AQUA);
            c.text(t("Медиана","Median"),x+200,y,14,false,SUB);
            c.line(x+288,y,x+308,y,2,MUTED);
            c.text(t("Минимум","Minimum"),x+316,y,14,false,SUB);
            if(b.w()>600)c.text(t("в алмазах","in diamonds"),x+412,y,14,false,MUTED);
        }else{
            c.text(t("Медиана","Median"),x+156,y,14,false,AQUA);
            c.text(t("Минимум","Minimum"),x+240,y,14,false,MUTED);
        }
    }
    private void count(GpuCanvas c,Bounds b){
        String name=t("Текущие лоты","Current listings");
        c.text(name,b.x(),b.midY(),20,false,TEXT);
        String count=query.get().isBlank()?data.lots().size()+t(" из "," of ")+data.total():""+listings.rows.get().size();
        c.text(count,b.x()+measure(name,20,false)+12,b.midY(),16,false,MUTED);
    }
    private void range(GpuCanvas c,Bounds b){
        int n=listings.rows.get().size(),start=listings.first.get();
        String label=n==0?t("Нет лотов","No listings"): (start+1)+"–"+Math.min(start+Listings.VISIBLE,n)+t(" из "," of ")+n;
        if(wide.get() && actions==null)label+=t("     ·     График по снимку","     ·     Chart from screenshot");
        if(!wide.get() && actions==null)label=t("Демо-данные","Demo data");
        c.text(label,b.x()+8,b.midY(),14,false,MUTED);
    }
    private final class History implements Control {
        private final List<List<Sample>> series=List.of(data.window(24),data.window(168),data.window(720));
        private int hot=-1, pinned=-1,lastPeriod=-1;
        private int hours(){return switch(period.get()){case 0->24;case 1->168;default->720;};}
        private List<Sample> samples(){
            if(lastPeriod!=period.get()){pinned=hot=-1;lastPeriod=period.get();}
            return series.get(lastPeriod);
        }
        private String time(double h){
            if(h==0)return t("Сейчас","Now");
            if(hours()>24 && h>=24 && h%24==0)return "−"+Math.round(h/24)+t(" дн"," d");
            return "−"+Math.round(h)+t(" ч"," h");
        }
        private float x(Bounds b,double h){return b.x()+48+(b.w()-80)*(1-(float)(h/hours()));}
        private int nearest(Bounds b,float mx){
            var points=samples();
            if(points.isEmpty() || mx<x(b,points.getFirst().hoursAgo())-20 || mx>x(b,points.getLast().hoursAgo())+20)return -1;
            int lo=0,hi=points.size()-1;
            while(lo<hi){
                int i=(lo+hi)/2;
                if(mx<x(b,(points.get(i).hoursAgo()+points.get(i+1).hoursAgo())/2))hi=i;else lo=i+1;
            }
            return lo;
        }
        public boolean pointer(Bounds b,float x,float y,boolean inside){
            int next=inside && y<b.y()+148?nearest(b,x):-1;
            if(next==hot)return false;
            hot=next;return true;
        }
        public void click(Bounds b,float x,float y){
            int i=nearest(b,x);
            pinned=pinned==i?-1:i;
        }
        public boolean key(int k,boolean shift){
            int n=samples().size();
            if(k==KEY_ESCAPE && pinned>=0){pinned=-1;return true;}
            if(n==0 || (k!=KEY_LEFT && k!=KEY_RIGHT))return false;
            pinned=pinned<0?(k==KEY_RIGHT?0:n-1):Math.clamp(pinned+(k==KEY_RIGHT?1:-1),0,n-1);
            return true;
        }
        public void paint(GpuCanvas c,Bounds b,int accent,boolean focused,float hover){
            var points=samples();
            if(points.isEmpty()){
                c.center(t("Нет данных за этот период","No data for this period"),b.midX(),b.midY(),16,false,MUTED);
                return;
            }
            float top=b.y()+20,height=116;
            double low=Double.POSITIVE_INFINITY,high=0;
            for(var p:points){low=Math.min(low,p.minimum());high=Math.max(high,p.median());}
            double step=Math.max(1,Math.ceil((high-low)/5));
            double base=Math.max(0,Math.floor(low/step)*step);
            int ticks=Math.max(2,(int)Math.ceil((high-base)/step));
            double range=step*ticks;
            for(int i=0;i<=ticks;i++){
                float y=top+height*(ticks-i)/ticks;
                c.rect(b.x()+48,y,b.w()-80,1,0,RULE);
                right(c,price(base+i*step),b.x()+36,y,13,MUTED);
            }
            int ticksX=switch(period.get()){case 0->4;case 1->7;default->6;};
            for(int i=0;i<=ticksX;i++){
                int h=hours()*i/ticksX;
                c.center(time(h),x(b,h),b.y()+160,13,false,MUTED);
            }
            // Short smooth transitions stay within the measured price range of each segment.
            int active=pinned>=0?pinned:hot;
            for(int line=0;line<2;line++){
                boolean main=line==1;
                float prevX=0,prevY=0;
                for(int i=0;i<points.size();i++){
                    var p=points.get(i);
                    float px=x(b,p.hoursAgo()),py=1-(float)(((main?p.median():p.minimum())-base)/range);
                    if(i>0){
                        int pieces=py==prevY?1:Math.clamp((int)((px-prevX)/6),1,12);
                        float ax=prevX,ay=prevY;
                        for(int j=1;j<=pieces;j++){
                            float u=(float)j/pieces,bx=prevX+(px-prevX)*u,by=prevY+(py-prevY)*(u*u*(3-2*u));
                            if(main)c.area(ax,top,bx-ax,height,ay,by,0x3962dfd0,0x0062dfd0);
                            c.line(ax,top+ay*height,bx,top+by*height,main?3:2,main?AQUA:MUTED);
                            ax=bx;ay=by;
                        }
                    }
                    prevX=px;prevY=py;
                }
            }
            int index=active>=0?active:points.size()-1;
            var point=points.get(index);
            float mx=x(b,point.hoursAgo());
            if(active>=0)c.rect(mx,top-8,1,height+16,0,0x66ffffff);
            for(int i=0;i<2;i++){
                float my=top+height*(1-(float)(((i==0?point.minimum():point.median())-base)/range));
                c.circle(mx,my,6,PAGE);
                c.circle(mx,my,4,i==0?SUB:AQUA);
            }
            if(active>=0){
                float left=mx>b.midX()?mx-204:mx+16,y=top+12;
                c.rect(left,y,188,88,8,0xff292d31);
                c.outline(left,y,188,88,8,1,0x25ffffff);
                int h=(int)Math.round(point.hoursAgo());
                String ago=h<24?time(h):"−"+h/24+t(" дн "," d ")+h%24+t(" ч"," h");
                c.text(ago,left+12,y+18,13,false,SUB);
                c.text(t("Медиана","Median"),left+12,y+44,14,false,TEXT);
                right(c,price(point.median()),left+176,y+44,14,AQUA);
                c.text(t("Минимум","Minimum"),left+12,y+68,14,false,TEXT);
                right(c,price(point.minimum()),left+176,y+68,14,TEXT);
            }else if(points.getFirst().hoursAgo()<hours()*.5){
                c.text(t("Раньше данных нет","No earlier samples"),b.x()+72,top+12,14,false,SUB);
            }
        }
    }

    private final class Listings implements Control {
        static final int VISIBLE=6, ROW=32;
        private final State<List<Lot>> rows=State.of(data.lots());
        private final State<Integer> first=State.of(0);
        private Sort sort=Sort.PRICE;
        private boolean desc, scrolling;
        private String previous;
        private int selected=-1,over=-1,column=-1;
        private final String[] headers=ru?new String[]{"Цена","В бочке","Координаты","Продавец","Табличка","Давность"}:
            new String[]{"Price","In barrel","Coordinates","Seller","Sign","Age"};
        void sync(){
            String text=query.get();
            if(text.equals(previous))return;
            previous=text;
            rows.set(data.filter(text,sort,desc));
            selected=-1;
            first.set(0);
        }
        private int limit(){return Math.max(0,rows.get().size()-VISIBLE);}
        private void scroll(int delta){first.set(Math.clamp(first.get()+delta,0,limit()));}
        private void reveal(int index){
            selected=Math.clamp(index,0,rows.get().size()-1);
            first.set(Math.clamp(first.get(),Math.max(0,selected-VISIBLE+1),selected));
        }
        private float start(Bounds b,int i){
            boolean full=b.w()>=776;
            float f=switch(i){
                case 0->0;
                case 1->full?.11f:.16f;
                case 2->full?.24f:.36f;
                case 3->full?.43f:.61f;
                case 4->full?.62f:1;
                case 5->full?.87f:1;
                default->1;
            };
            return b.x()+(b.w()-12)*f;
        }
        private int hit(Bounds b,float x){
            for(int i=0;i<6;i++)if(x<start(b,i+1))return i;
            return -1;
        }
        private int rowAt(Bounds b,float y){return (int)((y-b.y())/ROW)-1;}
        public boolean pointer(Bounds b,float x,float y,boolean inside){
            int row=inside?rowAt(b,y):-2;
            int col=row==-1?hit(b,x):-1;
            if(row==over && col==column)return false;
            over=row;column=col;return true;
        }
        public void wheel(Bounds b,float x,float y,double delta){
            if(delta!=0)scroll(delta>0?-1:1);
        }
        public void press(Bounds b,float x,float y){
            scrolling=x>=b.x()+b.w()-12 && limit()>0 && y>=b.y()+ROW;
            if(scrolling)drag(b,x,y);
        }
        public void drag(Bounds b,float x,float y){
            if(scrolling)first.set(Math.clamp(Math.round((y-b.y()-ROW)*rows.get().size()/(ROW*VISIBLE)-VISIBLE/2f),0,limit()));
        }
        public void click(Bounds b,float x,float y){
            if(scrolling)return;
            int row=rowAt(b,y);
            if(row==-1){
                int col=hit(b,x);
                if(col<0)return;
                Sort next=Sort.values()[col];
                desc=next==sort && !desc;
                sort=next;previous=null;sync();
            }else{
                int i=first.get()+row;
                if(i>=rows.get().size())return;
                if(selected==i){locate();return;}
                selected=i;
                if(actions!=null)actions.locate(rows.get().get(i));
            }
        }
        public boolean key(int k,boolean shift){
            if(rows.get().isEmpty())return false;
            switch(k){
                case KEY_RETURN,KEY_SPACE->locate();
                case KEY_UP->reveal(selected-1);
                case KEY_DOWN->reveal(selected+1);
                case KEY_PAGEUP->reveal(selected-VISIBLE);
                case KEY_PAGEDOWN->reveal(selected+VISIBLE);
                case KEY_HOME->reveal(0);
                case KEY_END->reveal(rows.get().size()-1);
                default->{return false;}
            }
            return true;
        }
        Lot current(){
            sync();
            return rows.get().isEmpty()?null:rows.get().get(selected>=0?selected:first.get());
        }
        public void paint(GpuCanvas c,Bounds b,int accent,boolean focused,float hover){
            var list=rows.get();
            int n=b.w()>=776?6:4;
            float top=b.y(),left=b.x(),w=b.w();
            c.rect(left,top,w,ROW,8,PANEL);
            for(int i=0;i<n;i++){
                float x=start(b,i),end=start(b,i+1);
                boolean sorted=sort.ordinal()==i;
                if(i==column)c.rect(x,top,end-x,ROW,8,RAISED);
                String s=headers[i]+(sorted?(desc?" ↓":" ↑"):"");
                int color=sorted?TEXT:SUB;
                if(i==0 || i==1 || i==5)right(c,s,end-12,top+16,13,color);
                else c.text(s,x+12,top+16,13,false,color);
            }
            if(list.isEmpty()){
                c.center(query.get().isBlank()?t("Лотов пока нет","No listings yet"):t("Ничего не найдено","No matches"),
                    b.midX(),b.midY()+16,16,false,SUB);
                return;
            }
            for(int row=0;row<VISIBLE && row+first.get()<list.size();row++){
                int i=row+first.get();
                Lot l=list.get(i);
                float y=top+(row+1)*ROW,cy=y+ROW/2;
                if(i==selected || row==over)c.rect(left,y,w-12,ROW,6,i==selected?0xff233b3b:PANEL);
                if(i==selected)c.rect(left,y+6,3,ROW-12,1.5f,AQUA);
                if(row!=0)c.rect(left,y,w-12,1,0,0x10ffffff);
                digits(c,""+l.cost(units.get()==1),start(b,1)-12,cy,TEXT);
                digits(c,""+l.stock(),start(b,2)-12,cy,SUB);
                float coord=start(b,2)+12;
                digits(c,""+l.x(),coord+24,cy,SUB);
                digits(c,""+l.y(),coord+60,cy,SUB);
                digits(c,""+l.z(),coord+104,cy,SUB);
                cell(c,l.seller(),start(b,3),start(b,4),cy,TEXT);
                if(n==6){
                    cell(c,l.sign(),start(b,4),start(b,5),cy,SUB);
                    right(c,l.age(ru),start(b,6)-12,cy,14,SUB);
                }
            }
            if(limit()>0){
                float unit=ROW*VISIBLE/(float)list.size();
                c.rect(left+w-4,top+ROW,4,ROW*VISIBLE,2,PANEL);
                c.rect(left+w-4,top+ROW+unit*first.get(),4,unit*VISIBLE,2,MUTED);
            }
        }
        private void digits(GpuCanvas c,String s,float end,float y,int color){
            for(int i=s.length()-1;i>=0;i--,end-=10)
                c.center(String.valueOf(s.charAt(i)),end-5,y,15,false,color);
        }
        private void cell(GpuCanvas c,String text,float x,float limit,float cy,int color){
            c.clip(x+12,cy-14,limit-x-24,28,p->p.text(text,x+12,cy,15,false,color));
        }
    }

    private void locate(){
        var lot=listings.current();
        if(lot==null){toast(t("Нет подходящих лотов","No matching listings"));return;}
        if(actions!=null){actions.locate(lot);return;}
        String coordinates="X   "+lot.x()+"        Y   "+lot.y()+"        Z   "+lot.z();
        dialog(t("Бочка продавца ","Barrel of ")+lot.seller(),coordinates,
            lot.sign()+"   ·   "+lot.age(ru),t("Скопировать координаты","Copy coordinates"),lot.coords());
    }
    private void website(){
        if(actions!=null){actions.website(data.itemId());return;}
        dialog(t("Сайт рынка","Market website"),data.name(),
            t("В демоверсии адрес сайта не задан","No website configured in this demo"),
            t("Скопировать ID предмета","Copy item ID"),data.itemId());
    }
    private void dialog(String title,String value,String info,String caption,String copy){
        modal(column(label(title).font(20,false,TEXT).height(28),
            label(value).font(24,false,AQUA).height(36),
            label(info).font(15,false,SUB).height(24),
            row(action(t("Закрыть","Close"),this::dismissModal,false).width(120),
                action(caption,()->{minecraft.keyboardHandler.setClipboard(copy);dismissModal();toast(t("Скопировано","Copied"));},true)
                    .grow(1)).gap(12).height(36)
        ).theme(THEME).gap(12).padding(24).background(PANEL,16),468,208);
    }
}
