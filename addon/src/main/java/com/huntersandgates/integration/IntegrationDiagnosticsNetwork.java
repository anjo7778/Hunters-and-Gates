package com.huntersandgates.integration;

import com.huntersandgates.HuntersGates;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Operator-only read protocol. Requests cannot name a save, target another actor or mutate state. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class IntegrationDiagnosticsNetwork {
    private static final Map<ServerPlayer, DiagnosticRequestBudget> BUDGETS = new WeakHashMap<>();
    private static volatile Consumer<Received> clientReceiver = ignored -> {};
    private IntegrationDiagnosticsNetwork() {}
    public record Received(Player player, Reply reply) {}

    public static void setClientReceiver(Consumer<Received> receiver) {
        clientReceiver = receiver == null ? ignored -> {} : receiver;
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Read.TYPE, Read.CODEC, (request, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!allowed(player, request.requestId(), false)) return;
            if (!player.hasPermissions(2)) {
                context.reply(new Reply(false, request.requestId(), IntegrationDiagnosticSnapshot.denied()));
                return;
            }
            context.reply(new Reply(false, request.requestId(), IntegrationDiagnosticCenter.snapshot(player.getServer())));
        }));
        registrar.playToClient(Reply.TYPE, Reply.CODEC, (reply, context) -> {
            Player receivingPlayer = context.player();
            context.enqueueWork(() -> clientReceiver.accept(new Received(receivingPlayer, reply)));
        });
    }
    public static boolean open(ServerPlayer player) {
        if (!player.hasPermissions(2) || !allowed(player, 0, true)) return false;
        PacketDistributor.sendToPlayer(player, new Reply(true, 0, IntegrationDiagnosticCenter.snapshot(player.getServer())));
        return true;
    }
    private static boolean allowed(ServerPlayer player, long request, boolean opening) {
        long now = System.nanoTime();
        return BUDGETS.computeIfAbsent(player, ignored -> new DiagnosticRequestBudget(now)).take(request, opening, now);
    }
    @SubscribeEvent public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) BUDGETS.remove(player);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        BUDGETS.keySet().removeIf(player -> player.getServer() == event.getServer());
    }
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, name));
    }
    public record Read(long requestId) implements CustomPacketPayload {
        public Read { if (requestId < 1) throw new IllegalArgumentException("Invalid diagnostic request identity"); }
        public static final Type<Read> TYPE = IntegrationDiagnosticsNetwork.type("integration_diagnostics_read");
        public static final StreamCodec<FriendlyByteBuf, Read> CODEC = new StreamCodec<>() {
            @Override public Read decode(FriendlyByteBuf buffer) {
                long request = buffer.readVarLong();
                if (request < 1) throw new DecoderException("Invalid diagnostic request identity");
                return new Read(request);
            }
            @Override public void encode(FriendlyByteBuf buffer, Read request) { buffer.writeVarLong(request.requestId()); }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public record Reply(boolean opening, long requestId, IntegrationDiagnosticSnapshot snapshot) implements CustomPacketPayload {
        public Reply {
            if (opening ? requestId != 0 : requestId < 1) throw new IllegalArgumentException("Invalid diagnostic reply identity");
            Objects.requireNonNull(snapshot);
        }
        public static final Type<Reply> TYPE = IntegrationDiagnosticsNetwork.type("integration_diagnostics_state");
        public static final StreamCodec<FriendlyByteBuf, Reply> CODEC = new StreamCodec<>() {
            @Override public Reply decode(FriendlyByteBuf buffer) {
                int opening = buffer.readUnsignedByte();
                if (opening > 1) throw new DecoderException("Invalid diagnostic opening flag");
                long request = buffer.readVarLong();
                try { return new Reply(opening == 1, request, readSnapshot(buffer)); }
                catch (IllegalArgumentException invalid) { throw new DecoderException("Invalid diagnostic reply", invalid); }
            }
            @Override public void encode(FriendlyByteBuf buffer, Reply reply) {
                buffer.writeBoolean(reply.opening()); buffer.writeVarLong(reply.requestId());
                writeSnapshot(buffer, reply.snapshot());
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public static IntegrationDiagnosticSnapshot readSnapshot(FriendlyByteBuf buffer) {
        long time = buffer.readLong();
        String summary = buffer.readUtf(IntegrationDiagnosticSnapshot.MAX_SUMMARY);
        int count = buffer.readVarInt();
        if (count < 0 || count > IntegrationDiagnosticSnapshot.MAX_ROWS) throw new DecoderException("Unbounded diagnostic rows");
        var rows = new ArrayList<IntegrationDiagnosticSnapshot.Row>(count);
        for (int i = 0; i < count; i++) {
            int section = buffer.readUnsignedByte(), level = buffer.readUnsignedByte();
            if (section >= IntegrationDiagnosticSnapshot.Section.values().length || level >= IntegrationHealthReport.Level.values().length)
                throw new DecoderException("Unknown diagnostic section or level");
            try {
                rows.add(new IntegrationDiagnosticSnapshot.Row(IntegrationDiagnosticSnapshot.Section.values()[section],
                        buffer.readUtf(IntegrationDiagnosticSnapshot.MAX_CODE), IntegrationHealthReport.Level.values()[level],
                        buffer.readUtf(IntegrationDiagnosticSnapshot.MAX_DETAIL)));
            } catch (IllegalArgumentException invalid) { throw new DecoderException("Invalid diagnostic row", invalid); }
        }
        try { return new IntegrationDiagnosticSnapshot(time, summary, rows); }
        catch (IllegalArgumentException invalid) { throw new DecoderException("Invalid diagnostic snapshot", invalid); }
    }
    public static void writeSnapshot(FriendlyByteBuf buffer, IntegrationDiagnosticSnapshot snapshot) {
        buffer.writeLong(snapshot.gameTime()); buffer.writeUtf(snapshot.summary(), IntegrationDiagnosticSnapshot.MAX_SUMMARY);
        buffer.writeVarInt(snapshot.rows().size());
        for (var row : snapshot.rows()) {
            buffer.writeByte(row.section().ordinal()); buffer.writeByte(row.level().ordinal());
            buffer.writeUtf(row.code(), IntegrationDiagnosticSnapshot.MAX_CODE);
            buffer.writeUtf(row.detail(), IntegrationDiagnosticSnapshot.MAX_DETAIL);
        }
    }
}
