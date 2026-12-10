package com.huntersandgates.society;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;

import com.huntersandgates.monarch.MonarchAuthorityProof;
import com.huntersandgates.monarch.MonarchTechniques;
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
        return effectiveMastery(hunter,state.familyId());
    }

    public static Optional<com.huntersandgates.progression.PowerPortfolio> portfolio(HunterEntity hunter){
        var state=NativePowerStorage.state(hunter).orElse(null);if(state==null)return Optional.empty();
        if(state.portfolio().families().isEmpty()){
            var value=com.huntersandgates.progression.PowerPortfolio.EMPTY.acquire(state.familyId());
            value=value.progress(state.familyId(),com.huntersandgates.progression.FamilyProgress.BEGINNER.preserveLegacy(
                    state.earnedMastery(),com.huntersandgates.progression.PowerLegacy.starterIds(state.familyId())));
            NativePowerStorage.setState(hunter,state.withPortfolio(value));state=NativePowerStorage.state(hunter).orElseThrow();
        }
        return Optional.of(state.portfolio());
    }
    public static Optional<PowerMastery> maximumMastery(HunterEntity hunter,String family){
        var profile=profile(hunter);if(profile==null||!NativePowerStorage.eligible(hunter)||!PowerPolicyServer.healthy(hunter.getServer()))return Optional.empty();
        var carrier=(NativeGrowthCarrier)(Object)profile;
        return Optional.of(PowerPolicyServer.policy(hunter.getServer()).npcMasteryFor(family)
                .effective(PowerMastery.TRANSCENDENT,carrier.hg$getGrowth().nativeMasteryPotential()));
    }
    public static Optional<PowerMastery> effectiveMastery(HunterEntity hunter,String family){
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
        if (ability == null || PowerCatalog.get().abilities().get(ability.id()) != ability || !eligible(hunter)) return false;
        if(!com.huntersandgates.platform.PowerEvolution.canUse(hunter,ability))return false;
        var progress=portfolio(hunter).map(p->p.families().get(ability.family())).orElse(null);
        if(progress==null)return false;
        return effectiveMastery(hunter,ability.family()).filter(stage->stage.ordinal()>=ability.requiredMastery().ordinal()).isPresent()
                ||progress.legacyAbilities().contains(ability.id())&&maximumMastery(hunter,ability.family())
                    .filter(stage->stage.ordinal()>=ability.requiredMastery().ordinal()).isPresent();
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

    /** Authenticate the loaded runtime body before extending its owner's native alliance. */
    public static boolean alliedOwnedSummon(HunterEntity hunter, LivingEntity target) {
        if (!isManaged(hunter) || target == null || target.level() != hunter.level()
                || !target.isAlive() || target.isRemoved()
                || !target.getPersistentData().getBoolean("huntersgates_temporary_summon")
                || !(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return false;
        java.util.UUID ownerId;
        try { ownerId = java.util.UUID.fromString(target.getPersistentData().getString("huntersgates_summoner")); }
        catch (IllegalArgumentException invalid) { return false; }
        var owner = level.getEntity(ownerId);
        return owner instanceof LivingEntity living && (living == hunter || allied(hunter, living))
                && com.huntersandgates.platform.PowerRuntime.liveOwnedSummons(living).contains(target);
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

    /** Native utility keeps its support/escape priorities. In a personal trial,
     * its selected defensive turn can use the currently required owned guard. */
    public static boolean replaceNativeOffense(HunterEntity hunter, HunterSkillLibrary.Skill skill) {
        if (skill == null) return false;
        return switch (skill.kind()) {
            case STRIKE, HEAVY_STRIKE, DASH_STRIKE, RANGED, AOE, CONTROL, ULTIMATE -> tickCombat(hunter);
            case DEFENSE -> replacePersonalTrialGuard(hunter);
            case HEAL, GROUP_HEAL, TAUNT, BUFF, STEALTH, ESCAPE -> false;
        };
    }

    private static boolean replacePersonalTrialGuard(HunterEntity hunter){
        if(!com.huntersandgates.monarch.MonarchSoloTrials.active(hunter))return false;
        var plan=com.huntersandgates.monarch.MonarchAuthorityTrials.npcCastPlan(hunter);
        var id=plan.preferredAbility().orElse("");
        var ability=PowerCatalog.get().abilities().get(id);
        if(ability==null||!java.util.Set.of("adaptation_1",MonarchTechniques.IRON_REBUKE,MonarchTechniques.JUDGMENT_MANIFESTATION).contains(id)
                &&ability.steps().stream().noneMatch(step->step.type()==PowerCatalog.Operator.BARRIER
                    ||step.type()==PowerCatalog.Operator.AUTOMATIC_DEFENSE
                    ||step.type()==PowerCatalog.Operator.TRANSFORMATION&&step.number("armor",0)>0))return false;
        // Original native defense remains the fallback on any declined gate.
        // The actual paid source must still absorb/intercept harm to earn proof.
        return ability!=null&&canUseAbility(hunter,ability)&&allowsAuthorityBudget(hunter,ability,plan)&&tryCast(hunter,ability);
    }

    /** Reserve only a live trial's next accessible paid action against unrelated native offense. */
    public static boolean allowsNativeSkill(HunterEntity hunter, HunterSkillLibrary.Skill skill, int nativeCost) {
        if (skill == null || !eligible(hunter)) return true;
        if(com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalDefense(hunter)
                ||com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalColony(hunter)
                ||com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalBoundary(hunter))switch(skill.kind()){
            case STRIKE,HEAVY_STRIKE,DASH_STRIKE,RANGED,AOE,CONTROL,ULTIMATE -> { return false; }
            default -> { }
        }
        switch (skill.kind()) {
            case HEAL, GROUP_HEAL, STEALTH, ESCAPE -> { return true; }
            case DEFENSE, BUFF -> {
                if(!com.huntersandgates.monarch.MonarchSoloTrials.active(hunter)
                        ||healthPercent(hunter)<=50)return true;
            }
            default -> { }
        }
        if(skill.kind()==HunterSkillLibrary.Kind.TAUNT
                &&(!com.huntersandgates.monarch.MonarchSoloTrials.active(hunter)||healthPercent(hunter)<=50)
                &&nativeTauntProtectsParty(hunter))return true;
        if(com.huntersandgates.monarch.MonarchAuthorityTrials.paidNativeWeaponAwaitingHit(hunter)){
            switch(skill.kind()){case DEFENSE,BUFF,TAUNT->{return false;}default->{}}
            // A real weapon hit must not spend a following independent paid
            // action's reserve. The current form is already paid, so only its
            // actual outstanding follow-up is reserved here, never charged twice.
            if(!com.huntersandgates.monarch.MonarchAuthorityTrials.paidManifestationAwaitingHit(hunter))return true;
            var paidPlan=com.huntersandgates.monarch.MonarchAuthorityTrials.npcCastPlan(hunter);
            var paidForm=com.huntersandgates.monarch.MonarchAuthorityTrials.requiredManifestedHit(hunter)
                    .map(PowerCatalog.get().abilities()::get).orElse(null);
            var paidProfile=profile(hunter);
            if(paidForm==null||paidProfile==null)return true;
            int remaining=authorityFollowUpCost(hunter,paidPlan,paidProfile,paidForm);
            return remaining==0||paidPlan.allowsNativeOffense(nativeFatigue(hunter.getPersistentData(),-1),nativeCost,remaining);
        }
        var plan = com.huntersandgates.monarch.MonarchAuthorityTrials.npcCastPlan(hunter);
        var preferred = plan.budgetAbility().map(PowerCatalog.get().abilities()::get).orElse(null);
        if (preferred == null || !canUseAbility(hunter, preferred)) return true;
        var currentProfile = profile(hunter);
        int currentCost=currentProfile==null?0:fatigueCost(currentProfile,preferred.cost());
        int followUpCost=currentProfile==null?0:authorityFollowUpCost(hunter,plan,currentProfile,preferred);
        return currentProfile != null && plan.allowsNativeOffense(
                nativeFatigue(hunter.getPersistentData(), -1), nativeCost,
                currentCost+followUpCost+authorityMovementAllowance(plan,currentProfile,currentCost,followUpCost)
                    +manifestationExecutionCost(hunter,currentProfile,preferred));
    }

    /** A healthy actor can walk toward an offensive destination while recovering
     * its live trial's paid action. Native defensive/support movement wins. */
    public static boolean prefersAuthorityWalk(HunterEntity hunter, HunterCombatMovementManager.Intent intent) {
        if (!eligible(hunter) || healthPercent(hunter) <= 50 || intent == null) return false;
        switch (intent) {
            case ENGAGE, CHASE, PROBE, STRAFE, FLANK, HOLD_DISTANCE -> { }
            default -> { return false; }
        }
        var plan = com.huntersandgates.monarch.MonarchAuthorityTrials.npcCastPlan(hunter);
        var preferred = plan.budgetAbility().map(PowerCatalog.get().abilities()::get).orElse(null);
        var currentProfile = profile(hunter);
        if (preferred == null || currentProfile == null || !canUseAbility(hunter, preferred)) return false;
        // A healthy Mage can keep its original backline destination at a walk
        // while already safely spaced. Close threats and all evasive/support
        // intents retain their native movement and speed.
        if(intent==HunterCombatMovementManager.Intent.HOLD_DISTANCE
                &&(!"Mage".equalsIgnoreCase(currentProfile.hunterClass)||!validTarget(hunter,hunter.getTarget())
                    ||hunter.distanceToSqr(hunter.getTarget())<100
                    ||!com.huntersandgates.platform.PowerTargets.hostiles(hunter,8,1).isEmpty()))return false;
        int fatigue=nativeFatigue(hunter.getPersistentData(),-1);
        if(fatigue<0||fatigue>100)return false;
        int cost = fatigueCost(currentProfile, preferred.cost());
        int follow = authorityFollowUpCost(hunter, plan, currentProfile, preferred);
        return !plan.allowsNativeOffense(fatigue, 2,
                cost + follow + authorityMovementAllowance(plan, currentProfile, cost, follow)
                    +manifestationExecutionCost(hunter,currentProfile,preferred));
    }

    /** Repeating a taunt against an already self-focused enemy is optional only
     * while a healthy, already protected tank has no other loaded party threat to pull. Unknown or
     * crowded situations retain native support priority. This observes threat,
     * never changes targets or authorizes an attack. */
    public static boolean nativeTauntProtectsParty(HunterEntity hunter){
        if(!eligible(hunter)||healthPercent(hunter)<=50||!hunter.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)
                ||!(hunter.getTarget() instanceof net.minecraft.world.entity.Mob target)||target.getTarget()!=hunter)return true;
        var threats=com.huntersandgates.platform.PowerTargets.hostiles(hunter,16,17);
        if(threats.size()>=17)return true;
        for(var threat:threats)if(threat instanceof net.minecraft.world.entity.Mob mob){
            var attacked=mob.getTarget();
            if(attacked!=null&&attacked!=hunter&&!validTarget(hunter,attacked))return true;
        }
        return false;
    }

    /**
     * Called for a native offensive slot or an unused native decision window,
     * after canonical-vessel and native support priorities.
     * A successful custom action yields the next decision window to native class
     * skills; if no native action is useful, custom actions resume one delay later.
     * A live Authority trial's next paid action can use that offensive slot
     * under its normal readiness and payment gates instead of the extra yield.
     */
    public static boolean tickCombat(HunterEntity hunter) {
        NativePowerStorage.ensure(hunter);
        if (!eligible(hunter)) return false;
        SocietyHunterProfile profile = profile(hunter);
        NativePowerState state = NativePowerStorage.state(hunter).orElseThrow();
        long now = ((ServerLevel) hunter.level()).getServer().overworld().getGameTime();
        boolean nativeTurn = hunter.getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL)
                .startsWith(CUSTOM_SKILL_PREFIX)
                && now < saturatingAdd(state.globalReadyAt(), globalDelay(profile));
        if (nativeTurn && !com.huntersandgates.monarch.MonarchAuthorityTrials.observing(hunter)) return false;
        // Admit an eligible attuned helper before its first custom offensive
        // decision, rather than spending the relevant cast during the old
        // 200-tick background polling gap. Native fallback is untouched.
        if (com.huntersandgates.monarch.MonarchAuthorityTrials.deferNpcCastForAdmission(hunter)) return false;
        var situation = tacticalSituation(hunter,profile,state,now);
        // Preserve native emergency recovery and confirmed guard priorities, then
        // use bounded tactical utility before the original least-recently-used tie break.
        // Preserve paid sources across intervening casts and reserve later
        // independently paid trial abilities until their own objective opens.
        // Emergency recovery/guard and ordinary native fallback still win.
        var authorityPlan=com.huntersandgates.monarch.MonarchAuthorityTrials.npcCastPlan(hunter);
        boolean waitingForMelee=com.huntersandgates.monarch.MonarchAuthorityTrials.paidNativeWeaponAwaitingHit(hunter);
        boolean holdingDefense=com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalDefense(hunter)
                ||com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalColony(hunter)
                ||com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalBoundary(hunter);
        // A live trial's next paid action may compete in this offensive slot
        // as soon as its actual native and ability cooldowns permit. The extra
        // custom/native alternation delay must not hand its capacity to a
        // class attack first. During this turn, no unrelated custom action may
        // replace the native skill; a failed preferred cast returns to native.
        if (nativeTurn && authorityPlan.preferredAbility().isEmpty()) return false;
        Comparator<PowerCatalog.Ability> priority=Comparator.comparingInt(
                (PowerCatalog.Ability ability)->tacticalPriority(hunter,ability)).reversed()
                .thenComparing(Comparator.comparingInt((PowerCatalog.Ability ability)->
                        authorityPlan.preferredAbility().filter(ability.id()::equals).isPresent()?1:0).reversed());
        if(situation!=null)priority=priority.thenComparing(
                Comparator.comparingInt((PowerCatalog.Ability ability)->tacticalScore(profile,situation,ability)).reversed());
        List<PowerCatalog.Ability> choices = portfolio(hunter).stream().flatMap(p->p.families().keySet().stream())
                .flatMap(family->ABILITIES.getOrDefault(family,List.of()).stream())
                .filter(ability -> !waitingForMelee || emergencyCast(hunter,ability))
                .filter(ability -> !holdingDefense || authorityPlan.preferredAbility().filter(ability.id()::equals).isPresent()
                        ||emergencyCast(hunter,ability))
                .filter(ability -> state.ready(ability.id(), now) && canUseAbility(hunter, ability))
                .filter(ability -> !nativeTurn || authorityPlan.preferredAbility().filter(ability.id()::equals).isPresent())
                .filter(ability -> authorityPlan.allowsOptionalCast(ability.id(),emergencyCast(hunter,ability)))
                .sorted(priority.thenComparingLong(ability -> lastUse(state, ability)).thenComparing(PowerCatalog.Ability::id)).toList();
        for (PowerCatalog.Ability ability : choices) {
            // An unaffordable preferred action must not make a cheaper
            // optional fallback consume the capacity it is waiting to regain.
            // Re-read after each earlier failed cast and its native callbacks.
            if (!allowsAuthorityBudget(hunter, ability, authorityPlan)) continue;
            // Apply the trial relation only to the ordinary preferred cast.
            // Emergency priorities and all other native decisions stay intact.
            if (tacticalPriority(hunter,ability)==0 && (authorityPlan.targetRule().isPresent()
                    || com.huntersandgates.monarch.MonarchTechniques.PLAGUE_DOMAIN.equals(ability.id()))
                    && authorityPlan.preferredAbility().filter(ability.id()::equals).isPresent()) {
                var original = hunter.getTarget();
                var selected = authorityPlan.targetRule().isPresent()
                        ? com.huntersandgates.monarch.MonarchAuthorityTrials.targetForPreferredCast(
                                hunter, authorityPlan.targetRule().orElseThrow())
                        : com.huntersandgates.monarch.MonarchAuthorityTrials.targetForPlagueSeed(hunter);
                if (selected == null) continue;
                // Void evasion requires a fresh native movement intent bound
                // to its current target. The offensive decision must not swap
                // that target and try to spend the cast in the same invocation.
                // Let ordinary native targeting/movement choose a valid enemy.
                if (selected != original
                        && com.huntersandgates.monarch.MonarchAuthorityProof.VOID_EVASION.equals(ability.id())) continue;
                if (selected != original) hunter.setTarget(selected);
                if (hunter.getTarget() != selected) continue; // Native retarget veto.
                boolean cast = false;
                try {
                    cast = tryCast(hunter, ability);
                    if (cast) return true;
                } finally {
                    // Do not replace a target changed by a synchronous native
                    // callback. A failed optional action must not steal control.
                    if (!cast && selected != original && hunter.getTarget() == selected
                            && validTarget(hunter, original)) hunter.setTarget(original);
                }
            } else if (tryCast(hunter, ability)) return true;
        }
        return false;
    }

    private static boolean allowsAuthorityBudget(HunterEntity hunter, PowerCatalog.Ability ability,
                                                  MonarchAuthorityProof.NpcCastPlan plan) {
        boolean emergency = emergencyCast(hunter, ability);
        if (!plan.allowsOptionalCast(ability.id(), emergency)) return false;
        var budgetId = plan.budgetAbility().orElse(null);
        if (emergency || budgetId == null) return true;
        var preferred = PowerCatalog.get().abilities().get(budgetId);
        // An unavailable next action cannot reserve this character's resources.
        if (preferred == null || !canUseAbility(hunter, preferred)) return true;
        var currentProfile = profile(hunter);
        if (currentProfile == null) return false;
        int preferredCost = fatigueCost(currentProfile, preferred.cost());
        int followUpCost = authorityFollowUpCost(hunter, plan, currentProfile, preferred);
        if (plan.preferredAbility().filter(ability.id()::equals).isPresent()) {
            int fatigue=nativeFatigue(hunter.getPersistentData(),-1);
            int execution=manifestationExecutionCost(hunter,currentProfile,ability);
            boolean freeWeapon=execution>0&&com.huntersandgates.society.mixin.NativeMovementAttackInvoker.hg$hasBasicMelee(currentProfile);
            return plan.allowsPreferredCast(fatigue,preferredCost,followUpCost+(followUpCost>0
                    ?MonarchAuthorityProof.NpcCastPlan.movementAllowance(preferredCost,followUpCost,globalDelay(currentProfile)):0),execution,freeWeapon);
        }
        return plan.allowsOptionalCast(ability.id(), false,
                nativeFatigue(hunter.getPersistentData(), -1), fatigueCost(currentProfile, ability.cost()),
                preferredCost+followUpCost+authorityMovementAllowance(plan,currentProfile,preferredCost,followUpCost)
                    +manifestationExecutionCost(hunter,currentProfile,preferred));
    }

    /** A paid form still needs an ordinary native attack. Keep enough capacity
     * for the cheapest original melee skill and its normal global wait rather
     * than paying a form at exhaustion and immediately retreating. */
    private static int manifestationExecutionCost(HunterEntity hunter,SocietyHunterProfile profile,PowerCatalog.Ability ability){
        if(com.huntersandgates.monarch.MonarchAuthorityTrials.requiredManifestedHit(hunter)
                .filter(ability.id()::equals).isEmpty())return 0;
        int strike=HunterSkillLibrary.skillsFor(profile).stream().filter(s->switch(s.kind()){
                    case STRIKE,HEAVY_STRIKE,DASH_STRIKE->true;default->false;
                }).mapToInt(s->com.huntersandgates.society.mixin.NativeCombatCostInvoker.hg$cost(profile,s))
                .filter(cost->cost>0&&cost<=100).min().orElse(0);
        return strike==0?0:Math.min(100,strike+MonarchAuthorityProof.NpcCastPlan.movementAllowance(
                fatigueCost(profile,ability.cost()),strike,globalDelay(profile)));
    }

    private static int authorityMovementAllowance(MonarchAuthorityProof.NpcCastPlan plan,
                                                 SocietyHunterProfile profile,int currentCost,int followUpCost) {
        // While approaching a short consecutive sequence, optional offense
        // leaves an allowance for its full bounded movement window. The
        // preferred current cast itself only reserves the real global wait.
        return MonarchAuthorityProof.NpcCastPlan.movementAllowance(currentCost,followUpCost,
                plan.sequenceAbilities().size()>1&&followUpCost>0?240:globalDelay(profile));
    }

    private static int authorityFollowUpCost(HunterEntity hunter, MonarchAuthorityProof.NpcCastPlan plan,
                                             SocietyHunterProfile profile, PowerCatalog.Ability preferred) {
        int cost=0;
        for(var id:plan.sequenceAbilities().stream().skip(1).toList()){
            var follow=PowerCatalog.get().abilities().get(id);
            if(follow!=null&&canUseAbility(hunter,follow))cost+=fatigueCost(profile,follow.cost());
        }
        // A combination larger than the entire native pool cannot create an
        // impossible waiting condition; normal execution and recovery still apply.
        return cost > 0 && fatigueCost(profile, preferred.cost()) + cost <= 100 ? cost : 0;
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
        boolean area=portfolio(hunter).stream().flatMap(p->p.families().keySet().stream())
                .flatMap(family->ABILITIES.getOrDefault(family,List.of()).stream()).anyMatch(a->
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

    /** Charged offense is useful, but only immediate recovery/defense may
     * spend a live trial's reserved capacity ahead of its required action. */
    private static boolean emergencyCast(HunterEntity hunter,PowerCatalog.Ability ability){
        int priority=tacticalPriority(hunter,ability);
        return priority>0&&(!com.huntersandgates.monarch.MonarchSoloTrials.active(hunter)||priority>=200||healthPercent(hunter)<=50);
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
        var owned=portfolio(hunter).orElse(null);if(owned==null)return;
        for(var family:owned.families().keySet())for(var ability:ABILITIES.getOrDefault(family,List.of()))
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
        if(MonarchTechniques.IRON_REBUKE.equals(ability.id())
                &&com.huntersandgates.monarch.MonarchSoloTrials.active(hunter)
                &&com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalDefense(hunter)){
            // A self guard spent while native evasion is still avoiding every
            // strike can expire without pressure. Let the original native hit
            // history open this lesson's defensive choice, using the actual
            // guard's own range and lifetime. No hit, intent or clock is set.
            var guard=ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.BARRIER
                    &&s.text("mode","").equals("monarch_iron")).findFirst().orElse(null);
            var aggressor=hunter.getLastHurtByMob();
            int age=hunter.tickCount-hunter.getLastHurtByMobTimestamp();
            if(guard==null||aggressor==null||!validTarget(hunter,aggressor)||age<0
                    ||age>=guard.integer("duration_ticks",0)||!Double.isFinite(guard.number("range",0))
                    ||guard.number("range",0)<=0||hunter.distanceToSqr(aggressor)>Math.pow(guard.number("range",0),2)
                    ||!PowerCombat.hasLoadedLineOfSight(hunter,aggressor))return false;
        }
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
                case SUMMON -> com.huntersandgates.monarch.MonarchTechniques.PLAGUE_BROOD.equals(ability.id())?12:16;
                case DEBUFF -> step.number("range", 12);
                case CONTROL -> step.text("mode","").equals("sense")?step.number("radius",16):step.number("range",14);
                case AREA_ATTACK, DOMAIN -> step.number("radius", 5);
                case TELEPORT, DASH, PORTAL -> 32;
                default -> 16;
            };
            double effectDistance=step.type()==PowerCatalog.Operator.AREA_ATTACK?Math.max(0,distance-dashReach):distance;
            if (effectDistance > Math.max(1, Math.min(32, range))) return false;
            if (step.type() == PowerCatalog.Operator.TELEPORT
                    && (hunter.isPassenger() || distance <= (com.huntersandgates.monarch.MonarchAuthorityProof.VOID_EVASION.equals(ability.id())
                        &&com.huntersandgates.monarch.MonarchSoloTrials.active(hunter)?6:step.number("range",6)+2)
                    || !nativeIntentAllowsAdvance(hunter))) return false;
            if((step.type()==PowerCatalog.Operator.DASH||step.type()==PowerCatalog.Operator.PORTAL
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
        if(intent.equals(HunterCombatMovementManager.Intent.CHASE.name())
                ||intent.equals(HunterCombatMovementManager.Intent.ENGAGE.name()))return true;
        if(!tag.contains(HunterCombatMovementManager.TAG_DEST_X,Tag.TAG_DOUBLE)
                ||!tag.contains(HunterCombatMovementManager.TAG_DEST_Y,Tag.TAG_DOUBLE)
                ||!tag.contains(HunterCombatMovementManager.TAG_DEST_Z,Tag.TAG_DOUBLE))return false;
        var destination=new net.minecraft.world.phys.Vec3(tag.getDouble(HunterCombatMovementManager.TAG_DEST_X),
                tag.getDouble(HunterCombatMovementManager.TAG_DEST_Y),tag.getDouble(HunterCombatMovementManager.TAG_DEST_Z));
        return com.huntersandgates.monarch.VoidTrialTravelRules.approachingFlank(
                com.huntersandgates.monarch.MonarchSoloTrials.active(hunter),
                com.huntersandgates.monarch.MonarchAuthorityTrials.npcCastPlan(hunter).budgetAbility()
                    .filter(com.huntersandgates.monarch.MonarchAuthorityProof.VOID_EVASION::equals).isPresent(),
                intent,hunter.distanceToSqr(hunter.getTarget()),destination.distanceToSqr(hunter.getTarget().position()));
    }
    /**
     * Invoked before the original native movement tick reads its target.
     * Existing offensive pursuit is required; never turn retreat, cover,
     * support or a missing/stale intent into a trial attack. The movement
     * manager remains the sole writer of its intent and deadline.
     */
    public static void offerVoidTrialPursuit(HunterEntity hunter) {
        if (!com.huntersandgates.monarch.MonarchAuthorityTrials.observing(hunter)
                || !eligible(hunter) || hunter.isPassenger()
                || hunter.getHealth()<=hunter.getMaxHealth()*(com.huntersandgates.monarch.MonarchSoloTrials.active(hunter)?.5:.65)
                || PowerCombat.kineticEnergy(hunter)>=1
                || !nativeIntentAllowsAdvance(hunter)) return;
        var ability=PowerCatalog.get().abilities().get(
                com.huntersandgates.monarch.MonarchAuthorityProof.VOID_EVASION);
        if (!canUseAbility(hunter,ability)) return;
        var step=ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.TELEPORT).findFirst().orElse(null);
        if(step==null)return;
        var state=NativePowerStorage.state(hunter).orElse(null);
        var owner=profile(hunter);
        var tag=hunter.getPersistentData();
        long now=hunter.getServer().overworld().getGameTime(), nativeNow=hunter.level().getGameTime();
        if(state==null||owner==null||!tag.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED)
                ||!state.ready(ability.id(),now)||nativeNow<nativeReadyAt(tag,Long.MAX_VALUE))return;
        if(tag.getString(HunterCombatAIManager.TAG_LAST_SKILL).startsWith(CUSTOM_SKILL_PREFIX)
                &&now<saturatingAdd(state.globalReadyAt(),globalDelay(owner)))return;
        int fatigue=nativeFatigue(tag,-1),cost=fatigueCost(owner,ability.cost());
        if(fatigue<0||fatigue>100||cost<=0||cost>100-fatigue)return;
        var candidate=com.huntersandgates.monarch.MonarchAuthorityTrials.alternativeVoidPursuitTarget(
                hunter,step.number("range",6));
        if(candidate!=null)hunter.setTarget(candidate);
        // No immediate cast, path request, intent rewrite or deadline reset.
        // The original movement manager may decline or replace this target.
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
