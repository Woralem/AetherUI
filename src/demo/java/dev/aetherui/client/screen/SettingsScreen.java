package dev.aetherui.client.screen;
import dev.aetherui.client.ui.*;
import static dev.aetherui.client.ui.Ui.*;
import static dev.aetherui.client.ui.SettingsForm.Option.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import java.io.IOException;
import java.nio.file.*;
import java.util.Properties;

public final class SettingsScreen extends UiScreen {
    private final Path folder=FabricLoader.getInstance().getConfigDir();
    private final Path values=folder.resolve("aether-sample.properties");
    private final Path schema=folder.resolve("aether-form.json");
    private final SettingsForm.Live live=new SettingsForm.Live(schema,4);
    private SettingsForm form;
    private final boolean ru;
    private static final Theme GRAPHITE=new Theme(0xff267e73,0xff22252a,0xff30343a,0xfff4f5f7,0xffb3bac3,0xff141619);
    private final State<String> message=State.of("");
    public SettingsScreen(Screen parent,boolean ru){
        super("Aether Settings",752,576,parent);this.ru=ru;
        responsive(416).transitions(Spring.SMOOTH).dragArea(68,16);
        form=new SettingsForm(text("profile",t("Профиль","Profile"),"Aether"),
            range("scale",t("Масштаб","Scale"),50,150,100),
            flag("labels",t("Подписи","Labels"),true),
            flag("sounds",t("Звуки","Sounds"),false));
        developerTools(true,ru);profiler().enabled(true);
        form=live.poll(form);
        if(Files.exists(values))try(var in=Files.newBufferedReader(values)){
            var p=new Properties();p.load(in);form.load(p);
        }catch(IOException|IllegalArgumentException e){message.set(t("Ошибка чтения настроек","Invalid settings"));}
        page(this::formPage);
    }
    private String t(String a,String b){return ru?a:b;}
    private Node formPage(){
        return column(
            row(label(t("Настройки","Settings")).font(24,false,GRAPHITE.text()).grow(1),
                button(t("Назад","Back"),this::onClose).width(96).height(36))
                .align(Align.CENTER).height(40),
            label(()->!live.error().get().isEmpty()?t("Проверьте aether-form.json","Check aether-form.json"):
                message.get().isBlank()?t("Локальный пример формы","Local sample form"):message.get()).font(14,false,GRAPHITE.muted()).height(20),
            form.grid(336).grow(1),
            row(button("JSON",this::writeSchema).width(84),
                button(t("Сброс","Reset"),form::reset).width(96),spacer(),
                button(t("Сохранить","Save"),this::save).width(144).primary()).gap(8).height(40)
        ).theme(GRAPHITE).padding(24).gap(12).background(GRAPHITE.surface(),16);
    }
    @Override public void tick(){
        super.tick();
        var next=live.poll(form);
        if(next!=form){form=next;message.set(t("Форма обновлена","Form reloaded"));content(formPage());}
    }
    private void writeSchema(){
        try{Files.writeString(schema,form.schema(),StandardOpenOption.CREATE_NEW);message.set("config/aether-form.json");}
        catch(FileAlreadyExistsException e){message.set(t("Файл JSON уже существует","JSON already exists"));}
        catch(IOException e){message.set(t("Ошибка записи","Write failed"));}
    }
    private void save(){
        try{form.save(values);message.set(t("Настройки сохранены","Settings saved"));}
        catch(IOException e){message.set(t("Ошибка записи","Write failed"));}
    }
}
