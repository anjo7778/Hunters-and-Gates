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
    private ColossusRecoveryStore(){}
    static void register(IEventBus bus){ATTACHMENTS.register(bus);}
    static Optional<ColossusRecovery> read(ServerPlayer owner){
        if(owner==null||owner.getServer()==null||!owner.getServer().isSameThread())return Optional.empty();
        return owner.hasData(STATE)?ColossusRecovery.decode(owner.getData(STATE)):Optional.of(ColossusRecovery.INITIAL);
    }
    static float health(ServerPlayer owner){
        return read(owner).map(s->s.available(owner.getServer().overworld().getGameTime())).orElse(0f);
    }
    static void observe(ServerPlayer owner,float fraction){
        if(!Float.isFinite(fraction)||fraction<0||fraction>1)return;
        read(owner).ifPresent(old->{
            var next=old.observe(fraction,owner.getServer().overworld().getGameTime());
            // Unknown save data is never overwritten; no per-tick dirty write for unchanged health.
            if(!next.equals(old))owner.setData(STATE,next.encode());
        });
    }
}
