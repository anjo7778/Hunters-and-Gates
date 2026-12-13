package com.huntersandgates.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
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
        var equipment=new ArrayList<ItemStack>();
        owner.getArmorSlots().forEach(equipment::add);
        equipment.add(owner.getMainHandItem());equipment.add(owner.getOffhandItem());
        if (equipment.stream().anyMatch(stack->stack.isDamageableItem()
                && MonarchTrialPreparationRules.needsRepair(stack.getDamageValue(),stack.getMaxDamage())))
            advice.add("repair or replace worn equipment");
        String summary=String.format(Locale.ROOT,"Preparation: HP %.1f/%.1f, mana %.1f/%.1f, food %d/20.",health,maximum,mana,maxMana,food);
        return summary + (advice.isEmpty() ? " Restock and check your actual cooldowns before committing."
                : " Recommended: " + String.join("; ",List.copyOf(advice)) + ".")
                + " You may leave, heal, shop or repair normally after the return; no resources are reset.";
    }
}
