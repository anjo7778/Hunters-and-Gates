package com.huntersandgates.phone;

import com.huntersandgates.HuntersGates;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-client only: an authenticated held-item use opens a bounded public snapshot. */
public final class PhoneNetwork {
    private static volatile Consumer<PhoneFeed.Snapshot> receiver = ignored -> {};
    private PhoneNetwork() {}
    public static void setClientReceiver(Consumer<PhoneFeed.Snapshot> value) {
        receiver = value == null ? ignored -> {} : value;
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Open.TYPE, Open.CODEC, (payload, context) -> receiver.accept(payload.feed()));
    }
    public static boolean connected(ServerPlayer player) {
        return player.connection != null && player.connection.getConnection().channel() != null
                && player.connection.hasChannel(Open.TYPE);
    }
    public static void open(ServerPlayer player, PhoneFeed.Snapshot feed) {
        if (connected(player)) PacketDistributor.sendToPlayer(player, new Open(feed));
    }
    public record Open(PhoneFeed.Snapshot feed) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "phone_open"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = new StreamCodec<>() {
            @Override public Open decode(RegistryFriendlyByteBuf b) {
                boolean available = b.readBoolean();
                int count = b.readVarInt();
                if (count < 0 || count > PhoneFeed.MAX_REPORTS || (!available && count != 0))
                    throw new DecoderException("Invalid phone report count");
                var reports = new ArrayList<PhoneFeed.Report>(count);
                for (int i = 0; i < count; i++) {
                    String title = b.readUtf(PhoneFeed.MAX_TITLE), detail = b.readUtf(PhoneFeed.MAX_DETAIL);
                    int country = b.readVarInt();
                    long cycle = b.readVarLong();
                    if (country < 0 || country > 31 || cycle < 0) throw new DecoderException("Invalid phone report metadata");
                    reports.add(new PhoneFeed.Report(title, detail, country, cycle, b.readBoolean()));
                }
                return new Open(new PhoneFeed.Snapshot(available, reports));
            }
            @Override public void encode(RegistryFriendlyByteBuf b, Open payload) {
                b.writeBoolean(payload.feed().available()); b.writeVarInt(payload.feed().reports().size());
                for (var report : payload.feed().reports()) {
                    b.writeUtf(report.title(), PhoneFeed.MAX_TITLE); b.writeUtf(report.detail(), PhoneFeed.MAX_DETAIL);
                    b.writeVarInt(report.country()); b.writeVarLong(report.cycle()); b.writeBoolean(report.verified());
                }
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
