package com.huntersandgates.society;

import com.huntersandgates.platform.HumanPotential;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerFamily;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/** No optional native types occur in this facade's signatures or fields. */
public final class SocietyPowerAccess {
    private SocietyPowerAccess() {}

    private static boolean loaded() { return ModList.get().isLoaded("hunter_society"); }
    public static boolean isManaged(HunterEntity hunter) {
        return loaded() && NativeSocietyPowerBridge.isManaged(hunter);
    }
    public static Optional<UUID> identity(HunterEntity hunter){
        return loaded()?NativeSocietyPowerBridge.identity(hunter):Optional.empty();
    }
    public static void ensure(HunterEntity hunter) { if (loaded()) NativePowerStorage.ensure(hunter); }
    public static Optional<PowerFamily> family(HunterEntity hunter) {
        return loaded() ? NativeSocietyPowerBridge.family(hunter) : Optional.empty();
    }
    public static Optional<HumanPotential> potential(HunterEntity hunter) {
        return loaded() ? NativeSocietyPowerBridge.potential(hunter) : Optional.empty();
    }
    public static boolean eligible(HunterEntity hunter) {
        return loaded() && NativeSocietyPowerBridge.eligible(hunter);
    }
    public static Optional<PowerMastery> mastery(HunterEntity hunter) {
        return loaded() ? NativeSocietyPowerBridge.mastery(hunter) : Optional.empty();
    }
    public static Optional<PowerMastery> masteryForBorrow(HunterEntity hunter,String family){
        return loaded()?NativeSocietyPowerBridge.masteryForBorrow(hunter,family):Optional.empty();
    }
    public static com.huntersandgates.policy.PowerHolder holder(HunterEntity hunter){
        return isManaged(hunter)?NativePowerStorage.state(hunter).map(s->com.huntersandgates.policy.PowerHolder.nativeHunter(s.hunterId())).orElse(null)
                :com.huntersandgates.policy.PowerHolder.entityHunter(hunter.getUUID());
    }
    public static Optional<com.huntersandgates.progression.PowerPortfolio> portfolio(HunterEntity hunter){return loaded()?NativeSocietyPowerBridge.portfolio(hunter):Optional.empty();}
    public static Optional<PowerMastery> effectiveMastery(HunterEntity hunter,String family){return loaded()?NativeSocietyPowerBridge.effectiveMastery(hunter,family):Optional.empty();}
    public static Optional<PowerMastery> maximumMastery(HunterEntity hunter,String family){return loaded()?NativeSocietyPowerBridge.maximumMastery(hunter,family):Optional.empty();}
    public static boolean updatePortfolio(HunterEntity hunter,long revision,com.huntersandgates.progression.PowerPortfolio value){return loaded()&&NativeSocietyPowerBridge.updatePortfolio(hunter,revision,value);}
    public static boolean canUseAuthority(HunterEntity hunter, PowerCatalog.Ability ability) {
        return loaded() && NativeNpcAuthorityBridge.canUse(hunter, ability);
    }
    public static boolean permitsAuthorityStep(HunterEntity hunter, PowerCatalog.Ability ability, PowerCatalog.Step step) {
        return ability == null || !ability.tier().equals("authority") || loaded() && NativeNpcAuthorityBridge.permitsStep(hunter, ability, step);
    }
    public static java.util.List<com.huntersandgates.progression.MasteryChallenge> withAuthorityTrials(HunterEntity hunter,
            String family, java.util.List<com.huntersandgates.progression.MasteryChallenge> base) {
        return loaded() ? NativeNpcAuthorityBridge.withTrials(hunter, family, base) : base;
    }
    public static void finishAuthorityTrials(HunterEntity hunter, String family) {
        if (loaded()) NativeNpcAuthorityBridge.finishTrials(hunter, family);
    }
    public static void stageDivineAllyWard(LivingEntity actor,com.huntersandgates.platform.PowerEngine.StepLease lease){
        if(loaded()&&ModList.get().isLoaded("slrdungeons"))NativeDivineAllyWard.stage(actor,lease);
    }
    /** Original Aura healing remains available when the optional Divine route or its providers are absent. */
    public static void healWithDivineEvidence(LivingEntity actor,LivingEntity patient,
            com.huntersandgates.platform.PowerEngine.StepLease lease,float amount){
        if(loaded()&&ModList.get().isLoaded("slrdungeons"))NativeDivineHealthEvidence.heal(actor,patient,lease,amount);
        else patient.heal(amount);
    }
    public static boolean canUseAbility(HunterEntity hunter, PowerCatalog.Ability ability) {
        return loaded() && NativeSocietyPowerBridge.canUseAbility(hunter, ability);
    }
    public static boolean canUseAbilityAtDeath(HunterEntity hunter,PowerCatalog.Ability ability){
        return loaded()&&NativeSocietyPowerBridge.canUseAbilityAtDeath(hunter,ability);
    }
    public static boolean allied(HunterEntity hunter,LivingEntity target){
        return loaded()&&NativeSocietyPowerBridge.allied(hunter,target);
    }
    public static boolean mayAdvance(HunterEntity hunter){return loaded()&&NativeSocietyPowerBridge.mayAdvance(hunter);}
    public static boolean sustain(HunterEntity hunter,String ability,int reserve){return loaded()&&NativeSocietyPowerBridge.sustain(hunter,ability,reserve);}
    public static boolean validTarget(HunterEntity hunter, LivingEntity target) {
        return loaded() && NativeSocietyPowerBridge.validTarget(hunter, target);
    }
    public static double intelligence(HunterEntity hunter) {
        return loaded() ? NativeSocietyPowerBridge.intelligence(hunter) : 0;
    }
    public static boolean tryCast(HunterEntity hunter, PowerCatalog.Ability ability) {
        return loaded() && NativeSocietyPowerBridge.tryCast(hunter, ability);
    }
    public static void tickRecovery(HunterEntity hunter){if(loaded())NativeSocietyPowerBridge.tickRecovery(hunter);}
    public static boolean observeNativeBlock(ICancellableEvent event, LivingEntity defender, Entity attacker,
                                             int rank, boolean tanker, Operation<Boolean> original) {
        return loaded() ? NativeSocietyGuardBridge.observeBlock(event, defender, attacker, rank, tanker, original)
                : original.call(event, defender, attacker, rank, tanker);
    }
    public static void tickNativeDefense(HunterEntity hunter) {
        if (loaded()) NativeSocietyGuardBridge.tickDefense(hunter);
    }
}
