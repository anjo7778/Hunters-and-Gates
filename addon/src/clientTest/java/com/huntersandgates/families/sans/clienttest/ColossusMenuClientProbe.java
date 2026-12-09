package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.ColossusMenuNetwork;
import com.huntersandgates.families.sans.ColossusSkillRules;
import com.huntersandgates.families.sans.SansSummonRetirement;
import com.huntersandgates.families.sans.client.SansControlScreen;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Actual stale client input and production-menu absence for the retired player
 * summon. The separate hostile Judgment boss still supplies real rig coverage. */
public final class ColossusMenuClientProbe {
    public static final String ID=ColossusSkillRules.ID,PREFIX="probe_"+ID+"_retired_";
    private static volatile ColossusMenuClientProbe active;
    private final ColossusMenuClientFixture fixture=new ColossusMenuClientFixture();
    private final JudgmentBossClientFixture hostile=new JudgmentBossClientFixture();
    private UUID owner,requestToken;
    private volatile long serverTick=-1,requestTick=-1,denialTick=-1;
    private volatile int requestCount,replyCount;
    private int noScreenFrames,capturedNoScreenFrames;
    private boolean observeNoScreen,worldCaptured;
    private final Map<String,Object> client=new LinkedHashMap<>();

    /** Non-canceling test-only injection at the decoded production handler. */
    public static void observe(ColossusMenuNetwork.State state){var p=active;if(p!=null)p.replyCount++;}
    public static void observeServerTick(ServerPlayer player){var p=active;if(p!=null&&player.getUUID().equals(p.owner))p.serverTick=player.serverLevel().getGameTime();}
    public static void observeServerRequest(ServerPlayer player,ColossusMenuNetwork.Request request){
        var p=active;if(p!=null&&player.getUUID().equals(p.owner)&&request.token().equals(p.requestToken)){
            require(request.sequence()==1&&request.action().equals("REFRESH"),"Retirement probe received a substituted request");
            p.requestCount++;p.requestTick=player.serverLevel().getGameTime();
        }
    }
    public void plan(Host host){
        host.serverAction("prepare explicit old Colossus save and reject native compatibility cast",p->{
            require(active==null,"Duplicate retirement fixture");active=this;owner=p.getUUID();fixture.prepare(p);
            host.check(SansSummonRetirement.retired(ID),"Only the removed player Colossus is tested as a retired compatibility identity");
        });
        host.action("observe actual synchronized command removal",()->{
            var mc=Minecraft.getInstance();require(mc.player!=null&&mc.screen==null,"Retirement input requires ordinary gameplay");
            require(mc.player.connection.getCommands().getRoot().getChild("huntercolossus")==null,"Retired command remains in the synchronized client tree");
            client.put("client_command_absent",true);observeNoScreen=true;
        });
        host.observeFrames(event->{if(observeNoScreen){require(Minecraft.getInstance().screen==null,"Retired management input opened a screen");if(requestCount>0)noScreenFrames++;}});
        host.action("send stale Colossus command and real registered menu packet",()->{
            var mc=Minecraft.getInstance();requestToken=UUID.randomUUID();
            mc.player.connection.sendCommand("huntercolossus menu");
            PacketDistributor.sendToServer(new ColossusMenuNetwork.Request(requestToken,1,"REFRESH","","",-1,null));
            client.put("stale_command_sent",true);client.put("request_token",requestToken.toString());
        });
        host.serverAwait("actual retired packet arrival preserves native resources and save owners",p->{
            if(requestCount==0||p.serverLevel().getGameTime()-requestTick<20)return false;
            require(requestCount==1,"Retirement request was duplicated");fixture.verify(p);denialTick=p.serverLevel().getGameTime();
            host.check(true,"Actual retired packet arrived and left native mana, cooldown, bodies, inventory and progression unchanged");return true;
        });
        host.await("retired input leaves ordinary world rendering without a menu",()->denialTick>=requestTick+20&&noScreenFrames>=3
                &&Minecraft.getInstance().screen==null&&replyCount==0);
        host.armFrameCapture(PREFIX+"world",ID,()->observeNoScreen&&denialTick>=requestTick+20&&noScreenFrames>=3&&Minecraft.getInstance().screen==null,()->{
            worldCaptured=true;capturedNoScreenFrames=noScreenFrames;return Map.of("role","retired_player_summon","owner_uuid",owner.toString(),"request_token",requestToken.toString(),
                    "native_request_observed",requestCount==1,"request_tick",requestTick,"observed_tick",denialTick,
                    "no_screen_frames",noScreenFrames,"wire_reply_count",replyCount,"active_player_summons",0);
        });
        host.awaitCapture(PREFIX+"world");
        host.action("send ordered valid owner menu after retired input",()->{
            require(worldCaptured&&Minecraft.getInstance().screen==null&&replyCount==0,"Retired input did not remain rejected before the ordered barrier");
            observeNoScreen=false;client.put("no_screen_frames",capturedNoScreenFrames);client.put("wire_reply_count",replyCount);
            Minecraft.getInstance().player.connection.sendCommand("huntersans menu");
        });
        host.await("subsequent real Sans owner packet opens the retained production controls",()->screen()!=null&&screen().page()==SansControlScreen.Page.LOADOUT
                &&screen().observedState().owner().equals(owner));
        host.action("verify retirement hides only the removed player identity",()->{
            var expected=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals("sans")&&!SansSummonRetirement.retired(a.id())).map(PowerCatalog.Ability::id).collect(java.util.stream.Collectors.toSet());
            var actual=screen().observedState().abilities().stream().map(a->a.id()).toList();
            require(actual.size()==expected.size()&&new HashSet<>(actual).equals(expected),"Production loadout omitted another root or retained the removed summon");
            require(widgetLabels().stream().noneMatch(label->label.toLowerCase(Locale.ROOT).contains("colossus")),"Retired management control remains visible");
            client.put("ordered_owner_menu_received",true);client.put("visible_root_ids",List.copyOf(actual));
            host.check(true,"Actual owner loadout preserves every other registered Sans root and hides only the retired summon");
        });
        host.captureScreen(PREFIX+"loadout",ID,()->screen()!=null&&screen().page()==SansControlScreen.Page.LOADOUT,()->screenDetails("LOADOUT"));
        host.action("navigate the retained refinement controls",()->click("Refinements"));
        host.await("actual refinement page remains available",()->screen()!=null&&screen().page()==SansControlScreen.Page.REFINEMENTS);
        host.action("verify original refinement controls survived retirement",()->{
            require(widgetLabels().stream().anyMatch(label->label.startsWith("Armor:"))
                    &&widgetLabels().stream().noneMatch(label->label.toLowerCase(Locale.ROOT).contains("colossus")),"Retirement removed legitimate refinement controls or left management available");
            host.check(true,"Original Armor and personal refinement controls remain in the real production screen");
        });
        host.captureScreen(PREFIX+"refinements",ID,()->screen()!=null&&screen().page()==SansControlScreen.Page.REFINEMENTS,()->screenDetails("REFINEMENTS"));
        host.action("close retained production controls after retirement proof",()->click("Close"));
        host.await("retained controls close to ordinary gameplay",()->Minecraft.getInstance().screen==null);
        host.serverAction("retired cast and menu attempts preserve exact original native state",fixture::finishDenial);
        hostile.plan(host);
    }
    private Map<String,Object> screenDetails(String page){
        var state=screen().observedState();return Map.of("production_page",page,"native_owner",state.owner().toString(),
                "registered_root_ids",state.abilities().stream().map(a->a.id()).toList(),"widget_labels",widgetLabels(),
                "ordered_owner_menu_received",true,"retired_ability",ID,"retired_menu_opened",false);
    }
    private static List<String> widgetLabels(){return screen().children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
            .filter(widget->widget.visible).map(widget->widget.getMessage().getString()).toList();}
    private static SansControlScreen screen(){return Minecraft.getInstance().screen instanceof SansControlScreen value?value:null;}
    private static void click(String label){
        var value=Objects.requireNonNull(screen());var button=value.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b->b.visible&&b.active&&b.getMessage().getString().equals(label)).findFirst().orElseThrow();
        double x=button.getX()+button.getWidth()/2.0,y=button.getY()+button.getHeight()/2.0;
        require(value.mouseClicked(x,y,0),"Production control rejected actual pointer input: "+label);value.mouseReleased(x,y,0);
    }
    public static void beforeSave(ServerPlayer p){require(active!=null,"Retirement proof was not executed before save");active.fixture.beforeSave(p);}
    public static void afterReconnect(ServerPlayer p){require(active!=null,"Retirement proof was not retained across save");active.fixture.afterReconnect(p);}
    public static Map<String,Object> evidence(){
        var value=active;if(value==null)return Map.of();var row=new LinkedHashMap<>(value.fixture.evidence());row.putAll(value.client);
        row.put("request_count",value.requestCount);row.put("wire_reply_count",value.replyCount);row.put("request_tick",value.requestTick);row.put("observed_tick",value.denialTick);
        row.put("hostile_boss",value.hostile.evidence());return Map.of(ID,Map.copyOf(row));
    }
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
}
