package com.huntersandgates.client;

import com.huntersandgates.phone.PhoneChat;
import com.huntersandgates.phone.PhoneNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** Two-way structured NPC messages, distinct from public news and service notices. */
final class PhoneChatScreen extends Screen {
    private final PhoneScreen parent;
    private PhoneChat.View view;
    private boolean pending,history;
    private int page,scroll,left,top,frameWidth,frameHeight;
    private PhoneChat.Topic topic=PhoneChat.Topic.GREETING;
    private Button previous,next,up,down,mode,topicButton,send,back;
    private List<FormattedCharSequence> lines=List.of();
    PhoneChatScreen(PhoneScreen parent,PhoneChat.View view){super(Component.literal("Hunter messages"));this.parent=parent;this.view=view;}
    @Override protected void init(){
        frameWidth=Math.max(1,Math.min(320,width-12));frameHeight=Math.max(1,Math.min(260,height-8));
        left=(width-frameWidth)/2;top=(height-frameHeight)/2;
        mode=addRenderableWidget(Button.builder(Component.literal("Contacts"),b->{history=!history;page=scroll=0;update();})
                .bounds(left+8,top+19,Math.max(1,frameWidth-16),20).build());
        int bw=Math.max(1,(frameWidth-24)/2),y=top+frameHeight-48;
        topicButton=addRenderableWidget(Button.builder(Component.literal(topic.label()),b->{
            do{topic=PhoneChat.Topic.values()[(topic.ordinal()+1)%PhoneChat.Topic.values().length];}while(!topic.outgoing());update();
        }).bounds(left+8,y,bw,20).build());
        send=addRenderableWidget(Button.builder(Component.literal("Send"),b->send()).bounds(left+12+bw,y,bw,20).build());
        int w=Math.max(1,(frameWidth-28)/3);y=top+frameHeight-24;
        previous=addRenderableWidget(Button.builder(Component.literal("Previous"),b->{page--;scroll=0;update();}).bounds(left+8,y,w,20).build());
        next=addRenderableWidget(Button.builder(Component.literal("Next"),b->{page++;scroll=0;update();}).bounds(left+12+w,y,w,20).build());
        back=addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(left+16+2*w,y,w,20).build());
        up=addRenderableWidget(Button.builder(Component.literal("^"),b->move(-1)).bounds(left+frameWidth-24,top+45,16,16).build());
        down=addRenderableWidget(Button.builder(Component.literal("v"),b->move(1)).bounds(left+frameWidth-24,top+63,16,16).build());
        update();
    }
    private int count(){return history?view.messages().size():view.contacts().size();}
    private int capacity(){return Math.max(1,(frameHeight-110)/10);}
    private void move(int amount){
        scroll=Math.max(0,Math.min(scroll+amount,Math.max(0,lines.size()-capacity())));
        up.active=scroll>0;down.active=scroll+capacity()<lines.size();
    }
    private void add(List<FormattedCharSequence> out,String text){out.addAll(font.split(Component.literal(text),Math.max(1,frameWidth-36)));}
    private void update(){
        page=Math.max(0,Math.min(page,count()-1));
        mode.setMessage(Component.literal(history?"History · switch to contacts":"Contacts · switch to history"));
        mode.active=!pending;previous.active=!pending&&page>0;next.active=!pending&&page+1<count();back.active=!pending;
        topicButton.visible=send.visible=!history;topicButton.active=!pending&&count()>0;
        topicButton.setMessage(Component.literal(topic.label()));send.active=!history&&!pending&&count()>0&&view.token()!=null;
        var out=new ArrayList<FormattedCharSequence>();
        if(count()>0){
            if(history){
                var r=view.messages().get(page);add(out,r.name()+" · "+r.status());
                add(out,r.topic().outgoing()?"You: "+r.topic().label():"Incoming · "+r.topic().label());
                add(out,r.status()==PhoneChat.Status.PENDING
                        ?(r.topic()==PhoneChat.Topic.APPOINTMENT?"Waiting for the Hunter to be nearby and available.":"Waiting for an available Hunter.")
                        :r.reply());
            }else{
                var r=view.contacts().get(page);add(out,r.name());add(out,r.connection());add(out,"Selected message: "+topic.label());
            }
        }else add(out,history?"No messages yet.":"Talk to a disclosed active Hunter in person to establish a contact.");
        add(out,pending?"Sending...":view.notice());lines=List.copyOf(out);move(0);
    }
    private void send(){
        if(!send.active||view.token()==null)return;
        pending=true;update();PacketDistributor.sendToServer(new PhoneNetwork.ChatRequest(view.token(),page,topic));
    }
    void receive(PhoneNetwork.ChatReply reply){
        if(!pending||view.token()==null||!view.token().equals(reply.token()))return;
        pending=false;view=reply.chat();parent.chatUpdated(view);history=true;page=scroll=0;update();
    }
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy){
        if(sy!=0){move(sy>0?-1:1);return true;}return super.mouseScrolled(x,y,sx,sy);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){
        g.fill(0,0,width,height,0x88050910);g.fill(left,top,left+frameWidth,top+frameHeight,0xff0b1524);
        g.drawString(font,"H&G / HUNTER MESSAGES",left+8,top+6,0xffdceeff,false);
        int yy=top+44;
        for(int i=scroll;i<Math.min(lines.size(),scroll+capacity());i++){
            g.drawString(font,lines.get(i),left+8,yy,0xffd2deed,false);yy+=10;
        }
        if(count()>0)g.drawString(font,(page+1)+"/"+count(),left+8,top+frameHeight-60,0xffa8bdd5,false);
    }
    @Override public void onClose(){if(!pending)minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
