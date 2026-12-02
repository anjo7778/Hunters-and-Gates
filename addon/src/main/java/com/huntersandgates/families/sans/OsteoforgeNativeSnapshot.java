package com.huntersandgates.families.sans;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.item.WeaponCapability;

/**
 * Reads the actually held original weapon's initialized native skills.
 * A registry match alone is not a snapshot. Values are encoded using each
 * registered native key's own codec; mutable objects are never retained.
 * No state is restored or transmitted by this diagnostic component.
 */
public final class OsteoforgeNativeSnapshot {
    private static final int MAX_KEYS=64,MAX_KEY_BYTES=8192,MAX_SNAPSHOT=65536;
    private OsteoforgeNativeSnapshot(){}
    public record Readout(OsteoforgeSwitchLedger.Snapshot snapshot,ResourceLocation innate,
                          Optional<ResourceLocation> passive,int comboCount,
                          List<ResourceLocation> innateKeys,List<ResourceLocation> passiveKeys){
        public Readout {
            innateKeys=List.copyOf(innateKeys);
            passiveKeys=List.copyOf(passiveKeys);
        }
    }
    /** Structured, read-only failure reason for the native verification probe. */
    public record Inspection(Optional<Readout> readout,String reason) {}
    private static Inspection denied(String reason){return new Inspection(Optional.empty(),reason);}
    public static Optional<Readout> capture(ServerPlayer player,OsteoforgeNativeForms.Form form){
        return inspect(player,form).readout();
    }
    public static Inspection inspect(ServerPlayer player,OsteoforgeNativeForms.Form form){
        if(player==null||form==null||player.getServer()==null||!player.getServer().isSameThread())
            return denied("server-thread player/form required");
        if(!player.isAlive()||player.isRemoved()||player.isSpectator())return denied("player unavailable");
        if(!PowerCombat.eligible(player,PowerFamily.SANS))return denied("Sans eligibility missing");
        if(!ModList.get().isLoaded("epicfight")||!ModList.get().isLoaded("wom"))return denied("native mods missing");
        var item=OsteoforgeNativeForms.resolve(form);
        if(item.isEmpty())return denied("native item missing");
        if(!player.getMainHandItem().is(item.get())||player.getMainHandItem().getCount()!=1)return denied("held form mismatch");
        try{return Loaded.capture(player,form);}
        catch(IOException invalid){return denied("snapshot encoding: "+invalid.getMessage());}
        catch(RuntimeException invalid){return denied("native API exception: "+invalid.getClass().getSimpleName());}
    }
    private static final class Loaded {
        static Inspection capture(ServerPlayer player,OsteoforgeNativeForms.Form form)throws IOException{
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null)return denied("native server player patch missing");
            var stack=player.getMainHandItem();
            var cap=EpicFightCapabilities.getItemStackCapability(stack);
            if(cap==null)return denied("native item capability missing");
            if(!(cap instanceof WeaponCapability)||cap.isEmpty())return denied("native capability: "+cap.getClass().getSimpleName()+", empty="+cap.isEmpty());
            var innate=cap.getInnateSkill(patch,stack);
            var passive=cap.getPassiveSkill(patch);
            var combos=cap.getAutoAttackMotion(patch);
            if(!original(innate))return denied("expected original innate, got "+skillName(innate));
            if(passive!=null&&!original(passive))return denied("expected original passive, got "+skillName(passive));
            if(form==OsteoforgeNativeForms.Form.ECLIPSE&&passive==null)return denied("Moonless passive missing");
            if(combos==null||combos.isEmpty()||combos.size()>64||combos.stream().anyMatch(java.util.Objects::isNull))
                return denied("invalid native combo list");
            var innateContainer=patch.getSkill(SkillSlots.WEAPON_INNATE);
            var passiveContainer=patch.getSkill(SkillSlots.WEAPON_PASSIVE);
            if(innateContainer==null||passiveContainer==null)return denied("native skill container missing");
            if(innateContainer.getSkill()!=innate)return denied("innate container mismatch: expected "+skillName(innate)+", installed "+skillName(innateContainer.getSkill()));
            if(innateContainer.isDisabled())return denied("innate container disabled");
            if(passiveContainer.getSkill()!=passive)return denied("passive container mismatch: expected "+skillName(passive)+", installed "+skillName(passiveContainer.getSkill()));
            if(passive!=null&&passiveContainer.isDisabled())return denied("passive container disabled");
            var bytes=new ByteArrayOutputStream();
            var innateKeys=new ArrayList<ResourceLocation>();
            var passiveKeys=new ArrayList<ResourceLocation>();
            try(var out=new DataOutputStream(bytes)){
                out.writeInt(1);
                out.writeUTF(form.itemId().toString());
                writeSlot(out,player,innateContainer,innate,innateKeys);
                writeSlot(out,player,passiveContainer,passive,passiveKeys);
            }
            if(bytes.size()>MAX_SNAPSHOT)return denied("native snapshot size limit");
            var snapshot=new OsteoforgeSwitchLedger.Snapshot(OsteoforgeSwitchLedger.Form.valueOf(form.name()),
                    form.itemId().toString(),player.serverLevel().getGameTime(),bytes.toByteArray());
            return new Inspection(Optional.of(new Readout(snapshot,innate.getRegistryName(),
                    Optional.ofNullable(passive).map(Skill::getRegistryName),combos.size(),innateKeys,passiveKeys)),"ready");
        }
        private static String skillName(Skill skill){return skill==null?"absent":String.valueOf(skill.getRegistryName());}
        private static boolean original(Skill skill){
            return skill!=null&&skill.getRegistryName()!=null&&skill.getRegistryName().getNamespace().equals("wom");
        }
        private static void writeSlot(DataOutputStream out,ServerPlayer player,SkillContainer container,Skill skill,
                                      List<ResourceLocation> observed)throws IOException{
            out.writeBoolean(skill!=null);
            if(skill==null){
                if(!container.getDataManager().keySet().isEmpty())throw new IOException("Uninitialized empty slot contains state");
                return;
            }
            out.writeUTF(skill.getRegistryName().toString());
            float resource=container.getResource(),maximum=container.getMaxResource();
            int stack=container.getStack(),duration=container.getRemainDuration(),replace=container.getReplaceCooldown();
            if(!Float.isFinite(resource)||!Float.isFinite(maximum)||resource<0||maximum<0
                    ||stack<0||duration<0||replace<0)throw new IOException("Unbounded native state");
            out.writeFloat(resource);out.writeFloat(maximum);out.writeInt(stack);
            out.writeInt(duration);out.writeInt(replace);out.writeBoolean(container.isActivated());
            var manager=container.getDataManager();
            if(manager.keySet().size()>MAX_KEYS)throw new IOException("Native key limit");
            var keys=new ArrayList<>(manager.keySet());
            keys.sort(Comparator.comparing(k->id(k).toString()));
            var unique=new HashSet<ResourceLocation>();
            out.writeInt(keys.size());
            for(var key:keys){
                ResourceLocation name=id(key);
                if(!unique.add(name))throw new IOException("Duplicate native key");
                byte[] data;
                try{data=encode(player,key,manager.getRawDataValue(key));}
                catch(RuntimeException|IOException invalid){throw new IOException("native codec failed for "+name+" ("+invalid.getClass().getSimpleName()+")",invalid);}
                out.writeUTF(name.toString());out.writeInt(data.length);out.write(data);
                observed.add(name);
                if(out.size()>MAX_SNAPSHOT)throw new IOException("Native snapshot limit");
            }
        }
        private static ResourceLocation id(Holder<SkillDataKey<?>> key){
            return key.unwrapKey().orElseThrow(()->new IllegalArgumentException("Unregistered native key")).location();
        }
        @SuppressWarnings("unchecked")
        private static byte[] encode(ServerPlayer player,Holder<SkillDataKey<?>> holder,Object value)throws IOException{
            var key=(SkillDataKey<Object>)holder.value();
            var encoded=new RegistryFriendlyByteBuf(Unpooled.buffer(32,MAX_KEY_BYTES),player.registryAccess());
            var check=new RegistryFriendlyByteBuf(Unpooled.buffer(32,MAX_KEY_BYTES),player.registryAccess());
            try{
                key.encode(encoded,value);
                byte[] result=new byte[encoded.readableBytes()];
                encoded.getBytes(encoded.readerIndex(),result);
                Object decoded=key.decode(encoded);
                if(encoded.isReadable())throw new IOException("Native codec did not consume its value");
                key.encode(check,decoded);
                byte[] roundTrip=new byte[check.readableBytes()];
                check.getBytes(check.readerIndex(),roundTrip);
                if(!java.util.Arrays.equals(result,roundTrip))throw new IOException("Native codec changed its encoded value");
                return result;
            }finally{encoded.release();check.release();}
        }
    }
}
