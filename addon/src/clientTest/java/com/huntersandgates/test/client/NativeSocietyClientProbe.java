package com.huntersandgates.test.client;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NpcGrowthProfile;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;

/**
 * Test-only probe across the rendered runner's actual singleplayer save/reopen.
 * The native character record and reward checkpoint are checked without making
 * claims about natural AI decisions, rendered NPC combat or physical input.
 */
public final class NativeSocietyClientProbe {
    private static UUID fixtureId;
    private static NativeGrowthState expectedGrowth;
    private static long expectedNativeXp;
    private static Object originalProfile;

    private NativeSocietyClientProbe() {}

    public static boolean ready(ServerPlayer player) {
        var server = player.getServer();
        return server != null && server.isSameThread() && NpcGuildBootstrap.isComplete(server)
                && HunterSocietySavedData.get(server.overworld()).isWorldAgeInitialized();
    }

    /** Call on the integrated server thread immediately before saving the world. */
    public static void beforeSave(ServerPlayer player) {
        var server = player.getServer();
        require(server != null && server.isSameThread(), "Native society save probe requires the server thread");
        require(expectedGrowth == null && fixtureId == null, "Native society save probe was already prepared");
        HunterSocietySavedData data = HunterSocietySavedData.get(server.overworld());
        require(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                "Native society bootstrap and history must finish before the reconnect probe");

        UUID id = UUID.randomUUID();
        SocietyHunterProfile profile = new SocietyHunterProfile(
                id, null, "HG CLIENT TEST ONLY - persistence fixture", "E", "Fighter");
        profile.level = 1;
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        try {
            NativeSocietyGrowthBridge.enroll(profile);
            NativeGrowthCarrier carrier = carrier(profile);
            NativeGrowthState initial = carrier.hg$getGrowth();
            require(initial != null, "Native society fixture was not enrolled after initialization");
            carrier.hg$setGrowth(new NativeGrowthState(initial.hunterId(),
                    NpcGrowthProfile.awaken(E, D, X), initial.curve(), initial.baseAwakeningPower(),
                    initial.basePowerCeiling(), initial.nativeMasteryPotential(), initial.trainingSessions(),
                    initial.raids(), initial.wins(), initial.lastEvaluationCycle(), initial.sequence()));
            profile.trainingSessions++;
            HunterProgressionRules.awardXp(profile, 20);
            NativeGrowthState trained = carrier.hg$getGrowth();
            require(trained.growth().trainingProgress() == 4 && trained.trainingSessions() == 1
                            && profile.trainingSessions == 1 && profile.xp == 21,
                    "Native society reconnect fixture did not receive exactly one real training award");

            // Freeze this test-only character's activity eligibility while the
            // rendered runner finishes its casts and restarts the server. This
            // probe measures persistence, not random recruitment or raid timing.
            profile.status = HunterLifeStatus.RETIRED;

            fixtureId = id;
            expectedGrowth = trained;
            expectedNativeXp = profile.xp;
            originalProfile = profile;
            data.setDirty();
        } catch (RuntimeException failure) {
            data.allHunterProfiles().remove(profile);
            data.setDirty();
            throw failure;
        }
    }

    /** Call after the old integrated server has stopped and its saved world reopened. */
    public static void afterReconnect(ServerPlayer player) {
        var server = player.getServer();
        require(server != null && server.isSameThread(), "Native society reconnect probe requires the server thread");
        require(fixtureId != null && expectedGrowth != null && originalProfile != null,
                "Native society reconnect probe has no saved fixture expectation");
        HunterSocietySavedData data = HunterSocietySavedData.get(server.overworld());
        SocietyHunterProfile restored = data.getHunterProfile(fixtureId);
        require(restored != null, "Native society character was absent after the saved world reopened");
        require(restored != originalProfile, "Reconnect reused the original in-memory native character");
        NativeGrowthCarrier carrier = carrier(restored);
        require(expectedGrowth.equals(carrier.hg$getGrowth())
                        && restored.xp == expectedNativeXp
                        && restored.trainingSessions == expectedGrowth.trainingSessions()
                        && restored.raids == expectedGrowth.raids()
                        && restored.wins == expectedGrowth.wins(),
                "Native society identity, growth or reward checkpoint changed across actual world save/reopen");

        NativeSocietyGrowthBridge.onNativeAward(restored, 20);
        require(expectedGrowth.equals(carrier.hg$getGrowth()) && restored.xp == expectedNativeXp,
                "Reobserving the restored native outcome duplicated growth or native XP");

        // Remove only the test-owned UUID after every persistence assertion.
        data.allHunterProfiles().remove(restored);
        data.setDirty();
        fixtureId = null;
        expectedGrowth = null;
        expectedNativeXp = 0;
        originalProfile = null;
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
