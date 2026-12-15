package dev.aetherui.client.screen;

import dev.aetherui.client.ui.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.*;
import java.util.*;
import static dev.aetherui.client.ui.Ui.*;

/** Local snapshot. The demo never changes the player's items. */
public final class InventoryPreview extends UiScreen {
    private final List<ItemStack> items=new ArrayList<>();
    private final State<String> status=State.of("");
    private final boolean ru;
    private final boolean example;
    public InventoryPreview(Screen parent,boolean ru){
        super("Aether Inventory",872,544,parent);
        this.ru=ru;
        var player=Minecraft.getInstance().player;
        if(player==null)throw new IllegalStateException("Open an in-game world first");
        for(int i=0;i<36;i++)items.add(player.getInventory().getItem(i).copy());
        example=items.stream().allMatch(ItemStack::isEmpty);
        if(example){
            items.set(0,new ItemStack(Items.NETHERITE_INGOT,8));
            items.set(1,new ItemStack(Items.AMETHYST_SHARD,24));
            items.set(2,new ItemStack(Items.GOLD_BLOCK,4));
            items.set(3,new ItemStack(Items.EMERALD,16));
            items.set(4,new ItemStack(Items.BOOK));
            items.set(5,new ItemStack(Items.DIAMOND,6));
            items.set(6,new ItemStack(Items.SPYGLASS));
            items.set(7,new ItemStack(Items.APPLE,12));
            items.set(8,new ItemStack(Items.COMPASS));
        }
        developerTools(true,ru);profiler().enabled(true);
        var theme=new Theme(0xff309482,0xff202429,0xff30343a,0xfff4f5f7,0xffb3bac3,0xff141619);
        content(column(
            row(label(t("Инвентарь","Inventory")).font(26,true,theme.text()).grow(1),
                button(t("Назад","Back"),this::onClose).height(40).width(112)).align(Align.CENTER).height(48),
            label(example?t("Пустой инвентарь. Показан пример.","Empty inventory. Showing a sample."):
                t("Локальная копия инвентаря","Local inventory snapshot")).font(16,false,theme.muted()).height(24),
            row(GameViews.portrait(()->Minecraft.getInstance().player).width(192).background(theme.panel(),12),
                GameViews.slots(36,9,items::get,this::select,(a,b)->{
                    Collections.swap(items,a,b);select(b);
                }).grow(1)).gap(16).grow(1),
            label(()->status.get().isEmpty()?t("Выберите предмет","Select an item"):status.get()).font(19,true,theme.text()).height(28),
            label(t("Перетаскивание меняет только этот пример.","Dragging only changes this preview."))
                .font(15,false,theme.muted()).height(24)
        ).gap(16).padding(28).theme(theme).background(theme.surface(),16));
    }
    private void select(int index){
        var stack=items.get(index);
        status.set((index+1)+"    "+(stack.isEmpty()?t("Пусто","Empty"):stack.getHoverName().getString()+"   × "+stack.getCount()));
    }
    private String t(String a,String b){return ru?a:b;}
}
