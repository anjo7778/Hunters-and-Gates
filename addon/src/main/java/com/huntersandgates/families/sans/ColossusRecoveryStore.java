package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.mojang.serialization.Codec;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Server-owned, versioned recovery only. Does not save an entity, lease or mana balance. */
final class ColossusRecoveryStore {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    private static final Supplier<AttachmentType<String>> STATE=ATTACHMENTS.register("sans_colossus_recovery",
            ()->AttachmentType.builder(()->ColossusRecovery.INITIAL.encode()).serialize(Codec.STRING).copyOnDeath().build());
    private static final Supplier<AttachmentType<String>> SETTINGS=ATTACHMENTS.register("sans_colossus_settings",
            ()->AttachmentType.builder(()->ColossusRenewal.Settings.DEFAULT.encode()).serialize(Codec.STRING).copyOnDeath().build());
    private ColossusRecoveryStore(){}
    static void register(IEventBus bus){ATTACHMENTS.register(bus);}
    static Optional<ColossusRecovery> read(ServerPlayer owner){
        if(owner==null||owner.getServer()==null||!owner.getServer().isSameThread())return Optional.empty();
        return owner.hasData(STATE)?ColossusRecovery.decode(owner.getData(STATE)):Optional.of(ColossusRecovery.INITIAL);
    }
    static float health(ServerPlayer owner){return read(owner).map(ColossusRecovery::health).orElse(0f);}
    static Optional<ColossusRenewal.Settings> settings(ServerPlayer owner){
        if(owner==null||owner.getServer()==null||!owner.getServer().isSameThread())return Optional.empty();
        return owner.hasData(SETTINGS)?ColossusRenewal.Settings.decode(owner.getData(SETTINGS)):Optional.of(ColossusRenewal.Settings.DEFAULT);
    }
    static boolean configure(ServerPlayer owner,java.util.function.UnaryOperator<ColossusRenewal.Settings> change){
        if(!com.huntersandgates.power.PowerCombat.eligible(owner,com.huntersandgates.power.PowerFamily.SANS))return false;
        var previous=settings(owner);if(previous.isEmpty())return false;
        var next=java.util.Objects.requireNonNull(change.apply(previous.get()));owner.setData(SETTINGS,next.encode());return true;
    }
    static boolean reconstructed(ServerPlayer owner){
        var old=read(owner);if(old.isEmpty()||!old.get().defeated())return false;
        owner.setData(STATE,old.get().reconstructed().encode());return true;
    }
    static void observe(ServerPlayer owner,float fraction){
        if(!Float.isFinite(fraction)||fraction<0||fraction>1)return;
        read(owner).ifPresent(old->{
            var next=old.observe(fraction);
            // Unknown save data is never overwritten; no per-tick dirty write for unchanged health.
            if(!next.equals(old))owner.setData(STATE,next.encode());
        });
    }
}
