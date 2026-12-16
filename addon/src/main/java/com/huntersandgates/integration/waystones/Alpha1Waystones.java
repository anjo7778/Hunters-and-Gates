package com.huntersandgates.integration.waystones;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.destruction.DestructionService;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeGatePreparation;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.tournament.TournamentSuppression;
import com.mojang.datafixers.util.Either;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.blay09.mods.waystones.api.MutableWaystone;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneStyles;
import net.blay09.mods.waystones.api.WaystoneTeleportContext;
import net.blay09.mods.waystones.api.WaystoneTypes;
import net.blay09.mods.waystones.api.WaystoneVisibility;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.blay09.mods.waystones.api.error.WaystoneTeleportError;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEntityEvent;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.util.JobChangeQuestManager;

/** Optional adapter for the pinned Waystones API. No travel registry or payment owner. */
public final class Alpha1Waystones {
    private static boolean registered;
    private static final int ATTACK_RECOVERY_TICKS = 200;
    private static final int MAX_PENDING_PREPARATIONS = 256;
    private static final Map<ServerPlayer, PendingPreparation> PENDING = new IdentityHashMap<>();

    private Alpha1Waystones() {}

    /** The caller must check both provider mod IDs before loading this class. */
    public static void init() {
        if (!registered) {
            registered = true;
            NeoForge.EVENT_BUS.register(Alpha1Waystones.class);
        }
    }

    // Scope the refusal hooks to this server's installed generation. No new release
    // profile, automatic hub placement, activation, cost override or client opt-in.
    private static boolean guarded(WaystoneTeleportContext context) {
        if (Alpha1Profile.reducedRuntime()) return true;
        var actor = context.getEntity();
        var server = actor == null ? null : actor.getServer();
        return server != null && (DestructionService.boundInstallation(server) != null
                || com.huntersandgates.city.ui.ImportedDeskRouting.hasReservations(server.overworld()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void beforeStart(WaystoneTeleportEvent.Pre event) {
        if (!guarded(event.getContext())) return;
        String refusal = reason(event.getContext(), false);
        if (refusal != null) {
            event.setCanceled(true);
            notifyPlayer(event.getContext(), refusal);
        }
    }

    /** Waystones' Prepare cancellation flag is not consumed. Its supported task result is. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void beforePreparation(WaystoneTeleportEvent.Prepare event) {
        if (!guarded(event.getContext())) return;
        var context = event.getContext();
        String initialRefusal = reason(context, false);
        if (initialRefusal != null) {
            // Also prevents a forced invalid request from loading destination chunks.
            event.getChunkPositions().clear();
            event.addPreparationTask(previous -> CompletableFuture.completedFuture(
                    previous.right().isPresent() ? previous : refusal(context, initialRefusal)));
            return;
        }
        ServerPlayer originalActor = (ServerPlayer) context.getEntity();
        ServerLevel originalLevel = originalActor.serverLevel();
        Waystone from = context.getFromWaystone().orElseThrow();
        UUID sourceId = from.getWaystoneUid();
        // A provider row can point to either half. Freeze the physical lower block.
        var sourceBase = physicalBase(originalLevel, from);
        if (sourceBase.isEmpty()) {
            event.getChunkPositions().clear();
            event.addPreparationTask(previous -> CompletableFuture.completedFuture(
                    previous.right().isPresent() ? previous : refusal(context, "The source Waystone changed.")));
            return;
        }
        UUID targetId = context.getTargetWaystone().getWaystoneUid();
        BlockPos targetPos = context.getTargetWaystone().getPos().immutable();
        event.addPreparationTask(previous -> {
            if (previous.right().isPresent()) return CompletableFuture.completedFuture(previous);
            return afterNativeBlockEntities(context, originalActor, originalLevel, sourceId, sourceBase.get(), targetId, targetPos, previous);
        });
    }

    /** FULL completion queues NeoForge's fresh block entities; their native onLoad runs in the
     * following level tick. Keep the provider's request pending until that original pass, then
     * perform every identity, authority and landing check before it can consume requirements. */
    private static CompletableFuture<Either<Void, WaystoneTeleportError>> afterNativeBlockEntities(
            WaystoneTeleportContext context, ServerPlayer actor, ServerLevel level, UUID sourceId,
            BlockPos sourceBase, UUID targetId, BlockPos targetPos, Either<Void, WaystoneTeleportError> previous) {
        var server = level.getServer();
        if (!server.isSameThread()) return CompletableFuture.completedFuture(
                refusal(context, "Only the server can prepare this Waystone request."));
        if (!server.isRunning() || server.isStopped() || context.getEntity() != actor || actor.level() != level
                || actor.hasDisconnected() || server.getPlayerList().getPlayer(actor.getUUID()) != actor)
            return CompletableFuture.completedFuture(refusal(context, "Your Waystone request is no longer current. Try again."));
        var result = new CompletableFuture<Either<Void, WaystoneTeleportError>>();
        synchronized (PENDING) {
            if (PENDING.containsKey(actor) || PENDING.size() >= MAX_PENDING_PREPARATIONS)
                return CompletableFuture.completedFuture(refusal(context, "Waystone travel is busy. Try again shortly."));
            PENDING.put(actor, new PendingPreparation(context, actor, level, sourceId, sourceBase, targetId, targetPos,
                    previous, result, server.getTickCount()));
        }
        return result;
    }

    @SubscribeEvent
    public static void afterServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        int tick = server.getTickCount();
        var ready = new ArrayList<PendingPreparation>();
        synchronized (PENDING) {
            var iterator = PENDING.values().iterator();
            while (iterator.hasNext()) {
                var pending = iterator.next();
                if (pending.level().getServer() == server && tick != pending.queuedTick()) {
                    iterator.remove(); ready.add(pending);
                }
            }
        }
        for (var pending : ready) {
            try {
                // A clock rollback is a refusal, never permission to run in the enqueue tick.
                String issue = tick <= pending.queuedTick() || !server.isRunning() || server.isStopped() || !guarded(pending.context())
                        ? "Your Waystone request is no longer current. Try again."
                        : preparedReason(pending);
                pending.result().complete(issue == null ? pending.previous() : refusal(pending.context(), issue));
            } catch (Throwable failure) {
                // Preserve the provider future's original unexpected-failure reporting path.
                pending.result().completeExceptionally(failure);
            }
        }
    }

    private static String preparedReason(PendingPreparation pending) {
        var context = pending.context(); var actor = pending.actor(); var level = pending.level();
        if (context.getEntity() != actor || actor.level() != level || !level.getServer().isSameThread()
                || level.getServer().getPlayerList().getPlayer(actor.getUUID()) != actor
                || context.getFromWaystone().filter(w -> pending.sourceId().equals(w.getWaystoneUid()))
                        .flatMap(w -> physicalBase(level, w)).filter(pending.sourceBase()::equals).isEmpty()
                || !pending.targetId().equals(context.getTargetWaystone().getWaystoneUid())
                || !sameRecordedSite(level, context.getTargetWaystone(), pending.targetPos()))
            return "Your travel request changed while its destination was loading. Try again.";
        return reason(context, true);
    }

    @SubscribeEvent
    public static void playerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        PendingPreparation pending;
        synchronized (PENDING) { pending = PENDING.remove(event.getEntity()); }
        if (pending != null) pending.result().complete(refusal(pending.context(), "Your Waystone request ended when you left the world."));
    }

    @SubscribeEvent
    public static void serverStopping(ServerStoppingEvent event) {
        cancelServerRequests(event.getServer());
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        cancelServerRequests(event.getServer());
    }

    private static void cancelServerRequests(MinecraftServer server) {
        List<PendingPreparation> stopped;
        synchronized (PENDING) {
            stopped = PENDING.values().stream().filter(p -> p.level().getServer() == server).toList();
            stopped.forEach(p -> PENDING.remove(p.actor()));
        }
        stopped.forEach(p -> p.result().complete(refusal(p.context(), "Your Waystone request ended when the server stopped.")));
    }

    private record PendingPreparation(WaystoneTeleportContext context, ServerPlayer actor, ServerLevel level,
            UUID sourceId, BlockPos sourceBase, UUID targetId, BlockPos targetPos, Either<Void, WaystoneTeleportError> previous,
            CompletableFuture<Either<Void, WaystoneTeleportError>> result, int queuedTick) {}

    /** Recheck the actual entity and final position, including forceTeleport API calls. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void beforeEntity(WaystoneTeleportEntityEvent.Pre event) {
        if (!guarded(event.getContext())) return;
        var context = event.getContext();
        String issue = reason(context, true);
        if (issue == null && (event.getEntity() != context.getEntity()
                || !(event.getEntity() instanceof ServerPlayer player)
                || event.getTargetLevel() != player.serverLevel()
                || !Level.OVERWORLD.equals(event.getTargetLevel().dimension())))
            issue = "Waystones carry only their activating player between Overworld stones.";
        if (issue == null && event.getEntity() instanceof ServerPlayer player) {
            var destination = event.getTargetPosition();
            if (destination == null || destination.distanceToSqr(Vec3.atCenterOf(context.getTargetWaystone().getPos())) > 4
                    || !safeLanding(event.getTargetLevel(), player, destination)
                    || !mayUse(player, BlockPos.containing(destination)))
                issue = "The destination no longer has a safe, permitted landing. Try another stone.";
        }
        if (issue != null) {
            // An override result is processed before the event cancellation flag in this provider.
            event.overrideResult(null);
            event.setCanceled(true);
            notifyPlayer(context, issue);
        }
    }

    private static Either<Void, WaystoneTeleportError> refusal(WaystoneTeleportContext context, String reason) {
        notifyPlayer(context, reason);
        return Either.right(new WaystoneTeleportError(Component.literal(reason)));
    }

    private static void notifyPlayer(WaystoneTeleportContext context, String message) {
        if (context.getEntity() instanceof ServerPlayer player && player.getServer().isSameThread())
            player.displayClientMessage(Component.literal(message), true);
    }

    /** Read only native owners. In particular, combat mode is not a combat-engagement timer. */
    private static String reason(WaystoneTeleportContext context, boolean targetLoaded) {
        if (!(context.getEntity() instanceof ServerPlayer player)
                || !player.getServer().isSameThread() || player.hasDisconnected()
                || player.getServer().getPlayerList().getPlayer(player.getUUID()) != player
                || player.isRemoved() || !player.isAlive() || player.isSpectator())
            return "Only a living, connected player can use this Waystone.";
        if (!Level.OVERWORLD.equals(player.level().dimension())
                || !Level.OVERWORLD.equals(context.getTargetWaystone().getDimension()))
            return "Use the native Gate or trial exit. Waystones connect Overworld settlements.";
        if (!Alpha1Profile.reducedRuntime()) {
            var installation = DestructionService.boundInstallation(player.getServer());
            if (installation == null || !ModList.get().isLoaded("hunter_society")
                    || !installation.currentForTravel(player.serverLevel()))
                return "The city installation is unavailable. Try again after it has been verified.";
        }
        var saved = player.getPersistentData();
        if (NativeHunterAccess.isInDungeon(player) || NativeGatePreparation.retainsPreparedState(player)
                || saved.contains("hs_active_gate") || saved.getBoolean("hs_gate_entry_pending")
                || !saved.getString("slr_dungeon_instance").isBlank()
                || saved.getBoolean("slr_procedural_dungeon"))
            return "Finish or leave your Gate through its native exit before using a Waystone.";
        if (JobChangeQuestManager.isDungeonActive(player) || JobChangeQuestManager.isAdvancementActive(player)
                || JobChangeQuestManager.isShadowPresentation(player)
                || TournamentSuppression.limited(player)
                || ModList.get().isLoaded("hunter_society") && SocietyAccess.training(player))
            return "Finish or leave your active trial, training session or tournament through its own controls.";
        if (player.getLastDamageSource() != null || recentlyFought(player)
                || player.isOnFire() || player.isSleeping() || player.isPassenger() || player.isVehicle()
                || PowerOperations.externalMotionBlocked(player)
                || !player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                        player.getBoundingBox().inflate(32), mob -> mob.isAlive() && mob.getTarget() == player).isEmpty()
                || NativeActionCastGate.reason(player) != null)
            return "Wait until combat and your current action have ended before using a Waystone.";
        if (!context.getWarpItem().isEmpty() || context.getFromWaystone().isEmpty()
                || !context.getLeashedEntities().isEmpty() || !context.getAdditionalEntities().isEmpty())
            return "Use a discovered physical Waystone. Portable travel and mob transport are unavailable.";
        Waystone from = context.getFromWaystone().orElseThrow();
        Waystone target = context.getTargetWaystone();
        if (!ordinaryRegisteredStone(player.serverLevel(), from)
                || !ordinaryRegisteredStone(player.serverLevel(), target)
                || !WaystonesAPI.isWaystoneActivated(player, from)
                || !WaystonesAPI.isWaystoneActivated(player, target))
            return "Discover and activate both ordinary Waystones before travelling.";
        var sourceBase = physicalBase(player.serverLevel(), from);
        if (!player.serverLevel().hasChunkAt(from.getPos()) || sourceBase.isEmpty()
                || !player.canInteractWithBlock(from.getPos(), 1.0)
                || !mayUse(player, sourceBase.orElseThrow()) || !mayUse(player, from.getPos()) || !mayUse(player, target.getPos()))
            return "The source or destination is no longer available to you. Use the stone at its location.";
        if (targetLoaded && physicalBase(player.serverLevel(), target).filter(base -> mayUse(player, base)).isEmpty())
            return "The destination Waystone has changed or is unavailable.";
        if (targetLoaded) {
            var landing = WaystonesAPI.resolveDefaultDestination(player.serverLevel(), target).orElse(null);
            if (landing == null || landing.level() != player.serverLevel()
                    || !safeLanding(player.serverLevel(), player, landing.location()))
                return "The destination no longer has a safe, permitted landing. Try another stone.";
        }
        return null;
    }

    private static boolean recentlyFought(ServerPlayer player) {
        long attackElapsed = (long) player.tickCount - player.getLastHurtMobTimestamp();
        long hurtElapsed = (long) player.tickCount - player.getLastHurtByMobTimestamp();
        return player.getLastHurtMob() != null && attackElapsed >= 0 && attackElapsed < ATTACK_RECOVERY_TICKS
                || player.getLastHurtByMob() != null && hurtElapsed >= 0 && hurtElapsed < ATTACK_RECOVERY_TICKS;
    }

    private static boolean ordinaryRegisteredStone(ServerLevel level, Waystone waystone) {
        if (waystone == null || !waystone.isValid() || waystone.isTransient()
                || !WaystoneTypes.WAYSTONE.equals(waystone.getWaystoneType())
                || !level.dimension().equals(waystone.getDimension())) return false;
        return WaystonesAPI.getWaystone(level.getServer(), waystone.getWaystoneUid())
                .filter(stored -> stored.isValid() && !stored.isTransient()
                        && WaystoneTypes.WAYSTONE.equals(stored.getWaystoneType())
                        && stored.getDimension().equals(waystone.getDimension())
                        && stored.getPos().equals(waystone.getPos())).isPresent();
    }

    private static boolean samePhysicalStone(ServerLevel level, Waystone waystone) {
        return physicalBase(level, waystone).isPresent();
    }

    /** The provider's original lower and upper onLoad callbacks can anchor its row at either
     * half. Observe that native representation without rewriting its coordinates or UUID. */
    private static Optional<BlockPos> physicalBase(ServerLevel level, Waystone waystone) {
        BlockPos anchor = waystone.getPos();
        if (!level.hasChunkAt(anchor)) return Optional.empty();
        var state = level.getBlockState(anchor);
        if (!state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return Optional.empty();
        BlockPos base = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                ? anchor.below() : anchor;
        if (!level.hasChunkAt(base) || !level.hasChunkAt(base.above())) return Optional.empty();
        var lower = level.getBlockState(base); var upper = level.getBlockState(base.above());
        if (lower.getBlock() != upper.getBlock() || !lower.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || !upper.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || lower.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != DoubleBlockHalf.LOWER
                || upper.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != DoubleBlockHalf.UPPER)
            return Optional.empty();
        boolean matches = WaystonesAPI.getWaystoneAt(level, base)
                .filter(stone -> stone.isValid() && stone.getWaystoneUid().equals(waystone.getWaystoneUid())).isPresent()
                && WaystonesAPI.getWaystoneAt(level, base.above())
                .filter(stone -> stone.isValid() && stone.getWaystoneUid().equals(waystone.getWaystoneUid())).isPresent();
        return matches ? Optional.of(base.immutable()) : Optional.empty();
    }

    private static boolean sameRecordedSite(ServerLevel level, Waystone waystone, BlockPos recordedAnchor) {
        return physicalBase(level, waystone).filter(base -> recordedAnchor.equals(base) || recordedAnchor.equals(base.above())).isPresent();
    }

    private static boolean mayUse(ServerPlayer player, BlockPos at) {
        return !ModList.get().isLoaded("hunter_society") || SocietyAccess.mayUse(player, at);
    }

    private static final class SocietyAccess {
        private static boolean training(ServerPlayer player) {
            return com.huntersandgates.citylife.TrainingService.active(player);
        }
        private static boolean mayUse(ServerPlayer player, BlockPos at) {
            return com.huntersandgates.citylife.CityLifeService.mayUse(player, at, false)
                    && !com.huntersandgates.citylife.TrainingService.blocksAt(player.serverLevel(), at);
        }
    }

    private static boolean safeLanding(ServerLevel level, ServerPlayer player, Vec3 feet) {
        if (feet == null || !Double.isFinite(feet.lengthSqr())) return false;
        AABB body = player == null ? new AABB(feet.x - .3, feet.y, feet.z - .3, feet.x + .3, feet.y + 1.8, feet.z + .3)
                : player.getBoundingBox().move(feet.subtract(player.position()));
        BlockPos pos = BlockPos.containing(feet), ground = pos.below();
        if (!level.hasChunkAt(ground)) return false;
        // Native resolveDefaultDestination uses the block center (+.5Y), including when an
        // upper-half load anchored its own row. Permit only that harmless <=1.5-block descent.
        if (!level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) ground = ground.below();
        double descent = feet.y - (ground.getY() + 1);
        if (descent < 0 || descent > 1.5 || level.isOutsideBuildHeight(ground)
                || !level.hasChunkAt(ground)) return false;
        AABB sweptBody = body.expandTowards(0, -descent, 0);
        if (level.isOutsideBuildHeight(BlockPos.containing(sweptBody.maxX, sweptBody.maxY, sweptBody.maxZ))
                || !level.getWorldBorder().isWithinBounds(sweptBody)) return false;
        for (BlockPos corner : new BlockPos[]{BlockPos.containing(sweptBody.minX, sweptBody.minY, sweptBody.minZ),
                BlockPos.containing(sweptBody.maxX, sweptBody.minY, sweptBody.minZ), BlockPos.containing(sweptBody.minX, sweptBody.minY, sweptBody.maxZ),
                BlockPos.containing(sweptBody.maxX, sweptBody.maxY, sweptBody.maxZ), ground})
            if (!level.hasChunkAt(corner)) return false;
        for (BlockPos under : BlockPos.betweenClosed(BlockPos.containing(body.minX, ground.getY(), body.minZ),
                BlockPos.containing(body.maxX, ground.getY(), body.maxZ))) {
            if (!level.hasChunkAt(under)) return false;
            var floor = level.getBlockState(under);
            if (!floor.isFaceSturdy(level, under, Direction.UP) || floor.is(Blocks.MAGMA_BLOCK)
                    || floor.is(Blocks.CACTUS) || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE)
                    || floor.is(Blocks.POWDER_SNOW)) return false;
        }
        for (BlockPos cell : BlockPos.betweenClosed(BlockPos.containing(sweptBody.minX, sweptBody.minY, sweptBody.minZ),
                BlockPos.containing(sweptBody.maxX, sweptBody.maxY, sweptBody.maxZ))) {
            if (!level.hasChunkAt(cell)) return false;
            var state = level.getBlockState(cell);
            if (!level.getFluidState(cell).isEmpty() || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
                    || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.POWDER_SNOW)
                    || player != null && !mayUse(player, cell)) return false;
        }
        return level.noCollision(player, sweptBody)
                && level.getEntities(player, sweptBody, e -> e.isAlive() && e.isPickable()).isEmpty();
    }

    /** Bind a genuinely ready Association forecourt to the provider's own persistent identity. */
    public static Optional<UUID> ensureHub(ServerLevel level, String facilityId, BlockPos pos,
                                           UUID facilityOwner, UUID expectedNativeId, String label) {
        if (!Alpha1Profile.reducedRuntime() || level == null || !level.getServer().isSameThread()
                || !Level.OVERWORLD.equals(level.dimension()) || facilityId == null || pos == null
                || facilityOwner == null || label == null || label.isBlank() || label.length() > 96) return Optional.empty();
        var plan = InfrastructureServer.planFor(level).orElse(null);
        var facility = plan == null ? null : plan.facility(facilityId).orElse(null);
        if (facility == null || facility.kind() != FacilityKind.ASSOCIATION
                || !InfrastructureServer.isReady(level, facilityId)) return Optional.empty();
        BlockPos admitted = facility.entrance().offset(facility.facing().getAxis() == Direction.Axis.Z ? -3 : 0,
                0, facility.facing().getAxis() == Direction.Axis.X ? -3 : 0);
        UUID owner = UUID.nameUUIDFromBytes(("huntersgates:alpha1-hub:" + plan.fingerprint() + ":" + facilityId)
                .getBytes(StandardCharsets.UTF_8));
        if (!admitted.equals(pos) || !owner.equals(facilityOwner)) return Optional.empty();
        return placeOrReadHub(level, pos, owner, expectedNativeId, label);
    }

    /** Package-private primitive; callers must first prove facility admission above. */
    static Optional<UUID> placeOrReadHub(ServerLevel level, BlockPos pos, UUID owner, UUID expectedId, String label) {
        if (!level.getServer().isSameThread() || !Level.OVERWORLD.equals(level.dimension())
                || !level.hasChunkAt(pos) || !level.hasChunkAt(pos.above()) || !level.hasChunkAt(pos.below())
                || level.isOutsideBuildHeight(pos.above()) || !level.getWorldBorder().isWithinBounds(pos)) return Optional.empty();
        var existing = WaystonesAPI.getWaystoneAt(level, pos).orElse(null);
        if (existing != null) {
            return ordinaryRegisteredStone(level, existing) && samePhysicalStone(level, existing)
                    && physicalBase(level, existing).filter(pos::equals).isPresent() && owner.equals(existing.getOwnerUid())
                    && (expectedId == null || expectedId.equals(existing.getWaystoneUid()))
                    ? Optional.of(existing.getWaystoneUid()) : Optional.empty();
        }
        // A recorded identity never grants permission to replace a missing or foreign block.
        if (expectedId != null || level.getBlockEntity(pos) != null || level.getBlockEntity(pos.above()) != null
                || !level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos.above()).canBeReplaced()
                || !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty()
                || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return Optional.empty();
        boolean landing = false;
        for (Direction direction : Direction.Plane.HORIZONTAL)
            if (safeLanding(level, null, Vec3.atBottomCenterOf(pos.relative(direction)))) { landing = true; break; }
        if (!landing) return Optional.empty();
        var created = WaystonesAPI.placeWaystone(level, pos, WaystoneStyles.DEFAULT).orElse(null);
        if (!(created instanceof MutableWaystone mutable)) return Optional.empty();
        // The native placement marked its store dirty. Complete identity metadata synchronously
        // before returning to the server tick; first discovery must not claim a public facility.
        mutable.setOwnerUid(owner);
        mutable.setOwnerUsername("Hunter Association");
        mutable.setName(Component.literal(label));
        mutable.setVisibility(WaystoneVisibility.ACTIVATION);
        return ordinaryRegisteredStone(level, created) && samePhysicalStone(level, created)
                ? Optional.of(created.getWaystoneUid()) : Optional.empty();
    }
}
