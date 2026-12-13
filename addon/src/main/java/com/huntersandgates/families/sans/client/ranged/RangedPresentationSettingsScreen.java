package com.huntersandgates.families.sans.client.ranged;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Local preferences never enter a server packet or touch saved combat choices. */
public final class RangedPresentationSettingsScreen extends Screen {
    private final Screen parent;
    private boolean audio;
    private int left,top,panel;
    private String notice="";
    private final List<Component> labels=new ArrayList<>();
    private static Component text(String key,Object... values){return Component.translatable("gui.huntersgates.sans.presentation."+key,values);}
    private static Component toggle(boolean value){return Component.translatable(value?"options.on":"options.off");}
    public RangedPresentationSettingsScreen(Screen parent){super(text("title"));this.parent=parent;}
    @Override public boolean isPauseScreen(){return false;}
    private void rebuild(){clearWidgets();init();}
    private Button button(Component label,int x,int y,int w,Runnable action){return addRenderableWidget(Button.builder(label,b->action.run()).bounds(x,y,w,20).build());}
    private boolean compact(){return height<300||width<340;}
    private int rowY(int i){return top+(compact()?48:70)+i*(compact()?22:24);}
    private void row(String label,Component value,Runnable action){int i=labels.size();labels.add(text(label));button(value,left+panel/2,rowY(i),panel/2-10,action);}
    private void save(UnaryOperator<RangedPresentationPreferences> change){notice=RangedPresentationConfig.update(change)?"saved":RangedPresentationConfig.problem();rebuild();}
    private static double next(double value,double... choices){for(double choice:choices)if(choice>value+.0001)return choice;return choices[0];}
    @Override protected void init(){
        labels.clear();panel=Math.min(620,width-16);left=(width-panel)/2;top=Math.max(4,(height-300)/2);
        if(width<320||height<240){button(Component.translatable("gui.done"),width/2-45,height-28,90,this::onClose);return;}
        button(text("hud"),left+8,top+(compact()?23:42),panel/2-12,()->{audio=false;rebuild();}).active=audio;
        button(text("audio"),left+panel/2+4,top+(compact()?23:42),panel/2-12,()->{audio=true;rebuild();}).active=!audio;
        var prefs=RangedPresentationConfig.get();var h=prefs.hud();var a=prefs.audio();
        if(!audio){
            row("visible",toggle(h.visible()),()->save(p->p.withHud(new RangedPresentationPreferences.Hud(!h.visible(),h.x(),h.y(),h.scale(),h.opacity(),h.autoHide()))));
            row("scale",Component.literal(String.format(Locale.ROOT,"%.0f%%",h.scale()*100)),()->save(p->p.withHud(new RangedPresentationPreferences.Hud(h.visible(),h.x(),h.y(),next(h.scale(),.6,.75,.85,1,1.25,1.5),h.opacity(),h.autoHide()))));
            row("opacity",Component.literal(String.format(Locale.ROOT,"%.0f%%",h.opacity()*100)),()->save(p->p.withHud(new RangedPresentationPreferences.Hud(h.visible(),h.x(),h.y(),h.scale(),next(h.opacity(),.2,.4,.6,.8,1),h.autoHide()))));
            row("position",text("move"),()->minecraft.setScreen(new RangedHudEditorScreen(this)));
            row("default_position",text("reset"),()->save(p->p.withHud(h.placed(1,.55))));
            row("auto_hide",toggle(h.autoHide()),()->save(p->p.withHud(new RangedPresentationPreferences.Hud(h.visible(),h.x(),h.y(),h.scale(),h.opacity(),!h.autoHide()))));
        }else{
            row("enabled",toggle(a.enabled()),()->save(p->p.withAudio(new RangedPresentationPreferences.Audio(!a.enabled(),a.file(),a.loop(),a.volume(),a.fadeTicks(),a.resume()))));
            row("loop",toggle(a.loop()),()->save(p->p.withAudio(new RangedPresentationPreferences.Audio(a.enabled(),a.file(),!a.loop(),a.volume(),a.fadeTicks(),a.resume()))));
            row("resume",toggle(a.resume()),()->save(p->p.withAudio(new RangedPresentationPreferences.Audio(a.enabled(),a.file(),a.loop(),a.volume(),a.fadeTicks(),!a.resume()))));
            row("volume",Component.literal(String.format(Locale.ROOT,"%.0f%%",a.volume()*100)),()->save(p->p.withAudio(new RangedPresentationPreferences.Audio(a.enabled(),a.file(),a.loop(),next(a.volume(),0,.25,.5,.75,1),a.fadeTicks(),a.resume()))));
            row("fade",Component.literal(String.format(Locale.ROOT,"%.2fs",a.fadeTicks()/20.0)),()->save(p->p.withAudio(new RangedPresentationPreferences.Audio(a.enabled(),a.file(),a.loop(),a.volume(),(int)next(a.fadeTicks(),0,5,10,15,20,40,100),a.resume()))));
            labels.add(text("file"));int y=rowY(5);
            var file=addRenderableWidget(new EditBox(font,left+panel/2,y,panel/2-72,20,text("file")));file.setMaxLength(120);file.setValue(a.file());
            button(text("save"),left+panel-66,y,56,()->{
                try{var updated=new RangedPresentationPreferences.Audio(a.enabled(),file.getValue().strip(),a.loop(),a.volume(),a.fadeTicks(),a.resume());save(p->p.withAudio(updated));}
                catch(IllegalArgumentException invalid){notice="invalid_file";}
            });
        }
        button(Component.translatable("gui.done"),left+panel-98,top+(compact()?206:272),88,this::onClose);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        super.render(g,mx,my,partial);
        if(width<320||height<240){g.drawCenteredString(font,text("small"),width/2,24,0xffe1f4ff);return;}
        g.drawString(font,title,left+8,top+6,0xffe1f4ff);if(!compact())g.drawWordWrap(font,text("local_only"),left+8,top+23,panel-16,0xffa8c3d2);
        for(int i=0;i<labels.size();i++)g.drawString(font,font.plainSubstrByWidth(labels.get(i).getString(),panel/2-20),left+8,rowY(i)+6,0xffe1f4ff);
        if(!compact())g.drawWordWrap(font,text(audio?"audio_hint":"hud_hint"),left+8,top+222,panel-16,0xffa8c3d2);
        String message=!notice.isEmpty()?notice:!RangedPresentationConfig.problem().isEmpty()?RangedPresentationConfig.problem():audio?RangedLocalSoundtrack.problem():"";
        if(!message.isEmpty())g.drawWordWrap(font,text(message),left+8,top+(compact()?188:251),panel-116,0xff67d6f3);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
}
