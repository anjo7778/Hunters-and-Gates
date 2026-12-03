package com.huntersandgates.families.sans;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import yesman.epicfight.registry.EpicFightRegistries;
import yesman.epicfight.skill.SkillCategories;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Optional native provider diagnostic. Captures actual registered values; never restores or equips. */
public final class OsteoforgeWukongSnapshot {
    private static final int MAX_KEYS=64, MAX_KEY_BYTES=8192;
    private OsteoforgeWukongSnapshot(){}
    public record Inspection(Optional<OsteoforgeWukongState.State> state,String reason){}
    private static Inspection denied(String reason){return new Inspection(Optional.empty(),reason);}
    public static Inspection capture(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread())return denied("server-thread player required");
        if(!PowerCombat.eligible(player,PowerFamily.SANS))return denied("Sans eligibility missing");
        if(!player.isAlive()||player.isRemoved()||player.isSpectator()||player.swinging||player.isUsingItem()
                ||player.isPassenger()||!player.onGround())return denied("unsafe switch window");
        var check=OsteoforgeWukongCandidate.inspectHeld(player);
        if(!check.matchesNativeProvider())return denied(check.reason());
        try{
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null||patch.isVanillaMode()||patch.isStunned()||patch.isHoldingAny())return denied("native player unavailable");
            var entityState=patch.getEntityState();
            if(entityState==null||!entityState.canSwitchHoldingItem()||entityState.inaction()||entityState.attacking()
                    ||entityState.hurt()||entityState.knockDown()||!entityState.canUseSkill())return denied("native action active");
            var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
            var passive=patch.getSkill(SkillSlots.WEAPON_PASSIVE);
            var dodge=patch.getSkill(SkillSlots.DODGE);
            String innateId=skillId(innate);
            var stance=Arrays.stream(OsteoforgeWukongState.Stance.values())
                    .filter(st->st.innate().equals(innateId)).findFirst();
            if(stance.isEmpty())return denied("unknown Wukong stance");
            var styleSlots=patch.getPlayerSkills().listSkillContainers()
                    .filter(slot->Arrays.stream(OsteoforgeWukongState.Stance.values())
                            .anyMatch(st->st.style().equals(skillId(slot)))).toList();
            if(styleSlots.size()!=1||!skillId(styleSlots.getFirst()).equals(stance.get().style()))
                return denied("native stance slot mismatch");
            if(!"wukong:dodge".equals(skillId(dodge)))return denied("native dodge lease absent");
            // Optional, fixed bridge to the isolated provider. No direct Wukong class linkage.
            String previous=previousDodge(patch);
            if(!OsteoforgeWukongState.EMPTY_DODGE.equals(previous)){
                var id=ResourceLocation.tryParse(previous);
                if(id==null||!EpicFightRegistries.SKILL.containsKey(id))return denied("previous dodge identity missing");
                var original=EpicFightRegistries.SKILL.get(id);
                if(original==null||original.getCategory()!=SkillCategories.DODGE||"wukong:dodge".equals(previous))
                    return denied("previous dodge identity invalid");
            }
            var state=new OsteoforgeWukongState.State(player.getUUID(),player.serverLevel().getGameTime(),
                    stance.get(),previous,slot(player,styleSlots.getFirst()),slot(player,innate),
                    slot(player,passive),slot(player,dodge));
            if(!state.idle())return denied("non-idle native skill data");
            var bytes=OsteoforgeWukongState.encode(state);
            if(bytes.isEmpty()||OsteoforgeWukongState.decode(bytes.get(),player.getUUID()).filter(state::equals).isEmpty())
                return denied("native state round trip failed");
            return new Inspection(Optional.of(state),"captured native state; restore not authorized");
        }catch(ReflectiveOperationException|IOException|RuntimeException|LinkageError ex){
            return denied("native capture: "+ex.getClass().getSimpleName());
        }
    }
    private static String skillId(SkillContainer slot){
        if(slot==null||slot.getSkill()==null||slot.getSkill().getRegistryName()==null)return "";
        return slot.getSkill().getRegistryName().toString();
    }
    private static String previousDodge(ServerPlayerPatch patch)throws ReflectiveOperationException{
        var type=Class.forName("com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive");
        var method=type.getMethod("previousDodgeIdentity",ServerPlayerPatch.class);
        if(method.getReturnType()!=String.class||!java.lang.reflect.Modifier.isStatic(method.getModifiers()))
            throw new NoSuchMethodException("invalid custody bridge");
        return (String)method.invoke(null,patch);
    }
    private static OsteoforgeWukongState.Slot slot(ServerPlayer player,SkillContainer slot)throws IOException{
        if(slot==null||slot.getSkill()==null||slot.isDisabled())throw new IOException("unavailable native slot");
        var manager=slot.getDataManager();
        if(manager.keySet().size()>MAX_KEYS)throw new IOException("native key limit");
        var holders=new ArrayList<>(manager.keySet());
        holders.sort(Comparator.comparing(OsteoforgeWukongSnapshot::keyId));
        var keys=new ArrayList<OsteoforgeWukongState.Key>();
        for(var holder:holders){
            String name=keyId(holder);
            Object value=manager.getRawDataValue(holder);
            if(!(value instanceof Boolean||value instanceof Integer||value instanceof Float))
                throw new IOException("unrecognized native primitive");
            keys.add(new OsteoforgeWukongState.Key(name,encode(player,holder,value)));
        }
        return new OsteoforgeWukongState.Slot(skillId(slot),slot.getResource(),slot.getMaxResource(),slot.getStack(),
                slot.getRemainDuration(),slot.getReplaceCooldown(),slot.isActivated(),keys);
    }
    private static String keyId(Holder<SkillDataKey<?>> holder){
        return holder.unwrapKey().orElseThrow().location().toString();
    }
    @SuppressWarnings("unchecked")
    private static byte[] encode(ServerPlayer player,Holder<SkillDataKey<?>> holder,Object value)throws IOException{
        var codec=(SkillDataKey<Object>)holder.value();
        var bytes=new RegistryFriendlyByteBuf(Unpooled.buffer(16,MAX_KEY_BYTES),player.registryAccess());
        var check=new RegistryFriendlyByteBuf(Unpooled.buffer(16,MAX_KEY_BYTES),player.registryAccess());
        try{
            codec.encode(bytes,value);
            byte[] original=new byte[bytes.readableBytes()];bytes.getBytes(bytes.readerIndex(),original);
            Object decoded=codec.decode(bytes);
            if(bytes.isReadable()||!java.util.Objects.equals(value,decoded))throw new IOException("native key decode mismatch");
            codec.encode(check,decoded);
            byte[] again=new byte[check.readableBytes()];check.getBytes(check.readerIndex(),again);
            if(!Arrays.equals(original,again))throw new IOException("noncanonical native key");
            return original;
        }finally{bytes.release();check.release();}
    }
}
