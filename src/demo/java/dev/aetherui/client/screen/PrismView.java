package dev.aetherui.client.screen;

import dev.aetherui.client.game.PrismGame;
import dev.aetherui.client.game.PrismGame.Phase;
import dev.aetherui.client.game.PrismGame.Tile;
import dev.aetherui.client.render.UiCanvas;
import dev.aetherui.client.render.UiCanvas.Box;
import dev.aetherui.client.render.UiControls;
import dev.aetherui.client.render.UiControls.Button;
import dev.aetherui.client.render.UiScene;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.util.Random;

import static dev.aetherui.client.render.UiCanvas.Face.*;
import static dev.aetherui.client.render.UiCanvas.path;

/** All input regions and drawing are in the same resolution-independent design space. */
public final class PrismView {
    public static final int WIDTH = 784, HEIGHT = 754;
    private static final int WHITE = 0xfff9f9ff, MUTED = 0xffadafc8, ACCENT = 0xffb6a6ff;
    private static final int[] LIGHT = {0, 0xffff9e76, 0xff75ddff, 0xffc2a0ff, 0xff77f8cd};
    private static final int[] DARK = {0, 0xfff35f62, 0xff3394ed, 0xff8856e8, 0xff22bba6};
    private static final int[] INK = {0, 0xffb03c39, 0xff1766af, 0xff6533b8, 0xff12816f};
    private final PrismGame game;
    private final boolean ru;
    private final UiControls controls;
    private final Button play, reset, left, right, rotate, drop, minimize, close, media, studio;

    public PrismView(PrismGame game, UiControls controls, boolean ru, Runnable onClose, Runnable onMinimize) {
        this(game, controls, ru, onClose, onMinimize, null);
    }

    public PrismView(PrismGame game, UiControls controls, boolean ru, Runnable onClose, Runnable onMinimize, Runnable onMedia) {
        this(game, controls, ru, onClose, onMinimize, onMedia, null);
    }

    public PrismView(PrismGame game, UiControls controls, boolean ru, Runnable onClose, Runnable onMinimize, Runnable onMedia, Runnable onStudio) {
        this.game = game;
        this.controls = controls;
        this.ru = ru;
        play = controls.button(new Box(486, 566, 190, 56), game::toggle);
        reset = controls.button(new Box(686, 566, 56, 56), game::reset);
        left = controls.button(new Box(486, 638, 58, 49), () -> game.slide(-1));
        right = controls.button(new Box(552, 638, 58, 49), () -> game.slide(1));
        rotate = controls.button(new Box(618, 638, 58, 49), game::rotate);
        drop = controls.button(new Box(684, 638, 58, 49), game::drop);
        studio = onStudio == null ? null : controls.button(new Box(379, 38, 112, 42), onStudio);
        media = onMedia == null ? null : controls.button(new Box(503, 38, 133, 42), onMedia);
        minimize = onMinimize == null ? null : controls.button(new Box(648, 38, 42, 42), onMinimize);
        close = controls.button(new Box(700, 38, 42, 42), onClose);
    }

    private String t(String russian, String english) { return ru ? russian : english; }

    public void paint(UiCanvas c) {
        background(c);
        header(c);
        board(c);
        scoreCard(c);
        details(c);
        actions(c);
    }

    private void background(UiCanvas c) {
        Box panel = new Box(18, 14, 748, 722);
        for (int i = 15; i > 0; i -= 2)
            c.rect(new Box(18 - i, 20 - i, 748 + 2 * i, 722 + 2 * i), 30 + i, 0x0f030410);
        c.gradient(panel, 29, 0xfe191b29, 0xfe10111d);
        c.stroke(panel.inset(.5f).shape(29), 1, 0x34ffffff);
        logo(c, 66, 59, 1);
        c.text("Prism Drop", 101, 69, BOLD, 30, WHITE);
        c.line(284, 48, 284, 70, 1, 0x45ffffff);
        if (studio == null) c.text("Aether UI", 302, 65, MEDIUM, 16, MUTED);
        int grab = studio == null ? 438 : 323;
        for (int i = 0; i < 3; i++) {
            c.dot(grab + i * 7, 56, 1.6f, 0xff65647b);
            c.dot(grab + i * 7, 63, 1.6f, 0xff65647b);
        }
        c.line(730, 724, 751, 703, 2, 0x99787694);
        c.line(740, 724, 751, 713, 2, 0x99787694);
        grid(c);
    }

    private void header(UiCanvas c) {
        if (studio != null) {
            controls.paint(c, studio, "", false);
            for (int i = 0; i < 3; i++) {
                c.line(396,52+7*i,412,52+7*i,1.7f,ACCENT);
                c.dot(i == 1 ? 408 : 400,52+7*i,2.8f,ACCENT);
            }
            c.center("Studio",451,59,BOLD,15,WHITE);
        }
        if (media != null) {
            controls.paint(c, media, "", false);
            c.rect(new Box(518, 49, 27, 20), 6, 0xffff4560);
            c.fill(path(529, 54, 537, 59, 529, 64), WHITE);
            c.center("YouTube", 588, 59, BOLD, 15, WHITE);
        }
        if (minimize != null) {
            controls.paint(c, minimize, "", false);
            c.line(661, 64, 677, 64, 2, WHITE);
        }
        controls.paint(c, close, "", false);
        c.line(715, 53, 727, 65, 2, WHITE);
        c.line(715, 65, 727, 53, 2, WHITE);
    }

    public static void logo(UiCanvas c, float x, float y, float scale) {
        float d = 22 * scale, h = 12 * scale;
        c.fill(path(x, y-d, x+d, y-h/2, x, y+h/2, x-d, y-h/2), 0xffd2bcff);
        c.fill(path(x-d, y-h/2, x, y+h/2, x, y+d), 0xff9273ff);
        c.fill(path(x+d, y-h/2, x, y+h/2, x, y+d), 0xff6140e4);
        c.fill(path(x, y-d, x+d, y-h/2, x, y+h/2), 0xffac8dff);
        c.fill(path(x, y-d, x-h, y-h/2, x, y+h/2), 0xffefe5ff);
    }

    private void grid(UiCanvas c) {
        Box b = new Box(42, 104, 424, 610);
        c.gradient(b, 20, 0xff0c0e1c, 0xff0a0b15);
        c.stroke(b.inset(.5f).shape(20), 1, 0x28bbbeff);
        c.clip(b.shape(20), g -> {
            g.glow(246, 132, 270, 0x228657ff);
            g.glow(150, 710, 260, 0x1827d3cf);
        });
        for (int row = 0; row < PrismGame.ROWS; row++) {
            for (int col = 0; col < PrismGame.COLS; col++) {
                float x = 58 + 49 * col, y = 115 + 49 * row;
                c.rect(new Box(x + 1.5f, y + 1.5f, 46, 46), 10, 0x0bced7ff);
                c.dot(x + 24.5f, y + 24.5f, 1.65f, 0x346f769a);
            }
        }
    }

    private void board(UiCanvas c) {
        for (int row = 0; row < PrismGame.ROWS; row++) {
            for (int col = 0; col < PrismGame.COLS; col++) {
                float x = 58 + 49 * col, y = 115 + 49 * row;
                int color = game.cell(col, row);
                if (color != 0) gem(c, x + 1.5f, y + 1.5f, 46, color);
            }
        }
        if (game.phase() != Phase.OVER) {
            for (int i = 0; i < 3; i++) {
                Tile tile = game.tile(i, true);
                Box bounds = new Box(61 + 49 * tile.x(), 118 + 49 * tile.y(), 43, 43);
                c.rect(bounds, 10, LIGHT[tile.color()] & 0x24ffffff);
                c.stroke(bounds.shape(10), 1.5f, LIGHT[tile.color()] & 0x96ffffff);
            }
            for (int i = 0; i < 3; i++) {
                Tile tile = game.tile(i, false);
                float x = 59.5f + 49 * tile.x(), y = 116.5f + 49 * tile.y();
                c.glow(x + 23, y + 23, 51, LIGHT[tile.color()] & 0x3affffff);
                gem(c, x, y, 46, tile.color());
            }
        }
        if (game.flashTicks() > 0) {
            for (Tile tile : game.flashes()) {
                float x = 82.5f + tile.x() * 49, y = 139.5f + tile.y() * 49;
                c.glow(x, y, 34, (LIGHT[tile.color()] & 0xffffff) | ((game.flashTicks() * 34) << 24));
                spark(c, x, y, game.flashTicks() * 3, WHITE);
            }
        }
        veil(c);
    }

    private void veil(UiCanvas c) {
        Box b = new Box(42, 104, 424, 610);
        if (game.phase() == Phase.PAUSED || game.phase() == Phase.OVER) {
            boolean over = game.phase() == Phase.OVER;
            c.rect(b, 20, 0xce0a0b1a);
            c.center(over ? t("Игра окончена", "Game over") : t("Пауза", "Paused"), b.cx(), 388, BOLD, 34, WHITE);
            c.center(over ? t("Нажмите R для новой игры", "Press R for a new game") :
                t("Нажмите P, чтобы продолжить", "Press P to resume"), b.cx(), 433, MEDIUM, 17, MUTED);
        }
    }

    /** The board only submits textured quads. The same atlas serves every color and position. */
    public final class Layers {
        private final UiScene.Part base, title, score, info, buttons, pause, atlas;

        public Layers(UiScene scene) {
            base = scene.part(0, 0, WIDTH, HEIGHT, PrismView.this::background);
            title = scene.part(374, 33, 374, 52, PrismView.this::header);
            score = scene.part(484, 102, 260, 164, PrismView.this::scoreCard);
            info = scene.part(484, 276, 264, 269, PrismView.this::details);
            buttons = scene.part(482, 560, 265, 160, PrismView.this::actions);
            pause = scene.part(40, 102, 428, 615, PrismView.this::veil);
            atlas = scene.part(0, 0, 4 * 56, 3 * 56, c -> {
                for (int n = 1; n <= 4; n++) {
                    int x = 56 * (n - 1);
                    gem(c, x + 5, 5, 46, n);
                    Box b = new Box(x + 6.5f, 62.5f, 43, 43);
                    c.rect(b, 10, LIGHT[n] & 0x24ffffff);
                    c.stroke(b.shape(10), 1.5f, LIGHT[n] & 0x96ffffff);
                    c.glow(x + 28, 140, 27, LIGHT[n] & 0xbaffffff);
                    spark(c, x + 28, 140, 16, WHITE);
                }
            });
        }

        private void tile(GuiGraphicsExtractor gui, int x, int y, int color, int kind, int size) {
            atlas.sprite(gui, 83 + x * 49 - size / 2, 140 + y * 49 - size / 2, size, size,
                56 * (color - 1), 56 * kind, 56, 56);
        }

        public void draw(GuiGraphicsExtractor gui) {
            if (!base.drawStatic(gui)) {
                gui.fill(18, 14, 766, 736, 0xeb151622);
                gui.fill(326, 374, 458, 379, 0xff8e76ff);
                return;
            }
            title.draw(gui, controls.state(close) | controls.state(minimize) << 3 |
                controls.state(media) << 6 | controls.state(studio) << 9);
            score.draw(gui, (long) game.best() << 32 | (game.score() & 0xffffffffL));
            int combo = game.flashTicks() > 0 ? game.chain() : 0;
            long infoKey = ((long) game.level() << 32) | game.progress() << 20 | combo << 12 |
                game.next(0) << 8 | game.next(1) << 4 | game.next(2);
            info.draw(gui, infoKey);
            buttons.draw(gui, controls.revision() * 4 + game.phase().ordinal());
            for (int y = 0; y < PrismGame.ROWS; y++)
                for (int x = 0; x < PrismGame.COLS; x++) {
                    int color = game.cell(x, y);
                    if (color != 0) tile(gui, x, y, color, 0, 56);
                }
            if (game.phase() != Phase.OVER) {
                for (int kind = 1; kind >= 0; kind--) {
                    for (int i = 0; i < 3; i++) {
                        Tile t = game.tile(i, kind == 1);
                        tile(gui, t.x(), t.y(), t.color(), kind, 56);
                    }
                }
            }
            if (game.flashTicks() > 0)
                for (Tile t : game.flashes()) tile(gui, t.x(), t.y(), t.color(), 2, 9 * game.flashTicks());
            if (game.phase() == Phase.OVER || game.phase() == Phase.PAUSED)
                pause.draw(gui, game.phase().ordinal());
        }
    }

    private static void gem(UiCanvas c, float x, float y, float size, int color) {
        float r = size * .235f;
        Box tile = new Box(x, y, size, size);
        c.rect(tile, r, INK[color]);
        Box top = new Box(x, y, size, size * .92f);
        c.gradient(top, r, LIGHT[color], DARK[color]);
        c.stroke(top.inset(.75f).shape(r), 1.3f, 0x66ffffff);
        float cx = tile.cx(), cy = top.cy(), d = size * .16f, w = size * .065f;
        int ink = INK[color] & 0xbfffffff;
        switch (color) {
            case 1 -> c.stroke(new Ellipse2D.Float(cx-d, cy-d, d*2, d*2), w, ink);
            case 2 -> c.stroke(path(cx, cy-d, cx+d, cy, cx, cy+d, cx-d, cy, cx, cy-d), w, ink);
            case 3 -> spark(c, cx, cy, d * 1.45f, ink);
            case 4 -> {
                c.line(cx - d, cy, cx + d, cy, w, ink);
                c.line(cx, cy - d, cx, cy + d, w, ink);
            }
        }
    }

    private static void spark(UiCanvas c, float x, float y, float d, int color) {
        float k = d * .32f;
        c.fill(path(x, y-d, x+k, y-k, x+d, y, x+k, y+k, x, y+d, x-k, y+k, x-d, y, x-k, y-k), color);
    }

    private void scoreCard(UiCanvas c) {
        Box card = new Box(486, 104, 256, 159);
        c.gradient(card, 19, 0xff493487, 0xff30235a);
        c.clip(card.shape(19), g -> {
            g.glow(726, 224, 170, 0x906346ff);
            Random stars = new Random(122L);
            for (int i = 0; i < 36; i++)
                g.dot(620 + stars.nextInt(122), 104 + stars.nextInt(159),
                    stars.nextFloat() * 1.25f, 0x58fdf1ff);
            // Faceted mountains at the edge of the score card.
            g.fill(path(542, 265, 630, 207, 650, 217, 700, 162, 750, 202, 750, 265), 0xff7054c5);
            g.fill(path(700, 162, 681, 229, 650, 217), 0xffa289fa);
            g.fill(path(615, 265, 677, 212, 706, 227, 747, 175, 747, 265), 0xff493789);
            g.fill(path(682, 265, 732, 214, 753, 230, 753, 265), 0xff342565);
            spark(g, 691, 138, 10, 0xffeee8ff);
            spark(g, 717, 155, 5, 0xffb796ff);
            spark(g, 651, 176, 5, 0xffd6bfff);
        });
        c.stroke(card.inset(.5f).shape(19), 1, 0x38ffffff);
        c.text(t("Счёт", "Score"), 506, 139, MEDIUM, 17, 0xffe3dafe);
        String score = Integer.toString(game.score());
        float fontSize = Math.min(49, 49 * 202 / c.measure(score, BOLD, 49));
        c.text(score, 504, 195, BOLD, fontSize, WHITE);
        c.text(t("Рекорд  ", "Best  ") + game.best(), 506, 239, MEDIUM, 15, 0xffe7e1ff);
    }

    private void details(UiCanvas c) {
        Box details = new Box(486, 278, 256, 192);
        c.rect(details, 18, 0xff1d1f30);
        c.stroke(details.inset(.5f).shape(18), 1, 0x15ffffff);
        c.text(t("Дальше", "Up next"), 506, 331, BOLD, 18, WHITE);
        for (int i = 0; i < 3; i++)
            gem(c, 653 + (i == 1 ? 35 : 0), 293 + (i == 2 ? 35 : 0), 33, game.next(i));
        c.line(506, 376, 722, 376, 1, 0x22ffffff);
        c.text(t("Уровень ", "Level ") + game.level(), 506, 410, BOLD, 17, WHITE);
        String progress = game.progress() + " / " + PrismGame.TARGET;
        c.text(progress, 722 - c.measure(progress, MEDIUM, 15), 410, MEDIUM, 15, MUTED);
        c.rect(new Box(506, 430, 216, 9), 4.5f, 0xff383954);
        if (game.progress() > 0)
            c.rect(new Box(506, 430, 216f * game.progress() / PrismGame.TARGET, 9), 4.5f, 0xffa992ff);

        if (game.chain() >= 2 && game.flashTicks() > 0) {
            c.center(t("Каскад ×", "Cascade ×") + game.chain(), 614, 515, BOLD, 23, ACCENT);
        } else {
            c.text(t("Соедините 4 блока одного", "Connect 4 blocks of one"), 490, 505, MEDIUM, 16, MUTED);
            c.text(t("цвета по сторонам.", "color along their edges."), 490, 529, MEDIUM, 16, MUTED);
        }
    }

    private void actions(UiCanvas c) {
        String label = switch (game.phase()) {
            case READY -> t("Играть", "Play");
            case PAUSED -> t("Продолжить", "Resume");
            case PLAYING -> t("Пауза", "Pause");
            case OVER -> t("Ещё раз", "Play again");
        };
        controls.paint(c, play, "", true);
        float offset = c.measure(label, BOLD, 17) / 2;
        float iconX = play.box().cx() - offset - 12, iconY = play.box().cy();
        if (game.phase() == Phase.PLAYING) {
            c.rect(new Box(iconX - 6, iconY - 8, 4, 16), 2, WHITE);
            c.rect(new Box(iconX + 2, iconY - 8, 4, 16), 2, WHITE);
        } else {
            c.fill(path(iconX - 5, iconY - 8, iconX + 8, iconY, iconX - 5, iconY + 8), WHITE);
        }
        c.center(label, play.box().cx() + 12, iconY, BOLD, 17, WHITE);
        controls.paint(c, reset, "", false);
        c.stroke(new Arc2D.Float(704, 584, 20, 20, 150, -292, Arc2D.OPEN), 2.2f, WHITE);
        c.stroke(path(704, 583, 704, 590, 711, 590), 2.2f, WHITE);
        for (Button button : new Button[]{left, right, rotate, drop}) controls.paint(c, button, "", false);
        for (int sign : new int[]{-1, 1}) {
            float x = sign == -1 ? left.box().cx() : right.box().cx(), y = left.box().cy();
            c.stroke(path(x, y-7, x+sign*8, y, x, y+7), 2.3f, WHITE);
            c.line(x-sign*8, y, x+sign*7, y, 2.3f, WHITE);
        }
        c.stroke(new Arc2D.Float(638, 654, 18, 18, 45, 292, Arc2D.OPEN), 2.2f, WHITE);
        c.stroke(path(647, 657, 655, 657, 655, 649), 2.2f, WHITE);
        c.stroke(path(706, 660, 713, 667, 720, 660), 2.3f, WHITE);
        c.line(713, 653, 713, 665, 2.3f, WHITE);
        c.line(705, 672, 721, 672, 2.3f, WHITE);
        String hint = controls.hot(reset) ? t("Новая игра · R", "New game · R") :
            minimize != null && controls.hot(minimize) ? t("Свернуть в HUD", "Minimize to HUD") :
            controls.hot(close) ? t("Закрыть · Esc", "Close · Esc") :
            controls.hot(rotate) ? t("Повернуть · ↑", "Rotate · ↑") :
            controls.hot(drop) ? t("Сбросить · Пробел", "Drop · Space") :
            controls.hot(left) ? t("Влево · ←", "Left · ←") :
            controls.hot(right) ? t("Вправо · →", "Right · →") :
            t("Стрелки · Пробел · P", "Arrows · Space · P");
        c.center(hint, 614, 707, MEDIUM, 14, MUTED);
    }
}
