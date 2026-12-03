package com.huntersandgates.society;

import com.huntersandgates.platform.HumanPotential;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.raid.NativeTacticalReadiness;
import com.huntersandgates.society.raid.ForecastTechnique;
import com.huntersandgates.society.raid.TacticalActionPriority;
import com.huntersandgates.society.raid.ObservedRaidThreat;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterCombatMovementManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.combat.HunterVisibilityManager;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GuildSupportManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.MageCombatHelper;

/** Optional native adapter: one character, one native fatigue pool and shared action pacing. */
public final class NativeSocietyPowerBridge {
    private static final String CUSTOM_SKILL_PREFIX = "huntersgates:";
    private static final int MAX_ABILITIES_PER_FAMILY = 32;
    private static final Set<HunterEntity> CASTING = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<String, List<PowerCatalog.Ability>> ABILITIES =
            PowerCatalog.get().abilities().values().stream()
                    .collect(Collectors.groupingBy(PowerCatalog.Ability::family,
                            Collectors.collectingAndThen(Collectors.toList(), list -> list.stream()
                                    .sorted(Comparator.comparing(PowerCatalog.Ability::id))
                                    .limit(MAX_ABILITIES_PER_FAMILY).toList())));

    private NativeSocietyPowerBridge() {}

    public static boolean isManaged(HunterEntity hunter) {
        return hunter != null && HunterPresenceManager.isSocietyCombatant(hunter);
    }
    public static Optional<java.util.UUID> identity(HunterEntity hunter){
        var profile=profile(hunter);return profile==null?Optional.empty():Optional.of(profile.hunterId);
    }

    /** Queries never assign a family or potential. Enrollment is an explicit mutation. */
    public static Optional<PowerFamily> family(HunterEntity hunter) {
        return isManaged(hunter) ? NativePowerStorage.state(hunter)
                .flatMap(state -> PowerFamily.fromId(state.familyId())) : Optional.empty();
    }

    public static Optional<HumanPotential> potential(HunterEntity hunter) {
        SocietyHunterProfile profile = profile(hunter);
        if ((Object) profile instanceof NativeGrowthCarrier carrier && carrier.hg$getGrowth() != null) {
            return Optional.of(new HumanPotential(HumanPotential.Rank.valueOf(
                    carrier.hg$getGrowth().growth().potentialCeiling().name())));
        }
        return Optional.empty();
    }

    public static boolean eligible(HunterEntity hunter) {
        return lifecycleEligible(hunter,false);
    }
    private static boolean lifecycleEligible(HunterEntity hunter,boolean duringDeath) {
        if (!isManaged(hunter) || !(hunter.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || (!duringDeath&&!hunter.isAlive()) || hunter.isRemoved()
                || hunter.isNoAi() || hunter.getPersistentData().getBoolean("hs_gate_staging_helper")
                || !NativePowerStorage.eligible(hunter)) return false;
        SocietyHunterProfile profile = profile(hunter);
        return profile != null && profile.status == HunterLifeStatus.ACTIVE
                && !profile.retirementRequested && profile.injuryDaysRemaining <= 0
                && profile.operationalState != HunterOperationalState.RECOVERING;
    }

    /** Read-only effective stage. Availability changes affect acquisition, not existing holders. */
    public static Optional<PowerMastery> mastery(HunterEntity hunter) {
        SocietyHunterProfile profile = profile(hunter);
        if (profile == null || !NativePowerStorage.eligible(hunter)) return Optional.empty();
        var server = hunter.getServer();
        if (server == null || !PowerPolicyServer.healthy(server)) return Optional.empty();
        var carrier = (NativeGrowthCarrier) (Object) profile;
        var state = carrier.hg$getPowers();
        return Optional.of(PowerPolicyServer.policy(server).npcMasteryFor(state.familyId())
                .effective(state.earnedMastery(), carrier.hg$getGrowth().nativeMasteryPotential()));
    }

    public static boolean canUseAbility(HunterEntity hunter, PowerCatalog.Ability ability) {
        if (ability == null || PowerCatalog.get().abilities().get(ability.id()) != ability || !eligible(hunter)
                || !com.huntersandgates.platform.PowerEvolution.canUse(hunter,ability)) return false;
        return NativePowerStorage.state(hunter).filter(state -> state.familyId().equals(ability.family())).isPresent()
                && mastery(hunter).filter(stage -> stage.ordinal() >= ability.requiredMastery().ordinal()).isPresent();
    }
    public static boolean canUseAbilityAtDeath(HunterEntity hunter,PowerCatalog.Ability ability){
        return ability!=null&&PowerCatalog.get().abilities().get(ability.id())==ability&&lifecycleEligible(hunter,true)
                &&com.huntersandgates.platform.PowerEvolution.canUse(hunter,ability)
                &&NativePowerStorage.state(hunter).filter(state->state.familyId().equals(ability.family())).isPresent()
                &&mastery(hunter).filter(stage->stage.ordinal()>=ability.requiredMastery().ordinal()).isPresent();
    }

    /** Native raid, support-owner and squad/guild membership also apply to family healing and summons. */
    public static boolean allied(HunterEntity hunter,LivingEntity target){
        if(com.huntersandgates.tournament.TournamentService.opponents(hunter,target))return false;
        if(!isManaged(hunter)||target==null||target.level()!=hunter.level()||!target.isAlive())return false;
        if(target==hunter||GateEntryManager.areRaidAllies(hunter,target)
                ||GuildSupportManager.isSupportFriendlyFire(target,hunter.damageSources().mobAttack(hunter)))return true;
        if(target instanceof HunterEntity other&&isManaged(other)){
            var a=profile(hunter);var b=profile(other);
            if(a==null||b==null)return false;
            if(a.presenceGroupId!=null&&a.presenceGroupId.equals(b.presenceGroupId))return true;
            if(a.slrGuildId!=null&&a.slrGuildId.equals(b.slrGuildId))return true;
            var at=hunter.getPersistentData();var bt=other.getPersistentData();
            return at.hasUUID("hs_party_owner")&&bt.hasUUID("hs_party_owner")&&at.getUUID("hs_party_owner").equals(bt.getUUID("hs_party_owner"));
        }
        if(target instanceof net.minecraft.server.level.ServerPlayer player&&hunter.level() instanceof ServerLevel level){
            var data=HunterSocietySavedData.get(level.getServer().overworld());
            return data.getPlayerProfile(player.getUUID())!=null
                    &&com.nexshey.huntersociety.combat.HunterCombatRelationManager.isGameplayAlly(player,hunter);
        }
        return false;
    }

    /**
     * Read-only snapshot of reviewed NPC starter techniques and conservative
     * native Healer-class support. Forecast cooldowns, recovery and fatigue
     * are separate local planning values; no native resource or cast is paid.
     */
    public static ForecastTechnique.Loadout raidForecastLoadout(net.minecraft.server.MinecraftServer server,
                                                                 SocietyHunterProfile profile){
        var empty=ForecastTechnique.Loadout.EMPTY;
        if(server==null||!server.isSameThread()||server.overworld()==null||profile==null
                ||profile.hunterId==null||profile.status!=HunterLifeStatus.ACTIVE||profile.retirementRequested
                ||profile.injuryDaysRemaining!=0||profile.combatFatigue<0||profile.combatFatigue>100)return empty;
        var data=HunterSocietySavedData.get(server.overworld());
        if(data.getHunterProfile(profile.hunterId)!=profile||data.getPlayerProfile(profile.hunterId)!=null
                ||server.getPlayerList().getPlayer(profile.hunterId)!=null)return empty;
        // The actual native class supports allies in loaded gameplay. No
        // native skill deadline/target is assumed offscreen: this is a
        // deliberately provisional local support capability, not Heal Beam
        // execution or authorization to modify native injury or health.
        int supportCost=fatigueCost(profile,"MEDIUM");
        var classSupport="healer".equalsIgnoreCase(profile.hunterClass)&&supportCost>=2
                &&supportCost<=100-profile.combatFatigue
                &&!PowerCatalog.get().abilities().containsKey("native_healer_support")
                ?new ForecastTechnique("native_healer_support",ForecastTechnique.Kind.ALLY_HEAL,
                        supportCost,400,0,0,8):null;
        var classOnly=classSupport==null?empty:ForecastTechnique.Loadout.of(List.of(classSupport),globalDelay(profile));
        if(!((Object)profile instanceof NativeGrowthCarrier owner))return classOnly;
        var state=owner.hg$getPowers();var growth=owner.hg$getGrowth();
        if(state==null||growth==null||owner.hg$getPendingPowers()!=null||owner.hg$getQuarantinedPowers()!=null
                ||owner.hg$getQuarantinedGrowth()!=null||!profile.hunterId.equals(state.hunterId())
                ||!profile.hunterId.equals(growth.hunterId())||!PowerPolicyServer.healthy(server))return classOnly;
        var family=PowerCatalog.get().families().get(state.familyId());
        if(family==null||!family.enabled()||!family.npcUse())return classOnly;
        var mastery=PowerPolicyServer.policy(server).npcMasteryFor(state.familyId())
                .effective(state.earnedMastery(),growth.nativeMasteryPotential());
        long now=server.overworld().getGameTime();
        var selected=new java.util.EnumMap<ForecastTechnique.Kind,ForecastTechnique>(ForecastTechnique.Kind.class);
        var preference=Comparator.comparingInt(ForecastTechnique::recovery).reversed()
                .thenComparing(Comparator.comparingInt(ForecastTechnique::reach).reversed())
                .thenComparingInt(ForecastTechnique::cost).thenComparingInt(ForecastTechnique::cooldown)
                .thenComparing(ForecastTechnique::id);
        if(classSupport!=null)selected.put(classSupport.kind(),classSupport);
        for(var ability:ABILITIES.getOrDefault(state.familyId(),List.of())){
            if(!ability.tier().equals("awakening")||mastery.ordinal()<ability.requiredMastery().ordinal()
                    ||!state.ready(ability.id(),now))continue;
            int cost=fatigueCost(profile,ability.cost());
            if(cost<2||cost>100-profile.combatFatigue)continue;
            ForecastTechnique.Kind kind=null;
            double range=32;
            int recovery=0;
            boolean supported=true;
            for(var step:ability.steps()){
                ForecastTechnique.Kind stepKind;
                double stepRange;
                switch(step.type()){
                    case PROJECTILE,FORMATION -> {stepKind=ForecastTechnique.Kind.ATTACK;
                        stepRange=step.number("speed",1)*step.number("lifetime",60);}
                    case BEAM -> {stepKind=ForecastTechnique.Kind.ATTACK;stepRange=step.number("range",24);}
                    case CHAIN -> {stepKind=ForecastTechnique.Kind.ATTACK;stepRange=step.number("range",18);}
                    case AREA_ATTACK -> {stepKind=ForecastTechnique.Kind.ATTACK;stepRange=step.number("radius",5);}
                    case BARRIER -> {stepKind=ForecastTechnique.Kind.PROTECTION;stepRange=0;}
                    case HEAL -> {
                        stepKind=ForecastTechnique.Kind.SELF_HEAL;stepRange=0;
                        double amount=step.number("heal",4),radius=step.number("radius",0);
                        // Current zero-radius heals always include the actor.
                        // Do not infer distant allies, cleanse or mixed effects.
                        if(ability.steps().size()!=1||classSupport!=null||radius!=0
                                ||!Double.isFinite(amount)||amount<=0||amount>8){supported=false;}
                        else recovery=(int)Math.clamp(Math.ceil(amount*2),1,16);
                    }
                    default -> {supported=false;stepKind=null;stepRange=0;}
                }
                if(!supported||kind!=null&&kind!=stepKind){supported=false;break;}
                kind=stepKind;range=Math.min(range,stepRange);
            }
            // Do not approximate guard energy, movement, summons, conditional
            // control, unsupported group healing or Authorities as real casts.
            if(!supported||kind==null||!Double.isFinite(range)||range<0)continue;
            int reach=kind==ForecastTechnique.Kind.ATTACK?(int)Math.round(Math.clamp(range,1,32)*100/32):0;
            var candidate=new ForecastTechnique(ability.id(),kind,cost,cooldown(ability),reach,0,recovery);
            var existing=selected.get(kind);
            if(existing==null||preference.compare(candidate,existing)<0)selected.put(kind,candidate);
        }
        return ForecastTechnique.Loadout.of(List.copyOf(selected.values()),globalDelay(profile));
    }

    /** A persisted checkpoint of native progress, never an award or another XP balance. */
    public static boolean observeMastery(SocietyHunterProfile profile) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (profile == null || server == null || !server.isSameThread()) return false;
        var saved = HunterSocietySavedData.get(server.overworld());
        if (saved.getHunterProfile(profile.hunterId) != profile) return false;
        var carrier = (NativeGrowthCarrier) (Object) profile;
        var state = carrier.hg$getPowers();
        if (state == null || carrier.hg$getGrowth() == null || carrier.hg$getQuarantinedGrowth() != null
                || carrier.hg$getQuarantinedPowers() != null) return false;
        var observed = state.observeMastery(profile.level);
        if (observed == state) return false;
        carrier.hg$setPowers(observed);
        saved.setDirty();
        return true;
    }

    /** Used for primary and secondary effects, including effects which do not deal damage. */
    public static boolean validTarget(HunterEntity hunter, LivingEntity target) {
        if(com.huntersandgates.tournament.TournamentService.opponents(hunter,target))
            return eligible(hunter)&&target!=null&&target.isAlive()&&hunter.hasLineOfSight(target);
        return eligible(hunter) && target != null && target != hunter && target.isAlive()
                && !target.isRemoved() && target.level() == hunter.level()
                && !GateEntryManager.areRaidAllies(hunter, target)
                && !GuildSupportManager.isSupportFriendlyFire(target, hunter.damageSources().mobAttack(hunter))
                && HunterThreatRules.isHostile(hunter, target)
                && HunterVisibilityManager.canDetect(hunter, target)
                && MageCombatHelper.isValidTarget(hunter, target);
    }

    /** A tamed hunter must not inherit the player's intelligence through owner resolution. */
    public static double intelligence(HunterEntity hunter) {
        if (!eligible(hunter)) return 0;
        double value = hunter.getPersistentData().getDouble("int");
        return Double.isFinite(value) ? Math.max(0, value) : 0;
    }

    /** The native utility result retains all support, protection and escape decisions. */
    public static boolean replaceNativeOffense(HunterEntity hunter, HunterSkillLibrary.Skill skill) {
        if (skill == null) return false;
        return switch (skill.kind()) {
            case STRIKE, HEAVY_STRIKE, DASH_STRIKE, RANGED, AOE, CONTROL, ULTIMATE -> tickCombat(hunter);
            case HEAL, GROUP_HEAL, DEFENSE, TAUNT, BUFF, STEALTH, ESCAPE -> false;
        };
    }

    /**
     * Called for a native offensive slot or an unused native decision window,
     * after canonical-vessel and native support priorities.
     * A successful custom action yields the next decision window to native class
     * skills; if no native action is useful, custom actions resume one delay later.
     */
    public static boolean tickCombat(HunterEntity hunter) {
        NativePowerStorage.ensure(hunter);
        if (!eligible(hunter)) return false;
        SocietyHunterProfile profile = profile(hunter);
        NativePowerState state = NativePowerStorage.state(hunter).orElseThrow();
        long now = ((ServerLevel) hunter.level()).getServer().overworld().getGameTime();
        if (hunter.getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL)
                .startsWith(CUSTOM_SKILL_PREFIX)
                && now < saturatingAdd(state.globalReadyAt(), globalDelay(profile))) return false;
        var situation = tacticalSituation(hunter,profile,state,now);
        // Existing confirmed guard energy retains precedence. Tactical utility
        // changes preference only; all final native cast checks still run.
        Comparator<PowerCatalog.Ability> priority=Comparator.comparingInt(ability ->
                ability.id().equals("kinetic_release")&&PowerCombat.kineticEnergy(hunter)>=1?-1:0);
        if(situation!=null)priority=priority.thenComparing(
                Comparator.comparingInt((PowerCatalog.Ability ability)->tacticalScore(profile,situation,ability)).reversed());
        // Equal utility keeps the existing least-recently-used rule.
        List<PowerCatalog.Ability> choices = ABILITIES.getOrDefault(state.familyId(), List.of())
                .stream().filter(ability -> state.ready(ability.id(), now) && canUseAbility(hunter, ability))
                .sorted(priority.thenComparingLong(ability -> lastUse(state, ability)).thenComparing(PowerCatalog.Ability::id)).toList();
        for (PowerCatalog.Ability ability : choices) {
            if (tryCast(hunter, ability)) return true;
        }
        return false;
    }

    private static TacticalActionPriority.Situation tacticalSituation(HunterEntity hunter,SocietyHunterProfile profile,
                                                                       NativePowerState state,long now) {
        var level=(ServerLevel)hunter.level();
        var data=HunterSocietySavedData.get(level.getServer().overworld());
        if(!NativeTacticalReadiness.enabled(level.getServer(),data))return null;
        LivingEntity target=hunter.getTarget();
        int fatigue=nativeFatigue(hunter.getPersistentData(),-1);
        if(fatigue<0||!validTarget(hunter,target)||!PowerCombat.hasLoadedLineOfSight(hunter,target))return null;
        int count=1;
        // Only sample the loaded local cluster if an eligible area action exists.
        // The expensive threat/visibility predicate runs at most sixteen times
        // and at most three additional entities are retained.
        boolean area=ABILITIES.getOrDefault(state.familyId(),List.of()).stream().anyMatch(a->
                state.ready(a.id(),now)&&canUseAbility(hunter,a)&&a.steps().stream().anyMatch(step->
                    step.type()==PowerCatalog.Operator.AREA_ATTACK||step.type()==PowerCatalog.Operator.CHAIN
                    ||step.type()==PowerCatalog.Operator.DOMAIN));
        if(area){
            int[] inspected={0},accepted={0};
            var nearby=level.getEntitiesOfClass(LivingEntity.class,target.getBoundingBox().inflate(4),candidate->{
                if(candidate==hunter||candidate==target||accepted[0]>=3||inspected[0]++>=16)return false;
                if(!validTarget(hunter,candidate)||!PowerCombat.hasLoadedLineOfSight(hunter,candidate))return false;
                accepted[0]++;return true;
            });
            count+=nearby.size();
        }
        return new TacticalActionPriority.Situation(healthPercent(hunter),healthPercent(target),fatigue,
                (int)Math.clamp(Math.round(hunter.distanceTo(target)),0,64),count,PowerCombat.kineticEnergy(hunter)>=1,
                observedThreat(hunter,target));
    }

    /** Query only the actual current visible hostile, never an unloaded dungeon or inferred boss. */
    public static ObservedRaidThreat observeCurrentThreat(HunterEntity hunter){
        if(hunter==null||!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread())
            return ObservedRaidThreat.UNKNOWN;
        var target=hunter.getTarget();
        if(!validTarget(hunter,target)||!PowerCombat.hasLoadedLineOfSight(hunter,target))return ObservedRaidThreat.UNKNOWN;
        return observedThreat(hunter,target);
    }

    private static ObservedRaidThreat observedThreat(HunterEntity hunter,LivingEntity target){
        var armor=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        var attack=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        return ObservedRaidThreat.capture(armor==null?Double.NaN:armor.getValue(),
                attack==null?Double.NaN:attack.getValue(),hunter.getMaxHealth(),
                target instanceof net.minecraft.world.entity.monster.RangedAttackMob,
                target instanceof net.minecraft.world.entity.Mob mob&&mob.getTarget()==hunter)
                .withNativeThreat(com.nexshey.huntersociety.compat.DungeonExpansionCompatibility.mobThreatMultiplier(target))
                .withBossActivity(com.huntersandgates.society.raid.NativeBossObservation.observe(target));
    }

    private static int healthPercent(LivingEntity entity){
        if(!Float.isFinite(entity.getHealth())||!Float.isFinite(entity.getMaxHealth())||entity.getMaxHealth()<=0)return 100;
        return Math.clamp(Math.round(entity.getHealth()*100/entity.getMaxHealth()),0,100);
    }

    private static int tacticalScore(SocietyHunterProfile profile,TacticalActionPriority.Situation situation,PowerCatalog.Ability ability){
        boolean ranged=false,area=false,control=false,protection=false,recovery=false,guard=false,offense=false;
        for(var step:ability.steps())switch(step.type()){
            case PROJECTILE,FORMATION,BEAM -> {ranged=true;offense=true;}
            case CHAIN -> {ranged=true;area=true;offense=true;}
            case AREA_ATTACK,DOMAIN -> {area=true;offense=true;}
            case CONTROL,DEBUFF -> {control=true;offense=true;}
            case BARRIER,AUTOMATIC_DEFENSE,PHASE,DECOY -> protection=true;
            case HEAL -> recovery=true;
            case KINETIC_RELEASE -> {guard=true;area=true;offense=true;}
            default -> {}
        }
        int cost=fatigueCost(profile,ability.cost());
        if(cost<=0)return Integer.MIN_VALUE;
        return TacticalActionPriority.score(situation,new TacticalActionPriority.Action(cost,ranged,area,control,
                protection,recovery,guard,offense));
    }

    /** Only a completed world operation spends native fatigue and advances checkpoints. */
    public static boolean tryCast(HunterEntity hunter, PowerCatalog.Ability ability) {
        if (hunter == null || ability == null
                || PowerCatalog.get().abilities().get(ability.id()) != ability
                || !(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !CASTING.add(hunter)) return false;
        try {
            return performCast(hunter, ability);
        } finally {
            // Outgoing damage can synchronously trigger another guard/counterattack. Keep its
            // earned energy, but never enter a second cast before this one's resource commit.
            CASTING.remove(hunter);
        }
    }

    private static boolean performCast(HunterEntity hunter, PowerCatalog.Ability ability) {
        NativePowerStorage.ensure(hunter);
        if (!eligible(hunter)) return false;
        var level = (ServerLevel) hunter.level();
        SocietyHunterProfile profile = profile(hunter);
        NativePowerState state = NativePowerStorage.state(hunter).orElseThrow();
        if (!canUseAbility(hunter, ability) || !supported(hunter, ability)
                || !validTarget(hunter, hunter.getTarget())
                || !PowerCombat.hasLoadedLineOfSight(hunter, hunter.getTarget())
                || !useful(hunter, ability)) return false;
        var tag = hunter.getPersistentData();
        // Native applyProfile initializes this resource before the decision seam.
        if (!tag.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED)) return false;
        long now = level.getServer().overworld().getGameTime();
        long nativeNow = level.getGameTime();
        if (!state.ready(ability.id(), now)
                || nativeNow < nativeReadyAt(tag, Long.MAX_VALUE)) return false;
        int fatigue = nativeFatigue(tag, -1);
        int cost = fatigueCost(profile, ability.cost());
        if (fatigue < 0 || fatigue > 100 || cost <= 0 || cost > 100 - fatigue) return false;
        int delay = globalDelay(profile);
        NativePowerState next = state.afterCast(ability.id(), now, cooldown(ability), delay);
        if (!PowerEngine.execute(hunter, ability)) return false;

        // Damage callbacks can retire/kill a character or replace/remove its record. Pay only
        // the still-registered identity; a completed effect must not launch a native fallback
        // or create a fresh power record when its original owner has disappeared.
        SocietyHunterProfile currentProfile = profile(hunter);
        var owner = currentProfile == null ? null : (NativeGrowthCarrier) (Object) currentProfile;
        var latest = owner == null ? null : owner.hg$getPowers();
        if (currentProfile == null || !currentProfile.hunterId.equals(state.hunterId())
                || latest == null || !latest.hunterId().equals(state.hunterId())
                || !latest.familyId().equals(state.familyId()) || owner.hg$getPendingPowers() != null
                || owner.hg$getQuarantinedPowers() != null || owner.hg$getGrowth() == null
                || owner.hg$getQuarantinedGrowth() != null) {
            PowerCombat.clear(hunter);
            return true;
        }

        // Keep synchronous native progression/counter expenditure instead of overwriting it
        // with the snapshot taken before the outgoing world operation.
        next = new NativePowerState(next.hunterId(), next.familyId(), next.globalReadyAt(), next.readyAt(),
                PowerMastery.max(next.earnedMastery(), latest.earnedMastery())).observeMastery(currentProfile.level);
        int committedFatigue = Math.min(100, nativeFatigue(tag, fatigue) + cost);
        long committedReadyAt = Math.max(nativeReadyAt(tag, 0), saturatingAdd(nativeNow, delay));

        tag.putInt(HunterCombatAIManager.TAG_FATIGUE, committedFatigue);
        tag.putLong(HunterCombatAIManager.TAG_GLOBAL_READY, committedReadyAt);
        tag.putString(HunterCombatAIManager.TAG_LAST_SKILL, CUSTOM_SKILL_PREFIX + ability.id());
        currentProfile.combatFatigue = committedFatigue;
        currentProfile.combatSkillsUsed = saturatingAdd(currentProfile.combatSkillsUsed, 1);
        if (ability.cost().equals("HIGH") || ability.cost().equals("APEX")) {
            currentProfile.combatMajorSkillsUsed = saturatingAdd(currentProfile.combatMajorSkillsUsed, 1);
        }
        NativePowerStorage.setState(hunter, next);
        if (eligible(hunter)) HunterEquipmentManager.triggerCombat(hunter);
        else PowerCombat.clear(hunter);
        return true;
    }

    private static int nativeFatigue(CompoundTag tag, int fallback) {
        if (!tag.contains(HunterCombatAIManager.TAG_FATIGUE, Tag.TAG_INT)) return fallback;
        int value = tag.getInt(HunterCombatAIManager.TAG_FATIGUE);
        return value >= 0 && value <= 100 ? value : fallback;
    }

    private static long nativeReadyAt(CompoundTag tag, long fallback) {
        if (!tag.contains(HunterCombatAIManager.TAG_GLOBAL_READY, Tag.TAG_LONG)) return fallback;
        long value = tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
        return value >= 0 ? value : fallback;
    }

    private static boolean supported(HunterEntity hunter, PowerCatalog.Ability ability) {
        return ability.steps().stream().noneMatch(step ->
                step.type() == PowerCatalog.Operator.KINETIC_RELEASE && PowerCombat.kineticEnergy(hunter) < 1);
    }

    private static boolean useful(HunterEntity hunter, PowerCatalog.Ability ability) {
        double distance = hunter.distanceTo(hunter.getTarget());
        for (PowerCatalog.Step step : ability.steps()) {
            double range = switch (step.type()) {
                case PROJECTILE, FORMATION -> Math.min(32,
                        step.number("speed", 1) * step.number("lifetime", 60));
                case BEAM -> step.number("range", 24);
                case CHAIN -> step.number("range", 18);
                case KINETIC_RELEASE -> step.number("range", 5.5);
                case DEBUFF -> step.number("range", 12);
                case CONTROL -> step.text("mode","").equals("sense")?step.number("radius",16):step.number("range",14);
                case AREA_ATTACK, DOMAIN -> step.number("radius", 5);
                case TELEPORT, DASH, PORTAL -> 32;
                default -> 16;
            };
            if (distance > Math.max(1, Math.min(32, range))) return false;
            if (step.type() == PowerCatalog.Operator.TELEPORT
                    && (hunter.isPassenger() || distance <= step.number("range", 6) + 2
                    || !nativeIntentAllowsAdvance(hunter))) return false;
            if((step.type()==PowerCatalog.Operator.DASH||step.type()==PowerCatalog.Operator.PORTAL
                    ||step.type()==PowerCatalog.Operator.CONTROL&&step.text("mode","").equals("blink_strike"))
                    &&(hunter.isPassenger()||!nativeIntentAllowsAdvance(hunter)))return false;
        }
        return true;
    }

    /**
     * Shortcut currently advances toward the enemy. It may help only a native frontline
     * approach, never replace native cover, healer spacing, retreat or evasive navigation.
     * A stale/missing intent waits for the existing tactical goal to choose a fresh one.
     */
    private static boolean nativeIntentAllowsAdvance(HunterEntity hunter) {
        SocietyHunterProfile profile = profile(hunter);
        if (profile == null || hunter.getTarget() == null) return false;
        String role = profile.hunterClass == null ? "fighter" : profile.hunterClass.toLowerCase(Locale.ROOT);
        if (!role.equals("fighter") && !role.equals("assassin") && !role.equals("tanker")) return false;
        CompoundTag tag = hunter.getPersistentData();
        if (!tag.getString(HunterCombatMovementManager.TAG_TARGET_ID).equals(hunter.getTarget().getUUID().toString())
                || !tag.contains(HunterCombatMovementManager.TAG_INTENT_UNTIL, Tag.TAG_LONG)
                || tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL) <= hunter.level().getGameTime()) return false;
        String intent = tag.getString(HunterCombatMovementManager.TAG_INTENT);
        return intent.equals(HunterCombatMovementManager.Intent.CHASE.name())
                || intent.equals(HunterCombatMovementManager.Intent.ENGAGE.name());
    }
    public static boolean mayAdvance(HunterEntity hunter){return eligible(hunter)&&nativeIntentAllowsAdvance(hunter);}

    /** Provisional v1 weights map catalog cost bands to the native 0..100 fatigue scale. */
    private static int fatigueCost(SocietyHunterProfile profile, String band) {
        int base = switch (band) {
            case "NOMINAL" -> 4;
            case "LOW" -> 8;
            case "MEDIUM" -> 16;
            case "HIGH" -> 28;
            case "APEX" -> 44;
            default -> 0;
        };
        if (base == 0) return 0;
        int rank = Math.max(1, Math.min(6, HunterProgressionRules.rankScore(profile.rank)));
        int mastery = Math.max(1, Math.min(100, profile.level));
        return Math.max(2, (int) Math.ceil(base * (1.20 - .08 * (rank - 1))
                * (1 - .001 * (mastery - 1))));
    }

    private static int globalDelay(SocietyHunterProfile profile) {
        int rank = Math.max(1, Math.min(6, HunterProgressionRules.rankScore(profile.rank)));
        int[] delays = {110, 90, 75, 60, 45, 30};
        int mastery = Math.max(1, Math.min(100, profile.level));
        return Math.max(20, (int) Math.ceil(delays[rank - 1] * (1 - (mastery - 1) / 800.0)));
    }

    private static int cooldown(PowerCatalog.Ability ability) {
        return Math.max(50, ability.cooldown());
    }

    private static long lastUse(NativePowerState state, PowerCatalog.Ability ability) {
        Long ready = state.readyAt().get(ability.id());
        return ready == null ? Long.MIN_VALUE : Math.max(0, ready - cooldown(ability));
    }

    private static long saturatingAdd(long value, int amount) {
        return value > Long.MAX_VALUE - amount ? Long.MAX_VALUE : value + amount;
    }

    private static SocietyHunterProfile profile(HunterEntity hunter) {
        if (!isManaged(hunter) || !(hunter.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread()) return null;
        HunterSocietySavedData data = HunterSocietySavedData.get(level.getServer().overworld());
        return HunterPresenceManager.profileFor(data, hunter);
    }
}
