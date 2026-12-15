package dev.aetherui.client.ui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.aetherui.client.render.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;

import static com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;

/** Declarative window. Build the tree once and update State values on the client thread. */
public class UiScreen extends OverlayScreen {
    private final UiBatch batch;
    private UiBatch foreground;
    private final State<Integer> accent = State.of(0xff805df6);
    private final State<Boolean> effects = State.of(true);
    private UiTree tree;
    private UiTree behind;
    private long revision,lastFrame;
    private final UiProfiler profiler;
    private int viewport,modalWidth;
    private UiInspector inspector;
    private boolean tools,toolsRu,inspecting,inspectorLeft;
    public UiScreen developerTools(boolean enabled,boolean russian){
        tools=enabled;toolsRu=russian;
        if(!enabled){
            if(inspecting)dismissModal();
            if(inspector!=null)inspector.highlightChanges(false);
        }
        return this;
    }
    public UiInspector inspect(){
        if(tree==null)throw new IllegalStateException("No UI mounted");
        if(inspector==null)inspector=new UiInspector(behind==null?tree:behind);
        return inspector;
    }
    public void toggleInspector(){
        if(inspecting){dismissModal();return;}
        if(tree==null||behind!=null||viewport<312||designHeight<440)return;
        int w=Math.min(332,viewport),h=Math.min(556,designHeight);
        modal(inspect().panel(this,toolsRu),w,h);
        inspecting=true;
        tree.layout.layout(new Ui.Bounds(inspectorLeft?0:viewport-w,(designHeight-h)/2f,w,h),false);
    }
    void swapInspectorSide(){
        inspectorLeft=!inspectorLeft;
        var b=tree.layout.area();
        tree.layout.layout(new Ui.Bounds(inspectorLeft?0:viewport-b.w(),b.y(),b.w(),b.h()),false);
        tree.touch();
    }
    private Spring transitions;
    private final Spring.Value enter=new Spring.Value(1);
    private UiTree outgoing;
    private final java.util.Deque<java.util.function.Supplier<Ui.Node>> pages=new java.util.ArrayDeque<>();
    public UiScreen page(java.util.function.Supplier<Ui.Node> factory){
        content(factory.get());pages.push(factory);return this;
    }
    public boolean back(){
        if(modalOpen()){dismissModal();return true;}
        if(pages.size()<2)return false;
        pages.pop();content(pages.peek().get());return true;
    }

    public UiScreen(String title, int w, int h, Screen parent) {
        this(title,w,h,parent,new UiWindow(w,h));
    }
    public UiScreen(String title, int w, int h, Screen parent, UiWindow state) {
        super(Component.literal(title),w,h,parent,state);
        batch = new UiBatch(w,h);
        viewport=w;profiler=new UiProfiler(batch);
        movable(58,24);
    }
    public UiScreen content(Ui.Node root) {
        outgoing=transitions!=null && effects.get() && behind==null && tree!=null && tree.models.isEmpty()?tree:null;
        behind=null;inspector=null;inspecting=false;
        tree=create(root);
        enter.snap(transitions!=null && effects.get()?0:1);
        lastFrame=System.nanoTime();
        revision++;
        return this;
    }
    private UiTree create(Ui.Node root) {
        var t=new UiTree(root,viewport,designHeight,accent,effects);
        t.profiler=profiler;t.layout.spring=transitions;
        return t;
    }
    public UiScreen responsive(int minWidth){window.responsive(minWidth);return this;}
    public int viewportWidth(){return viewport;}
    public int viewportHeight(){return designHeight;}
    /** Move keyboard focus to a visible input with the given id. */
    public boolean focus(String id){
        return tree!=null && tree.focusOn(java.util.Objects.requireNonNull(id));
    }
    public UiScreen transitions(Spring spring) {
        transitions=java.util.Objects.requireNonNull(spring);
        if(tree!=null)tree.layout.spring=spring;
        return this;
    }
    public UiProfiler profiler(){return profiler;}
    public UiBatch.GpuStats gpuStats(){return batch.gpuStats();}
    public void blurQuality(Backdrop.Quality value){batch.blurQuality(value);}
    /** Client-frame callback, before input interpolation and dirty checks. */
    protected void onFrame(double seconds) {}
    public UiScreen dragArea(int header, int corner) { movable(header,corner); return this; }
    // Keep the declarative overloads visible next to OverlayScreen's coordinate-based button.
    protected static Ui.Node button(String label, Runnable click) { return Ui.button(label,click); }
    protected static Ui.Node button(java.util.function.Supplier<String> text, Runnable click) {
        return Ui.button(text,click);
    }
    public State<Integer> accent() { return accent; }
    public State<Boolean> animations() { return effects; }
    public UiBatch.Stats batchStats() { return batch.stats(); }
    public UiBatch.Regions regionStats() { return batch.regions(); }
    public void toast(String message) { tree.popups.toast(message); }
    public void confirm(String message,Runnable accept) { tree.popups.confirm(message,accept); }
    /** A modal can contain a full component tree. It traps focus until dismissed. */
    public void modal(Ui.Node panel,int width,int height) {
        if(tree==null || width<=0 || height<=0 || width>designWidth || height>designHeight)
            throw new IllegalArgumentException("Modal must fit an existing screen");
        if(behind!=null) dismissModal();
        outgoing=null;enter.snap(1);
        var next=create(panel);
        modalWidth=width;
        width=Math.min(width,viewport);
        next.layout.layout(new Ui.Bounds((viewport-width)/2f,(designHeight-height)/2f,width,height),false);
        tree.reset();
        behind=tree;
        tree=next;
        revision++;
    }
    public void dismissModal() {
        if(behind==null)return;
        inspecting=false;
        tree=behind;
        behind=null;
        tree.touch();
        revision++;
    }
    public boolean modalOpen(){return behind!=null;}
    /** Native item model in the current window's logical coordinates, after super.compose(gui). */
    protected static void drawItem(GuiGraphicsExtractor gui,net.minecraft.world.item.ItemStack stack,Ui.Bounds box){
        if(stack.isEmpty() || !(box.w()>0 && box.h()>0))return;
        float side=Math.min(box.w(),box.h());
        gui.pose().pushMatrix();
        try {
            gui.pose().translate(box.midX()-side/2,box.midY()-side/2).scale(side/16);
            gui.item(stack,0,0);
        } finally {gui.pose().popMatrix();}
    }
    /** Recalculate positions after changing layout properties on the mounted tree. */
    public void reflow() {
        if (tree == null) return;
        tree.layout.layout(tree.layout.area(),effects.get());
        tree.touch();
    }

    @Override protected void compose(GuiGraphicsExtractor gui) {
        if (tree == null) return;
        long now=System.nanoTime();
        int actual=window.logicalWidth();
        if(viewport!=actual) {
            viewport=actual;batch.size(viewport,designHeight);
            outgoing=null;
            if(behind!=null) {
                behind.popups.width=actual;
                behind.layout.layout(new Ui.Bounds(0,0,actual,designHeight),false);
                var old=tree.layout.area();
                float width=Math.min(actual,modalWidth);
                tree.layout.layout(new Ui.Bounds(inspecting?(inspectorLeft?0:actual-width):(actual-width)/2,old.y(),width,old.h()),false);
            } else tree.layout.layout(new Ui.Bounds(0,0,actual,designHeight),effects.get());
            tree.popups.close();tree.popups.width=actual;revision++;
        }
        if(transitions!=null) {
            if(!effects.get()) {
                if(enter.get()!=1)revision++;
                enter.snap(1);outgoing=null;
            } else if(enter.advance(Spring.SMOOTH,1,(now-lastFrame)/1e9))revision++;
            if(enter.get()>=1) outgoing=null;
        }
        onFrame(Math.clamp((now-lastFrame)/1e9,0,.2));
        lastFrame=now;
        var host=minecraft.getWindow();
        boolean active=minecraft.isWindowActive() && window.gesture()==UiWindow.Gesture.NONE;
        if (!minecraft.isWindowActive() && (tree.focus != null || tree.pressed != null || tree.popups.active())) tree.reset();
        float x = active ? (float)localX(minecraft.mouseHandler.getScaledXPos(host)) : -1;
        float y = active ? (float)localY(minecraft.mouseHandler.getScaledYPos(host)) : -1;
        if(minecraft.level!=null)for(var n:tree.models)
            if(n.displayed && n.control instanceof GameViews.Slot slot)slot.sync(n);
        if(inspector!=null&&inspector.refresh(now))revision++;
        if (tree.update(x,y,now)) revision++;
        if (tree.hot != null) gui.requestCursor(tree.hot.edit != null ? CursorTypes.IBEAM : CursorTypes.POINTING_HAND);
        batch.draw(gui, (float) frame().w()*scale()/viewport, revision, c -> {
            if(behind!=null) {
                behind.paint(c);
                if(inspecting)inspector.paint(c,now,true);
                else c.rect(0,0,viewport,designHeight,22,0xb7060816);
            }
            float t=Math.clamp(enter.get(),0,1);
            if(outgoing!=null)c.layer(-12*t,0,1-t,outgoing::paint);
            if(t<1)c.layer(0,0,t,tree::paint);
            else tree.paint(c);
            if(behind==null&&inspector!=null)inspector.paint(c,now,false);
        });
        if(!tree.models.isEmpty()){
            for(var n:tree.models){
                if(!n.displayed || n.opacity<.5f)continue;
                if(n.video!=null){
                    float ratio=Math.min(n.box.w()/n.video.width(),n.box.h()/n.video.height());
                    int w=Math.round(n.video.width()*ratio),h=Math.round(n.video.height()*ratio);
                    if(w>0 && h>0)n.video.draw(gui,Math.round(n.box.midX()-w/2f),Math.round(n.box.midY()-h/2f),w,h);
                    continue;
                }
                if(minecraft.level==null)continue;
                if(n.control instanceof GameViews.Slot slot)slot.draw(gui,n.box);
                else GameViews.drawPortrait(gui,n,(float)minecraft.mouseHandler.getScaledXPos(host),
                    (float)minecraft.mouseHandler.getScaledYPos(host));
            }
            if(foreground==null)foreground=new UiBatch(viewport,designHeight);
            foreground.size(viewport,designHeight);
            foreground.draw(gui,(float)frame().w()*scale()/viewport,revision,tree::paintOverlay);
        }
        else if(foreground!=null){foreground.close();foreground=null;}
        if(profiler.enabled())profiler.record(System.nanoTime()-now);
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if(tree!=null && e.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT)
            return tree.context((float)localX(e.x()),(float)localY(e.y()));
        if (tree != null && e.button()==MOUSE_BUTTON_LEFT &&
            tree.press((float)localX(e.x()),(float)localY(e.y()),twice)) return true;
        return behind!=null || super.mouseClicked(e,twice);
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) {
        if (tree != null && e.button()==MOUSE_BUTTON_LEFT &&
            tree.release((float)localX(e.x()),(float)localY(e.y()))) return true;
        return super.mouseReleased(e);
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) {
        if (tree != null && e.button()==MOUSE_BUTTON_LEFT &&
            tree.drag((float)localX(e.x()),(float)localY(e.y()))) return true;
        return super.mouseDragged(e,dx,dy);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        return tree != null && tree.wheel((float)localX(x),(float)localY(y),dy) || super.mouseScrolled(x,y,dx,dy);
    }
    @Override public boolean charTyped(CharacterEvent e) {
        if(tree!=null && e.isAllowedChatCharacter() && tree.type(e.codepointAsString())) return true;
        return super.charTyped(e);
    }
    @Override public boolean keyPressed(KeyEvent e) {
        if (tree != null) {
            if(tools && e.key()==com.mojang.blaze3d.platform.InputConstants.KEY_F8){
                toggleInspector();return true;
            }
            if(tree.popups.active()) return e.isPaste() ? tree.type(minecraft.keyboardHandler.getClipboard()) :
                tree.key(e.key(),e.hasShiftDown());
            if(tree.focus!=null && tree.focus.control instanceof ColorPicker && e.isPaste())
                return tree.type(minecraft.keyboardHandler.getClipboard());
            LineEdit field = tree.editor();
            if (field != null) {
                tree.touch();
                if (e.isSelectAll()) { field.all(); return true; }
                if (e.isCopy() || e.isCut()) {
                    String s=field.selected();
                    if (!s.isEmpty()) {
                        minecraft.keyboardHandler.setClipboard(s);
                        if (e.isCut()) field.insert("");
                    }
                    return true;
                }
                if (e.isPaste()) { field.insert(minecraft.keyboardHandler.getClipboard()); return true; }
            }
            if (tree.key(e.key(),e.hasShiftDown())) return true;
            if(behind!=null) {
                if(e.isEscape()) dismissModal();
                return true;
            }
        }
        if(e.isEscape() && back())return true;
        return super.keyPressed(e);
    }
    @Override public void removed() {
        if (tree != null) tree.reset();
        batch.close();
        if(foreground!=null){foreground.close();foreground=null;}
        super.removed();
    }
}
