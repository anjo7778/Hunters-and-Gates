package com.huntersandgates.integration.mca;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Leaves canonical city and food biographies in charge of their existing vanilla bodies. */
public final class McaPopulationBridge {
    private static boolean inspected;
    private static boolean reviewed;

    private McaPopulationBridge() {}

    /** Read-only readiness: exact archive identity and actual target transformation. */
    public static boolean isReady() {
        if (!reviewedArchive()) return false;
        if (!McaPopulationPins.transformed()) {
            try {
                // Loading verifies the required injection; initialization and the
                // native queue constructor are deliberately not requested here.
                Class.forName(McaPopulationPins.TARGET, false, McaPopulationBridge.class.getClassLoader());
            } catch (ClassNotFoundException error) {
                return false;
            }
        }
        return McaPopulationPins.transformed();
    }

    private static synchronized boolean reviewedArchive() {
        if (inspected) return reviewed;
        var mods = ModList.get();
        if (mods == null) return false;
        inspected = true;
        if (!mods.isLoaded("mca") || !mods.isLoaded("hunter_society")) return false;
        var society = mods.getModContainerById("hunter_society").orElseThrow().getModInfo();
        if (!McaPopulationPins.SOCIETY_VERSION.equals(society.getVersion().toString())) return false;
        var mca = mods.getModContainerById("mca").orElseThrow().getModInfo();
        reviewed = McaPopulationPins.reviewed(mca.getVersion().toString(),
                mods.getModFileById("mca").getFile().getFilePath());
        return reviewed;
    }

    /** No marker-only exemption, new biography, UUID rewrite, or admission override. */
    public static boolean preserves(Entity entity) {
        if (entity == null || entity.getClass() != Villager.class || !entity.isAlive() || entity.isRemoved()
                || !(entity.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !isReady()) return false;
        if (entity.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)) return cityOwner(level, entity);
        return FoodWorldActors.isFoodActor(entity) && foodOwner(level, entity);
    }

    private static boolean cityOwner(ServerLevel level, Entity entity) {
        if (!Level.OVERWORLD.equals(level.dimension())) return false;
        // Read the existing carrier directly. SocietyServices.state() can create
        // a missing extension; that would not be evidence of an existing owner.
        var carrier = (SocietyServicesCarrier) (Object) SocietyServices.nativeData(level.getServer());
        if (carrier.hg$getQuarantinedServices() != null || carrier.hg$getServices() == null) return false;
        var person = carrier.hg$getServices().cityLife().civilian(entity.getUUID());
        return person != null && person.health() > 0;
    }

    private static boolean foodOwner(ServerLevel level, Entity entity) {
        var saved = FoodRuntime.existingData(level.getServer());
        if (saved == null || !saved.healthy() || saved.hasNativeHunter(entity.getUUID())) return false;
        var person = saved.economy().citizen(entity.getUUID());
        String dimension = level.dimension().location().toString();
        if (person == null || !person.available() || person.kind() == FoodEconomy.CitizenKind.PLAYER
                || !dimension.equals(person.position().dimension())) return false;
        String businessId = FoodWorldActors.businessId(entity);
        var business = saved.economy().business(businessId);
        if (business == null || !dimension.equals(business.position().dimension())) return false;
        String role = FoodWorldActors.role(entity);
        if (person.employer() == null) return "CUSTOMER".equals(role);
        return person.employer().equals(businessId) && business.workers().stream().anyMatch(worker ->
                worker.id().equals(person.id()) && worker.businessId().equals(businessId) && worker.role().name().equals(role));
    }
}
