package com.huntersandgates.integration.mca;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Exclude only authenticated HG vanilla views from the reviewed MCA automatic
 * conversion queue. No replacement villagers, wallets, world edits or broad
 * conversion switch. Explicit administrative MCA conversion is not intercepted.
 */
public final class McaPopulationBridge {
    private McaPopulationBridge() {}
    private static final class NativePin {
        static final boolean MATCHED = resolve();
        private static boolean resolve() {
            var list = ModList.get();
            if (list == null) return false;
            var mod = list.getModContainerById(McaPopulationPin.MOD_ID);
            var file = list.getModFileById(McaPopulationPin.MOD_ID);
            return mod.isPresent() && file != null && McaPopulationPin.matches(
                    mod.get().getModInfo().getVersion().toString(), file.getFile().getFilePath());
        }
    }
    public static boolean supported() { return NativePin.MATCHED; }

    public static boolean excludesFromAutomaticConversion(Entity entity) {
        if (entity == null || entity.getClass() != Villager.class
                || !(entity.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || !supported()) return false;
        boolean city = entity.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG);
        boolean food = FoodWorldActors.isFoodActor(entity);
        if (!city && !food) return false;
        return (city && ModList.get().isLoaded("hunter_society")
                && level.dimension().equals(Level.OVERWORLD) && CityOwner.contains(level, entity))
                || (food && FoodRuntime.ownsNativeVillager(level, entity.getUUID()));
    }

    // Keep optional Society class linkage behind its actual loaded-mod guard.
    private static final class CityOwner {
        static boolean contains(ServerLevel level, Entity entity) {
            var carrier = (SocietyServicesCarrier) (Object) SocietyServices.nativeData(level.getServer());
            var services = carrier.hg$getServices();
            if (carrier.hg$getQuarantinedServices() != null || services == null) return false;
            var citizen = services.cityLife().civilian(entity.getUUID());
            return citizen != null && citizen.health() > 0;
        }
    }
}
