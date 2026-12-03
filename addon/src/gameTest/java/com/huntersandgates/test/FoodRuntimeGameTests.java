package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.food.FoodItems;
import com.huntersandgates.food.FoodMeals;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;

/** Native world ownership, transformed hunger, real consumable stacks and exact native save custody. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodRuntimeGameTests {
    private static final String BATCH="huntersgates_food_runtime";
    private static final FoodEconomy.Position POS=new FoodEconomy.Position("minecraft:overworld",0,64,0);

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void nativeFoodWorldOwnerIsUniqueAndRestoresSettings(GameTestHelper helper){
        var server=helper.getLevel().getServer();var saved=FoodRuntime.data(server);var previous=saved.settings();
        try{
            helper.assertTrue(saved==FoodRuntime.data(server),"One server owns one persistent food economy instance");
            saved.settings(new FoodSettings(true,FoodSettings.Hunger.RELAXED));
            helper.assertTrue(FoodRuntime.enabled(server),"World-specific opt-in activates the food controller");
            helper.assertTrue(saved.economy()==FoodRuntime.data(server).economy(),"Native requests share one stock and payment ledger");
            saved.settings(new FoodSettings(false,FoodSettings.Hunger.REALISTIC));
            helper.assertTrue(!FoodRuntime.enabled(server),"Disabling the world immediately makes the feature inert");
        }finally{saved.settings(previous);}
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void futureNativeSaveIsPreservedInsteadOfResetOrReseed(GameTestHelper helper){
        var original=new FoodSavedData().save(new CompoundTag(),helper.getLevel().registryAccess());
        original.putInt("schema",FoodSavedData.SCHEMA+1);original.putString("future_food_owner","do not discard");
        var opaque=new CompoundTag();opaque.putLong("future_counter",918273645L);original.put("future_payload",opaque);
        var loaded=FoodSavedData.load(original,helper.getLevel().registryAccess());
        helper.assertTrue(!loaded.healthy(),"Unknown native schema quarantines the feature");
        helper.assertTrue(original.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "Quarantine returns every original NBT field unchanged rather than an empty replacement world");
        boolean rejected=false;try{loaded.settings(new FoodSettings(true,FoodSettings.Hunger.NORMAL));}catch(IllegalStateException expected){rejected=true;}
        helper.assertTrue(rejected,"Quarantined records cannot be enabled accidentally");helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void malformedNativeEconomyKeepsOriginalCustodyForRecovery(GameTestHelper helper){
        var saved=new FoodSavedData();var who=UUID.randomUUID();
        saved.economy().addCitizen(who,"Recorded customer",FoodEconomy.CitizenKind.PLAYER,POS,50);
        var original=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
        var json=JsonParser.parseString(original.getString("economy")).getAsJsonObject();
        json.getAsJsonObject("citizens").getAsJsonObject(who.toString()).addProperty("balance",-100);
        original.putString("economy",json.toString());
        var loaded=FoodSavedData.load(original,helper.getLevel().registryAccess());
        helper.assertTrue(!loaded.healthy(),"Invalid native-backed balances fail closed");
        helper.assertTrue(original.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "Corrupt account data remains available for recovery rather than silently creating free startup capital");helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void nativeNbtRoundTripRetainsPurchaseNonceStockAndCustomerOwnership(GameTestHelper helper){
        var saved=new FoodSavedData();var economy=saved.economy();UUID worker=UUID.randomUUID(),player=UUID.randomUUID();
        economy.addBusiness("market",FoodEconomy.BusinessKind.SUPERMARKET,"Market",POS,1000,128,0);
        economy.addCitizen(worker,"Clerk",FoodEconomy.CitizenKind.CIVILIAN,POS,40);
        economy.assignWorker(worker,"market",FoodEconomy.WorkerRole.CLERK,0,0);
        economy.addCitizen(player,"Player",FoodEconomy.CitizenKind.PLAYER,POS,100);
        economy.importStock("market","minecraft:bread",5);economy.tick(0,128,FoodEconomy.UNLOADED);
        long money=economy.totalMoney();String tx=economy.nextTransactionId(player);
        helper.assertTrue(economy.purchase(tx,player,"market","minecraft:bread",1,false).success(),"Actual finite ledger purchase succeeds");
        var original=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
        var loaded=FoodSavedData.load(original,helper.getLevel().registryAccess());
        helper.assertTrue(loaded.healthy()&&original.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "Native NBT stores the complete food world, including payment and stock custody");
        var after=loaded.economy();
        helper.assertTrue(after.citizen(player).pantry().getOrDefault("minecraft:bread",0)==1
                &&after.business("market").stock().getOrDefault("minecraft:bread",0)==4&&after.totalMoney()==money,
                "One customer owns the bought loaf and the seller owns exactly four remaining loaves");
        var replay=after.purchase(tx,player,"market","minecraft:bread",1,false);
        helper.assertTrue(!replay.success()&&replay.replayed()&&after.totalMoney()==money,
                "A native save/reload cannot replay a settled purchase or debit its wallet twice");helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void realPlayerExhaustionRespectsAllWorldModesAndInertDefault(GameTestHelper helper){
        var saved=FoodRuntime.data(helper.getLevel().getServer());var previous=saved.settings();
        try(var fixture=TestHunters.unawakened(helper)){
            var player=fixture.player;
            for(var mode:FoodSettings.Hunger.values()){
                saved.settings(new FoodSettings(true,mode));player.getFoodData().setExhaustion(0);
                player.causeFoodExhaustion(1);
                helper.assertTrue(Math.abs(player.getFoodData().getExhaustionLevel()-mode.exhaustionMultiplier())<.0001,
                        "The transformed native Player method applies exactly the "+mode.name()+" exhaustion multiplier");
            }
            saved.settings(FoodSettings.defaults());player.getFoodData().setExhaustion(0);player.causeFoodExhaustion(1);
            helper.assertTrue(Math.abs(player.getFoodData().getExhaustionLevel()-1)<.0001,
                    "An unenabled development feature leaves the real vanilla exhaustion request unchanged");
        }finally{saved.settings(previous);}
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void disabledHungerMakesRealMealsOptionalAndRationsHalveActivityCost(GameTestHelper helper){
        var saved=FoodRuntime.data(helper.getLevel().getServer());var previous=saved.settings();
        try(var fixture=TestHunters.unawakened(helper)){
            var player=fixture.player;saved.settings(new FoodSettings(true,FoodSettings.Hunger.DISABLED));
            player.getFoodData().setFoodLevel(2);player.getFoodData().setSaturation(0);player.getFoodData().setExhaustion(3);
            FoodRuntime.hunger(new PlayerTickEvent.Pre(player));
            helper.assertTrue(player.getFoodData().getFoodLevel()==20&&player.getFoodData().getExhaustionLevel()==0,
                    "The enabled Disabled policy protects a real survival player's hunger without requiring a meal");
            saved.settings(new FoodSettings(true,FoodSettings.Hunger.NORMAL));
            new ItemStack(FoodItems.MEALS.get("dungeon_ration").get()).finishUsingItem(player.level(),player);
            player.getFoodData().setExhaustion(0);player.causeFoodExhaustion(1);
            helper.assertTrue(FoodMeals.active(player,"ration")&&Math.abs(player.getFoodData().getExhaustionLevel()-.5)<.0001,
                    "A genuinely consumed ration applies its temporary cost reduction to native exhaustion");
        }finally{saved.settings(previous);}
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void everyHunterMealConsumesOneRealStackWithCorrectNativeNutrition(GameTestHelper helper){
        var saved=FoodRuntime.data(helper.getLevel().getServer());var previous=saved.settings();
        Map<String,Integer> nutrition=Map.of("hunter_breakfast",8,"high_protein_meal",10,"mana_infused_meal",8,
                "dungeon_ration",6,"monster_steak",10,"pre_raid_feast",16);
        try(var fixture=TestHunters.unawakened(helper)){
            saved.settings(new FoodSettings(true,FoodSettings.Hunger.NORMAL));
            for(var meal:nutrition.entrySet()){
                fixture.player.getFoodData().setFoodLevel(0);fixture.player.getFoodData().setSaturation(0);
                ItemStack original=new ItemStack(FoodItems.MEALS.get(meal.getKey()).get(),2);
                ItemStack remainder=original.finishUsingItem(fixture.player.level(),fixture.player);
                helper.assertTrue(remainder.getCount()==1&&fixture.player.getFoodData().getFoodLevel()==meal.getValue(),
                        meal.getKey()+" consumes exactly one native item and grants its declared nutrition");
            }
            helper.assertTrue(FoodMeals.active(fixture.player,"stamina")&&FoodMeals.active(fixture.player,"recovery")
                    &&FoodMeals.active(fixture.player,"mana")&&FoodMeals.active(fixture.player,"ration")&&FoodMeals.active(fixture.player,"regeneration"),
                    "Actual meal use attaches the requested temporary Hunter benefit categories");
        }finally{saved.settings(previous);}
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void hunterMealBenefitsCannotStackBeyondNativeResourceCaps(GameTestHelper helper){
        var saved=FoodRuntime.data(helper.getLevel().getServer());var previous=saved.settings();
        try(var fixture=TestHunters.awakened(helper)){
            saved.settings(new FoodSettings(true,FoodSettings.Hunger.NORMAL));var player=fixture.player;
            double maximum=HunterMana.maximum(player);helper.assertTrue(Double.isFinite(maximum)&&maximum>0,"Native Hunter maximum mana exists");
            fixture.state().MP=Math.max(0,maximum-.25);fixture.state().Fatigue=.25;
            player.setHealth(Math.max(1,player.getMaxHealth()-.1f));player.tickCount=20;
            for(int i=0;i<40;i++){
                FoodMeals.eaten(player,"mana_infused_meal");FoodMeals.eaten(player,"high_protein_meal");FoodMeals.eaten(player,"monster_steak");
            }
            FoodMeals.tick(player);
            helper.assertTrue(HunterMana.current(player)==maximum&&fixture.state().Fatigue==0
                    &&player.getHealth()==player.getMaxHealth(),
                    "A real timed benefit step restores existing native mana, fatigue and health up to their own caps");
            helper.assertTrue(HunterMana.current(player)<=maximum&&fixture.state().Fatigue>=0&&player.getHealth()<=player.getMaxHealth(),
                    "Repeated meals cannot overfill real SLR mana, drive native fatigue negative, or exceed maximum health");
            var benefits=player.getPersistentData().getCompound("huntersgates_food_benefits");long now=player.level().getGameTime();
            helper.assertTrue(benefits.getLong("mana")<=now+6000&&benefits.getLong("recovery")<=now+6000,
                    "Repeated eating refreshes bounded expiry rather than stacking unlimited duration");
            benefits.putLong("mana",now+100_000);player.getPersistentData().put("huntersgates_food_benefits",benefits);
            helper.assertTrue(!FoodMeals.active(player,"mana"),"A malformed far-future expiry cannot create a permanent benefit");
            FoodMeals.eaten(player,"mana_infused_meal");helper.assertTrue(FoodMeals.active(player,"mana"),"A real meal repairs expiry into the supported bounded window");
        }finally{saved.settings(previous);}
        helper.succeed();
    }
}
