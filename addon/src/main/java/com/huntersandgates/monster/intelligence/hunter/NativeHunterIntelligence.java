package com.huntersandgates.monster.intelligence.hunter;

import com.huntersandgates.monster.NativeWithdrawalService;
import com.huntersandgates.monster.MonsterGuardEntity;
import com.huntersandgates.monster.MonsterGuardRuntime;
import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.Observation;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.life.LifeService;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.combat.HunterVisibilityManager;
import com.nexshey.huntersociety.data.*;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.entity.HunterEntity;

/** Native observations and paid teaching. This bridge never executes a skill, changes rank or settles an operation. */
public final class NativeHunterIntelligence {
    private static final Map<MinecraftServer,Work> WORK=new WeakHashMap<>();
    private static final class Work {
        long tick=-1,damageSequence;int remaining;
        final Map<UUID,Long> lastScout=new LinkedHashMap<>();
        boolean take(long now){if(tick!=now){tick=now;remaining=32;}if(remaining==0)return false;remaining--;return true;}
    }
    private NativeHunterIntelligence(){}
    public static void stopped(MinecraftServer server){WORK.remove(server);}
    private static long now(MinecraftServer server){return server.overworld().getGameTime();}
    private static Work work(MinecraftServer server){return WORK.computeIfAbsent(server,key->new Work());}
    private static IntelligenceSettings settings(MinecraftServer server){
        if(server==null||!server.isSameThread()||server.overworld()==null)return null;
        var data=MonsterIntelligenceRuntime.data(server.overworld());
        return data.healthy(server.overworld().getSeed())&&data.enabled()
                &&data.settings().sophistication()!=IntelligenceSettings.Sophistication.BASIC?data.settings():null;
    }
    private static SocietyHunterProfile profile(HunterEntity hunter){
        if(hunter==null||!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!hunter.isAlive()||hunter.isRemoved()||!HunterPresenceManager.isSocietyCombatant(hunter))return null;
        var data=HunterSocietySavedData.get(level.getServer().overworld());var profile=HunterPresenceManager.profileFor(data,hunter);
        if(profile==null||profile.hunterId==null||data.getHunterProfile(profile.hunterId)!=profile
                ||data.getPlayerProfile(profile.hunterId)!=null||profile.status==HunterLifeStatus.DEAD
                ||profile.status==HunterLifeStatus.RETIRED||!profile.presenceAnchored
                ||!hunter.getUUID().equals(profile.presenceEntityId)||level.getEntity(hunter.getUUID())!=hunter
                ||!level.hasChunkAt(hunter.blockPosition()))return null;
        return profile;
    }
    /** Call only after perception identifies the real body; a body replacement is not a new opponent. */
    public static UUID observedIdentity(Entity known){
        if(known instanceof MonsterGuardEntity guard)return MonsterGuardRuntime.activeIdentity(guard).orElse(guard.getUUID());
        if(known instanceof HunterEntity hunter){var p=profile(hunter);if(p!=null)return p.hunterId;}
        return known instanceof Mob mob?MonsterIntelligenceRuntime.identity(mob):known.getUUID();
    }
    public static boolean canObserve(HunterEntity hunter,Entity target){
        if(target==null||target==hunter||target.level()!=hunter.level()||!(hunter.level() instanceof ServerLevel level)
                ||!target.isAlive()||target.isRemoved()||!level.hasChunkAt(target.blockPosition())
                ||!HunterVisibilityManager.canDetect(hunter,target))return false;
        Vec3 start=hunter.getEyePosition(),end=target instanceof LivingEntity living?living.getEyePosition():target.getBoundingBox().getCenter();
        Vec3 delta=end.subtract(start);double range=Math.clamp(hunter.getAttributeValue(Attributes.FOLLOW_RANGE),8,32);
        if(delta.lengthSqr()>range*range)return false;
        if(delta.lengthSqr()>4&&Vec3.directionFromRotation(hunter.getXRot(),hunter.getYHeadRot()).dot(delta.normalize())<Math.cos(Math.toRadians(70)))return false;
        return PowerCombat.blockedEnd(level,hunter,start,end).distanceToSqr(end)<.0001;
    }
    /** Called by the shared runtime only after its actual committed attack source and event are admitted. */
    public static void observeAttack(Entity visual,LivingEntity caster,String cue,UUID event,long observedTick){
        if(visual==null||caster==null||event==null||!(visual.level() instanceof ServerLevel level)||caster.level()!=level
                ||!visual.isAlive()||visual.isRemoved()||!caster.isAlive())return;
        var server=level.getServer();var config=settings(server);if(config==null||observedTick!=now(server))return;
        Observation.validateCue(cue);
        var candidates=level.getEntitiesOfClass(HunterEntity.class,visual.getBoundingBox().inflate(32),hunter->hunter.isAlive())
                .stream().sorted(Comparator.comparingDouble(visual::distanceToSqr)).limit(8).toList();
        for(var hunter:candidates){
            var p=profile(hunter);if(p==null||!work(server).take(observedTick))continue;
            if(!canObserve(hunter,visual))continue;
            boolean identified=canObserve(hunter,caster);
            if(identified&&!HunterThreatRules.isHostile(hunter,caster))continue;
            Entity opponent=identified?caster:visual;
            record(server,p,new Observation(event,observedIdentity(opponent),p.hunterId,cue,Observation.Sense.VISUAL,
                    Observation.Outcome.SEEN,observedTick,point(opponent.position()),.9),config);
        }
    }
    /** A witness must actually see the player and, for an attack, its live
     * paid controller. No scan of hidden mana, rank, title or mastery. */
    public static void observeJudgment(net.minecraft.server.level.ServerPlayer player,
            com.huntersandgates.platform.extensions.FamilyExecution.PaidDamage contact){
        if(!com.huntersandgates.families.sans.ranged.JudgmentAwakening.awakened(player))return;
        var level=player.serverLevel();var server=player.server;var config=settings(server);
        if(config==null)return;
        String cue;UUID event;Entity visual;
        if(contact==null){
            if(!com.huntersandgates.families.sans.ranged.JudgmentControl.currentDisclosure(player))return;
            cue=switch(com.huntersandgates.families.sans.ranged.JudgmentDevelopment.title(player)){
                case SOVEREIGN_OF_JUDGMENT,ABSOLUTE_JUDGMENT->"disclosure:monarch_of_judgment";
                case GOD_OF_JUDGMENT->"disclosure:god_of_judgment";
                default->"disclosure:judgment";
            };
            event=event("disclosure",player.getUUID(),cue);visual=player;
        }else{
            if(contact.entryManaPaid()<1||contact.nativeInvocation()==null||contact.actor()!=player||!contact.current()||!contact.karmaHostileBeforeDamage()
                    ||contact.actualHealthAndAbsorptionLost()<=0)return;
            var route=com.huntersandgates.families.sans.ranged.RangedLegacyRoutes.route(contact.abilityId()).orElse(null);
            if(route==null)return;
            cue=switch(route.destination()){
                case GASTER_DOMINION->"visual:directed_beam";
                case BONE_DOMINION->"visual:bone_control";
                case SOUL_GRAVITY->"visual:gravity_control";
                default->"";
            };
            visual=level.getEntity(contact.controller());
            if(cue.isEmpty() || !(visual instanceof com.huntersandgates.platform.extensions.LeasedFamilyController live) || !live.ownedBy(player) || !live.leaseValid() || !visual.isAlive() || visual.isRemoved())return;
            event=contact.nativeInvocation();
        }
        var observers=new ArrayList<HunterEntity>();
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(HunterEntity.class),
                player.getBoundingBox().inflate(32),HunterEntity::isAlive,observers,8);
        long tick=now(server);
        for(var hunter:observers){
            if(!work(server).take(tick))break;
            var witness=profile(hunter);
            if(witness==null||!canObserve(hunter,player)||(visual!=player&&!canObserve(hunter,visual)))continue;
            record(server,witness,new Observation(event,observedIdentity(player),witness.hunterId,cue,
                    Observation.Sense.VISUAL,Observation.Outcome.SEEN,tick,point(player.position()),.9),config);
        }
    }
    /** Observe only the native AI's actual current visible hostile; no scan of undiscovered dungeon inhabitants. */
    public static void observeTarget(HunterEntity hunter){
        var p=profile(hunter);if(p==null||hunter.getTarget()==null)return;
        var server=hunter.getServer();var config=settings(server);if(config==null)return;
        long tick=now(server);var work=work(server);if(tick-work.lastScout.getOrDefault(p.hunterId,-20L)<20||!work.take(tick))return;
        work.lastScout.put(p.hunterId,tick);while(work.lastScout.size()>512)work.lastScout.remove(work.lastScout.keySet().iterator().next());
        var target=hunter.getTarget();if(!HunterThreatRules.isHostile(hunter,target)||!canObserve(hunter,target))return;
        String cue="sighting:"+BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());if(cue.length()>128)return;
        UUID targetIdentity=observedIdentity(target);
        var existing=NativeHunterKnowledgeStorage.find(p);
        if(existing!=null&&existing.facts(tick,config).stream().anyMatch(f->targetIdentity.equals(f.observation().opponentId())&&cue.equals(f.observation().cue())))return;
        UUID event=event("scout",p.hunterId,targetIdentity+":"+tick/1_200L);
        record(server,p,new Observation(event,targetIdentity,p.hunterId,cue,Observation.Sense.VISUAL,
                Observation.Outcome.SEEN,tick,point(target.position()),.8),config);
    }
    public static void damaged(LivingDamageEvent.Post event){
        if(event.getNewDamage()<=0||!(event.getEntity() instanceof HunterEntity hunter))return;
        var p=profile(hunter);if(p==null)return;var server=hunter.getServer();var config=settings(server);if(config==null)return;
        long tick=now(server);if(!work(server).take(tick))return;
        var attacker=event.getSource().getEntity();var direct=event.getSource().getDirectEntity();
        Entity visible=attacker!=null&&canObserve(hunter,attacker)?attacker:direct!=null&&canObserve(hunter,direct)?direct:null;
        String cue="damage:"+event.getSource().getMsgId();if(cue.length()>128)return;
        UUID id=event("damage",p.hunterId,tick+":"+work(server).damageSequence++);
        record(server,p,new Observation(id,visible==null?null:observedIdentity(visible),p.hunterId,cue,Observation.Sense.DAMAGE,
                Observation.Outcome.HIT,tick,point(visible==null?hunter.position():visible.position()),.95),config);
    }
    private static void record(MinecraftServer server,SocietyHunterProfile profile,Observation observation,IntelligenceSettings config){
        var knowledge=NativeHunterKnowledgeStorage.getOrCreate(profile);if(knowledge==null)return;
        long tick=now(server);UUID operation=operation(profile);
        boolean changed=knowledge.observe(observation,operation,tick,config);
        if(changed&&operation!=null)knowledge.observeOperation(operation,Math.max(0,profile.raids),tick);
        if(changed)HunterSocietySavedData.get(server.overworld()).setDirty();
    }
    private static UUID operation(SocietyHunterProfile p){
        if(p.independentActivityGroupId!=null)return p.independentActivityGroupId;
        if(p.presenceGroupId!=null)return p.presenceGroupId;
        return p.publicContractGateId;
    }
    public static HunterExpertise expertise(SocietyHunterProfile p){
        return new HunterExpertise(p.combatPersonality,p.combatStrategy,Math.clamp(p.discipline,0,100),Math.clamp(p.reliability,0,100),
                Math.clamp(p.bravery,0,100),Math.clamp(p.aggression,0,100),Math.max(0,p.raids),Math.max(0,p.trainingSessions),p.hunterClass);
    }
    /** Invoked within native chooseAction, after its actual capability, range, fatigue and cooldown checks. */
    public static double preference(HunterEntity hunter,LivingEntity target,SocietyHunterProfile p,HunterSkillLibrary.Skill skill){
        if(p==null||skill==null||profile(hunter)!=p||target==null||hunter.getTarget()!=target)return 0;
        var config=settings(hunter.getServer());var knowledge=NativeHunterKnowledgeStorage.find(p);
        if(config==null||knowledge==null||!canObserve(hunter,target))return 0;
        return expertise(p).preference(knowledge.risk(observedIdentity(target),now(hunter.getServer()),config),skill.kind().name(),hunter.getHealth()/hunter.getMaxHealth());
    }
    /** The native movement planner retains its commitments, locked animations, pathfinding and fatigue. */
    public static boolean shouldWithdraw(HunterEntity hunter,SocietyHunterProfile p){
        if(p==null||p.canonical||profile(hunter)!=p||hunter.getTarget()==null)return false;
        var target=hunter.getTarget();var config=settings(hunter.getServer());var knowledge=NativeHunterKnowledgeStorage.find(p);
        if(config==null||knowledge==null||!HunterThreatRules.isHostile(hunter,target)||!canObserve(hunter,target))return false;
        return expertise(p).shouldWithdraw(knowledge.risk(observedIdentity(target),now(hunter.getServer()),config),hunter.getHealth()/hunter.getMaxHealth());
    }
    /** Native counter change authenticates outcome, but facts wait for actual return before they can be taught. */
    public static void afterNativeRaid(HunterSocietySavedData data,Map<UUID,LifeService.OutcomeCounters> before){
        var server=ServerLifecycleHooks.getCurrentServer();if(settings(server)==null||data!=HunterSocietySavedData.get(server.overworld()))return;
        boolean changed=false;long tick=now(server);
        for(var entry:before.entrySet().stream().limit(64).toList()){
            var p=data.getHunterProfile(entry.getKey());var known=NativeHunterKnowledgeStorage.find(p);if(p==null||known==null)continue;
            changed|=known.nativeOutcome(operation(p),entry.getValue().raids(),p.raids,tick,p.status!=HunterLifeStatus.DEAD&&p.status!=HunterLifeStatus.RETIRED);
        }
        if(changed)data.setDirty();
    }
    /** Existing bounded life processing calls this after native ownership is released; no outcomes are inferred. */
    public static void returned(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile p){
        if(settings(server)==null||data!=HunterSocietySavedData.get(server.overworld())||p==null||data.getHunterProfile(p.hunterId)!=p||!availableForDebrief(p,now(server)))return;
        var known=NativeHunterKnowledgeStorage.find(p);if(known==null||known.pendingOperation().isEmpty())return;
        if(!bodyAvailableForDebrief(server,p))return;
        if(known.returned(known.pendingOperation().orElseThrow(),now(server)))data.setDirty();
    }
    private static boolean bodyAvailableForDebrief(MinecraftServer server,SocietyHunterProfile p){
        if(p.presenceEntityId==null)return true;
        for(var level:server.getAllLevels())if(level.getEntity(p.presenceEntityId) instanceof HunterEntity body)
            return profile(body)==p&&body.getTarget()==null;
        return false;
    }
    private static boolean availableForDebrief(SocietyHunterProfile p,long tick){
        return p.status!=HunterLifeStatus.DEAD&&p.status!=HunterLifeStatus.RETIRED&&!p.hasIndependentWorldActivity()
                &&p.publicContractGateId==null&&p.publicContractOwnerId==null&&p.presenceGroupId==null&&!NativeWithdrawalService.held(p)
                &&(p.operationalState==HunterOperationalState.IDLE||p.operationalState==HunterOperationalState.RECOVERING);
    }
    /** Hook runs only after the existing lesson has charged tuition and committed its native training counter. */
    public static void completedLesson(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile teacher,SocietyHunterProfile pupil,long cycle){
        var config=settings(server);if(config==null||teacher==null||pupil==null||data!=HunterSocietySavedData.get(server.overworld())
                ||data.getHunterProfile(teacher.hunterId)!=teacher||data.getHunterProfile(pupil.hunterId)!=pupil
                ||!availableForDebrief(teacher,now(server))||!availableForDebrief(pupil,now(server))
                ||!bodyAvailableForDebrief(server,teacher)||!bodyAvailableForDebrief(server,pupil))return;
        var services=SocietyServices.state(server);var student=services==null?null:services.life().person(pupil.hunterId);
        if(student==null||!teacher.hunterId.equals(student.mentor())||student.lessonCycle()!=cycle
                ||student.observedTraining()!=pupil.trainingSessions)return;
        var source=NativeHunterKnowledgeStorage.find(teacher);if(source==null)return;
        boolean changed=source.localDebrief(now(server));var facts=source.reports(now(server),config);
        if(!facts.isEmpty()){
            var recipient=NativeHunterKnowledgeStorage.getOrCreate(pupil);
            if(recipient!=null)for(var fact:facts)changed|=recipient.learn(fact,teacher.hunterId,.65+Math.clamp(teacher.discipline,0,100)*.0015,now(server),config);
        }
        if(changed)data.setDirty();
    }
    private static Observation.Point point(Vec3 value){return new Observation.Point(value.x,value.y,value.z);}
    private static UUID event(String kind,UUID hunter,String suffix){return UUID.nameUUIDFromBytes(("hg-hunter-knowledge-1:"+kind+":"+hunter+":"+suffix).getBytes(StandardCharsets.UTF_8));}
}
