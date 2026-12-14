package dev.aetherui.client.screen;

import dev.aetherui.client.game.PrismGame;
import dev.aetherui.client.render.OverlayScreen;
import dev.aetherui.client.render.UiWindow;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.HashSet;
import java.util.Set;

import static com.mojang.blaze3d.platform.InputConstants.*;

public final class ModernUiScreen extends OverlayScreen {
    private final PrismGame game;
    private final PrismView.Layers layers;
    private final Set<Integer> held = new HashSet<>();

    public ModernUiScreen(PrismGame game, Screen parent, Runnable minimize, UiWindow state, UiWindow video) {
        super(Component.literal("Prism Drop"), PrismView.WIDTH, PrismView.HEIGHT, parent, state);
        movable(92, 62);
        this.game = game;
        boolean ru = minecraft.getLanguageManager().getSelected().startsWith("ru");
        var view = new PrismView(game, controls, ru, this::onClose, parent != null ? null : () -> {
            minimize.run();
            onClose();
        }, () -> minecraft.gui.setScreen(new MediaScreen(this, video, ru)),
            () -> minecraft.gui.setScreen(new StudioScreen(this, ru)));
        layers = view.new Layers(scene);
    }

    @Override public void tick() {
        if (!minecraft.isWindowActive()) {
            game.pause();
            held.clear();
        }
        game.tick();
    }

    @Override protected void compose(GuiGraphicsExtractor gui) { layers.draw(gui); }

    @Override public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (!held.add(key) && key != KEY_LEFT && key != KEY_RIGHT && key != KEY_DOWN) return true;
        switch (key) {
            case KEY_LEFT -> game.slide(-1);
            case KEY_RIGHT -> game.slide(1);
            case KEY_UP, KEY_X -> game.rotate();
            case KEY_DOWN -> game.down();
            case KEY_SPACE -> game.drop();
            case KEY_P -> game.toggle();
            case KEY_R -> game.reset();
            case KEY_RETURN -> { if (!controls.activate()) game.toggle(); }
            default -> { return super.keyPressed(event); }
        }
        return true;
    }

    @Override public boolean keyReleased(KeyEvent event) { return held.remove(event.key()); }

    @Override public void removed() {
        game.pause();
        held.clear();
        super.removed();
    }
}
