package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.integration.mca.McaPopulationBridge;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Focused native queue admission, not a completed physical conversion/rejoin journey. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMcaPopulationRecoveryGameTests {
    @GameTest(template="empty", batch="huntersgates_mca_recovery", timeoutTicks=100)
    @SuppressWarnings("unchecked")
    public static void canonicalOwnersRejectAutomaticMcaQueueWithoutDisablingOrdinaryAdmission(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        if (!ModList.get().isLoaded("mca")) {
            helper.assertTrue(!McaPopulationBridge.supported()
                    && !McaPopulationBridge.excludesFromAutomaticConversion(body(level, at, UUID.randomUUID())),
                    "MCA-absent runtime must not alter vanilla entities");
            helper.succeed();
            return;
        }
        helper.assertTrue(McaPopulationBridge.supported(), "Require the exact original MCA archive");
        var server = level.getServer();
        var carrier = (SocietyServicesCarrier) (Object) SocietyServices.nativeData(server);
        var previousServices = carrier.hg$getServices();
        var previousQuarantine = carrier.hg$getQuarantinedServices();
        var previousFood = FoodRuntime.data(server);
        var activeField = FoodRuntime.class.getDeclaredField("ACTIVE");
        activeField.setAccessible(true);
        var active = (Map<MinecraftServer, FoodSavedData>) activeField.get(null);
        var food = new FoodSavedData();
        var services = new SocietyServicesState();
        UUID worker = UUID.randomUUID();
        try {
            carrier.hg$setQuarantinedServices(null);
            carrier.hg$setServices(services);
            active.put(server, food);
            var city = services.cityLife();
            city.bind("a".repeat(64));
            city.registerFacility("f/0/0/house/1", "HOUSE", 0, 0, "Native recovery fixture");
            UUID cityId = city.civilians().iterator().next().id();
            var pos = new FoodEconomy.Position(level.dimension().location().toString(), 0, 64, 0);
            helper.assertTrue(food.economy().addBusiness("market", FoodEconomy.BusinessKind.SUPERMARKET,
                            "Market", pos, 1000, 128, 0)
                    && food.economy().addCitizen(worker, "Saved clerk", FoodEconomy.CitizenKind.CIVILIAN, pos, 40)
                    && food.economy().assignWorker(worker, "market", FoodEconomy.WorkerRole.CLERK, 0, 0),
                    "Disposable owner records must be funded and established");

            Villager cityBody = body(level, at, cityId);
            cityBody.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
            Villager foodBody = body(level, at, worker);
            foodBody.getPersistentData().putBoolean(FoodWorldActors.OWNER_KEY, true);
            Villager falseCity = body(level, at, UUID.randomUUID());
            falseCity.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
            Villager falseFood = body(level, at, UUID.randomUUID());
            falseFood.getPersistentData().putBoolean(FoodWorldActors.OWNER_KEY, true);
            Villager ordinary = body(level, at, UUID.randomUUID());

            var queueType = Class.forName("net.conczin.mca.server.SpawnQueue");
            var queue = queueType.getDeclaredConstructor().newInstance();
            var admit = queueType.getMethod("addVillager", Entity.class);
            // The actual native admission code runs on a disposable queue instance.
            // We never drain it: no test conversion body can escape into the world.
            helper.assertTrue(McaPopulationBridge.excludesFromAutomaticConversion(cityBody)
                    && McaPopulationBridge.excludesFromAutomaticConversion(foodBody)
                    && !(Boolean) admit.invoke(queue, cityBody)
                    && !(Boolean) admit.invoke(queue, foodBody),
                    "Canonical city/food views must be rejected by the actual transformed queue");
            helper.assertTrue(!McaPopulationBridge.excludesFromAutomaticConversion(falseCity)
                    && !McaPopulationBridge.excludesFromAutomaticConversion(falseFood)
                    && !McaPopulationBridge.excludesFromAutomaticConversion(ordinary)
                    && (Boolean) admit.invoke(queue, ordinary)
                    && (Boolean) admit.invoke(queue, falseCity)
                    && (Boolean) admit.invoke(queue, falseFood),
                    "Ordinary and forged-marker bodies must retain native admission");
            helper.assertTrue(city.civilian(cityId) != null
                    && food.economy().citizen(worker).balance() == 40
                    && food.economy().citizen(worker).employer().equals("market"),
                    "Read-only queue exemption preserves the actual owner records");
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_MCA_POPULATION_QUEUE city=refused food=refused ordinary=admitted forged=admitted scope=queue-only");
        } finally {
            carrier.hg$setServices(previousServices);
            carrier.hg$setQuarantinedServices(previousQuarantine);
            active.put(server, previousFood);
        }
        helper.succeed();
    }

    private static Villager body(ServerLevel level, BlockPos at, UUID id) {
        var villager = Objects.requireNonNull(EntityType.VILLAGER.create(level));
        villager.setUUID(id);
        villager.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        villager.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.NATURAL, null);
        return villager;
    }
}
