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
public final class ColossusRecoveryStore {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> STATE=ATTACHMENTS.register("sans_colossus_recovery",
            ()->AttachmentType.builder(()->ColossusRoster.INITIAL.encode()).serialize(Codec.STRING).copyOnDeath().build());
    private static final Supplier<AttachmentType<String>> SETTINGS=ATTACHMENTS.register("sans_colossus_settings",
            ()->AttachmentType.builder(()->ColossusRenewal.Settings.DEFAULT.encode()).serialize(Codec.STRING).copyOnDeath().build());
    private ColossusRecoveryStore(){}
    static void register(IEventBus bus){ATTACHMENTS.register(bus);}
    static Optional<ColossusRoster> roster(ServerPlayer owner){
        if(owner==null||owner.getServer()==null||!owner.getServer().isSameThread())return Optional.empty();
        return owner.hasData(STATE)?ColossusRoster.decode(owner.getData(STATE)):Optional.of(ColossusRoster.INITIAL);
    }
    static Optional<ColossusRecovery> read(ServerPlayer owner,int slot){
        if(slot<0||slot>2)return Optional.empty();
        return roster(owner).filter(r->slot<r.earned()).map(r->r.slots().get(slot));
    }
    static float health(ServerPlayer owner,int slot){return read(owner,slot).map(ColossusRecovery::health).orElse(0f);}
    static boolean certify(ServerPlayer owner,ColossusMastery proof){
        if(proof==null||!proof.complete()||com.huntersandgates.progression.PowerProgression.earned(owner,"sans")
                !=com.huntersandgates.policy.PowerMastery.TRANSCENDENT)return false;
        var roster=roster(owner);
        if(roster.isEmpty()||roster.get().earned()!=proof.stage())return false;
        owner.setData(STATE,roster.get().certify(proof.stage()+1).encode());return true;
    }
    static Optional<ColossusRenewal.Settings> settings(ServerPlayer owner){
        if(owner==null||owner.getServer()==null||!owner.getServer().isSameThread())return Optional.empty();
        return owner.hasData(SETTINGS)?ColossusRenewal.Settings.decode(owner.getData(SETTINGS)):Optional.of(ColossusRenewal.Settings.DEFAULT);
    }
    static boolean configure(ServerPlayer owner,java.util.function.UnaryOperator<ColossusRenewal.Settings> change){
        if(!com.huntersandgates.power.PowerCombat.eligible(owner,com.huntersandgates.power.PowerFamily.SANS))return false;
        var previous=settings(owner);if(previous.isEmpty())return false;
        var next=java.util.Objects.requireNonNull(change.apply(previous.get()));owner.setData(SETTINGS,next.encode());return true;
    }
    static boolean reconstructed(ServerPlayer owner,int slot){
        var r=roster(owner);var old=read(owner,slot);if(r.isEmpty()||old.isEmpty()||!old.get().defeated())return false;
        owner.setData(STATE,r.get().change(slot,old.get().reconstructed()).encode());return true;
    }
    static void observe(ServerPlayer owner,int slot,float fraction){
        if(!Float.isFinite(fraction)||fraction<0||fraction>1)return;
        var r=roster(owner);var old=read(owner,slot);
        if(r.isEmpty()||old.isEmpty())return;
        var next=old.get().observe(fraction);
        if(!next.equals(old.get()))owner.setData(STATE,r.get().change(slot,next).encode());
    }
}
