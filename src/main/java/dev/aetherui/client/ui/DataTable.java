package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import dev.aetherui.client.ui.Ui.Bounds;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

/** Immutable row snapshot. Selection is the source row index even when sorting or searching. */
public final class DataTable implements Control {
    private static final float HEAD=40,ROW=36;
    private final List<String> columns;
    private final List<List<String>> rows;
    private final State<String> search;
    private final State<Integer> selected;
    private final List<Integer> order=new ArrayList<>();
    private int sort=-1,first;
    private String query;
    private boolean reverse;
    public DataTable(List<String> columns,List<List<String>> rows,State<String> search,State<Integer> selected) {
        this.columns=List.copyOf(columns);this.rows=rows.stream().map(List::copyOf).toList();
        if(columns.isEmpty() || rows.stream().anyMatch(row->row.size()!=columns.size()))
            throw new IllegalArgumentException("Column count mismatch");
        this.search=search;this.selected=selected;
    }
    private void sync() {
        String next=search.get().strip().toLowerCase(Locale.ROOT);
        if(next.equals(query))return;
        query=next; order.clear(); first=0;
        for(int i=0;i<rows.size();i++) {
            if(query.isEmpty() || rows.get(i).stream().anyMatch(s->s.toLowerCase(Locale.ROOT).contains(query))) order.add(i);
        }
        if(sort<0)return;
        // Choose one comparator for the whole column to preserve transitivity on mixed data.
        boolean numeric=order.stream().allMatch(i->rows.get(i).get(sort).matches("-?[0-9]+(\\.[0-9]+)?"));
        Comparator<Integer> cmp=numeric?Comparator.comparingDouble(i->Double.parseDouble(rows.get(i).get(sort))):
            Comparator.comparing(i->rows.get(i).get(sort),String.CASE_INSENSITIVE_ORDER);
        order.sort(reverse?cmp.reversed():cmp);
    }
    public void sortBy(int column,boolean descending) {
        sort=Objects.checkIndex(column,columns.size());reverse=descending;query=null;sync();
    }
    public int matches() { sync();return order.size(); }
    public int sourceRow(int visible) { sync();return order.get(visible); }
    private int capacity(Bounds b) { return Math.max(1,(int)((b.h()-HEAD)/ROW)); }
    public void paint(GpuCanvas c,Bounds b,int accent,boolean focus,float hover) {
        sync();
        int visible=capacity(b);
        first=Math.min(first,Math.max(0,order.size()-visible));
        c.rect(b.x(),b.y(),b.w(),b.h(),12,0xff16192a);
        c.rect(b.x(),b.y(),b.w(),HEAD,10,0xff2b2e47);
        float w=b.w()/columns.size();
        for(int j=0;j<columns.size();j++) {
            String text=columns.get(j)+(sort==j?(reverse?"  ↓":"  ↑"):"");
            cell(c,text,b.x()+j*w,b.y()+20,w,true,0xffccd2f4);
        }
        if(order.isEmpty())c.text("Нет совпадений",b.x()+14,b.y()+64,15,false,0xffa0a6c5);
        int active=selected.get();
        for(int k=first;k<Math.min(order.size(),first+visible);k++) {
            int id=order.get(k);
            float y=b.y()+HEAD+(k-first)*ROW;
            if(active==id || k%2==1)c.rect(b.x()+3,y,b.w()-6,ROW,7,active==id?GpuCanvas.mix(0xff171a30,accent,.38f):0x0bffffff);
            for(int j=0;j<columns.size();j++)
                cell(c,rows.get(id).get(j),b.x()+j*w,y+ROW/2,w,false,0xffefefff);
        }
        if(order.size()>visible)c.rect(b.x()+b.w()-5,b.y()+HEAD+first*ROW*visible/order.size(),3,
            Math.max(5,visible*ROW*visible/order.size()),1.5f,accent);
    }
    private void cell(GpuCanvas c,String s,float x,float y,float w,boolean bold,int ink) {
        c.clip(x+10,y-17,w-15,34,p->p.text(s,x+12,y,15,bold,ink));
    }
    public void click(Bounds b,float x,float y) {
        sync();
        if(y<b.y()+HEAD) {
            int col=Math.clamp((int)((x-b.x())/b.w()*columns.size()),0,columns.size()-1);
            sortBy(col,sort==col && !reverse);
        } else {
            int i=first+(int)((y-b.y()-HEAD)/ROW);
            if(i<order.size() && i<first+capacity(b))selected.set(order.get(i));
        }
    }
    public void wheel(Bounds b,float x,float y,double step) {
        sync();first=Math.clamp(first-(int)Math.signum(step)*3,0,Math.max(0,order.size()-capacity(b)));
    }
    public boolean key(int key,boolean shift) {
        if(key!=KEY_UP && key!=KEY_DOWN)return false;
        sync();
        if(!order.isEmpty()) {
            int i=Math.clamp(order.indexOf(selected.get())+(key==KEY_UP?-1:1),0,order.size()-1);
            selected.set(order.get(i));first=i;
        }
        return true;
    }
}
