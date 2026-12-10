package com.huntersandgates.currency;

import com.huntersandgates.HuntersGates;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-client display unit only. No client request can select or change a money authority. */
public final class WorldCurrencyNetwork {
    private static volatile Consumer<Boolean> clientReceiver = ignored -> {};
    private WorldCurrencyNetwork() {}
    public static void installClientReceiver(Consumer<Boolean> receiver) {
        clientReceiver = receiver == null ? ignored -> {} : receiver;
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("currency1").playToClient(Unit.TYPE, Unit.CODEC,
                (message, context) -> clientReceiver.accept(message.credits()));
    }
    public static void sync(ServerPlayer player) {
        if (player.connection != null && player.connection.hasChannel(Unit.TYPE))
            PacketDistributor.sendToPlayer(player, new Unit(WorldCredits.displaysCredits(player)));
    }
    public record Unit(boolean credits) implements CustomPacketPayload {
        public static final Type<Unit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "world_currency_unit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Unit> CODEC = new StreamCodec<>() {
            public Unit decode(RegistryFriendlyByteBuf buffer) { return new Unit(buffer.readBoolean()); }
            public void encode(RegistryFriendlyByteBuf buffer, Unit value) { buffer.writeBoolean(value.credits()); }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
