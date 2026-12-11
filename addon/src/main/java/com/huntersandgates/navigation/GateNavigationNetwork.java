package com.huntersandgates.navigation;

import com.huntersandgates.HuntersGates;
import io.netty.handler.codec.DecoderException;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only the server supplies a target. Client requests can change the HUD preference, never registration. */
public final class GateNavigationNetwork {
    private static volatile Consumer<Update> receiver = ignored -> {};
    private static final Map<ServerPlayer, Long> REQUEST_TICKS = new WeakHashMap<>();
    private GateNavigationNetwork() {}

    public static void setClientReceiver(Consumer<Update> value) { receiver = value == null ? ignored -> {} : value; }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Update.TYPE, Update.CODEC, (payload, context) -> receiver.accept(payload));
        registrar.playToServer(SetEnabled.TYPE, SetEnabled.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player) || player.getServer() == null) return;
            // Preserve the latest requested preference even during rapid clicks.
            // Only immediate snapshots are throttled; the regular update also acknowledges it.
            if (player.getData(GateNavigationService.HUD_ENABLED) != payload.enabled())
                player.setData(GateNavigationService.HUD_ENABLED, payload.enabled());
            long now = player.getServer().overworld().getGameTime();
            Long previous = REQUEST_TICKS.get(player);
            if (previous != null && now >= previous && now - previous < 4) return;
            REQUEST_TICKS.put(player, now);
            GateNavigationService.publish(player);
        });
    }

    public record SetEnabled(boolean enabled) implements CustomPacketPayload {
        public static final Type<SetEnabled> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "gate_navigation_preference"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetEnabled> CODEC = new StreamCodec<>() {
            public SetEnabled decode(RegistryFriendlyByteBuf buffer) { return new SetEnabled(buffer.readBoolean()); }
            public void encode(RegistryFriendlyByteBuf buffer, SetEnabled value) { buffer.writeBoolean(value.enabled()); }
        };
        @Override public Type<SetEnabled> type() { return TYPE; }
    }

    public record Update(String viewerDimension, GateNavigation.View view) implements CustomPacketPayload {
        public Update {
            GateNavigation.requireDimension(viewerDimension);
            java.util.Objects.requireNonNull(view, "Gate navigation view");
        }
        public static final Type<Update> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "gate_navigation"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = new StreamCodec<>() {
            public Update decode(RegistryFriendlyByteBuf buffer) {
                try {
                    String dimension = buffer.readUtf(GateNavigation.MAX_DIMENSION_LENGTH);
                    boolean enabled = buffer.readBoolean();
                    int ordinal = buffer.readVarInt();
                    var statuses = GateNavigation.Status.values();
                    if (ordinal < 0 || ordinal >= statuses.length) throw new IllegalArgumentException("Unknown navigation status");
                    GateNavigation.Target target = buffer.readBoolean() ? new GateNavigation.Target(buffer.readUUID(),
                            buffer.readUtf(GateNavigation.MAX_DIMENSION_LENGTH), buffer.readInt(), buffer.readInt(), buffer.readInt()) : null;
                    return new Update(dimension, new GateNavigation.View(enabled, statuses[ordinal], target));
                } catch (IllegalArgumentException failure) {
                    throw new DecoderException("Invalid Gate navigation update", failure);
                }
            }
            public void encode(RegistryFriendlyByteBuf buffer, Update value) {
                buffer.writeUtf(value.viewerDimension(), GateNavigation.MAX_DIMENSION_LENGTH);
                buffer.writeBoolean(value.view().enabled());
                buffer.writeVarInt(value.view().status().ordinal());
                var target = value.view().target();
                buffer.writeBoolean(target != null);
                if (target != null) {
                    buffer.writeUUID(target.gate());
                    buffer.writeUtf(target.dimension(), GateNavigation.MAX_DIMENSION_LENGTH);
                    buffer.writeInt(target.x()); buffer.writeInt(target.y()); buffer.writeInt(target.z());
                }
            }
        };
        @Override public Type<Update> type() { return TYPE; }
    }
}
