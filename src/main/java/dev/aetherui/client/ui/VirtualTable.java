package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.aetherui.client.ui.Ui.Bounds;

/** Reads only visible rows. A data source owns ordering, filtering and stable identifiers. */
public final class VirtualTable implements Control {
    public interface Rows {
        int size();
        String cell(int row,int column);
        default boolean order(int column,boolean descending){return false;}
    }
    private static final int HEADER=36,ROW=32;
    private final List<String> columns;
    private final Rows rows;
    private final State<Integer> selection;
    private int first,sort=-1,page=1;
    private boolean reverse,dragging;
    private float grab;
    public VirtualTable(List<String> columns,Rows rows,State<Integer> selection){
        if(columns.isEmpty())throw new IllegalArgumentException("Empty header");
        this.columns=List.copyOf(columns);
        this.rows=Objects.requireNonNull(rows);this.selection=Objects.requireNonNull(selection);
    }
    public int first(){return first;}
    private int sync(Bounds b){
        int size=Math.max(0,rows.size());
        page=Math.max(1,(int)((b.h()-HEADER)/ROW));
        first=Math.clamp(first,0,Math.max(0,size-page));return size;
    }
    private float thumb(Bounds b,int n){
        float h=Math.max(0,b.h()-HEADER);
        return Math.min(h,Math.max(20,h*page/Math.max(n,1)));
    }
    private float top(Bounds b,int n){
        return b.y()+HEADER+(b.h()-HEADER-thumb(b,n))*first/Math.max(1,n-page);
    }
    private void cell(GpuCanvas c,String s,float x,float y,float w,boolean head,int color){
        c.clip(x+10,y-15,w-16,30,p->p.text(s,x+12,y,15,head,color));
    }
    @Override public void paint(GpuCanvas c,Bounds b,int accent,boolean focus,float hover){
        int n=sync(b);
        c.rect(b.x(),b.y(),b.w(),b.h(),10,0xff1c1f24);
        c.rect(b.x(),b.y(),b.w(),HEADER,8,0xff2a2e34);
        float w=(b.w()-12)/columns.size();
        if(w<18)return;
        for(int j=0;j<columns.size();j++)
            cell(c,columns.get(j)+(j==sort?(reverse?"  ↓":"  ↑"):""),b.x()+j*w,b.y()+18,w,true,0xffcad0d8);
        int current=selection.get();
        for(int k=0;k<Math.min(n-first,page);k++){
            int i=first+k;
            float y=b.y()+HEADER+k*ROW;
            if(i==current)c.rect(b.x()+4,y,b.w()-16,ROW,6,GpuCanvas.mix(0xff1c1f24,accent,.42f));
            else if((i&1)!=0)c.rect(b.x()+4,y,b.w()-16,ROW,6,0x08ffffff);
            for(int j=0;j<columns.size();j++)
                cell(c,rows.cell(i,j),b.x()+j*w,y+ROW*.5f,w,false,0xfff0f2f5);
        }
        if(n>page)c.rect(b.x()+b.w()-8,top(b,n),4,thumb(b,n),2,0xff858e98);
        if(focus)c.outline(b.x(),b.y(),b.w(),b.h(),10,1.5f,accent);
    }
    @Override public void press(Bounds b,float x,float y){
        int n=sync(b);
        dragging=x>=b.x()+b.w()-14 && y>=b.y()+HEADER && n>page;
        if(dragging){
            grab=y-top(b,n);
            if(grab<0 || grab>thumb(b,n))grab=thumb(b,n)/2;
            drag(b,x,y);
        }
    }
    @Override public void drag(Bounds b,float x,float y){
        if(!dragging)return;
        int n=sync(b);
        double fraction=(y-b.y()-HEADER-grab)/Math.max(1.0,b.h()-HEADER-thumb(b,n));
        first=(int)Math.round(Math.clamp(fraction,0,1)*Math.max(0,n-page));
    }
    @Override public void click(Bounds b,float x,float y){
        if(dragging){dragging=false;return;}
        int n=sync(b);
        if(y<b.y()+HEADER){
            int col=Math.clamp((int)((x-b.x())*columns.size()/Math.max(1,b.w()-12)),0,columns.size()-1);
            boolean desc=sort==col&&!reverse;
            if(rows.order(col,desc)){sort=col;reverse=desc;selection.set(-1);first=0;}
        }else{
            int k=(int)((y-b.y()-HEADER)/ROW);
            if(k>=0&&k<Math.min(n-first,page))selection.set(first+k);
        }
    }
    @Override public void wheel(Bounds b,float x,float y,double step){
        int n=sync(b);first=Math.clamp((long)first-(int)Math.signum(step)*3,0,Math.max(0,n-page));
    }
    @Override public boolean key(int key,boolean shift){
        int n=rows.size();
        if(n<=0)return false;
        long current=selection.get();
        long next=switch(key){
            case KEY_HOME->0;case KEY_END->n-1;
            case KEY_DOWN->current<0?first:current+1;
            case KEY_UP->current<0?first:current-1;
            case KEY_PAGEUP->current-page;
            case KEY_PAGEDOWN->current+page;
            default->Long.MIN_VALUE;
        };
        if(next==Long.MIN_VALUE)return false;
        int index=Math.clamp(next,0,n-1);
        selection.set(index);
        first=Math.clamp(first,Math.max(0,index-page+1),index);return true;
    }
}
