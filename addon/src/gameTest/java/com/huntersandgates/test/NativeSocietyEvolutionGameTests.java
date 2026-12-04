package com.huntersandgates.test;

import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.NativeEvolutionCombatResolver;
import com.huntersandgates.society.NativeEvolutionPresentation;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.HunterLifeSimulation;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.math.BigInteger;
import java.util.Random;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.SololevelingModVariables;

/** Real native award, profile persistence, presence and damage-event acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyEvolutionGameTests {
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nativeEvolutionReceivesActualNativeTrainingWithoutCounterFabrication(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var profile = fixture.profile();
            var before = carrier(profile).hg$getGrowth().evolution();
            var guild = new GuildData(UUID.randomUUID(), "Evolution native training", UUID.randomUUID(), "Test");
            guild.hunters.add(new GuildHunter(profile.hunterId, profile.name, profile.rank, profile.hunterClass));
            long sessions = profile.trainingSessions;
            int trained = HunterLifeSimulation.runTraining(guild, fixture.data(), new Random(42));
            var after = carrier(profile).hg$getGrowth().evolution();
            helper.assertTrue(trained == 1 && profile.trainingSessions == sessions + 1
                            && !before.progress().equals(after.progress()) && after.progress().xp().signum() > 0,
                    "The original native training producer increments its own counter before its earned XP reaches continuation");
            helper.assertTrue(profile.level == 100 && profile.xp == 0,
                    "A genuine native training session at level 100 retains one canonical XP balance");
            try (var visitor = TestHunters.unawakened(helper)) {
                helper.assertTrue(NativeEvolutionPresentation.ownerView(visitor.player, profile) == null,
                        "A multiplayer visitor cannot inspect a Hunter's hidden exact continuation or talent");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nativeEvolutionContinuesEarnedXpAndPreservesDisabledState(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var profile = fixture.profile();
            var carrier = carrier(profile);
            var initial = carrier.hg$getGrowth();
            helper.assertTrue(initial.evolution() != null
                            && initial.evolution().progress().level().equals(BigInteger.valueOf(100)),
                    "Owner opt-in migrates the actual settled native profile at its earned level");
            long originalPower = profile.power;
            var familyBefore = carrier.hg$getPowers();
            profile.trainingSessions++;
            int earned = HunterProgressionRules.awardXp(profile, 1_000_000_000L);
            var grown = carrier.hg$getGrowth();
            helper.assertTrue(earned > 0 && grown.evolution().progress().level().compareTo(BigInteger.valueOf(100)) > 0
                            && profile.power > originalPower && profile.level == 100 && profile.xp == 0,
                    "The real native method uses one exact continuation and a bounded legacy carrier, with actual increased power");
            helper.assertTrue(grown.growth().equals(initial.growth())
                            && (familyBefore == null || carrier.hg$getPowers() != null
                                && carrier.hg$getPowers().familyId().equals(familyBefore.familyId())),
                    "Continued levels neither rewrite registered rank history nor grant another family");
            HunterProgressionRules.awardXp(profile, Long.MAX_VALUE);
            helper.assertTrue(grown.equals(carrier.hg$getGrowth()),
                    "A duplicate native callback without a new activity cannot mint XP");

            var saved = profile.save();
            helper.assertTrue(saved.getCompound(NativeGrowthCodec.TAG_KEY).getInt("schema") == 2,
                    "The optional continuation has an explicit new inline schema");
            var restored = SocietyHunterProfile.load(saved);
            helper.assertTrue(grown.equals(carrier(restored).hg$getGrowth())
                            && restored.level == 100 && restored.xp == 0,
                    "Actual native save/load restores exact canonical progress after native primitive loading");

            setEnabled(fixture.server(), false);
            long powerBeforePause = profile.power;
            profile.trainingSessions++;
            HunterProgressionRules.awardXp(profile, Long.MAX_VALUE);
            var paused = carrier.hg$getGrowth();
            helper.assertTrue(paused.evolution().equals(grown.evolution()) && profile.power == powerBeforePause,
                    "Disabling future growth preserves every earned level, fraction, XP and power");
            setEnabled(fixture.server(), true);
            HunterProgressionRules.awardXp(profile, Long.MAX_VALUE);
            helper.assertTrue(paused.equals(carrier.hg$getGrowth()),
                    "Re-enabling cannot bank or replay an activity from the disabled interval");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nativeEvolutionChangesPhysicalDamageBeyondNativeAttributeClamps(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var level = helper.getLevel();
            HunterEntity hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
            Husk target = EntityType.HUSK.create(level);
            Arrow arrow = EntityType.ARROW.create(level);
            helper.assertTrue(hunter != null && target != null && arrow != null, "Real native combat actors exist");
            try {
                hunter.setNoAi(true); target.setNoAi(true);
                hunter.setPersistenceRequired(); target.setPersistenceRequired();
                hunter.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1, 1, 1)));
                target.setPos(hunter.position().add(1, 0, 0));
                hunter.getPersistentData().putBoolean(HunterPresenceManager.TAG_MANAGED, true);
                hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, fixture.profile().hunterId.toString());
                fixture.profile().presenceAnchored = true; fixture.profile().presenceAmbient = false;
                fixture.profile().presenceEntityId = hunter.getUUID(); fixture.profile().presenceExpiresTick = 0;
                fixture.profile().presenceX = hunter.getX(); fixture.profile().presenceY = hunter.getY(); fixture.profile().presenceZ = hunter.getZ();
                fixture.profile().presenceLastSeenTick = level.getGameTime();
                helper.assertTrue(level.addFreshEntity(hunter) && level.addFreshEntity(target), "Both original native combat bodies join the level");
                HunterPresenceManager.syncIdentity(fixture.profile(), hunter, level.getGameTime());
                target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
                target.setHealth(target.getMaxHealth());
                helper.assertTrue(!com.huntersandgates.integration.NativeHunterAccess.isSystemPlayer(hunter),
                        "Continued NPC growth grants no player System access");
                helper.assertTrue(NativeEvolutionCombatResolver.resolve(hunter).outputLog2() == 0
                                && NativeEvolutionCombatResolver.resolve(hunter).durabilityLog2() == 0,
                        "Migration itself grants no combat multiplier");
                float baselineOutput = hit(target, level.damageSources().mobAttack(hunter), 10);
                float baselineIncoming = hit(hunter, level.damageSources().mobAttack(target), 100);
                double nativeAttack = hunter.getAttributeValue(Attributes.ATTACK_DAMAGE);
                float nativeHealth = hunter.getMaxHealth();

                fixture.profile().trainingSessions++;
                HunterProgressionRules.awardXp(fixture.profile(), 1_000_000_000L);
                HunterPresenceManager.syncIdentity(fixture.profile(), hunter, level.getGameTime());
                helper.assertTrue(hunter.getAttributeValue(Attributes.ATTACK_DAMAGE) == nativeAttack
                                && hunter.getMaxHealth() == nativeHealth,
                        "The strong fixture reaches the same native physical attribute clamps before and after growth");
                float evolvedOutput = hit(target, level.damageSources().mobAttack(hunter), 10);
                float evolvedIncoming = hit(hunter, level.damageSources().mobAttack(target), 100);
                helper.assertTrue(baselineOutput > 0 && evolvedOutput > baselineOutput * 1.5F
                                && evolvedIncoming > 0 && evolvedIncoming < baselineIncoming * .8F,
                        "Actual completed native hits show stronger output and durability beyond the physical clamps: baselineOut=" + baselineOutput
                                + ", evolvedOut=" + evolvedOutput + ", baselineIn=" + baselineIncoming + ", evolvedIn=" + evolvedIncoming
                                + ", level=" + carrier(fixture.profile()).hg$getGrowth().evolution().progress().level()
                                + ", power=" + fixture.profile().power + ", scale=" + NativeEvolutionCombatResolver.resolve(hunter));

                arrow.setOwner(hunter);
                float projectileOutput = hit(target, level.damageSources().arrow(arrow, hunter), 10);
                helper.assertTrue(projectileOutput > baselineOutput * 1.5F,
                        "The same single damage adapter respects an actual native projectile owner");
                float beforeZero = target.getHealth();
                target.hurt(level.damageSources().mobAttack(hunter), 0);
                helper.assertTrue(target.getHealth() == beforeZero, "Zero native damage cannot become a successful amplified hit");
            } finally {
                hunter.discard(); target.discard(); arrow.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nativeEvolutionMalformedContinuationIsPreservedWithoutReroll(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var saved = fixture.profile().save();
            var growth = saved.getCompound(NativeGrowthCodec.TAG_KEY);
            growth.getCompound("evolution").putString("level", "01");
            var expected = growth.copy();
            var loaded = SocietyHunterProfile.load(saved);
            helper.assertTrue(carrier(loaded).hg$getGrowth() == null
                            && expected.equals(carrier(loaded).hg$getQuarantinedGrowth())
                            && expected.equals(loaded.save().get(NativeGrowthCodec.TAG_KEY)),
                    "Malformed exact progression preserves its original bytes and native character rather than resetting XP");
        }
        helper.succeed();
    }

    private static float hit(LivingEntity target, net.minecraft.world.damagesource.DamageSource source, float amount) {
        target.setHealth(target.getMaxHealth());
        // The fixture compares health durability, not a one-use absorption shield.
        // Normalize that temporary buffer before EVERY sample. Native armor,
        // blocking, damage admission and all fatal-hit handlers still run.
        float previousAbsorption = target.getAbsorptionAmount();
        target.setAbsorptionAmount(0);
        // Both synchronous durability samples begin in the same native reaction
        // recovery window. Independent random Fighter dodges are not comparable
        // health-damage samples. The original incoming-damage handler still runs
        // and observes its ordinary one-tick cooldown; no handler is bypassed.
        if (target instanceof HunterEntity)
            target.getPersistentData().putInt("slr_hunter_defense_cd", 1);
        target.invulnerableTime = 0;
        target.hurtTime = 0;
        float before = target.getHealth();
        boolean admitted = target.hurt(source, amount);
        float after = target.getHealth();
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_NATIVE_EVOLUTION_SAMPLE target={} source={} requested={} admitted={} health={}/{} max={} previousAbsorption={} remainingAbsorption={} armor={} invulnerable={}",
                target.getType(), source.getMsgId(), amount, admitted, before, after, target.getMaxHealth(),
                previousAbsorption, target.getAbsorptionAmount(), target.getArmorValue(), target.isInvulnerable());
        return before - after;
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static void setEnabled(MinecraftServer server, boolean enabled) {
        var before = EvolutionPolicyServer.snapshot(server);
        EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4), before.policy().revision(),
                EvolutionPolicy.Feature.NPC_GROWTH, enabled);
    }

    private static Fixture fixture(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        boolean enabledBefore = EvolutionPolicyServer.npcGrowthEnabled(server);
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        var data = HunterSocietySavedData.get(server.overworld());
        for (int cycles = 0; cycles < 366 && !data.isWorldAgeInitialized(); cycles++) HunterSocietySimulation.tick(server);
        helper.assertTrue(data.isWorldAgeInitialized() && NpcGuildBootstrap.isComplete(server), "Native initialization is complete");
        NativeSocietyGrowthBridge.start(server);
        setEnabled(server, true);
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG evolved native test", "S", "Fighter");
        profile.level = 100; profile.xp = 0; profile.potential = 50;
        profile.awakeningPower = 900_000; profile.powerCeiling = 1_200_000;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        NativeSocietyGrowthBridge.tick(server);
        return new Fixture(server, data, profile, enabledBefore);
    }

    private record Fixture(MinecraftServer server, HunterSocietySavedData data,
                           SocietyHunterProfile profile, boolean enabledBefore) implements AutoCloseable {
        @Override public void close() {
            var current = data.getHunterProfile(profile.hunterId);
            if (current != null) data.allHunterProfiles().remove(current);
            data.setDirty();
            setEnabled(server, enabledBefore);
        }
    }

    private NativeSocietyEvolutionGameTests() {}
}
