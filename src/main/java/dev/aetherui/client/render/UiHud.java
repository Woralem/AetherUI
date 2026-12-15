package dev.aetherui.client.render;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;

/** One independently cached HUD layer per instance. Attach via the host's HUD event. */
public final class UiHud implements AutoCloseable {
    private final int width,height;
    private final UiBatch batch;
    public enum Anchor { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER }
    public UiHud(int width,int height){
        if(width<1||height<1)throw new IllegalArgumentException("Invalid HUD size");
        this.width=width;this.height=height;
        batch=new UiBatch(width,height);
    }
    public void draw(GuiGraphicsExtractor gui,Anchor anchor,float x,float y,float scale,long revision,Consumer<GpuCanvas> paint){
        if(!Float.isFinite(scale)||scale<=0)throw new IllegalArgumentException("Invalid HUD scale");
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.gui.hud.isHidden())return;
        float dx=gui.guiWidth()-scale*width,dy=gui.guiHeight()-scale*height;
        switch(anchor){
            case TOP_LEFT->{}
            case BOTTOM_LEFT->y=dy-y;
            case TOP_RIGHT->x=dx-x;
            case BOTTOM_RIGHT->{x=dx-x;y=dy-y;}
            case CENTER->{x+=dx/2;y+=dy/2;}
        }
        gui.pose().pushMatrix();
        try{
            gui.pose().translate(x,y).scale(scale);
            batch.draw(gui,scale*mc.getWindow().getGuiScale(),revision,paint);
        }finally{gui.pose().popMatrix();}
    }
    public UiBatch.Stats stats(){return batch.stats();}
    @Override public void close(){batch.close();}
}
