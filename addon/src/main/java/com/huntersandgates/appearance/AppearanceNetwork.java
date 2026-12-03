package com.huntersandgates.appearance;

import com.huntersandgates.HuntersGates;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Owner-only editor messages. All handlers run on the main game thread.
 * No packets are sent during ticks, normal commands, or combat.
 * A physical server never loads a Minecraft client class.
 */
public final class AppearanceNetwork {
    private static final int LIMIT = SansAppearance.MAX_ENCODED_LENGTH;
    private static final int MESSAGE_LIMIT = 160;
    private static Consumer<State> clientReceiver = state -> {};
    private static final WeakHashMap<ServerPlayer, Integer> LAST_SAVE = new WeakHashMap<>();

    private AppearanceNetwork() {}

    public record Save(String baseline, String encoded) implements CustomPacketPayload {
        public static final Type<Save> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "appearance_save"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Save> CODEC = new StreamCodec<>() {
            @Override public Save decode(RegistryFriendlyByteBuf buffer) {
                return new Save(buffer.readUtf(LIMIT), buffer.readUtf(LIMIT));
            }
            @Override public void encode(RegistryFriendlyByteBuf buffer, Save value) {
                buffer.writeUtf(value.baseline(), LIMIT);
                buffer.writeUtf(value.encoded(), LIMIT);
            }
        };
        @Override public Type<Save> type() { return TYPE; }
    }

    public record State(boolean open, boolean success, String encoded, String message) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "appearance_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = new StreamCodec<>() {
            @Override public State decode(RegistryFriendlyByteBuf buffer) {
                return new State(buffer.readBoolean(), buffer.readBoolean(),
                        buffer.readUtf(LIMIT), buffer.readUtf(MESSAGE_LIMIT));
            }
            @Override public void encode(RegistryFriendlyByteBuf buffer, State value) {
                buffer.writeBoolean(value.open());
                buffer.writeBoolean(value.success());
                buffer.writeUtf(value.encoded(), LIMIT);
                buffer.writeUtf(value.message(), MESSAGE_LIMIT);
            }
        };
        @Override public Type<State> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        // Older clients may still use the command-only cosmetic interface.
        var registrar = event.registrar("appearance-1").optional();
        registrar.playToServer(Save.TYPE, Save.CODEC, AppearanceNetwork::save);
        registrar.playToClient(State.TYPE, State.CODEC, (payload, context) -> clientReceiver.accept(payload));
    }

    public static void installClientReceiver(Consumer<State> receiver) { clientReceiver = receiver; }

    public static boolean open(ServerPlayer player) {
        if (!AppearanceProfiles.canCustomize(player) || AppearanceProfiles.hasUnreadableData(player)
                || !player.connection.hasChannel(State.TYPE.id())
                || !player.connection.hasChannel(Save.TYPE.id())) return false;
        PacketDistributor.sendToPlayer(player, new State(true, true,
                AppearanceProfiles.saved(player).encode(), "Adjust your colors, then Apply."));
        return true;
    }

    private static void save(Save payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !player.connection.hasChannel(State.TYPE.id())) return;
        int tick = player.server.getTickCount();
        Integer previousTick = LAST_SAVE.get(player);
        if (previousTick != null && tick - previousTick < 4) return;
        LAST_SAVE.put(player, tick);
        try {
            SansAppearance result = AppearanceProfiles.saveDraft(player, payload.baseline(), payload.encoded());
            context.reply(new State(false, true, result.encode(), "Appearance saved."));
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            // Only send a profile back to its legitimate owner. A known latest
            // value lets the editor recover a stale baseline without a blind retry.
            String current = AppearanceProfiles.canCustomize(player) && !AppearanceProfiles.hasUnreadableData(player)
                    ? AppearanceProfiles.saved(player).encode() : "";
            String message = invalid.getMessage();
            context.reply(new State(false, false, current,
                    message == null ? "Appearance save rejected." : message.substring(0, Math.min(MESSAGE_LIMIT, message.length()))));
        }
    }
}
