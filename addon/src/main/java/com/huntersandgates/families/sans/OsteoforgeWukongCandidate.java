package com.huntersandgates.families.sans;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.item.WeaponCapability;

/**
 * Read-only preflight for the original JinGuBang provider. Never grants or equips an item,
 * changes a skill, selects a stance, or authorizes the existing WoM snapshot restore path.
 */
public final class OsteoforgeWukongCandidate {
    public static final ResourceLocation ITEM=ResourceLocation.fromNamespaceAndPath("wukong","jingubang");
    private static final String PREFIX="wukong:";
    private static final Map<String,List<String>> COMBOS=Map.of(
            "smash_heavy_attack",combo(false,false),
            "pillar_heavy_attack",combo(false,true),
            "thrust_heavy_attack",combo(false,false),
            "greatsage_heavy_attack",combo(true,false));
    private OsteoforgeWukongCandidate(){}

    private static List<String> combo(boolean sage, boolean pillar){
        String p=PREFIX+(sage?"biped/greatsage/basic/":"biped/");
        if(pillar)return List.of(p+"auto_1",p+"auto_2",p+"auto_3",p+"auto_4",p+"auto_5",
                p+"auto_1",p+"auto_1_dash",PREFIX+"biped/jump_attack/jump_light_pre");
        return List.of(p+"auto_1",p+"auto_2",p+"auto_3",p+"auto_4",p+"auto_5",
                p+"auto_1_dash",PREFIX+"biped/jump_attack/jump_light_pre");
    }
    public record Inspection(boolean matchesNativeProvider,String reason,Optional<ResourceLocation> innate,
                             List<String> comboIds){
        public Inspection{comboIds=List.copyOf(comboIds);}
    }
    private static Inspection deny(String reason){
        return new Inspection(false,reason,Optional.empty(),List.of());
    }
    private static String id(Skill skill){
        return skill==null||skill.getRegistryName()==null?"":skill.getRegistryName().toString();
    }
    public static Inspection inspectHeld(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread())
            return deny("server-thread player required");
        if(!player.isAlive()||player.isRemoved()||player.isSpectator())return deny("player unavailable");
        if(!ModList.get().isLoaded("wukong")||!ModList.get().isLoaded("epicfight"))return deny("native provider absent");
        if(!OsteoforgeNativeForms.reviewedWukongProvider())return deny("unreviewed native provider version");
        var original=BuiltInRegistries.ITEM.getOptional(ITEM).filter(item->item!=Items.AIR);
        if(original.isEmpty()||!player.getMainHandItem().is(original.get())||player.getMainHandItem().getCount()!=1)
            return deny("exact JinGuBang not held");
        try{
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null)return deny("server patch absent");
            var cap=EpicFightCapabilities.getItemStackCapability(player.getMainHandItem());
            if(!(cap instanceof WeaponCapability)||cap.isEmpty()||cap.getWeaponCategory()==null
                    ||!cap.getWeaponCategory().getClass().getName().equals("com.p1nero.wukong.epicfight.weapon.WukongWeaponCategories")
                    ||!cap.getWeaponCategory().toString().equalsIgnoreCase("WK_STAFF"))
                return deny("native staff category mismatch");
            var innate=cap.getInnateSkill(patch,player.getMainHandItem());
            var passive=cap.getPassiveSkill(patch);
            String innateId=id(innate);
            if(!innateId.startsWith(PREFIX)||!COMBOS.containsKey(innateId.substring(PREFIX.length())))
                return deny("original stance innate mismatch");
            if(!id(passive).equals(PREFIX+"staff_spin"))return deny("original passive mismatch");
            var nativeInnate=patch.getSkill(SkillSlots.WEAPON_INNATE);
            var nativePassive=patch.getSkill(SkillSlots.WEAPON_PASSIVE);
            if(nativeInnate==null||nativePassive==null||nativeInnate.getSkill()!=innate
                    ||nativePassive.getSkill()!=passive||nativeInnate.isDisabled()||nativePassive.isDisabled())
                return deny("native installed slot mismatch");
            var motions=cap.getAutoAttackMotion(patch);
            if(motions==null||motions.stream().anyMatch(java.util.Objects::isNull))
                return deny("native combo unavailable");
            var ids=motions.stream().map(a->a.registryName().toString()).toList();
            if(!ids.equals(COMBOS.get(innateId.substring(PREFIX.length()))))
                return new Inspection(false,"original combo order mismatch",Optional.of(innate.getRegistryName()),ids);
            return new Inspection(true,"reviewed native identity and original combo order match",Optional.of(innate.getRegistryName()),ids);
        }catch(RuntimeException ex){return deny("native API: "+ex.getClass().getSimpleName());}
    }
}
