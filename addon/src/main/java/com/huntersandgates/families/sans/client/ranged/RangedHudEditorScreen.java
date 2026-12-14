package com.huntersandgates.families.sans.client.ranged;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Drag in actual GUI coordinates; save normalized placement on release so
 * resolution/GUI-scale changes cannot strand the panel outside the viewport. */
public final class RangedHudEditorScreen extends Screen {
    private final Screen parent;
    private RangedPresentationPreferences.Hud draft;
    private Button done;
    private boolean dragging;
    private double offsetX,offsetY;
    public RangedHudEditorScreen(Screen parent){super(Component.translatable("gui.huntersgates.sans.presentation.move"));this.parent=parent;draft=RangedPresentationConfig.get().hud();}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){done=addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->onClose()).bounds(width/2-45,height-27,90,20).build());}
    // Screen.render calls this after our preview is drawn. Blurring that
    // preview makes the placement tool unreadable even with no movement.
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,30,0xb0101820);g.drawCenteredString(font,Component.translatable("gui.huntersgates.sans.presentation.drag_hint"),width/2,10,0xffe1f4ff);
        RangedHudClient.renderPanel(g,draft,true);super.render(g,mx,my,partial);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(done.isMouseOver(x,y))return super.mouseClicked(x,y,button);
        var bounds=RangedHudClient.bounds(width,height,draft);
        if(button==0&&bounds.contains(x,y)){dragging=true;offsetX=x-bounds.x();offsetY=y-bounds.y();return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(button==0&&dragging){
            var bounds=RangedHudClient.bounds(width,height,draft);
            double nx=width==bounds.width()?0:(x-offsetX)/(width-bounds.width()),ny=height==bounds.height()?0:(y-offsetY)/(height-bounds.height());
            draft=draft.placed(Math.clamp(nx,0,1),Math.clamp(ny,0,1));return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(button==0&&dragging){dragging=false;save();return true;}return super.mouseReleased(x,y,button);
    }
    private void save(){RangedPresentationConfig.update(prefs->prefs.withHud(draft));}
    @Override public void onClose(){save();minecraft.setScreen(parent);}
}
