package com.huntersandgates.monster.intelligence;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.monster.*;
import com.huntersandgates.monster.intelligence.group.*;
import com.huntersandgates.monster.intelligence.model.*;
import com.huntersandgates.power.PowerCombat;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static com.huntersandgates.monster.intelligence.model.TacticalContext.Action;

/** Native perception and legal movement intents. Native combat continues to own attacks and damage. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonsterIntelligenceRuntime {
    private static final int ACTIVE_LIMIT=4096, CUE_LIMIT=256, MAX_SCAN=24;
    private static final Map<MinecraftServer,MonsterIntelligenceSavedData> SAVES=new WeakHashMap<>();
    private static final Map<MinecraftServer,RuntimeState> WORLDS=new WeakHashMap<>();
    private static final class RuntimeState {
        final Map<UUID,Entry> entries=new LinkedHashMap<>();
        final ArrayDeque<UUID> queue=new ArrayDeque<>();
        final LinkedHashMap<UUID,Cue> cues=new LinkedHashMap<>();
        long tick=-1;int decisions,lastWork,deferred;long damageSequence;
        long lastNanos,totalNanos,maxNanos,measuredTicks;
    }
    private static final class Entry {
        final Mob mob;final IntelligentMovementGoal movement;
        long nextDecision,lastCommand=-100,guardUntil,decidedAt=-1;Decision last;
        UUID previousCommander;int witnessedLosses,cueCursor;boolean witnessedCommanderLoss;
        UUID seenTargetBody,seenTargetIdentity,admittedIdentity;
        Set<UUID> knownAllies=Set.of();InteractionHand guardHand;
        Warning warning;
        Entry(Mob mob){this.mob=mob;movement=new IntelligentMovementGoal(mob);}
    }
    private record Cue(UUID event,Entity visual,LivingEntity caster,String name,Vec3 direction,
                       double range,double radius,AABB area,Set<UUID> heardBy,Vec3 soundOrigin,long created,long fireAt,long expires) {}
    private record Warning(UUID event,UUID opponent,String name,Vec3 origin,Vec3 direction,
                           double range,double radius,AABB area,long noticed,long fireAt,long expires) {}
    public record Diagnostics(int active,int stored,int queued,int lastDecisions,int deferred,int bytes,int rejectedAdmissions,
            long measuredTick,long lastNanos,long totalNanos,long maxNanos,long measuredTicks) {}
    public record VisibleThreat(UUID eventId,UUID opponentId,Vec3 opponentPosition,String cue,Vec3 origin,Vec3 direction,
            double range,double radius,long fireAt,long expires) {}
    private MonsterIntelligenceRuntime() {}
    private static long now(ServerLevel level){return level.getServer().overworld().getGameTime();}
    private static RuntimeState world(MinecraftServer server){return WORLDS.computeIfAbsent(server,key->new RuntimeState());}

    public static MonsterIntelligenceSavedData data(ServerLevel level) {
        var server=level.getServer();if(!server.isSameThread())throw new IllegalStateException("Monster cognition requires server thread");
        var existing=SAVES.get(server);if(existing!=null)return existing;
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<MonsterIntelligenceSavedData>(
                ()->new MonsterIntelligenceSavedData(server.overworld().getSeed()),MonsterIntelligenceSavedData::load,null);
        var saved=storage.get(factory,MonsterIntelligenceSavedData.NAME);
        if(saved==null) {
            var path=server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(MonsterIntelligenceSavedData.NAME+".dat");
            if(!Files.notExists(path))saved=MonsterIntelligenceSavedData.unreadable();
            else {saved=new MonsterIntelligenceSavedData(server.overworld().getSeed());storage.set(MonsterIntelligenceSavedData.NAME,saved);}
        }
        SAVES.put(server,saved);return saved;
    }
    public static IntelligenceSettings settings(ServerLevel level){return data(level).settings();}
    public static boolean supported(Mob mob){return MonsterIntelligenceAdapters.profile(mob).isPresent();}
    public static UUID identity(Mob mob){return mob instanceof MonsterGuardEntity guard?guard.individualId():mob.getUUID();}
    /** Resolve a body's durable identity only after the caller has actually identified it. */
    public static UUID observedIdentity(Entity known) {
        if(known instanceof MonsterGuardEntity guard)return MonsterGuardRuntime.activeIdentity(guard).orElse(guard.getUUID());
        if(ModList.get().isLoaded("hunter_society"))
            return com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence.observedIdentity(known);
        return known instanceof Mob mob?identity(mob):known.getUUID();
    }
    public static Optional<MonsterMind> mind(Mob mob) {
        if(!(mob.level() instanceof ServerLevel level))return Optional.empty();
        var profile=MonsterIntelligenceAdapters.profile(mob);if(profile.isEmpty())return Optional.empty();
        if(mob instanceof MonsterGuardEntity guard&&MonsterGuardRuntime.activeIdentity(guard).isEmpty())return Optional.empty();
        var saved=data(level);if(!saved.healthy(level.getServer().overworld().getSeed())||!saved.enabled())return Optional.empty();
        var result=saved.getOrCreate(identity(mob),profile.get().species(),profile.get().exceptional(),now(level));
        var state=WORLDS.get(level.getServer());var entry=state==null?null:state.entries.get(mob.getUUID());
        if(result.isPresent()&&entry!=null)entry.admittedIdentity=result.orElseThrow().id();
        return result;
    }
    public static Optional<Decision> lastDecision(Mob mob) {
        if(!(mob.level() instanceof ServerLevel level))return Optional.empty();
        var entry=world(level.getServer()).entries.get(mob.getUUID());return entry==null?Optional.empty():Optional.ofNullable(entry.last);
    }
    public static long lastDecisionTick(Mob mob) {
        if(!(mob.level() instanceof ServerLevel level))return -1;
        var state=WORLDS.get(level.getServer());if(state==null)return -1;
        var entry=state.entries.get(mob.getUUID());return entry==null?-1:entry.decidedAt;
    }
    public static String movementDiagnostics(Mob mob) {
        if(!(mob.level() instanceof ServerLevel level))return "no_server_owner";
        var state=WORLDS.get(level.getServer());var entry=state==null?null:state.entries.get(mob.getUUID());
        if(entry==null)return "not_admitted";
        return "attached="+mob.goalSelector.getAvailableGoals().stream().anyMatch(goal->goal.getGoal()==entry.movement)
                +", "+entry.movement.diagnostics();
    }
    /** Native perception gates consult an existing owner without allocating or teaching a mind. */
    public static boolean perceptionOwned(Mob mob) {
        if(!(mob.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        var state=WORLDS.get(level.getServer());var entry=state==null?null:state.entries.get(mob.getUUID());
        var saved=SAVES.get(level.getServer());
        return entry!=null&&entry.mob==mob&&entry.admittedIdentity!=null&&saved!=null
                &&saved.healthy(level.getServer().overworld().getSeed())&&saved.enabled()
                &&saved.find(entry.admittedIdentity).isPresent()
                &&(!(mob instanceof MonsterGuardEntity guard)||MonsterGuardRuntime.activeIdentity(guard).isPresent());
    }
    public static Diagnostics diagnostics(ServerLevel level) {
        var state=world(level.getServer());var saved=data(level);
        return new Diagnostics(state.entries.size(),saved.size(),state.queue.size(),state.lastWork,state.deferred,saved.encodedBytes(),saved.rejectedAdmissions(),
                state.tick,state.lastNanos,state.totalNanos,state.maxNanos,state.measuredTicks);
    }

    /** Attention and native loaded-only ray checks apply equally to players, Hunters and constructs. */
    public static boolean canSee(Mob observer,Entity target) {
        if(!(observer.level() instanceof ServerLevel level)||target==null||target==observer||target.level()!=level
                ||!target.isAlive()||target.isRemoved()||target.isInvisible()&&!target.isCurrentlyGlowing())return false;
        return visibleGeometry(observer,target);
    }
    private static boolean visibleGeometry(Mob observer,Entity target) {
        var profile=MonsterIntelligenceAdapters.profile(observer).orElse(null);if(profile==null)return false;
        return visibleGeometry(observer,target,profile.sightRange(),profile.fieldOfView(),profile.nightVision());
    }
    private static boolean visibleGeometry(LivingEntity observer,Entity target,double sightRange,double fieldOfView,boolean nightVision) {
        if(!(observer.level() instanceof ServerLevel level)||target.level()!=level
                ||target.isInvisible()&&!target.isCurrentlyGlowing())return false;
        Vec3 start=observer.getEyePosition(),end=target instanceof LivingEntity living?living.getEyePosition():target.getBoundingBox().getCenter();
        double distance=start.distanceTo(end),range=sightRange;
        if(!level.hasChunkAt(target.blockPosition()))return false;
        if(!nightVision&&level.getMaxLocalRawBrightness(target.blockPosition())<4)range*=.6;
        if(distance>range)return false;
        if(distance>.5) {
            Vec3 facing=Vec3.directionFromRotation(observer.getXRot(),observer.getYHeadRot());
            if(facing.dot(end.subtract(start).normalize())<Math.cos(Math.toRadians(fieldOfView/2)))return false;
        }
        return PowerCombat.blockedEnd(level,observer,start,end).distanceToSqr(end)<.0001;
    }
    /** Transient summon owners can consume public committed cues without creating a saved monster identity. */
    public static List<VisibleThreat> visibleThreats(LivingEntity observer,double sightRange,double fieldOfView,boolean nightVision) {
        if(!(observer.level() instanceof ServerLevel level)||!observer.isAlive()||observer.isRemoved()
                ||!Double.isFinite(sightRange)||sightRange<=0||!Double.isFinite(fieldOfView)||fieldOfView<=0)return List.of();
        var saved=data(level);if(!saved.healthy(level.getServer().overworld().getSeed())||!saved.enabled())return List.of();
        var state=WORLDS.get(level.getServer());if(state==null)return List.of();
        long tick=now(level);var result=new ArrayList<VisibleThreat>();
        double range=Math.min(32,sightRange),fov=Math.min(180,fieldOfView);
        String owner=observer.getPersistentData().getString("huntersgates_summoner");
        for(var cue:state.cues.values()) {
            if(cue.area()!=null||cue.expires()<tick||cue.visual().level()!=level||!cue.visual().isAlive()||cue.visual().isRemoved()
                    ||cue.caster()==observer||observer.isAlliedTo(cue.caster())||owner.equals(cue.caster().getUUID().toString())
                    ||!visibleGeometry(observer,cue.visual(),range,fov,nightVision))continue;
            boolean known=visibleGeometry(observer,cue.caster(),range,fov,nightVision);
            Vec3 direction=cue.visual() instanceof PowerConstructEntity construct?construct.visualDirection():cue.direction();
            result.add(new VisibleThreat(cue.event(),known?observedIdentity(cue.caster()):cue.visual().getUUID(),
                    known?cue.caster().position():cue.visual().position(),cue.name(),
                    cue.visual().position(),direction,cue.range(),cue.radius(),cue.fireAt(),cue.expires()));
            if(result.size()>=8)break;
        }
        return List.copyOf(result);
    }
    public static boolean canHear(Mob observer,Vec3 source,double emittedRange) {
        if(!(observer.level() instanceof ServerLevel level)||source==null||!finite(source)||!Double.isFinite(emittedRange)||emittedRange<=0)return false;
        var profile=MonsterIntelligenceAdapters.profile(observer).orElse(null);if(profile==null)return false;
        double range=Math.min(profile.hearingRange(),Math.min(32,emittedRange));
        if(observer.position().distanceToSqr(source)>range*range||!level.hasChunkAt(BlockPos.containing(source)))return false;
        // Occlusion attenuates an audible cue; it never turns sound into exact wall vision.
        boolean clear=PowerCombat.blockedEnd(level,observer,observer.getEyePosition(),source).distanceToSqr(source)<.0001;
        return clear||observer.position().distanceToSqr(source)<=range*range*.16;
    }

    /** Called only after a real source has joined and its native cast/projectile is committed. */
    public static void observeAttack(Entity visualSource,LivingEntity caster,String cue,Vec3 direction,
                                     double range,double radius,int warningTicks) {
        // The actual construct tick plays a charge sound. A flying projectile or
        // a merely visible pose is not given an invented audible signal.
        double sound=visualSource instanceof PowerConstructEntity construct&&construct.beam()?8.8:0;
        emitAttack(visualSource,caster,cue,direction,range,radius,warningTicks,
                eventId("attack",visualSource.getUUID(),cue,0),null,sound);
    }
    /** An adapter publishes an already committed native melee wind-up and its real footprint. */
    public static void observeAreaAttack(Mob source,String cue,long nativeSequence,AABB threatenedArea,int remainingWindup) {
        if(threatenedArea==null||nativeSequence<0||threatenedArea.getSize()>64
                ||!finite(threatenedArea.getCenter())||threatenedArea.getCenter().distanceToSqr(source.position())>4096)return;
        emitAttack(source,source,cue,source.getLookAngle(),Math.min(64,Math.max(1,threatenedArea.getSize())),.1,
                remainingWindup,eventId("melee",source.getUUID(),cue,nativeSequence),threatenedArea,0);
    }
    private static void emitAttack(Entity visualSource,LivingEntity caster,String cue,Vec3 direction,
            double range,double radius,int warningTicks,UUID event,AABB area,double audibleRange) {
        if(!(visualSource.level() instanceof ServerLevel level)||caster==null||caster.level()!=level||!caster.isAlive()
                ||!visualSource.isAlive()||visualSource.isRemoved()||!level.getServer().isSameThread()
                ||direction==null||!finite(direction)||direction.lengthSqr()<.0001||!Double.isFinite(range)||range<=0||range>2048
                ||!Double.isFinite(radius)||radius<=0||radius>64||warningTicks<0||warningTicks>2400)return;
        Observation.validateCue(cue);var state=world(level.getServer());long tick=now(level);
        // An entity emits its current committed attack once; rescanning it cannot mint new learning.
        if(state.cues.containsKey(event))return;
        if(state.cues.size()>=CUE_LIMIT)return;
        var heard=new HashSet<UUID>();
        if(audibleRange>0) {
            int checked=0;
            for(Mob observer:level.getEntitiesOfClass(Mob.class,visualSource.getBoundingBox().inflate(audibleRange),Mob::isAlive)) {
                if(checked++>=MAX_SCAN)break;
                if(observer!=caster&&supported(observer)&&canHear(observer,visualSource.position(),audibleRange))heard.add(observer.getUUID());
            }
        }
        state.cues.put(event,new Cue(event,visualSource,caster,cue,direction.normalize(),range,radius,area,Set.copyOf(heard),visualSource.position(),tick,
                tick+warningTicks,tick+Math.max(20,warningTicks+8)));
        if(ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence.observeAttack(visualSource,caster,cue,event,tick);
    }
    /** A visible native weapon swing conveys a pose, not a guessed future strike time. */
    @SubscribeEvent public static void swung(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof LivingEntity actor)||!(actor.level() instanceof ServerLevel level)
                ||!actor.isAddedToLevel()||!actor.swinging||actor.swingTime!=1||!actor.isAlive())return;
        String cue="swing:"+BuiltInRegistries.ITEM.getKey(actor.getMainHandItem().getItem());
        if(cue.length()>128)return;
        emitAttack(actor,actor,cue,actor.getLookAngle(),Math.min(6,2+actor.getBbWidth()),.5,0,
                eventId("swing",actor.getUUID(),cue,now(level)),null,0);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event) {
        if(event.isCanceled()||!(event.getLevel() instanceof ServerLevel level))return;
        if(event.getEntity() instanceof Mob mob&&supported(mob)) {
            var state=world(level.getServer());if(state.entries.size()>=ACTIVE_LIMIT||state.entries.containsKey(mob.getUUID()))return;
            var entry=new Entry(mob);state.entries.put(mob.getUUID(),entry);state.queue.addLast(mob.getUUID());
            mob.goalSelector.addGoal(mob instanceof MonsterGuardEntity?2:NativeMonsterProfiles.movementPriority(mob),entry.movement);
        }
        if(event.getEntity() instanceof Projectile projectile&&projectile.getOwner() instanceof LivingEntity owner
                &&projectile.getDeltaMovement().lengthSqr()>.01) {
            var key=BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType());
            observeAttack(projectile,owner,key.toString(),projectile.getDeltaMovement(),
                    Math.min(32,projectile.getDeltaMovement().length()*20),.45,20);
        }
    }
    @SubscribeEvent public static void left(EntityLeaveLevelEvent event) {
        if(!(event.getLevel() instanceof ServerLevel level))return;
        var state=WORLDS.get(level.getServer());if(state==null)return;
        Entry removed=state.entries.get(event.getEntity().getUUID());
        if(removed!=null&&removed.mob==event.getEntity()) {
            state.entries.remove(event.getEntity().getUUID());
            removed.movement.cancel();removed.mob.goalSelector.removeGoal(removed.movement);state.queue.remove(removed.mob.getUUID());
            UUID lostId=removed.mob instanceof MonsterGuardEntity?removed.admittedIdentity:removed.mob.getUUID();
            if(removed.mob.getRemovalReason()==Entity.RemovalReason.KILLED&&lostId!=null) {
                for(var other:state.entries.values())if(other.mob.level()==level&&other.knownAllies.contains(lostId)
                        &&visibleGeometry(other.mob,removed.mob)) {
                    other.witnessedLosses=Math.min(32,other.witnessedLosses+1);
                    if(lostId.equals(other.previousCommander))other.witnessedCommanderLoss=true;
                }
            }
            var saved=data(level);
            if(saved.healthy(level.getServer().overworld().getSeed()))
                MonsterIntelligenceLifecycle.retirementIdentity(level,removed.mob,removed.admittedIdentity).ifPresent(saved::retire);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damaged(LivingDamageEvent.Post event) {
        NativeAttackOutcomes.onDamage(event);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){tick(event.getServer());}
    public static void tick(MinecraftServer server) {
        if(!server.isSameThread()||server.overworld()==null)return;
        var state=WORLDS.get(server);if(state==null)return;
        long tick=server.overworld().getGameTime();if(state.tick==tick)return;state.tick=tick;state.lastWork=0;
        long began=System.nanoTime();
        try { processTick(server,state,tick); }
        finally {
            state.lastNanos=Math.max(0,System.nanoTime()-began);
            state.totalNanos=state.totalNanos>Long.MAX_VALUE-state.lastNanos?Long.MAX_VALUE:state.totalNanos+state.lastNanos;
            state.maxNanos=Math.max(state.maxNanos,state.lastNanos);
            if(state.measuredTicks<Long.MAX_VALUE)state.measuredTicks++;
        }
    }
    private static void processTick(MinecraftServer server,RuntimeState state,long tick) {
        var saved=data(server.overworld());if(!saved.healthy(server.overworld().getSeed())||!saved.enabled()) {
            for(var entry:state.entries.values())entry.movement.cancel();return;
        }
        var settings=saved.settings();
        state.cues.entrySet().removeIf(e->e.getValue().expires()<tick||!e.getValue().visual().isAlive()||e.getValue().visual().isRemoved());
        int visits=Math.min(state.queue.size(),Math.max(settings.decisionsPerTick(),settings.decisionsPerTick()*4));
        while(visits-->0&&!state.queue.isEmpty()&&state.lastWork<settings.decisionsPerTick()) {
            UUID id=state.queue.removeFirst();var entry=state.entries.get(id);if(entry==null)continue;state.queue.addLast(id);
            var mob=entry.mob;
            if(mob.isRemoved()||!mob.isAlive()||!(mob.level() instanceof ServerLevel level)||mob.isNoAi()||!mob.isAddedToLevel())continue;
            if(entry.guardUntil>0&&tick>=entry.guardUntil) {
                if(mob.isUsingItem()&&mob.getUsedItemHand()==entry.guardHand&&mob.getUseItem().is(Items.SHIELD))mob.stopUsingItem();
                entry.guardUntil=0;entry.guardHand=null;
            }
            if(tick<entry.nextDecision)continue;
            entry.nextDecision=tick+settings.decisionIntervalTicks();state.lastWork++;
            decide(entry,state,saved,level,tick);
        }
        state.deferred=Math.max(0,state.entries.size()-state.lastWork);
        if(tick%100==0) {
            Set<UUID> loaded=new HashSet<>();for(var entry:state.entries.values())if(entry.admittedIdentity!=null)loaded.add(entry.admittedIdentity);
            saved.expire(tick,loaded,32);
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){WORLDS.remove(event.getServer());SAVES.remove(event.getServer());}

    private static void decide(Entry entry,RuntimeState state,MonsterIntelligenceSavedData saved,ServerLevel level,long tick) {
        Mob mob=entry.mob;var brain=mind(mob).orElse(null);if(brain==null)return;
        var profile=MonsterIntelligenceAdapters.profile(mob).orElseThrow();var config=saved.settings();
        LivingEntity target=mob.getTarget();boolean visible=target!=null&&canSee(mob,target);
        if(visible) {
            entry.seenTargetBody=target.getUUID();entry.seenTargetIdentity=observedIdentity(target);
            saved.refreshTarget(identity(mob),new MonsterMind.TargetMemory(entry.seenTargetIdentity,point(target.position()),tick,
                    Observation.Sense.VISUAL,.95,identity(mob)),tick);
        }
        UUID knownTargetIdentity=target==null||target.getUUID().equals(entry.seenTargetBody)?entry.seenTargetIdentity:null;
        if(entry.warning!=null&&entry.warning.expires()<tick)entry.warning=null;
        var localCues=state.cues.values().stream().filter(cue->cue.visual().level()==level&&cue.caster()!=mob
                &&mob.distanceToSqr(cue.visual())<=32*32).toList();
        int checked=Math.min(MAX_SCAN,localCues.size());
        for(int cueIndex=0;cueIndex<checked;cueIndex++) {
            Cue cue=localCues.get(Math.floorMod(entry.cueCursor+cueIndex,localCues.size()));
            if(allied(mob,cue.caster()))continue;
            if(canSee(mob,cue.visual())) {
                boolean identifiesCaster=canSee(mob,cue.caster());UUID opponent=identifiesCaster?observedIdentity(cue.caster()):cue.visual().getUUID();
                Vec3 direction=cue.visual() instanceof PowerConstructEntity construct?construct.visualDirection():cue.direction();
                long noticed=entry.warning!=null&&entry.warning.event().equals(cue.event())?entry.warning.noticed():tick;
                var warning=new Warning(cue.event(),opponent,cue.name(),cue.visual().position(),direction,cue.range(),cue.radius(),cue.area(),noticed,cue.fireAt(),cue.expires());
                if(threatens(mob,warning)&&tick<=cue.fireAt())entry.warning=warning;
                record(mob,new Observation(cue.event(),opponent,identity(mob),cue.name(),Observation.Sense.VISUAL,
                        Observation.Outcome.SEEN,tick,point(identifiesCaster?cue.caster().position():cue.visual().position()),.9),tick);
                if(threatens(mob,warning)&&(cue.visual() instanceof Projectile||cue.visual() instanceof PowerConstructEntity))
                    NativeAttackOutcomes.noticed(mob,cue.visual(),cue.event(),opponent,cue.name(),cue.expires());
            } else if(cue.heardBy().contains(mob.getUUID())) {
                // Only a coarse direction is known from sound; it supplies no beam angle or caster identity.
                Vec3 sound=cue.soundOrigin();Vec3 coarse=new Vec3(Math.floor(sound.x/4)*4,mob.getY(),Math.floor(sound.z/4)*4);
                record(mob,new Observation(eventId("heard",cue.event(),cue.name(),0),null,identity(mob),cue.name(),Observation.Sense.AUDITORY,
                        Observation.Outcome.SEEN,cue.created(),point(coarse),.35),tick);
            }
        }
        entry.cueCursor=localCues.isEmpty()?0:Math.floorMod(entry.cueCursor+checked,localCues.size());
        var allies=nearbyAllies(mob,state);
        if(tick%20<config.decisionIntervalTicks())share(entry,allies,saved,tick);
        brain=saved.find(identity(mob)).orElse(null);if(brain==null)return;
        Warning warning=entry.warning;
        var destinations=new EnumMap<Action,Vec3>(Action.class);var actions=EnumSet.of(Action.CONTINUE_NATIVE,Action.OBSERVE);
        boolean locked=movementLocked(mob);Vec3 knownTarget=visible?target.position():knownTargetIdentity==null?null:
                brain.target(knownTargetIdentity,tick,config).map(memory->vec(memory.position())).orElse(null);
        if(knownTarget==null)knownTarget=brain.lastHeard(tick).map(memory->vec(memory.position())).orElse(null);
        Vec3 away=warning!=null?mob.position().subtract(warning.origin()).multiply(1,0,1):
                knownTarget==null?Vec3.ZERO:mob.position().subtract(knownTarget).multiply(1,0,1);
        if(!locked) {
            if(away.lengthSqr()>.001)addDestination(mob,destinations,actions,Action.RETREAT,mob.position().add(away.normalize().scale(5)));
            if(warning!=null&&threatens(mob,warning)) {
                Vec3 side=new Vec3(-warning.direction().z,0,warning.direction().x).normalize();
                double sideSign=(identity(mob).getLeastSignificantBits()&1)==0?1:-1;
                if(!addDestination(mob,destinations,actions,Action.DODGE,mob.position().add(side.scale(3*sideSign))))
                    addDestination(mob,destinations,actions,Action.DODGE,mob.position().add(side.scale(-3*sideSign)));
                for(Vec3 offset:List.of(side.scale(4),side.scale(-4),away.normalize().scale(4))) {
                    Vec3 candidate=mob.position().add(offset);
                    Vec3 end=candidate.add(0,mob.getEyeHeight(),0);
                    if(PowerCombat.blockedEnd(level,mob,warning.origin(),end).distanceToSqr(end)>.25
                            &&addDestination(mob,destinations,actions,Action.TAKE_COVER,candidate))break;
                }
            }
            if(!visible&&knownTarget!=null)addDestination(mob,destinations,actions,Action.SEARCH,withinStep(mob.position(),knownTarget,6));
            if(visible&&target!=null) {
                Vec3 toward=target.position().subtract(mob.position()).multiply(1,0,1).normalize(),side=new Vec3(-toward.z,0,toward.x);
                if(!allies.isEmpty())addDestination(mob,destinations,actions,Action.FLANK,
                        target.position().add(side.scale((identity(mob).getLeastSignificantBits()&1)==0?3:-3)).subtract(toward.scale(2)));
                if(profile.ranged()&&mob.distanceToSqr(target)<64)addDestination(mob,destinations,actions,Action.KITE,mob.position().subtract(toward.scale(4)));
                if(config.sophistication().ordinal()>=IntelligenceSettings.Sophistication.REALISTIC.ordinal())
                    addDestination(mob,destinations,actions,Action.FEINT,mob.position().subtract(toward.scale(1.5)).add(side));
            }
        }
        boolean allyDanger=false;
        for(Entry ally:allies)if(ally.mob.getHealth()<ally.mob.getMaxHealth()*.35&&visible&&target!=null) {
            allyDanger=true;
            if(!locked)addDestination(mob,destinations,actions,Action.PROTECT_ALLY,ally.mob.position().lerp(target.position(),.35));break;
        }
        boolean defend=false;
        var dungeon=NativeDungeonIntelligence.observeAndPlan(mob,visible?target:null).orElse(null);
        if(dungeon!=null) {
            defend=dungeon.threatened();
            if(!locked) {
                if(defend)addDestination(mob,destinations,actions,Action.REPOSITION,
                        withinStep(mob.position(),dungeon.objective(),5));
                dungeon.fallback().ifPresent(position->addDestination(mob,destinations,actions,Action.RETREAT,
                        withinStep(mob.position(),position,6)));
            }
        }
        if(mob instanceof MonsterGuardEntity guard&&guard.lease()!=null) {
            var society=MonsterSocietyServer.existingData(level.getServer());
            if(society!=null&&society.healthy(level.getServer().overworld().getSeed())) {
                society.state().configureIntelligence(config);
                MonsterSocietyServer.configureIntelligenceClock(level.getServer(),society.state());
                defend=society.state().colony(guard.lease().home())
                        .filter(colony->society.state().preparingDefense(guard.lease().home(),colony.lastDay())).isPresent()&&visible;
                if(defend&&!locked)addDestination(mob,destinations,actions,Action.REPOSITION,
                        withinStep(mob.position(),Vec3.atBottomCenterOf(mob.getRestrictCenter()),5));
            }
        }
        if(warning!=null&&profile.humanoid()&&shieldHand(mob)!=null&&!mob.isUsingItem()&&!locked
                &&(warning.name().startsWith("minecraft:arrow")||warning.area()!=null))actions.add(Action.BLOCK);
        var members=new ArrayList<GroupTactics.Member>();
        members.add(member(entry,brain,profile,warning!=null));
        var knownIds=new HashSet<UUID>();
        for(var ally:allies) {
            var allyMind=mind(ally.mob).orElse(null);var allyProfile=MonsterIntelligenceAdapters.profile(ally.mob).orElse(null);
            if(allyMind!=null&&allyProfile!=null){members.add(member(ally,allyMind,allyProfile,ally.warning!=null));knownIds.add(identity(ally.mob));}
        }
        entry.knownAllies=Set.copyOf(knownIds);
        UUID prior=entry.witnessedCommanderLoss||knownIds.contains(entry.previousCommander)?entry.previousCommander:null;
        var group=GroupTactics.plan(members,prior,entry.witnessedLosses,warning!=null&&threatens(mob,warning),defend);
        if(!allies.isEmpty()&&brain.traits().cooperation()>=40)actions.add(Action.RALLY);
        UUID targetId=warning!=null?warning.opponent():knownTargetIdentity;
        boolean visibleContext=visible&&Objects.equals(knownTargetIdentity,targetId);
        var context=TacticalContext.builder(tick).target(targetId,visibleContext,false,visibleContext?mob.distanceTo(target):0)
                .actions(actions).condition(Math.clamp(mob.getHealth()/mob.getMaxHealth(),0,1),1).reach(2.5)
                .numbers(allies.size(),visible?1:0).allyInDanger(allyDanger).objectiveThreatened(defend)
                .communication(!allies.isEmpty()).leaderLost(entry.witnessedCommanderLoss).committedUntil(locked?tick+1:0);
        if(warning!=null)context.threat(new TacticalContext.Threat(warning.name(),warning.noticed(),
                (int)Math.clamp(warning.fireAt()-warning.noticed(),0,2400),threatens(mob,warning),actions.contains(Action.BLOCK),false,locked));
        entry.last=brain.decide(context.build(),config);
        entry.decidedAt=tick;
        var order=group.forMember(identity(mob)).orElse(null);
        if(order!=null&&entry.last.action()==Action.CONTINUE_NATIVE&&warning==null&&!locked
                &&config.sophistication()!=IntelligenceSettings.Sophistication.BASIC&&brain.traits().cooperation()>=40) {
            Action ordered=order.order()==GroupTactics.Order.FLANK?Action.FLANK:
                    order.order()==GroupTactics.Order.COVER_RETREAT?Action.PROTECT_ALLY:null;
            if(ordered!=null&&actions.contains(ordered))entry.last=new Decision(ordered,targetId,.6,brain.traits().reactionTicks(brain.learnedExposures()),"observed_local_command");
        }
        // A fresh native-continuation decision must release an earlier search
        // intent. Otherwise its priority-zero MOVE goal can keep the ordinary
        // chase/look owner out even while the current decision says to yield.
        // cancel() stops only the path still owned by this temporary intent.
        if(entry.last.action()==Action.CONTINUE_NATIVE)entry.movement.cancel();
        if(entry.last.action()==Action.RALLY){share(entry,allies,saved,tick);entry.witnessedCommanderLoss=false;entry.witnessedLosses=0;}
        entry.previousCommander=group.commander().orElse(entry.previousCommander);
        if(entry.last.action()==Action.BLOCK&&shieldHand(mob)!=null) {
            entry.guardHand=shieldHand(mob);mob.startUsingItem(entry.guardHand);entry.guardUntil=tick+12;
            if(warning!=null&&mob.isUsingItem())NativeAttackOutcomes.attempted(mob,warning.event(),Action.BLOCK);
        } else {
            Vec3 destination=destinations.get(entry.last.action());
            if(destination!=null&&tick-entry.lastCommand>=8&&(!entry.movement.pending(tick)||entry.last.action()==Action.DODGE)) {
                if(warning!=null)NativeAttackOutcomes.attempted(mob,warning.event(),entry.last.action());
                entry.movement.order(destination,tick,16,entry.last.action()==Action.SEARCH&&target!=null
                        &&target.getUUID().equals(entry.seenTargetBody)?target.getUUID():null);entry.lastCommand=tick;
            }
        }
        saved.touch(identity(mob),tick);
    }
    private static GroupTactics.Member member(Entry entry,MonsterMind mind,MonsterIntelligenceAdapters.Profile profile,boolean threatened) {
        return new GroupTactics.Member(identity(entry.mob),mind.traits(),Math.clamp(entry.mob.getHealth()/entry.mob.getMaxHealth(),.00001,1),
                !movementLocked(entry.mob),profile.ranged(),false,profile.humanoid()&&shieldHand(entry.mob)!=null,true,threatened);
    }

    private static List<Entry> nearbyAllies(Mob mob,RuntimeState state) {
        var result=new ArrayList<Entry>();
        for(Mob candidate:mob.level().getEntitiesOfClass(Mob.class,mob.getBoundingBox().inflate(12),other->other!=mob&&other.isAlive())) {
            if(result.size()>=8)break;
            Entry ally=state.entries.get(candidate.getUUID());
            if(ally!=null&&allied(mob,candidate)&&canSee(mob,candidate)&&canHear(candidate,mob.getEyePosition(),12))result.add(ally);
        }
        return result;
    }
    private static void share(Entry from,List<Entry> allies,MonsterIntelligenceSavedData saved,long tick) {
        var source=saved.find(identity(from.mob)).orElse(null);if(source==null)return;
        int sent=0;
        for(Entry to:allies) {
            if(sent++>=2)break;var recipient=mind(to.mob).orElse(null);if(recipient==null)continue;
            var contact=new GroupCommunication.Contact(source.id(),recipient.id(),point(from.mob.position()),point(to.mob.position()),
                    true,true,GroupCommunication.Channel.CALL,true,true,12,.75,false);
            for(var report:GroupCommunication.reports(source,recipient,contact,tick,saved.settings()))saved.observe(recipient.id(),report,tick);
        }
    }
    static boolean record(Mob mob,Observation observation,long tick) {
        if(!(mob.level() instanceof ServerLevel level))return false;
        var saved=data(level);if(!saved.observe(identity(mob),observation,tick))return false;
        if(mob instanceof MonsterGuardEntity guard&&guard.lease()!=null&&hasLocalCore(guard)) {
            var society=MonsterSocietyServer.existingData(level.getServer());
            if(society!=null&&society.healthy(level.getServer().overworld().getSeed())) {
                society.state().configureIntelligence(saved.settings());
                MonsterSocietyServer.configureIntelligenceClock(level.getServer(),society.state());
                ColonyIntelligence.Report.direct(observation).ifPresent(report->{
                    if(society.state().reportPresenceKnowledge(guard.lease().home(),guard.lease().id(),identity(guard),report,tick))society.setDirty();
                });
            }
        }
        return true;
    }
    private static boolean hasLocalCore(MonsterGuardEntity guard) {
        return guard.level().getEntitiesOfClass(MonsterSettlementEntity.class,guard.getBoundingBox().inflate(12),core->core.isAlive()
                &&guard.lease().home().equals(core.home())&&canSee(guard,core)).stream().findAny().isPresent();
    }
    /** A returning living representative may debrief its actual home before its lease is settled. */
    public static void debrief(MonsterSocietyState state,MonsterGuardEntity guard) {
        if(!(guard.level() instanceof ServerLevel level)||guard.lease()==null||guard.confirmedDead()||guard.getHealth()<=0
                ||!MonsterSocietyState.Region.atBlock(guard.getBlockX(),guard.getBlockZ()).equals(guard.lease().home())
                ||guard.getTarget()!=null&&guard.getTarget().isAlive())return;
        var saved=data(level);if(!saved.healthy(level.getServer().overworld().getSeed())||!saved.enabled())return;
        var mind=saved.find(identity(guard)).orElse(null);if(mind==null)return;long tick=now(level);
        state.configureIntelligence(saved.settings());
        MonsterSocietyServer.configureIntelligenceClock(level.getServer(),state);
        for(var fact:mind.observationsForSharing(tick,saved.settings()))ColonyIntelligence.Report.direct(fact).ifPresent(report->
                state.reportPresenceKnowledge(guard.lease().home(),guard.lease().id(),identity(guard),report,tick));
    }
    private static boolean allied(Mob first,Entity other) {
        if(other==first)return true;
        if(!(other instanceof Mob second)||first.level()!=second.level())return first.isAlliedTo(other);
        if(BuiltInRegistries.ENTITY_TYPE.getKey(first.getType()).getNamespace().equals("slrdungeons")
                ||BuiltInRegistries.ENTITY_TYPE.getKey(second.getType()).getNamespace().equals("slrdungeons"))
            return NativeDungeonIntelligence.allied(first,second);
        if(first.isAlliedTo(other))return true;
        if(first instanceof MonsterGuardEntity a&&second instanceof MonsterGuardEntity b&&a.lease()!=null&&b.lease()!=null
                &&first.level() instanceof ServerLevel level) {
            if(MonsterGuardRuntime.activeIdentity(a).isEmpty()||MonsterGuardRuntime.activeIdentity(b).isEmpty())return false;
            var saved=MonsterSocietyServer.existingData(level.getServer());
            if(saved==null||!saved.healthy(level.getServer().overworld().getSeed()))return false;
            var state=saved.state();return state.presence(a.lease().home()).filter(a.lease()::equals).isPresent()
                    &&state.presence(b.lease().home()).filter(b.lease()::equals).isPresent()
                    &&state.controller(a.lease().home()).equals(state.controller(b.lease().home()));
        }
        return first.getType()==second.getType()&&first.getTarget()!=null&&first.getTarget()==second.getTarget();
    }
    static boolean movementLocked(Mob mob) {
        if(!mob.isAlive()||mob.isRemoved()||mob.isNoAi()||mob.isPassenger()||mob.isLeashed()||mob.isUsingItem()
                ||mob.isInWaterOrBubble()||mob.isInLava()||NativeMonsterProfiles.actionLocked(mob)
                ||mob.swinging||mob.hurtTime>0||mob.getAttributeValue(Attributes.MOVEMENT_SPEED)<=.001
                ||com.huntersandgates.platform.PowerOperations.movementControlled(mob))return true;
        return ModList.get().isLoaded("epicfight")&&EpicState.locked(mob);
    }
    private static final class EpicState {
        static boolean locked(Mob mob) {
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(mob,
                    yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch.class);
            if(patch==null)return false;var state=patch.getEntityState();
            return patch.isStunned()||state.attacking()||state.inaction()||state.hurt()||state.knockDown();
        }
    }
    static boolean safeDestination(Mob mob,Vec3 destination) {
        if(!(mob.level() instanceof ServerLevel level)||destination==null||!finite(destination)
                ||mob.position().distanceToSqr(destination)>64||Math.abs(destination.y-mob.getY())>1.25
                ||mob.hasRestriction()&&!mob.isWithinRestriction(BlockPos.containing(destination)))return false;
        if(!MonsterTerrain.loadedArea(level,mob.blockPosition(),IntelligentMovementGoal.LOADED_RADIUS))return false;
        var floor=BlockPos.containing(destination).below();
        if(!level.hasChunkAt(floor)||!level.getBlockState(floor).isFaceSturdy(level,floor,net.minecraft.core.Direction.UP)
                ||!level.getFluidState(floor.above()).isEmpty())return false;
        var delta=destination.subtract(mob.position());
        return PowerCombat.isLoadedAndUnobstructed(level,mob,mob.getBoundingBox().move(delta))
                &&PowerCombat.blockedEnd(level,mob,mob.getEyePosition(),mob.getEyePosition().add(delta)).distanceToSqr(mob.getEyePosition().add(delta))<.0001;
    }
    private static boolean addDestination(Mob mob,Map<Action,Vec3> destinations,Set<Action> actions,Action action,Vec3 candidate) {
        if(!safeDestination(mob,candidate))return false;destinations.put(action,candidate);actions.add(action);return true;
    }
    private static boolean threatens(Mob mob,Warning warning) {
        if(warning.area()!=null)return warning.area().intersects(mob.getBoundingBox());
        Vec3 end=warning.origin().add(warning.direction().scale(warning.range()));
        if(!(mob.level() instanceof ServerLevel level))return false;
        end=PowerCombat.blockedEnd(level,mob,warning.origin(),end);
        return mob.getBoundingBox().inflate(warning.radius()).clip(warning.origin(),end).isPresent();
    }
    private static InteractionHand shieldHand(Mob mob) {
        if(mob.getOffhandItem().is(Items.SHIELD))return InteractionHand.OFF_HAND;
        return mob.getMainHandItem().is(Items.SHIELD)?InteractionHand.MAIN_HAND:null;
    }
    private static boolean finite(Vec3 value){return Double.isFinite(value.x)&&Double.isFinite(value.y)&&Double.isFinite(value.z);}
    private static Vec3 withinStep(Vec3 from,Vec3 to,double max){Vec3 delta=to.subtract(from).multiply(1,0,1);return from.add(delta.length()>max?delta.normalize().scale(max):delta);}
    private static Observation.Point point(Vec3 value){return new Observation.Point(value.x,value.y,value.z);}
    private static Vec3 vec(Observation.Point value){return new Vec3(value.x(),value.y(),value.z());}
    private static UUID eventId(String kind,UUID source,String cue,long sequence){return UUID.nameUUIDFromBytes((kind+":"+source+":"+cue+":"+sequence).getBytes(StandardCharsets.UTF_8));}
}
