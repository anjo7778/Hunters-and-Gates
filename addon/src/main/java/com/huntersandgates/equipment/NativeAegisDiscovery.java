package com.huntersandgates.equipment;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/** Authenticated God-pilot boss-room discoveries: one unique core and a separately bounded rare crystal roll. */
public final class NativeAegisDiscovery {
    private static final ResourceLocation DUNGEON=ResourceLocation.parse("slrdungeons:the_absolute_being");
    private static final ResourceLocation BOSS_ROOM=ResourceLocation.parse("slrdungeons:the_absolute_being_lair");
    private static final String CARRIER="sololeveling:dungeon_dimension_s";
    public static final String CORE_TOKEN="huntersgates:aegis_core";
    private record Pending(UUID instance,long seed,String encounter,String marker,UUID finder,long tick){}
    private static final Map<LivingEntity,Pending> PENDING=new WeakHashMap<>();
    private static Pending authorize(LivingEntity mob,ServerPlayer killer){
        if(!(mob.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||!UniqueAegisService.survival(killer)||killer.level()!=level
            ||!level.dimension().location().toString().equals(CARRIER)
            ||!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return null;
        var tag=mob.getPersistentData();
        if(!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG))return null;
        UUID id;
        try{id=UUID.fromString(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG));}
        catch(IllegalArgumentException invalid){return null;}
        if(!id.toString().equals(killer.getPersistentData().getString("slr_dungeon_instance")))return null;
        var ledger=UniqueAegisLedger.get(level.getServer());
        if(ledger.discovered()&&!ExceptionalCrystalLedger.get(level.getServer()).available(id)
            &&!ExceptionalTreasureLedger.get(level.getServer()).available(id))return null;
        var deposits=GateDepositLedger.get(level.getServer());
        if(!deposits.healthy()||deposits.receipt(id).filter(r->r.nativeThreat()==9
            &&r.dimension().equals(CARRIER)&&r.plannedBlocks()==GateDepositPlan.count(9)).isEmpty())return null;
        var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        if(instance==null||instance.completed()||!instance.dimension().equals(level.dimension())
            ||!DUNGEON.equals(instance.dungeonId())||!instance.participants().contains(killer.getUUID()))return null;
        String encounterId=tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG);
        String markerId=tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
        if(!encounterId.matches("[a-zA-Z0-9_.:/-]{1,160}")||!markerId.matches("[a-zA-Z0-9_.:/-]{1,160}"))return null;
        var encounter=instance.encounter(encounterId).orElse(null);
        if(encounter==null||!encounter.activated()||encounter.completed()||!encounter.trackedMobs().contains(mob.getUUID()))return null;
        var marker=encounter.markers().stream().filter(m->markerId.equals(m.id())).findFirst().orElse(null);
        if(marker==null)return null;
        var definition=DungeonDataManager.snapshot().room(BOSS_ROOM).orElse(null);
        if(definition==null||!definition.role().name().equalsIgnoreCase("boss"))return null;
        long bossRooms=instance.rooms().stream().filter(room->BOSS_ROOM.toString().equals(room.roomId())
            &&definition.structure().equals(room.structureId())&&room.bounds().contains(marker.position())
            &&room.bounds().contains(mob.blockPosition())).count();
        if(bossRooms!=1||instance.rooms().stream().noneMatch(room->room.bounds().contains(killer.blockPosition())))return null;
        return new Pending(id,instance.seed(),encounterId,markerId,killer.getUUID(),level.getGameTime());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void beforeDeath(LivingDeathEvent event){
        var mob=event.getEntity();
        if(mob.level().isClientSide)return;
        PENDING.remove(mob);
        if(event.getSource().getEntity() instanceof ServerPlayer killer){
            var approved=authorize(mob,killer);
            if(approved!=null)PENDING.put(mob,approved);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void drops(LivingDropsEvent event){
        var mob=event.getEntity();var approved=PENDING.remove(mob);
        if(approved==null||!(mob.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||!(event.getSource().getEntity() instanceof ServerPlayer killer)||!UniqueAegisService.survival(killer)
            ||killer.level()!=level||!approved.finder().equals(killer.getUUID())||approved.tick()!=level.getGameTime()
            ||!mob.isDeadOrDying()||!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return;
        var discovery=UniqueAegisLedger.get(level.getServer()).discover(approved.finder(),approved.instance(),
            approved.encounter(),approved.marker()).orElse(null);
        if(discovery!=null)addDrop(event,level,mob,core(discovery));
        // This is independent of whether the one world-unique core already exists.
        // Even a NONE outcome is permanently recorded for the native instance.
        var receipt=ExceptionalCrystalLedger.get(level.getServer()).discover(approved.instance(),approved.seed(),
            approved.finder(),approved.encounter(),approved.marker()).orElse(null);
        if(receipt!=null){
            var crystal=switch(receipt.outcome()){
                case NONE -> ItemStack.EMPTY;
                case OMEGA -> new ItemStack(RankedCrystalContent.OMEGA.item().get());
                case GOD -> new ItemStack(RankedCrystalContent.GOD.item().get());
            };
            if(!crystal.isEmpty())addDrop(event,level,mob,crystal);
        }
        // Separate bounded nonunique treasure roll. Empty results are saved as
        // permanently as successful drops; native recovery cannot reroll it.
        var treasure=ExceptionalTreasureLedger.get(level.getServer()).discover(approved.instance(),approved.seed(),
            approved.finder(),approved.encounter(),approved.marker()).orElse(null);
        if(treasure!=null&&!treasure.outcome().isBlank()){
            var key=ResourceLocation.parse(treasure.outcome());
            if(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(key))
                addDrop(event,level,mob,new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(key)));
        }
    }
    private static void addDrop(LivingDropsEvent event,ServerLevel level,LivingEntity mob,ItemStack stack){
        var drop=new ItemEntity(level,mob.getX(),mob.getY()+.2,mob.getZ(),stack);
        drop.setDefaultPickUpDelay();event.getDrops().add(drop);
    }
    static ItemStack core(UniqueAegisLedger.Discovery discovery){
        var stack=new ItemStack(ArtifactContent.AEGIS_CORE.get());
        CustomData.update(DataComponents.CUSTOM_DATA,stack,root->{
            var tag=new CompoundTag();tag.putUUID("identity",discovery.identity());tag.putUUID("token",discovery.token());
            root.put(CORE_TOKEN,tag);
        });
        return stack;
    }
    public static boolean authentic(UniqueAegisLedger.Discovery discovery,UUID finder,ItemStack stack){
        if(discovery==null||finder==null||!finder.equals(discovery.finder())||stack==null
            ||!stack.is(ArtifactContent.AEGIS_CORE.get())||stack.getCount()!=1)return false;
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data==null)return false;
        var root=data.copyTag();
        if(!root.contains(CORE_TOKEN,Tag.TAG_COMPOUND))return false;
        var tag=root.getCompound(CORE_TOKEN);
        return tag.hasUUID("identity")&&tag.hasUUID("token")&&tag.getUUID("identity").equals(discovery.identity())
            &&tag.getUUID("token").equals(discovery.token());
    }
    private NativeAegisDiscovery(){}
}
