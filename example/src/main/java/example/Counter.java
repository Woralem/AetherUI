package example;

import dev.aetherui.client.render.UiWindow;
import dev.aetherui.client.ui.*;
import static dev.aetherui.client.ui.Ui.*;
import net.minecraft.client.gui.screens.Screen;

public final class Counter {
    private final UiWindow layout = new UiWindow(580, 352);
    private final State<Integer> count = State.of(0);
    private final State<Boolean> lagoon = State.of(false);

    public UiScreen open(Screen parent) {
        return Aether.menu("Counter", 580, 352)
            .window(layout).minWidth(320)
            .theme(() -> lagoon.get() ? Theme.LAGOON : Theme.GRAPHITE)
            .build(parent, screen -> column(
                label("Счётчик").font(24, true, -1).height(40),
                label(() -> "Нажатий    " + count.get()).height(32),
                toggle("Тема Lagoon", lagoon),
                toggle("Анимации", screen.animations()),
                row(button("Добавить", () -> count.update(n -> n + 1)).primary().grow(1),
                    button("Сброс", () -> count.set(0)).grow(1))
                    .stackBelow(400).align(Align.CENTER).gap(8).grow(1)
            ).gap(12));
    }
}
