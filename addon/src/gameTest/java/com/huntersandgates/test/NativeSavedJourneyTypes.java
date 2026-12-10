package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeService;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.*;

/** Test-only native saved observer subtype. Dimensions, eye height, category,
 * attributes and inherited Villager mechanics match the pinned vanilla type.
 * The ordinary native entity registry reloads it; no test DTO recreates a body.
 * Production persistence admission is unchanged and still requires real duty.
 * All original tests continue to use EntityType.VILLAGER unless this explicit
 * dedicated casualty-restart selector was supplied before JVM startup. */
final class NativeSavedJourneyTypes {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,HuntersGatesTestMod.MOD_ID);
    private static final DeferredHolder<EntityType<?>,EntityType<NativeJourneyVillager>> SAVED=TYPES.register("saved_journey_villager",()->
            EntityType.Builder.<NativeJourneyVillager>of(NativeJourneyVillager::new,MobCategory.MISC).sized(.6f,1.95f).eyeHeight(1.62f).clientTrackingRange(10).build("huntersgates_test:saved_journey_villager"));
    static void register(IEventBus bus){TYPES.register(bus);bus.addListener(NativeSavedJourneyTypes::attributes);NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,NativeSavedJourneyTypes::loaded);}
    static EntityType<? extends Villager> forRun(){return Boolean.getBoolean("huntersgates.municipalRoadCasualtyRestart")?SAVED.get():EntityType.VILLAGER;}
    private static void attributes(EntityAttributeCreationEvent event){event.put(SAVED.get(),Villager.createAttributes().build());}
    private static void loaded(EntityJoinLevelEvent event){
        if(event.getEntity() instanceof NativeJourneyVillager body&&body.getType()==SAVED.get()&&event.getLevel() instanceof ServerLevel level){
            if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))throw new IllegalStateException("Saved city observer requires its original Society owner");
            if(event.loadedFromDisk())body.observeActualDiskLoad(event);
            body.bindLoadedCity(CityLifeService.state(level.getServer()));body.observeWorkTransfers();
        }
    }
}
