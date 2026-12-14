package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import dev.aetherui.client.ui.Ui.Bounds;
import java.util.*;

/** Inert Markdown subset. No HTML execution or network reads. Wrap once per width. */
public final class MarkdownView implements Control {
    private record Run(String text,float x,float y,float width,float size,boolean bold,boolean code,boolean quote) {}
    private final String source;
    private final List<Run> runs=new ArrayList<>();
    private float width=-1,height,scroll;
    public MarkdownView(String source) { this.source=Objects.requireNonNull(source); }
    private void layout(float w) {
        if(w==width)return;
        runs.clear();width=w;
        float y=14;
        boolean block=false;
        for(String line:source.split("\\R",-1)) {
            if(line.startsWith("```")) { block=!block;y+=6;continue; }
            boolean quote=!block && line.startsWith("> ");
            int h=block?0:line.startsWith("### ")?3:line.startsWith("## ")?2:line.startsWith("# ")?1:0;
            float size=h==1?25:h==2?21:h==3?18:16;
            if(h!=0)line=line.substring(h+1);
            if(quote)line=line.substring(2);
            if(!block && (line.startsWith("- ") || line.startsWith("* ")))line="• "+line.substring(2);
            boolean bold=false,code=block;
            float start=quote?30:16,x=start,step=size+10;
            if(line.isBlank()) { y+=12;continue; }
            for(int i=0;i<line.length();) {
                if(!block && line.charAt(i)=='`') {code=!code;i++;continue;}
                if(!code && line.startsWith("**",i)) {bold=!bold;i+=2;continue;}
                int begin=i;
                do {
                    int cp=line.codePointAt(i);i+=Character.charCount(cp);
                    if(Character.isWhitespace(cp))break;
                } while(i<line.length() && (block || line.charAt(i)!='`') && (code || !line.startsWith("**",i)));
                String word=line.substring(begin,i);
                float advance=GpuCanvas.measure(word,size,bold||h!=0);
                if(x>start && x+advance>w-16) {x=start;y+=step;}
                runs.add(new Run(word,x,y+step/2,advance,size,bold||h!=0,code,quote));
                x+=advance;
            }
            y+=step+(h>0?6:0);
        }
        height=y+14;
    }
    public void paint(GpuCanvas c,Bounds b,int accent,boolean focus,float hover) {
        layout(b.w());
        scroll=Math.clamp(scroll,0,Math.max(0,height-b.h()));
        c.rect(b.x(),b.y(),b.w(),b.h(),14,0xff181b2e);
        for(Run r:runs) {
            float cy=b.y()+r.y-scroll, x=b.x()+r.x;
            if(cy<b.y()-28)continue;
            if(cy>b.y()+b.h()+28)break;
            if(r.quote && r.x==30)c.rect(b.x()+14,cy-12,3,24,1.5f,accent);
            if(r.code)c.rect(x-2,cy-11,r.width+4,22,4,0xff333554);
            c.text(r.text,x,cy,r.size,r.bold,r.code?0xff99f2ce:r.quote?0xffc0befa:r.bold?-1:0xffd2d4ef);
        }
        if(height>b.h())c.rect(b.x()+b.w()-5,b.y()+scroll*b.h()/height,3,b.h()*b.h()/height,1.5f,accent);
    }
    public void wheel(Bounds b,float x,float y,double delta) {
        layout(b.w());scroll=Math.clamp(scroll-(float)delta*40,0,Math.max(0,height-b.h()));
    }
}
