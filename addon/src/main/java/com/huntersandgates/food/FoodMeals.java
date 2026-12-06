package com.huntersandgates.food;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;

/** One timed benefit per category. Eating refreshes, but never stacks regeneration rates. */
public final class FoodMeals {
    private static final String KEY="huntersgates_food_benefits";
    private FoodMeals() {}
    public static void eaten(LivingEntity actor,String meal) {
        long now=actor.level().getGameTime();
        CompoundTag benefits=actor.getPersistentData().getCompound(KEY);
        switch(meal) {
            case "hunter_breakfast" -> extend(benefits,"stamina",now,3600);
            case "high_protein_meal" -> extend(benefits,"recovery",now,2400);
            case "mana_infused_meal" -> extend(benefits,"mana",now,3600);
            case "dungeon_ration" -> extend(benefits,"ration",now,6000);
            case "monster_steak" -> extend(benefits,"regeneration",now,2400);
            case "pre_raid_feast" -> {
                extend(benefits,"stamina",now,6000); extend(benefits,"mana",now,6000);
                extend(benefits,"ration",now,6000);
            }
            default -> { return; }
        }
        actor.getPersistentData().put(KEY,benefits);
    }
    private static void extend(CompoundTag tag,String key,long now,long ticks) {
        tag.putLong(key,Math.max(now+ticks,Math.min(now+6000,tag.getLong(key))));
    }
    public static boolean active(LivingEntity actor,String key) {
        long end=actor.getPersistentData().getCompound(KEY).getLong(key), now=actor.level().getGameTime();
        return end>now && end<=now+6000;
    }
    /** One server-owned, one-second benefit step; callers enforce the global tick cadence. */
    public static void tick(LivingEntity player) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (active(player,"regeneration") && player.getHealth()<player.getMaxHealth()) player.heal(.25f);
        var nativeState=player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        if (nativeState!=null && nativeState.isPresent()) {
            var state=nativeState.get(); boolean changed=false;
            if (active(player,"recovery") && Double.isFinite(state.Fatigue) && state.Fatigue>0) {
                state.Fatigue=Math.max(0,state.Fatigue-.5); changed=true;
            }
            if (active(player,"mana") && (player instanceof net.solocraft.entity.HunterEntity
                    ||com.huntersandgates.integration.NativeHunterAccess.isAwakened(player))) {
                double max=HunterMana.maximum(player),current=HunterMana.current(player);
                if (Double.isFinite(max) && Double.isFinite(current) && max>0 && current>=0 && current<max) {
                    state.MP=Math.min(max,current+Math.min(5,max*.002)); changed=true;
                }
            }
            if (changed) state.syncPlayerVariables(player);
        }
        if (player instanceof ServerPlayer nativePlayer&&active(player,"stamina") && ModList.get().isLoaded("epicfight")) Epic.regenerate(nativePlayer);
    }
    private static final class Epic {
        static void regenerate(ServerPlayer player) {
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(player);
            if (patch!=null && Float.isFinite(patch.getStamina()) && Float.isFinite(patch.getMaxStamina()))
                patch.setStamina(Math.min(patch.getMaxStamina(),patch.getStamina()+.5f));
        }
    }
}
