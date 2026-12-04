package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.story.recovery.NativeGateRecoveryData;
import com.huntersandgates.story.recovery.NativeOfferView;
import com.huntersandgates.story.recovery.NativeTempleRecovery;
import com.huntersandgates.story.recovery.NativeTempleRecovery.Status;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.solocraft.entity.CartenonGateEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.CartenonAwakeningStateMessage;
import net.solocraft.network.compat.LegacyNetworkChannel;
import net.solocraft.util.CartenonProgressSavedData;
import net.solocraft.util.CartenonTempleManager;
import net.solocraft.util.StoryModeIntroManager;

/**
 * Native lifecycle integration fixtures. Explicit offer/pending-state setup tests
 * recovery boundaries and transport, and is not an earned raid or cinematic claim.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class StoryTempleRecoveryGameTests {
    private StoryTempleRecoveryGameTests() {}

    @GameTest(template = "formation_arena", timeoutTicks = 60)
    public static void destroyedNativeOfferRestoresItsAudienceAndRejectsStaleDuplicate(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(StoryTestDimensions.prepare(helper))) {
            var player = fixture.player; prepareFloor(helper, player);
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            int instance = progress.allocateInstance();
            UUID ally = UUID.randomUUID(), outsider = UUID.randomUUID();
            progress.markGateOffered(player.getUUID(), instance);
            var gate = gate(helper, player, instance, Set.of(player.getUUID(), ally));
            CompoundTag oldEntity = gate.saveWithoutId(new CompoundTag());
            CompoundTag nativeBefore = progress.save(new CompoundTag(), player.registryAccess());
            CompoundTag playerBefore = player.getPersistentData().copy();
            double level = fixture.state().Level, xp = fixture.state().Xp, mana = fixture.state().Mana;
            gate.discard();
            helper.assertTrue(NativeTempleRecovery.status(player) == Status.OFFER_RECOVERABLE,
                    "Actual permanent entity removal is recoverable for its original native recipient");

            // Serialize/restore the real SavedData checkpoint before requesting recovery.
            var stored = NativeGateRecoveryData.get(player.server);
            CompoundTag serialized = stored.save(new CompoundTag(), player.registryAccess());
            var restored = NativeGateRecoveryData.load(serialized, player.registryAccess());
            helper.assertTrue(restored.healthy() && serialized.equals(restored.save(new CompoundTag(), player.registryAccess())),
                    "Gate identity, full audience and permanent-removal evidence survive save reload");
            player.server.overworld().getDataStorage().set(NativeGateRecoveryData.NAME, restored);

            var result = NativeTempleRecovery.continueTemple(player);
            helper.assertTrue(result.changed(), "A verified lost invitation must actually restore a native gate");
            var record = NativeGateRecoveryData.get(player.server).offer(instance).orElseThrow();
            var recovered = (CartenonGateEntity) player.serverLevel().getEntity(record.gate());
            helper.assertTrue(recovered != null && !recovered.isRemoved() && !recovered.getUUID().equals(gate.getUUID()),
                    "Restoration creates one actual replacement native gate");
            try {
                helper.assertTrue(recovered.getInstanceId() == instance && recovered.isAllowed(player.getUUID())
                                && recovered.isAllowed(ally) && !recovered.isAllowed(outsider),
                        "Recovery retains the exact original instance and private party audience");
                var stale = SololevelingModEntities.CARTENON_GATE.get().create(player.serverLevel());
                helper.assertTrue(stale != null, "Native stale-save fixture must instantiate");
                stale.load(oldEntity);
                helper.assertTrue(!player.serverLevel().addFreshEntity(stale) && stale.isRemoved(),
                        "A stale original entity reloading after recovery cannot duplicate the invitation");
                long count = player.serverLevel().getEntitiesOfClass(CartenonGateEntity.class,
                        player.getBoundingBox().inflate(24), value -> value.getInstanceId() == instance && !value.isRemoved()).size();
                helper.assertTrue(count == 1, "Exactly one native gate remains for the recovered instance");
                helper.assertTrue(nativeBefore.equals(progress.save(new CompoundTag(), player.registryAccess()))
                                && playerBefore.equals(player.getPersistentData()) && !NativeHunterAccess.isSystemPlayer(player)
                                && fixture.state().Level == level && fixture.state().Xp == xp && fixture.state().Mana == mana,
                        "Recovery writes no native clear, offer, decision, System flag, XP, level, mana or player metadata");
            } finally { recovered.discard(); }
        }
        helper.succeed();
    }

    @GameTest(template = "formation_arena", timeoutTicks = 60)
    public static void unloadedNativeOfferCannotRecoverAndRejoinsAsTheSameGate(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(StoryTestDimensions.prepare(helper))) {
            var player = fixture.player; prepareFloor(helper, player);
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            int instance = progress.allocateInstance(); progress.markGateOffered(player.getUUID(), instance);
            var gate = gate(helper, player, instance, Set.of(player.getUUID()));
            CompoundTag saved = gate.saveWithoutId(new CompoundTag());
            UUID original = gate.getUUID();
            gate.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            helper.assertTrue(NativeTempleRecovery.status(player) == Status.OFFER_NOT_OBSERVED,
                    "Native chunk-unload reason must remain unconfirmed, never destruction evidence");
            helper.assertTrue(!NativeTempleRecovery.continueTemple(player).changed()
                            && NativeGateRecoveryData.get(player.server).offer(instance).orElseThrow().gate().equals(original),
                    "Trying to recover an unloaded gate cannot replace its identity or spawn another gate");
            var rejoined = SololevelingModEntities.CARTENON_GATE.get().create(player.serverLevel());
            helper.assertTrue(rejoined != null, "Native reload fixture must instantiate");
            rejoined.load(saved);
            helper.assertTrue(player.serverLevel().addFreshEntity(rejoined), "The actual original gate must rejoin normally");
            try {
                helper.assertTrue(NativeTempleRecovery.status(player) == Status.GATE_READY && rejoined.getUUID().equals(original),
                        "Reload restores ordinary entry to the same native offer");
            } finally { rejoined.discard(); }
        }
        helper.succeed();
    }

    @GameTest(template = "formation_arena", timeoutTicks = 60)
    public static void nativeOfferRecoveryRejectsForeignAudienceSystemAndRecordedDecline(GameTestHelper helper) {
        try (var owner = TestHunters.awakened(StoryTestDimensions.prepare(helper)); var invited = TestHunters.awakened(StoryTestDimensions.prepare(helper));
             var stranger = TestHunters.awakened(StoryTestDimensions.prepare(helper))) {
            prepareFloor(helper, owner.player);
            invited.player.setPos(owner.player.position()); stranger.player.setPos(owner.player.position());
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            int instance = progress.allocateInstance();
            for (var fixture : List.of(owner, invited, stranger)) progress.markGateOffered(fixture.player.getUUID(), instance);
            var gate = gate(helper, owner.player, instance, Set.of(owner.player.getUUID(), invited.player.getUUID()));
            gate.discard();
            helper.assertTrue(NativeTempleRecovery.status(stranger.player) == Status.NO_VERIFIED_RECEIPT
                            && !NativeTempleRecovery.continueTemple(stranger.player).changed(),
                    "Even a positive native instance cannot recover another party's private gate");
            progress.resolve(owner.player.getUUID(), false);
            invited.state().Player = true; // Explicit negative-fixture state, never recovery behavior.
            CompoundTag nativeBefore = progress.save(new CompoundTag(), owner.player.registryAccess());
            helper.assertTrue(NativeTempleRecovery.status(owner.player) == Status.DECISION_RECORDED
                            && !NativeTempleRecovery.continueTemple(owner.player).changed(),
                    "Recorded native decline is terminal for this service");
            helper.assertTrue(NativeTempleRecovery.status(invited.player) == Status.SYSTEM_ACTIVE
                            && !NativeTempleRecovery.continueTemple(invited.player).changed(),
                    "An existing System player cannot repeat initial acquisition");
            helper.assertTrue(nativeBefore.equals(progress.save(new CompoundTag(), owner.player.registryAccess()))
                            && !owner.state().Player && invited.state().Player,
                    "Denied recovery leaves both native decisions and System flags unchanged");
        }
        helper.succeed();
    }

    @GameTest(template = "formation_arena", timeoutTicks = 60)
    public static void distantOrOccludedNativeGateDoesNotBecomeARecoveryOffer(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(StoryTestDimensions.prepare(helper))) {
            var player = fixture.player; prepareFloor(helper, player);
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            int instance = progress.allocateInstance(); progress.markGateOffered(player.getUUID(), instance);
            var gate = gate(helper, player, instance, Set.of(player.getUUID()));
            try {
                BlockPos origin = player.blockPosition();
                for (int y = 0; y <= 7; y++) for (int z = -3; z <= 3; z++)
                    player.serverLevel().setBlock(origin.offset(1, y, z), Blocks.STONE.defaultBlockState(), 2);
                helper.assertTrue(!player.hasLineOfSight(gate) && NativeTempleRecovery.status(player) == Status.GATE_WAITING
                                && !NativeTempleRecovery.continueTemple(player).changed(),
                        "A wall blocks journal gate interaction without claiming that the gate disappeared");
                player.setPos(player.getX() - 40, player.getY(), player.getZ());
                helper.assertTrue(NativeTempleRecovery.status(player) == Status.GATE_WAITING
                                && !NativeTempleRecovery.continueTemple(player).changed(),
                        "A loaded gate outside local discovery remains waiting, not recoverable");
            } finally { gate.discard(); }
        }
        helper.succeed();
    }

    @GameTest(template = "formation_arena", timeoutTicks = 60)
    public static void instanceAssociationWithoutNativeOfferCannotAuthorizeReplacement(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(StoryTestDimensions.prepare(helper))) {
            var player = fixture.player; prepareFloor(helper, player);
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            int instance = progress.allocateInstance(); progress.associateInstance(player.getUUID(), instance);
            helper.assertTrue((Object) progress instanceof NativeOfferView
                            && !((NativeOfferView) (Object) progress).huntersgates$hasInitialOffer(player.getUUID()),
                    "Read-only native mixin distinguishes an association from an actual offer");
            var gate = gate(helper, player, instance, Set.of(player.getUUID()));
            gate.discard();
            helper.assertTrue(NativeGateRecoveryData.get(player.server).offer(instance).isEmpty()
                            && NativeTempleRecovery.status(player) == Status.NO_VERIFIED_RECEIPT
                            && !NativeTempleRecovery.continueTemple(player).changed(),
                    "A synthetic gate or raw association cannot mint a recoverable earned invitation");
        }
        helper.succeed();
    }

    @GameTest(template = "formation_arena", timeoutTicks = 60)
    public static void deniedNativeRecoverySpawnPreservesTheOriginalReceiptForRetry(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(StoryTestDimensions.prepare(helper))) {
            var player = fixture.player; prepareFloor(helper, player);
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            int instance = progress.allocateInstance(); progress.markGateOffered(player.getUUID(), instance);
            var gate = gate(helper, player, instance, Set.of(player.getUUID())); gate.discard();
            var original = NativeGateRecoveryData.get(player.server).offer(instance).orElseThrow();
            Consumer<EntityJoinLevelEvent> cancel = event -> {
                if (event.getEntity() instanceof CartenonGateEntity candidate && candidate.getInstanceId() == instance)
                    event.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, cancel);
            try {
                var denied = NativeTempleRecovery.continueTemple(player);
                helper.assertTrue(!denied.changed() && denied.status() == Status.RECOVERY_FAILED
                                && original.equals(NativeGateRecoveryData.get(player.server).offer(instance).orElseThrow()),
                        "A canceled actual entity insertion rolls the checkpoint back to the original lost gate");
            } finally { NeoForge.EVENT_BUS.unregister(cancel); }
            var retried = NativeTempleRecovery.continueTemple(player);
            helper.assertTrue(retried.changed(), "A denied spawn must not consume the verified native recovery opportunity");
            var current = NativeGateRecoveryData.get(player.server).offer(instance).orElseThrow();
            var recovered = player.serverLevel().getEntity(current.gate());
            helper.assertTrue(recovered instanceof CartenonGateEntity, "Retry creates a real native gate after denial is removed");
            recovered.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void pendingNativeTemplePromptReopensAfterSerializedPlayerReconnectWithoutResolving(GameTestHelper helper) {
        StoryTestDimensions.prepare(helper);
        CompoundTag saved;
        UUID owner;
        com.mojang.authlib.GameProfile identity;
        int instance;
        var temple = helper.getLevel().getServer().getLevel(CartenonTempleManager.CARTENON_DIMENSION);
        helper.assertTrue(temple != null, "Locked native temple dimension must exist for continuation");
        try (var fixture = TestHunters.awakened(StoryTestDimensions.prepare(helper))) {
            var player = fixture.player; owner = player.getUUID(); identity = player.getGameProfile();
            var progress = CartenonProgressSavedData.get(helper.getLevel());
            instance = progress.allocateInstance(); progress.markGateOffered(owner, instance);
            var origin = StoryModeIntroManager.cartenonInstanceOrigin(instance);
            player.teleportTo(temple, origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 8.5, 0, 0);
            player.getPersistentData().putInt("slr_cartenon_instance", instance);
            player.getPersistentData().putBoolean("slr_cartenon_awakening_pending", true);
            verifyOriginalPrompt(helper, fixture);
            saved = player.saveWithoutId(new CompoundTag());
        }
        try (var rejoined = TestHunters.reconnecting(helper, identity)) {
            rejoined.player.load(saved);
            var origin = StoryModeIntroManager.cartenonInstanceOrigin(instance);
            rejoined.player.teleportTo(temple, origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 8.5, 0, 0);
            helper.assertTrue(rejoined.player.getUUID().equals(owner),
                    "The returning authenticated profile retains its original native identity");
            helper.assertTrue(rejoined.player.getPersistentData().getBoolean("slr_cartenon_awakening_pending"),
                    "The serialized native pending choice survives the reconnect fixture");
            verifyOriginalPrompt(helper, rejoined);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void futureNativeGateRecoveryCheckpointIsRetainedWithoutRecovery(GameTestHelper helper) {
        CompoundTag future = new CompoundTag(); future.putInt("schema", 999); future.putString("unrecognized", "retain exact original");
        var restored = NativeGateRecoveryData.load(future, helper.getLevel().registryAccess());
        helper.assertTrue(!restored.healthy() && restored.offer(1).isEmpty()
                        && future.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "A future recovery checkpoint cannot fabricate an offer or discard its unknown data");
        helper.succeed();
    }

    private static void verifyOriginalPrompt(GameTestHelper helper, TestHunters fixture) {
        var player = fixture.player;
        var progress = CartenonProgressSavedData.get(player.server.overworld());
        CompoundTag nativeBefore = progress.save(new CompoundTag(), player.registryAccess());
        CompoundTag playerBefore = player.getPersistentData().copy();
        fixture.drainOutboundPackets();
        helper.assertTrue(NativeTempleRecovery.status(player) == Status.CHOICE_PENDING,
                "Only a pending choice inside the matching actual temple can reopen");
        var result = NativeTempleRecovery.continueTemple(player);
        boolean open = false;
        for (var packet : fixture.drainOutboundPackets()) {
            if (packet instanceof ClientboundCustomPayloadPacket payload
                    && payload.payload() instanceof LegacyNetworkChannel.LegacyPayload legacy
                    && legacy.message() instanceof CartenonAwakeningStateMessage message) {
                var bytes = new FriendlyByteBuf(Unpooled.buffer());
                try { CartenonAwakeningStateMessage.buffer(message, bytes); open |= bytes.readBoolean(); }
                finally { bytes.release(); }
            }
        }
        helper.assertTrue(result.changed() && open, "Continuation sends the actual native open-choice payload through the real listener");
        helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player) && !progress.isResolved(player.getUUID())
                        && nativeBefore.equals(progress.save(new CompoundTag(), player.registryAccess()))
                        && playerBefore.equals(player.getPersistentData()),
                "Reopening the native prompt creates no decision, grant, protection change or new pending flag");
    }

    private static void prepareFloor(GameTestHelper helper, ServerPlayer player) {
        BlockPos centre = helper.absolutePos(new BlockPos(16, 4, 16));
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            helper.getLevel().setBlock(centre.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
            for (int y = 0; y <= 7; y++) helper.getLevel().setBlock(centre.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        player.setPos(centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5);
    }

    private static CartenonGateEntity gate(GameTestHelper helper, ServerPlayer owner, int instance, Set<UUID> audience) {
        var gate = SololevelingModEntities.CARTENON_GATE.get().create(owner.serverLevel());
        helper.assertTrue(gate != null, "Locked native gate entity type must instantiate");
        gate.configure(owner.getUUID(), audience, instance);
        gate.moveTo(owner.getX() + 3, owner.getY(), owner.getZ(), 0, 0);
        helper.assertTrue(owner.serverLevel().addFreshEntity(gate), "Native gate fixture must enter the real entity manager");
        return gate;
    }
}
