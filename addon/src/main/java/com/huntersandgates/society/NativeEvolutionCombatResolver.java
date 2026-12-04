package com.huntersandgates.society;

import com.nexshey.huntersociety.combat.CanonicalCombatProfile;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.math.BigInteger;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/** Optional Society linkage; loaded only from the existing Society startup path. */
public final class NativeEvolutionCombatResolver {
    public static EvolutionCombatMath.Scale resolve(LivingEntity actor) {
        if (!(actor.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !actor.isAlive() || !HunterPresenceManager.isSocietyCombatant(actor)) return null;
        var owner = HunterSocietySavedData.get(level.getServer().overworld());
        var profile = HunterPresenceManager.profileFor(owner, actor);
        if (profile == null || owner.getHunterProfile(profile.hunterId) != profile) return null;
        var carrier = (NativeGrowthCarrier) (Object) profile;
        var state = carrier.hg$getGrowth();
        if (carrier.hg$getQuarantinedGrowth() != null || state == null || state.evolution() == null
                || !profile.hunterId.equals(state.hunterId())) return null;
        var evolved = state.evolution();
        if (evolved.progress().level().equals(BigInteger.valueOf(evolved.initialNativeLevel()))) {
            return EvolutionCombatMath.Scale.IDENTITY;
        }

        // Native profile.power remains the finite mastery/equipment/injury owner.
        // Restore only the magnitude that its primitive carrier cannot represent.
        double exactPowerLog = EvolutionCombatMath.log2(Math.max(1, profile.power))
                + EvolutionCombatMath.log2(evolved.exactAwakeningPower())
                - EvolutionCombatMath.log2(evolved.projectedAwakeningPower());
        double initialPowerLog = EvolutionCombatMath.log2(evolved.initialCombatPower());
        double output = excess(profile, exactPowerLog, false) - excess(profile, initialPowerLog, false);
        double durability = excess(profile, exactPowerLog, true) - excess(profile, initialPowerLog, true);
        // Frozen earned capability stays represented if the owner later pauses
        // future growth. An unmigrated/default-off actor has no resolver scale.
        return new EvolutionCombatMath.Scale(Math.max(0, output), Math.max(0, durability));
    }

    /**
     * Restore growth beyond the inspected native physical clamps (HP 2048,
     * attack 260), relative to the original actor so migration grants nothing.
     * These constants/formulas are tied to the hash-pinned Society runtime.
     */
    private static double excess(SocietyHunterProfile profile, double powerLog, boolean health) {
        int rank = Math.max(1, HunterProgressionRules.rankScore(profile.rank));
        String role = profile.hunterClass == null ? "" : profile.hunterClass.toLowerCase(Locale.ROOT);
        double multiplier = health ? switch (role) {
            case "tanker" -> 1.55;
            case "assassin" -> .82;
            case "mage" -> .86;
            case "ranger" -> .9;
            case "healer" -> 1.05;
            default -> 1;
        } : switch (role) {
            case "tanker" -> .74;
            case "assassin" -> 1.25;
            case "mage" -> 1.12;
            case "ranger" -> 1.08;
            case "healer" -> .5;
            default -> 1;
        };
        if (profile.nationalLevel) multiplier *= health ? 1.32 : 1.24;
        if (!health && CanonicalCombatProfile.isLiu(profile)) multiplier *= 1.05;
        double desired = EvolutionCombatMath.log2Sum(health ? 24 + rank * 8 : 1.9 + rank * .7,
                powerLog / 2 + EvolutionCombatMath.log2(health ? 4.8 : .3))
                + EvolutionCombatMath.log2(multiplier);
        return Math.max(0, desired - EvolutionCombatMath.log2(health ? 2048 : 260));
    }

    private NativeEvolutionCombatResolver() {}
}
