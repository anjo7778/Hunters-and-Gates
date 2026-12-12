package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Native actor migration metadata only. READY grants no new Authority,
 * learned root, native job, resource or trial certificate. A freshly bound
 * server session must still settle custody and verify the original disk save. */
public final class RangedActorJournal {
    public static final String SERIALIZED_KEY="huntersgates:sans_ranged_actor_v1";
    /** Disk workers decode immutable metadata without initializing a native
     * registry. Only actual actor access/bootstrap loads this registration. */
    private static final class NativeAttachment {
        static final DeferredRegister<AttachmentType<?>> TYPES=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
        static final Supplier<AttachmentType<CompoundTag>> STATE=TYPES.register("sans_ranged_actor_v1",
                ()->AttachmentType.builder(()->new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    }
    enum Phase { PENDING,READY }
    record Saved(UUID owner,long revision,Phase phase,String archive,String catalogue){
        Saved{
            if(owner==null||owner.equals(new UUID(0,0))||revision<0||phase==null||!hash(archive)||!hash(catalogue))
                throw new IllegalArgumentException("Invalid actor migration metadata");
        }
        CompoundTag encode(){
            var tag=new CompoundTag();tag.putInt("schema",1);tag.putUUID("owner",owner);tag.putLong("revision",revision);
            tag.putString("phase",phase.name());tag.putString("archive_sha256",archive);tag.putString("catalogue",catalogue);return tag;
        }
        Saved next(Phase next){
            if(revision==Long.MAX_VALUE)throw new IllegalStateException("Actor migration revision exhausted");
            return new Saved(owner,revision+1,next,archive,catalogue);
        }
    }
    private static final Set<String> KEYS=Set.of("schema","owner","revision","phase","archive_sha256","catalogue");
    private RangedActorJournal(){}
    public static void register(IEventBus bus){NativeAttachment.TYPES.register(bus);}
    private static boolean hash(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    static Optional<Saved> decode(UUID owner,CompoundTag tag){
        if(tag==null||!tag.getAllKeys().equals(KEYS)||!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=1
                ||!tag.hasUUID("owner")||!tag.getUUID("owner").equals(owner)||!tag.contains("revision",Tag.TAG_LONG)
                ||!tag.contains("phase",Tag.TAG_STRING)||!tag.contains("archive_sha256",Tag.TAG_STRING)||!tag.contains("catalogue",Tag.TAG_STRING))return Optional.empty();
        try{return Optional.of(new Saved(owner,tag.getLong("revision"),Phase.valueOf(tag.getString("phase")),tag.getString("archive_sha256"),tag.getString("catalogue")));}
        catch(IllegalArgumentException unknown){return Optional.empty();}
    }
    static boolean exists(ServerPlayer p){return p.hasData(NativeAttachment.STATE);}
    static Optional<Saved> read(ServerPlayer p){return exists(p)?decode(p.getUUID(),p.getData(NativeAttachment.STATE)):Optional.empty();}
    static boolean write(ServerPlayer p,Saved expected,Saved next){
        if(p==null||!p.server.isSameThread()||next==null||!p.getUUID().equals(next.owner()))return false;
        if(expected==null){if(exists(p))return false;}
        else if(!read(p).filter(expected::equals).isPresent())return false;
        p.setData(NativeAttachment.STATE,next.encode());return true;
    }
}
