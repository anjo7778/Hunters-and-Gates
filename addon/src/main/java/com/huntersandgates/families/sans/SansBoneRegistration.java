package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Infrastructure only: panels cannot be saved or independently summoned. */
public final class SansBoneRegistration {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,HuntersGates.ID);
    public static final DeferredHolder<EntityType<?>,EntityType<SansBonePanel>> PANEL=TYPES.register("families/sans/bone_panel",
            ()->EntityType.Builder.<SansBonePanel>of(SansBonePanel::new,MobCategory.MISC).sized(.3f,3)
                    .clientTrackingRange(10).updateInterval(2).noSave().noSummon().build(HuntersGates.ID+":families/sans/bone_panel"));
    private SansBoneRegistration(){}
    static void register(IEventBus bus){TYPES.register(bus);bus.addListener(SansBoneRegistration::attributes);}
    private static void attributes(EntityAttributeCreationEvent event){event.put(PANEL.get(),SansBonePanel.attributes().build());}
}
