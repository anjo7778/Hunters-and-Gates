package com.huntersandgates.test;

import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.entity.HunterEntity;

/**
 * Separate, controlled native branch coverage for each paid melee item and role.
 * These required cases arrange a fresh fixture's initial skill readiness
 * and a new target's identity and placement. The real public native tickEntity method still chooses
 * and executes the authored skill, rolls its original accuracy, deals any damage,
 * and commits its original fatigue and cooldowns. They do not qualify natural AI
 * hit frequency or replace the independent 700-tick AI observation cases.
 */
@GameTestHolder("huntersgates")
public final class NativeSocietyWeaponContractGameTests {
    private static final List<String> ITEMS = List.of(
            "argentite_battleaxe", "primordium_worldsplitter",
            "argentite_spear", "primordium_skyspike",
            "argentite_katana", "primordium_heavens_edge",
            "argentite_mace", "primordium_earthshaker");
    // Each listed execute branch delegates exactly once to native resolveHit
    // for its selected target. AOE is intentionally not a controlled entrypoint.
    private static final List<HunterSkillLibrary.Kind> DIRECT_ROLL_KINDS = List.of(
            HunterSkillLibrary.Kind.STRIKE, HunterSkillLibrary.Kind.DASH_STRIKE,
            HunterSkillLibrary.Kind.HEAVY_STRIKE, HunterSkillLibrary.Kind.RANGED);

    /*
     * Declared branch inputs, derived algebraically from java.util.Random's
     * documented 48-bit recurrence, not searched from any native execution.
     * For multiplier A=0x5deece66d, increment C=11 and mask M=2^48-1, choose
     * first next(26) state S1 as 0 (hit) or M (miss), then
     * seed = (((S1-C) * inverse(A)) mod 2^48) XOR A.
     * The resulting first nextDouble values are respectively 0.0 and
     * 0.9999999999986651, outside the pinned native accuracy range [0.28,0.96].
     * No native RNG state, accuracy, clock, or original AI identity is changed.
     */
    static final long HIT_SEED = 107_038_380_838_084L;
    static final long MISS_SEED = 142_379_987_759_401L;

    private NativeSocietyWeaponContractGameTests() {}

    @GameTestGenerator
    public static Collection<TestFunction> nativeWeaponContracts() {
        var tests = new ArrayList<TestFunction>(32);
        for (String item : ITEMS) {
            for (String role : List.of("Fighter", "Tanker")) {
                for (boolean expectedHit : List.of(true, false)) {
                    String name = "native_weapon_contract_" + role.toLowerCase(Locale.ROOT)
                            + "_" + item + "_" + (expectedHit ? "hit" : "miss");
                    // Each fixture temporarily owns native saved services. A
                    // distinct batch avoids overlapping that fixture lifecycle.
                    tests.add(new TestFunction(name, "huntersgates:" + name,
                            "huntersgates:empty", 800, 0, true,
                            helper -> NativeSocietyExpandedWeaponGameTests.runControlled(
                                    helper, item, role, expectedHit)));
                }
            }
        }
        return List.copyOf(tests);
    }

    /**
     * Called before adding the new target to any level. The caller registers its
     * passive roll/damage observers, adds the target, and invokes native tickEntity
     * synchronously on this same tick. No native combat call is made here.
     */
    static Plan prepare(GameTestHelper helper, HunterEntity hunter, LivingEntity target,
            SocietyHunterProfile profile, boolean expectedHit) {
        var level = helper.getLevel();
        helper.assertTrue(hunter.level() == level && target.level() == level
                        && level.getEntity(hunter.getUUID()) == hunter
                        && hunter.getUUID().equals(profile.presenceEntityId),
                "The controlled branch retains its actual native actor and canonical body identity");
        helper.assertTrue(!target.isRemoved() && level.getEntity(target.getUUID()) == null
                        && level.getEntity(target.getId()) == null,
                "Only a new, unregistered controlled target may receive the declared seed identity");
        helper.assertTrue(profile.combatSkillsUsed == 0 && profile.combatMajorSkillsUsed == 0
                        && profile.combatFatigue == 0,
                "The branch fixture is unused; no spent native action or fatigue is reset");

        // Initialize through the owner before arranging initial eligibility;
        // otherwise its first applyProfile call would overwrite last-decision.
        HunterCombatAIManager.applyProfile(hunter, profile);
        var tag = hunter.getPersistentData();
        helper.assertTrue(tag.getInt(HunterCombatAIManager.TAG_FATIGUE) == 0
                        && tag.getString(HunterCombatAIManager.TAG_LAST_SKILL).isEmpty(),
                "The fresh native actor has no previous skill or fatigue to erase");
        var skills = List.copyOf(HunterSkillLibrary.skillsFor(profile));
        double originalDistance = hunter.distanceTo(target);
        // Native selection shuffles the rank-eligible class pool and takes only
        // five or six skills at level 100. A particular STRIKE is not promised.
        // Keep that actual subset and prefer an in-range non-major direct roll;
        // skill choice never depends on an observed or predicted roll result.
        var selected = skills.stream()
                .filter(skill -> !skill.major() && DIRECT_ROLL_KINDS.contains(skill.kind()))
                .min(Comparator.comparingInt((HunterSkillLibrary.Skill skill) ->
                                inRange(originalDistance, skill) ? 0 : 1)
                        .thenComparingInt(skill -> DIRECT_ROLL_KINDS.indexOf(skill.kind()))
                        .thenComparing(HunterSkillLibrary.Skill::name));
        helper.assertTrue(selected.isPresent(),
                "The actual native loadout supplies a non-major direct damaging roll for branch coverage");
        var skill = selected.orElseThrow();
        helper.assertTrue(Double.isFinite(skill.idealMinRange()) && Double.isFinite(skill.idealMaxRange())
                        && skill.idealMinRange() >= 0 && skill.idealMinRange() <= skill.idealMaxRange(),
                "The selected authored native skill has a valid fixture range");
        double preparedDistance = Math.max(skill.idealMinRange(), Math.min(skill.idealMaxRange(), originalDistance));
        if (preparedDistance != originalDistance) {
            helper.assertTrue(originalDistance > 0,
                    "The unregistered target has a declared direction for initial native-range placement");
            var direction = target.position().subtract(hunter.position()).normalize();
            target.setPos(hunter.position().add(direction.scale(preparedDistance)));
        }
        double distance = hunter.distanceTo(target);
        helper.assertTrue(inRange(distance, skill),
                "The unregistered controlled target starts within the selected authored range");

        long tick = level.getGameTime();
        long seed = expectedHit ? HIT_SEED : MISS_SEED;
        UUID actorId = hunter.getUUID();
        long targetHigh = (tick * 31L) ^ actorId.getLeastSignificantBits()
                ^ (long) skill.name().hashCode() ^ seed;
        UUID namespace = UUID.nameUUIDFromBytes(("native_weapon_contract_target:"
                + profile.hunterId + ":" + (expectedHit ? "hit" : "miss"))
                .getBytes(StandardCharsets.UTF_8));
        UUID targetId = new UUID(targetHigh, namespace.getLeastSignificantBits());
        for (var candidateLevel : level.getServer().getAllLevels()) {
            helper.assertTrue(candidateLevel.getEntity(targetId) == null,
                    "The declared controlled target UUID does not replace any live entity");
        }
        target.setUUID(targetId);
        helper.assertTrue(((tick * 31L) ^ actorId.getLeastSignificantBits()
                        ^ target.getUUID().getMostSignificantBits()
                        ^ (long) skill.name().hashCode()) == seed,
                "The unmodified native roll receives the declared branch seed on this tick");

        // The same readiness arrangement is used by NativeSocietySquadGameTests.
        // It is restricted here to a fresh, separately named controlled fixture.
        for (var authored : skills) {
            tag.putLong(cooldownKey(authored), authored.equals(skill) ? 0 : Long.MAX_VALUE);
        }
        tag.putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
        tag.putLong(HunterCombatAIManager.TAG_LAST_DECISION, tick - 20);

        int fatigueCost = nativeAccounting("finalFatigueCost", profile, skill);
        int cooldownTicks = nativeAccounting("finalCooldown", profile, skill);
        int globalDelayTicks = nativeAccounting("globalSkillDelay", profile, null);
        helper.assertTrue(fatigueCost > 0 && cooldownTicks > 0 && globalDelayTicks > 0,
                "The original native owner supplies positive action accounting expectations");
        return new Plan(tick, skill, seed, expectedHit, actorId, targetId,
                distance, hunter.getX(), hunter.getY(), hunter.getZ(),
                target.getX(), target.getY(), target.getZ(),
                tag.getInt(HunterCombatAIManager.TAG_FATIGUE), profile.combatSkillsUsed,
                profile.combatMajorSkillsUsed, cooldownKey(skill),
                tag.getLong(cooldownKey(skill)), tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY),
                fatigueCost, cooldownTicks, globalDelayTicks);
    }

    private static boolean inRange(double distance, HunterSkillLibrary.Skill skill) {
        return Double.isFinite(distance) && distance >= skill.idealMinRange()
                && distance <= skill.idealMaxRange();
    }

    private static String cooldownKey(HunterSkillLibrary.Skill skill) {
        return "hs_ai_cd_" + skill.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
    }

    /** Read-only owner formulas; none of these methods executes or rolls a skill. */
    private static int nativeAccounting(String name, SocietyHunterProfile profile,
            HunterSkillLibrary.Skill skill) {
        try {
            Method method = skill == null
                    ? HunterCombatAIManager.class.getDeclaredMethod(name, SocietyHunterProfile.class)
                    : HunterCombatAIManager.class.getDeclaredMethod(name,
                            SocietyHunterProfile.class, HunterSkillLibrary.Skill.class);
            method.setAccessible(true);
            return (Integer) (skill == null ? method.invoke(null, profile)
                    : method.invoke(null, profile, skill));
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Pinned native accounting is unavailable: " + name, failure);
        }
    }

    record Plan(long tick, HunterSkillLibrary.Skill skill, long seed, boolean expectedHit,
            UUID actorId, UUID targetId, double initialDistance,
            double initialActorX, double initialActorY, double initialActorZ,
            double initialTargetX, double initialTargetY, double initialTargetZ,
            int fatigueBefore, long skillsUsedBefore,
            long majorSkillsUsedBefore, String cooldownKey, long cooldownBefore,
            long globalReadyBefore, int fatigueCost, int cooldownTicks, int globalDelayTicks) {}
}
