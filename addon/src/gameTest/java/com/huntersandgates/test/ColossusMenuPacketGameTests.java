package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.ColossusMenuNetwork.Request;
import com.huntersandgates.families.sans.ColossusMenuNetwork.State;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Actual registered payload dispatch and server output; graphical menu acceptance remains separate. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusMenuPacketGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_colossusmenupacketgametests_7f1a5997f7c9")
    public static void registeredPacketsEnforceOwnerSelectionSettingsAndSessionGuards(GameTestHelper h){
        var owner=new Menu(h);var other=new Menu(h,false);
        var initial=ColossusRenewal.Settings.DEFAULT.encode();
        var saved=new ColossusRenewal.Settings(false,false,30,ColossusRenewal.Priority.HIGH,ColossusRenewal.Beam.MANUAL).encode();
        var external=new ColossusRenewal.Settings(false,false,37,ColossusRenewal.Priority.HIGH,ColossusRenewal.Beam.MANUAL).encode();
        var acceptedSave=new Request[1];
        var otherSaved=other.f.player.serializeAttachments(other.f.player.registryAccess()).copy();
        double ownerMana=HunterMana.current(owner.f.player),otherMana=HunterMana.current(other.f.player);
        run(h,()->{owner.close();other.close();},
            step(0,()->{
                owner.open();
                h.assertTrue(!ColossusMenuNetwork.open(other.f.player)&&other.receive().isEmpty(),
                        "The second ordinary native class cannot open another holder's rare-job menu or acquire its unique job");
                h.assertTrue(owner.last.encoded().equals(initial)&&owner.last.roster().capacity()==2
                        &&owner.last.roster().selected()==0&&owner.last.roster().activeCount()==0
                        &&owner.last.roster().slots().get(1).phase().equals("Dormant")
                        &&owner.last.roster().slots().get(2).phase().equals("Locked"),
                        "Decoded server response reflects restored earned capacity, dormant selection and locked third slot");
                owner.silent(new Request(UUID.randomUUID(),1,"SAVE",initial,saved,-1,null));
                other.silent(new Request(owner.last.token(),1,"SAVE",initial,saved,-1,null));
                owner.request(1,"SELECT_2",true,"Selected Colossus 2.");
                h.assertTrue(owner.last.roster().selected()==1&&!owner.last.roster().slots().get(1).orders(),
                        "Earned dormant slot is selectable without becoming an active source");
                owner.request(2,"SELECT_1",false,"Request refused: RATE_LIMIT");
                h.assertTrue(owner.last.roster().selected()==1,"Rate-limited selection leaves actual selection unchanged");
            }),
            step(4,()->{
                owner.request(2,"SELECT_3",false,"That Colossus slot has not been unlocked.");
                h.assertTrue(owner.last.roster().selected()==1,"Locked selection does not move the server selection");
            }),
            step(4,()->owner.request(3,"SELECT_1",true,"Selected Colossus 1.")),
            step(4,()->{
                acceptedSave[0]=new Request(owner.last.token(),4,"SAVE",owner.last.encoded(),saved,-1,null);
                owner.request(acceptedSave[0],true,"Recovery preferences saved.");
                h.assertTrue(owner.last.encoded().equals(saved),"Accepted native handler persists every submitted recovery setting");
            }),
            step(4,()->{
                h.assertTrue(owner.command("huntercolossus reserve 37")==1,"Production owner command creates a real concurrent settings edit");
                owner.request(new Request(owner.last.token(),5,"SAVE",saved,initial,-1,null),false,
                        "Settings changed elsewhere. Review the refreshed values.");
                h.assertTrue(owner.last.encoded().equals(external),"Stale baseline cannot overwrite the concurrent native edit");
            }),
            step(4,()->{
                owner.request(new Request(owner.last.token(),6,"SAVE",external,"1:0:0:91:HIGH:MANUAL",-1,null),false,"Invalid recovery settings.");
                h.assertTrue(owner.last.encoded().equals(external),"Invalid draft leaves the real settings intact");
            }),
            step(4,()->{
                owner.request(acceptedSave[0],false,"Request refused: REPLAY");
                h.assertTrue(owner.last.encoded().equals(external),"Previously accepted save cannot be replayed");
            }),
            step(4,()->{
                UUID old=owner.last.token();owner.open();
                h.assertTrue(!owner.last.token().equals(old)&&owner.last.encoded().equals(external),
                        "Reopening rotates the real session token and reloads persisted settings");
                owner.silent(new Request(old,7,"SAVE",external,initial,-1,null));
                owner.request(1,"REFRESH",true,"Refreshed.");
                other.silent(new Request(owner.last.token(),1,"REFRESH",initial,initial,-1,null));
                h.assertTrue(owner.last.encoded().equals(external)&&java.util.Objects.equals(other.f.player.serializeAttachments(other.f.player.registryAccess()).get("huntersgates:sans_colossus_settings"),otherSaved.get("huntersgates:sans_colossus_settings")),
                        "Foreign and superseded tokens cannot edit either owner's settings");
                h.assertTrue(HunterMana.current(owner.f.player)==ownerMana&&HunterMana.current(other.f.player)==otherMana,
                        "Menu navigation and settings create no summon payment or mana grant");
            }));
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=180,batch="class_job_colossusmenupacketgametests_df89b332b991")
    public static void registeredOrdersRejectDormantAndReplacedSourcesWithoutRedirecting(GameTestHelper h){
        var owner=new Menu(h);var sources=new UUID[2];
        var receipts=new ArrayList<NativeCastCommits.Receipt>();
        var watch=NativeCastCommits.observe(owner.f.player,170,receipts::add).orElseThrow();
        int price=ColossusSkillRules.summonCost(HunterMana.maximum(owner.f.player));
        double before=HunterMana.current(owner.f.player);
        run(h,()->{watch.close();owner.close();},
            step(0,()->{
                owner.cast();
                h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()==price
                        &&HunterMana.current(owner.f.player)==before-price,"First real source pays the native exact summon price");
                sources[0]=owner.onlySource().getUUID();
            }),
            step(45,()->{
                owner.open();
                h.assertTrue(owner.last.roster().activeCount()==1&&owner.last.roster().slots().getFirst().orders(),
                        "Actual outbound roster confirms paid source completed assembly");
                owner.request(1,"SELECT_2",true,"Selected Colossus 2.");
            }),
            step(4,()->{
                owner.request(2,"HOLD",false,"Displayed Colossus source changed. Review the refreshed roster.");
                h.assertTrue(owner.last.roster().selected()==1&&owner.last.roster().slots().getFirst().phase().equals("follow"),
                        "Dormant-slot order never redirects to another live paid source");
            }),
            step(4,()->{
                owner.request(3,"SELECT_1",true,"Selected Colossus 1.");
                var original=owner.onlySource();
                h.assertTrue(owner.command("huntercolossus dismiss")==1&&original.isRemoved(),"Native command retires the viewed source");
                // Fixture-only cooldown reset isolates a new paid source identity; production keeps its normal cooldown.
                AbilityCooldowns.clear(owner.f.player,"huntersgates",ColossusSkillRules.ID);
                owner.f.player.setYRot(90);double mana=HunterMana.current(owner.f.player);owner.cast();
                sources[1]=owner.onlySource().getUUID();
                h.assertTrue(receipts.size()==2&&receipts.get(1).paidAmount()==price&&HunterMana.current(owner.f.player)==mana-price
                        &&!sources[0].equals(sources[1]),"Replacement is a distinct actual source with its own native debit");
            }),
            step(45,()->{
                owner.request(4,"HOLD",false,"Selected Colossus changed. Review the refreshed roster.");
                h.assertTrue(owner.last.roster().selected()==0&&owner.last.roster().slots().getFirst().orders()
                        &&owner.last.roster().slots().getFirst().phase().equals("follow"),
                        "Unchanged slot index cannot authorize an order against a replacement source UUID");
            }),
            step(4,()->{
                owner.request(new Request(owner.last.token(),5,"HOLD","","",0,sources[0]),false,"Displayed Colossus source changed. Review the refreshed roster.");
                h.assertTrue(owner.last.roster().slots().getFirst().phase().equals("follow"),"Delayed old-source packet cannot redirect after server refresh");
            }),
            step(4,()->{
                owner.request(6,"HOLD",true,"Order accepted: hold");
                h.assertTrue(owner.last.roster().slots().getFirst().phase().equals("hold"),"Refreshed source identity admits the real native order");
            }),
            step(4,()->{
                owner.request(6,"FOLLOW",false,"Request refused: REPLAY");
                h.assertTrue(owner.last.roster().slots().getFirst().phase().equals("hold"),"Replayed sequence cannot change the actual command");
            }),
            step(4,()->{
                owner.request(7,"DISMISS",true,"Order accepted: dismiss");
                h.assertTrue(owner.last.roster().activeCount()==0&&!owner.last.roster().slots().getFirst().orders(),
                        "Real packet dismissal retires the selected source and disables its orders");
            }),
            step(4,()->{
                owner.request(8,"HOLD",false,"Displayed Colossus source changed. Review the refreshed roster.");
                h.assertTrue(receipts.size()==2&&HunterMana.current(owner.f.player)<=before-2*price,
                        "Rejected orders and dismissal do not create payments or refund native mana");
            }));
    }

    private record Step(int ticks,Runnable action){}
    private static Step step(int ticks,Runnable action){return new Step(ticks,action);}
    private static void run(GameTestHelper h,Runnable cleanup,Step... steps){run(h,cleanup,steps,0);}
    private static void run(GameTestHelper h,Runnable cleanup,Step[] steps,int index){
        if(index==steps.length){cleanup.run();h.succeed();return;}
        Runnable execute=()->{
            try{steps[index].action().run();}
            catch(RuntimeException|Error failed){cleanup.run();throw failed;}
            run(h,cleanup,steps,index+1);
        };
        if(steps[index].ticks()==0)execute.run();else h.runAfterDelay(steps[index].ticks(),execute);
    }

    private static final class Menu implements AutoCloseable {
        final GameTestHelper h;
        final TestHunters f;
        State last;
        Menu(GameTestHelper h){this(h,true);}
        Menu(GameTestHelper h,boolean ownsJob){
            this.h=h;f=FormationGameTests.prepare(h,ownsJob?PowerMastery.TRANSCENDENT:PowerMastery.BEGINNER);
            f.state().Level=50;f.state().prevLevel=50;PowerProfiles.ensureAwakening(f.player);
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            // A restored previously earned certificate fixture, not proof of earning the combat challenge.
            f.player.setData(ColossusRecoveryStore.STATE,new ColossusRoster(2,List.of(
                    new ColossusRecovery(1),new ColossusRecovery(1),new ColossusRecovery(1))).encode());
            h.assertTrue(f.player.connection.hasChannel(Request.TYPE.id())&&f.player.connection.hasChannel(State.TYPE.id()),
                    "Official mock connection negotiates both registered production menu channels");
            h.assertTrue(receive().isEmpty(),"Fixture setup does not manufacture menu responses");
        }
        void cast(){HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(ColossusSkillRules.ID).name());}
        ColossusLeaseAnchor onlySource(){
            var sources=h.getLevel().getEntitiesOfClass(ColossusLeaseAnchor.class,f.player.getBoundingBox().inflate(48),e->e.ownedBy(f.player));
            h.assertTrue(sources.size()==1,"Expected exactly one actual paid Colossus source, got "+sources.size());return sources.getFirst();
        }
        int command(String input){
            try{return f.player.server.getCommands().getDispatcher().execute(input,f.player.createCommandSourceStack());}
            catch(CommandSyntaxException failed){throw new IllegalStateException(failed);}
        }
        void open(){
            h.assertTrue(receive().isEmpty(),"No unobserved menu response before opening");
            h.assertTrue(command("huntercolossus menu")==1,"Real registered owner command opens the menu");
            var states=receive();h.assertTrue(states.size()==1,"Command must send exactly one actual menu State");last=states.getFirst();
            h.assertTrue(last.open()&&last.success()&&last.sequence()==0,"Command response carries the server-issued initial session token");
        }
        void request(int sequence,String action,boolean success,String message){
            boolean targeted=ColossusMenuProtocol.requiresSource(ColossusMenuProtocol.Action.parse(action).orElseThrow());
            request(new Request(last.token(),sequence,action,"","",targeted?last.roster().selected():-1,targeted?last.viewedSource():null),success,message);
        }
        void request(Request request,boolean success,String message){
            dispatch(request);var states=receive();h.assertTrue(states.size()==1,"Registered "+request.action()+" handler must actually send one response");
            last=states.getFirst();
            h.assertTrue(last.token().equals(request.token())&&last.sequence()==request.sequence()&&!last.open()
                    &&last.success()==success&&last.message().equals(message),"Correlated server response for "+request.action()+": "+last);
            h.assertTrue(last.roster().equals(ColossusMenuNetwork.snapshot(f.player)),"Wire roster equals actual authoritative source/selection state");
        }
        void silent(Request request){dispatch(request);h.assertTrue(receive().isEmpty(),"Foreign or superseded token receives no server response");}
        void dispatch(Request request){
            h.assertTrue(receive().isEmpty(),"No unobserved response before request");
            var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess());
            try{
                // These Minecraft envelopes resolve NeoForge's registered codec, rather than calling Request.CODEC directly.
                ServerboundCustomPayloadPacket.STREAM_CODEC.encode(buffer,new ServerboundCustomPayloadPacket(request));
                var decoded=ServerboundCustomPayloadPacket.STREAM_CODEC.decode(buffer);
                h.assertTrue(!buffer.isReadable()&&decoded.payload() instanceof Request&&decoded.payload().equals(request),
                        "Actual registered request codec preserves the complete bounded packet");
                // Native ServerCommonPacketListenerImpl -> NetworkRegistry -> registered main-thread handler.
                decoded.handle(f.player.connection);
            }finally{buffer.release();}
        }
        List<State> receive(){
            var result=new ArrayList<State>();
            for(var packet:f.drainOutboundPackets()){
                if(!(packet instanceof ClientboundCustomPayloadPacket payload)||!payload.payload().type().equals(State.TYPE))continue;
                var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess());
                try{
                    ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.encode(buffer,payload);
                    var decoded=ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.decode(buffer);
                    h.assertTrue(!buffer.isReadable()&&decoded.payload() instanceof State&&decoded.payload().equals(payload.payload()),
                            "Actual registered state codec preserves every server-emitted field");
                    result.add((State)decoded.payload());
                }finally{buffer.release();}
            }
            return List.copyOf(result);
        }
        @Override public void close(){PowerCombat.clear(f.player);f.close();}
    }
}
