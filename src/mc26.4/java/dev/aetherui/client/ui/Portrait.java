package dev.aetherui.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;

final class Portrait {
    static void draw(GuiGraphicsExtractor gui,LivingEntity entity,int x,int y,int w,int h,float mx,float my){
        int scale=Math.max(1,(int)(.84f*Math.min(w/Math.max(.1f,entity.getBbWidth()),
            h/Math.max(.1f,entity.getBbHeight()))));
        EntityPortraitWidget.extractEntityInInventoryFollowsMouse(gui,x,y,x+w,y+h,scale,0,entity);
    }
}
