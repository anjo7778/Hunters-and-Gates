package com.huntersandgates.client.appearance;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Native control; no replacement of Hunter Society/SLR UI. */
public final class AppearanceScreen extends Screen {
    private final Screen parent;
    private PlayerSkin.Model chosen;
    private String status = "Drop a PNG or .appearance.json here.";
    public AppearanceScreen(Screen parent) {
        super(Component.literal("Hunters & Gates | Appearance"));
        this.parent=parent;
    }
    @Override protected void init(){
        if(chosen==null)chosen=LocalAvatarSkins.size()>0?LocalAvatarSkins.model():
                minecraft.player==null?PlayerSkin.Model.SLIM:minecraft.player.getSkin().model();
        int w=Math.min(220,width-16), x=(width-w)/2,y=height/2-58;
        addRenderableWidget(Button.builder(Component.literal("Arm model: "+(chosen==PlayerSkin.Model.SLIM?"Slim":"Classic")),b->{
            var next=chosen==PlayerSkin.Model.SLIM?PlayerSkin.Model.WIDE:PlayerSkin.Model.SLIM;
            try{LocalAvatarSkins.changeModel(minecraft,next);chosen=next;status="Arm model selected.";rebuildWidgets();}
            catch(Exception ex){status="Model not changed: "+message(ex);}
        }).bounds(x,y,w,20).build());
        boolean imported=LocalAvatarSkins.size()>0;
        var shape=LocalAvatarSkins.shape();
        var contour=addRenderableWidget(Button.builder(Component.literal("Body contour: "+(shape.enabled()?"On":"Off")),b->{
            try{LocalAvatarSkins.changeShape(minecraft,LocalAvatarSkins.shape().enabled(!LocalAvatarSkins.shape().enabled()));status="Body settings saved.";rebuildWidgets();}
            catch(Exception ex){status=message(ex);}
        }).bounds(x,y+24,w,20).build());
        contour.active=imported;
        var less=addRenderableWidget(Button.builder(Component.literal("-"),b->adjust(-.05)).bounds(x,y+48,28,20).build());
        var more=addRenderableWidget(Button.builder(Component.literal("+"),b->adjust(.05)).bounds(x+w-28,y+48,28,20).build());
        less.active=more.active=imported&&shape.enabled();
        addRenderableWidget(Button.builder(Component.literal("Restore account skin"),b->{
            try{LocalAvatarSkins.reset(minecraft);chosen=minecraft.player.getSkin().model();status="Account skin restored.";rebuildWidgets();}
            catch(Exception ex){status="Reset failed: "+message(ex);}
        }).bounds(x,y+72,w,20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"),b->onClose()).bounds(x,y+96,w,20).build());
    }
    private void adjust(double delta){
        try{var shape=LocalAvatarSkins.shape();LocalAvatarSkins.changeShape(minecraft,shape.chest(shape.chestProjection()+delta));status="Chest depth saved.";rebuildWidgets();}
        catch(Exception ex){status=message(ex);}
    }
    @Override public void onFilesDrop(List<Path> files){
        if(files.size()!=1){status="Drop exactly one PNG or appearance project.";return;}
        try{
            Path file=files.getFirst();
            if(file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")){
                LocalAvatarSkins.importProject(minecraft,file);chosen=LocalAvatarSkins.model();
            }else LocalAvatarSkins.importSkin(minecraft,file,chosen);
            status="Imported "+LocalAvatarSkins.size()+" x "+LocalAvatarSkins.size()+(LocalAvatarSkins.animatedFace()?" + PNG face.":".");
            rebuildWidgets();
        }catch(Exception ex){status="Import rejected: "+message(ex);}
    }
    private static String message(Exception e){return e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
    @Override public void tick(){if(!LocalAvatarSkins.allowed(minecraft))onClose();}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        // Screen.render already renders the background in the pinned runtime.
        super.render(g,mouseX,mouseY,partial);
        g.drawCenteredString(font,title,width/2,Math.max(3,height/2-90),0xffffff);
        String active=LocalAvatarSkins.size()==0?"Account skin":LocalAvatarSkins.size()+" x "+LocalAvatarSkins.size()+" active";
        g.drawCenteredString(font,active,width/2,Math.max(14,height/2-77),0x9dcfe4);
        g.drawCenteredString(font,String.format(Locale.ROOT,"Chest depth %.2f",LocalAvatarSkins.shape().chestProjection()),width/2,height/2-4,0xffffff);
        g.drawCenteredString(font,font.plainSubstrByWidth(status,Math.max(1,width-12)),width/2,height/2+66,0xffffff);
        g.drawCenteredString(font,font.plainSubstrByWidth("Shape uses the Epic Fight player mesh; armor can hide it.",Math.max(1,width-12)),width/2,height/2+78,0xaaaaaa);
    }
}
