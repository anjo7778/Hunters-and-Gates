package com.huntersandgates.test;

import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodWorldActors;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

/** Synchronous staffed store shared by the two isolated test profiles.
 * Only the economy test owns a synthetic player-list registration. */
final class FoodCounterFixture {
    private FoodCounterFixture() {}
    interface Visit {
        void visit(BlockPos counter, FoodSavedData saved, String business) throws Exception;
    }
    interface Exercise {
        void visit(BlockPos counter, FoodSavedData saved, String business, Map<UUID,?> leases) throws Exception;
    }
    static void withVisitor(GameTestHelper helper, ServerPlayer visitor, Visit exercise) throws Exception {
        run(helper,(counter,saved,business,leases)->{
            helper.assertTrue(helper.getLevel().getServer().getPlayerList().getPlayer(visitor.getUUID())==visitor
                    && !leases.containsKey(visitor.getUUID()),"A fresh connected visitor");
            try {
                exercise.visit(counter,saved,business);
            } finally {
                leases.remove(visitor.getUUID());
            }
        });
    }

    @SuppressWarnings("unchecked")
    static void run(GameTestHelper helper, Exercise exercise) throws Exception {
        var level=helper.getLevel();var server=level.getServer();
        var activeField=FoodRuntime.class.getDeclaredField("ACTIVE");activeField.setAccessible(true);
        var active=(Map<MinecraftServer,FoodSavedData>)activeField.get(null);
        var previous=FoodRuntime.data(server);var saved=new FoodSavedData();
        saved.settings(new FoodSettings(true,FoodSettings.Hunger.RELAXED));
        BlockPos base=helper.absolutePos(new BlockPos(5,8,6));
        var district=new FoodSavedData.District("credits_native",level.dimension().location().toString(),base.offset(0,0,-46));
        String business=FoodEconomy.businessId(district.id,FoodEconomy.BusinessKind.CONVENIENCE_STORE);
        var site=district.plan().site(business);
        var plan=FoodDistrictPlan.plan(site.floorOrigin(),List.of(new FoodDistrictPlan.BusinessSpec(business,"CONVENIENCE_STORE","Credits test store")));
        helper.assertTrue(FoodDistrictBuilder.preflight(level,plan).allowed(),"The native store must begin on clear loaded ground");
        for(int cursor=0;cursor<plan.placements().size();){
            var step=FoodDistrictBuilder.placeStep(level,plan,cursor,512);
            helper.assertTrue(step.pausedReason().isEmpty(),"The actual shop fixture must finish safely");cursor=step.nextBlock();
        }
        district.commissioned=true;district.nextBlock=district.plan().placements().size();
        var districtsField=FoodSavedData.class.getDeclaredField("districts");districtsField.setAccessible(true);
        ((List<FoodSavedData.District>)districtsField.get(saved)).add(district);
        saved.economy().addBusiness(business,FoodEconomy.BusinessKind.CONVENIENCE_STORE,"Credits test store",
                FoodRuntime.position(level,site.counter()),1000,128,0);
        helper.assertTrue(saved.economy().importStock(business,"minecraft:bread",3),"The shop receives three finite fixture loaves");
        UUID employee=UUID.randomUUID();
        saved.economy().addCitizen(employee,"Paid test clerk",FoodEconomy.CitizenKind.CIVILIAN,FoodRuntime.position(level,site.counter()),0);
        saved.economy().assignWorker(employee,business,FoodEconomy.WorkerRole.CLERK,0,0);
        var clerk=FoodWorldActors.ensureOnce(level,employee,"Paid test clerk",business,"CLERK",site.counter(),true).actor();
        helper.assertTrue(clerk!=null,"A native employee must occupy the physical counter");
        try {
            saved.economy().tick(0,64,FoodEconomy.UNLOADED);
            var gate=new FoodRuntime.NativeGate(server,saved);
            helper.assertTrue(gate.workAllowed(saved.economy().business(business))
                            &&saved.economy().business(business).workers().stream().anyMatch(w->w.onDuty()&&gate.canWork(w)),
                    "The purchase fixture must have an intact shop and a paid physically present clerk");
            var leasesField=FoodRuntime.class.getDeclaredField("LEASES");leasesField.setAccessible(true);
            var leases=(Map<UUID,?>)leasesField.get(null);
            active.put(server,saved);
            exercise.visit(site.counter(),saved,business,leases);
        } finally {
            active.put(server,previous);
            clerk.discard();
        }
    }
}
