package dev.aetherui.client.render;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.StringReader;
import java.util.Locale;
import java.util.regex.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

/** Local, non-scriptable SVG icon subset. Decode once off the drawing path at the target resolution. */
public final class SvgIcon {
    private SvgIcon() {}
    private static final Pattern TOKEN=Pattern.compile("[A-Za-z]|[-+]?(?:[0-9]+\\.?[0-9]*|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?");
    public static UiImage decode(String svg,int width,int height,int currentColor) {
        if(width<1 || height<1 || width>2048 || height>2048 || svg.length()>262144)
            throw new IllegalArgumentException("Invalid SVG size");
        try {
            var factory=DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING,true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            factory.setExpandEntityReferences(false);
            factory.setXIncludeAware(false);
            var root=factory.newDocumentBuilder().parse(new InputSource(new StringReader(svg))).getDocumentElement();
            if(!root.getTagName().equals("svg"))throw new IllegalArgumentException("Expected svg");
            var img=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
            var g=img.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                var box=new Tokens(root.hasAttribute("viewBox")?root.getAttribute("viewBox"):
                    "0 0 "+val(root,"width",width)+" "+val(root,"height",height));
                double x=box.num(),y=box.num(),w=box.num(),h=box.num();
                if(w<=0 || h<=0)throw new IllegalArgumentException("Bad viewBox");
                double scale=Math.min(width/w,height/h);
                g.translate((width-w*scale)/2,(height-h*scale)/2);
                g.scale(scale,scale);g.translate(-x,-y);
                draw(root,g,new Color(currentColor,true),Color.BLACK,null,1,1,0);
            } finally { g.dispose(); }
            return UiImage.of(img);
        } catch(Exception e) { throw new IllegalArgumentException("Invalid or unsupported SVG icon",e); }
    }
    private static double val(Element e,String key,double def) {
        return e.hasAttribute(key)?Double.parseDouble(e.getAttribute(key).replace("px","")):def;
    }
    private static Color ink(String s,Color current,Color inherited) {
        if(s.isEmpty())return inherited;
        return switch(s.toLowerCase(Locale.ROOT)) {
            case "none"->null;
            case "currentcolor"->current;
            case "white"->Color.WHITE;
            case "black"->Color.BLACK;
            default-> {
                if(s.matches("#[a-fA-F0-9]{3}")) s=s.replaceAll("([a-fA-F0-9])","$1$1");
                if(!s.matches("#[a-fA-F0-9]{6}"))throw new IllegalArgumentException("Unsupported color");
                yield Color.decode(s);
            }
        };
    }
    private static void draw(Element e,Graphics2D g,Color current,Color fill,Color stroke,double sw,double alpha,int depth) {
        if(depth>32 || e.hasAttribute("transform") || e.hasAttribute("style"))
            throw new IllegalArgumentException("Only simple presentation attributes supported");
        fill=ink(e.getAttribute("fill"),current,fill);
        stroke=ink(e.getAttribute("stroke"),current,stroke);
        sw=val(e,"stroke-width",sw);alpha*=val(e,"opacity",1);
        String tag=e.getTagName();
        if(tag.equals("svg")||tag.equals("g")) {
            for(Node child=e.getFirstChild();child!=null;child=child.getNextSibling())
                if(child instanceof Element sub)draw(sub,g,current,fill,stroke,sw,alpha,depth+1);
            return;
        }
        if(tag.equals("title") || tag.equals("desc"))return;
        double cx=val(e,"cx",0),cy=val(e,"cy",0),r=val(e,"r",0),rx=val(e,"rx",r),ry=val(e,"ry",rx);
        Shape shape=switch(tag) {
            case "circle","ellipse"->new Ellipse2D.Double(cx-rx,cy-ry,rx*2,ry*2);
            case "rect"->new RoundRectangle2D.Double(val(e,"x",0),val(e,"y",0),val(e,"width",0),val(e,"height",0),rx*2,ry*2);
            case "line"->new Line2D.Double(val(e,"x1",0),val(e,"y1",0),val(e,"x2",0),val(e,"y2",0));
            case "path"->path(e.getAttribute("d"),"evenodd".equals(e.getAttribute("fill-rule")));
            case "polygon","polyline"->path("M"+e.getAttribute("points")+(tag.equals("polygon")?"Z":""),false);
            default->throw new IllegalArgumentException("Unsupported SVG element "+tag);
        };
        if(fill!=null) {
            g.setComposite(AlphaComposite.SrcOver.derive((float)(alpha*val(e,"fill-opacity",1))));
            g.setColor(fill);g.fill(shape);
        }
        if(stroke!=null && sw>0) {
            g.setComposite(AlphaComposite.SrcOver.derive((float)(alpha*val(e,"stroke-opacity",1))));
            g.setColor(stroke);g.setStroke(new BasicStroke((float)sw,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.draw(shape);
        }
    }
    private static final class Tokens {
        final Matcher matcher;
        String next;
        Tokens(String s){ matcher=TOKEN.matcher(s);advance(); }
        void advance(){next=matcher.find()?matcher.group():null;}
        double num(){
            double n=Double.parseDouble(next);advance();
            if(!Double.isFinite(n)||Math.abs(n)>1e6)throw new IllegalArgumentException("Coordinate out of range");
            return n;
        }
    }
    private static Path2D path(String s,boolean evenOdd) {
        var tokens=new Tokens(s);
        var p=new Path2D.Double(evenOdd?Path2D.WIND_EVEN_ODD:Path2D.WIND_NON_ZERO);
        char cmd=0,prev=0;
        double x=0,y=0,sx=0,sy=0,cx=0,cy=0;
        while(tokens.next!=null) {
            if(Character.isLetter(tokens.next.charAt(0))) {cmd=tokens.next.charAt(0);tokens.advance();}
            boolean rel=Character.isLowerCase(cmd);
            char op=Character.toUpperCase(cmd);
            double a=rel?x:0,b=rel?y:0;
            switch(op) {
                case 'M'->{x=sx=a+tokens.num();y=sy=b+tokens.num();p.moveTo(x,y);cmd=rel?'l':'L';}
                case 'L'->{x=a+tokens.num();y=b+tokens.num();p.lineTo(x,y);}
                case 'H'->{x=a+tokens.num();p.lineTo(x,y);}
                case 'V'->{y=b+tokens.num();p.lineTo(x,y);}
                case 'Q','T'->{
                    cx=op=='Q'?a+tokens.num():prev=='Q'||prev=='T'?2*x-cx:x;
                    cy=op=='Q'?b+tokens.num():prev=='Q'||prev=='T'?2*y-cy:y;
                    x=a+tokens.num();y=b+tokens.num();p.quadTo(cx,cy,x,y);
                }
                case 'C','S'->{
                    double u=op=='C'?a+tokens.num():prev=='C'||prev=='S'?2*x-cx:x;
                    double v=op=='C'?b+tokens.num():prev=='C'||prev=='S'?2*y-cy:y;
                    cx=a+tokens.num();cy=b+tokens.num();x=a+tokens.num();y=b+tokens.num();
                    p.curveTo(u,v,cx,cy,x,y);
                }
                case 'A'->{
                    double rx=Math.abs(tokens.num()),ry=Math.abs(tokens.num()),angle=Math.toRadians(tokens.num());
                    boolean large=tokens.num()!=0,sweep=tokens.num()!=0;
                    double nx=a+tokens.num(),ny=b+tokens.num();
                    arc(p,x,y,nx,ny,rx,ry,angle,large,sweep);x=nx;y=ny;
                }
                case 'Z'->{p.closePath();x=sx;y=sy;cmd=0;}
                default->throw new IllegalArgumentException("Unsupported path command "+cmd);
            }
            prev=op;
        }
        return p;
    }
    private static void arc(Path2D p,double x,double y,double X,double Y,double rx,double ry,double angle,boolean large,boolean sweep) {
        if(x==X && y==Y)return;
        if(rx<1e-8 || ry<1e-8) {p.lineTo(X,Y);return;}
        double c=Math.cos(angle),s=Math.sin(angle);
        double u=((x-X)*c+(y-Y)*s)/2, v=((y-Y)*c-(x-X)*s)/2;
        double k=u*u/(rx*rx)+v*v/(ry*ry);
        double scale=Math.max(1,Math.sqrt(k));
        rx*=scale;ry*=scale;
        double f=(large==sweep?-1:1)*Math.sqrt(Math.max(0,1/k-1));
        double a=f*rx*v/ry,b=-f*ry*u/rx;
        double start=Math.atan2((v-b)/ry,(u-a)/rx);
        double delta=Math.atan2((-v-b)/ry,(-u-a)/rx)-start;
        if(sweep && delta<0)delta+=2*Math.PI;
        if(!sweep && delta>0)delta-=2*Math.PI;
        var curve=new Arc2D.Double(-rx,-ry,2*rx,2*ry,-Math.toDegrees(start),-Math.toDegrees(delta),Arc2D.OPEN);
        var tx=AffineTransform.getTranslateInstance((x+X)/2+c*a-s*b,(y+Y)/2+s*a+c*b);
        tx.rotate(angle);
        p.append(curve.getPathIterator(tx),true);
    }
}
