package com.huntersandgates.families.sans.client;

import com.huntersandgates.families.sans.ColossusMenuNetwork;
import com.huntersandgates.families.sans.ColossusRenewal;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.huntersandgates.families.sans.ColossusMenuProtocol.Action;
import static com.huntersandgates.families.sans.ColossusRenewal.Settings;

/** Owner status and explicit orders. Settings remain a local draft until Apply. */
public final class ColossusMenuScreen extends Screen {
    private enum Page { ROSTER, ORDERS, ATTACKS, RECOVERY }
    private ColossusMenuNetwork.State state;
    private Settings baseline,draft;
    private Page page=Page.ROSTER;
    private String status;
    private int left,top,panel,nextSequence,pending,waiting,since=40;
    private boolean stale,compact,automatic;
    private Action pendingAction;
    private final EnumMap<Action,Button> orders=new EnumMap<>(Action.class);
    private Button repair,rebuild,priority,beam,apply,revert,refresh;
    private ReserveSlider reserve;
    ColossusMenuScreen(ColossusMenuNetwork.State state,Settings settings){
        super(Component.literal("Gaster Colossus"));this.state=state;baseline=draft=settings;status=state.message();
    }
    @Override protected void init(){
        orders.clear();repair=rebuild=priority=beam=apply=revert=refresh=null;reserve=null;
        compact=width<268||height<178;
        if(compact){button("Close",width/2-40,Math.max(0,height-22),80,18,this::onClose);return;}
        panel=Math.min(390,width-12);left=(width-panel)/2;top=(height-174)/2;
        int x=left+8,w=panel-16,third=(w-8)/3,half=(w-4)/2,tabWidth=(w-12)/4;
        int i=0;
        for(Page tab:Page.values()){
            String name=tab.name().substring(0,1)+tab.name().substring(1).toLowerCase(java.util.Locale.ROOT);
            var b=button(name,x+i++*(tabWidth+4),top+54,tabWidth,18,()->{page=tab;clearWidgets();init();});
            b.active=page!=tab;
        }
        if(page==Page.ROSTER){
            action("",Action.SELECT_1,x,top+77,w);
            action("",Action.SELECT_2,x,top+98,w);
            action("",Action.SELECT_3,x,top+119,w);
        }else if(page==Page.ORDERS){
            action("Follow",Action.FOLLOW,x,top+77,third);
            action("Guard",Action.GUARD,x+third+4,top+77,third);
            action("Attack aimed",Action.ATTACK,x+2*(third+4),top+77,third);
            action("Hold",Action.HOLD,x,top+98,third);
            action("Ride",Action.RIDE,x+third+4,top+98,third);
            action("Land",Action.LAND,x+2*(third+4),top+98,third);
            action("Dismiss Colossus",Action.DISMISS,x,top+119,w);
        }else if(page==Page.ATTACKS){
            action("Claw",Action.CLAW,x,top+77,half);
            action("Bite",Action.BITE,x+half+4,top+77,half);
            action("Tail sweep",Action.TAIL_SWEEP,x,top+98,half);
            action("Ground slam",Action.GROUND_SLAM,x+half+4,top+98,half);
            action("Gaster beam (4% mana)",Action.GASTER_BEAM,x,top+119,w);
        }else{
            repair=button("",x,top+77,half,18,()->change(new Settings(!draft.repair(),draft.rebuild(),draft.reserve(),draft.priority(),draft.beam())));
            rebuild=button("",x+half+4,top+77,half,18,()->change(new Settings(draft.repair(),!draft.rebuild(),draft.reserve(),draft.priority(),draft.beam())));
            priority=button("",x,top+98,half,18,()->{var a=ColossusRenewal.Priority.values();
                change(new Settings(draft.repair(),draft.rebuild(),draft.reserve(),a[(draft.priority().ordinal()+1)%a.length],draft.beam()));});
            beam=button("",x+half+4,top+98,half,18,()->{var a=ColossusRenewal.Beam.values();
                change(new Settings(draft.repair(),draft.rebuild(),draft.reserve(),draft.priority(),a[(draft.beam().ordinal()+1)%a.length]));});
            reserve=addRenderableWidget(new ReserveSlider(x,top+119,third*2+4,18));
            apply=button("Apply",x+2*(third+4),top+119,third,18,()->request(Action.SAVE,false));
        }
        refresh=button("Refresh",x,top+150,third,18,()->request(Action.REFRESH,false));
        revert=button("Revert",x+third+4,top+150,third,18,()->{draft=baseline;status="Unsaved changes reverted.";if(reserve!=null)reserve.sync();update();});
        button("Close",x+2*(third+4),top+150,third,18,this::onClose);
        update();
    }
    private Button button(String label,int x,int y,int w,int h,Runnable action){
        return addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,w,h).build());
    }
    private void action(String label,Action action,int x,int y,int w){
        orders.put(action,button(label,x,y,w,18,()->request(action,false)));
    }
    private void change(Settings next){if(!stale&&pending==0){draft=next;status="Unsaved shared recovery changes.";update();}}
    private boolean available(){return !stale&&pending==0&&since>=4;}
    private void update(){
        if(compact)return;boolean available=available();
        var roster=state.roster();
        var selected=roster.selected()<0?null:roster.slots().get(roster.selected());
        orders.forEach((action,b)->{
            int slot=action.selection();
            if(slot>=0){
                var view=roster.slots().get(slot);
                String health=view.healthBps()<0?"":(" / "+Math.round(view.healthBps()/100.0)+"% HP");
                b.setMessage(Component.literal((roster.selected()==slot?"Selected ":"Colossus ")+(slot+1)+": "+view.phase()+health));
                b.active=available&&slot<roster.capacity()&&slot!=roster.selected();
            }else b.active=available&&selected!=null&&(action==Action.DISMISS?selected.active():selected.orders())
                    &&(action!=Action.GASTER_BEAM||baseline.permitsBeam(true));
        });
        if(refresh!=null)refresh.active=available;
        if(revert!=null)revert.active=available&&!draft.equals(baseline);
        if(repair!=null){
            repair.setMessage(Component.literal("Auto repair: "+(draft.repair()?"ON":"OFF")));
            rebuild.setMessage(Component.literal("Auto rebuild: "+(draft.rebuild()?"ON":"OFF")));
            priority.setMessage(Component.literal("Repair: "+draft.priority().name()));
            beam.setMessage(Component.literal("Beam: "+draft.beam().name()));
            for(var b:List.of(repair,rebuild,priority,beam))b.active=available;
            reserve.active=available;apply.active=available&&!draft.equals(baseline);
        }
    }
    private void request(Action action,boolean automatic){
        if(!available()||minecraft==null||minecraft.getConnection()==null
                ||!minecraft.getConnection().hasChannel(ColossusMenuNetwork.Request.TYPE.id()))return;
        pending=++nextSequence;pendingAction=action;this.automatic=automatic;waiting=0;since=0;
        if(!automatic)status=action==Action.SAVE?"Saving...":"Sending order...";
        update();
        try{
            PacketDistributor.sendToServer(new ColossusMenuNetwork.Request(state.token(),pending,action.name(),
                    action==Action.SAVE?baseline.encode():"",action==Action.SAVE?draft.encode():"",
                    com.huntersandgates.families.sans.ColossusMenuProtocol.requiresSource(action)?state.roster().selected():-1,
                    com.huntersandgates.families.sans.ColossusMenuProtocol.requiresSource(action)?state.viewedSource():null));
        }catch(RuntimeException disconnected){
            pending=0;stale=true;status="Connection unavailable. Reopen menu.";update();
        }
    }
    public void receive(ColossusMenuNetwork.State next){
        if(pending==0||next.sequence()!=pending||!state.token().equals(next.token()))return;
        pending=0;state=next;
        var saved=Settings.decode(next.encoded());
        if(saved.isEmpty()){
            stale=true;status=next.message();update();return;
        }
        boolean changed=!saved.get().equals(baseline);
        if(changed||pendingAction==Action.SAVE){
            baseline=draft=saved.get();if(reserve!=null)reserve.sync();
        }
        if(!automatic||!next.success()||changed)status=next.message();
        if(changed&&pendingAction==Action.REFRESH)status="Server settings changed. Draft refreshed.";
        update();
    }
    @Override public void tick(){
        since=Math.min(6000,since+1);
        if(pending!=0&&++waiting>120){
            pending=0;stale=true;status="Request unconfirmed. Reopen; no automatic retry.";
        }
        update();
        if(!stale&&pending==0&&since>=40&&!compact)request(Action.REFRESH,true);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partial){}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        g.fill(0,0,width,height,0xDD070B12);
        if(compact){
            g.drawCenteredString(font,"GASTER COLOSSUS",width/2,Math.max(4,height/3-12),0xFFF2F5FF);
            g.drawCenteredString(font,"Reduce GUI scale to use controls.",width/2,Math.max(14,height/3+4),0xFFBBC9DC);
            super.render(g,mouseX,mouseY,partial);return;
        }
        g.fill(left,top,left+panel,top+174,0xFF101824);
        g.renderOutline(left,top,panel,174,0xFF455D72);
        g.fill(left+1,top+1,left+panel-1,top+3,0xFFE24E60);
        var roster=state.roster();
        var selected=roster.selected()<0?null:roster.slots().get(roster.selected());
        g.drawString(font,"SANS / COLOSSI "+roster.activeCount()+" / "+roster.capacity(),left+8,top+7,0xFFF2F5FF,false);
        String phase=selected==null?"Locked: level 50 / Advanced":"Colossus "+(roster.selected()+1)+": "+selected.phase();
        if(page==Page.RECOVERY)phase="Recovery preferences apply to every Colossus.";
        g.drawString(font,font.plainSubstrByWidth(phase,panel-16),left+8,top+19,0xFFB9C7DB,false);
        int half=(panel-20)/2;
        bar(g,left+8,top+32,half,selected==null?"Health":"Slot "+(roster.selected()+1)+" health",selected==null?-1:selected.healthBps(),0xFFDB5665);
        bar(g,left+12+half,top+32,half,"Native mana",state.manaBps(),0xFF52A9D9);
        g.drawString(font,font.plainSubstrByWidth(status==null?"":status,panel-16),left+8,top+140,0xFFC9D5E5,false);
        super.render(g,mouseX,mouseY,partial);
    }
    private void bar(GuiGraphics g,int x,int y,int w,String label,int raw,int color){
        String percent=raw<0?"--":Math.round(raw/100.0)+"%";
        g.drawString(font,label+" "+percent,x,y,0xFFE3EBF8,false);
        g.fill(x,y+12,x+w,y+16,0xFF283546);
        int amount=Math.max(0,Math.min(10000,raw));g.fill(x,y+12,x+(int)((long)w*amount/10000),y+16,color);
    }
    private final class ReserveSlider extends AbstractSliderButton {
        ReserveSlider(int x,int y,int w,int h){super(x,y,w,h,Component.empty(),draft.reserve()/90.0);updateMessage();}
        void sync(){value=draft.reserve()/90.0;updateMessage();}
        @Override protected void updateMessage(){setMessage(Component.literal("Mana reserve: "+Math.round(value*90)+"%"));}
        @Override protected void applyValue(){change(new Settings(draft.repair(),draft.rebuild(),(int)Math.round(value*90),draft.priority(),draft.beam()));}
    }
}
