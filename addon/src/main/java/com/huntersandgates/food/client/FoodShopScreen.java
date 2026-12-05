package com.huntersandgates.food.client;

import com.huntersandgates.currency.client.CurrencyClientLabels;

import com.huntersandgates.food.FoodNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Compact actual-stock menu; safe at GUI scale 2 and small window sizes. */
public final class FoodShopScreen extends Screen {
    private FoodNetwork.Shop shop;
    private int page;
    private boolean waiting;
    public FoodShopScreen(FoodNetwork.Shop shop){super(Component.literal(shop.name()));this.shop=shop;}
    public void update(FoodNetwork.Shop next){shop=next;waiting=false;rebuildWidgets();}
    private int visible(){return Math.max(1,Math.min(7,(height-158)/30));}
    @Override protected void init(){
        int widthBox=Math.min(440,width-24),left=(width-widthBox)/2,top=48;
        int per=visible();page=Math.min(page,Math.max(0,(shop.rows().size()-1)/per));
        for(int i=0;i<per;i++){
            final int row=page*per+i;if(row>=shop.rows().size())break;
            var offer=shop.rows().get(row);
            Button buy=Button.builder(Component.literal(offer.stock()==0?"Sold out":"Buy · "+offer.price()),b->{
                waiting=true;children().stream().filter(Button.class::isInstance).map(Button.class::cast).forEach(button->button.active=false);
                PacketDistributor.sendToServer(new FoodNetwork.Buy(shop.token(),row));
            }).bounds(left+widthBox-104,top+30+i*30,96,22).build();
            buy.active=!waiting&&offer.stock()>0&&shop.wallet()>=offer.price();addRenderableWidget(buy);
        }
        int bottom=top+34+per*30;
        if(page>0)addRenderableWidget(Button.builder(Component.literal("Previous"),b->{page--;rebuildWidgets();}).bounds(left+8,bottom,84,20).build());
        if((page+1)*per<shop.rows().size())addRenderableWidget(Button.builder(Component.literal("Next"),b->{page++;rebuildWidgets();}).bounds(left+98,bottom,84,20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"),b->onClose()).bounds(left+widthBox-92,bottom,84,20).build());
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partial){
        // Screen.render invokes this once before native widgets. Drawing the panel before super.render
        // would run Minecraft's background blur over the wallet, stock, item icons and receipt a second time.
        super.renderBackground(g,mouseX,mouseY,partial);
        int box=Math.min(440,width-24),left=(width-box)/2,top=48,per=visible();
        g.fill(left,top-28,left+box,top+61+per*30,0xF21A232D);
        g.fill(left,top-28,left+box,top-25,0xFFDEAD60);
        g.drawString(font,font.plainSubstrByWidth(shop.name(),box-24),left+12,top-17,0xFFF4EBDD,false);
        g.drawString(font,"Wallet: "+shop.wallet()+CurrencyClientLabels.text(" Credits"),left+12,top+6,0xFFA7BCCA,false);
        g.drawString(font,"Fresh stock · one serving",left+12,top+18,0xFFADB6BC,false);
        for(int i=0;i<per;i++){
            int row=page*per+i;if(row>=shop.rows().size())break;
            var offer=shop.rows().get(row);int y=top+30+i*30;
            g.fill(left+7,y-2,left+box-7,y+25,0xFF26333F);
            var id=ResourceLocation.tryParse(offer.item());
            if(id!=null&&BuiltInRegistries.ITEM.containsKey(id))g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(id)),left+12,y+2);
            g.drawString(font,font.plainSubstrByWidth(offer.name(),Math.max(55,box-165)),left+35,y+1,0xFFF1F3F3,false);
            g.drawString(font,offer.stock()+" in stock",left+35,y+12,offer.stock()==0?0xFFDE8E83:0xFF9FC8B2,false);
        }
        if(!shop.notice().isBlank())g.drawWordWrap(font,Component.literal(shop.notice()),left+8,top+68+per*30,box-16,0xFFDEE3E8);
    }
    @Override public boolean isPauseScreen(){return false;}
}
