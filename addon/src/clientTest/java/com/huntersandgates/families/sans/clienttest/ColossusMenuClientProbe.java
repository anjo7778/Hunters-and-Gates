package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.ColossusMenuNetwork;
import com.huntersandgates.families.sans.ColossusRenewal;
import com.huntersandgates.families.sans.ColossusSkillRules;
import com.huntersandgates.families.sans.client.ColossusMenuScreen;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.huntersandgates.families.sans.ColossusMenuProtocol.Action;
import static com.huntersandgates.families.sans.ColossusMenuProtocol.requiresSource;
import static com.huntersandgates.families.sans.ColossusMenuProtocol.REQUEST_INTERVAL;

/** Actual command transport, mouse routing and packets in the disposable client-test world. */
public final class ColossusMenuClientProbe {
    private static final List<ColossusMenuNetwork.State> WIRE=new ArrayList<>();
    private static final Map<String,Field> FIELDS=new LinkedHashMap<>();
    private static volatile boolean observing;
    private record ServerTiming(UUID owner,long worldTick,long lastRequestTick) {}
    // Written only by the integrated server while observing (reset before a new probe).
    private static volatile ServerTiming serverTiming;
    private static final String PREFIX="probe_sans_gaster_colossus_menu_";
    private static final ColossusRenewal.Settings APPLIED=new ColossusRenewal.Settings(false,false,25,
            ColossusRenewal.Priority.NORMAL,ColossusRenewal.Beam.DISABLED);
    private static final ColossusRenewal.Settings SAVED=new ColossusRenewal.Settings(false,false,26,
            ColossusRenewal.Priority.NORMAL,ColossusRenewal.Beam.DISABLED);
    private final ColossusMenuClientFixture fixture=new ColossusMenuClientFixture();
    private final Map<String,Object> flags=new ConcurrentHashMap<>();
    private final List<Map<String,Object>> responses=new ArrayList<>();
    private final Map<UUID,Integer> sessions=new LinkedHashMap<>();
    private UUID foreignToken;
    private int commandOpens;

    /** Called by a test-only, non-canceling injection; no receiver or production state is replaced. */
    public static void observe(ColossusMenuNetwork.State state){
        if(observing){require(WIRE.size()<256,"Menu probe received unbounded replies");WIRE.add(state);}
    }
    /** Passive test-only observations: use the same server level clock as Gate.admit. */
    public static void observeServerTick(ServerPlayer player){
        if(!observing)return;
        long now=player.serverLevel().getGameTime();
        var previous=serverTiming;
        long last=previous!=null&&previous.owner().equals(player.getUUID())&&now>=previous.worldTick()
                ?previous.lastRequestTick():-1;
        serverTiming=new ServerTiming(player.getUUID(),now,last);
    }
    public static void observeServerRequest(ServerPlayer player){
        if(!observing||player.getServer()==null||!player.getServer().isSameThread())return;
        long now=player.serverLevel().getGameTime();
        serverTiming=new ServerTiming(player.getUUID(),now,now);
    }
    private static boolean readyForRequest(){
        if(!ready())return false;
        var timing=serverTiming;var player=Minecraft.getInstance().player;
        return timing!=null&&player!=null&&timing.owner().equals(player.getUUID())
                &&(timing.lastRequestTick()<0||timing.worldTick()-timing.lastRequestTick()>=REQUEST_INTERVAL);
    }
    public void beforeCast(Host host){
        host.action("arm passive Colossus menu packet observation",()->{WIRE.clear();serverTiming=null;observing=true;});
        host.serverAction("seed disposable earned Colossus menu fixture before real native input",fixture::beforeFirstCast);
    }
    public void plan(Host host){
        host.serverAwait("Colossus menu first native source assembled and independently paid",fixture::firstReady);
        host.awaitCapture("family_"+ColossusSkillRules.ID);
        open(host,"initial");
        host.action("Colossus menu command opened actual production screen",()->{
            var state=state();var slots=state.roster().slots();
            require(state.roster().capacity()==2&&state.roster().selected()==0&&state.roster().activeCount()==1
                    &&slots.get(0).orders()&&slots.get(0).healthBps()==8500&&slots.get(1).healthBps()==5500
                    &&slots.get(2).healthBps()==-1&&!slots.get(2).active(),"Command-opened screen lost earned independent roster state");
            require(baseline().equals(ColossusMenuClientFixture.INITIAL),"Actual menu settings did not synchronize");
            flags.put("command_open",true);
        });
        capture(host,"roster");
        page(host,"Orders");capture(host,"orders");
        page(host,"Attacks");capture(host,"attacks");
        page(host,"Recovery");capture(host,"recovery");

        click(host,"edit local repair draft","Auto repair: OFF");
        host.serverAction("Colossus menu unapplied draft leaves saved settings intact",p->fixture.expectSettings(p,ColossusMenuClientFixture.INITIAL));
        click(host,"revert local repair draft","Revert");
        host.action("Colossus menu Revert restores the local baseline",()->{
            require(draft().equals(baseline())&&!button("Apply").active&&!button("Revert").active,"Revert did not discard the local draft");
            flags.put("revert_local",true);
        });
        click(host,"edit recovery rebuild draft","Auto rebuild: ON");
        request(host,"apply","Apply",Action.SAVE,true,s->s.encoded().equals(APPLIED.encode()));
        host.serverAction("Colossus menu Apply saved the actual requested recovery settings",p->{fixture.expectSettings(p,APPLIED);flags.put("apply_packet",true);});

        request(host,"fresh_settings","Refresh",Action.REFRESH,true,s->true);
        click(host,"prepare stale settings draft","Auto rebuild: OFF");
        host.serverAction("concurrent Colossus recovery edit advances actual saved baseline",fixture::concurrentReserve);
        request(host,"stale_settings","Apply",Action.SAVE,false,s->s.message().startsWith("Settings changed elsewhere.")&&s.encoded().equals(SAVED.encode()));
        host.serverAction("stale Colossus menu Apply cannot overwrite concurrent settings",p->{fixture.expectSettings(p,SAVED);flags.put("stale_settings_rejected",true);});

        page(host,"Orders");
        request(host,"fresh_source","Refresh",Action.REFRESH,true,s->s.roster().selected()==0);
        host.serverAction("concurrent Colossus selection changes the current source",fixture::concurrentSelection);
        request(host,"stale_source","Hold",Action.HOLD,false,s->s.message().startsWith("Selected Colossus changed.")&&s.roster().selected()==1);
        host.serverAction("stale Colossus menu order preserves the original paid source",p->{fixture.expect(p,1,1,"follow","Dormant");flags.put("stale_source_rejected",true);});
        page(host,"Roster");
        request(host,"select_first","Colossus 1:",Action.SELECT_1,true,s->s.roster().selected()==0);
        request(host,"select_dormant","Colossus 2:",Action.SELECT_2,true,s->s.roster().selected()==1&&!s.roster().slots().get(1).active());
        host.serverAction("Colossus menu selects earned dormant slot through actual packet",p->{fixture.expect(p,1,1,"follow","Dormant");flags.put("dormant_packet_selected",true);});
        capture(host,"dormant");
        host.action("locked Colossus roster control is actually disabled",()->require(!button("Colossus 3:").active,"Locked slot is selectable in the screen"));
        raw(host,"locked_slot",Action.SELECT_3,false,false,s->s.message().contains("not been unlocked")&&s.roster().selected()==1);
        host.serverAction("locked Colossus packet cannot create or select a source",p->{fixture.expect(p,1,1,"follow","Dormant");flags.put("locked_packet_rejected",true);});
        open(host,"after locked packet");

        host.serverAction("explicit fixture cooldown reset then second full-price native Colossus cast",fixture::summonSecond);
        host.serverAwait("second independently paid Colossus finishes actual assembly",p->{var v=ColossusMenuNetwork.snapshot(p);return v.activeCount()==2&&v.slots().get(1).orders();});
        request(host,"second_ready","Refresh",Action.REFRESH,true,s->s.roster().selected()==1&&s.roster().activeCount()==2);
        host.action("Colossus menu observes a second paid source",()->flags.put("paid_second_source",true));
        page(host,"Orders");
        request(host,"selected_hold","Hold",Action.HOLD,true,s->s.roster().slots().get(1).phase().equals("hold"));
        host.serverAction("Colossus menu Hold reaches only the selected paid source",p->{fixture.expect(p,1,2,"follow","hold");flags.put("selected_hold_packet",true);});

        host.await("send actual Colossus packet with foreign menu token",()->{
            if(!readyForRequest())return false;
            foreignToken=UUID.randomUUID();require(!foreignToken.equals(state().token()),"Foreign token fixture collided");
            PacketDistributor.sendToServer(new ColossusMenuNetwork.Request(foreignToken,state().sequence()+1,Action.DISMISS.name(),"","",state().roster().selected(),state().viewedSource()));
            return true;
        });
        request(host,"foreign_barrier","Refresh",Action.REFRESH,true,s->s.roster().activeCount()==2&&s.roster().slots().get(1).phase().equals("hold"));
        host.serverAction("foreign token cannot dismiss the selected Colossus",p->fixture.expect(p,1,2,"follow","hold"));
        host.action("foreign Colossus packet is refused before a correlated valid reply",()->{
            require(WIRE.stream().noneMatch(s->s.token().equals(foreignToken)),"Foreign token received an owner-menu response");
            flags.put("foreign_token_rejected",true);
        });
        raw(host,"replay",Action.FOLLOW,true,false,s->s.message().startsWith("Request refused: REPLAY")&&s.roster().slots().get(1).phase().equals("hold"));
        host.serverAction("replayed Colossus order cannot change the selected body",p->{fixture.expect(p,1,2,"follow","hold");flags.put("replay_rejected",true);});
        request(host,"selected_dismiss","Dismiss Colossus",Action.DISMISS,true,s->s.roster().selected()==1&&s.roster().activeCount()==1&&!s.roster().slots().get(1).active());
        host.serverAction("Colossus menu dismissal retires only the selected paid source",p->{fixture.expect(p,1,1,"follow","Dormant");flags.put("selected_dismiss_packet",true);});
        host.await("Colossus menu dormant orders become disabled",()->ready()&&!button("Hold").active&&!button("Dismiss Colossus").active);
        raw(host,"no_redirect",Action.HOLD,false,false,s->s.message().startsWith("Displayed Colossus source changed.")&&s.roster().selected()==1&&s.roster().activeCount()==1);
        host.serverAction("Colossus menu refuses a dormant order without redirecting to a sibling",p->{fixture.expect(p,1,1,"follow","Dormant");flags.put("no_redirect",true);});
        open(host,"saved recovery reopen");page(host,"Recovery");
        host.serverAction("Colossus recovery remains saved after actual menu close and reopen",p->fixture.expectSettings(p,SAVED));
        host.action("reopened Colossus menu receives the saved settings through actual transport",()->{
            require(baseline().equals(SAVED)&&draft().equals(SAVED),"Reopened screen did not receive saved recovery settings");flags.put("saved_reopen",true);
        });
        capture(host,"reopened");
        click(host,"close actual Colossus menu","Close");
        host.await("actual Colossus menu closed",()->Minecraft.getInstance().screen==null);
        host.serverAction("Colossus menu fixture restored",fixture::finish);
        host.action("stop passive Colossus menu packet observation",()->{observing=false;WIRE.clear();});
    }
    private void open(Host host,String label){
        UUID[] previous={null};int[] start={0};
        host.action("send actual Colossus menu command: "+label,()->{
            var mc=Minecraft.getInstance();previous[0]=mc.screen instanceof ColossusMenuScreen?state().token():null;
            if(mc.screen instanceof ColossusMenuScreen)mc.screen.onClose();
            start[0]=WIRE.size();mc.player.connection.sendCommand("huntercolossus menu");
        });
        host.await("receive actual Colossus menu command response: "+label,()->{
            if(!(Minecraft.getInstance().screen instanceof ColossusMenuScreen))return false;
            var value=state();if(value.token().equals(previous[0])||!value.open()||value.sequence()!=0)return false;
            require(WIRE.subList(start[0],WIRE.size()).contains(value),"Screen was not opened by the real decoded packet handler");
            require(!sessions.containsKey(value.token()),"Command reused a menu session token");
            sessions.put(value.token(),++commandOpens);return true;
        });
    }
    private void page(Host host,String label){
        host.action("open actual Colossus menu "+label+" tab",()->{
            var tab=button(label);if(tab.active)clickWidget(tab);else require(field("page").toString().equals(label.toUpperCase(java.util.Locale.ROOT)),"Wrong disabled menu tab");
        });
        host.await("actual Colossus menu "+label+" tab ready",()->ready()&&field("page").toString().equals(label.toUpperCase(java.util.Locale.ROOT)));
    }
    private void click(Host host,String name,String label){
        // The normal screen tick may start an automatic refresh between queued
        // GUI steps. Check readiness and route the actual input in one client poll.
        host.await("Colossus mouse click: "+name,()->{
            if(!ready()||!button(label).active)return false;
            clickWidget(button(label));return true;
        });
    }
    private void request(Host host,String name,String label,Action action,boolean success,Predicate<ColossusMenuNetwork.State> expected){
        ColossusMenuNetwork.Request[] sent={null};int[] start={0};
        host.await("Colossus real screen request: "+name,()->{
            if(!readyForRequest()||!button(label).active)return false;
            var before=state();String base=action==Action.SAVE?baseline().encode():"",draft=action==Action.SAVE?draft().encode():"";
            start[0]=WIRE.size();clickWidget(button(label));int sequence=(Integer)field("pending");
            require(sequence>0,"Screen click did not create its normal pending packet");sent[0]=new ColossusMenuNetwork.Request(before.token(),sequence,action.name(),base,draft,requiresSource(action)?before.roster().selected():-1,requiresSource(action)?before.viewedSource():null);
            return true;
        });
        host.await("Colossus actual screen response: "+name,()->{
            var reply=reply(sent[0],start[0]);if(reply==null||(Integer)field("pending")!=0)return false;
            require(state().equals(reply),"Production screen ignored its correlated pending response");
            require(reply.success()==success&&expected.test(reply),"Unexpected server reply for "+name+": "+reply.message());
            receipt(name,sent[0],reply);return true;
        });
    }
    private void raw(Host host,String name,Action action,boolean replay,boolean success,Predicate<ColossusMenuNetwork.State> expected){
        ColossusMenuNetwork.Request[] sent={null};int[] start={0};
        host.await("send actual negative Colossus packet: "+name,()->{
            if(!readyForRequest())return false;
            var current=state();start[0]=WIRE.size();
            int sequence=replay?(Integer)responses.stream().filter(r->r.get("case").equals("foreign_barrier"))
                    .findFirst().orElseThrow().get("response_sequence"):current.sequence()+1;
            sent[0]=new ColossusMenuNetwork.Request(current.token(),sequence,action.name(),"","",requiresSource(action)?current.roster().selected():-1,requiresSource(action)?current.viewedSource():null);
            PacketDistributor.sendToServer(sent[0]);
            return true;
        });
        host.await("observe actual denied Colossus response: "+name,()->{
            var reply=reply(sent[0],start[0]);if(reply==null)return false;
            require(reply.success()==success&&expected.test(reply),"Negative packet boundary returned the wrong outcome: "+name+" / "+reply.message());
            receipt(name,sent[0],reply);return true;
        });
    }
    private static ColossusMenuNetwork.State reply(ColossusMenuNetwork.Request request,int start){
        return WIRE.subList(start,WIRE.size()).stream().filter(s->s.token().equals(request.token())&&s.sequence()==request.sequence()).findFirst().orElse(null);
    }
    private void receipt(String name,ColossusMenuNetwork.Request request,ColossusMenuNetwork.State reply){
        require(responses.stream().noneMatch(r->r.get("case").equals(name)),"Duplicate menu response observation");
        var entry=new LinkedHashMap<String,Object>();entry.put("case",name);entry.put("action",request.action());
        entry.put("request_sequence",request.sequence());entry.put("response_sequence",reply.sequence());
        entry.put("request_session",sessions.get(request.token()));entry.put("response_session",sessions.get(reply.token()));
        entry.put("success",reply.success());entry.put("message",reply.message());entry.put("selected",reply.roster().selected());
        entry.put("active",reply.roster().activeCount());entry.put("encoded",reply.encoded());responses.add(Map.copyOf(entry));
    }
    private void capture(Host host,String suffix){
        host.captureScreen(PREFIX+suffix,ColossusSkillRules.ID,ColossusMenuClientProbe::ready,()->details(suffix.equals("reopened")));
    }
    private Map<String,Object> details(boolean finalFrame){
        var screen=screen();var value=state();var widgets=widgets();
        require(widgets.size()<=24,"Unbounded menu widget tree");
        var result=new LinkedHashMap<String,Object>();result.put("page",field("page").toString());
        result.put("gui_width",screen.width);result.put("gui_height",screen.height);
        result.put("widgets",widgets.stream().map(w->Map.<String,Object>of("label",w.getMessage().getString(),"x",w.getX(),"y",w.getY(),
                "width",w.getWidth(),"height",w.getHeight(),"active",w.active,"visible",w.visible)).toList());
        result.put("capacity",value.roster().capacity());result.put("selected",value.roster().selected());result.put("active",value.roster().activeCount());
        result.put("slots",value.roster().slots().stream().map(s->Map.<String,Object>of("slot",s.slot(),"health_bps",s.healthBps(),"phase",s.phase(),"active",s.active(),"orders",s.orders())).toList());
        result.put("baseline",baseline().encode());result.put("draft",draft().encode());result.put("packet_sequence",value.sequence());
        result.put("packet_session",sessions.get(value.token()));
        if(finalFrame){
            var acceptance=new LinkedHashMap<String,Object>(flags);acceptance.putAll(fixture.paymentEvidence());
            acceptance.put("initial_settings",ColossusMenuClientFixture.INITIAL.encode());acceptance.put("saved_settings",SAVED.encode());
            acceptance.put("responses",List.copyOf(responses));acceptance.put("command_opens",commandOpens);
            acceptance.put("received_states",WIRE.stream().map(s->Map.<String,Object>of("session",sessions.get(s.token()),
                    "sequence",s.sequence(),"open",s.open(),"success",s.success(),"selected",s.roster().selected(),
                    "active",s.roster().activeCount(),"encoded",s.encoded(),"message",s.message())).toList());
            acceptance.put("foreign_reply_count",WIRE.stream().filter(s->s.token().equals(foreignToken)).count());result.put("acceptance",Map.copyOf(acceptance));
        }
        return Map.copyOf(result);
    }
    private static boolean ready(){
        return Minecraft.getInstance().screen instanceof ColossusMenuScreen&&(Integer)field("pending")==0
                &&!(Boolean)field("stale")&&(Integer)field("since")>=4;
    }
    private static ColossusMenuScreen screen(){
        require(Minecraft.getInstance().screen instanceof ColossusMenuScreen,"Production Colossus menu is absent");
        return (ColossusMenuScreen)Minecraft.getInstance().screen;
    }
    private static List<AbstractWidget> widgets(){return screen().children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).toList();}
    private static AbstractWidget button(String label){
        return widgets().stream().filter(w->w.visible&&(w.getMessage().getString().equals(label)
                ||label.endsWith(":")&&w.getMessage().getString().startsWith(label))).findFirst()
                .orElseThrow(()->new IllegalStateException("Missing production menu widget: "+label));
    }
    private static void clickWidget(AbstractWidget widget){
        var screen=screen();require(widget.active&&widget.visible&&widget.getX()>=0&&widget.getY()>=0
                &&widget.getRight()<=screen.width&&widget.getBottom()<=screen.height,"Menu widget is inactive or outside its real layout");
        double x=widget.getX()+widget.getWidth()/2.0,y=widget.getY()+widget.getHeight()/2.0;
        require(screen.mouseClicked(x,y,0),"Production menu refused the actual widget click");screen.mouseReleased(x,y,0);
    }
    private static ColossusMenuNetwork.State state(){return (ColossusMenuNetwork.State)field("state");}
    private static ColossusRenewal.Settings baseline(){return (ColossusRenewal.Settings)field("baseline");}
    private static ColossusRenewal.Settings draft(){return (ColossusRenewal.Settings)field("draft");}
    /** Read-only reflection keeps test observability out of the production client API. */
    private static Object field(String name){
        try{
            Field found=FIELDS.get(name);if(found==null){found=ColossusMenuScreen.class.getDeclaredField(name);found.setAccessible(true);FIELDS.put(name,found);}
            return found.get(screen());
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Cannot observe production Colossus menu field "+name,failure);}
    }
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
}
