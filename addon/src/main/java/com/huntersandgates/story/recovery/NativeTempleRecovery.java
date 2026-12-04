package com.huntersandgates.story.recovery;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.story.NativeStoryBridge;
import com.huntersandgates.story.recovery.NativeGateRecoveryData.Offer;
import com.huntersandgates.story.recovery.NativeGateRecoveryData.Presence;
import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.solocraft.SololevelingMod;
import net.solocraft.entity.CartenonGateEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.CartenonAwakeningStateMessage;
import net.solocraft.network.compat.PacketDistributor;
import net.solocraft.util.CartenonProgressSavedData;
import net.solocraft.util.CartenonTempleManager;
import net.solocraft.util.StoryModeIntroManager;
import net.solocraft.util.StoryModeIntroSavedData;

/**
 * Explicit player continuation of an existing native offer. Gate recovery requires
 * observed permanent removal, its full original audience and the still-valid native
 * offer. No initial offer, decision, System flag, dungeon receipt or reward is written.
 */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class NativeTempleRecovery {
    private static final double INTERACTION_RANGE = 6.0;
    private static final String PENDING = "slr_cartenon_awakening_pending";
    private static final String INSTANCE = "slr_cartenon_instance";
    private static final String FINALE = "slr_cartenon_finale_gate";
    private static final int[][] DIRECTIONS = {{1,0},{0,1},{-1,0},{0,-1},{1,1},{-1,1},{-1,-1},{1,-1}};

    private NativeTempleRecovery() {}

    public enum Status {
        UNAVAILABLE(false, "The temple route is unavailable right now."),
        NO_OFFER(false, "Continue eligible native dungeon runs until the temple offers an invitation."),
        SYSTEM_ACTIVE(false, "Your System is already active. The later return trial uses its own invitation."),
        DECISION_RECORDED(false, "The temple has recorded your decision. Continuing this journal cannot reverse it."),
        INTRO_IN_PROGRESS(false, "Continue your native introduction and its current expedition objectives."),
        TEMPLE_IN_PROGRESS(false, "Continue the encounter inside your temple. Its own choice will appear when earned."),
        CHOICE_PENDING(true, "Your original temple choice is ready. Continue to reopen its selection prompt."),
        CHOICE_UNAVAILABLE(false, "Your native choice is still pending outside its recorded temple. Recovery will preserve that choice until the encounter can resume."),
        GATE_READY(true, "Your native gate is within reach. Continue to enter the temple through it."),
        OFFER_RECOVERABLE(true, "Your recorded gate was permanently removed. Continue to restore that same invitation nearby."),
        RETURN_TO_OVERWORLD(false, "Your lost invitation can be restored after you return to the Overworld."),
        GATE_WAITING(false, "Your gate still exists. Approach it until it is visible and within six blocks."),
        OFFER_NOT_OBSERVED(false, "Your gate is not currently loaded. Return to its last known area; this does not prove it was destroyed."),
        NO_VERIFIED_RECEIPT(false, "The native invitation exists, but its original gate has no verified recovery receipt. Find the existing gate to continue."),
        CONFLICT(false, "The saved gate identities disagree. Recovery is paused to preserve the existing invitation."),
        NO_SAFE_SPACE(false, "There is no clear, loaded space nearby for your gate. Stand on open solid ground and try again."),
        RECOVERY_FAILED(false, "The gate could not be restored here. Your existing invitation is unchanged.");

        private final boolean actionable;
        private final String message;
        Status(boolean actionable, String message) { this.actionable = actionable; this.message = message; }
        public boolean actionable() { return actionable; }
        public String message() { return message; }
    }

    public record Result(Status status, boolean changed, String message) {}

    /** Read-only projection; never generates a gate, loads a chunk, enters or settles an encounter. */
    public static Status status(ServerPlayer player) {
        if (!available(player)) return Status.UNAVAILABLE;
        var snapshot = NativeStoryBridge.observe(player);
        if (snapshot.systemPlayer()) return Status.SYSTEM_ACTIVE;
        if (snapshot.nativeTempleResolved()) return Status.DECISION_RECORDED;
        if (snapshot.inTemple()) {
            if (snapshot.nativeAwakeningChoicePending()
                    && player.getPersistentData().getInt(INSTANCE) == snapshot.nativeTempleInstance()
                    && StoryModeIntroManager.canResolveAwakening(player)) return Status.CHOICE_PENDING;
            return Status.TEMPLE_IN_PROGRESS;
        }
        if (player.getPersistentData().getBoolean(PENDING)) return Status.CHOICE_UNAVAILABLE;
        if (nearbyGate(player).isPresent()) return Status.GATE_READY;
        if (snapshot.nativeStoryIntroActive()) return Status.INTRO_IN_PROGRESS;
        int instance = snapshot.nativeTempleInstance();
        if (instance <= 0) return Status.NO_OFFER;
        if (!snapshot.templeDimensionPresent()) return Status.UNAVAILABLE;
        var progress = CartenonProgressSavedData.get(player.server.overworld());
        if (!hasOffer(progress, player.getUUID())) return Status.NO_VERIFIED_RECEIPT;
        var data = NativeGateRecoveryData.get(player.server);
        if (!data.healthy()) return Status.CONFLICT;
        var saved = data.offer(instance);
        if (saved.isEmpty() || !saved.get().audience().contains(player.getUUID())) return Status.NO_VERIFIED_RECEIPT;
        Offer offer = saved.get();
        if (offer.presence() == Presence.CONFLICT) return Status.CONFLICT;
        Entity loaded = loadedEntity(player, offer);
        if (loaded != null) {
            if (!(loaded instanceof CartenonGateEntity gate) || !matches(gate, offer)) return Status.CONFLICT;
            if (!gate.isRemoved() && gate.isAlive()) return Status.GATE_WAITING;
        }
        if (offer.presence() != Presence.DESTROYED) return Status.OFFER_NOT_OBSERVED;
        return player.level().dimension().equals(Level.OVERWORLD) ? Status.OFFER_RECOVERABLE : Status.RETURN_TO_OVERWORLD;
    }

    /** Only call for an authenticated, explicit player action; all eligibility is rechecked here. */
    public static Result continueTemple(ServerPlayer player) {
        Status current = status(player);
        if (!current.actionable()) return new Result(current, false, current.message());
        if (current == Status.CHOICE_PENDING) {
            // The existing native client screen sends its existing native decision packet.
            // Sending this view neither creates a pending choice nor chooses an answer.
            SololevelingMod.PACKET_HANDLER.send(PacketDistributor.PLAYER.with(() -> player),
                    new CartenonAwakeningStateMessage(true));
            return new Result(current, true, "The temple's original choice is open. Make your decision in that prompt.");
        }
        if (current == Status.GATE_READY) {
            var gate = nearbyGate(player);
            if (gate.isEmpty()) return new Result(Status.GATE_WAITING, false, Status.GATE_WAITING.message());
            CartenonTempleManager.enterGate(player, gate.get());
            return new Result(status(player), true, "Entry requested through your native gate. The temple will finish preparing your encounter.");
        }
        return restoreRemovedOffer(player);
    }

    /** Captures live native gates, including loaded gates from saves predating this feature. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !(event.getEntity() instanceof CartenonGateEntity gate)) return;
        var observed = observedOffer(gate, level);
        if (observed.isEmpty()) return;
        var data = NativeGateRecoveryData.get(level.getServer());
        if (!data.healthy()) return;
        Offer incoming = observed.get();
        var existing = data.offer(incoming.instance());
        if (existing.isPresent()) {
            Offer prior = existing.get();
            if (!prior.sameAudience(incoming)) {
                data.record(prior.at(prior.dimension(), prior.position(), Presence.CONFLICT));
                return;
            }
            if (!prior.gate().equals(incoming.gate())) {
                // One native instance has one original offer. Reject a stale original
                // that reloads after its replacement, instead of spawning two offers.
                event.setCanceled(true);
                gate.discard();
                return;
            }
            if (prior.presence() == Presence.CONFLICT) return;
        }
        data.record(incoming);
    }

    /** Unload/transfer is explicitly distinct from observed destruction. */
    @SubscribeEvent
    public static void left(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !(event.getEntity() instanceof CartenonGateEntity gate)) return;
        Entity.RemovalReason reason = gate.getRemovalReason();
        if (reason == null) return;
        var data = NativeGateRecoveryData.get(level.getServer());
        var saved = data.offer(gate.getInstanceId());
        if (saved.isEmpty() || !saved.get().gate().equals(gate.getUUID()) || saved.get().presence() == Presence.CONFLICT) return;
        Offer offer = saved.get();
        // A destination join can precede the source level's transfer callback.
        // That stale callback must not overwrite the live destination identity.
        if (!offer.dimension().equals(level.dimension().location().toString())) return;
        if (!matches(gate, offer)) {
            data.record(offer.at(offer.dimension(), offer.position(), Presence.CONFLICT));
            return;
        }
        Presence state = reason.shouldDestroy() ? Presence.DESTROYED : Presence.UNLOADED;
        data.record(offer.at(level.dimension().location().toString(), gate.blockPosition(), state));
    }

    private static boolean available(ServerPlayer player) {
        return player != null && player.getServer() != null && player.server.isSameThread()
                && player.isAlive() && !player.isRemoved() && !player.isCreative() && !player.isSpectator()
                && NativeHunterAccess.isAvailable(player);
    }

    private static boolean hasOffer(CartenonProgressSavedData progress, UUID player) {
        return (Object) progress instanceof NativeOfferView view && view.huntersgates$hasInitialOffer(player);
    }

    private static Optional<CartenonGateEntity> nearbyGate(ServerPlayer player) {
        var progress = CartenonProgressSavedData.get(player.server.overworld());
        int instance = progress.instanceFor(player.getUUID());
        if (instance <= 0 || progress.isResolved(player.getUUID()) || NativeHunterAccess.isSystemPlayer(player)
                || player.server.getLevel(CartenonTempleManager.CARTENON_DIMENSION) == null) return Optional.empty();
        return player.serverLevel().getEntitiesOfClass(CartenonGateEntity.class,
                        player.getBoundingBox().inflate(INTERACTION_RANGE), gate -> !gate.isRemoved() && gate.isAlive()
                                && !gate.getPersistentData().getBoolean(FINALE) && gate.getInstanceId() == instance
                                && gate.isAllowed(player.getUUID()) && player.distanceToSqr(gate) <= INTERACTION_RANGE * INTERACTION_RANGE
                                && player.hasLineOfSight(gate)).stream()
                .min(java.util.Comparator.<CartenonGateEntity>comparingDouble(player::distanceToSqr)
                        .thenComparing(gate -> gate.getUUID().toString()));
    }

    private static Optional<Offer> observedOffer(CartenonGateEntity gate, ServerLevel level) {
        if (gate.getInstanceId() <= 0 || gate.getPersistentData().getBoolean(FINALE)
                || gate.getTags().contains("slr_story_intro_gate")) return Optional.empty();
        CompoundTag nativeGate = new CompoundTag();
        gate.addAdditionalSaveData(nativeGate);
        if (!nativeGate.hasUUID("Owner")) return Optional.empty();
        UUID owner = nativeGate.getUUID("Owner");
        var intro = StoryModeIntroSavedData.get(level.getServer());
        if (intro.isActive() && intro.isOwner(owner)) return Optional.empty();
        var progress = CartenonProgressSavedData.get(level);
        if (progress.instanceFor(owner) != gate.getInstanceId() || !hasOffer(progress, owner)) return Optional.empty();
        var members = nativeGate.getList("AllowedPlayers", Tag.TAG_COMPOUND);
        if (members.isEmpty() || members.size() > NativeGateRecoveryData.MAX_AUDIENCE) return Optional.empty();
        var audience = new HashSet<UUID>();
        for (Tag element : members) {
            CompoundTag member = (CompoundTag) element;
            if (!member.hasUUID("Player")) return Optional.empty();
            audience.add(member.getUUID("Player"));
        }
        if (!audience.contains(owner)) return Optional.empty();
        return Optional.of(new Offer(gate.getInstanceId(), gate.getUUID(), owner, audience,
                level.dimension().location().toString(), gate.blockPosition(), Presence.LIVE));
    }

    private static boolean matches(CartenonGateEntity gate, Offer offer) {
        if (gate.getInstanceId() != offer.instance() || gate.getPersistentData().getBoolean(FINALE)) return false;
        CompoundTag nativeGate = new CompoundTag(); gate.addAdditionalSaveData(nativeGate);
        if (!nativeGate.hasUUID("Owner") || !offer.owner().equals(nativeGate.getUUID("Owner"))) return false;
        var audience = nativeGate.getList("AllowedPlayers", Tag.TAG_COMPOUND);
        if (audience.size() != offer.audience().size()) return false;
        var ids = new HashSet<UUID>();
        for (Tag element : audience) {
            CompoundTag member = (CompoundTag) element;
            if (!member.hasUUID("Player")) return false;
            ids.add(member.getUUID("Player"));
        }
        return ids.equals(offer.audience());
    }

    private static Entity loadedEntity(ServerPlayer player, Offer offer) {
        var level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(offer.dimension())));
        return level == null ? null : level.getEntity(offer.gate());
    }

    private static Result restoreRemovedOffer(ServerPlayer player) {
        // Same-thread execution still rechecks before creating any entity.
        if (status(player) != Status.OFFER_RECOVERABLE) {
            Status current = status(player); return new Result(current, false, current.message());
        }
        var progress = CartenonProgressSavedData.get(player.server.overworld());
        var data = NativeGateRecoveryData.get(player.server);
        Offer original = data.offer(progress.instanceFor(player.getUUID())).orElseThrow();
        CartenonGateEntity gate = SololevelingModEntities.CARTENON_GATE.get().create(player.serverLevel());
        if (gate == null) return new Result(Status.RECOVERY_FAILED, false, Status.RECOVERY_FAILED.message());
        gate.configure(original.owner(), original.audience(), original.instance());
        Optional<BlockPos> safe = safePosition(player, gate);
        if (safe.isEmpty()) return new Result(Status.NO_SAFE_SPACE, false, Status.NO_SAFE_SPACE.message());
        BlockPos position = safe.get();
        gate.moveTo(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, player.getYRot() + 180, 0);
        Offer replacement = original.replacement(gate.getUUID(), player.level().dimension().location().toString(), position);
        if (!data.record(replacement)) return new Result(Status.RECOVERY_FAILED, false, Status.RECOVERY_FAILED.message());
        if (!player.serverLevel().addFreshEntity(gate)) {
            data.record(original);
            return new Result(Status.RECOVERY_FAILED, false, Status.RECOVERY_FAILED.message());
        }
        return new Result(status(player), true, "Your original temple invitation has been restored nearby. Its audience and encounter are unchanged. Approach the gate to enter.");
    }

    /** At most 72 nearby positions, loaded chunks only; never clears blocks or creates platforms. */
    private static Optional<BlockPos> safePosition(ServerPlayer player, CartenonGateEntity gate) {
        ServerLevel level = player.serverLevel();
        for (int radius : new int[]{3,5,7}) for (int[] direction : DIRECTIONS) for (int dy : new int[]{0,1,-1}) {
            BlockPos position = player.blockPosition().offset(direction[0] * radius, dy, direction[1] * radius);
            gate.moveTo(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, 0, 0);
            AABB bounds = gate.getBoundingBox();
            if (bounds.minY <= level.getMinBuildHeight() || bounds.maxY >= level.getMaxBuildHeight()
                    || !level.getWorldBorder().isWithinBounds(bounds) || !loaded(level, bounds.inflate(1))) continue;
            if (!level.getBlockState(position.below()).isFaceSturdy(level, position.below(), Direction.UP)
                    || !level.getFluidState(position).isEmpty() || !level.noCollision(gate, bounds)
                    || bounds.intersects(player.getBoundingBox())) continue;
            return Optional.of(position);
        }
        return Optional.empty();
    }

    private static boolean loaded(ServerLevel level, AABB bounds) {
        int minX = net.minecraft.util.Mth.floor(bounds.minX) >> 4, maxX = net.minecraft.util.Mth.floor(bounds.maxX) >> 4;
        int minZ = net.minecraft.util.Mth.floor(bounds.minZ) >> 4, maxZ = net.minecraft.util.Mth.floor(bounds.maxZ) >> 4;
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++)
            if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return true;
    }
}
