package example;

import com.mojang.blaze3d.platform.InputConstants;
import dev.aetherui.client.render.*;
import dev.aetherui.client.ui.*;
import static dev.aetherui.client.ui.Ui.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

public final class CounterClient implements ClientModInitializer {
    private final UiWindow layout = new UiWindow(580, 330);

    @Override public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof TitleScreen)) return;
            ScreenKeyboardEvents.allowKeyPress(screen).register((parent, event) -> {
                if (client.gui.overlay() != null || event.key() != InputConstants.KEY_K) return true;
                client.gui.setScreen(new CounterScreen(parent, layout));
                return false;
            });
        });
    }

    static final class CounterScreen extends UiScreen {
        CounterScreen(Screen parent, UiWindow layout) {
            super("Counter", 580, 330, parent, layout);
            var clicks = State.of(0);
            var lagoon = State.of(false);
            var action = Style.DEFAULT.radius(8).hover(1,.12f);
            responsive(316).transitions(Spring.SMOOTH);
            content(column(
                label("Счётчик").font(22,false,0xffe2eaff).height(32),
                label(() -> "Нажатий   " + clicks.get()).font(24,false,-1).height(38),
                toggle("Тема Lagoon",lagoon),
                row(button("Добавить", () -> clicks.set(clicks.get()+1)).primary().style(action).grow(1),
                    button("Сброс", () -> clicks.set(0)).style(action).grow(1))
                    .stackBelow(400).gap(12).grow(1).align(Align.CENTER)
            ).padding(24).gap(12).theme(() -> lagoon.get()?Theme.LAGOON:Theme.IRIS)
                .panel().style(Style.DEFAULT.radius(16)));
        }
    }
}
