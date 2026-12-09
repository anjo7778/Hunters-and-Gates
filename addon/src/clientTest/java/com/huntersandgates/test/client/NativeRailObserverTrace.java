package com.huntersandgates.test.client;

import com.huntersandgates.test.RailObserverHistory;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Passive native reads only. Deliberately has no optional transport or Society class references. */
public final class NativeRailObserverTrace {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static volatile Active armed;
    private final Minecraft mc;
    private volatile Active current;

    public NativeRailObserverTrace(Minecraft mc) { this.mc = mc; }

    public void arm(Object leg, String label) {
        if (mc.player == null || mc.level == null) return;
        Active previous = current;
        if (previous != null && previous.leg == leg && previous.client == mc.player && !previous.closed) return;
        disarm();
        try {
            var next = new Active(leg, label, mc.player);
            current = next; armed = next;
            next.register();
        } catch (RuntimeException unavailable) { disarm(); }
    }

    /** Called in the already-existing native server observation task. */
    public void bindServer(Object leg, ServerPlayer player) {
        Active value = current;
        if (value != null && value.leg == leg && player.level().dimension().equals(value.clientLevel.dimension())
                && value.history.bindServer(player, player.getUUID())) value.server = player;
    }

    /** Must run before any of the fixture's existing input/key mutations. */
    public void sample(Object leg, String phase, Vec3 target, Map<String, ?> nativeDecision) {
        Active value = current;
        if (value == null || value.leg != leg || mc.player != value.client || mc.level != value.clientLevel) return;
        try {
            var input = new LinkedHashMap<String, Object>();
            input.put("keys", List.of(mc.options.keyUp.isDown(), mc.options.keyDown.isDown(), mc.options.keyLeft.isDown(),
                    mc.options.keyRight.isDown(), mc.options.keyJump.isDown(), mc.options.keyShift.isDown(), mc.options.keySprint.isDown()));
            input.put("key_order", "forward,back,left,right,jump,crouch,sprint");
            input.put("native_input", List.of(mc.player.input.forwardImpulse, mc.player.input.leftImpulse,
                    mc.player.input.jumping, mc.player.input.shiftKeyDown));
            input.put("posture", List.of(mc.player.isShiftKeyDown(), mc.player.isCrouching(), mc.player.getPose().name()));
            String signature = phase + input + nativeDecision;
            value.history.sample(value.client, mc.level.getGameTime(), signature, () -> {
                var facts = new LinkedHashMap<String, Object>();
                facts.put("phase", phase); facts.put("client_pose", pose(value.client)); facts.put("input_before_mutation", input);
                facts.put("native_door_decision", nativeDecision); facts.put("target", target == null ? "none" : point(target));
                var box = value.client.getBoundingBox(); double y = value.client.getY() - .05;
                facts.put("support_order", "x,y,z,actual_block_state,collision_empty,collision_max_world_y,unavailable_queries");
                facts.put("under_center", support(value.client, BlockPos.containing(value.client.getX(), y, value.client.getZ())));
                facts.put("under_min_min", support(value.client, BlockPos.containing(box.minX + .001, y, box.minZ + .001)));
                facts.put("under_min_max", support(value.client, BlockPos.containing(box.minX + .001, y, box.maxZ - .001)));
                facts.put("under_max_min", support(value.client, BlockPos.containing(box.maxX - .001, y, box.minZ + .001)));
                facts.put("under_max_max", support(value.client, BlockPos.containing(box.maxX - .001, y, box.maxZ - .001)));
                Vec3 direction = target == null ? value.client.getLookAngle() : target.subtract(value.client.position());
                double distance = Math.sqrt(direction.horizontalDistanceSqr());
                Vec3 ahead = distance < 1e-8 ? value.client.position()
                        : value.client.position().add(direction.x / distance * .5, 0, direction.z / distance * .5);
                facts.put("ahead_half_metre", support(value.client, BlockPos.containing(ahead.x, y, ahead.z)));
                facts.put("server_post_tick", value.serverSnapshot);
                return facts;
            });
        } catch (RuntimeException failure) { value.readFailure(value.client, failure); }
    }

    /** Called only by the existing ordinary client diagnostic poll; no native reads or callbacks. */
    public Map<String,Object> cachedSnapshot(Object leg, long clientTick, long observedAtNanos) {
        if (!mc.isSameThread()) return Map.of();
        Active value = current;
        if (value == null || value.leg != leg || value.closed) return Map.of();
        return value.history.snapshot(clientTick, observedAtNanos);
    }

    public void failure(String reason) {
        Active value = current;
        if (value != null) {
            try { value.history.flushFailure(reason, LOG::info); }
            finally { disarm(); }
        }
    }

    public void disarm() {
        Active value = current; current = null;
        if (value != null) value.close();
    }

    public static final class PushObservation {
        private final Active trace;
        private final Entity receiver, other;
        private final Player actor;
        private final long tick;
        private final Vec3 before, otherBefore;
        private PushObservation(Active trace, Entity receiver, Entity other, Player actor) {
            this.trace = trace; this.receiver = receiver; this.other = other; this.actor = actor;
            tick = actor.level().getGameTime(); before = actor.getDeltaMovement();
            otherBefore = (actor == receiver ? other : receiver).getDeltaMovement();
        }
    }

    public static PushObservation beforePush(Entity receiver, Entity other) {
        Active value = armed;
        if (value == null) return null;
        try {
            Player actor = value.history.owns(receiver) && receiver instanceof Player player ? player
                    : value.history.owns(other) && other instanceof Player player ? player : null;
            return actor != null && value.history.reserveEvent(actor, actor.level().getGameTime())
                    ? new PushObservation(value, receiver, other, actor) : null;
        } catch (RuntimeException ignored) { return null; }
    }

    public static void afterPush(PushObservation observation) {
        if (observation == null) return;
        var o = observation;
        try { o.trace.history.eventReserved(o.actor, o.tick, "entity_push_before_after", () -> {
            Entity other = o.actor == o.receiver ? o.other : o.receiver;
            var facts = eventPose(o.actor);
            facts.put("receiver_is_actor", o.receiver == o.actor); facts.put("other", body(other));
            facts.put("actor_velocity_before", point(o.before)); facts.put("actor_velocity_after", point(o.actor.getDeltaMovement()));
            facts.put("other_velocity_before", point(o.otherBefore)); facts.put("other_velocity_after", point(other.getDeltaMovement()));
            facts.put("velocity_changed", !o.before.equals(o.actor.getDeltaMovement()));
            facts.put("caller", StackWalker.getInstance().walk(frames -> frames.limit(12).map(f -> f.getClassName() + "." + f.getMethodName()).toList()));
            return facts;
        }); } catch (RuntimeException ignored) { /* A diagnostic cannot replace the original push result or exception. */ }
    }

    private static final class Active {
        final Object leg;
        final Player client;
        final Level clientLevel;
        final RailObserverHistory history;
        volatile ServerPlayer server;
        volatile boolean closed;
        volatile Map<String, ?> serverSnapshot = Map.of("state", "not_observed");
        long serverTick = Long.MIN_VALUE;
        final Consumer<LivingIncomingDamageEvent> incoming = event -> event(event.getEntity(), "incoming_damage", () -> {
            var facts = eventPose((Player) event.getEntity());
            facts.put("source", event.getSource().getMsgId()); facts.put("source_entity", body(event.getSource().getEntity()));
            facts.put("original", event.getOriginalAmount()); facts.put("amount_at_lowest", event.getAmount());
            facts.put("cancelled_at_lowest", event.isCanceled()); return facts;
        });
        final Consumer<LivingDamageEvent.Post> damage = event -> event(event.getEntity(), "applied_damage_post", () -> {
            var facts = eventPose((Player) event.getEntity());
            facts.put("source", event.getSource().getMsgId()); facts.put("source_entity", body(event.getSource().getEntity()));
            facts.put("original", event.getOriginalDamage()); facts.put("applied", event.getNewDamage()); return facts;
        });
        final Consumer<LivingKnockBackEvent> knockback = event -> event(event.getEntity(), "native_knockback_before_impulse", () -> {
            var facts = eventPose((Player) event.getEntity());
            facts.put("strength", event.getStrength()); facts.put("ratio", List.of(event.getRatioX(), event.getRatioZ()));
            facts.put("original", List.of(event.getOriginalStrength(), event.getOriginalRatioX(), event.getOriginalRatioZ()));
            facts.put("cancelled_at_lowest", event.isCanceled()); return facts;
        });
        final Consumer<PlayerTickEvent.Post> tick = this::playerTick;
        final Consumer<LevelEvent.Unload> unload = this::unloaded;
        final Consumer<PlayerEvent.PlayerLoggedOutEvent> logout = this::loggedOut;

        private void playerTick(PlayerTickEvent.Post event) {
            if (event.getEntity() != server || !history.owns(event.getEntity())) return;
            long now = event.getEntity().level().getGameTime();
            if (serverTick != Long.MIN_VALUE && now >= serverTick && now - serverTick < 2) return;
            serverTick = now;
            try {
                var facts = new LinkedHashMap<String, Object>(); facts.put("tick", now); facts.put("pose", pose(server));
                facts.put("under_center", support(server, BlockPos.containing(server.getX(), server.getY() - .05, server.getZ())));
                serverSnapshot = Map.copyOf(facts);
            } catch (RuntimeException failure) { readFailure(event.getEntity(), failure); }
        }
        private void unloaded(LevelEvent.Unload event) {
            if (event.getLevel() == clientLevel || server != null && event.getLevel() == server.level()) close();
        }
        private void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) { if (history.owns(event.getEntity())) close(); }

        Active(Object leg, String label, Player client) {
            this.leg = leg; this.client = client; clientLevel = client.level();
            history = new RailObserverHistory(client, client.getUUID(), label);
        }
        void register() {
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, incoming);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, damage);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingKnockBackEvent.class, knockback);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerTickEvent.Post.class, tick);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LevelEvent.Unload.class, unload);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerEvent.PlayerLoggedOutEvent.class, logout);
        }
        void event(Entity body, String kind, Supplier<Map<String, ?>> read) {
            if (history.owns(body)) history.event(body, body.level().getGameTime(), kind, read);
        }
        void readFailure(Object body, RuntimeException failure) {
            history.event(body, -1, "observation_read_failure", () -> Map.of("error", failure.getClass().getName()));
        }
        synchronized void close() {
            if (closed) return; closed = true; history.close();
            if (armed == this) armed = null;
            NeoForge.EVENT_BUS.unregister(incoming); NeoForge.EVENT_BUS.unregister(damage); NeoForge.EVENT_BUS.unregister(knockback);
            NeoForge.EVENT_BUS.unregister(tick); NeoForge.EVENT_BUS.unregister(unload); NeoForge.EVENT_BUS.unregister(logout);
            server = null;
        }
    }

    private static Map<String, Object> eventPose(Player player) {
        var facts = new LinkedHashMap<String, Object>();
        facts.put("side", player.level().isClientSide ? "client" : "server"); facts.put("actor_pose", pose(player));
        return facts;
    }
    private static Map<String, ?> pose(Player player) {
        return Map.of("position", point(player.position()), "velocity", point(player.getDeltaMovement()),
                "health", player.getHealth(), "on_ground", player.onGround(), "horizontal_collision", player.horizontalCollision,
                "vertical_collision", player.verticalCollision, "crouching", player.isCrouching(), "shift", player.isShiftKeyDown(),
                "pose", player.getPose().name(), "fall_distance", player.fallDistance);
    }
    private static Object body(Entity body) {
        return body == null ? "none" : Map.of("uuid", body.getStringUUID(),
                "type", BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString(), "position", point(body.position()));
    }
    private static List<Double> point(Vec3 value) { return List.of(value.x, value.y, value.z); }

    /** The view never asks a chunk provider to load; unknown geometry stays explicitly unknown. */
    private static List<?> support(Player player, BlockPos position) {
        var chunk = player.level().getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
        if (chunk == null) return List.of(position.getX(), position.getY(), position.getZ(), "unloaded");
        var state = chunk.getBlockState(position); var view = new LoadedView(player.level());
        var shape = state.getCollisionShape(view, position, CollisionContext.of(player));
        return List.of(position.getX(), position.getY(), position.getZ(), state.toString(),
                view.unavailable == 0 ? shape.isEmpty() : "unobserved",
                view.unavailable == 0 && !shape.isEmpty() ? position.getY() + shape.max(Direction.Axis.Y) : "unobserved", view.unavailable);
    }
    private static final class LoadedView implements BlockGetter {
        final Level level;
        int reads, unavailable;
        LoadedView(Level level) { this.level = level; }
        private net.minecraft.world.level.chunk.LevelChunk chunk(BlockPos pos) {
            if (++reads > 32) { unavailable++; return null; }
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) unavailable++;
            return chunk;
        }
        public BlockState getBlockState(BlockPos pos) { var chunk = chunk(pos); return chunk == null ? Blocks.AIR.defaultBlockState() : chunk.getBlockState(pos); }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        public BlockEntity getBlockEntity(BlockPos pos) { var chunk = chunk(pos); return chunk == null ? null : chunk.getBlockEntities().get(pos); }
        public int getHeight() { return level.getHeight(); }
        public int getMinBuildHeight() { return level.getMinBuildHeight(); }
    }
}
