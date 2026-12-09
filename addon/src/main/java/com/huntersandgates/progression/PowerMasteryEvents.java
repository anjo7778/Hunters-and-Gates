package com.huntersandgates.progression;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import static com.huntersandgates.progression.MasteryEvidence.*;

/** Useful server outcomes only. Cast counts, client messages and idle button presses grant nothing. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class PowerMasteryEvents {
    private record Sequence(String ability,long tick){}
    private static final class Encounter {
        final UUID id=UUID.randomUUID();final ServerLevel level;
        long lastUseful,lastDefense=-10000;final Map<String,Sequence> sequences=new HashMap<>();
        Encounter(ServerLevel level,long tick){this.level=level;lastUseful=tick;}
    }
    private record Wound(double remaining,long until,UUID aggressor){}
    private static final Map<LivingEntity,Encounter> ENCOUNTERS=new WeakHashMap<>();
    private static final Map<LivingEntity,Wound> WOUNDS=new WeakHashMap<>();
    private PowerMasteryEvents(){}
    @SubscribeEvent public static void spawned(net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent event){
        if(Set.of("SPAWNER","TRIAL_SPAWNER","SPAWN_EGG","DISPENSER","COMMAND","MOB_SUMMONED").contains(event.getSpawnType().name()))
            event.getEntity().getPersistentData().putBoolean("huntersgates_mastery_farm",true);
    }
    @SubscribeEvent public static void wounded(LivingDamageEvent.Post event){
        if(event.getEntity().level().isClientSide||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0||!(event.getSource().getEntity() instanceof LivingEntity attacker))return;
        var victim=event.getEntity();
        if(temporary(victim)||temporary(attacker))return;
        if(NativeHunterAccess.isValidTarget(victim,attacker)){
            incomingAuthority(victim,attacker,event.getNewDamage());
            long now=clock(victim);var previous=WOUNDS.get(victim);
            WOUNDS.put(victim,new Wound(Math.min(victim.getMaxHealth(),event.getNewDamage()+(previous!=null&&previous.until()>now?previous.remaining():0)),now+300,attacker.getUUID()));
        }
        if(event.getSource().getDirectEntity()==attacker&&NativeHunterAccess.isValidTarget(attacker,victim)
                &&(event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)||event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK))){
            for(var id:PowerRuntime.activeTechniques(attacker,PowerCatalog.Operator.BUFF,PowerCatalog.Operator.TRANSFORMATION)){
                var ability=PowerCombat.operationAbility(id);
                outcome(attacker,victim,id,ability!=null&&ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.TRANSFORMATION)?Kind.TRANSFORMATION:Kind.HIT,
                        event.getNewDamage(),true,Set.of(),PowerRuntime.paidMonarchManifestationLease(attacker,id));
            }
            if(PowerCombat.mantleActive(attacker))outcome(attacker,victim,"lightning_mantle",Kind.HIT,event.getNewDamage(),true);
        }
    }
    public static void damage(LivingEntity actor,LivingEntity target,PowerCatalog.Step spec,PowerEngine.StepLease lease,double actual,boolean wasHostile){
        if(lease==null)return;
        com.huntersandgates.families.sans.JudgmentTrialEvidence.damage(actor,target,lease,actual,wasHostile);
        var tactics=com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_DOMAIN.equals(lease.abilityId())
                &&com.huntersandgates.families.sans.MonarchJudgmentDomain.ownsPaidSource(actor,lease)
                ?Set.of(Tactic.PAID_JUDGMENT_VERDICT):Set.<Tactic>of();
        damage(actor,target,spec,lease.abilityId(),actual,wasHostile,tactics,lease);
    }
    public static void damage(LivingEntity actor,LivingEntity target,PowerCatalog.Step spec,String source,double actual,boolean wasHostile){
        damage(actor,target,spec,source,actual,wasHostile,Set.of(),null);
    }
    private static void damage(LivingEntity actor,LivingEntity target,PowerCatalog.Step spec,String source,double actual,boolean wasHostile,Set<Tactic> validatedTactics,PowerEngine.StepLease lease){
        if(!Double.isFinite(actual)||actual<=0||!wasHostile||temporary(target))return;
        Kind kind=switch(spec.type()){
            case EXTENSION->com.huntersandgates.platform.extensions.FamilyModules.damageKind(source,spec);
            case BEAM->Kind.BEAM;case CHAIN->Kind.CHAIN;case DOMAIN->Kind.DOMAIN;case SUMMON->Kind.SUMMON_ASSIST;
            case CONTROL,DEBUFF->Kind.CONTROL;default->Kind.HIT;
        };
        outcome(actor,target,source,kind,actual,true,validatedTactics,lease);
    }
    /** An established source-owned carrier is an Authority action, not an extra damage or mastery award. */
    public static void plagueCarrierEstablished(com.huntersandgates.monarch.MonarchFields.PlagueCarrierObservation observed){
        if(observed==null||!observed.claim())return;
        var actor=observed.actor();var target=observed.target();var lease=observed.lease();
        if(temporary(target)||!MonarchAuthorityTrials.observing(actor))return;
        var ability=PowerCombat.operationAbility(lease.abilityId());
        if(ability==null||!PowerProgression.owns(actor,ability.family()))return;
        var kind=observed.transmitted()?Kind.INFECTION_SPREAD:Kind.INFECTION;
        var evidence=new MasteryEvidence(UUID.randomUUID(),encounter(actor).id,target.getUUID(),
                lease.abilityId(),kind,clock(actor),1,true,false,false,Set.of());
        // Keep the unit explicit: one newly admitted carrier. Ordinary damage
        // already reached its existing mastery path with its actual HP delta.
        authority(actor,target,lease,evidence);
    }
    /** Only a live paid Frost guardian can witness its own real summon damage. */
    public static void frostGuardianDamage(LivingEntity actor,LivingEntity body,LivingEntity target,
            PowerEngine.StepLease lease,double actual){
        if(actor==null||body==null||target==null||lease==null||!Double.isFinite(actual)||actual<=0
                ||!com.huntersandgates.monarch.MonarchTechniques.FROST_MANIFESTATION.equals(lease.abilityId())
                ||!PowerRuntime.ownsPaidMonarchLease(actor,lease)
                ||!com.huntersandgates.monarch.MonarchFrostState.ownsGuardian(actor,lease,body)
                ||!NativeHunterAccess.isValidTarget(actor,target)||temporary(target))return;
        outcome(actor,target,lease.abilityId(),Kind.SUMMON_ASSIST,actual,true,Set.of(),lease);
    }
    public static void control(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,boolean changed){
        if(lease==null)return;
        com.huntersandgates.families.sans.JudgmentTrialEvidence.control(actor,target,lease,changed);
        if(changed&&NativeHunterAccess.isValidTarget(actor,target))
            outcome(actor,target,lease.abilityId(),Kind.CONTROL,1,true,Set.of(),lease);
    }
    public static void control(LivingEntity actor,LivingEntity target,String source,boolean changed){
        if(changed&&NativeHunterAccess.isValidTarget(actor,target)){
            outcome(actor,target,source,Kind.CONTROL,1,true);
        }
    }
    public static void teleported(LivingEntity actor,Vec3 start,Vec3 end,PowerEngine.StepLease lease){
        if(lease==null)return;
        com.huntersandgates.families.sans.JudgmentTrialEvidence.teleported(actor,start,end,lease);
        teleported(actor,start,end,lease.abilityId(),lease);
    }
    /** Called by the real managed directional teleport with its observed departure target.
     * Never substitute a nearby enemy when that original target or native session is lost. */
    public static void teleportedNativeVoidTrial(PowerRuntime.NativeVoidTravelObservation observation){
        if(observation==null||!observation.claim())return;
        var actor=observation.actor();var lease=observation.lease();var departureTarget=observation.target();
        if(!(actor instanceof net.solocraft.entity.HunterEntity hunter)
                ||!com.huntersandgates.society.SocietyPowerAccess.isManaged(hunter)
                ||!MonarchAuthorityTrials.observing(actor)||lease==null||!lease.valid(actor)
                ||lease.step().type()!=PowerCatalog.Operator.TELEPORT
                ||!com.huntersandgates.monarch.MonarchAuthorityProof.VOID_EVASION.equals(lease.abilityId())
                ||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||departureTarget==null||hunter.getTarget()!=departureTarget
                ||!departureTarget.isAlive()||departureTarget.isRemoved()||departureTarget.level()!=level
                ||level.getEntity(departureTarget.getUUID())!=departureTarget
                ||!level.isPositionEntityTicking(departureTarget.blockPosition())
                ||!NativeHunterAccess.isValidTarget(actor,departureTarget)
                ||actor.distanceToSqr(departureTarget)>24*24
                ||!PowerCombat.hasLoadedLineOfSight(actor,departureTarget))return;
        // Existing outcome owner still requires the real native paid receipt,
        // original expedition, ordered objective, and distinct target relation.
        outcome(actor,departureTarget,lease.abilityId(),Kind.TELEPORT,observation.distance(),true,Set.of(),lease);
    }
    public static void teleported(LivingEntity actor,Vec3 start,Vec3 end,String source){teleported(actor,start,end,source,null);}
    private static void teleported(LivingEntity actor,Vec3 start,Vec3 end,String source,PowerEngine.StepLease lease){
        if(start.distanceToSqr(end)<4)return;
        var threats=PowerTargets.hostiles(actor,24,1);if(threats.isEmpty())return;
        outcome(actor,threats.getFirst(),source,Kind.TELEPORT,start.distanceTo(end),true,Set.of(),lease);
    }
    public static void healed(LivingEntity actor,LivingEntity patient,PowerEngine.StepLease lease,double actual){
        if(lease==null)return;
        com.huntersandgates.families.sans.JudgmentTrialEvidence.healed(actor,patient,lease,actual);
        healed(actor,patient,lease.abilityId(),actual,lease);
    }
    public static void healed(LivingEntity actor,LivingEntity patient,String source,double actual){healed(actor,patient,source,actual,null);}
    private static void healed(LivingEntity actor,LivingEntity patient,String source,double actual,PowerEngine.StepLease lease){
        if(!(actor.level() instanceof ServerLevel)||actual<=0||temporary(patient)||!PowerTargets.ally(actor,patient))return;
        var wound=WOUNDS.get(patient);long now=clock(actor);
        if(wound==null||wound.until()<now||wound.remaining()<=0||!PowerCombat.hasLoadedLineOfSight(actor,patient))return;
        double restored=Math.min(actual,wound.remaining());
        WOUNDS.put(patient,new Wound(wound.remaining()-restored,wound.until(),wound.aggressor()));
        outcome(actor,patient,source,Kind.HEAL,restored,false,Set.of(),lease);
    }
    public static void defended(LivingEntity actor,LivingEntity attacker,PowerEngine.StepLease lease,Kind kind,double prevented){
        if(lease==null)return;
        if(kind==Kind.DODGE||kind==Kind.GUARD||kind==Kind.INTERCEPT)
            com.huntersandgates.families.sans.JudgmentTrialEvidence.defended(actor,attacker,lease,prevented);
        defended(actor,attacker,lease.abilityId(),kind,prevented,lease);
    }
    public static void defended(LivingEntity actor,LivingEntity attacker,String source,Kind kind,double prevented){defended(actor,attacker,source,kind,prevented,null);}
    private static void defended(LivingEntity actor,LivingEntity attacker,String source,Kind kind,double prevented,PowerEngine.StepLease lease){
        if(prevented<=0||attacker==null||!NativeHunterAccess.isValidTarget(actor,attacker))return;
        encounter(actor).lastDefense=clock(actor);outcome(actor,attacker,source,kind,prevented,true,Set.of(),lease);
    }
    public static void repaired(LivingEntity actor,String source,int restored){
        if(restored<=0||!(actor.level() instanceof ServerLevel))return;
        var wound=WOUNDS.get(actor);if(wound==null||wound.until()<clock(actor))return;
        outcome(actor,actor,source,Kind.REPAIR,restored,false);
    }
    /** Personal trial evidence only; ordinary mastery keeps its existing recent hostile wound requirement. */
    public static void soloWorkshopRepair(com.huntersandgates.monarch.MonarchFields.RepairObservation observed){
        if(observed==null||!observed.claim())return;
        var actor=observed.actor();var lease=observed.lease();
        var evidence=new MasteryEvidence(UUID.randomUUID(),encounter(actor).id,actor.getUUID(),lease.abilityId(),
                Kind.REPAIR,clock(actor),observed.restored(),false,false,false,Set.of());
        authority(actor,actor,lease,evidence);
    }
    /** A source-owned allied repair uses that patient's recent actual hostile wound, not an unrelated caster injury. */
    public static void repaired(LivingEntity actor,LivingEntity patient,PowerEngine.StepLease lease,int restored){
        if(actor==null||patient==null||lease==null||!lease.valid(actor)||restored<=0
                ||!(actor.level() instanceof ServerLevel)||temporary(patient)||!PowerTargets.ally(actor,patient)
                ||!PowerCombat.hasLoadedLineOfSight(actor,patient))return;
        var wound=WOUNDS.get(patient);if(wound==null||wound.until()<clock(actor)||wound.remaining()<=0)return;
        outcome(actor,patient,lease.abilityId(),Kind.REPAIR,restored,false,Set.of(),lease);
    }
    /** Family-scoped source validation precedes this observation; normal anti-farming and encounter ownership remain shared. */
    public static void nativeWeapon(net.minecraft.server.level.ServerPlayer actor,LivingEntity target,Kind kind,double magnitude,Tactic form){
        nativeWeapon(actor,target,kind,magnitude,form,false);
    }
    public static void nativeWeapon(net.minecraft.server.level.ServerPlayer actor,LivingEntity target,Kind kind,double magnitude,Tactic form,boolean pressured){
        if(kind!=Kind.HIT&&kind!=Kind.GUARD&&kind!=Kind.TRANSFORMATION)return;
        if(form!=Tactic.OSTEOFORGE_SPEAR&&form!=Tactic.OSTEOFORGE_STAFF&&form!=Tactic.OSTEOFORGE_ECLIPSE)return;
        com.huntersandgates.families.sans.JudgmentHall.nativeWeaponOutcome(actor,target,kind,form);
        outcome(actor,target,"sans_osteoforge",kind,magnitude,true,pressured?Set.of(form,Tactic.PAID_NATIVE_WEAPON,Tactic.UNDER_PRESSURE):Set.of(form,Tactic.PAID_NATIVE_WEAPON));
    }
    private static void outcome(LivingEntity actor,LivingEntity target,String source,Kind kind,double magnitude,boolean hostile){
        outcome(actor,target,source,kind,magnitude,hostile,Set.of());
    }
    private static void outcome(LivingEntity actor,LivingEntity target,String source,Kind kind,double magnitude,boolean hostile,Set<Tactic> validatedTactics){
        outcome(actor,target,source,kind,magnitude,hostile,validatedTactics,null);
    }
    private static void outcome(LivingEntity actor,LivingEntity target,String source,Kind kind,double magnitude,boolean hostile,
                                Set<Tactic> validatedTactics,PowerEngine.StepLease lease){
        // Carrier counts can only arrive through the private field's one-use
        // observation, never a generic damage/defense API with a supplied kind.
        if(kind==Kind.INFECTION||kind==Kind.INFECTION_SPREAD)return;
        if(!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||source==null||temporary(target))return;
        var ability=PowerCombat.operationAbility(source);if(ability==null||!PowerProgression.owns(actor,ability.family()))return;
        // Borrowing is credited to the owned Copy/Theft technique, never to an unacquired donor family.
        var encounter=encounter(actor);long now=clock(actor);var tactics=EnumSet.noneOf(Tactic.class);tactics.addAll(validatedTactics);
        var threats=PowerTargets.hostiles(actor,24,4);
        if(!threats.isEmpty())tactics.add(Tactic.UNDER_PRESSURE);
        if(threats.size()>=3)tactics.add(Tactic.MULTIPLE_TARGETS);
        if(target.getDeltaMovement().horizontalDistanceSqr()>.008)tactics.add(Tactic.MOVING_TARGET);
        if(PowerTargets.allies(actor,8).size()>1)tactics.add(Tactic.ALLY_NEARBY);
        if(actor.getHealth()<=actor.getMaxHealth()*.35||kind==Kind.HEAL&&target.getHealth()<=target.getMaxHealth()*.5)tactics.add(Tactic.LOW_HEALTH);
        if(actor.distanceToSqr(target)>=12*12)tactics.add(Tactic.LONG_RANGE);
        if(now-encounter.lastDefense<=80)tactics.add(Tactic.RECENT_DEFENSE);
        if(ability.steps().stream().anyMatch(s->s.integer("node_count",0)>0))tactics.add(Tactic.FORMATION);
        var previous=encounter.sequences.put(ability.family(),new Sequence(ability.id(),now));
        if(previous!=null&&!previous.ability().equals(ability.id())&&now>=previous.tick()&&now-previous.tick()<=80)tactics.add(Tactic.COMBINATION);
        var evidence=new MasteryEvidence(UUID.randomUUID(),encounter.id,target.getUUID(),ability.id(),kind,now,Math.min(1_000_000,magnitude),hostile,false,false,tactics);
        var challenges=PowerMasteryCatalog.challenges(ability.family());
        // Optional Sans branch certifications use the same real, filtered outcomes
        // and durable progression owner, and cannot advance ordinary Master.
        if(actor instanceof net.minecraft.server.level.ServerPlayer player&&ability.family().equals("sans")
                &&PowerCombat.eligible(player,com.huntersandgates.power.PowerFamily.SANS)){
            var progress=PowerProgression.get(player).map(portfolio->portfolio.families().get("sans")).orElse(null);
            challenges=com.huntersandgates.families.sans.SansBranchMastery.withCertificates(progress,challenges);
        }
        challenges=com.huntersandgates.monarch.MonarchLineages.withCertificates(actor,ability.family(),challenges);
        challenges=com.huntersandgates.monarch.MonarchResearch.withCertificates(actor,ability.family(),challenges);
        challenges=com.huntersandgates.monarch.MonarchFrostDevelopment.withCertificates(actor,ability.family(),challenges);
        challenges=com.huntersandgates.monarch.MonarchIronDevelopment.withCertificates(actor,ability.family(),challenges);
        challenges=com.huntersandgates.monarch.MonarchSovereignResistance.withCertificates(actor,ability.family(),challenges);
        PowerProgression.observe(actor,ability.family(),challenges,evidence);
        encounter.lastUseful=now;
        authority(actor,target,lease,evidence);
    }

    /** Unforgeable, callback-local observation. Retaining it never grants another observation or a cast. */
    public static final class AuthorityOutcome {
        private final LivingEntity actor,target;
        private final ServerLevel level;
        private final PowerEngine.StepLease lease;
        private final MasteryEvidence evidence;
        private final long localTick;
        private final boolean incoming;
        private AuthorityOutcome(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,MasteryEvidence evidence,boolean incoming){
            this.actor=actor;this.target=target;this.lease=lease;this.evidence=evidence;this.incoming=incoming;
            this.level=(ServerLevel)actor.level();this.localTick=level.getGameTime();
        }
        public LivingEntity actor(){return actor;} public LivingEntity target(){return target;}
        public PowerEngine.StepLease lease(){return lease;} public MasteryEvidence evidence(){return evidence;}
        public boolean incoming(){return incoming;}
        public boolean valid(){
            return CURRENT_AUTHORITY.get()==this&&level.getServer().isSameThread()&&actor.level()==level&&target.level()==level
                    &&actor.isAlive()&&!actor.isRemoved()&&level.getEntity(actor.getUUID())==actor
                    &&level.getGameTime()==localTick&&clock(actor)==evidence.tick()
                    &&(incoming?lease==null:lease!=null&&NativeCastCommits.paidReceipt(actor,lease).isPresent());
        }
        private void deliver(){
            var previous=CURRENT_AUTHORITY.get();CURRENT_AUTHORITY.set(this);
            try{if(valid())MonarchAuthorityTrials.outcome(this);}
            finally{if(previous==null)CURRENT_AUTHORITY.remove();else CURRENT_AUTHORITY.set(previous);}
        }
    }
    private static final ThreadLocal<AuthorityOutcome> CURRENT_AUTHORITY=new ThreadLocal<>();
    private static void authority(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,MasteryEvidence evidence){
        // String-only compatibility paths and actors outside an admitted expedition reserve no commit callback.
        if(lease==null||!MonarchAuthorityTrials.observing(actor)||!lease.abilityId().equals(evidence.abilityId()))return;
        var observed=new AuthorityOutcome(actor,target,lease,evidence,false);
        if(NativeCastCommits.paidReceipt(actor,lease).isPresent())observed.deliver();
        else NativeCastCommits.afterCommit(actor,lease,ignored->observed.deliver());
    }
    private static void incomingAuthority(LivingEntity victim,LivingEntity attacker,double actual){
        if(!(victim.level() instanceof ServerLevel)||!MonarchAuthorityTrials.observing(victim))return;
        var evidence=new MasteryEvidence(UUID.randomUUID(),encounter(victim).id,attacker.getUUID(),
                com.huntersandgates.monarch.MonarchAuthorityProof.INCOMING,Kind.HIT,clock(victim),Math.min(1_000_000,actual),true,false,false,Set.of());
        new AuthorityOutcome(victim,attacker,null,evidence,true).deliver();
    }
    private static Encounter encounter(LivingEntity actor){
        var level=(ServerLevel)actor.level();long now=clock(actor);var previous=ENCOUNTERS.get(actor);
        if(previous==null||previous.level!=level||now<previous.lastUseful||now-previous.lastUseful>600){previous=new Encounter(level,now);ENCOUNTERS.put(actor,previous);}
        return previous;
    }
    private static long clock(LivingEntity actor){return actor.getServer().overworld().getGameTime();}
    private static boolean temporary(LivingEntity target){
        return target instanceof com.huntersandgates.entity.PowerDecoyEntity||target.getPersistentData().contains("huntersgates_summoner")||target.getPersistentData().getBoolean("huntersgates_mastery_farm");
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ENCOUNTERS.clear();WOUNDS.clear();}
}
