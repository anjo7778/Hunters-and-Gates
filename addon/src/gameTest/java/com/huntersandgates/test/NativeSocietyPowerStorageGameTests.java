package com.huntersandgates.test;

import com.huntersandgates.platform.NpcPowerProfiles;
import com.huntersandgates.society.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.A;

/** Real transformed native serializers and profile replacement, independent of a rendered client. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPowerStorageGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void legacyFamilyPotentialAndNativeCooldownMigrateOnlyOnce(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var hunter = hunter(helper, fixture.profile());
            hunter.getPersistentData().putString("huntersgates_family_v1", "sans");
            hunter.getPersistentData().putString("huntersgates_hidden_potential_v1", "A");
            AbilityCooldowns.set(hunter, "huntersgates", "gaster_blaster", 160);
            NativePowerStorage.ensure(hunter);
            var bound = NativePowerStorage.state(hunter).orElseThrow();
            long now = helper.getLevel().getServer().overworld().getGameTime();
            helper.assertTrue(bound.familyId().equals("sans") && bound.hunterId().equals(fixture.profile().hunterId)
                            && !bound.ready("gaster_blaster", now),
                    "A published entity assignment and real native cooldown migrate to stable character storage");
            helper.assertTrue(carrier(fixture.profile()).hg$getGrowth().growth().potentialCeiling() == A,
                    "The old hidden ceiling is preserved before earned growth begins");

            var replacement = hunter(helper, fixture.profile());
            replacement.getPersistentData().putString("huntersgates_family_v1", "lightning");
            replacement.getPersistentData().putString("huntersgates_hidden_potential_v1", "X");
            NativePowerStorage.ensure(replacement);
            helper.assertTrue(!hunter.getUUID().equals(replacement.getUUID())
                            && NativePowerStorage.state(replacement).orElseThrow().equals(bound)
                            && NpcPowerProfiles.family(replacement).orElseThrow().id().equals("sans")
                            && NpcPowerProfiles.potential(replacement).orElseThrow().ceiling().name().equals("A"),
                    "A different presence cannot replace character family, cooldown or hidden ceiling with its entity tags");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeRoundtripAndReplacementKeepPowerStateWithFatigue(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var hunter = hunter(helper, fixture.profile());
            NativePowerStorage.ensure(hunter);
            var expected = new NativePowerState(fixture.profile().hunterId, "sans", 1000,
                    Map.of("gaster_blaster", 1200L));
            NativePowerStorage.setState(hunter, expected);
            fixture.profile().combatFatigue = 27;
            var saved = fixture.profile().save();
            helper.assertTrue(saved.contains(NativePowerCodec.TAG_KEY, Tag.TAG_COMPOUND),
                    "Native character serialization includes the extension");
            var loaded = SocietyHunterProfile.load(saved);
            helper.assertTrue(expected.equals(carrier(loaded).hg$getPowers()) && loaded.combatFatigue == 27,
                    "Native fatigue and all private cast deadlines survive the same profile record");

            var replacement = new SocietyHunterProfile(fixture.profile().hunterId, null, "Replacement", "S", "Mage");
            carrier(replacement).hg$setPowers(new NativePowerState(replacement.hunterId, "lightning", 0, Map.of()));
            fixture.data().putHunterProfile(replacement);
            helper.assertTrue(expected.equals(carrier(replacement).hg$getPowers()),
                    "Native replacement cannot reroll family or clear cast deadlines");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void futureAndMalformedPowersPreserveNativeGrowthAndOriginalTag(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var nativeSave = fixture.profile().save();
            var future = new CompoundTag();
            future.putInt("schema", NativePowerCodec.SCHEMA + 1);
            future.putString("future_data", "preserve");
            for (Tag malformed : new Tag[]{future, StringTag.valueOf("wrong type")}) {
                var input = nativeSave.copy();
                input.put(NativePowerCodec.TAG_KEY, malformed.copy());
                var loaded = SocietyHunterProfile.load(input);
                helper.assertTrue(loaded.hunterId.equals(fixture.profile().hunterId)
                                && carrier(loaded).hg$getGrowth() != null
                                && carrier(loaded).hg$getPowers() == null
                                && malformed.equals(loaded.save().get(NativePowerCodec.TAG_KEY)),
                        "Power quarantine preserves the native character, independent growth and original encoded data");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void invalidLegacyAssignmentCannotSilentlyReroll(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var hunter = hunter(helper, fixture.profile());
            hunter.getPersistentData().putInt("huntersgates_family_v1", 3);
            var originalGrowth = carrier(fixture.profile()).hg$getGrowth();
            NativePowerStorage.ensure(hunter);
            var originalTag = carrier(fixture.profile()).hg$getQuarantinedPowers().copy();
            hunter.getPersistentData().remove("huntersgates_family_v1");
            NativePowerStorage.ensure(hunter);
            helper.assertTrue(NativePowerStorage.state(hunter).isEmpty()
                            && originalGrowth.equals(carrier(fixture.profile()).hg$getGrowth())
                            && originalTag.equals(fixture.profile().save().get(NativePowerCodec.TAG_KEY)),
                    "Malformed old family state is preserved and blocks enrollment instead of becoming a fresh draw");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void uninitializedAndUnknownProfilesCannotGainPowerState(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var hunter = hunter(helper, fixture.profile());
            var growth = carrier(fixture.profile()).hg$getGrowth();
            carrier(fixture.profile()).hg$setGrowth(null);
            NativePowerStorage.ensure(hunter);
            helper.assertTrue(NativePowerStorage.state(hunter).isEmpty(),
                    "Power enrollment waits for initialized character growth");
            carrier(fixture.profile()).hg$setGrowth(growth);
            hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, UUID.randomUUID().toString());
            NativePowerStorage.ensure(hunter);
            helper.assertTrue(NativePowerStorage.state(hunter).isEmpty() && !NativePowerStorage.eligible(hunter),
                    "Unknown native character references cannot create power state");
        }
        helper.succeed();
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static HunterEntity hunter(GameTestHelper helper, SocietyHunterProfile profile) {
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        helper.assertTrue(hunter != null, "Native hunter type exists");
        hunter.getPersistentData().putBoolean(HunterPresenceManager.TAG_MANAGED, true);
        hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, profile.hunterId.toString());
        return hunter;
    }

    private static Fixture fixture(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        var data = HunterSocietySavedData.get(server.overworld());
        for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
        helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(), "Native society initialized");
        NativeSocietyGrowthBridge.start(server);
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG power storage fixture", "E", "Fighter");
        profile.level = 1;
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        NativeSocietyGrowthBridge.tick(server);
        helper.assertTrue(carrier(profile).hg$getGrowth() != null, "Native growth initialized");
        return new Fixture(data, profile);
    }

    private record Fixture(HunterSocietySavedData data, SocietyHunterProfile profile) implements AutoCloseable {
        @Override public void close() {
            var current = data.getHunterProfile(profile.hunterId);
            if (current != null) data.allHunterProfiles().remove(current);
            data.setDirty();
        }
    }
}
