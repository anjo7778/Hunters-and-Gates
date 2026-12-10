package com.huntersandgates.destruction;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.destruction.DestructionService.Snapshot;
import io.netty.handler.codec.DecoderException;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Bounded owner settings. Requests never supply block positions, damage, money or player identities. */
public final class DestructionNetwork {
    private static volatile Consumer<Reply> clientReceiver = ignored -> {};
    private static final Map<ServerPlayer, RequestBudget> BUDGETS = new WeakHashMap<>();
    private DestructionNetwork() {}

    public static void setClientReceiver(Consumer<Reply> receiver) {
        clientReceiver = receiver == null ? ignored -> {} : receiver;
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Read.TYPE, Read.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && allowed(player, payload.requestId()))
                context.reply(new Reply(payload.requestId(), DestructionService.snapshot(player)));
        }));
        registrar.playToServer(Apply.TYPE, Apply.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && allowed(player, payload.requestId()))
                context.reply(new Reply(payload.requestId(), DestructionService.apply(player, payload.expectedRevision(), payload.policy())));
        }));
        registrar.playToClient(Reply.TYPE, Reply.CODEC, (payload, context) ->
                context.enqueueWork(() -> clientReceiver.accept(payload)));
    }
    private static boolean allowed(ServerPlayer player, long request) {
        return BUDGETS.computeIfAbsent(player, ignored -> new RequestBudget()).take(request, System.nanoTime());
    }
    private static final class RequestBudget {
        private double tokens = 8;
        private long updated = System.nanoTime(), lastRequest;
        boolean take(long request, long now) {
            if (request <= lastRequest) return false;
            tokens = Math.min(8, tokens + Math.max(0L, now - updated) / 250_000_000.0);
            updated = now;
            if (tokens < 1) return false;
            tokens--; lastRequest = request; return true;
        }
    }
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, name));
    }
    public record Read(long requestId) implements CustomPacketPayload {
        public Read { if (requestId < 1) throw new IllegalArgumentException("Invalid destruction request"); }
        public static final Type<Read> TYPE = DestructionNetwork.type("destruction_read");
        public static final StreamCodec<RegistryFriendlyByteBuf, Read> CODEC = new StreamCodec<>() {
            public Read decode(RegistryFriendlyByteBuf buffer) { return new Read(positive(buffer.readVarLong(), "request")); }
            public void encode(RegistryFriendlyByteBuf buffer, Read payload) { buffer.writeVarLong(payload.requestId()); }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public record Apply(long requestId, long expectedRevision, DestructionPolicy policy) implements CustomPacketPayload {
        public Apply {
            if (requestId < 1 || expectedRevision < 0) throw new IllegalArgumentException("Invalid destruction edit request");
            Objects.requireNonNull(policy);
        }
        public static final Type<Apply> TYPE = DestructionNetwork.type("destruction_apply");
        public static final StreamCodec<RegistryFriendlyByteBuf, Apply> CODEC = new StreamCodec<>() {
            public Apply decode(RegistryFriendlyByteBuf buffer) {
                return new Apply(positive(buffer.readVarLong(), "request"), nonnegative(buffer.readVarLong(), "revision"), readPolicy(buffer));
            }
            public void encode(RegistryFriendlyByteBuf buffer, Apply payload) {
                buffer.writeVarLong(payload.requestId()); buffer.writeVarLong(payload.expectedRevision()); writePolicy(buffer, payload.policy());
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public record Reply(long requestId, Snapshot snapshot) implements CustomPacketPayload {
        public Reply {
            if (requestId < 1) throw new IllegalArgumentException("Invalid destruction reply");
            Objects.requireNonNull(snapshot);
        }
        public static final Type<Reply> TYPE = DestructionNetwork.type("destruction_state");
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = new StreamCodec<>() {
            public Reply decode(RegistryFriendlyByteBuf buffer) {
                return new Reply(positive(buffer.readVarLong(), "request"), readSnapshot(buffer));
            }
            public void encode(RegistryFriendlyByteBuf buffer, Reply payload) {
                buffer.writeVarLong(payload.requestId()); writeSnapshot(buffer, payload.snapshot());
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public static void writePolicy(RegistryFriendlyByteBuf buffer, DestructionPolicy policy) {
        buffer.writeByte(policy.mode().ordinal()); buffer.writeBoolean(policy.players()); buffer.writeBoolean(policy.npcs());
        buffer.writeBoolean(policy.monsters()); buffer.writeBoolean(policy.playerProperty()); buffer.writeBoolean(policy.automaticPublicRepairs());
        buffer.writeVarInt(policy.perTickMutations()); buffer.writeVarInt(policy.perTickInspections()); buffer.writeVarLong(policy.repairDelayTicks());
    }
    public static DestructionPolicy readPolicy(RegistryFriendlyByteBuf buffer) {
        int mode = buffer.readUnsignedByte();
        if (mode >= DestructionPolicy.Mode.values().length) throw new DecoderException("Invalid destruction mode");
        try {
            return new DestructionPolicy(DestructionPolicy.Mode.values()[mode], bool(buffer), bool(buffer), bool(buffer), bool(buffer), bool(buffer),
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarLong());
        } catch (IllegalArgumentException invalid) { throw new DecoderException("Invalid destruction policy", invalid); }
    }
    public static void writeSnapshot(RegistryFriendlyByteBuf buffer, Snapshot state) {
        if (state.revision() < 0 || state.pending() < 0 || state.pending() > DestructionLedger.MAX_ENTRIES
                || state.conflicts() < 0 || state.conflicts() > DestructionLedger.MAX_ENTRIES
                || state.pending() + state.conflicts() > DestructionLedger.MAX_ENTRIES)
            throw new IllegalArgumentException("Invalid destruction snapshot");
        buffer.writeVarLong(state.revision()); buffer.writeBoolean(state.healthy()); buffer.writeBoolean(state.canEdit());
        writePolicy(buffer, state.policy()); buffer.writeVarInt(state.pending()); buffer.writeVarInt(state.conflicts());
        buffer.writeUtf(state.notice(), 2048);
    }
    public static Snapshot readSnapshot(RegistryFriendlyByteBuf buffer) {
        long revision = nonnegative(buffer.readVarLong(), "revision"); boolean healthy = bool(buffer), canEdit = bool(buffer);
        DestructionPolicy policy = readPolicy(buffer);
        int pending = count(buffer), conflicts = count(buffer);
        if (pending + conflicts > DestructionLedger.MAX_ENTRIES) throw new DecoderException("Impossible destruction record totals");
        return new Snapshot(revision, healthy, canEdit, policy, pending, conflicts, buffer.readUtf(2048));
    }
    private static int count(RegistryFriendlyByteBuf buffer) {
        int value = buffer.readVarInt();
        if (value < 0 || value > DestructionLedger.MAX_ENTRIES) throw new DecoderException("Invalid destruction record count");
        return value;
    }
    private static boolean bool(RegistryFriendlyByteBuf buffer) {
        int value = buffer.readUnsignedByte();
        if (value > 1) throw new DecoderException("Invalid destruction boolean"); return value == 1;
    }
    private static long positive(long value, String name) {
        if (value < 1) throw new DecoderException("Invalid destruction " + name); return value;
    }
    private static long nonnegative(long value, String name) {
        if (value < 0) throw new DecoderException("Invalid destruction " + name); return value;
    }
}
