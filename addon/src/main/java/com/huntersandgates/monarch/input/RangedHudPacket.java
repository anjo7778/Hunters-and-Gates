package com.huntersandgates.monarch.input;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.RangedHudSnapshot;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-owner observations only. No serverbound handler or cast API. */
public record RangedHudPacket(UUID session,UUID owner,RangedHudSnapshot snapshot,double nativeMaximum) implements CustomPacketPayload {
    private static Consumer<RangedHudPacket> receiver=p->{};
    private static boolean installed;
    public RangedHudPacket {Objects.requireNonNull(session);Objects.requireNonNull(owner);Objects.requireNonNull(snapshot);
        if(!Double.isFinite(nativeMaximum)||nativeMaximum<=0)throw new IllegalArgumentException("Invalid maximum mana observation");
        if(session.equals(new UUID(0,0))||owner.equals(new UUID(0,0)))throw new IllegalArgumentException("Original HUD owner/session required");}
    public static final Type<RangedHudPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_combat_hud_v4"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RangedHudPacket> CODEC=new StreamCodec<>() {
        public RangedHudPacket decode(RegistryFriendlyByteBuf b){return new RangedHudPacket(b.readUUID(),b.readUUID(),new RangedHudSnapshot(
                b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),
                b.readUtf(48),b.readUtf(48),b.readUtf(48),b.readUtf(48),b.readUtf(48),b.readBoolean(),b.readBoolean(),b.readDouble(),
                b.readBoolean(),b.readDouble(),b.readBoolean(),b.readDouble(),b.readBoolean(),b.readVarInt(),b.readBoolean(),b.readVarInt(),b.readVarInt()),b.readDouble());}
        public void encode(RegistryFriendlyByteBuf b,RangedHudPacket p){var s=p.snapshot();b.writeUUID(p.session());b.writeUUID(p.owner());
            b.writeVarInt(s.nativeTick());b.writeVarInt(s.blasters());b.writeVarInt(s.blasterLimit());b.writeVarInt(s.bones());b.writeVarInt(s.boneLimit());b.writeVarInt(s.recovery());
            b.writeUtf(s.dodge(),48);b.writeUtf(s.formation(),48);b.writeUtf(s.firing(),48);b.writeUtf(s.type(),48);b.writeUtf(s.pattern(),48);
            b.writeBoolean(s.activity());b.writeBoolean(s.focused());b.writeDouble(s.karma());b.writeBoolean(s.recoveryObserved());b.writeDouble(s.recovered());b.writeBoolean(s.netObserved());b.writeDouble(s.net());b.writeBoolean(s.eye());
            b.writeVarInt(s.hallTier());b.writeBoolean(s.gateActive());b.writeVarInt(s.gateRecovery());b.writeVarInt(s.verdictRecovery());b.writeDouble(p.nativeMaximum());}
    };
    @Override public Type<RangedHudPacket> type(){return TYPE;}
    public static void installClient(Consumer<RangedHudPacket> next){if(installed)throw new IllegalStateException("One Sans HUD receiver required");receiver=Objects.requireNonNull(next);installed=true;}
    public static void register(RegisterPayloadHandlersEvent e){e.registrar("sans-combat-hud-4").optional().playToClient(TYPE,CODEC,(p,c)->c.enqueueWork(()->receiver.accept(p)));}
}
