package com.huntersandgates.client.settings;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.classes.HunterRole;
import com.huntersandgates.integration.NativeHunterAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;

/** Browse native hunter roles. Reading a card never assigns a class or rerolls an awakening. */
public final class HunterClassesScreen extends Screen {
    private final Screen parent;
    private final CreateWorldScreen creation;
    private HunterRole selected;

    public HunterClassesScreen(Screen parent, CreateWorldScreen creation) {
        super(Component.literal("Hunter Classes"));
        this.parent=parent;this.creation=creation;
        var player=Minecraft.getInstance().player;
        selected=player==null?HunterRole.FIGHTER:HunterClassAccess.role(player).orElse(HunterRole.FIGHTER);
    }

    public HunterRole selectedRole(){return selected;}
    public boolean isCreationDraft(){return creation!=null;}

    @Override protected void init() {
        int span=Math.min(480,width-32),left=(width-span)/2,half=(span-6)/2;
        int i=0;
        for(var role:HunterRole.values()){
            int index=i++;
            addRenderableWidget(Button.builder(Component.literal("View "+role.displayName()),b->selected=role)
                    .bounds(left+(index%2)*(half+6),44+(index/2)*24,half,20).build());
        }
        int y=Math.max(156,height-80);
        addRenderableWidget(Button.builder(Component.literal(CountryClient.ENTRY_LABEL),b->{
            if(creation!=null)CountryClient.openCreation(this,creation);else CountryClient.openWorld(this);
        }).bounds(left,y,half,20).build());
        addRenderableWidget(Button.builder(Component.literal(DestructionClient.ENTRY_LABEL),b->{
            if(creation!=null)DestructionClient.openCreation(this,creation);else DestructionClient.openWorld(this);
        }).bounds(left+half+6,y,half,20).build());
        Button society=addRenderableWidget(Button.builder(Component.literal("Hunter society"),b->{
            if(creation!=null)SocietyCreationClient.open(creation);else SocietyClient.open(this);
        }).bounds(left,y+24,half,20).build());
        society.active=creation==null||SocietyCreationClient.available();
        Button controls=addRenderableWidget(Button.builder(Component.literal("Controls"),b->minecraft.setScreen(
                new com.huntersandgates.client.controls.ControlReviewScreen(this)))
                .bounds(left+half+6,y+24,half,20).build());
        controls.active=creation==null;
        addRenderableWidget(Button.builder(Component.literal("Class advancements"),b->PowerSettingsClient.openAdvancements(this,creation))
                .bounds(left,Math.max(y+48,height-28),half,20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"),b->onClose())
                .bounds(left+half+6,Math.max(y+48,height-28),half,20).build());
    }

    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){
        renderBackground(graphics,mouseX,mouseY,partialTick);
        super.render(graphics,mouseX,mouseY,partialTick);
        graphics.drawCenteredString(font,title,width/2,16,CivicTheme.TEXT);
        var player=minecraft.player;
        String status=creation!=null?"Complete the native assessment after entering the world."
                :player==null?"No hunter connected."
                :"Native class: "+HunterClassAccess.role(player).map(HunterRole::displayName)
                        .orElseGet(()->NativeHunterAccess.hunterClass(player).toString())
                        +"  |  Rank: "+NativeHunterAccess.rank(player)
                        +com.huntersandgates.classes.HunterAdvancements.presentationDefinition(player)
                            .map(job->"  |  "+job.name()).orElse("");
        graphics.drawCenteredString(font,Component.literal(font.plainSubstrByWidth(status,width-24)),width/2,34,CivicTheme.MUTED);
        int span=Math.min(480,width-32),left=(width-span)/2,y=120;
        graphics.drawString(font,selected.displayName(),left,y,CivicTheme.TEXT,false);
        y+=14;
        for(var line:font.split(Component.literal(selected.description()),span)){
            graphics.drawString(font,line,left,y,CivicTheme.MUTED,false);y+=font.lineHeight;
        }
        if(height>=300){
            y+=8;
            for(var line:font.split(Component.literal("Skills use native hunter slots, mana and cooldowns. Class and rank are separate."),span)){
                graphics.drawString(font,line,left,y,CivicTheme.MUTED,false);y+=font.lineHeight;
            }
        }
    }

    @Override public void onClose(){minecraft.setScreen(parent);}
}
