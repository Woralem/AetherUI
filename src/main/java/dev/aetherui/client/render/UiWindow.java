package dev.aetherui.client.render;

import dev.aetherui.client.render.UiLayer.Frame;

/** Per-window state. Keep this object to preserve the layout between screen instances. */
public final class UiWindow {
    public enum Gesture { NONE, MOVE, RESIZE }
    private final int width, height;
    private double anchorX = .5, anchorY = .5, zoom = 1;
    private int vw, vh, left, top, startWidth;
    private int minimumWidth,logicalWidth;
    private double density;
    private double maxWidth, baseWidth, grabX, grabY;
    private Gesture gesture = Gesture.NONE;
    private Frame frame;

    public UiWindow(int width, int height) {
        if (width < 1 || height < 1) throw new IllegalArgumentException("Invalid design size");
        this.width = width;
        this.height = height;
        logicalWidth=width;
    }
    /** With responsive width enabled, shrinking the window reflows content before scaling it. */
    public void responsive(int minWidth) {
        if(minWidth<0||minWidth>width)throw new IllegalArgumentException("Invalid minimum width");
        minimumWidth=minWidth;logicalWidth=width;end();
    }
    public int designWidth(){return width;}
    public int designHeight(){return height;}
    public int logicalWidth(){return logicalWidth;}
    private int heightFor(int pixels) {
        logicalWidth=minimumWidth==0?width:Math.clamp((int)Math.round(pixels/density),minimumWidth,width);
        return Math.max(1,(int)Math.round((double)pixels*height/logicalWidth));
    }

    public Gesture gesture() { return gesture; }
    public void reset() { anchorX = anchorY = .5; zoom = 1; end(); }
    public void end() { gesture = Gesture.NONE; }
    public double zoom() { return zoom; }

    public Frame layout(int w, int h, int scale) {
        w = Math.max(1, w);
        h = Math.max(1, h);
        double max = .97 * Math.min(w, (double) h * width / height);
        double unit=Math.min(1.4/Math.max(scale,1),.97*h/height);
        double base = Math.min(width * (minimumWidth==0?1.75/Math.max(scale,1):unit), max);
        if (w != vw || h != vh || base != baseWidth || density!=unit) end();
        density=unit;
        vw = w;
        vh = h;
        maxWidth = max;
        baseWidth = base;
        if (gesture != Gesture.NONE) return frame;
        int fw = Math.max(1, (int) Math.round(Math.min(max, base * zoom)));
        int fh = heightFor(fw);
        return update((int) Math.round((w - fw) * anchorX), (int) Math.round((h - fh) * anchorY), fw, fh);
    }

    public void begin(Gesture type, double mouseX, double mouseY) {
        if (frame == null) throw new IllegalStateException("Call layout before input");
        gesture = type;
        left = frame.x();
        top = frame.y();
        startWidth = frame.w();
        grabX = mouseX;
        grabY = mouseY;
    }

    public void drag(double mx, double my) {
        if (gesture == Gesture.NONE) return;
        int w = startWidth, h = frame.h(), x = left, y = top;
        if (gesture == Gesture.MOVE) {
            x += (int) Math.round(mx - grabX);
            y += (int) Math.round(my - grabY);
            x = snap(x, vw - w);
            y = snap(y, vh - h);
        } else {
            double ratio = (double) height / width;
            double delta = ((mx - grabX) + (my - grabY) * ratio) / (1 + ratio * ratio);
            double limit = Math.min(maxWidth, Math.min(vw - x, (vh - y) / ratio));
            if(minimumWidth>0) {
                delta=mx-grabX;
                if(vh-y<Math.floor(height*density))limit=Math.min(limit,(vh-y)*(double)minimumWidth/height);
            }
            w = Math.max(1, (int) Math.round(Math.min(limit, Math.max(baseWidth * .55, startWidth + delta))));
            h = heightFor(w);
            zoom = w / baseWidth;
        }
        update(x, y, w, h);
        anchorX = frame.w() >= vw ? .5 : (double) frame.x() / (vw - frame.w());
        anchorY = frame.h() >= vh ? .5 : (double) frame.y() / (vh - frame.h());
    }

    public void scaleBy(double factor) {
        if (!Double.isFinite(factor) || factor <= 0 || baseWidth <= 0) return;
        zoom = Math.clamp(zoom * factor, .55, maxWidth / baseWidth);
        end();
    }

    private int snap(int value, int room) {
        if (room > 18 && value < 5) return 0;
        if (room > 18 && value > room - 5) return room;
        return value;
    }

    private Frame update(int x, int y, int w, int h) {
        w = Math.min(w, vw);
        h = Math.min(h, vh);
        x = Math.clamp(x, 0, vw - w);
        y = Math.clamp(y, 0, vh - h);
        if (frame == null || x != frame.x() || y != frame.y() || w != frame.w() || h != frame.h())
            frame = new Frame(x, y, w, h);
        return frame;
    }
}
