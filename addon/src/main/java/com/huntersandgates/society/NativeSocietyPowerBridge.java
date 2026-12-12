package com.huntersandgates.society;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;

import com.huntersandgates.platform.HumanPotential;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.raid.NativeTacticalReadiness;
import com.huntersandgates.society.raid.TacticalActionPriority;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.MageCombatHelper;

/** Optional native adapter: one character, one native fatigue pool and shared action pacing. */
public final class NativeSocietyPowerBridge {
    private static final String CUSTOM_SKILL_PREFIX = "huntersgates:";
    private static final int MAX_ABILITIES_PER_FAMILY = PowerCatalog.MAX_ABILITIES_PER_FAMILY;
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
    public static String hunterClass(HunterEntity hunter) {
        var value=profile(hunter);return value==null||value.hunterClass==null?"":value.hunterClass;
    }

    /** Queries never assign a family or potential. Enrollment is an explicit mutation. */
    public static Optional<PowerFamily> family(HunterEntity hunter) {
        return isManaged(hunter) ? com.huntersandgates.classes.HunterClassAccess.primaryFamily(hunter)
                .flatMap(PowerFamily::fromId) : Optional.empty();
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
        return effectiveMastery(hunter,state.familyId());
    }

    public static Optional<com.huntersandgates.progression.PowerPortfolio> portfolio(HunterEntity hunter){
        var state=NativePowerStorage.state(hunter).orElse(null);if(state==null)return Optional.empty();
        var advanced=com.huntersandgates.classes.HunterAdvancements.definition(hunter);
        // Ordinary class queries preserve archived state and never manufacture
        // a family portfolio or starter mastery from a compatibility cache key.
        if(advanced.isEmpty())return Optional.of(state.portfolio());
        if(state.portfolio().families().isEmpty()){
            var value=com.huntersandgates.progression.PowerPortfolio.EMPTY.acquire(state.familyId());
            value=value.progress(state.familyId(),com.huntersandgates.progression.FamilyProgress.BEGINNER.preserveLegacy(
                    state.earnedMastery(),com.huntersandgates.progression.PowerLegacy.starterIds(state.familyId())));
            NativePowerStorage.setState(hunter,state.withPortfolio(value));state=NativePowerStorage.state(hunter).orElseThrow();
        }
        var previous=state.portfolio();
        if(advanced.isPresent()){
            var next=com.huntersandgates.classes.HunterAdvancements.certify(previous,advanced.get());
            if(next!=previous){NativePowerStorage.setState(hunter,state.withPortfolio(next));return Optional.of(next);}
        }
        return Optional.of(previous);
    }
    public static Optional<PowerMastery> maximumMastery(HunterEntity hunter,String family){
        var profile=profile(hunter);if(profile==null||!NativePowerStorage.eligible(hunter)||!PowerPolicyServer.healthy(hunter.getServer()))return Optional.empty();
        var carrier=(NativeGrowthCarrier)(Object)profile;
        return Optional.of(PowerPolicyServer.policy(hunter.getServer()).npcMasteryFor(family)
                .effective(PowerMastery.TRANSCENDENT,carrier.hg$getGrowth().nativeMasteryPotential()));
    }
    public static Optional<PowerMastery> effectiveMastery(HunterEntity hunter,String family){
        if(com.huntersandgates.classes.HunterAdvancements.definition(hunter).isEmpty()){
            // Ordinary native classes intentionally have no family portfolio.
            // The decision adapter still needs a read-only native level/cap
            // projection for their permitted class techniques.
            var profile=profile(hunter);
            boolean ownClass=com.huntersandgates.classes.HunterClassAccess.role(hunter).stream()
                    .flatMap(role->role.skills().stream()).map(id->PowerCatalog.get().abilities().get(id))
                    .anyMatch(ability->ability!=null&&ability.family().equals(family));
            if(profile==null||!ownClass)return Optional.empty();
            return maximumMastery(hunter,family).map(cap->PowerMastery.min(PowerMastery.fromNativeLevel(profile.level),cap));
        }
        var progress=portfolio(hunter).map(p->p.families().get(family));
        return progress.flatMap(p->maximumMastery(hunter,family).map(cap->PowerMastery.min(p.earned(),cap)));
    }
    public static boolean updatePortfolio(HunterEntity hunter,long expected,com.huntersandgates.progression.PowerPortfolio next){
        var state=NativePowerStorage.state(hunter).orElse(null);
        if(state==null||state.portfolio().revision()!=expected||next.revision()<=expected||!next.primary().equals(state.familyId()))return false;
        var previous=state.portfolio();if(!next.preserves(previous))return false;
        var holder=com.huntersandgates.policy.PowerHolder.nativeHunter(state.hunterId());
        var owned=PowerPolicyServer.ownedFamilies(hunter.getServer(),holder);
        if(next.families().keySet().stream().anyMatch(f->!previous.owns(f)&&!owned.contains(f)))return false;
        for(var entry:previous.families().entrySet()){
            var value=next.families().get(entry.getKey());var old=entry.getValue();
            if(value.earned().ordinal()<old.earned().ordinal()||!value.completed().containsAll(old.completed())||!value.legacyAbilities().containsAll(old.legacyAbilities()))return false;
        }
        NativePowerStorage.setState(hunter,state.withPortfolio(next));return true;
    }

    public static boolean canUseAbility(HunterEntity hunter, PowerCatalog.Ability ability) {
        if(ability==null||PowerCatalog.get().abilities().get(ability.id())!=ability||!eligible(hunter)
                ||!com.huntersandgates.classes.HunterClassAccess.permits(hunter,ability.id()))return false;
        // The original class kit has no independent family progression. An
        // earned job is different: its retained techniques still obey the
        // actual family's NPC cap, including old awakening-tier techniques.
        if(com.huntersandgates.classes.HunterClassAccess.role(hunter).filter(role->role.permits(ability.id())).isPresent())return true;
        return effectiveMastery(hunter,ability.family()).filter(stage->stage.ordinal()>=ability.requiredMastery().ordinal()).isPresent()
                ||com.huntersandgates.progression.PowerProgression.legacyAbility(hunter,ability.id())
                    &&maximumMastery(hunter,ability.family()).filter(stage->stage.ordinal()>=ability.requiredMastery().ordinal()).isPresent();
    }



    public static Optional<PowerMastery> masteryForBorrow(HunterEntity hunter,String family){
        var profile=profile(hunter);if(profile==null||!eligible(hunter)||!PowerPolicyServer.healthy(hunter.getServer()))return Optional.empty();
        var carrier=(NativeGrowthCarrier)(Object)profile;
        return mastery(hunter).map(own->PowerMastery.min(own,PowerPolicyServer.policy(hunter.getServer()).npcMasteryFor(family)
                .effective(carrier.hg$getPowers().earnedMastery(),carrier.hg$getGrowth().nativeMasteryPotential())));
    }
    public static boolean canUseAbilityAtDeath(HunterEntity hunter,PowerCatalog.Ability ability){
        if(ability==null||PowerCatalog.get().abilities().get(ability.id())!=ability||!lifecycleEligible(hunter,true)
                ||!com.huntersandgates.platform.PowerEvolution.canUse(hunter,ability))return false;
        var progress=portfolio(hunter).map(p->p.families().get(ability.family())).orElse(null);if(progress==null)return false;
        return effectiveMastery(hunter,ability.family()).filter(stage->stage.ordinal()>=ability.requiredMastery().ordinal()).isPresent()
                ||progress.legacyAbilities().contains(ability.id())&&maximumMastery(hunter,ability.family()).filter(stage->stage.ordinal()>=ability.requiredMastery().ordinal()).isPresent();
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
        // Preserve native emergency recovery and confirmed guard priorities, then
        // use bounded tactical utility before the original least-recently-used tie break.
        Comparator<PowerCatalog.Ability> priority=Comparator.comparingInt(
                (PowerCatalog.Ability ability)->tacticalPriority(hunter,ability)).reversed();
        if(situation!=null)priority=priority.thenComparing(
                Comparator.comparingInt((PowerCatalog.Ability ability)->tacticalScore(profile,situation,ability)).reversed());
        List<PowerCatalog.Ability> choices = com.huntersandgates.classes.HunterClassAccess.skills(hunter).stream()
                .filter(ability -> state.ready(ability.id(), now) && canUseAbility(hunter, ability))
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
        boolean area=com.huntersandgates.classes.HunterClassAccess.skills(hunter).stream().anyMatch(a->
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
                (int)Math.clamp(Math.round(hunter.distanceTo(target)),0,64),count,PowerCombat.kineticEnergy(hunter)>=1);
    }

    private static int healthPercent(LivingEntity entity){
        if(!Float.isFinite(entity.getHealth())||!Float.isFinite(entity.getMaxHealth())||entity.getMaxHealth()<=0)return 100;
        return Math.clamp(Math.round(entity.getHealth()*100/entity.getMaxHealth()),0,100);
    }

    private static int tacticalScore(SocietyHunterProfile profile,TacticalActionPriority.Situation situation,PowerCatalog.Ability ability){
        boolean ranged=false,area=false,control=false,protection=false,recovery=recoveryAbility(ability),guard=false,offense=false;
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

    private static int tacticalPriority(HunterEntity hunter,PowerCatalog.Ability ability){
        if(ability.steps().stream().anyMatch(step->step.type()==PowerCatalog.Operator.KINETIC_RELEASE)
                &&PowerCombat.kineticEnergy(hunter)>=1)return 100;
        if(hunter.getHealth()<hunter.getMaxHealth()*.5&&recoveryAbility(ability))return 200;
        return 0;
    }

    private static boolean recoveryAbility(PowerCatalog.Ability ability){
        return ability.steps().stream().anyMatch(step->step.type()==PowerCatalog.Operator.HEAL
                ||step.type()==PowerCatalog.Operator.FIELD_ACTION&&step.text("mode","").equals("warmth_transfer")
                ||step.type()==PowerCatalog.Operator.SUMMON&&step.text("mode","").equals("healer")
                ||(step.type()==PowerCatalog.Operator.AURA||step.type()==PowerCatalog.Operator.TRANSFORMATION)
                    &&step.number("heal",0)>0);
    }

    /** Existing per-second entity hook, same native fatigue/deadlines; no independent combat scheduler. */
    public static void tickRecovery(HunterEntity hunter){
        if(!eligible(hunter)||hunter.getTarget()!=null||hunter.getHealth()>=hunter.getMaxHealth()*.65)return;
        for(var ability:com.huntersandgates.classes.HunterClassAccess.skills(hunter))
            if(recoveryAbility(ability)&&tryCast(hunter,ability))return;
    }

    /** Only a completed world operation spends native fatigue and advances checkpoints. */
    public static boolean tryCast(HunterEntity hunter, PowerCatalog.Ability ability) {
        if (hunter == null || ability == null
                || PowerCatalog.get().abilities().get(ability.id()) != ability
                || !(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !CASTING.add(hunter)) return false;
        try {
            return com.huntersandgates.power.NativeCastCommits.managedCast(hunter,ability,profile(hunter),()->performCast(hunter,ability));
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
        boolean recovery=hunter.getTarget()==null&&hunter.getHealth()<hunter.getMaxHealth()*.65&&recoveryAbility(ability);
        if (!canUseAbility(hunter, ability) || !supported(hunter, ability)
                ||!recovery&&(!validTarget(hunter,hunter.getTarget())
                    ||!PowerCombat.hasLoadedLineOfSight(hunter,hunter.getTarget())||!useful(hunter,ability))) return false;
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
                latest.portfolio().families().isEmpty()?PowerMastery.max(next.earnedMastery(),latest.earnedMastery()):latest.earnedMastery(),latest.portfolio()).observeMastery(currentProfile.level);
        boolean funded=com.huntersandgates.power.NativeCastCommits.funded(ability);
        int beforeCommitFatigue=nativeFatigue(tag,funded?-1:fatigue);
        if(funded){
            // Only this opt-in path changes admission: re-read the same real owner,
            // native resource/cadence and cost after all synchronous join callbacks.
            if(currentProfile!=profile||!eligible(hunter)||!canUseAbility(hunter,ability)||!supported(hunter,ability)
                    ||!tag.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED)
                    ||!latest.ready(ability.id(),now)||nativeNow<nativeReadyAt(tag,Long.MAX_VALUE)
                    ||!recovery&&(!validTarget(hunter,hunter.getTarget())
                        ||!PowerCombat.hasLoadedLineOfSight(hunter,hunter.getTarget())||!useful(hunter,ability)))return false;
            cost=fatigueCost(currentProfile,ability.cost());
            if(beforeCommitFatigue<0||cost<=0||cost>100-beforeCommitFatigue
                    ||!com.huntersandgates.power.NativeCastCommits.managedBeforePayment(hunter,ability,currentProfile))return false;
            delay=globalDelay(currentProfile);
            next=latest.afterCast(ability.id(),now,cooldown(ability),delay).observeMastery(currentProfile.level);
        }
        int committedFatigue = Math.min(100, beforeCommitFatigue + cost);
        long committedReadyAt = Math.max(nativeReadyAt(tag, 0), saturatingAdd(nativeNow, delay));

        tag.putInt(HunterCombatAIManager.TAG_FATIGUE, committedFatigue);
        if(funded)currentProfile.combatFatigue = committedFatigue;
        if(funded&&!com.huntersandgates.power.NativeCastCommits.managedFundedPaid(hunter,ability,currentProfile,
                committedFatigue-beforeCommitFatigue)){
            // A late invalidation retains the native debit, never a refund or a
            // fabricated cadence/counter commit. Only the pending source is retired.
            HunterSocietySavedData.get(level.getServer().overworld()).setDirty();return false;
        }
        tag.putLong(HunterCombatAIManager.TAG_GLOBAL_READY, committedReadyAt);
        tag.putString(HunterCombatAIManager.TAG_LAST_SKILL, CUSTOM_SKILL_PREFIX + ability.id());
        if(!funded)currentProfile.combatFatigue = committedFatigue;
        currentProfile.combatSkillsUsed = saturatingAdd(currentProfile.combatSkillsUsed, 1);
        if (ability.cost().equals("HIGH") || ability.cost().equals("APEX")) {
            currentProfile.combatMajorSkillsUsed = saturatingAdd(currentProfile.combatMajorSkillsUsed, 1);
        }
        NativePowerStorage.setState(hunter, next);
        if (eligible(hunter)) HunterEquipmentManager.triggerCombat(hunter);
        else PowerCombat.clear(hunter);
        if(committedFatigue-beforeCommitFatigue==cost)
            com.huntersandgates.power.NativeCastCommits.managedCommitted(hunter,ability,currentProfile,cost);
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
        if(ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.EXTENSION
                &&!com.huntersandgates.platform.extensions.FamilyModules.npcUseful(hunter,ability.family(),s)))return false;
        if(ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.SUMMON&&s.text("mode","").equals("healer"))
                &&com.huntersandgates.platform.PowerTargets.allies(hunter,6).stream().noneMatch(a->a.getHealth()<a.getMaxHealth()*.9))return false;
        for(var step:ability.steps())if(step.type()==PowerCatalog.Operator.FORMATION){
            if(step.text("behavior","").equals("arsenal_recall")&&hunter.level().getEntitiesOfClass(
                    com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity.class,hunter.getBoundingBox().inflate(64),
                    f->f.ownedBy(hunter)&&f.recalls()==0).isEmpty())return false;
            if(step.text("behavior","").equals("armament")&&java.util.Set.of("guard","parry","citadel").contains(step.text("mode",""))
                    &&hunter.distanceToSqr(hunter.getTarget())>64
                    &&hunter.level().getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class,hunter.getBoundingBox().inflate(8),
                        p->p.getOwner()instanceof LivingEntity owner&&validTarget(hunter,owner)).isEmpty())return false;
        }
        double distance = hunter.distanceTo(hunter.getTarget());
        double dashReach=0;
        for (PowerCatalog.Step step : ability.steps()) {
            double range = switch (step.type()) {
                case PROJECTILE -> Math.min(32,step.number("speed",1)*step.number("lifetime",60));
                case FORMATION -> step.text("behavior","").equals("armament")?step.number("range",24)
                        :Math.min(32,step.number("speed",1)*step.number("lifetime",60));
                case BEAM -> step.number("range", 24);
                case CHAIN -> step.number("range", 18);
                case KINETIC_RELEASE -> step.number("range", 5.5);
                case DEBUFF -> step.number("range", 12);
                case CONTROL -> step.text("mode","").equals("sense")?step.number("radius",16):step.number("range",14);
                case AREA_ATTACK, DOMAIN -> step.number("radius", 5);
                case TELEPORT, DASH, PORTAL -> 32;
                default -> 16;
            };
            double effectDistance=step.type()==PowerCatalog.Operator.AREA_ATTACK?Math.max(0,distance-dashReach):distance;
            if (effectDistance > Math.max(1, Math.min(32, range))) return false;
            if (step.type() == PowerCatalog.Operator.TELEPORT
                    && (hunter.isPassenger() || distance <= step.number("range", 6) + 2
                    || !nativeIntentAllowsAdvance(hunter))) return false;
            if(step.type()==PowerCatalog.Operator.DASH&&(hunter.isPassenger()
                    ||(rangerSlipstream(hunter,ability.id())?classDashMotion(hunter,ability.id()).isEmpty():!nativeIntentAllowsAdvance(hunter))))return false;
            if((step.type()==PowerCatalog.Operator.PORTAL
                    ||step.type()==PowerCatalog.Operator.CONTROL&&step.text("mode","").equals("blink_strike"))
                    &&(hunter.isPassenger()||!nativeIntentAllowsAdvance(hunter)))return false;
            if(step.type()==PowerCatalog.Operator.DASH)dashReach+=Math.min(step.number("range",7),step.number("duration_ticks",6)*Math.min(1.5,step.number("speed",1.2)));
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
    private static boolean rangerSlipstream(HunterEntity hunter,String ability){
        return "wind_2".equals(ability)&&com.huntersandgates.classes.HunterClassAccess.role(hunter)
                .filter(role->role==com.huntersandgates.classes.HunterRole.RANGER).isPresent();
    }
    /** Slipstream follows the native Ranger's CURRENT movement decision. It
     * cannot turn cover/observation into a forward blink or invent a destination. */
    public static Optional<Vec3> classDashMotion(HunterEntity hunter,String ability){
        if(!rangerSlipstream(hunter,ability)||!eligible(hunter)||hunter.isPassenger()
                ||hunter.getTarget()==null||!validTarget(hunter,hunter.getTarget()))return Optional.empty();
        var tag=hunter.getPersistentData();
        if(!tag.getString(HunterCombatMovementManager.TAG_TARGET_ID).equals(hunter.getTarget().getUUID().toString())
                ||!tag.contains(HunterCombatMovementManager.TAG_INTENT_UNTIL,Tag.TAG_LONG)
                ||tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL)<=hunter.level().getGameTime()
                ||!java.util.Set.of("CHASE","ENGAGE","STRAFE","FLANK","REPOSITION","RETREAT","DODGE_LEFT","DODGE_RIGHT","BACKSTEP")
                    .contains(tag.getString(HunterCombatMovementManager.TAG_INTENT))
                ||!tag.contains(HunterCombatMovementManager.TAG_DEST_X,Tag.TAG_DOUBLE)
                ||!tag.contains(HunterCombatMovementManager.TAG_DEST_Y,Tag.TAG_DOUBLE)
                ||!tag.contains(HunterCombatMovementManager.TAG_DEST_Z,Tag.TAG_DOUBLE))return Optional.empty();
        double x=tag.getDouble(HunterCombatMovementManager.TAG_DEST_X),y=tag.getDouble(HunterCombatMovementManager.TAG_DEST_Y),z=tag.getDouble(HunterCombatMovementManager.TAG_DEST_Z);
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(y-hunter.getY())>4)return Optional.empty();
        Vec3 delta=new Vec3(x-hunter.getX(),0,z-hunter.getZ());
        return delta.lengthSqr()<.01||delta.lengthSqr()>4096?Optional.empty():Optional.of(delta.normalize());
    }
    public static boolean mayAdvance(HunterEntity hunter){return eligible(hunter)&&nativeIntentAllowsAdvance(hunter);}

    /** Upkeep belongs to an existing native action's construct, not another Hunter decision scheduler. */
    public static boolean sustain(HunterEntity hunter,String abilityId,int reserve){
        var ability=PowerCatalog.get().abilities().get(abilityId);
        if(reserve<0||reserve>90||!com.huntersandgates.platform.PowerSustain.supportsUpkeep(ability)||!canUseAbility(hunter,ability))return false;
        var owner=profile(hunter);if(owner==null)return false;var tag=hunter.getPersistentData();int current=nativeFatigue(tag,-1),cost=fatigueCost(owner,"NOMINAL");
        if(current<0||cost<=0||current+cost>100-reserve)return false;
        tag.putInt(HunterCombatAIManager.TAG_FATIGUE,current+cost);owner.combatFatigue=current+cost;
        HunterSocietySavedData.get(hunter.getServer().overworld()).setDirty();return true;
    }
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
