package dev.aetherui.client.screen;

import dev.aetherui.client.media.MediaHost;
import dev.aetherui.client.media.RibbonDemo;
import dev.aetherui.client.media.YouTubeId;
import dev.aetherui.client.render.*;
import dev.aetherui.client.render.UiCanvas.Box;
import dev.aetherui.client.render.UiControls.Button;
import dev.aetherui.client.render.UiLayer.Frame;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.net.URI;

import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.aetherui.client.render.UiCanvas.Face.*;

/** The WebView occupies only the video rectangle. No Minecraft controls cover the player. */
public final class MediaScreen extends OverlayScreen {
    private static final int X = 44, Y = 101, W = 800, H = 450;
    private static final int WHITE = 0xfffaf9ff, MUTED = 0xffbcbcd3;
    private final boolean ru;
    private final Button back, paste, open, demo, browser;
    private final UiScene.Part base, navigation, toolbar, status, poster, videoLabel;
    private String id = "", message = "IDLE";
    private long change;
    private MediaHost host;
    private RibbonDemo ribbon;

    public MediaScreen(Screen parent, UiWindow state, boolean ru) {
        super(Component.literal("Aether Media"), 888, 652, parent, state);
        movable(94, 47);
        this.ru = ru;
        paste = controls.button(new Box(44, 569, 224, 48), this::paste);
        open = controls.button(new Box(280, 569, 185, 48), this::open);
        demo = controls.button(new Box(477, 569, 169, 48), this::demo);
        browser = controls.button(new Box(658, 569, 186, 48), this::browser);
        back = controls.button(new Box(44, 38, 46, 46), this::onClose);
        base = scene.part(0, 0, 888, 652, MediaScreen::background);
        navigation = scene.part(40, 34, 54, 54, this::navigation);
        poster = scene.part(X, Y, W, H, this::poster);
        videoLabel = scene.part(174, 290, 540, 117, this::videoLabel);
        toolbar = scene.part(40, 565, 810, 56, this::toolbar);
        status = scene.part(332, 30, 514, 62, this::status);
    }

    private String t(String a, String b) { return ru ? a : b; }

    private void message(String value) {
        if (!message.equals(value)) { message = value; change++; }
    }

    private void stop() {
        if (host != null) { host.close(); host = null; }
        if (ribbon != null) { ribbon.close(); ribbon = null; }
        change++;
    }

    private void paste() {
        String parsed = YouTubeId.parse(minecraft.keyboardHandler.getClipboard());
        stop();
        id = parsed == null ? "" : parsed;
        message(id.isEmpty() ? "INVALID" : "PASTED");
    }

    private void open() {
        if (host != null) { stop(); message("PASTED"); return; }
        if (id.isEmpty()) { message("INVALID"); return; }
        stop();
        var area = viewport();
        if (area.h() < 200) { message("SIZE"); return; }
        host = new MediaHost();
        if (!host.start(minecraft.getWindow(), id, area)) {
            message(host.status());
            stop();
        } else message("LOADING");
    }

    private void demo() {
        boolean active = ribbon != null;
        stop();
        if (!active) ribbon = new RibbonDemo();
        message(active ? (id.isEmpty() ? "IDLE" : "PASTED") : "DEMO");
    }

    private void browser() {
        if (id.isEmpty()) { message("INVALID"); return; }
        stop();
        message("PASTED");
        ConfirmLinkScreen.confirmLinkNow(this, URI.create("https://www.youtube.com/watch?v=" + id));
    }

    private Frame viewport() {
        Frame f = frame();
        int s = scale();
        int x = Math.round((f.x() + (float) X * f.w() / designWidth) * s);
        int y = Math.round((f.y() + (float) Y * f.h() / designHeight) * s);
        return new Frame(x, y, Math.round((float) f.w() * W * s / designWidth),
            Math.round((float) f.h() * H * s / designHeight));
    }

    @Override protected void compose(GuiGraphicsExtractor gui) {
        if (host != null) {
            Frame area = viewport();
            host.move(area);
            String state = host.status();
            if (area.h() < 200) state = "SIZE";
            message(state);
            if (state.equals("FAILED") || state.equals("RUNTIME") || state.equals("SIZE")) stop();
        }
        if (!base.drawStatic(gui)) {
            gui.fill(16, 12, 872, 640, 0xeb151622);
            return;
        }
        navigation.draw(gui, controls.state(back));
        status.draw(gui, change);
        toolbar.draw(gui, controls.revision() * 16 + (host == null ? 0 : 1) + (ribbon == null ? 0 : 2));
        if (ribbon != null && ribbon.frames.draw(gui, X, Y, W, H)) return;
        if (host == null && poster.drawStatic(gui)) videoLabel.draw(gui, change);
    }

    private static void background(UiCanvas c) {
        Box panel = new Box(16, 12, 856, 628);
        c.rect(panel.inset(-8), 33, 0x42040612);
        c.gradient(panel, 26, 0xff202033, 0xff11121f);
        c.stroke(panel.inset(.5f).shape(26), 1, 0x36ffffff);
        c.text("Aether Media", 108, 70, BOLD, 26, WHITE);
        c.rect(new Box(X-1, Y-1, W+2, H+2), 1, 0xff0a0b16);
        c.line(849, 629, 861, 617, 1.7f, MUTED);
        c.line(856, 629, 862, 623, 1.7f, MUTED);
    }

    private void navigation(UiCanvas c) {
        controls.paint(c, back, "", false);
        c.stroke(UiCanvas.path(70, 53, 62, 61, 70, 69), 2.5f, WHITE);
    }

    private void poster(UiCanvas c) {
        c.gradient(new Box(X, Y, W, H), 18, 0xff11112b, 0xff0c0e1c);
        c.glow(250, 248, 313, 0x584233bc);
        c.glow(683, 466, 265, 0x41373bbc);
        for (int i = 0; i < 105; i++) {
            float x = 72 + (i * 397 % 742), y = 126 + (i * 79 % 394);
            if (x < 178 || x > 708 || y < 178 || y > 464) c.dot(x, y, 1 + i % 3 * .35f, 0x77d1c8ff);
        }
        c.glow(444, 238, 115, 0x7a8b3b94);
        c.rect(new Box(397, 206, 94, 65), 20, 0xffff3956);
        c.fill(UiCanvas.path(434, 223, 461, 238, 434, 254), WHITE);
        c.center(t("Демо RGBA работает без сети", "The RGBA demo works offline"), 444, 420, MEDIUM, 16, 0xffb2a3ff);
    }

    private void videoLabel(UiCanvas c) {
        c.center(id.isEmpty() ? t("Видео с YouTube", "YouTube video") : id, 444, 324, BOLD, 34, WHITE);
        c.center(id.isEmpty() ? t("Скопируйте ссылку на ролик и нажмите Ctrl + V", "Copy a video link and press Ctrl + V") :
            t("Откройте плеер или перейдите в браузер", "Open the player or continue in your browser"),
            444, 376, MEDIUM, 19, MUTED);
    }

    private void toolbar(UiCanvas c) {
        controls.paint(c, paste, t("Вставить ссылку", "Paste link"), true);
        controls.paint(c, open, host != null ? t("Остановить", "Stop") : t("Открыть плеер", "Open player"), false);
        controls.paint(c, demo, ribbon != null ? t("Стоп", "Stop demo") : t("Демо RGBA", "RGBA demo"), false);
        controls.paint(c, browser, t("В браузере ↗", "Browser ↗"), false);
    }

    private void status(UiCanvas c) {
        String text = switch (message) {
            case "IDLE" -> "WebView2  /  Windows x64";
            case "DEMO" -> t("Поток RGBA   •   640 × 360   /   до 30 кадров/с", "RGBA stream   •   640 × 360   /   up to 30 fps");
            case "INVALID" -> t("Нужна ссылка на YouTube или ID видео", "Paste a YouTube URL or video ID");
            case "MISSING" -> t("Нет модуля aether-media. Откройте в браузере", "Install aether-media or use the browser");
            case "PASTED" -> t("Видео готово к открытию", "Link ready");
            case "WINDOW" -> t("Переключитесь в оконный режим", "Switch to windowed mode");
            case "SIZE" -> t("Увеличьте окно плеера", "Enlarge the player window");
            case "LOADING" -> t("Загрузка плеера…", "Loading player…");
            case "READY" -> t("Нажмите Play в плеере", "Press Play in the player");
            case "PLAYING" -> t("Воспроизведение", "Playing");
            case "PAUSED" -> t("Пауза", "Paused");
            case "ENDED" -> t("Видео завершено", "Video ended");
            case "RUNTIME" -> t("Проверьте установку WebView2", "Check your WebView2 installation");
            default -> t("Откройте видео в браузере", "Open in browser") + "  ·  " + message;
        };
        float size = Math.min(16, 16 * 504 / c.measure(text, MEDIUM, 16));
        c.text(text, 840 - c.measure(text, MEDIUM, size), 67, MEDIUM, size, MUTED);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.isPaste()) { paste(); return true; }
        return super.keyPressed(event);
    }

    @Override public void removed() { stop(); super.removed(); }
}
