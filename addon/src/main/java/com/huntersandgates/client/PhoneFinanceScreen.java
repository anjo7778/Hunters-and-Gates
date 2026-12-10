package com.huntersandgates.client;

import com.huntersandgates.currency.client.CurrencyClientLabels;

import com.huntersandgates.phone.PhoneFinance;
import com.huntersandgates.phone.PhoneCurrency;
import com.huntersandgates.phone.PhoneNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** Native wallet's banking subpage, with an explicit amount/recipient review. */
final class PhoneFinanceScreen extends Screen {
    private final PhoneScreen parent;
    private PhoneFinance.View view;
    private boolean pending;
    private int page,scroll,left,top,frameWidth,frameHeight;
    private Button previous,next,up,down,action,back;
    private List<FormattedCharSequence> content=List.of();
    PhoneFinanceScreen(PhoneScreen parent,PhoneFinance.View view){super(Component.literal("Banking"));this.parent=parent;this.view=view;}
    @Override protected void init(){
        frameWidth=Math.max(1,Math.min(320,width-12));frameHeight=Math.max(1,Math.min(250,height-8));
        left=(width-frameWidth)/2;top=(height-frameHeight)/2;
        int w=Math.max(1,(frameWidth-28)/3),y=top+frameHeight-24;
        previous=addRenderableWidget(Button.builder(Component.literal("Previous"),b->{page--;scroll=0;update();}).bounds(left+8,y,w,20).build());
        next=addRenderableWidget(Button.builder(Component.literal("Next"),b->{page++;scroll=0;update();}).bounds(left+12+w,y,w,20).build());
        back=addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(left+16+2*w,y,w,20).build());
        up=addRenderableWidget(Button.builder(Component.literal("^"),b->move(-1)).bounds(left+frameWidth-24,top+44,16,16).build());
        down=addRenderableWidget(Button.builder(Component.literal("v"),b->move(1)).bounds(left+frameWidth-24,top+62,16,16).build());
        action=addRenderableWidget(Button.builder(Component.literal("Review"),b->review()).bounds(left+8,top+frameHeight-48,Math.max(1,frameWidth-16),20).build());
        update();
    }
    private int capacity(){return Math.max(1,(frameHeight-94)/10);}
    private void move(int by){
        scroll=Math.max(0,Math.min(scroll+by,Math.max(0,content.size()-capacity())));
        up.active=scroll>0;down.active=scroll+capacity()<content.size();
    }
    private void update(){
        page=Math.max(0,Math.min(page,view.rows().size()-1));
        previous.active=page>0&&!pending;next.active=page+1<view.rows().size()&&!pending;
        back.active=!pending;
        action.active=!pending&&view.token()!=null&&!view.rows().isEmpty();
        var lines=new ArrayList<FormattedCharSequence>();
        if(!view.rows().isEmpty()){
            var r=view.rows().get(page);
            add(lines,r.title());add(lines,r.detail());
            add(lines,"Maximum "+r.maximum()+(r.action()==PhoneFinance.Action.BUY_GOODS?" items":CurrencyClientLabels.text(" Credits")));
        }
        add(lines,pending?"Submitting to the native service...":view.message());
        if(view.available()){
            var external=view.external();
            add(lines,"Lightman's Currency · holdings preview");
            switch(external.status()){
                case NOT_INSTALLED->add(lines,"Optional currency mod not installed.");
                case UNSUPPORTED_VERSION->add(lines,"Unsupported optional currency version; values not read.");
                case UNAVAILABLE->add(lines,"External holdings unavailable; use the native currency UI.");
                case READ_ONLY->{
                    if(external.holdings().isEmpty()&&!external.partial())add(lines,"No holdings reported by the LC player money viewer.");
                    for(var value:external.holdings())add(lines,value.type()+": "+value.units()+" base units");
                    if(external.partial())add(lines,"Partial preview; review your LC wallet/ATM for the full balance.");
                }
            }
            add(lines,"Public payments use this world's saved currency. No automatic conversion or exchange rate is enabled.");
        }
        content=List.copyOf(lines);move(0);
    }
    private void add(List<FormattedCharSequence> lines,String text){lines.addAll(font.split(Component.literal(text),Math.max(1,frameWidth-36)));}
    private void review(){
        if(!action.active)return;
        var r=view.rows().get(page);int index=page;
        minecraft.setScreen(new PhoneTransactionScreen(this,r.title(),List.of(new PhoneTransactionScreen.Field(
                r.action()==PhoneFinance.Action.BUY_GOODS?"Quantity":CurrencyClientLabels.text("Credits amount"),1,r.maximum(),Math.min(r.maximum(),r.action()==PhoneFinance.Action.BUY_GOODS?1:100))),
                v->switch(r.action()){
                    case DEPOSIT->"Reserve "+v[0]+CurrencyClientLabels.text(" Credits. Savings are not spendable until withdrawn.");
                    case WITHDRAW->"Return "+v[0]+CurrencyClientLabels.text(" saved Credits to the native wallet.");
                    case TRANSFER->r.title()+": fund "+v[0]+CurrencyClientLabels.text(" Credits in their native payment escrow.");
                    case BUY_GOODS->r.title()+" ×"+v[0]+" for "+r.cost(v[0])+CurrencyClientLabels.text(" Credits. Actual stock and card rechecked.");
                },v->send(index,r.action(),v[0])));
    }
    private void send(int index,PhoneFinance.Action kind,long quantity){
        if(pending||view.token()==null)return;
        pending=true;update();
        PacketDistributor.sendToServer(new PhoneNetwork.FinanceRequest(view.token(),index,kind,quantity));
    }
    void receive(PhoneNetwork.FinanceReply reply){
        if(!pending||view.token()==null||!view.token().equals(reply.token()))return;
        pending=false;view=reply.finance();scroll=0;parent.financeUpdated(view,reply.bank());update();
    }
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy){
        if(sy!=0){move(sy>0?-1:1);return true;}return super.mouseScrolled(x,y,sx,sy);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){
        g.fill(0,0,width,height,0x88050910);g.fill(left,top,left+frameWidth,top+frameHeight,0xff0b1524);
        g.drawString(font,"BANK / PAYMENTS",left+8,top+6,0xffdceeff,false);
        if(view.available()){
            g.drawString(font,font.plainSubstrByWidth("Spendable: "+view.wallet()+CurrencyClientLabels.text(" Credits"),Math.max(1,frameWidth-16)),left+8,top+18,0xff91dbb8,false);
            g.drawString(font,font.plainSubstrByWidth(view.savingsAvailable()?"Savings: "+view.savings()+CurrencyClientLabels.text(" Credits"):"Savings data unavailable",Math.max(1,frameWidth-16)),left+8,top+29,0xffffca85,false);
        }
        int yy=top+44;
        for(int i=scroll;i<Math.min(content.size(),scroll+capacity());i++){
            g.drawString(font,content.get(i),left+8,yy,0xffd2deed,false);yy+=10;
        }
        if(!view.rows().isEmpty())g.drawString(font,(page+1)+"/"+view.rows().size(),left+8,top+frameHeight-60,0xffa8bdd5,false);
    }
    @Override public void onClose(){if(!pending)minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
