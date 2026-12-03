package com.huntersandgates.families.sans;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/**
 * Read-only projection of the exact native Moonless timer, stack and stance.
 * Uses the registered native data-key codecs rather than assuming wire encodings.
 * This is deliberately not a full-state restore: other key semantics must be
 * reviewed independently, and only a paid custody owner may restore equipment.
 */
public final class OsteoforgeMoonlessDormancy {
    public static final String INNATE="wom:lunar_eclipse",PASSIVE="wom:lunar_echo_passive";
    public static final String TIMER="wom:timer",STACK="wom:lunar_eclipse_stack",VERSO="wom:verso";
    private OsteoforgeMoonlessDormancy(){}
    public record Projection(int timer,int stack,boolean verso,int innateReplacement,int passiveReplacement,
                             List<OsteoforgeStateCodec.Key> innateKeys,List<OsteoforgeStateCodec.Key> passiveKeys){
        public Projection{innateKeys=List.copyOf(innateKeys);passiveKeys=List.copyOf(passiveKeys);}
    }
    /** Caller may predict a future tick, but cannot apply any data through this API. */
    public static Optional<Projection> project(ServerPlayer owner,OsteoforgeSwitchLedger.Snapshot source,long projectedTick){
        if(owner==null||source==null||owner.getServer()==null||!owner.getServer().isSameThread()
                ||!PowerCombat.eligible(owner,PowerFamily.SANS)||!ModList.get().isLoaded("epicfight")||!ModList.get().isLoaded("wom")
                ||source.form()!=OsteoforgeSwitchLedger.Form.ECLIPSE
                ||!source.provider().equals("wom:moonless"))return Optional.empty();
        long elapsed=OsteoforgeDormantRules.elapsed(source.tick(),projectedTick);
        if(elapsed<0)return Optional.empty();
        var decoded=OsteoforgeStateCodec.decode(source.payload(),"wom:moonless");
        if(decoded.isEmpty())return Optional.empty();
        try{return Loaded.project(owner,decoded.get(),elapsed);}
        catch(IOException|RuntimeException invalid){return Optional.empty();}
    }
    private static final class Loaded{
        static Optional<Projection> project(ServerPlayer owner,OsteoforgeStateCodec.State source,long elapsed)throws IOException{
            if(source.innate().isEmpty()||source.passive().isEmpty())return Optional.empty();
            var innate=source.innate().get();var passive=source.passive().get();
            if(!innate.skill().equals(INNATE)||!passive.skill().equals(PASSIVE)||!source.idle())return Optional.empty();
            var current=OsteoforgeNativeSnapshot.capture(owner,OsteoforgeNativeForms.Form.ECLIPSE);
            if(current.isEmpty()||!current.get().innate().toString().equals(INNATE)
                    ||current.get().passive().filter(id->id.toString().equals(PASSIVE)).isEmpty())return Optional.empty();
            var patch=EpicFightCapabilities.getServerPlayerPatch(owner);
            if(patch==null)return Optional.empty();
            var innateKeys=keys(patch.getSkill(SkillSlots.WEAPON_INNATE),innate.keys());
            var passiveKeys=keys(patch.getSkill(SkillSlots.WEAPON_PASSIVE),passive.keys());
            var timerKey=innateKeys.get(TIMER);var stackKey=innateKeys.get(STACK);var stanceKey=passiveKeys.get(VERSO);
            if(timerKey==null||stackKey==null||stanceKey==null)return Optional.empty();
            var timer=read(owner,timerKey,value(innate.keys(),TIMER));
            var stack=read(owner,stackKey,value(innate.keys(),STACK));
            var stance=read(owner,stanceKey,value(passive.keys(),VERSO));
            int t=OsteoforgeNativeScalar.integer(timer),s=OsteoforgeNativeScalar.integer(stack);
            boolean v=OsteoforgeNativeScalar.flag(stance);
            var aged=OsteoforgeDormantRules.moonless(t,s,elapsed);
            if(aged.isEmpty())return Optional.empty();
            var w=aged.get();
            return Optional.of(new Projection(w.remainingTicks(),w.lunarStack(),v,
                    OsteoforgeDormantRules.remaining(innate.replacementCooldown(),elapsed),
                    OsteoforgeDormantRules.remaining(passive.replacementCooldown(),elapsed),
                    List.of(new OsteoforgeStateCodec.Key(TIMER,write(owner,timerKey,OsteoforgeNativeScalar.like(timer,w.remainingTicks()))),
                            new OsteoforgeStateCodec.Key(STACK,write(owner,stackKey,OsteoforgeNativeScalar.like(stack,w.lunarStack())))),
                    List.of(new OsteoforgeStateCodec.Key(VERSO,write(owner,stanceKey,OsteoforgeNativeScalar.flagLike(stance,v))))));
        }
        private static Map<String,Holder<SkillDataKey<?>>> keys(SkillContainer container,List<OsteoforgeStateCodec.Key> saved)throws IOException{
            if(container==null||container.getDataManager().keySet().size()!=saved.size())throw new IOException("Changed native data schema");
            var result=new HashMap<String,Holder<SkillDataKey<?>>>();
            for(var key:container.getDataManager().keySet()){
                String id=key.unwrapKey().orElseThrow().location().toString();
                if(result.put(id,key)!=null)throw new IOException("Duplicate registered native data key");
            }
            for(var key:saved)if(!result.containsKey(key.id()))throw new IOException("Missing registered native data key");
            return result;
        }
        private static byte[] value(List<OsteoforgeStateCodec.Key> values,String id)throws IOException{
            for(var v:values)if(v.id().equals(id))return v.bytes();
            throw new IOException("Missing captured native data key "+id);
        }
        @SuppressWarnings("unchecked")
        private static Object read(ServerPlayer owner,Holder<SkillDataKey<?>> holder,byte[] bytes)throws IOException{
            var key=(SkillDataKey<Object>)holder.value();
            var buffer=new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes),owner.registryAccess());
            try{
                Object value=key.decode(buffer);
                if(buffer.isReadable()||!Arrays.equals(bytes,write(owner,holder,value)))throw new IOException("Noncanonical native data key");
                return value;
            }finally{buffer.release();}
        }
        @SuppressWarnings("unchecked")
        private static byte[] write(ServerPlayer owner,Holder<SkillDataKey<?>> holder,Object value){
            var key=(SkillDataKey<Object>)holder.value();
            var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(32,8192),owner.registryAccess());
            try{
                key.encode(buffer,value);byte[] bytes=new byte[buffer.readableBytes()];
                buffer.getBytes(buffer.readerIndex(),bytes);return bytes;
            }finally{buffer.release();}
        }
    }
}
