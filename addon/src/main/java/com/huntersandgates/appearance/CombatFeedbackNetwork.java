package com.huntersandgates.appearance;

import com.huntersandgates.HuntersGates;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Optional, server-to-client presentation of an already committed original clash. */
public final class CombatFeedbackNetwork {
    private static Consumer<Impact> receiver = ignored -> {};
    private static final WeakHashMap<ServerLevel, Budget> BUDGETS = new WeakHashMap<>();
    private static final class Budget { long tick = Long.MIN_VALUE; int events; }
    private CombatFeedbackNetwork() {}
    public record Impact(UUID event, ResourceLocation dimension, double x, double y, double z, int strength)
            implements CustomPacketPayload {
        public Impact {
            if (event == null || dimension == null || dimension.toString().length() > 128
                    || !coordinate(x) || !coordinate(y) || !coordinate(z) || strength < 1 || strength > 100)
                throw new IllegalArgumentException("Invalid bounded clash feedback");
        }
        public static final Type<Impact> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "clash_feedback"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Impact> CODEC = new StreamCodec<>() {
            public Impact decode(RegistryFriendlyByteBuf b) {
                return new Impact(b.readUUID(), ResourceLocation.parse(b.readUtf(128)), b.readDouble(), b.readDouble(), b.readDouble(), b.readUnsignedByte());
            }
            public void encode(RegistryFriendlyByteBuf b, Impact p) {
                b.writeUUID(p.event()); b.writeUtf(p.dimension().toString(), 128); b.writeDouble(p.x()); b.writeDouble(p.y()); b.writeDouble(p.z()); b.writeByte(p.strength());
            }
        };
        public Type<Impact> type() { return TYPE; }
        private static boolean coordinate(double value) { return Double.isFinite(value) && Math.abs(value) <= 30_000_000; }
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("clash-feedback-1").optional().playToClient(Impact.TYPE, Impact.CODEC,
                (payload, context) -> context.enqueueWork(() -> receiver.accept(payload)));
    }
    public static void installClientReceiver(Consumer<Impact> value) { receiver = java.util.Objects.requireNonNull(value); }

    /** Called only after both real projectile peers have committed their pair and remaining impact. */
    public static void committed(ServerLevel level, UUID first, UUID second, Vec3 point, double impulse) {
        if (level == null || !level.getServer().isSameThread() || first == null || second == null || first.equals(second)
                || point == null || !Impact.coordinate(point.x) || !Impact.coordinate(point.y) || !Impact.coordinate(point.z)
                || !Double.isFinite(impulse) || impulse <= 0) return;
        var budget = BUDGETS.computeIfAbsent(level, ignored -> new Budget());
        long now = level.getGameTime();
        if (budget.tick != now) { budget.tick = now; budget.events = 0; }
        if (budget.events >= 8) return;
        budget.events++;
        String pair = first.compareTo(second) < 0 ? first + ":" + second : second + ":" + first;
        UUID id = UUID.nameUUIDFromBytes(("huntersgates:clash-feedback-v1:" + pair).getBytes(StandardCharsets.UTF_8));
        var payload = new Impact(id, level.dimension().location(), point.x, point.y, point.z,
                Math.max(1, (int) Math.round(Math.min(1, impulse) * 100)));
        int viewers = 0, inspected = 0, rays = 0;
        for (var viewer : level.players()) {
            if (viewers >= 32 || inspected++ >= 64 || rays >= 32) break;
            if (!viewer.isAlive() || viewer.isSleeping() || viewer.connection == null
                    || !viewer.connection.hasChannel(Impact.TYPE.id()) || viewer.getEyePosition().distanceToSqr(point) >= 32 * 32) continue;
            if (!loadedRay(level, viewer.getEyePosition(), point)) continue;
            rays++;
            if (level.clip(new ClipContext(viewer.getEyePosition(), point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer)).getType() != HitResult.Type.MISS) continue;
            PacketDistributor.sendToPlayer(viewer, payload); viewers++;
        }
    }
    private static boolean loadedRay(ServerLevel level, Vec3 from, Vec3 to) {
        // Use the same exact voxel traversal as the native collision ray. Coarse
        // samples can miss a briefly crossed chunk at a diagonal corner.
        int[] visited = {0};
        return BlockGetter.traverseBlocks(from, to, level,
                (world, pos) -> ++visited[0] > 64 || !world.hasChunkAt(pos) ? Boolean.FALSE : null,
                world -> Boolean.TRUE);
    }
}
