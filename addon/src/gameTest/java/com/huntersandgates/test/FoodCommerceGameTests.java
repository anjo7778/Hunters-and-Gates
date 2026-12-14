package com.huntersandgates.test;

import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.food.FoodNetwork;
import com.huntersandgates.food.FoodRuntime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
        FoodCounterFixture.run(helper,(counter,saved,business,leases)->{
            var server=helper.getLevel().getServer();
            var byIdField=PlayerList.class.getDeclaredField("playersByUUID");byIdField.setAccessible(true);
            var playersField=PlayerList.class.getDeclaredField("players");playersField.setAccessible(true);
            var byId=(Map<UUID,ServerPlayer>)byIdField.get(server.getPlayerList());
            var players=(List<ServerPlayer>)playersField.get(server.getPlayerList());
            try(var fixture=TestHunters.unawakened(helper)){
                var player=fixture.player;fixture.state().golds=7319;
                player.setPos(counter.getX()+.5,counter.getY(),counter.getZ()+.5);
                byId.put(player.getUUID(),player);players.add(player);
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
                    leases.remove(player.getUUID());byId.remove(player.getUUID(),player);players.remove(player);
                }
            }
        });
        helper.succeed();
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
