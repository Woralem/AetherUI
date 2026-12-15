package example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.gui.screens.TitleScreen;

public final class CounterClient implements ClientModInitializer {
    private final Counter counter = new Counter();

    @Override public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof TitleScreen)) return;
            ScreenKeyboardEvents.allowKeyPress(screen).register((parent, event) -> {
                if (client.gui.overlay() != null || event.key() != InputConstants.KEY_K) return true;
                client.gui.setScreen(counter.open(parent));
                return false;
            });
        });
    }

}
