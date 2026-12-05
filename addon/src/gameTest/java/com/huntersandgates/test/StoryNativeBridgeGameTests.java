package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.story.NativeStoryBridge;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.CartenonGateEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.util.CartenonProgressSavedData;

/** Native state fixtures verify observation, never claim actual dungeon playthrough acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class StoryNativeBridgeGameTests {
    private StoryNativeBridgeGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void observerPreservesNativeProgressionAndSavedReceipts(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            fixture.state().Level = 17;
            fixture.state().Xp = 41;
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            CompoundTag before = progress.save(new CompoundTag(), helper.getLevel().registryAccess());
            CompoundTag playerBefore = player.getPersistentData().copy();
            String rank = NativeHunterAccess.rank(player);
            double mana = NativeHunterAccess.mana(player);
            var snapshot = NativeStoryBridge.observe(player);
            helper.assertTrue(snapshot.available() && snapshot.awakened() && !snapshot.systemPlayer()
                            && !snapshot.nativeTempleResolved() && !snapshot.nativeTempleAccepted()
                            && snapshot.nativeTempleInstance() == 0 && snapshot.nearbyGate().isEmpty(),
                    "Observation reports existing awakening without inventing a temple receipt or System");
            helper.assertTrue(before.equals(progress.save(new CompoundTag(), helper.getLevel().registryAccess()))
                            && playerBefore.equals(player.getPersistentData())
                            && fixture.state().Level == 17 && fixture.state().Xp == 41
                            && NativeHunterAccess.rank(player).equals(rank) && NativeHunterAccess.mana(player) == mana,
                    "Opening the journal changes no native receipt, player metadata, rank, XP or mana");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void existingSystemAndAcceptedOrDeclinedTempleRemainDistinct(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            fixture.state().Player = true; // Explicit fixture setup, not an earned completion.
            var existing = NativeStoryBridge.observe(player);
            helper.assertTrue(existing.systemPlayer() && !existing.nativeTempleResolved()
                            && !existing.nativeTempleAccepted(),
                    "An existing System is observed without inventing an accepted temple trial");
            progress.resolve(player.getUUID(), false); // Native decline receipt fixture.
            var declined = NativeStoryBridge.observe(player);
            helper.assertTrue(declined.nativeTempleResolved() && !declined.nativeTempleAccepted()
                            && declined.systemPlayer(),
                    "A terminal native decline remains visible even if another source already enabled the System");
            fixture.state().Player = false;
            progress.resolve(player.getUUID(), true); // Test an incomplete native transition.
            var partial = NativeStoryBridge.observe(player);
            helper.assertTrue(partial.nativeTempleAccepted() && !partial.systemPlayer(),
                    "An accepted receipt does not grant or imply a missing native Player flag");
            fixture.state().Player = true;
            var accepted = NativeStoryBridge.observe(player);
            helper.assertTrue(accepted.nativeTempleAccepted() && accepted.systemPlayer(),
                    "Both actual native facts can be reported after native settlement");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gateDiscoveryRequiresItsRealAudienceInstanceAndLocalPresence(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            int instance = progress.allocateInstance();
            progress.markGateOffered(player.getUUID(), instance);
            CartenonGateEntity gate = (CartenonGateEntity) SololevelingModEntities.CARTENON_GATE.get().create(helper.getLevel());
            helper.assertTrue(gate != null, "Native Cartenon gate type must exist");
            UUID stranger = UUID.randomUUID();
            gate.configure(stranger, List.of(stranger), instance);
            gate.setPos(player.getX() + 2, player.getY(), player.getZ());
            helper.assertTrue(helper.getLevel().addFreshEntity(gate), "Native gate fixture is loaded");
            try {
                helper.assertTrue(NativeStoryBridge.observe(player).nearbyGate().isEmpty(),
                        "Nearby private gates are not disclosed to an uninvited player");
                gate.configure(player.getUUID(), List.of(player.getUUID()), instance + 1);
                helper.assertTrue(NativeStoryBridge.observe(player).nearbyGate().isEmpty(),
                        "An unrelated or finale instance is not an initial story discovery");
                gate.configure(player.getUUID(), List.of(player.getUUID()), instance);
                var seen = NativeStoryBridge.observe(player).nearbyGate().orElseThrow(
                        () -> new AssertionError("An allowed visible native gate must be discoverable"));
                helper.assertTrue(seen.id().equals(gate.getUUID()) && seen.instance() == instance
                                && seen.distance() <= NativeStoryBridge.DISCOVERY_RANGE,
                        "Discovery retains the actual entity and native instance identities");
                gate.setPos(player.getX() + NativeStoryBridge.DISCOVERY_RANGE + 4, player.getY(), player.getZ());
                helper.assertTrue(NativeStoryBridge.observe(player).nearbyGate().isEmpty(),
                        "The observer does not locate distant or unloaded gates");
                helper.assertTrue(progress.instanceFor(player.getUUID()) == instance
                                && !progress.isResolved(player.getUUID()),
                        "Losing local sight neither cancels an offer nor invents a completion");
            } finally { gate.discard(); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void returnTrialAbsenceDoesNotInventEligibilityOrEra(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var snapshot = NativeStoryBridge.observe(fixture.player);
            helper.assertTrue(snapshot.returnTrial().available() == ModList.get().isLoaded("slrdungeons"),
                    "The optional provider reports its actual availability");
            if (!snapshot.returnTrial().available()) {
                helper.assertTrue(!snapshot.returnTrial().unlocked() && !snapshot.returnTrial().inTrial()
                                && !snapshot.returnTrial().cleared() && snapshot.returnTrial().requiredLevel() == -1,
                        "Provider absence does not imply a level-60 entitlement or a cleared trial");
            } else {
                helper.assertTrue(snapshot.returnTrial().requiredLevel() >= 0,
                        "The available provider supplies its actual configured requirement");
            }
            if (ModList.get().isLoaded("hunter_society")) {
                OptionalEraFixture.verifyUnconfigured(helper, fixture.player);
            } else {
                helper.assertTrue(snapshot.eraId().isEmpty(), "An absent era owner cannot invent a starting era");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void returnTrialEntryNeedsAdmittedOccupantInsideTheRecordedHall(GameTestHelper helper) {
        if (ModList.get().isLoaded("slrdungeons")) OptionalReturnFixture.verify(helper);
        helper.succeed();
    }

    /** Scope this observation to absent native history even on a reused disposable test world. */
    private static final class OptionalEraFixture {
        private static void verifyUnconfigured(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player) {
            var owner = com.huntersandgates.society.SocietyServices.nativeData(player.server);
            var carrier = (com.huntersandgates.history.ChronicleCarrier) (Object) owner;
            var original = carrier.hg$getChronicleSnapshot();
            boolean dirty = owner.isDirty();
            try {
                carrier.hg$setChronicleSnapshot(com.huntersandgates.history.ChronicleStorage.Snapshot.absent());
                helper.assertTrue(NativeStoryBridge.observe(player).eraId().isEmpty(),
                        "An unconfigured native history owner has no invented starting era");
                helper.assertTrue(carrier.hg$getChronicleSnapshot().chronicle() == null,
                        "Observation cannot initialize the absent native history");
            } finally {
                carrier.hg$setChronicleSnapshot(original);
                owner.setDirty(dirty);
            }
        }
    }

    /** The absence profile must not resolve any optional-provider class. */
    private static final class OptionalReturnFixture {
        private static void verify(GameTestHelper helper) {
            try (var fixture = TestHunters.awakened(helper)) {
                var player = fixture.player;
                var trial = fr.saruki.slrdungeons.trial.StatueTrialData.get(player.server.overworld());
                var priorCentre = trial.centre();
                var priorOccupant = trial.occupant();
                var centre = player.blockPosition().offset(128, 0, 0);
                try {
                    trial.setCentre(centre);
                    trial.setOccupant(player.getUUID());
                    helper.assertTrue(fr.saruki.slrdungeons.trial.StatueTrialHandler.inTrial(player)
                                    && !NativeStoryBridge.observe(player).returnTrial().inTrial(),
                            "Native trial bookkeeping outside the hall is not a witnessed entry");
                    player.setPos(centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5);
                    helper.assertTrue(NativeStoryBridge.observe(player).returnTrial().inTrial(),
                            "The admitted occupant physically inside its native hall is observed");
                    trial.setOccupant(UUID.randomUUID());
                    helper.assertTrue(!NativeStoryBridge.observe(player).returnTrial().inTrial(),
                            "Physical proximity cannot claim somebody else's native trial");
                } finally {
                    trial.setCentre(priorCentre);
                    trial.setOccupant(priorOccupant);
                }
            }
        }
    }
}
