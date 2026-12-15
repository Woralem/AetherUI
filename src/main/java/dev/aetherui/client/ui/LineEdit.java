package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;

/** UTF-16 offsets, stepping by extended grapheme cluster on Java 25. */
final class LineEdit {
    private final java.text.BreakIterator breaks=java.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT);
    final State<String> state;
    int anchor, caret;
    float offset;
    private String old;
    LineEdit(State<String> state) { this.state = state; sync(); }
    String sync() {
        String value = state.get();
        if (!value.equals(old)) { old = value; breaks.setText(old); anchor = caret = old.length(); }
        return old;
    }
    int first() { return Math.min(anchor,caret); }
    int last() { return Math.max(anchor,caret); }
    String selected() { sync(); return old.substring(first(), last()); }
    void all() { sync(); anchor = 0; caret = old.length(); }
    void move(int direction, boolean extend) {
        sync();
        if (!extend && caret != anchor) caret = direction < 0 ? first() : last();
        else if (direction < 0 && caret > 0 || direction > 0 && caret < old.length())
            caret = direction<0?breaks.preceding(caret):breaks.following(caret);
        if (!extend) anchor = caret;
    }
    void point(int position, boolean extend) {
        sync();
        caret = Math.clamp(position, 0, old.length());
        if(!breaks.isBoundary(caret))caret=breaks.following(caret);
        if (!extend) anchor = caret;
    }
    void erase(int direction) {
        sync();
        if (anchor == caret) move(direction,true);
        insert("");
    }
    void insert(String value) {
        sync();
        int start = first(), end = last();
        int room = Math.max(0,256-old.codePointCount(0,start)-old.codePointCount(end,old.length()));
        var clean = new StringBuilder();
        value.codePoints().limit(4096).filter(cp -> !Character.isISOControl(cp)
            && cp != 0x2028 && cp != 0x2029 && (cp < 0xd800 || cp > 0xdfff))
            .limit(room).forEach(clean::appendCodePoint);
        old = old.substring(0,start) + clean + old.substring(end);
        breaks.setText(old);
        state.set(old);
        point(start+clean.length(),false);
    }
    float width(int end) { return GpuCanvas.measure(old.substring(0,end),16,false); }
    void mouse(float x, boolean extend) {
        sync();
        point(dev.aetherui.client.render.GlyphAtlas.INTER.indexAt(old,x+offset,16,false),extend);
    }
}
