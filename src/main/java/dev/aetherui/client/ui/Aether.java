package dev.aetherui.client.ui;

import dev.aetherui.client.render.UiWindow;
import net.minecraft.client.gui.screens.Screen;
import java.util.Objects;
import java.util.function.*;
import static dev.aetherui.client.ui.Ui.*;

/** Public entry point for compact menus. Build a fresh screen for every opening. */
public final class Aether {
    private Aether(){}
    public static final int API_MAJOR=3;
    public static Menu menu(String title,int width,int height){
        return new Menu(title,width,height);
    }
    public static final class Menu {
        private final String title;
        private final int width,height;
        private int min;
        private boolean motion=true,tools,ru;
        private Supplier<Theme> colors=Theme::global;
        private UiWindow window;
        private Menu(String title,int width,int height){
            this.title=Objects.requireNonNull(title);
            if(width<1 || height<1)throw new IllegalArgumentException("Invalid menu dimensions");
            this.width=width;this.height=height;min=Math.min(360,width);
        }
        public Menu minWidth(int value){
            if(value<0||value>width)throw new IllegalArgumentException("Invalid minimum width");
            min=value;return this;
        }
        public Menu animations(boolean enabled){motion=enabled;return this;}
        public Menu theme(Theme theme){Objects.requireNonNull(theme);return theme(()->theme);}
        public Menu theme(Supplier<Theme> theme){colors=Objects.requireNonNull(theme);return this;}
        public Menu tools(boolean russian){tools=true;ru=russian;return this;}
        public Menu window(UiWindow state){
            if(state.designWidth()!=width||state.designHeight()!=height)
                throw new IllegalArgumentException("Window size does not match menu");
            window=state;return this;
        }
        Node panel(Node body){
            return column(Objects.requireNonNull(body).grow(1)).padding(24).theme(colors)
                .panel().style(Style.DEFAULT.radius(16));
        }
        public UiScreen build(Screen parent,Function<UiScreen,Node> body){
            var screen=new UiScreen(title,width,height,parent,window==null?new UiWindow(width,height):window);
            screen.responsive(min).transitions(Spring.SMOOTH).developerTools(tools,ru);
            screen.profiler().enabled(tools);
            screen.animations().set(motion);
            return screen.content(panel(body.apply(screen)));
        }
    }
}
