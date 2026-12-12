package com.huntersandgates.monarch.input;

import com.huntersandgates.HuntersGates;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-requested owner-only settings screen. This grants no edits/casts. */
public record MonarchSettingsOpenPacket(UUID session) implements CustomPacketPayload {
    private static Consumer<UUID> client=value->{};
    private static boolean installed;
    public MonarchSettingsOpenPacket{Objects.requireNonNull(session);if(session.equals(new UUID(0,0)))throw new IllegalArgumentException("Current native session required");}
    public static final Type<MonarchSettingsOpenPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"monarch_settings_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf,MonarchSettingsOpenPacket> CODEC=new StreamCodec<>(){
        public MonarchSettingsOpenPacket decode(RegistryFriendlyByteBuf b){return new MonarchSettingsOpenPacket(b.readUUID());}
        public void encode(RegistryFriendlyByteBuf b,MonarchSettingsOpenPacket packet){b.writeUUID(packet.session());}
    };
    @Override public Type<MonarchSettingsOpenPacket> type(){return TYPE;}
    public static void installClient(Consumer<UUID> receiver){if(installed)throw new IllegalStateException("One settings screen receiver required");client=Objects.requireNonNull(receiver);installed=true;}
    public static void register(RegisterPayloadHandlersEvent event){event.registrar("monarch-settings-1").optional().playToClient(TYPE,CODEC,(packet,context)->context.enqueueWork(()->client.accept(packet.session())));}
}
