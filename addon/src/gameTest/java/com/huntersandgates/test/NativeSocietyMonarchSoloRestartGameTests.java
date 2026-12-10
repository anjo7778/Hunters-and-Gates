package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.*;
import com.huntersandgates.test.equipment.MonarchAuthorityRuntimeFixture;
import java.nio.file.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.entity.HunterEntity;

/** Explicit two-process crash/recovery diagnostic; absent from ordinary test discovery. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchSoloRestartGameTests {
    private static final Path PREPARED=Path.of("monarch-solo-recovery-prepared.json");
    private static final ArrayDeque<String> BODY_TRACE=new ArrayDeque<>();
    private static boolean watchingBody;
    @GameTestGenerator public static Collection<TestFunction> restart(){
        String phase=System.getProperty("huntersgates.monarchSoloRecoveryPhase","");
        if(phase.isEmpty())return List.of();
        if(!Set.of("prepare","verify").contains(phase))throw new IllegalArgumentException("Unknown recovery diagnostic phase");
        if(phase.equals("verify")&&!watchingBody){
            final UUID originalBody;
            try{originalBody=UUID.fromString(JsonParser.parseString(Files.readString(PREPARED)).getAsJsonObject().get("body").getAsString());}
            catch(java.io.IOException error){throw new IllegalStateException("Original restart metadata is required",error);}
            watchingBody=true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.NORMAL,false,
                    net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,event->{
                        if(event.getEntity().getUUID().equals(originalBody))traceBody("join",event.getEntity());
                    });
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.NORMAL,false,
                    net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent.class,event->{
                        if(event.getEntity().getUUID().equals(originalBody))traceBody("leave",event.getEntity());
                    });
        }
        return List.of(new TestFunction("monarch_solo_restart","huntersgates:monarch_solo_recovery_"+phase,
                "huntersgates:empty",700,0,true,phase.equals("prepare")?NativeSocietyMonarchSoloRestartGameTests::prepare:NativeSocietyMonarchSoloRestartGameTests::verify));
    }
    private static void traceBody(String phase,net.minecraft.world.entity.Entity body){
        if(BODY_TRACE.size()==12)BODY_TRACE.removeFirst();
        BODY_TRACE.addLast(phase+" time="+body.level().getGameTime()+" world="+body.level().dimension().location()
                +" reason="+body.getRemovalReason()+" alive="+body.isAlive()+" position="+body.position());
        if(phase.equals("leave")&&body.getRemovalReason()==net.minecraft.world.entity.Entity.RemovalReason.DISCARDED)
            com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_RESTART_ORIGINAL_DISCARD body={} stack={}",body.getUUID(),
                    StackWalker.getInstance().walk(frames->frames.limit(32).map(Object::toString).toList()));
    }
    private static void isolated(GameTestHelper helper){
        var server=helper.getLevel().getServer();
        String world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString().replace('\\','/');
        helper.assertTrue(server instanceof GameTestServer&&Boolean.getBoolean("huntersgates.fullPackRuntime")
                &&world.endsWith("/addon/build/gametest-world/world"),"Abrupt-exit diagnostic is restricted to the disposable native GameTest world");
    }
    private static void prepare(GameTestHelper helper){
        isolated(helper);var server=helper.getLevel().getServer();
        var fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId("adaptation").orElseThrow());
        var actor=fixture.hunter;var body=actor.getUUID();
        NativeSocietyMonarchFixtures.qualify(helper,actor,"evolution");
        PowerPolicyServer.update(server,PowerPolicyServer.revision(server),PowerPolicyServer.policy(server)
                .withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
        helper.getLevel().setBlock(actor.blockPosition().below(),Blocks.STONE.defaultBlockState(),3);
        MonarchAuthorityRuntimeFixture.attuned(helper,actor);fixture.target.discard();actor.setTarget(null);
        helper.onEachTick(()->{
        String message=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
        var realm=server.getLevel(MonarchSoloTrials.DIMENSION);
        var entered=realm==null?null:realm.getEntity(body);
        if(!(entered instanceof HunterEntity current)||!MonarchAuthorityTrials.observing(current)){
            helper.assertTrue(helper.getTick()<100&&actor.level()==helper.getLevel()
                    &&MonarchSoloTrialSavedData.get(server).state().active(com.huntersandgates.policy.PowerHolder.nativeHunter(
                        ((com.nexshey.huntersociety.data.SocietyHunterProfile)fixture.profile).hunterId)).isEmpty(),
                    "Native chamber warm-up keeps the original body at home without reserving or awarding a trial: "+message);
            return;
        }
        helper.assertTrue(realm!=null&&realm.getEntity(body) instanceof HunterEntity,"Original body enters before interruption: "+message);
        var moved=(HunterEntity)realm.getEntity(body);var holder=MonarchDisclosure.holder(moved);
        var visit=MonarchSoloTrialSavedData.get(server).state().active(holder).orElseThrow();
        helper.assertTrue(MonarchSoloTrials.active(moved)&&!MonarchAuthorityTrials.partialQualified(moved),"Only an unfinished original trial exists before the process exit");
        helper.assertTrue(MonarchDisclosure.choose(moved,true,true).isEmpty()
                &&MonarchDisclosure.displayed(server,holder,"evolution"),"An actual voluntary reveal is saved before the process exit");
        var metadata=new JsonObject();metadata.addProperty("source",System.getenv("GITHUB_SHA"));
        metadata.addProperty("holder",holder.key());metadata.addProperty("body",body.toString());metadata.addProperty("instance",visit.instance().toString());
        metadata.addProperty("native_power",NativePowerCodec.write(NativePowerStorage.state(moved).orElseThrow()).toString());
        metadata.addProperty("phase","prepare_actual_abrupt_exit");metadata.addProperty("expected_process_exit",64);
        try{
            server.saveEverything(false,true,true);
            Files.writeString(PREPARED,new GsonBuilder().setPrettyPrinting().create().toJson(metadata));
        }catch(java.io.IOException error){throw new IllegalStateException("Cannot retain actual pre-crash metadata",error);}
        // Deliberately bypass shutdown listeners only in this opt-in disposable diagnostic.
        // This phase is never reported as a passed GameTest or a graceful return.
        Runtime.getRuntime().halt(64);
        });
    }
    private static void verify(GameTestHelper helper){
        isolated(helper);var server=helper.getLevel().getServer();final JsonObject original;
        try{original=JsonParser.parseString(Files.readString(PREPARED)).getAsJsonObject();}
        catch(java.io.IOException error){throw new IllegalStateException("Original process metadata is required",error);}
        helper.assertTrue(original.get("source").getAsString().equals(System.getenv("GITHUB_SHA")),"Both actual processes use the same committed source");
        var holder=PowerHolder.parse(original.get("holder").getAsString());
        var body=UUID.fromString(original.get("body").getAsString());var instance=UUID.fromString(original.get("instance").getAsString());
        var data=MonarchSoloTrialSavedData.get(server);var visit=data.state().visits().get(instance);
        helper.assertTrue(visit!=null&&visit.body().equals(body)&&visit.holder().equals(holder),"The original durable reservation survives the process exit");
        var observer=TestHunters.awakened(helper);observer.observeNativePresences();
        observer.player.connection.teleport(visit.home().x()+2,visit.home().y(),visit.home().z(),0,0);
        observer.acknowledgeNativeTeleports();observer.player.setNoGravity(true);
        final net.minecraft.nbt.CompoundTag powerBefore;
        try{powerBefore=net.minecraft.nbt.TagParser.parseTag(original.get("native_power").getAsString());}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException error){throw new IllegalStateException("Invalid original native power snapshot",error);}
        boolean[] reentered={false};long[] returned={-1};UUID[] fresh={null};
        helper.onEachTick(()->{
            try{
                observer.acknowledgeNativeTeleports();observer.acknowledgeNativeKeepAlives();
                HunterEntity actor=null;for(var level:server.getAllLevels())if(level.getEntity(body) instanceof HunterEntity candidate){actor=candidate;break;}
                if(actor==null){if(helper.getTick()>600){
                    var profile=com.nexshey.huntersociety.data.HunterSocietySavedData.get(server.overworld()).getHunterProfile(holder.id());
                    helper.fail("Original saved NPC body did not recover"
                        +" visit="+data.state().visits().get(instance).status()+" nativeTime="+server.overworld().getGameTime()
                        +" observer="+observer.player.position()+" originalHome="+visit.home()
                        +" profile="+(profile==null?"missing":profile.status+":"+profile.presenceEntityId)+" bodyTrace="+BODY_TRACE);
                }return;}
                var current=data.state().visits().get(instance);
                if(current.status()!=MonarchSoloTrialState.Status.CLOSED)return;
                helper.assertTrue(!current.victory(),"An unfinished interrupted trial cannot become a victory on restart");
                if(!reentered[0]){
                    helper.assertTrue(actor.level()==server.overworld()&&actor.position().distanceToSqr(new net.minecraft.world.phys.Vec3(visit.home().x(),visit.home().y(),visit.home().z()))<.01,
                            "The original body physically returns to its recorded supported home");
                    var saved=com.nexshey.huntersociety.data.HunterSocietySavedData.get(server.overworld());var profile=saved.getHunterProfile(holder.id());
                    helper.assertTrue(profile!=null&&!NativeSocietyMonarchAccess.soloHeld(profile)
                            &&com.nexshey.huntersociety.presence.HunterPresenceManager.profileFor(saved,actor)==profile,
                            "The actual canonical profile releases its original presence reservation");
                    helper.assertTrue(!MonarchAuthorityTrials.observing(actor)&&!MonarchAuthorityTrials.partialQualified(actor)
                            &&NativePowerCodec.write(NativePowerStorage.state(actor).orElseThrow()).equals(powerBefore),
                            "Restart retains the original powers and resources without resuming or awarding the old trial");
                    helper.assertTrue(MonarchDisclosure.displayed(server,holder,"evolution"),
                            "The same original character's voluntary reveal survives an actual process restart");
                    if(returned[0]<0)returned[0]=helper.getTick();if(helper.getTick()-returned[0]<20)return;
                    if(!MonarchSoloTrials.prepareAvailableRoom(server))return;
                    String message=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
                    var realm=server.getLevel(MonarchSoloTrials.DIMENSION);var moved=(HunterEntity)realm.getEntity(body);
                    helper.assertTrue(moved!=null&&MonarchSoloTrials.active(moved),"The same recovered character can open a distinct real trial: "+message);
                    fresh[0]=MonarchSoloTrials.instance(moved);reentered[0]=true;returned[0]=helper.getTick();return;
                }
                if(helper.getTick()-returned[0]<5)return;
                helper.assertTrue(MonarchSoloTrials.active(actor)&&MonarchAuthorityTrials.observing(actor)&&!fresh[0].equals(instance),
                        "Old original dungeon bodies cannot contaminate the fresh personal trial after restart");
                MonarchAuthorityTrials.abandon(actor);server.saveEverything(false,true,true);
                var result=new JsonObject();result.addProperty("source",System.getenv("GITHUB_SHA"));result.addProperty("phase","verified_actual_process_restart");
                result.addProperty("holder",holder.key());result.addProperty("original_instance",instance.toString());result.addProperty("fresh_instance",fresh[0].toString());
                result.addProperty("original_body",body.toString());result.addProperty("award_granted",false);
                Files.writeString(Path.of("monarch-solo-recovery-verified.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
                observer.close();helper.succeed();
            }catch(Throwable failure){observer.close();throw failure instanceof RuntimeException r?r:new IllegalStateException(failure);}
        });
    }
}
