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
    public static Optional<Readout> capture(ServerPlayer player,OsteoforgeNativeForms.Form form){
        if(player==null||form==null||player.getServer()==null||!player.getServer().isSameThread()
                ||!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||!PowerCombat.eligible(player,PowerFamily.SANS)
                ||!ModList.get().isLoaded("epicfight")||!ModList.get().isLoaded("wom"))return Optional.empty();
        var item=OsteoforgeNativeForms.resolve(form);
        if(item.isEmpty()||!player.getMainHandItem().is(item.get())||player.getMainHandItem().getCount()!=1)return Optional.empty();
        try{return Loaded.capture(player,form);}
        catch(RuntimeException|IOException invalid){return Optional.empty();}
    }
    private static final class Loaded {
        static Optional<Readout> capture(ServerPlayer player,OsteoforgeNativeForms.Form form)throws IOException{
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null)return Optional.empty();
            var stack=player.getMainHandItem();
            var cap=EpicFightCapabilities.getItemStackCapability(stack);
            if(!(cap instanceof WeaponCapability)||cap.isEmpty())return Optional.empty();
            var innate=cap.getInnateSkill(patch,stack);
            var passive=cap.getPassiveSkill(patch);
            var combos=cap.getAutoAttackMotion(patch);
            if(!original(innate)||passive!=null&&!original(passive)
                    ||form==OsteoforgeNativeForms.Form.ECLIPSE&&passive==null
                    ||combos==null||combos.isEmpty()||combos.size()>64||combos.stream().anyMatch(java.util.Objects::isNull))
                return Optional.empty();
            var innateContainer=patch.getSkill(SkillSlots.WEAPON_INNATE);
            var passiveContainer=patch.getSkill(SkillSlots.WEAPON_PASSIVE);
            if(innateContainer==null||passiveContainer==null||innateContainer.getSkill()!=innate
                    ||innateContainer.isDisabled()||passiveContainer.getSkill()!=passive
                    ||passive!=null&&passiveContainer.isDisabled())return Optional.empty();
            var bytes=new ByteArrayOutputStream();
            var innateKeys=new ArrayList<ResourceLocation>();
            var passiveKeys=new ArrayList<ResourceLocation>();
            try(var out=new DataOutputStream(bytes)){
                out.writeInt(1);
                out.writeUTF(form.itemId().toString());
                writeSlot(out,player,innateContainer,innate,innateKeys);
                writeSlot(out,player,passiveContainer,passive,passiveKeys);
            }
            if(bytes.size()>MAX_SNAPSHOT)return Optional.empty();
            var snapshot=new OsteoforgeSwitchLedger.Snapshot(OsteoforgeSwitchLedger.Form.valueOf(form.name()),
                    form.itemId().toString(),player.serverLevel().getGameTime(),bytes.toByteArray());
            return Optional.of(new Readout(snapshot,innate.getRegistryName(),
                    Optional.ofNullable(passive).map(Skill::getRegistryName),combos.size(),innateKeys,passiveKeys));
        }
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
                byte[] data=encode(player,key,manager.getRawDataValue(key));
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
