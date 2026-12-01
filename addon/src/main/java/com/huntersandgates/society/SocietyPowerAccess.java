package com.huntersandgates.society;

import com.huntersandgates.platform.HumanPotential;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerFamily;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/** No optional native types occur in this facade's signatures or fields. */
public final class SocietyPowerAccess {
    private SocietyPowerAccess() {}

    private static boolean loaded() { return ModList.get().isLoaded("hunter_society"); }
    public static boolean isManaged(HunterEntity hunter) {
        return loaded() && NativeSocietyPowerBridge.isManaged(hunter);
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
    public static boolean canUseAbility(HunterEntity hunter, PowerCatalog.Ability ability) {
        return loaded() && NativeSocietyPowerBridge.canUseAbility(hunter, ability);
    }
    public static boolean validTarget(HunterEntity hunter, LivingEntity target) {
        return loaded() && NativeSocietyPowerBridge.validTarget(hunter, target);
    }
    public static double intelligence(HunterEntity hunter) {
        return loaded() ? NativeSocietyPowerBridge.intelligence(hunter) : 0;
    }
    public static boolean tryCast(HunterEntity hunter, PowerCatalog.Ability ability) {
        return loaded() && NativeSocietyPowerBridge.tryCast(hunter, ability);
    }
}
