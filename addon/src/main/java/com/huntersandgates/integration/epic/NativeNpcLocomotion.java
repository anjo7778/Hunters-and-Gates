package com.huntersandgates.integration.epic;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.SecretaryEntity;

/** Optional presentation adapter for the two reviewed native human implementations. */
public final class NativeNpcLocomotion {
    private NativeNpcLocomotion() {}

    /** Register before Epic Fight publishes its entity-patch registry during common setup. */
    public static void init(IEventBus modBus) {
        if (!ModList.get().isLoaded("epicfight")) return;
        Loaded.install();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.huntersandgates.client.epic.NativeNpcLocomotionClient.install();
        }
    }

    /** Exact implementations only: a subclass may own an unrelated rig or action controller. */
    public static boolean supported(net.minecraft.world.entity.Entity entity) {
        return entity != null && (entity.getClass() == HunterEntity.class
                || entity.getClass() == SecretaryEntity.class);
    }

    private static final class Loaded {
        private static boolean installed;

        private static synchronized void install() {
            if (installed) return;
            yesman.epicfight.world.capabilities.entitypatch.Faction.ENUM_MANAGER.registerEnumCls(
                    "huntersgates", NativeHumanFaction.class);
            yesman.epicfight.api.event.EpicFightEventHooks.Registry.ENTITY_PATCH.registerEvent(event -> {
                var hunters = net.solocraft.init.SololevelingModEntities.HUNTER.get();
                var secretaries = net.solocraft.init.SololevelingModEntities.SECRETARY.get();
                yesman.epicfight.gameasset.Armatures.registerEntityTypeArmature(hunters,
                        yesman.epicfight.gameasset.Armatures.BIPED);
                yesman.epicfight.gameasset.Armatures.registerEntityTypeArmature(secretaries,
                        yesman.epicfight.gameasset.Armatures.BIPED);
                event.registerEntityPatch(hunters, entity -> supported(entity)
                        ? new NativeHumanLocomotionPatch<>(entity) : null);
                event.registerEntityPatch(secretaries, entity -> supported(entity)
                        ? new NativeHumanLocomotionPatch<>(entity) : null);
            }, "huntersgates:native_human_locomotion");
            installed = true;
        }
    }
}
