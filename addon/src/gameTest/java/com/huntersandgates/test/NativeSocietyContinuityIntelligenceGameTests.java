package com.huntersandgates.test;

import com.huntersandgates.monster.*;
import com.huntersandgates.monster.intelligence.*;
import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence;
import com.huntersandgates.monster.intelligence.model.*;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

/** Exact native escape admission, durable authority and report continuity; no replacement combat simulation. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyContinuityIntelligenceGameTests {
    private NativeSocietyContinuityIntelligenceGameTests(){}
    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch="monster_continuity_intelligence_native",timeoutTicks=80)
    public static void escapedWitnessKeepsIdentityAcrossRealAdoptionFileReloadAndStaleJoin(GameTestHelper helper)throws Exception{
        var level=helper.getLevel();var server=level.getServer();long tick=server.overworld().getGameTime(),day=tick/24_000L;
        var cacheField=MonsterSocietyServer.class.getDeclaredField("ACTIVE");cacheField.setAccessible(true);
        var cache=(Map<MinecraftServer,MonsterSocietySavedData>)cacheField.get(null);boolean cached=cache.containsKey(server);var previous=cache.get(server);
        var owner=new MonsterSocietySavedData(new MonsterSocietyState(server.overworld().getSeed(),day));cache.put(server,owner);
        var cognition=MonsterIntelligenceRuntime.data(level);var oldSettings=cognition.settings();boolean oldEnabled=cognition.enabled();
        var config=IntelligenceSettings.defaults();cognition.settings(config);cognition.enabled(true);
        var source=EntityType.HUSK.create(level);helper.assertTrue(source!=null,"Native source type is registered");
        Entity replay=null;var file=Files.createTempFile("huntersgates-intelligence-continuity-",".nbt");
        UUID id=source.getUUID(),incident=UUID.randomUUID(),opponent=UUID.randomUUID(),event=UUID.randomUUID();
        try{
            BlockPos origin=helper.absolutePos(new BlockPos(3,2,3));source.setNoAi(true);source.setNoGravity(true);source.setPos(Vec3.atBottomCenterOf(origin));
            helper.assertTrue(level.addFreshEntity(source)&&level.getEntity(id)==source,"The exact native source is live and owned by this loaded level");
            source.getPersistentData().putUUID("hs_gate_break_id",incident);
            source.getPersistentData().putInt("hs_gate_break_rank",2);
            source.getPersistentData().putInt("hs_gate_break_origin_x",origin.getX());source.getPersistentData().putInt("hs_gate_break_origin_y",origin.getY());
            source.getPersistentData().putInt("hs_gate_break_origin_z",origin.getZ());
            MonsterSocietyServer.observeEscape(level,source,incident,2,"Observed continuity fixture",origin);
            var mind=MonsterIntelligenceRuntime.mind(source).orElseThrow();
            helper.assertTrue(cognition.observe(id,new Observation(event,opponent,id,"fixture:witnessed",Observation.Sense.VISUAL,Observation.Outcome.SEEN,
                    tick,new Observation.Point(origin.getX(),origin.getY(),origin.getZ()+2),.9),tick),"This actual individual begins with one persisted witness fact");
            var home=MonsterSocietyState.Region.atBlock(origin.getX(),origin.getZ());
            helper.assertTrue(!adopt(level,source,incident,day+1)&&!source.isRemoved()&&owner.state().summary().population()==0,
                    "Knowledge cannot skip the existing establishment delay or create an offscreen population");
            float full=source.getHealth();source.setHealth(full-1);float wound=source.getHealth();
            helper.assertTrue(!adopt(level,source,incident,day+2)&&source.getHealth()==wound&&!source.isRemoved(),
                    "The existing native handoff refuses a wounded source without healing or replacing it");
            // Restore this fixture's initial condition explicitly; production adoption never heals it.
            source.setHealth(full);var stale=new CompoundTag();helper.assertTrue(source.save(stale),"The original native body has a real serializable entity snapshot");
            helper.assertTrue(adopt(level,source,incident,day+2)&&source.isRemoved()&&owner.state().summary().population()==1,
                    "The guarded native handoff tombstones one source and admits exactly one existing census member");
            long deliveredTick=(day+2)*24_000L+tick%24_000L;
            var knowledge=owner.state().groupKnowledge(home,deliveredTick).getFirst();
            helper.assertTrue(knowledge.eventId().equals(event)&&knowledge.sourceId().equals(id)&&knowledge.origin()==ColonyIntelligence.Origin.ESCAPE_DEBRIEF
                    &&knowledge.observedTick()==tick&&cognition.find(id).orElseThrow()==mind&&mind.learnedExposures()==1,
                    "A colony report preserves original provenance while the survivor retains its own unduplicated mind");
            var envelope=new CompoundTag();envelope.put("society",owner.save(new CompoundTag(),level.registryAccess()));
            envelope.put("cognition",cognition.save(new CompoundTag(),level.registryAccess()));envelope.put("body",stale);
            try(var out=Files.newOutputStream(file)){NbtIo.writeCompressed(envelope,out);}
            CompoundTag loaded;try(var in=Files.newInputStream(file)){loaded=NbtIo.readCompressed(in,NbtAccounter.unlimitedHeap());}
            var restored=MonsterSocietySavedData.load(loaded.getCompound("society"),level.registryAccess());cache.put(server,restored);
            var restoredMind=MonsterIntelligenceSavedData.load(loaded.getCompound("cognition"),level.registryAccess());
            helper.assertTrue(restored.healthy(server.overworld().getSeed())&&restoredMind.healthy(server.overworld().getSeed())
                    &&restored.state().groupKnowledge(home,deliveredTick).getFirst().sourceId().equals(id)
                    &&restoredMind.find(id).orElseThrow().knowledge(opponent,"fixture:witnessed",tick,config).orElseThrow().exposures()==1,
                    "Native compressed file reload preserves the same transfer receipt, report and original individual knowledge");
            replay=EntityType.loadEntityRecursive(loaded.getCompound("body"),level,entity->entity);
            helper.assertTrue(replay!=null&&replay.getUUID().equals(id)&&!level.addFreshEntity(replay)&&level.getEntity(id)==null
                    &&restored.state().summary().population()==1,"The real join event rejects the old saved body before it becomes a second combat or reward owner");
        }finally{
            source.discard();if(replay!=null)replay.discard();cognition.retire(id);cognition.settings(oldSettings);cognition.enabled(oldEnabled);
            if(cached)cache.put(server,previous);else cache.remove(server);Files.deleteIfExists(file);
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch="monster_continuity_intelligence_native",timeoutTicks=80)
    public static void projectedGuardIdentityRejectsCopiedBodyAndFalseRetirement(GameTestHelper helper)throws Exception{
        var level=helper.getLevel();var server=level.getServer();long tick=server.overworld().getGameTime(),day=tick/24_000L;
        var stateField=MonsterSocietyServer.class.getDeclaredField("ACTIVE");stateField.setAccessible(true);
        var states=(Map<MinecraftServer,MonsterSocietySavedData>)stateField.get(null);boolean hadState=states.containsKey(server);var previousState=states.get(server);
        var activeField=MonsterGuardRuntime.class.getDeclaredField("ACTIVE");activeField.setAccessible(true);
        var active=(Map<MinecraftServer,Object>)activeField.get(null);boolean hadActive=active.containsKey(server);var previousActive=active.get(server);
        var mindsField=MonsterIntelligenceRuntime.class.getDeclaredField("SAVES");mindsField.setAccessible(true);
        var minds=(Map<MinecraftServer,MonsterIntelligenceSavedData>)mindsField.get(null);boolean hadMind=minds.containsKey(server);var previousMind=minds.get(server);
        var owner=new MonsterSocietySavedData(new MonsterSocietyState(server.overworld().getSeed(),day));states.put(server,owner);
        active.put(server,new LinkedHashMap<>());var cognition=new MonsterIntelligenceSavedData(server.overworld().getSeed());minds.put(server,cognition);
        BlockPos position=helper.absolutePos(new BlockPos(3,2,3)),origin=position.offset(-6,0,0);
        var home=MonsterSocietyState.Region.atBlock(position.getX(),position.getZ());owner.state().found(home,MonsterSocietyState.Species.GOBLIN,day);
        var blocks=new LinkedHashMap<BlockPos,BlockState>();var bodies=new ArrayList<MonsterGuardEntity>();
        try(var observer=TestHunters.unawakened(helper)){
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int dy=-1;dy<=2;dy++){
                var p=position.offset(dx,dy,dz);blocks.put(p,level.getBlockState(p));
                level.setBlock(p,dy==-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            }
            var first=project(observer.player,owner,home,origin);helper.assertTrue(first!=null,"The actual native projection owner admits a supplied guard");bodies.add(first);first.setNoAi(true);
            UUID individual=MonsterGuardRuntime.activeIdentity(first).orElseThrow();
            var brain=MonsterIntelligenceRuntime.mind(first).orElseThrow();UUID opponent=UUID.randomUUID();
            helper.assertTrue(cognition.observe(individual,new Observation(UUID.randomUUID(),opponent,individual,"fixture:guard_survivor",
                    Observation.Sense.VISUAL,Observation.Outcome.SEEN,tick,new Observation.Point(position.getX(),position.getY(),position.getZ()+2),.9),tick),
                    "Only the actual owner records this survivor's first factual experience");
            helper.assertTrue(MonsterGuardRuntime.finish(owner.state(),first),"The actual survivor release preserves its conserved individual");first.discard();
            helper.assertTrue(cognition.find(individual).orElseThrow()==brain,"Discarding a released guard body preserves the living individual's development");
            var returned=project(observer.player,owner,home,origin);helper.assertTrue(returned!=null,"The same owner reprojects the surviving guard through a fresh lease");bodies.add(returned);returned.setNoAi(true);
            helper.assertTrue(!returned.getUUID().equals(individual)&&MonsterGuardRuntime.activeIdentity(returned).filter(individual::equals).isPresent()
                    &&NativeHunterIntelligence.observedIdentity(returned).equals(individual)&&MonsterIntelligenceRuntime.observedIdentity(returned).equals(individual)
                    &&MonsterIntelligenceRuntime.mind(returned).orElseThrow()==brain,
                    "Both observed-opponent paths resolve the real current body to the survivor's unchanged durable identity");
            int population=owner.state().summary().population();
            var copied=MonsterGuardEntity.create(level,returned.lease());copied.setUUID(UUID.randomUUID());copied.individualId(individual);
            copied.setNoAi(true);copied.setNoGravity(true);copied.setPos(Vec3.atBottomCenterOf(position.offset(0,0,2)));bodies.add(copied);
            helper.assertTrue(level.addFreshEntity(copied),"A copied metadata body is physically loaded for the authority regression");
            helper.assertTrue(MonsterGuardRuntime.activeIdentity(copied).isEmpty()&&MonsterIntelligenceRuntime.mind(copied).isEmpty()
                    &&NativeHunterIntelligence.observedIdentity(copied).equals(copied.getUUID())
                    &&MonsterIntelligenceRuntime.observedIdentity(copied).equals(copied.getUUID())&&cognition.size()==1,
                    "Copied lease and individual metadata cannot impersonate the registered guard, borrow its opponent identity, or clone its mind");
            copied.remove(Entity.RemovalReason.KILLED);
            helper.assertTrue(cognition.find(individual).orElseThrow()==brain&&brain.learnedExposures()==1
                    &&MonsterGuardRuntime.activeIdentity(returned).filter(individual::equals).isPresent()
                    &&owner.state().summary().population()==population,
                    "A killed removal of the unauthenticated copy cannot retire the real survivor's mind or consume its actual population");
        }finally{
            for(var body:bodies){if(MonsterGuardRuntime.activeIdentity(body).isPresent())MonsterGuardRuntime.finish(owner.state(),body);body.discard();}
            blocks.forEach((pos,block)->level.setBlock(pos,block,3));
            if(hadState)states.put(server,previousState);else states.remove(server);
            if(hadActive)active.put(server,previousActive);else active.remove(server);
            if(hadMind)minds.put(server,previousMind);else minds.remove(server);
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch="monster_continuity_intelligence_native",timeoutTicks=80)
    public static void actualEscapeTransferPreservesIdentityWithCognitionDisabledAndNoFacts(GameTestHelper helper)throws Exception{
        var level=helper.getLevel();var server=level.getServer();long day=server.overworld().getGameTime()/24_000L;
        var field=MonsterSocietyServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
        var cache=(Map<MinecraftServer,MonsterSocietySavedData>)field.get(null);boolean existed=cache.containsKey(server);var previous=cache.get(server);
        var owner=new MonsterSocietySavedData(new MonsterSocietyState(server.overworld().getSeed(),day));cache.put(server,owner);
        var cognition=MonsterIntelligenceRuntime.data(level);boolean enabled=cognition.enabled();cognition.enabled(true);
        var source=EntityType.HUSK.create(level);helper.assertTrue(source!=null,"The native transferred-body fixture exists");UUID id=source.getUUID(),incident=UUID.randomUUID();
        try{
            var origin=helper.absolutePos(new BlockPos(3,2,3));source.setPos(Vec3.atBottomCenterOf(origin));source.setNoAi(true);source.setNoGravity(true);
            helper.assertTrue(level.addFreshEntity(source),"The exact original source joins the native world");
            source.getPersistentData().putUUID("hs_gate_break_id",incident);source.getPersistentData().putInt("hs_gate_break_rank",2);
            source.getPersistentData().putInt("hs_gate_break_origin_x",origin.getX());source.getPersistentData().putInt("hs_gate_break_origin_y",origin.getY());source.getPersistentData().putInt("hs_gate_break_origin_z",origin.getZ());
            MonsterSocietyServer.observeEscape(level,source,incident,2,"Disabled cognition continuity",origin);
            var brain=MonsterIntelligenceRuntime.mind(source).orElseThrow();helper.assertTrue(brain.learnedExposures()==0,"This individual has no report or invented encounter history");
            cognition.enabled(false);
            helper.assertTrue(adopt(level,source,incident,day+2)&&source.getRemovalReason()==Entity.RemovalReason.DISCARDED
                    &&owner.state().disasters().transferred(incident,id)&&owner.state().summary().population()==1,
                    "The actual native census handoff commits independently of the disabled cognition adapter");
            helper.assertTrue(cognition.find(id).orElseThrow()==brain&&brain.learnedExposures()==0,
                    "The authoritative transfer tombstone preserves the survivor's identity even without enabled cognition or a debrief marker");
        }finally{
            source.discard();cognition.retire(id);cognition.enabled(enabled);if(existed)cache.put(server,previous);else cache.remove(server);
        }
        helper.succeed();
    }
    private static MonsterGuardEntity project(ServerPlayer observer,MonsterSocietySavedData owner,MonsterSocietyState.Region home,BlockPos origin)throws Exception{
        var method=MonsterGuardRuntime.class.getDeclaredMethod("admitGuard",ServerPlayer.class,MonsterSocietySavedData.class,MonsterSocietyState.Region.class,BlockPos.class,boolean.class);
        method.setAccessible(true);return (MonsterGuardEntity)method.invoke(null,observer,owner,home,origin,false);
    }
    private static boolean adopt(ServerLevel level,Mob mob,UUID incident,long day)throws Exception{
        var method=MonsterSocietyServer.class.getDeclaredMethod("tryAdoptEscapeAt",ServerLevel.class,Mob.class,UUID.class,long.class);
        method.setAccessible(true);return (boolean)method.invoke(null,level,mob,incident,day);
    }
}
