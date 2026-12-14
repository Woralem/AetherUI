package dev.aetherui.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.aetherui.client.game.PrismGame;
import dev.aetherui.client.render.UiCanvas;
import dev.aetherui.client.render.UiLayer;
import dev.aetherui.client.render.UiWindow;
import dev.aetherui.client.screen.ModernUiScreen;
import dev.aetherui.client.screen.PrismView;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;

import static dev.aetherui.client.render.UiCanvas.Face.*;

public final class AetherUiClient implements ClientModInitializer {
    private final PrismGame game = new PrismGame();
    private final UiLayer badge = new UiLayer(228, 64);
    private final UiWindow board = new UiWindow(PrismView.WIDTH, PrismView.HEIGHT);
    private final UiWindow video = new UiWindow(888, 652);
    private boolean minimized;
    private KeyMapping open;

    @Override public void onInitializeClient() {
        open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aether-ui.open",
            InputConstants.KEY_K, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.consumeClick()) {
                if (client.level != null && client.gui.screen() == null && client.gui.overlay() == null)
                    show(client, null);
            }
            if (minimized && client.level == null) clearBadge();
        });
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen) {
                ScreenKeyboardEvents.allowKeyPress(screen).register((parent, key) -> {
                    if (client.gui.overlay() != null || !open.matches(key)) return true;
                    show(client, parent);
                    return false;
                });
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("aether-ui", "session"), this::drawBadge);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> clearBadge());
    }

    // Fabric API passes the delta tracker separately only on 26.3.
    private void drawBadge(GuiGraphicsExtractor gui, Object... ignored) {
        if (!minimized) return;
        Minecraft client = Minecraft.getInstance();
        if (client.gui.screen() != null || client.gui.hud.isHidden() || client.level == null) return;
        int scale = Math.max(1, client.getWindow().getGuiScale());
        int w = Math.max(1, Math.min(gui.guiWidth() / 3, 280 / scale));
        UiLayer.Frame frame = new UiLayer.Frame(8, 8, w, Math.max(1, w * 64 / 228));
        String key = open.getTranslatedKeyMessage().getString();
        badge.draw(gui, frame, scale, game.revision() + key.hashCode(), c -> {
            c.rect(new UiCanvas.Box(0, 0, 228, 64), 15, 0xf5141524);
            PrismView.logo(c, 31, 32, .74f);
            c.text("Prism Drop", 59, 27, BOLD, 17, 0xfffaf9ff);
            c.text(Integer.toString(game.score()), 59, 49, MEDIUM, 15, 0xffc5b7ff);
            c.rect(new UiCanvas.Box(170, 14, 46, 36), 9, 0xff33324b);
            c.center(key, 193, 32, BOLD, Math.min(15, 550 / Math.max(1, c.measure(key, BOLD, 15))), 0xffffffff);
        });
    }

    private void show(Minecraft client, Screen parent) {
        clearBadge();
        client.gui.setScreen(new ModernUiScreen(game, parent, () -> minimized = true, board, video));
    }

    private void clearBadge() {
        minimized = false;
        badge.close();
    }
}
