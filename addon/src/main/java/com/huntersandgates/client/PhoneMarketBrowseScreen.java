package com.huntersandgates.client;

import com.huntersandgates.phone.PhoneMarket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A local search over the already authorized bounded snapshot; sends no network requests. */
final class PhoneMarketBrowseScreen extends Screen {
    private final PhoneScreen parent;
    private PhoneMarket.Category category;
    private PhoneMarket.RarityFilter rarity;
    private String query;
    private int left,top,frameWidth,frameHeight;
    private boolean tooSmall;
    PhoneMarketBrowseScreen(PhoneScreen parent,PhoneMarket.Category category,PhoneMarket.RarityFilter rarity,String query){
        super(Component.literal("Market search"));this.parent=parent;this.category=category;this.rarity=rarity;this.query=query;
    }
    @Override protected void init(){
        frameWidth=Math.max(1,Math.min(310,width-12));frameHeight=Math.max(1,Math.min(210,height-12));
        left=(width-frameWidth)/2;top=(height-frameHeight)/2;
        tooSmall=frameWidth<176||frameHeight<181;
        if(tooSmall){
            addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose())
                    .bounds(left+8,top+frameHeight-24,Math.max(1,frameWidth-16),20).build());
            return;
        }
        int inner=frameWidth-16;
        var input=new EditBox(font,left+8,top+36,inner,20,Component.literal("Item or shop search"));
        input.setMaxLength(PhoneMarket.MAX_SEARCH);input.setValue(query);input.setResponder(v->query=v);
        addRenderableWidget(input);
        var categoryButton=addRenderableWidget(Button.builder(Component.literal("Category: "+category.label()),b->{
            category=category.next();b.setMessage(Component.literal("Category: "+category.label()));
        }).bounds(left+8,top+62,inner,20).build());
        var rarityButton=addRenderableWidget(Button.builder(Component.literal("Native rarity: "+rarity.label()),b->{
            rarity=rarity.next();b.setMessage(Component.literal("Native rarity: "+rarity.label()));
        }).bounds(left+8,top+88,inner,20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset"),b->{
            category=PhoneMarket.Category.ALL;rarity=PhoneMarket.RarityFilter.ANY;query="";input.setValue("");
            categoryButton.setMessage(Component.literal("Category: "+category.label()));
            rarityButton.setMessage(Component.literal("Native rarity: "+rarity.label()));
        }).bounds(left+8,top+114,inner,20).build());
        int bw=(frameWidth-24)/2,y=top+frameHeight-24;
        addRenderableWidget(Button.builder(Component.literal("Apply"),b->{
            parent.marketFilter(category,rarity,query);minecraft.setScreen(parent);
        }).bounds(left+8,y,bw,20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose())
                .bounds(left+12+bw,y,bw,20).build());
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){
        g.fill(0,0,width,height,0x88050910);g.fill(left,top,left+frameWidth,top+frameHeight,0xff0b1524);
        g.drawString(font,font.plainSubstrByWidth("MARKET / SEARCH",Math.max(1,frameWidth-16)),left+8,top+7,0xffdceeff,false);
        if(tooSmall){
            g.drawString(font,font.plainSubstrByWidth("Lower GUI scale.",Math.max(1,frameWidth-16)),left+8,top+22,0xffffca85,false);
            return;
        }
        g.drawString(font,font.plainSubstrByWidth("Name, enchantment, grade:S, rarity:RARE, type:WEAPON",frameWidth-16),left+8,top+24,0xffa8bdd5,false);
        g.drawString(font,font.plainSubstrByWidth("Searches the current preview only.",frameWidth-16),left+8,top+137,0xffa8bdd5,false);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
