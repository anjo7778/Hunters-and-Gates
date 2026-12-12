package com.huntersandgates.monarch.input.client;

import com.huntersandgates.families.sans.ranged.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Original-owner preferences only. Editing never casts or unlocks a power;
 * all values remain server-observed until an exact native acknowledgement. */
public final class RangedSettingsScreen extends Screen {
    private enum Page { GASTER,BONES,GRAVITY,GENERAL }
    private final UUID session;
    private RangedPreferences saved;
    private Page page=Page.GASTER;
    private int left,top,panel,age;
    private long waiting=-1;
    private String notice="ready";
    private final List<Component> labels=new ArrayList<>();
    private static Component text(String key){return Component.translatable("gui.huntersgates.sans.settings."+key);}
    private static String readable(String value){String s=value.toLowerCase(Locale.ROOT).replace('_',' ');return Character.toUpperCase(s.charAt(0))+s.substring(1);}
    public RangedSettingsScreen(UUID session){super(text("title"));this.session=Objects.requireNonNull(session);}
    @Override public boolean isPauseScreen(){return false;}
    private void rebuild(){clearWidgets();init();}
    @Override protected void init(){
        saved=MonarchInputClient.settings(session).orElse(null);labels.clear();panel=Math.min(620,width-16);left=(width-panel)/2;top=Math.max(8,(height-286)/2);
        if(width<340||height<286||saved==null){button(Component.translatable("gui.done"),width/2-42,height-26,84,this::onClose);return;}
        int tab=(panel-28)/4;
        for(var p:Page.values()){var b=button(text("page."+p.name().toLowerCase(Locale.ROOT)),left+8+p.ordinal()*(tab+4),top+43,tab,()->{page=p;rebuild();});b.active=p!=page&&waiting<0;}
        switch(page){
            case GASTER->{wheel(RangedWheelFields.FORMATION);wheel(RangedWheelFields.FIRING);manual(RangedManualFields.BLASTER_TYPE);manual(RangedManualFields.BLASTER_QUANTITY);manual(RangedManualFields.BLASTER_OUTPUT);manual(RangedManualFields.TARGETING);manual(RangedManualFields.PERSISTENCE);}
            case BONES->{wheel(RangedWheelFields.BONES);manual(RangedManualFields.BONE_VARIETY);manual(RangedManualFields.BONE_SIZE);manual(RangedManualFields.BONE_COLOR);manual(RangedManualFields.BONE_QUANTITY);manual(RangedManualFields.BONE_OUTPUT);}
            case GRAVITY->{wheel(RangedWheelFields.GRAVITY);manual(RangedManualFields.GRAVITY_TARGETS);manual(RangedManualFields.GRAVITY_INTENSITY);manual(RangedManualFields.GRAVITY_DURATION);}
            case GENERAL->{manual(RangedManualFields.SPENDING);manual(RangedManualFields.RESERVE);manual(RangedManualFields.AUTOMATIC_DODGE);}
        }
        button(Component.translatable("gui.done"),left+panel-92,top+258,84,this::onClose);
        button(RangedCombatHud.text("editor"),left+panel-116,top,108,()->minecraft.setScreen(new RangedHudScreen(this)));
    }
    private Button button(Component label,int x,int y,int w,Runnable action){return addRenderableWidget(Button.builder(label,b->action.run()).bounds(x,y,w,20).build());}
    private int row(Component label){int i=labels.size();labels.add(label);return top+70+i*23;}
    private void wheel(RangedWheelFields field){
        int y=row(text("field."+field.name().toLowerCase(Locale.ROOT)));int x=left+panel/2;
        var b=button(Component.literal(readable(field.label(field.selected(saved)))),x,y,panel/2-8,()->save(field.ordinal(),(field.selected(saved)+1)%field.size()));b.active=waiting<0;
        if(field==RangedWheelFields.BONES)b.setTooltip(Tooltip.create(text("help.bones")));
        if(field==RangedWheelFields.GRAVITY)b.setTooltip(Tooltip.create(text("help.gravity")));
    }
    private void manual(RangedManualFields field){
        int y=row(text("field."+field.name().toLowerCase(Locale.ROOT))),x=left+panel/2;
        if(field.selection()){
            var b=button(Component.literal(readable(field.text(saved))),x,y,panel/2-8,()->save(field.wireId(),(field.selected(saved)+1)%field.choiceCount()));b.active=waiting<0;
            if(field==RangedManualFields.BLASTER_TYPE)b.setTooltip(Tooltip.create(text("help.blaster_type")));
            if(field==RangedManualFields.BONE_SIZE)b.setTooltip(Tooltip.create(text("help.bone_size")));
            if(field==RangedManualFields.BONE_COLOR)b.setTooltip(Tooltip.create(text("help.bone_color")));
            return;
        }
        var box=addRenderableWidget(new EditBox(font,x,y,panel/2-67,20,text("field."+field.name().toLowerCase(Locale.ROOT))));box.setMaxLength(32);box.setValue(field.text(saved));box.setEditable(waiting<0);
        if(field==RangedManualFields.BLASTER_QUANTITY)box.setTooltip(Tooltip.create(text("help.blaster_quantity")));
        var b=button(text("save"),left+panel-63,y,55,()->{
            try{save(field.wireId(),field.parse(box.getValue()));}
            catch(IllegalArgumentException invalid){notice="invalid";}
        });b.active=waiting<0;
    }
    private void save(int field,long value){
        if(waiting>=0||saved==null)return;
        long revision=saved.revision();if(MonarchInputClient.edit(session,field,value)){waiting=revision;age=0;notice="waiting";rebuild();}
        else notice="unavailable";
    }
    @Override public void tick(){
        var current=MonarchInputClient.settings(session).orElse(null);
        if(current==null){if(saved!=null){saved=null;notice="unavailable";rebuild();}return;}
        if(saved==null||current.revision()!=saved.revision()){
            if(waiting>=0&&current.revision()>waiting){waiting=-1;notice="saved";}
            saved=current;rebuild();return;
        }
        if(waiting>=0&&++age>=100){waiting=-1;notice="unconfirmed";rebuild();}
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        super.render(g,mx,my,partial);
        if(width<340||height<286){g.drawCenteredString(font,text("small"),width/2,24,0xFFE8F0F8);return;}
        g.drawString(font,title,left+8,top+6,0xFFE8F0F8);g.drawWordWrap(font,text("subtitle"),left+8,top+23,panel-16,0xFFB1C2D3);
        if(saved==null){g.drawWordWrap(font,text("unavailable"),left+8,top+72,panel-16,0xFFE8F0F8);return;}
        for(int i=0;i<labels.size();i++)g.drawString(font,font.plainSubstrByWidth(labels.get(i).getString(),panel/2-16),left+8,top+76+i*23,0xFFE8F0F8);
        g.drawWordWrap(font,text("hint"),left+8,top+233,panel-16,0xFFB1C2D3);g.drawWordWrap(font,text(notice),left+8,top+261,panel-110,0xFF67D6F3);
    }
}
