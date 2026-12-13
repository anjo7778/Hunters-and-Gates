package com.huntersandgates.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import net.minecraft.world.item.Items;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

/** Read the real native body and equipment after returning. Recommendations
 * do not lock entry, restore resources, create supplies or spend currency. */
final class MonarchTrialPreparation {
    private MonarchTrialPreparation() {}
    static String describe(ServerPlayer owner) {
        double health=owner.getHealth(), maximum=owner.getMaxHealth();
        double mana=NativeHunterAccess.mana(owner), maxMana=NativeHunterAccess.maxMana(owner);
        int food=owner.getFoodData().getFoodLevel();
        var advice=new ArrayList<String>();
        if (MonarchTrialPreparationRules.injured(health,maximum)) advice.add("recover health before the next trial");
        if (!MonarchTrialPreparationRules.foodSupportsRecovery(food,
                owner.serverLevel().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION)))
            advice.add("restock food or obtain legitimate healing; ordinary food regeneration is not currently assured");
        if (MonarchTrialPreparationRules.lowMana(mana,maxMana)) advice.add("allow native mana to recover");
        if(MonarchNativeAccess.identity(owner).filter("creation"::equals).isPresent()) {
            int iron=owner.getInventory().countItem(Items.IRON_INGOT);
            advice.add("iron ingots carried "+iron+". Pack "+MonarchTrialPreparationRules.creationIron(Kind.DISCOVERY)
                    +" for Discovery or Partial, "+MonarchTrialPreparationRules.creationIron(Kind.COMPLETE)
                    +" for Complete and "+MonarchTrialPreparationRules.creationIron(Kind.DIVINE)
                    +" for Divine, plus spares for retries");
        }
        var equipment=new ArrayList<ItemStack>();
        owner.getArmorSlots().forEach(equipment::add);
        equipment.add(owner.getMainHandItem());equipment.add(owner.getOffhandItem());
        if (equipment.stream().anyMatch(stack->stack.isDamageableItem()
                && MonarchTrialPreparationRules.needsRepair(stack.getDamageValue(),stack.getMaxDamage())))
            advice.add("inspect worn gear at an anvil with matching material and XP, or replace it");
        int meals=0,drinks=0;
        for(int index=0;index<=36;index++){
            var item=index==36?owner.getOffhandItem():owner.getInventory().getItem(index);
            if(MonarchTrialSupplies.staple(item))meals+=item.getCount();
            if(MonarchTrialSupplies.medicine(item))drinks++;
        }
        if(food<18 && meals==0 && com.huntersandgates.food.FoodRuntime.enabled(owner.server))
            advice.add("at a staffed food counter use /hgfood menu to check stock and price");
        String summary=String.format(Locale.ROOT,"Preparation: HP %.1f/%.1f, mana %.1f/%.1f, food %d/20.",health,maximum,mana,maxMana,food);
        return summary + " Plain staples "+meals+", plain healing drinks "+drinks+"." + (advice.isEmpty() ? " Restock and check your actual cooldowns before committing."
                : " Recommended: " + String.join("; ",List.copyOf(advice)) + ".")
                + " You may leave, heal, shop or repair normally after the return; no resources are reset.";
    }
}
