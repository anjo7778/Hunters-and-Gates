package com.huntersandgates.bestiary;

import com.huntersandgates.equipment.MonsterMaterialContent;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/**
 * Species material extension only. Never supplies native crystals, experience,
 * money, completion or generic Forgeworks materials.
 */
public final class NativeMonsterMaterialDrops {
    static final String CLAIMED="huntersgates_species_material_claimed";

    private static Item material(TimedMeleeMonster mob){
        if(mob instanceof GreenSlimeEntity)return MonsterMaterialContent.SLIME_RESIDUE.get();
        if(mob instanceof OrcWarriorEntity)return MonsterMaterialContent.ORC_WAR_SIGIL.get();
        if(mob instanceof YoungDragonEntity)return MonsterMaterialContent.YOUNG_DRAGON_SCALE.get();
        return null;
    }

    /** Require an actual tracked UUID, native marker, matching dimension and enrolled survivor. */
    public static boolean eligible(TimedMeleeMonster mob,ServerPlayer killer){return authorization(mob,killer)!=null;}

    private static SpeciesMaterialLedger.Key authorization(TimedMeleeMonster mob,ServerPlayer killer){
        if(!(mob.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||killer==null||!killer.isAlive()||killer.isCreative()||killer.isSpectator()
            ||killer.level()!=level||mob.getPersistentData().getBoolean(CLAIMED)
            ||material(mob)==null||!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return null;
        var tag=mob.getPersistentData();
        if(!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG))return null;
        UUID instanceId;
        try{instanceId=UUID.fromString(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG));}
        catch(IllegalArgumentException invalid){return null;}
        String encounterId=tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG);
        String markerId=tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
        if(encounterId.isBlank()||markerId.isBlank())return null;
        var instance=DungeonInstanceSavedData.get(level).getInstance(instanceId).orElse(null);
        if(instance==null||instance.completed()||!instance.dimension().equals(level.dimension())
            ||!instance.participants().contains(killer.getUUID()))return null;
        var encounter=instance.encounter(encounterId).orElse(null);
        if(encounter==null||!encounter.activated()||encounter.completed()
            ||!encounter.trackedMobs().contains(mob.getUUID()))return null;
        if(encounter.markers().stream().noneMatch(marker->marker.id().equals(markerId)))return null;
        // Keep the material tied to the actual occupied native room, not to a mob
        // moved out of its instance into an ordinary world.
        if(!instance.rooms().stream().anyMatch(room->room.bounds().contains(mob.blockPosition()))
            ||!instance.rooms().stream().anyMatch(room->room.bounds().contains(killer.blockPosition())))return null;
        try{
            var key=new SpeciesMaterialLedger.Key(instanceId,encounterId,markerId);
            return SpeciesMaterialLedger.get(level.getServer()).available(key)?key:null;
        }catch(IllegalArgumentException malformed){return null;}
    }

    /** Snapshot before SLR's death handler can untrack or complete the native encounter. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void beforeNativeDeath(LivingDeathEvent event){
        if(!(event.getEntity() instanceof TimedMeleeMonster mob))return;
        mob.clearMaterialClaim();
        if(event.getSource().getEntity() instanceof ServerPlayer killer){
            var key=authorization(mob,killer);
            if(key!=null)mob.prepareMaterialClaim(killer.getUUID(),mob.level().getGameTime(),key);
        }
    }

    /** Use the normal drop event, so native loot rules/cancellation still apply. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void nativeDrops(LivingDropsEvent event){
        if(!(event.getEntity() instanceof TimedMeleeMonster mob)||!(mob.level() instanceof ServerLevel level)
            ||!level.getServer().isSameThread())return;
        if(!(event.getSource().getEntity() instanceof ServerPlayer killer)){
            mob.clearMaterialClaim();return;
        }
        var approved=mob.consumeMaterialClaim(killer.getUUID(),level.getGameTime());
        Item item=material(mob);
        if(approved==null||item==null||!mob.isDeadOrDying()||killer.isCreative()||killer.isSpectator()
            ||!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)
            ||mob.getPersistentData().getBoolean(CLAIMED))return;
        if(!SpeciesMaterialLedger.get(level.getServer()).reserve(approved))return;
        mob.getPersistentData().putBoolean(CLAIMED,true);
        var drop=new ItemEntity(level,mob.getX(),mob.getY()+.2,mob.getZ(),new ItemStack(item));
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }
    private NativeMonsterMaterialDrops(){}
}
