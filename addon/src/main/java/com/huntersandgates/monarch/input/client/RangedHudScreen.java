package com.huntersandgates.monarch.input.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;

/** Drag only this supplementary display. Native HUD owners are untouched. */
final class RangedHudScreen extends Screen {
    private final Screen parent;
    private RangedHudLayout preview=RangedCombatHud.layout();
    private boolean dragging,failed;
    private double grabX,grabY;
    RangedHudScreen(){this(null);}
    RangedHudScreen(Screen parent){super(RangedCombatHud.text("editor"));this.parent=parent;}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        int w=Math.min(140,(width-28)/4),x=(width-(4*w+12))/2,y=height-52;
        addRenderableWidget(Button.builder(RangedCombatHud.text("enabled",RangedCombatHud.onOff(preview.enabled())),b->update(new RangedHudLayout(!preview.enabled(),preview.autoHide(),preview.x(),preview.y(),preview.scale(),preview.opacity()))).bounds(x,y,w,20).build());
        addRenderableWidget(Button.builder(RangedCombatHud.text("auto_hide",RangedCombatHud.onOff(preview.autoHide())),b->update(new RangedHudLayout(preview.enabled(),!preview.autoHide(),preview.x(),preview.y(),preview.scale(),preview.opacity()))).bounds(x+w+4,y,w,20).build());
        addRenderableWidget(Button.builder(RangedCombatHud.text("scale",Math.round(preview.scale()*100)),b->update(new RangedHudLayout(preview.enabled(),preview.autoHide(),preview.x(),preview.y(),preview.scale()>=1.49?.65:Math.min(1.5,Math.round((preview.scale()+.1)*100)/100.0),preview.opacity()))).bounds(x+2*(w+4),y,w,20).build());
        addRenderableWidget(Button.builder(RangedCombatHud.text("opacity",Math.round(preview.opacity()*100)),b->update(new RangedHudLayout(preview.enabled(),preview.autoHide(),preview.x(),preview.y(),preview.scale(),preview.opacity()>=.99?.25:Math.min(1,Math.round((preview.opacity()+.15)*100)/100.0)))).bounds(x+3*(w+4),y,w,20).build());
        addRenderableWidget(Button.builder(RangedCombatHud.text("reset"),b->update(RangedHudLayout.DEFAULT)).bounds(width/2-122,height-26,118,20).build());
        addRenderableWidget(Button.builder(net.minecraft.network.chat.Component.translatable("gui.done"),b->onClose()).bounds(width/2+4,height-26,118,20).build());
    }
    private void update(RangedHudLayout next){preview=next;failed=!RangedCombatHud.save(next);rebuildWidgets();}
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(super.mouseClicked(mx,my,button))return true;
        int x=RangedCombatHud.left(preview,width),y=RangedCombatHud.top(preview,height);
        if(button==0&&my<height-58&&mx>=x&&mx<x+RangedCombatHud.WIDTH*preview.scale()&&my>=y&&my<y+RangedCombatHud.HEIGHT*preview.scale()){
            dragging=true;grabX=mx-x;grabY=my-y;return true;}return false;
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        if(!dragging||button!=0)return super.mouseDragged(mx,my,button,dx,dy);
        double availableX=Math.max(1,width-RangedCombatHud.WIDTH*preview.scale()-8),availableY=Math.max(1,height-RangedCombatHud.HEIGHT*preview.scale()-8);
        preview=new RangedHudLayout(preview.enabled(),preview.autoHide(),Math.clamp((mx-grabX-4)/availableX,0,1),Math.clamp((my-grabY-4)/availableY,0,1),preview.scale(),preview.opacity());return true;
    }
    @Override public boolean mouseReleased(double mx,double my,int button){if(dragging&&button==0){dragging=false;failed=!RangedCombatHud.save(preview);return true;}return super.mouseReleased(mx,my,button);}
    @Override public void onClose(){failed=!RangedCombatHud.save(preview);if(!failed)minecraft.setScreen(parent);}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){
        // Native Screen.render blurs its background BEFORE widgets. Draw the
        // local preview after that pass so the card stays sharp beneath them.
        super.renderBackground(g,mx,my,partial);RangedCombatHud.draw(g,preview,true);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        super.render(g,mx,my,partial);g.drawCenteredString(font,title,width/2,12,0xffdceeff);
        g.drawCenteredString(font,RangedCombatHud.text(failed?"save_failed":"drag"),width/2,27,failed?0xffff8c8c:0xffa8bdd5);
    }
}
