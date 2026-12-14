package dev.aetherui.client;

import dev.aetherui.client.game.PrismGame;
import dev.aetherui.client.game.PrismGame.Phase;
import dev.aetherui.client.render.UiCanvas;
import dev.aetherui.client.render.UiLayer;
import dev.aetherui.client.render.UiControls;
import dev.aetherui.client.screen.PrismView;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static dev.aetherui.client.screen.PrismView.*;

public final class VerifyUi {
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    private static void preview(PrismView view, Path file, int w, int h) throws Exception {
        var image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        try (UiCanvas canvas = UiCanvas.begin(image, WIDTH, HEIGHT)) {
            view.paint(canvas);
            check(canvas.measure("Продолжить", UiCanvas.Face.BOLD, 17) < 155, "Button width");
        }
        check(image.getRGB(0, 0) == 0, "Overlay margin must be transparent");
        check((image.getRGB(w / 2, h / 2) >>> 24) == 255, "Playfield not painted");
        ImageIO.write(image, "png", file.toFile());
    }

    @org.junit.jupiter.api.Test
    void testGameAndUi() throws Exception {
        Path dir = Files.createDirectories(Path.of(System.getProperty("preview.dir", "build/previews")));
        check(UiCanvas.Face.MEDIUM.at(20).canDisplayUpTo("АБВёжик ← → ↑ ×") == -1, "Font coverage");
        check(UiCanvas.Face.BOLD.at(20).canDisplayUpTo("Игра окончена") == -1, "Bold font coverage");
        var game = new PrismGame(new Random(3));
        boolean[] close = {false};
        var ui = new UiControls();
        var view = new PrismView(game, ui, true, () -> { close[0] = true; ui.clear(); }, () -> {});
        preview(view, dir.resolve("Prism-Drop.png"), WIDTH, HEIGHT);
        preview(new PrismView(game, new UiControls(), false, () -> {}, null), dir.resolve("menu-en.png"), WIDTH, HEIGHT);
        ui.press(563, 591);
        ui.release(340, 334);
        check(game.phase() == Phase.READY, "Drag out must cancel press");
        ui.press(563, 591);
        ui.release(566, 590);
        check(game.phase() == Phase.PLAYING, "Play click");
        for (int i = 0; i < 19; i++) game.tick();
        check(game.tile(0, false).y() == 1, "Gravity");
        game.pause();
        long revision = game.revision();
        game.slide(-1);
        game.drop();
        game.rotate();
        for (int i = 0; i < 90; ++i) game.tick();
        check(game.revision() == revision, "Pause must freeze simulation");
        preview(view, dir.resolve("paused.png"), WIDTH, HEIGHT);
        ui.focusNext(false);
        check(ui.activate() && game.phase() == Phase.PLAYING, "Keyboard resume");
        game.drop();
        check(game.score() == 100 && game.progress() == 4 && game.flashTicks() > 0, "First group clear");
        for (int i = 0; i < 90; ++i) game.tick();
        ui.clear();
        preview(view, dir.resolve("playing.png"), WIDTH, HEIGHT);
        for (int i = 0; i < 200 && game.phase() == Phase.PLAYING; ++i) game.drop();
        check(game.phase() == Phase.OVER, "Top out");
        preview(view, dir.resolve("over.png"), WIDTH, HEIGHT);
        int best = game.best();
        game.reset();
        check(best > 0 && game.best() == best && game.score() == 0, "Record survives reset");

        var layer = new UiLayer(WIDTH, HEIGHT);
        for (int[] resolution : new int[][]{{320, 240}, {854, 480}, {1280, 720}, {1920, 1080},
                {3840, 2160}, {1280, 2000}, {3440, 1440}}) {
            for (int s = 1; s <= 6; ++s) {
                int w = (resolution[0] + s - 1) / s, h = (resolution[1] + s - 1) / s;
                var frame = layer.fit(w, h, s);
                check(frame.x() >= 0 && frame.x() + frame.w() <= w &&
                      frame.y() >= 0 && frame.y() + frame.h() <= h, "Panel outside GUI");
                double x = frame.localX(frame.x() + 721.0 * frame.w() / WIDTH, WIDTH);
                double y = frame.localY(frame.y() + 59.0 * frame.h() / HEIGHT, HEIGHT);
                ui.press(x, y);
                check(ui.release(x, y), "Consumed release after closing screen");
                check(close[0], "Close hit test");
                close[0] = false;
            }
        }
        var source = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        source.setRGB(0, 0, 0x78123456);
        var bytes = ByteBuffer.allocate(4);
        UiLayer.copyRgba(source, bytes.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer());
        check(bytes.order(ByteOrder.BIG_ENDIAN).getInt(0) == 0x12345678, "RGBA order");

        var rng = new Random(445);
        int chains = 0;
        for (int i = 0; i < 5000; i++) {
            if (game.phase() == Phase.OVER) game.reset();
            for (int j = 0, n = rng.nextInt(4); j < n; j++) game.rotate();
            int step = rng.nextBoolean() ? 1 : -1;
            for (int j = 0, n = rng.nextInt(6); j < n; j++) game.slide(step);
            for (int j = 0; j < 3; j++) {
                var tile = game.tile(j, true);
                check(tile.x() >= 0 && tile.x() < PrismGame.COLS && tile.y() >= 0 &&
                    tile.y() < PrismGame.ROWS && game.cell(tile.x(), tile.y()) == 0, "Ghost collision");
            }
            game.drop();
            if (game.chain() > 1) chains++;
            for (int col = 0; col < PrismGame.COLS; col++) {
                boolean filled = false;
                for (int row = 0; row < PrismGame.ROWS; row++) {
                    if (game.cell(col, row) != 0) filled = true;
                    else check(!filled, "Floating block");
                }
            }
        }
        check(chains > 0, "No cascades");
        System.out.println("OK: buttons, focus, 42 viewport/scale pairs, RGBA, fonts, 5000 drops, " + chains + " cascades.");
    }
}
