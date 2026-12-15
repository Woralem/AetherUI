package dev.aetherui.client.ui;

import java.util.List;
import java.util.Objects;
import java.util.function.*;

/** Declarative building blocks. Make a fresh tree for each screen. All dimensions are logical. */
public final class Ui {
    private Ui() {}
    public enum Align { START, CENTER, END, STRETCH }
    enum Kind { COLUMN, ROW, LABEL, BUTTON, TOGGLE, SLIDER, FIELD, LIST, SPACE, CANVAS, CONTROL }
    public record Action(String label,Runnable run) {}
    public static Node control(Control control) {
        Node n=new Node(Kind.CONTROL);
        n.control=Objects.requireNonNull(control);
        return n.height(44);
    }

    public static Node row(Node... nodes) { return new Node(Kind.ROW, nodes); }
    /** Equal-width tracks. Column count follows available space and the requested minimum. */
    public static Node grid(float minCellWidth,Node... nodes) {
        if(!(minCellWidth>0))throw new IllegalArgumentException("Expected a positive track size");
        var grid=row(nodes);grid.minCell=Node.check(minCellWidth);return grid;
    }
    public static Node column(Node... nodes) { return new Node(Kind.COLUMN, nodes); }
    public static Node spacer() { return new Node(Kind.SPACE).grow(1); }
    public static Node label(String text) { return label(() -> text); }
    public static Node label(Supplier<String> text) {
        var n = new Node(Kind.LABEL); n.caption = text; return n.height(26);
    }
    public static Node button(String label, Runnable click) { return button(() -> label, click); }
    public static Node button(Supplier<String> text, Runnable click) {
        var n = new Node(Kind.BUTTON); n.caption = text; n.action = click; return n.height(44);
    }
    public static Node toggle(String label, State<Boolean> state) {
        var n = new Node(Kind.TOGGLE);
        n.caption = () -> label; n.flag = state; n.action = () -> state.set(!state.get());
        return n.height(40);
    }
    public static Node slider(int min, int max, State<Integer> value) {
        if (max <= min || (long)max - min > Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid range");
        var n = new Node(Kind.SLIDER); n.min = min; n.max = max; n.number = value; return n.height(30);
    }
    public static Node field(String hint, State<String> text) {
        var n = new Node(Kind.FIELD); n.caption = () -> hint; n.edit = new LineEdit(text); return n.height(46);
    }
    /** Virtualized list. The provider is called only for rows intersecting the viewport. */
    public static Node list(int count, IntFunction<String> label, State<Integer> selection) {
        if (count < 0) throw new IllegalArgumentException("Negative row count");
        var n = new Node(Kind.LIST); n.count = count; n.items = label; n.number = selection;
        return n.height(180);
    }
    public static Node canvas(BiConsumer<dev.aetherui.client.render.GpuCanvas,Bounds> draw) {
        var n = new Node(Kind.CANVAS); n.draw = Objects.requireNonNull(draw); return n;
    }
    /** An image scaled to fit its box with preserved aspect ratio. */
    public static Node image(dev.aetherui.client.render.UiImage image) {
        return canvas((c,b)->{
            float s=Math.min(b.w()/image.width(),b.h()/image.height());
            float w=image.width()*s,h=image.height()*s;
            c.image(image,b.midX()-w/2,b.midY()-h/2,w,h);
        });
    }

    public record Bounds(float x, float y, float w, float h) {
        public boolean contains(float px, float py) { return px >= x && px < x+w && py >= y && py < y+h; }
        public float midX() { return x + w/2; }
        public float midY() { return y + h/2; }
    }

    public static final class Node {
        final Kind kind;
        final List<Node> children;
        Bounds box = new Bounds(0,0,0,0);
        Align align = Align.STRETCH;
        float width, height, grow, padding, gap, radius = 12, size = 16;
        boolean bold, primary;
        float stackBelow,minCell;
        boolean wrap;
        /** Fixed child widths wrap onto subsequent lines. Grow is distributed per line. */
        public Node wrap(){
            if(kind!=Kind.ROW||minCell>0)throw new IllegalStateException("wrap requires a row");
            wrap=true;return this;
        }
        Style style;
        boolean explicitColor,panel;
        Supplier<Theme> theme;
        dev.aetherui.client.render.GlyphAtlas typeface=dev.aetherui.client.render.GlyphAtlas.INTER;
        final Spring.Value lift=new Spring.Value(0);
        State<Boolean> visible;
        boolean displayed=true;
        float opacity=1;
        Node parent;
        String id;
        int color = 0xfff7f7ff, from, to;
        Supplier<String> caption;
        Runnable action;
        State<Boolean> flag;
        State<Integer> number;
        LineEdit edit;
        IntFunction<String> items;
        IntUnaryOperator swatch;
        BiConsumer<dev.aetherui.client.render.GpuCanvas,Bounds> draw;
        BiConsumer<dev.aetherui.client.render.GpuCanvas,Bounds> backdrop;
        int count, min, max;
        final Motion hover = new Motion(0,.043f), thumb = new Motion(0,.039f);
        float scrollTarget;
        int hoverRow = -1;
        int lastSelection = Integer.MIN_VALUE;
        Control control;
        Supplier<? extends net.minecraft.world.entity.LivingEntity> portrait;
        String dragLabel;
        dev.aetherui.client.render.FrameStream video;
        String tooltip;
        List<Action> context = List.of();
        Supplier<String> payload;
        Consumer<String> drop;
        long version,paints,lastPaint;
        float offsetX,offsetY;
        /** Translate the subtree, including hit bounds, leaving siblings in their flow positions. */
        public Node offset(float x,float y){
            if(!Float.isFinite(x)||!Float.isFinite(y))throw new IllegalArgumentException("Invalid offset");
            offsetX=x;offsetY=y;return this;
        }
        public Node tooltip(String text) { tooltip=text; return this; }
        public Node context(Action... actions) { context=List.of(actions); return this; }
        public Node drag(Supplier<String> value) { payload=value; return this; }
        public Node drop(Consumer<String> accept) { drop=accept; return this; }
        public void invalidate() { version++; }
        private Node(Kind kind, Node... children) { this.kind = kind; this.children = List.of(children); }
        private static float check(float v) {
            if (!Float.isFinite(v) || v < 0) throw new IllegalArgumentException("Expected a nonnegative size");
            return v;
        }

        public Node width(float v) { width = check(v); return this; }
        /** For a row, stack its children vertically below the supplied inner width. */
        public Node stackBelow(float width) { stackBelow=check(width);return this; }
        public Node style(Style value) { style=Objects.requireNonNull(value);radius=value.radius();invalidate();return this; }
        public Node theme(Supplier<Theme> value) { theme=Objects.requireNonNull(value);invalidateTheme();return this; }
        private void invalidateTheme(){ invalidate();for(Node child:children)if(child.theme==null)child.invalidateTheme(); }
        public Node theme(Theme value) { return theme(()->value); }
        public Node panel() { panel=true;invalidate();return this; }
        public Node visibleWhen(State<Boolean> value) { visible=Objects.requireNonNull(value);return this; }
        public Node id(String name) { id=name;return this; }
        public Node typeface(dev.aetherui.client.render.GlyphAtlas face) { typeface=Objects.requireNonNull(face);invalidate();return this; }
        public Node height(float v) { height = check(v); return this; }
        public Node grow(float v) { grow = check(v); return this; }
        public Node gap(float v) { gap = check(v); return this; }
        public Node padding(float v) { padding = check(v); return this; }
        public Node align(Align v) { align = Objects.requireNonNull(v); return this; }
        public Node background(int argb, float radius) { return gradient(argb,argb,radius); }
        public Node gradient(int from, int to, float radius) {
            this.from = from; this.to = to; this.radius = check(radius); invalidate();return this;
        }
        public Node font(float size, boolean bold, int color) {
            this.size = check(size); this.bold = bold; this.color = color; explicitColor=true;invalidate();return this;
        }
        public Node primary() { primary = true; invalidate();return this; }
        public Node backdrop(BiConsumer<dev.aetherui.client.render.GpuCanvas,Bounds> painter) {
            this.backdrop = Objects.requireNonNull(painter); invalidate();return this;
        }
        public Node swatches(IntUnaryOperator colors) {
            if (kind != Kind.LIST) throw new IllegalStateException("Swatches are for lists");
            this.swatch = Objects.requireNonNull(colors); invalidate();return this;
        }
        public Bounds bounds() { return box; }
        boolean interactive() {
            return payload!=null || drop!=null || !context.isEmpty() || tooltip!=null ||
                switch (kind) { case LIST, BUTTON, TOGGLE, SLIDER, FIELD, CONTROL -> true; default -> false; };
        }
        float maxScroll() { return Math.max(0, count * UiTree.ROW - box.h()); }
        int index(float y) { return (int)Math.floor((y - box.y() + thumb.value()) / UiTree.ROW); }
    }
}
