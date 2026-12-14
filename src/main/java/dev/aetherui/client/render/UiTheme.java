package dev.aetherui.client.render;

/** Immutable ARGB colors for shared button styles. */
public record UiTheme(int accent, int accentEnd, int surface, int hover, int text, int focus) {
    public static final UiTheme IRIS = new UiTheme(
        0xff9682ff, 0xff7252f3, 0xff242637, 0xff39364e, 0xfffaf9ff, 0xffe1dcff);
    public static final UiTheme OCEAN = new UiTheme(
        0xff218abc, 0xff1669c9, 0xff203445, 0xff30506a, 0xfff8fdff, 0xff85eeff);
}
