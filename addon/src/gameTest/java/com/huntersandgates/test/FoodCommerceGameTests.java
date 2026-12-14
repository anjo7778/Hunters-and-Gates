package com.huntersandgates.test;

import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.food.FoodNetwork;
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
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One real paid shop flow, also executed by the Society-absent food matrix. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodCommerceGameTests {
    @GameTest(template="food_site",timeoutTicks=80)
    public static void nativeFoodPurchaseUsesCreditsWithoutSocietyAndPreservesPrivateGold(GameTestHelper helper)throws Exception {
        withCounter(helper, null, null);
        helper.succeed();
    }

    interface CounterExercise {
        void visit(BlockPos counter, FoodSavedData saved, String business);
    }

    @SuppressWarnings("unchecked")
    static void withCounter(GameTestHelper helper, ServerPlayer visitor, CounterExercise exercise)throws Exception {
        helper.assertTrue((visitor==null)==(exercise==null), "A separate exercise requires its connected visitor");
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
        saved.economy().tick(0,64,FoodEconomy.UNLOADED);
        var gate=new FoodRuntime.NativeGate(server,saved);
        helper.assertTrue(gate.workAllowed(saved.economy().business(business))
                        &&saved.economy().business(business).workers().stream().anyMatch(w->w.onDuty()&&gate.canWork(w)),
                "The purchase fixture must have an intact shop and a paid physically present clerk");
        var byIdField=PlayerList.class.getDeclaredField("playersByUUID");byIdField.setAccessible(true);
        var playersField=PlayerList.class.getDeclaredField("players");playersField.setAccessible(true);
        var byId=(Map<UUID,ServerPlayer>)byIdField.get(server.getPlayerList());
        var players=(List<ServerPlayer>)playersField.get(server.getPlayerList());
        var leasesField=FoodRuntime.class.getDeclaredField("LEASES");leasesField.setAccessible(true);
        var leases=(Map<UUID,?>)leasesField.get(null);
        if (exercise!=null) {
            try {
                helper.assertTrue(byId.get(visitor.getUUID())==visitor && players.contains(visitor)
                        && !leases.containsKey(visitor.getUUID()), "Only the fresh logged-in buyer at this counter");
                active.put(server,saved);
                try {
                    exercise.visit(site.counter(),saved,business);
                } finally {
                    leases.remove(visitor.getUUID());
                }
            } finally {
                clerk.discard();
                active.put(server,previous);
            }
            return;
        }
        try(var fixture=TestHunters.unawakened(helper)){
            var player=fixture.player;fixture.state().golds=7319;
            player.setPos(site.counter().getX()+.5,site.counter().getY(),site.counter().getZ()+.5);
            byId.put(player.getUUID(),player);players.add(player);active.put(server,saved);
            try{
                helper.assertTrue(WorldCredits.available(player)&&WorldCredits.balance(player)==0,
                        "A new public account starts at zero despite nonzero private System Gold");
                helper.assertTrue(FoodRuntime.open(player,business,""),
                        "The actual nearby shop must open with or without Hunter Society installed");
                var unfunded=menu(leases.get(player.getUUID()));int row=breadRow(unfunded);
                long sellerBefore=saved.economy().business(business).balance();
                FoodRuntime.purchase(player,unfunded.token(),row);
                helper.assertTrue(WorldCredits.balance(player)==0&&fixture.state().golds==7319
                                &&player.getInventory().countItem(Items.BREAD)==0
                                &&saved.economy().business(business).stock().get("minecraft:bread")==3
                                &&saved.economy().business(business).balance()==sellerBefore,
                        "Private Gold cannot pay a public quote or mutate item/merchant custody when Credits are missing");
                helper.assertTrue(WorldCredits.add(player,20),"Explicit public test funding must succeed");
                helper.assertTrue(FoodRuntime.open(player,business,""),"A funded owner can refresh its real native quote");
                var funded=menu(leases.get(player.getUUID()));row=breadRow(funded);long price=funded.rows().get(row).price();
                helper.assertTrue(funded.wallet()==20&&price>0&&price<=20,"The authenticated quote exposes the public account and real price");
                FoodRuntime.purchase(player,funded.token(),row);
                helper.assertTrue(WorldCredits.balance(player)==20-price&&fixture.state().golds==7319
                                &&player.getInventory().countItem(Items.BREAD)==1
                                &&saved.economy().business(business).stock().get("minecraft:bread")==2
                                &&saved.economy().business(business).balance()==sellerBefore+price,
                        "One real serving transfers its exact Credits price and preserves the independent private wallet");
                FoodRuntime.purchase(player,funded.token(),row);
                helper.assertTrue(WorldCredits.balance(player)==20-price&&fixture.state().golds==7319
                                &&player.getInventory().countItem(Items.BREAD)==1
                                &&saved.economy().business(business).stock().get("minecraft:bread")==2,
                        "Replaying the consumed server token cannot debit Credits or duplicate the native food stack");
                var refreshed=FoodRuntime.openNearbyMenu(player).orElseThrow();
                helper.assertTrue(refreshed.business().equals(business)&&!refreshed.token().equals(funded.token())
                                &&refreshed.wallet()==20-price&&refreshed.rows().get(breadRow(refreshed)).stock()==2
                                &&player.getInventory().countItem(Items.BREAD)==1&&fixture.state().golds==7319,
                        "A local restock quote shows remaining finite stock and creates no purchase");
                var bread=player.getInventory().items.stream().filter(s->s.is(Items.BREAD)).findFirst().orElseThrow();
                helper.assertTrue(com.huntersandgates.monarch.MonarchTrialSupplies.staple(bread)
                                &&!com.huntersandgates.monarch.MonarchTrialSupplies.medicine(bread),
                        "The paid ordinary serving is eligible for a later normal food input");
            }finally{
                leases.remove(player.getUUID());byId.remove(player.getUUID(),player);players.remove(player);active.put(server,previous);
            }
        }finally{clerk.discard();active.put(server,previous);}
    }

    private static FoodNetwork.Shop menu(Object lease)throws Exception{
        if(lease==null)throw new AssertionError("Production open must issue a server-owned quote");
        var method=lease.getClass().getDeclaredMethod("menu");method.setAccessible(true);
        return (FoodNetwork.Shop)method.invoke(lease);
    }
    private static int breadRow(FoodNetwork.Shop shop){
        for(int i=0;i<shop.rows().size();i++)if(shop.rows().get(i).item().equals("minecraft:bread"))return i;
        throw new AssertionError("The original finite bread offer must be in the real quote");
    }
}
