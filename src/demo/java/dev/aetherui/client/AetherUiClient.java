package dev.aetherui.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.aetherui.client.game.PrismGame;
import dev.aetherui.client.render.UiBatch;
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



public final class AetherUiClient implements ClientModInitializer {
    private final PrismGame game = new PrismGame();
    private final UiBatch badge = new UiBatch(228, 64);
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
        String key = open.getTranslatedKeyMessage().getString();
        gui.pose().pushMatrix();
        try {
            gui.pose().translate(8,8).scale(w/228f);
            badge.draw(gui,w*scale/228f,31L*game.score()+key.hashCode(), c -> {
                c.rect(0,0,228,64,16,0xf5141518);
                for(int i=0;i<3;i++) {
                    float h=i==1?30:18;
                    c.rect(18+10*i,32-h/2,6,h,3,0xffa79bf4);
                }
                c.text("Prism Drop",60,21,17,false,0xfffaf9ff);
                c.text(Integer.toString(game.score()),60,44,15,false,0xffc5b7c8);
                c.rect(170,14,46,36,8,0xff33343b);
                c.center(key,193,32,Math.min(15,550/Math.max(1,dev.aetherui.client.render.GpuCanvas.measure(key,15,false))),false,-1);
            });
        } finally {gui.pose().popMatrix();}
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
