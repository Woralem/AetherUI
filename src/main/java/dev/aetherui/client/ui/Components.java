package dev.aetherui.client.ui;

import dev.aetherui.client.render.*;
import dev.aetherui.client.ui.Ui.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;
import static dev.aetherui.client.ui.Ui.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class Components {
    private Components() {}
    public static Node dropdown(List<String> items,State<Integer> index) { return single(items,index,false); }
    public static Node comboBox(List<String> items,State<Integer> index) { return single(items,index,true); }
    private static Node single(List<String> items,State<Integer> index,boolean filter) {
        var names=List.copyOf(items);
        return control(new Choice(names,i->i==index.get(),index::set,filter,false,()->{
            int i=index.get();return i>=0 && i<names.size()?names.get(i):"—";
        }));
    }
    public static Node multiSelect(List<String> names,State<Set<Integer>> selected) {
        var items=List.copyOf(names);
        return control(new Choice(items,i->selected.get().contains(i),i->{
            var next=new LinkedHashSet<>(selected.get());
            if(!next.remove(i))next.add(i);
            selected.set(Set.copyOf(next));
        },false,true,()->{
            var ids=selected.get();
            return ids.isEmpty()?"—":ids.stream().filter(i->i>=0 && i<items.size()).sorted().map(items::get)
                .collect(Collectors.joining(", "));
        }));
    }

    public static Node tabs(List<String> names, State<Integer> selected) { return nav(names,selected,false); }
    public static Node sidebar(List<String> names, State<Integer> selected) { return nav(names,selected,true); }
    private static Node nav(List<String> names,State<Integer> state,boolean vertical) {
        if(names.isEmpty()) throw new IllegalArgumentException("Empty navigation");
        var items=List.copyOf(names);
        return control(new Control() {
            public void paint(GpuCanvas c,Bounds b,int accent,boolean focus,float hover) {
                c.rect(b.x(),b.y(),b.w(),b.h(),12,0xff171a2d);
                int count=items.size();
                float w=b.w()/(vertical?1:count),h=b.h()/(vertical?count:1);
                for(int i=0;i<count;i++) {
                    float x=b.x()+(vertical?0:w*i), y=b.y()+(vertical?h*i:0);
                    boolean on=i==state.get();
                    if(on) {
                        c.rect(x+4,y+4,w-8,h-8,10,GpuCanvas.mix(0xff1b1c30,accent,.45f));
                        if(vertical) c.rect(x+5,y+12,3,h-24,1.5f,accent);
                    }
                    String s=items.get(i);
                    float size=Math.max(1,Math.min(15,15*(w-30)/Math.max(1,GpuCanvas.measure(s,15,on))));
                    int color=on?-1:0xffacaec9;
                    if(vertical)c.text(s,x+19,y+h/2,size,on,color);
                    else c.center(s,x+w/2,y+h/2,size,on,color);
                }
            }
            public void click(Bounds b,float x,float y) {
                float ratio=vertical?(y-b.y())/b.h():(x-b.x())/b.w();
                state.set(Math.clamp((int)(ratio*items.size()),0,items.size()-1));
            }
            public boolean key(int k,boolean shift) {
                int step=switch(k) {
                    case com.mojang.blaze3d.platform.InputConstants.KEY_LEFT,com.mojang.blaze3d.platform.InputConstants.KEY_UP->-1;
                    case com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT,com.mojang.blaze3d.platform.InputConstants.KEY_DOWN->1;
                    default->0;
                };
                if(step!=0) state.set(Math.floorMod(state.get()+step,items.size()));
                return step!=0;
            }
        }).height(vertical?items.size()*48:46);
    }

    public static Node segments(State<Integer> state,String... labels){
        if(labels.length==0)throw new IllegalArgumentException("No segments");
        var items=List.of(labels);
        return control(new Control(){
            int over=-1;
            int index(Bounds b,float x){return Math.clamp((int)((x-b.x())*items.size()/b.w()),0,items.size()-1);}
            public boolean pointer(Bounds b,float x,float y,boolean inside){
                int next=inside?index(b,x):-1;
                if(next==over)return false;
                over=next;return true;
            }
            public void paint(GpuCanvas c,Bounds b,int accent,boolean focused,float hover){
                c.rect(b.x(),b.y(),b.w(),b.h(),8,0xff22252a);
                float w=b.w()/items.size();
                for(int i=0;i<items.size();i++){
                    float x=b.x()+i*w;
                    boolean on=i==state.get();
                    if(on || i==over)c.rect(x+4,b.y()+4,w-8,b.h()-8,4,on?GpuCanvas.mix(0xff383c42,accent,.24f):0xff303439);
                    c.center(items.get(i),x+w/2,b.midY(),14,false,on?0xfff3f5f6:0xffb9bec5);
                }
            }
            public void click(Bounds b,float x,float y){state.set(index(b,x));}
            public boolean key(int key,boolean shift){
                int d=switch(key){case KEY_LEFT->-1;case KEY_RIGHT,KEY_SPACE,KEY_RETURN->1;default->0;};
                if(d!=0)state.set(Math.floorMod(state.get()+d,items.size()));
                return d!=0;
            }
        }).height(36).style(Style.DEFAULT.radius(8));
    }
    public enum Plot { LINE, BARS, DONUT }
    public static Node chart(Supplier<Plot> type,Supplier<double[]> values,State<Integer> accent) {
        return canvas((c,b)->plot(c,b,values.get(),type.get(),accent.get(),-1)).height(180);
    }
    private static void plot(GpuCanvas c,Bounds b,double[] data,Plot mode,int base,int active){
            if(data.length==0)return;
            double min=0,max=0,total=0;
            for(double d:data) {
                if(!Double.isFinite(d)) return;
                min=Math.min(min,d);max=Math.max(max,d);total+=Math.max(0,d);
            }
            if(mode==Plot.DONUT) {
                if(total<=0)return;
                float r=Math.min(b.w(),b.h())*.45f;
                double sum=0;
                for(int i=0;i<data.length;i++) {
                    if(data[i]<=0)continue;
                    double start=sum/total;
                    sum+=data[i];
                    int color=GpuCanvas.mix(base,i%2==0?0xff69f5cd:0xffefa2ff,(float)i/data.length);
                    c.sector(b.midX(),b.midY(),r,r*.28f,start,sum/total,color);
                }
                c.center(Long.toString(Math.round(total)),b.midX(),b.midY(),Math.min(28,r*.45f),true,-1);
                return;
            }
            float w=b.w()-20,h=b.h()-24;
            double range=max==min?1:max-min;
            float zero=b.y()+12+(float)(max/range)*h,dx=w/Math.max(1,data.length-1);
            for(int i=0;i<=4;i++) c.rect(b.x()+10,b.y()+12+h*i/4,w,1,0,0x26ffffff);
            final float marker=4.5f, stroke=3;
            float lastX=0,lastY=0;
            for(int i=0;i<data.length;i++) {
                float x=b.x()+10+dx*i,y=zero-(float)(data[i]/range)*h;
                if(mode==Plot.LINE) {
                    // Include the round cap in the inset. No stroke can reach a marker's centre.
                    if(i>0) {
                        float vx=x-lastX,vy=y-lastY;
                        float length=(float)Math.hypot(vx,vy);
                        float inset=marker+stroke*.5f+1;
                        if(length>2*inset) {
                            float t=inset/length;
                            c.line(lastX+vx*t,lastY+vy*t,x-vx*t,y-vy*t,stroke,base);
                        }
                    }
                    lastX=x;lastY=y;
                } else {
                    float bin=w/data.length;
                    c.gradient(b.x()+10+bin*(i+.12f),Math.min(y,zero),bin*.76f,Math.abs(y-zero),6,
                        GpuCanvas.mix(base,-1,.28f),base);
                }
            }
            if(mode==Plot.LINE)for(int i=0;i<data.length;i++)
                c.circle(b.x()+10+dx*i,zero-(float)(data[i]/range)*h,marker,i==active?base:0xfff1eaff);
    }
    /** Inspect a point with the mouse or keyboard. A click pins the index in selection. */
    public static Node lineChart(Supplier<double[]> values,State<Integer> accent,State<Integer> selection){
        return control(new Control(){
            int hot=-1;
            private int nearest(Bounds b,float x){
                int n=values.get().length;
                return n==0?-1:Math.clamp(Math.round((x-b.x()-10)/Math.max(1,b.w()-20)*(n-1)),0,n-1);
            }
            public boolean pointer(Bounds b,float x,float y,boolean inside){
                int next=inside?nearest(b,x):-1;
                if(next==hot)return false;
                hot=next;return true;
            }
            public void click(Bounds b,float x,float y){selection.set(nearest(b,x));}
            public boolean key(int key,boolean shift){
                int n=values.get().length;
                if(n==0)return false;
                int i=selection.get();
                switch(key){
                    case KEY_LEFT->i--;case KEY_RIGHT->i++;case KEY_HOME->i=0;case KEY_END->i=n-1;
                    default->{return false;}
                }
                selection.set(Math.clamp(i,0,n-1));return true;
            }
            public void paint(GpuCanvas c,Bounds b,int color,boolean focus,float hover){
                double[] data=values.get();
                int active=hot>=0?hot:selection.get();
                if(b.h()<56||b.w()<48||data.length==0)return;
                var graph=new Bounds(b.x(),b.y()+28,b.w(),b.h()-28);
                plot(c,graph,data,Plot.LINE,accent.get(),active);
                if(active<0||active>=data.length)return;
                String value=Double.toString(data[active]);
                if(value.endsWith(".0"))value=value.substring(0,value.length()-2);
                c.text((active+1)+" / "+data.length,b.x()+8,b.y()+13,15,false,0xffb3bac3);
                c.text(value,b.x()+b.w()-8-GpuCanvas.measure(value,15,true),b.y()+13,15,true,accent.get());
            }
        }).height(200);
    }
    public static Node viewer(UiImage image) { return control(new ImageView(image)).height(280); }
    public static Node markdown(String source) { return control(new MarkdownView(source)).height(230); }
    public static Node colorPicker(State<Integer> argb) { return control(new ColorPicker(argb)).height(384); }
}
