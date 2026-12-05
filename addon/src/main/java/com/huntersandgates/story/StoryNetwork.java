package com.huntersandgates.story;

import com.huntersandgates.HuntersGates;
import io.netty.handler.codec.DecoderException;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Authenticated journal choices only. There is deliberately no completion or reward request. */
public final class StoryNetwork {
    public enum Action { READ, TRACK, PAUSE, RESUME, ACCEPT, DEFER, REOPEN, CAUTIOUS, BOLD, CONTINUE_TEMPLE }
    private static volatile Consumer<Reply> receiver = ignored -> {};
    private static volatile Consumer<Snapshot> snapshotReceiver = ignored -> {};
    private StoryNetwork() {}
    public static void setClientReceiver(Consumer<Reply> next) { receiver = next == null ? ignored -> {} : next; }
    public static void setSnapshotReceiver(Consumer<Snapshot> next) { snapshotReceiver = next == null ? ignored -> {} : next; }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToServer(Request.TYPE, Request.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                    && player.connection != null && player.connection.getConnection().isConnected())
                context.reply(StoryJournal.handle(player, request));
        });
        registrar.playToServer(QuestRequest.TYPE, QuestRequest.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                    && player.connection != null && player.connection.getConnection().isConnected())
                context.reply(StoryJournal.handleQuest(player, request));
        });
        registrar.playToClient(Reply.TYPE, Reply.CODEC, (reply, context) -> receiver.accept(reply));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (snapshot, context) -> snapshotReceiver.accept(snapshot));
    }

    /** Private updates never open a screen. Speech is sent only after an actual NPC interaction. */
    public record Snapshot(boolean speak, StoryView view) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "story_snapshot"));
        public Snapshot { Objects.requireNonNull(view); }
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = new StreamCodec<>() {
            public Snapshot decode(RegistryFriendlyByteBuf b) {
                boolean speak = b.readBoolean();
                return new Snapshot(speak, StoryView.read(b.readUtf(StoryView.MAX_CHARS))
                        .orElseThrow(() -> new DecoderException("Invalid story update")));
            }
            public void encode(RegistryFriendlyByteBuf b, Snapshot snapshot) {
                b.writeBoolean(snapshot.speak()); b.writeUtf(snapshot.view().write(), StoryView.MAX_CHARS);
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record QuestRequest(long requestId, long expectedRevision, String action) implements CustomPacketPayload {
        public static final Type<QuestRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "story_quest_request"));
        public QuestRequest {
            if (requestId < 0 || expectedRevision < 0 || action == null || !action.matches("[A-Z_]{1,40}"))
                throw new IllegalArgumentException("Invalid campaign action");
        }
        public static final StreamCodec<RegistryFriendlyByteBuf, QuestRequest> CODEC = new StreamCodec<>() {
            public QuestRequest decode(RegistryFriendlyByteBuf b) {
                long id = b.readVarLong(), revision = b.readVarLong(); String action = b.readUtf(40);
                if (id < 0 || revision < 0 || !action.matches("[A-Z_]{1,40}"))
                    throw new DecoderException("Invalid campaign action");
                return new QuestRequest(id, revision, action);
            }
            public void encode(RegistryFriendlyByteBuf b, QuestRequest r) {
                b.writeVarLong(r.requestId()); b.writeVarLong(r.expectedRevision()); b.writeUtf(r.action(), 40);
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Request(long requestId, long expectedRevision, Action action) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "story_request"));
        public Request {
            Objects.requireNonNull(action);
            if (requestId < 0 || expectedRevision < -1) throw new IllegalArgumentException("Invalid story request");
        }
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = new StreamCodec<>() {
            public Request decode(RegistryFriendlyByteBuf b) {
                long id = b.readVarLong(), revision = b.readVarLong(); int action = b.readUnsignedByte();
                if (id < 0 || revision < -1 || action >= Action.values().length) throw new DecoderException("Invalid story request");
                return new Request(id, revision, Action.values()[action]);
            }
            public void encode(RegistryFriendlyByteBuf b, Request r) {
                b.writeVarLong(r.requestId()); b.writeVarLong(r.expectedRevision()); b.writeByte(r.action().ordinal());
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Reply(long requestId, boolean accepted, String message, StoryView view) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "story_reply"));
        public Reply {
            Objects.requireNonNull(view);
            if (requestId < 0 || message == null || message.length() > 240)
                throw new IllegalArgumentException("Invalid story reply");
        }
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = new StreamCodec<>() {
            public Reply decode(RegistryFriendlyByteBuf b) {
                long id = b.readVarLong(); boolean ok = b.readBoolean(); String message = b.readUtf(240);
                StoryView view = StoryView.read(b.readUtf(StoryView.MAX_CHARS))
                        .orElseThrow(() -> new DecoderException("Invalid story view"));
                if (id < 0) throw new DecoderException("Invalid story reply");
                return new Reply(id, ok, message, view);
            }
            public void encode(RegistryFriendlyByteBuf b, Reply r) {
                b.writeVarLong(r.requestId()); b.writeBoolean(r.accepted()); b.writeUtf(r.message(), 240);
                b.writeUtf(r.view().write(), StoryView.MAX_CHARS);
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
