package com.huntersandgates.tournament.network;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.tournament.TournamentSuppression;
import io.netty.handler.codec.DecoderException;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;

/** Only the server can announce a participant's temporary, public division limit. */
public final class TournamentNetwork {
    private TournamentNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Lease.TYPE, Lease.CODEC,
                (payload, context) -> applyClient(context.player(), payload));
    }

    /** Native test transports and incomplete login connections may not negotiate this channel. */
    public static void sync(LivingEntity actor) {
        if (!(actor instanceof ServerPlayer player) || player.connection == null
                || player.connection.getConnection().channel() == null
                || !player.connection.hasChannel(Lease.TYPE)) return;
        Rank cap = TournamentSuppression.cap(player);
        PacketDistributor.sendToPlayer(player, new Lease(cap, cap == null ? null : TournamentSuppression.matchId(player)));
    }

    /** The client owns only this display/prediction mirror; this method cannot mutate a server player. */
    public static void applyClient(Player actor, Lease lease) {
        if (actor == null || !actor.level().isClientSide) return;
        if (lease.cap() == null) actor.getPersistentData().remove(TournamentSuppression.MARKER);
        else {
            CompoundTag marker = new CompoundTag();
            marker.putInt("schema", 1);
            marker.putUUID("match", lease.match());
            marker.putString("cap", lease.cap().name());
            actor.getPersistentData().put(TournamentSuppression.MARKER, marker);
        }
        // SLR's HUD reads a derived cache and refreshes it only every 20 ticks.
        // Refresh that maximum immediately; current MP and permanent stats stay untouched.
        var nativeState = actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
        if (nativeState != null) nativeState.ifPresent(state -> state.Mana = HunterMana.maximum(actor));
    }

    public static void clearClient(Player actor) { applyClient(actor, new Lease(null, null)); }

    /** Fixed-size wire format: one byte to clear, or one state byte, one rank byte and one UUID. */
    public record Lease(Rank cap, UUID match) implements CustomPacketPayload {
        public Lease {
            if ((cap == null) != (match == null)) throw new IllegalArgumentException("Incomplete tournament limit");
        }
        public static final Type<Lease> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "tournament_limit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Lease> CODEC = new StreamCodec<>() {
            @Override public Lease decode(RegistryFriendlyByteBuf buffer) {
                try {
                    int state = buffer.readUnsignedByte();
                    if (state == 0) return new Lease(null, null);
                    if (state != 1) throw new DecoderException("Invalid tournament limit state");
                    int rank = buffer.readUnsignedByte();
                    if (rank >= Rank.values().length) throw new DecoderException("Invalid tournament limit rank");
                    return new Lease(Rank.values()[rank], buffer.readUUID());
                } catch (IndexOutOfBoundsException truncated) {
                    throw new DecoderException("Truncated tournament limit", truncated);
                }
            }
            @Override public void encode(RegistryFriendlyByteBuf buffer, Lease payload) {
                buffer.writeByte(payload.cap() == null ? 0 : 1);
                if (payload.cap() != null) {
                    buffer.writeByte(payload.cap().ordinal());
                    buffer.writeUUID(payload.match());
                }
            }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
