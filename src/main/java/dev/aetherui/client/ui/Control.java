package dev.aetherui.client.ui;

import dev.aetherui.client.render.GpuCanvas;
import dev.aetherui.client.ui.Ui.Bounds;

/** Reusable custom control. Coordinates are relative to the screen, as in GpuCanvas. */
public interface Control {
    void paint(GpuCanvas c, Bounds box, int accent, boolean focused, float hover);
    /** Called while hovered and once on exit (inside=false). Return true when the visual changed. */
    default boolean pointer(Bounds box,float x,float y,boolean inside) { return false; }
    default void press(Bounds box,float x,float y) {}
    default void drag(Bounds box,float x,float y) {}
    default void click(Bounds box,float x,float y) {}
    default void wheel(Bounds box,float x,float y,double delta) {}
    default boolean key(int key,boolean shift) { return false; }
    default boolean type(String text) { return false; }
}
