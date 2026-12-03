package com.huntersandgates.families.sans;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Candidate-only helpers. The paid equipment owner controls all mutations. */
final class OsteoforgeWukongHandoff {
    private static final String TIMER="wukong_has_effect_timer",CHARGED="playing_wk_charged";
    private OsteoforgeWukongHandoff(){}
    static boolean isStaff(ItemStack stack){
        return stack!=null&&!stack.isEmpty()&&net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getOptional(OsteoforgeWukongCandidate.ITEM).filter(stack::is).isPresent();
    }
    private static CompoundTag data(ItemStack stack){
        var value=stack.get(DataComponents.CUSTOM_DATA);
        return value==null?new CompoundTag():value.copyTag();
    }
    private static boolean valid(CompoundTag tag){
        return (!tag.contains(TIMER)||(tag.contains(TIMER,Tag.TAG_INT)&&tag.getInt(TIMER)>=0))
                &&(!tag.contains(CHARGED)||(tag.contains(CHARGED,Tag.TAG_BYTE)
                &&(tag.getByte(CHARGED)==0||tag.getByte(CHARGED)==1)));
    }
    static boolean itemIdle(ItemStack stack){
        if(!isStaff(stack))return false;
        var tag=data(stack);
        return valid(tag)&&tag.getInt(TIMER)==0&&!tag.getBoolean(CHARGED);
    }
    private static ItemStack normalized(ItemStack stack){
        var copy=stack.copy();var tag=data(copy);
        tag.remove(TIMER);tag.remove(CHARGED);
        if(tag.isEmpty())copy.remove(DataComponents.CUSTOM_DATA);
        else copy.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        return copy;
    }
    static boolean matches(ItemStack expected,ItemStack actual){
        return isStaff(expected)&&isStaff(actual)&&actual.getCount()==1
                &&valid(data(expected))&&valid(data(actual))
                &&ItemStack.matches(normalized(expected),normalized(actual));
    }
    static boolean initializeHeld(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()
                ||!itemIdle(player.getMainHandItem()))return false;
        try{
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null)return false;
            var method=Class.forName("com.p1nero.wukong.listener.CommonForgeEvent")
                    .getMethod("initializeStaff",ServerPlayerPatch.class);
            if(method.getReturnType()!=boolean.class||!java.lang.reflect.Modifier.isStatic(method.getModifiers())
                    ||!Boolean.TRUE.equals(method.invoke(null,patch)))return false;
            return OsteoforgeWukongCandidate.inspectHeld(player).matchesNativeProvider();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError invalid){return false;}
    }
    static String dodgeIdentity(ServerPlayer player){
        var patch=EpicFightCapabilities.getServerPlayerPatch(player);
        if(patch==null)return "";
        var slot=patch.getSkill(SkillSlots.DODGE);
        if(slot==null)return "";
        var skill=slot.getSkill();
        return skill==null?OsteoforgeWukongState.EMPTY_DODGE:skill.getRegistryName()==null?"":skill.getRegistryName().toString();
    }
    static boolean releaseDodge(ServerPlayer player,String previous){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()||isStaff(player.getMainHandItem())
                ||previous==null||previous.isEmpty())return false;
        try{
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null)return false;
            var method=Class.forName("com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive")
                    .getMethod("reconcileDodge",ServerPlayerPatch.class);
            if(method.getReturnType()!=void.class||!java.lang.reflect.Modifier.isStatic(method.getModifiers()))return false;
            method.invoke(null,patch);
            return previous.equals(dodgeIdentity(player));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError invalid){return false;}
    }
    static Optional<OsteoforgeSwitchLedger.Snapshot> capture(ServerPlayer player,long now,
            OsteoforgeWukongProjection.Rules rules){
        if(rules==null||player==null||!itemIdle(player.getMainHandItem()))return Optional.empty();
        return OsteoforgeWukongSnapshot.capture(player).state()
                .filter(state->state.capturedTick()==now)
                .filter(state->OsteoforgeWukongProjection.project(state,now,rules).filter(state::equals).isPresent())
                .flatMap(OsteoforgeWukongState::encode)
                .map(bytes->new OsteoforgeSwitchLedger.Snapshot(OsteoforgeSwitchLedger.Form.STAFF,
                        OsteoforgeWukongState.ITEM,now,bytes));
    }
}
