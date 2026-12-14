package com.huntersandgates.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import net.minecraft.world.item.Items;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.GameRules;

/** Read the real native body and equipment after returning. Recommendations
 * do not lock entry, restore resources, create supplies or spend currency. */
final class MonarchTrialPreparation {
    private MonarchTrialPreparation() {}
    // Keep the optional native combat type out of the common class signature.
    private static final class Epic {
        static String stamina(ServerPlayer owner) {
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(owner);
            return patch==null ? " Stamina unavailable."
                    : MonarchTrialPreparationRules.stamina(patch.getStamina(),patch.getMaxStamina());
        }
    }
    static String describe(ServerPlayer owner) {
        double health=owner.getHealth(), maximum=owner.getMaxHealth();
        double mana=NativeHunterAccess.mana(owner), maxMana=NativeHunterAccess.maxMana(owner);
        int food=owner.getFoodData().getFoodLevel();
        var advice=new ArrayList<String>();
        if (MonarchTrialPreparationRules.injured(health,maximum)) advice.add("recover health before your next fight");
        if (!MonarchTrialPreparationRules.foodSupportsRecovery(food,
                owner.serverLevel().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION)))
            advice.add("restock food or seek healing. Food regeneration may be unavailable");
        if (MonarchTrialPreparationRules.lowMana(mana,maxMana)) advice.add("allow native mana to recover");
        if(MonarchNativeAccess.identity(owner).filter("creation"::equals).isPresent()) {
            int iron=owner.getInventory().countItem(Items.IRON_INGOT);
            advice.add("iron ingots carried "+iron+". Pack "+MonarchTrialPreparationRules.creationIron(Kind.DISCOVERY)
                    +" for Discovery or Partial, "+MonarchTrialPreparationRules.creationIron(Kind.COMPLETE)
                    +" for Complete and "+MonarchTrialPreparationRules.creationIron(Kind.DIVINE)
                    +" for Divine, plus spares for retries");
        }
        for(var slot:List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
                EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND)){
            var item=owner.getItemBySlot(slot);
            if(!item.isDamageableItem()||!MonarchTrialPreparationRules.needsRepair(item.getDamageValue(),item.getMaxDamage()))continue;
            int left=item.getMaxDamage()-item.getDamageValue();
            var material=com.huntersandgates.equipment.GearProfiles.find(item)
                    .map(profile->profile.repair()).filter(id->!id.isBlank()).orElse("matching material");
            advice.add(slot.getName()+" durability "+left+"/"+item.getMaxDamage()
                    +". Check anvil cost with "+material+" and experience levels, or replace the item");
        }
        int meals=0,drinks=0;
        for(int index=0;index<=36;index++){
            var item=index==36?owner.getOffhandItem():owner.getInventory().getItem(index);
            if(MonarchTrialSupplies.staple(item))meals+=item.getCount();
            if(MonarchTrialSupplies.medicine(item))drinks++;
        }
        if(food<18 && meals==0 && com.huntersandgates.food.FoodRuntime.enabled(owner.server))
            advice.add("at a staffed food counter use /hgfood menu to check stock and price");
        String summary=String.format(Locale.ROOT,"Preparation: HP %.1f/%.1f, mana %.1f/%.1f, food %d/20.",health,maximum,mana,maxMana,food);
        if(net.neoforged.fml.ModList.get().isLoaded("epicfight"))summary+=Epic.stamina(owner);
        return summary + " Plain staples "+meals+", plain healing drinks "+drinks+"." + (advice.isEmpty() ? " Restock and check your actual cooldowns before committing."
                : " Recommended: " + String.join(". ",advice) + ".")
                + " This check leaves your supplies and cooldowns unchanged.";
    }
}
