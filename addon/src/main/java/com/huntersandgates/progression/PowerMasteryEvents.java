package com.huntersandgates.progression;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.monarch.MonarchAuthorityRules;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.monarch.MonarchAuthorityDamage;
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
    private record Wound(double remaining,long until,UUID aggressor,boolean training){}
    private static final Map<LivingEntity,Encounter> ENCOUNTERS=new WeakHashMap<>();
    private static final Map<LivingEntity,Wound> WOUNDS=new WeakHashMap<>();
    private static final StackWalker AUTHORITY_CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private PowerMasteryEvents(){}
    /** Original Player.attack calls only after its full primary hurt returned.
     * Reentrant callbacks cannot lend their damage or death to this source. */
    public static void nativeMonarchMelee(MonarchAuthorityDamage.Capture capture){
        if(AUTHORITY_CALLER.getCallerClass()!=net.minecraft.world.entity.player.Player.class||capture==null)return;
        var original=MonarchAuthorityDamage.confirmed(capture.actor(),capture.target(),capture.lease());
        if(original!=null)authority(capture.actor(),capture.target(),capture.lease(),Kind.TRANSFORMATION,original.actual(),true,true,original);
    }
    @SubscribeEvent public static void spawned(net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent event){
        if(Set.of("SPAWNER","TRIAL_SPAWNER","SPAWN_EGG","DISPENSER","COMMAND","MOB_SUMMONED").contains(event.getSpawnType().name()))
            event.getEntity().getPersistentData().putBoolean("huntersgates_mastery_farm",true);
    }
    @SubscribeEvent public static void wounded(LivingDamageEvent.Post event){
        if(event.getEntity().level().isClientSide||event.getNewDamage()<=0||!(event.getSource().getEntity() instanceof LivingEntity attacker))return;
        var victim=event.getEntity();
        if(temporary(victim)||temporary(attacker))return;
        if(NativeHunterAccess.isValidTarget(victim,attacker)){
            long now=clock(victim);var previous=WOUNDS.get(victim);
            boolean practice=training(victim,attacker);
            // A simulation injury cannot become a real-wound certificate after leaving training.
            double retained=previous!=null&&previous.until()>now&&previous.training()==practice?previous.remaining():0;
            WOUNDS.put(victim,new Wound(Math.min(victim.getMaxHealth(),event.getNewDamage()+retained),now+300,attacker.getUUID(),practice));
        }
        if(event.getSource().getDirectEntity()==attacker&&NativeHunterAccess.isValidTarget(attacker,victim)
                &&(event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)||event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK))){
            for(var id:PowerRuntime.activeTechniques(attacker,PowerCatalog.Operator.BUFF,PowerCatalog.Operator.TRANSFORMATION)){
                var ability=PowerCombat.operationAbility(id);
                var kind=ability!=null&&ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.TRANSFORMATION)?Kind.TRANSFORMATION:Kind.HIT;
                outcome(attacker,victim,id,kind,event.getNewDamage(),true);
            }
            if(PowerCombat.mantleActive(attacker))outcome(attacker,victim,"lightning_mantle",Kind.HIT,event.getNewDamage(),true);
        }
    }
    public static void damage(LivingEntity actor,LivingEntity target,PowerCatalog.Step spec,PowerEngine.StepLease lease,double actual,boolean wasHostile){
        if(lease==null)return;
        com.huntersandgates.families.sans.JudgmentTrialEvidence.damage(actor,target,lease,actual,wasHostile);
        damage(actor,target,spec,lease.abilityId(),actual,wasHostile);
        Kind kind=switch(spec.type()){
            case EXTENSION->com.huntersandgates.platform.extensions.FamilyModules.damageKind(lease.abilityId(),spec);
            case BEAM->Kind.BEAM;case CHAIN->Kind.CHAIN;case DOMAIN->Kind.DOMAIN;case SUMMON->Kind.SUMMON_ASSIST;
            case CONTROL,DEBUFF->Kind.CONTROL;default->Kind.HIT;
        };
        if(AUTHORITY_CALLER.getCallerClass()==PowerTargets.class){
            var original=MonarchAuthorityDamage.confirmed(actor,target,lease);
            if(original!=null)authority(actor,target,lease,kind,original.actual(),wasHostile,true,original);
        }
    }
    public static void damage(LivingEntity actor,LivingEntity target,PowerCatalog.Step spec,String source,double actual,boolean wasHostile){
        if(actual<=0||!wasHostile||temporary(target))return;
        Kind kind=switch(spec.type()){
            case EXTENSION->com.huntersandgates.platform.extensions.FamilyModules.damageKind(source,spec);
            case BEAM->Kind.BEAM;case CHAIN->Kind.CHAIN;case DOMAIN->Kind.DOMAIN;case SUMMON->Kind.SUMMON_ASSIST;
            case CONTROL,DEBUFF->Kind.CONTROL;default->Kind.HIT;
        };
        outcome(actor,target,source,kind,actual,true);
    }
    /** Only a live paid Frost guardian can witness its own real summon damage. */
    public static void frostGuardianDamage(LivingEntity actor,LivingEntity body,LivingEntity target,
            PowerEngine.StepLease lease,double actual){
        if(AUTHORITY_CALLER.getCallerClass()!=com.huntersandgates.monarch.MonarchFrostState.class
                ||actor==null||body==null||target==null||lease==null||!Double.isFinite(actual)||actual<=0
                ||!com.huntersandgates.monarch.MonarchTechniques.FROST_MANIFESTATION.equals(lease.abilityId())
                ||!PowerRuntime.ownsPaidMonarchLease(actor,lease)
                ||!com.huntersandgates.monarch.MonarchFrostState.ownsGuardian(actor,lease,body)
                ||target.isAlive()&&!NativeHunterAccess.isValidTarget(actor,target)||temporary(target))return;
        outcome(actor,target,lease.abilityId(),Kind.SUMMON_ASSIST,actual,true);
        var original=MonarchAuthorityDamage.confirmed(actor,target,lease);
        if(original!=null)authority(actor,target,lease,Kind.SUMMON_ASSIST,original.actual(),true,true,original);
    }
    public static void control(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,boolean changed){
        if(lease==null)return;
        com.huntersandgates.families.sans.JudgmentTrialEvidence.control(actor,target,lease,changed);
        control(actor,target,lease.abilityId(),changed);
        if(AUTHORITY_CALLER.getCallerClass()==com.huntersandgates.monarch.IronDefense.class&&changed&&NativeHunterAccess.isValidTarget(actor,target))authority(actor,target,lease,Kind.CONTROL,1,true);
    }
    public static void control(LivingEntity actor,LivingEntity target,String source,boolean changed){
        if(changed&&NativeHunterAccess.isValidTarget(actor,target)){
            outcome(actor,target,source,Kind.CONTROL,1,true);
        }
    }
    public static void teleported(LivingEntity actor,Vec3 start,Vec3 end,PowerEngine.StepLease lease){
        if(lease==null)return;
        com.huntersandgates.families.sans.JudgmentTrialEvidence.teleported(actor,start,end,lease);
        teleported(actor,start,end,lease.abilityId());
        if(Set.of(PowerTargets.class,PowerRuntime.class,PowerOperations.class).contains(AUTHORITY_CALLER.getCallerClass())&&start.distanceToSqr(end)>=4){var threats=PowerTargets.hostiles(actor,24,1);if(!threats.isEmpty())authority(actor,threats.getFirst(),lease,Kind.TELEPORT,start.distanceTo(end),true);}
    }
    public static void teleported(LivingEntity actor,Vec3 start,Vec3 end,String source){
        if(start.distanceToSqr(end)<4)return;
        var threats=PowerTargets.hostiles(actor,24,1);if(threats.isEmpty())return;
        outcome(actor,threats.getFirst(),source,Kind.TELEPORT,start.distanceTo(end),true);
    }
    public static void healed(LivingEntity actor,LivingEntity patient,PowerEngine.StepLease lease,double actual){
        if(lease==null)return;
        com.huntersandgates.families.sans.JudgmentTrialEvidence.healed(actor,patient,lease,actual);
        healed(actor,patient,lease.abilityId(),actual);
    }
    public static void healed(LivingEntity actor,LivingEntity patient,String source,double actual){
        if(!(actor.level() instanceof ServerLevel)||actual<=0||temporary(patient)||!PowerTargets.ally(actor,patient))return;
        var wound=WOUNDS.get(patient);long now=clock(actor);
        if(wound==null||wound.until()<now||wound.remaining()<=0||!PowerCombat.hasLoadedLineOfSight(actor,patient))return;
        double restored=Math.min(actual,wound.remaining());
        WOUNDS.put(patient,new Wound(wound.remaining()-restored,wound.until(),wound.aggressor(),wound.training()));
        outcome(actor,patient,source,Kind.HEAL,restored,false,Set.of(),wound.training());
    }
    public static void defended(LivingEntity actor,LivingEntity attacker,PowerEngine.StepLease lease,Kind kind,double prevented){
        if(lease==null)return;
        if(kind==Kind.DODGE||kind==Kind.GUARD||kind==Kind.INTERCEPT)
            com.huntersandgates.families.sans.JudgmentTrialEvidence.defended(actor,attacker,lease,prevented);
        defended(actor,attacker,lease.abilityId(),kind,prevented);
        if(Set.of(PowerRuntime.class,PowerOperations.class).contains(AUTHORITY_CALLER.getCallerClass())&&attacker!=null&&NativeHunterAccess.isValidTarget(actor,attacker))authority(actor,attacker,lease,kind,prevented,true);
    }
    public static void defended(LivingEntity actor,LivingEntity attacker,String source,Kind kind,double prevented){
        if(prevented<=0||attacker==null||!NativeHunterAccess.isValidTarget(actor,attacker))return;
        encounter(actor).lastDefense=clock(actor);outcome(actor,attacker,source,kind,prevented,true);
    }
    public static void repaired(LivingEntity actor,String source,int restored){
        if(restored<=0||!(actor.level() instanceof ServerLevel))return;
        var wound=WOUNDS.get(actor);if(wound==null||wound.until()<clock(actor))return;
        outcome(actor,actor,source,Kind.REPAIR,restored,false,Set.of(),wound.training());
    }
    /** A source-owned allied repair uses that patient's recent actual hostile wound, not an unrelated caster injury. */
    public static void repaired(LivingEntity actor,LivingEntity patient,PowerEngine.StepLease lease,int restored){
        if(actor==null||patient==null||lease==null||!lease.valid(actor)||restored<=0
                ||!(actor.level() instanceof ServerLevel)||temporary(patient)||!PowerTargets.ally(actor,patient)
                ||!PowerCombat.hasLoadedLineOfSight(actor,patient))return;
        var wound=WOUNDS.get(patient);if(wound==null||wound.until()<clock(actor)||wound.remaining()<=0)return;
        outcome(actor,patient,lease.abilityId(),Kind.REPAIR,restored,false,Set.of(),wound.training());
        if(AUTHORITY_CALLER.getCallerClass()==com.huntersandgates.monarch.MonarchFields.class&&!wound.training())authority(actor,patient,lease,Kind.REPAIR,restored,false);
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
        outcome(actor,target,source,kind,magnitude,hostile,validatedTactics,false);
    }
    private static void outcome(LivingEntity actor,LivingEntity target,String source,Kind kind,double magnitude,boolean hostile,Set<Tactic> validatedTactics,boolean inheritedTraining){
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
        var previous=encounter.sequences.get(ability.family());
        if(previous!=null&&!previous.ability().equals(ability.id())&&now>=previous.tick()&&now-previous.tick()<=80)tactics.add(Tactic.COMBINATION);
        boolean practice=inheritedTraining||training(actor,target);
        var evidence=new MasteryEvidence(UUID.randomUUID(),encounter.id,target.getUUID(),ability.id(),kind,now,Math.min(1_000_000,magnitude),hostile,false,practice,tactics);
        if(actor instanceof net.minecraft.server.level.ServerPlayer owner && ability.family().equals("sans")
                && com.huntersandgates.families.sans.ranged.JudgmentAwakening.awakened(owner)){
            // Rejected, replayed or training observations cannot prime a combination.
            if(com.huntersandgates.families.sans.ranged.JudgmentDevelopment.observe(owner,target,evidence)){
                encounter.sequences.put(ability.family(),new Sequence(ability.id(),now));
                encounter.lastUseful=now;
            }
            return;
        }
        encounter.sequences.put(ability.family(),new Sequence(ability.id(),now));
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
        PowerProgression.observe(actor,ability.family(),challenges,evidence);
        encounter.lastUseful=now;
    }
    /** Current-call-only original source observation. Neither this capability
     * nor its private constructor is available from client/DTO/command inputs. */
    public static final class AuthorityOutcome {
        private final LivingEntity actor,target;
        private final PowerEngine.StepLease lease;
        private final MonarchAuthorityRules.Mechanic mechanic;
        private final double magnitude;
        private final boolean hostile,damaging;
        private final MonarchAuthorityDamage.Original damage;
        private final ServerLevel level;
        private final long nativeTick;
        private final UUID event=UUID.randomUUID();
        private AuthorityOutcome(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,
                MonarchAuthorityRules.Mechanic mechanic,double magnitude,boolean hostile,boolean damaging,MonarchAuthorityDamage.Original damage){
            this.actor=actor;this.target=target;this.lease=lease;this.mechanic=mechanic;this.magnitude=magnitude;this.hostile=hostile;this.damaging=damaging;this.damage=damage;
            level=(ServerLevel)actor.level();nativeTick=level.getGameTime();
        }
        public LivingEntity actor(){return actor;} public LivingEntity target(){return target;}
        public PowerEngine.StepLease lease(){return lease;} public MonarchAuthorityRules.Mechanic mechanic(){return mechanic;}
        public double magnitude(){return magnitude;} public boolean hostile(){return hostile;} public boolean damaging(){return damaging;}
        public net.minecraft.world.damagesource.DamageSource damageSource(){return damage==null?null:damage.source();}
        public boolean originalLethal(){return damage!=null&&damage.lethal();}public UUID event(){return event;}
        public boolean current(){return CURRENT_AUTHORITY.get()==this&&level.getServer().isSameThread()&&actor.level()==level&&target.level()==level
                &&level.getEntity(actor.getUUID())==actor&&level.getEntity(target.getUUID())==target&&actor.isAlive()&&!actor.isRemoved()
                &&level.getGameTime()==nativeTick&&NativeCastCommits.paidReceipt(actor,lease).filter(r->r.paidAmount()>0&&!r.borrowed()).isPresent();}
        private void deliver(){var before=CURRENT_AUTHORITY.get();CURRENT_AUTHORITY.set(this);try{
                if(current()){
                    MonarchAuthorityTrials.outcome(this);
                    if(damaging&&originalLethal())com.huntersandgates.monarch.NaturalMonarchProgress.paid(this);
                }
            }
            finally{if(before==null)CURRENT_AUTHORITY.remove();else CURRENT_AUTHORITY.set(before);}}
    }
    private static final ThreadLocal<AuthorityOutcome> CURRENT_AUTHORITY=new ThreadLocal<>();
    private static void authority(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,Kind kind,double magnitude,boolean hostile){
        authority(actor,target,lease,kind,magnitude,hostile,false,null);
    }
    private static void authority(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,Kind kind,double magnitude,boolean hostile,boolean damaging,MonarchAuthorityDamage.Original damage){
        MonarchAuthorityRules.Mechanic mechanic;
        try{mechanic=MonarchAuthorityRules.Mechanic.valueOf(kind.name());}catch(IllegalArgumentException unsupported){return;}
        authority(actor,target,lease,mechanic,magnitude,hostile,damaging,damage);
    }
    private static void authority(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,MonarchAuthorityRules.Mechanic mechanic,double magnitude,boolean hostile,boolean damaging,MonarchAuthorityDamage.Original damage){
        if(actor==null||target==null||lease==null||!lease.valid(actor)||!(actor.level() instanceof ServerLevel)
                ||!Double.isFinite(magnitude)||magnitude<=0||magnitude>1_000_000||temporary(target)||training(actor,target)
                ||(!MonarchAuthorityTrials.observing(actor)&&!(damaging&&com.huntersandgates.monarch.NaturalMonarchProgress.observing(actor)))||damaging&&(damage==null||damage.actual()!=magnitude))return;
        var ability=PowerCombat.operationAbility(lease.abilityId());
        if(ability==null||!PowerProgression.owns(actor,ability.family()))return;
        var witness=new AuthorityOutcome(actor,target,lease,mechanic,magnitude,hostile,damaging,damage);
        if(NativeCastCommits.paidReceipt(actor,lease).isPresent())witness.deliver();
        else NativeCastCommits.afterCommit(actor,lease,ignored->witness.deliver());
    }
    /** Only the private paid colony's newly admitted original carrier may call
     * this source-owned path. This is not a duplicate mastery or damage credit. */
    public static void plagueCarrier(com.huntersandgates.monarch.MonarchFields.Carrier witness){
        if(witness==null||!witness.current())return;
        authority(witness.actor(),witness.target(),witness.lease(),witness.transmitted()?MonarchAuthorityRules.Mechanic.INFECTION_SPREAD:MonarchAuthorityRules.Mechanic.INFECTION,1,true,false,null);
    }
    private static Encounter encounter(LivingEntity actor){
        var level=(ServerLevel)actor.level();long now=clock(actor);var previous=ENCOUNTERS.get(actor);
        if(previous==null||previous.level!=level||now<previous.lastUseful||now-previous.lastUseful>600){previous=new Encounter(level,now);ENCOUNTERS.put(actor,previous);}
        return previous;
    }
    private static long clock(LivingEntity actor){return actor.getServer().overworld().getGameTime();}
    private static boolean training(LivingEntity actor,LivingEntity target){
        return actor.getPersistentData().getBoolean(TrainingService.SIMULATION)
                ||target.getPersistentData().getBoolean(TrainingService.SIMULATION)
                ||net.neoforged.fml.ModList.get().isLoaded("hunter_society")
                    &&(TrainingService.active(actor)||TrainingService.active(target));
    }
    private static boolean temporary(LivingEntity target){
        return target instanceof com.huntersandgates.entity.PowerDecoyEntity||target.getPersistentData().contains("huntersgates_summoner")||target.getPersistentData().getBoolean("huntersgates_mastery_farm");
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ENCOUNTERS.clear();WOUNDS.clear();}
}
