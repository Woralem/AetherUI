package dev.aetherui.client.screen;

import dev.aetherui.client.ui.State;
import java.util.Locale;

/** The editor only generates source text. No scripting engine or code execution. */
final class StudioModel {
    static final String[] NAMES = {"Iris", "Ocean", "Mint", "Coral", "Orchid", "Denim",
        "Cherry", "Lagoon", "Amber", "Dusk", "Forest", "Cobalt"};
    static final int[] COLORS = {0xff815bf5,0xff2179de,0xff12866d,0xffd85256,0xffbc45b6,0xff4e62cb,
        0xffcc386b,0xff008798,0xffbd6814,0xff7653ae,0xff40824a,0xff2d54ef};

    final State<String> title, action;
    final State<Integer> palette = State.of(0), gap = State.of(16), volume = State.of(68);
    final State<Boolean> enabled = State.of(true);
    final boolean ru;

    StudioModel(boolean ru) {
        this.ru = ru;
        title = State.of(t("Звук и музыка","Audio settings"));
        action = State.of(t("Применить","Apply"));
    }
    String t(String a, String b) { return ru ? a : b; }
    String name() { return title.get().isBlank() ? t("Настройки","Settings") : title.get(); }
    String caption() { return action.get().isBlank() ? "OK" : action.get(); }
    String label() { return t("Громкость","Volume"); }
    String toggle() { return t("Звуки интерфейса","Interface sounds"); }
    int color() { return COLORS[palette.get()]; }

    static String literal(String text) {
        var out = new StringBuilder("\"");
        text.codePoints().forEach(cp -> {
            if (cp == '"' || cp == '\\') out.append('\\');
            if (Character.isISOControl(cp)) out.append(' '); else out.appendCodePoint(cp);
        });
        return out.append('"').toString();
    }

    String export(boolean motion) {
        return String.format(Locale.ROOT, """
            import dev.aetherui.client.ui.*;
            import static dev.aetherui.client.ui.Ui.*;
            import net.minecraft.client.gui.screens.Screen;

            public final class AudioScreen extends UiScreen {
                public final State<Integer> volume = State.of(%d);
                public final State<Boolean> sounds = State.of(%s);

                public AudioScreen(Screen parent) {
                    super(%s, 404, 332, parent);
                    accent().set(0x%08x);
                    animations().set(%s);
                    content(column(
                        label(%s).font(25,true,0xfff7f7ff).height(38),
                        column(
                            row(label(%s).grow(1), label(() -> volume.get() + " %%").width(60)).height(26),
                            slider(0,100,volume)
                        ).gap(4).height(60),
                        toggle(%s,sounds),
                        spacer(),
                        button(%s,this::onClose).primary().height(48)
                    ).padding(26).gap(%d).gradient(0xff2b2c46,0xff1c1e32,22));
                }
            }
            """, volume.get(),enabled.get(),literal(name()),color(),motion,literal(name()),
            literal(label()),literal(toggle()),literal(caption()),gap.get());
    }
}
