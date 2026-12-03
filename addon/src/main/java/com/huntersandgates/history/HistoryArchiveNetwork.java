package com.huntersandgates.history;

import com.huntersandgates.HuntersGates;
import com.mojang.logging.LogUtils;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import static com.huntersandgates.history.HistoryArchiveView.*;

/** Read-only requests from the authenticated connection; no identity, event or mutation supplied by clients. */
public final class HistoryArchiveNetwork {
    private static final Map<ServerPlayer, Budget> BUDGETS = new WeakHashMap<>();
    private static volatile Consumer<Reply> receiver = ignored -> {};
    private HistoryArchiveNetwork() {}

    public static void setClientReceiver(Consumer<Reply> value) {
        receiver = value == null ? ignored -> {} : value;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Reply.TYPE, Reply.CODEC, (payload, context) -> receiver.accept(payload));
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player) || !connected(player) ||
                    !player.isAlive() || !player.getServer().isSameThread() ||
                    !BUDGETS.computeIfAbsent(player, ignored -> new Budget()).take()) return;
            context.reply(new Reply(payload.requestId(), false, read(player, payload.query())));
        });
    }

    public static boolean connected(ServerPlayer player) {
        return player != null && player.connection != null && player.connection.getConnection().channel() != null &&
                player.connection.hasChannel(Reply.TYPE);
    }

    /** The existing command, and future Tablet/phone integrations, share this entry point. */
    public static boolean open(ServerPlayer player) {
        if (!connected(player) || !player.isAlive() || player.getServer() == null ||
                !player.getServer().isSameThread() ||
                !BUDGETS.computeIfAbsent(player, ignored -> new Budget()).take()) return false;
        PacketDistributor.sendToPlayer(player, new Reply(UUID.randomUUID(), true, read(player, Query.initial())));
        return true;
    }

    private static View read(ServerPlayer player, Query query) {
        try {
            return HistoryArchiveService.read(player, query);
        } catch (RuntimeException unavailable) {
            LogUtils.getLogger().warn("Public history archive read failed", unavailable);
            return HistoryArchiveView.unavailable(Status.UNAVAILABLE, query.filter());
        }
    }

    private static final class Budget {
        private double tokens = 4;
        private long updated = System.nanoTime();
        boolean take() {
            long now = System.nanoTime();
            tokens = Math.min(4, tokens + Math.max(0L, now - updated) / 500_000_000.0);
            updated = now;
            if (tokens < 1) return false;
            tokens--;
            return true;
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, name));
    }

    public record Request(UUID requestId, Query query) implements CustomPacketPayload {
        public Request { Objects.requireNonNull(requestId); Objects.requireNonNull(query); }
        public static final Type<Request> TYPE = HistoryArchiveNetwork.type("history_archive_request_v1");
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = new StreamCodec<>() {
            public Request decode(RegistryFriendlyByteBuf b) {
                try {
                    return new Request(b.readUUID(), new Query(value(b, Filter.values()),
                            b.readVarInt(), b.readVarInt()));
                } catch (IllegalArgumentException invalid) {
                    throw new DecoderException("Invalid archive request", invalid);
                }
            }
            public void encode(RegistryFriendlyByteBuf b, Request payload) {
                b.writeUUID(payload.requestId());
                b.writeByte(payload.query().filter().ordinal());
                b.writeVarInt(payload.query().page());
                b.writeVarInt(payload.query().ceiling());
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Reply(UUID requestId, boolean open, View view) implements CustomPacketPayload {
        public Reply { Objects.requireNonNull(requestId); Objects.requireNonNull(view); }
        public static final Type<Reply> TYPE = HistoryArchiveNetwork.type("history_archive_reply_v1");
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = new StreamCodec<>() {
            public Reply decode(RegistryFriendlyByteBuf b) {
                try {
                    UUID request = b.readUUID();
                    boolean open = b.readBoolean();
                    Status status = value(b, Status.values());
                    Filter filter = value(b, Filter.values());
                    int page = b.readVarInt(), total = b.readVarInt(), ceiling = b.readVarInt();
                    boolean incomplete = b.readBoolean();
                    int count = b.readVarInt();
                    if (count < 0 || count > PAGE_SIZE) throw new DecoderException("Invalid archive row count");
                    var rows = new ArrayList<Row>(count);
                    for (int i = 0; i < count; i++)
                        rows.add(new Row(b.readLong(), value(b, Group.values()), value(b, Provenance.values()),
                                b.readUtf(MAX_LABEL), b.readUtf(MAX_LABEL)));
                    return new Reply(request, open, new View(status, filter, page, total, ceiling, incomplete, rows));
                } catch (IllegalArgumentException invalid) {
                    throw new DecoderException("Invalid public archive reply", invalid);
                }
            }
            public void encode(RegistryFriendlyByteBuf b, Reply payload) {
                b.writeUUID(payload.requestId());
                b.writeBoolean(payload.open());
                View view = payload.view();
                b.writeByte(view.status().ordinal());
                b.writeByte(view.filter().ordinal());
                b.writeVarInt(view.page());
                b.writeVarInt(view.total());
                b.writeVarInt(view.ceiling());
                b.writeBoolean(view.incomplete());
                b.writeVarInt(view.rows().size());
                for (Row row : view.rows()) {
                    b.writeLong(row.cycle());
                    b.writeByte(row.group().ordinal());
                    b.writeByte(row.provenance().ordinal());
                    b.writeUtf(row.country(), MAX_LABEL);
                    b.writeUtf(row.title(), MAX_LABEL);
                }
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static <E> E value(RegistryFriendlyByteBuf b, E[] values) {
        int index = b.readUnsignedByte();
        if (index >= values.length) throw new DecoderException("Unknown archive enum");
        return values[index];
    }
}
