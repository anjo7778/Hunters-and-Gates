package com.huntersandgates.test;

import com.huntersandgates.food.FoodItems;
import com.huntersandgates.food.FoodMeals;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.compat.NativeFoodCatalog;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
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

    /** The optional-dependency matrix also runs this with the pilot JVM flag
     * enabled: configuration cannot make an absent Society class resolvable. */
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void foodControllerCanTickAndStopWithoutSociety(GameTestHelper helper){
        if(net.neoforged.fml.ModList.get().isLoaded("hunter_society")){
            helper.succeed();return;
        }
        helper.succeedWhen(()->{
            var server=helper.getLevel().getServer();long now=server.overworld().getGameTime();
            helper.assertTrue(now%20==0,"Wait for an actual controller work tick without changing the world clock");
            var snapshots=new java.util.ArrayList<Runnable>();
            try{
                // The entire callback is synchronous on the server thread.
                // Restore controller caches even when a linkage error fails
                // tick or stop; no world owner file is written by this case.
                for(String fieldName:java.util.List.of("ACTIVE","ACTOR_CURSOR","COURIER_CURSOR","CROPS","LEASES")){
                    var field=FoodRuntime.class.getDeclaredField(fieldName);field.setAccessible(true);
                    @SuppressWarnings("unchecked") var map=(Map<Object,Object>)field.get(null);
                    if(fieldName.equals("LEASES")){
                        var before=new java.util.HashMap<>(map);
                        snapshots.add(()->{map.clear();map.putAll(before);});
                    }else{
                        boolean present=map.containsKey(server);Object before=map.get(server);
                        snapshots.add(()->{if(present)map.put(server,before);else map.remove(server);});
                    }
                    if(fieldName.equals("ACTIVE")){
                        var fixture=new FoodSavedData();fixture.settings(new FoodSettings(true,FoodSettings.Hunger.NORMAL));
                        map.put(server,fixture);
                    }
                }
                var fixture=FoodRuntime.data(server);
                FoodRuntime.tick(new net.neoforged.neoforge.event.tick.ServerTickEvent.Post(()->true,server));
                helper.assertTrue(FoodRuntime.data(server)==fixture&&fixture.economy().now()==now,
                        "The real food controller must complete its work tick with Society absent");
                FoodRuntime.stop(new net.neoforged.neoforge.event.server.ServerStoppedEvent(server));
                helper.assertTrue(!FoodRuntime.enabled(server),
                        "The real stop handler must release the food controller without resolving Society");
            }catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
            finally{for(int i=snapshots.size()-1;i>=0;i--)snapshots.get(i).run();}
        });
    }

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

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void primaryFoodShipmentEvidenceFollowsSavedNotLiveState(GameTestHelper helper)throws Exception{
        var directory=java.nio.file.Files.createTempDirectory("hg-food-city-checkpoint-");
        try{
            var registries=helper.getLevel().registryAccess();
            var saved=new FoodSavedData();var economy=saved.economy();
            saved.settings(new FoodSettings(true,FoodSettings.Hunger.NORMAL));
            economy.addBusiness("warehouse",FoodEconomy.BusinessKind.WAREHOUSE,"Warehouse",POS,100,128,0);
            UUID driver=UUID.randomUUID();
            economy.addCitizen(driver,"Driver",FoodEconomy.CitizenKind.CIVILIAN,POS,30);
            economy.assignWorker(driver,"warehouse",FoodEconomy.WorkerRole.DRIVER,0,0);
            economy.importStock("warehouse","minecraft:bread",10);
            economy.tick(0,128,FoodEconomy.UNLOADED);
            var storage=new net.minecraft.world.level.storage.DimensionDataStorage(directory.toFile(),
                    net.minecraft.util.datafix.DataFixers.getDataFixer(),registries);
            storage.set(FoodSavedData.NAME,saved);
            var destination=new FoodEconomy.Position(POS.dimension(),10,64,0);
            long price=5L*economy.food("minecraft:bread").wholesalePrice();
            var expected=new FoodEconomy.CitySupplyManifest(1,"warehouse","f/0/0/shop/0","minecraft:bread",5,price,destination);
            var unavailable=com.huntersandgates.food.economy.CitySupplyRecovery.Source.UNAVAILABLE;
            var notReserved=com.huntersandgates.food.economy.CitySupplyRecovery.Source.NOT_RESERVED;
            var reserved=com.huntersandgates.food.economy.CitySupplyRecovery.Source.RESERVED;
            var ready=com.huntersandgates.food.economy.CitySupplyRecovery.Source.READY;
            var retired=com.huntersandgates.food.economy.CitySupplyRecovery.Source.RETIRED;
            helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,expected)==unavailable,
                    "No primary checkpoint can authorize a delivery");
            saved.setDirty();storage.save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,expected)==notReserved,
                    "The real original primary contains no reservation");
            var manifest=economy.requestCitySupply("warehouse",expected.destination(),destination,"minecraft:bread",5,price);
            helper.assertTrue(expected.equals(manifest)&&economy.citySupplyEvidence(manifest)==reserved
                            &&FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==notReserved,
                    "An in-memory reservation is not evidence of a native saved reservation");
            saved.setDirty();storage.save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==reserved,
                    "Actual native storage publishes the exact reserved cargo");
            var gate=new FoodEconomy.WorkGate(){
                public boolean workAllowed(FoodEconomy.BusinessView b){return true;}
                public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView s){return true;}
                public boolean deliveryArrived(FoodEconomy.ShipmentView s){return false;}
                public boolean customerPresent(UUID who,String b){return false;}
                public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
                public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
            };
            economy.tick(1,128,gate);
            economy.tick(economy.shipments().getFirst().dueAt(),128,gate);
            helper.assertTrue(economy.citySupplyEvidence(manifest)==ready
                            &&FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==reserved,
                    "A declared arrival changes the live ledger, not the previously saved primary");
            saved.setDirty();storage.save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==ready,
                    "Only the new native save establishes ready source evidence");
            // Declared receiver acknowledgement tests the source checkpoint;
            // this fixture does not claim actual Citylife or physical arrival.
            helper.assertTrue(economy.acknowledgeDurableCitySupply(manifest)&&economy.citySupplyEvidence(manifest)==retired
                            &&FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==ready,
                    "The old ready primary cannot prove the unsaved supplier payment");
            saved.setDirty();storage.save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==retired,
                    "The newly saved supplier credit and exact paid acknowledgement agree");
            var primary=directory.resolve(FoodSavedData.NAME+".dat");
            var recovery=directory.resolve(FoodSavedData.NAME+".dat_old");
            java.nio.file.Files.move(primary,recovery,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            var original=java.nio.file.Files.readAllBytes(recovery);
            helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==unavailable,
                    "Recovery-only data never supplies primary payment evidence");
            byte[] corrupt={0x13,0x37,0x42};java.nio.file.Files.write(primary,corrupt);
            helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==unavailable
                            &&java.util.Arrays.equals(original,java.nio.file.Files.readAllBytes(recovery))
                            &&java.util.Arrays.equals(corrupt,java.nio.file.Files.readAllBytes(primary)),
                    "Corrupt primary and retained backup remain untouched");
        }finally{
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            try(var files=java.nio.file.Files.walk(directory)){
                for(var path:files.sorted(java.util.Comparator.reverseOrder()).toList())java.nio.file.Files.deleteIfExists(path);
            }
        }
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
        var json=saved.economy().toJson();
        json.getAsJsonObject("citizens").getAsJsonObject(who.toString()).addProperty("balance",-100);
        original.putByteArray("economy",json.toString().getBytes(StandardCharsets.UTF_8));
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
        helper.assertTrue(loaded.healthy(),"A valid native food ledger must remain readable");
        var beforeMetadata=original.copy();beforeMetadata.remove("economy");
        var afterMetadata=loaded.save(new CompoundTag(),helper.getLevel().registryAccess());afterMetadata.remove("economy");
        // JSON object key order is not ownership: immutable ingredient maps can
        // enumerate equivalent keys differently after record reconstruction.
        helper.assertTrue(beforeMetadata.equals(afterMetadata)&&economy.toJson().equals(loaded.economy().toJson()),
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

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void fullFoodDistrictSurvivesActualCompressedNbtBeyondTheStringLimit(GameTestHelper helper)throws Exception{
        var saved=new FoodSavedData();saved.settings(new FoodSettings(true,FoodSettings.Hunger.RELAXED));
        var economy=saved.economy();NativeFoodCatalog.apply(helper.getLevel(),economy);economy.bootstrap("binary_save",POS);
        for(int i=0;i<1024;i++)economy.addCitizen(new UUID(419,i+1),"Recorded customer · 客人 "+i,
                FoodEconomy.CitizenKind.PLAYER,POS,25);
        var expected=economy.toJson();
        helper.assertTrue(expected.toString().getBytes(StandardCharsets.UTF_8).length>426_447,
                "The native catalog/district fixture must exceed the observed 426,447-byte failed save");
        var original=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
        var encoded=new ByteArrayOutputStream();NbtIo.writeCompressed(original,encoded);
        var decoded=NbtIo.readCompressed(new ByteArrayInputStream(encoded.toByteArray()),NbtAccounter.unlimitedHeap());
        var loaded=FoodSavedData.load(decoded,helper.getLevel().registryAccess());
        helper.assertTrue(loaded.healthy()&&loaded.settings().enabled()&&loaded.settings().hunger()==FoodSettings.Hunger.RELAXED,
                "A real binary native save retains enabled food and hunger settings without truncating its world ledger");
        helper.assertTrue(expected.equals(loaded.economy().toJson())&&economy.totalMoney()==loaded.economy().totalMoney(),
                "Every native stock, wallet, commissioning marker and Unicode owner name survives compressed disk encoding");
        helper.assertTrue(!loaded.economy().bootstrap("binary_save",POS),"Reload cannot issue a second district founding grant");
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void corruptBinaryFoodLedgerKeepsEveryOriginalByteForRecovery(GameTestHelper helper)throws Exception{
        var registries=helper.getLevel().registryAccess();var saved=new FoodSavedData();
        byte[][] invalid={new byte[0],new byte[]{(byte)0xc3,0x28},new byte[]{(byte)0xc0,(byte)0xaf},
                "{\"schema\":".getBytes(StandardCharsets.UTF_8),new byte[4_000_001]};
        for(byte[] bytes:invalid){
            var original=saved.save(new CompoundTag(),registries);original.putByteArray("economy",bytes);
            var encoded=new ByteArrayOutputStream();NbtIo.writeCompressed(original,encoded);
            var decoded=NbtIo.readCompressed(new ByteArrayInputStream(encoded.toByteArray()),NbtAccounter.unlimitedHeap());
            var loaded=FoodSavedData.load(decoded,registries);
            helper.assertTrue(!loaded.healthy()&&decoded.equals(loaded.save(new CompoundTag(),registries)),
                    "Invalid, truncated or oversized binary ledgers quarantine without replacing their original custody");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void shortLegacyFoodStringsMigrateWithoutAcceptingOversizedModifiedUtf(GameTestHelper helper)throws Exception{
        var registries=helper.getLevel().registryAccess();var saved=new FoodSavedData();
        saved.economy().addCitizen(new UUID(419,9999),"Legacy customer 客人",FoodEconomy.CitizenKind.PLAYER,POS,75);
        var legacy=saved.save(new CompoundTag(),registries);legacy.putString("economy",saved.economy().toJson().toString());
        var encoded=new ByteArrayOutputStream();NbtIo.writeCompressed(legacy,encoded);
        var decoded=NbtIo.readCompressed(new ByteArrayInputStream(encoded.toByteArray()),NbtAccounter.unlimitedHeap());
        var loaded=FoodSavedData.load(decoded,registries);
        helper.assertTrue(loaded.healthy()&&loaded.economy().toJson().equals(saved.economy().toJson()),
                "A previously valid short schema-1 StringTag retains its accounts and Unicode names");
        helper.assertTrue(loaded.save(new CompoundTag(),registries).contains("economy",Tag.TAG_BYTE_ARRAY),
                "The next normal save upgrades only the encoding to bounded UTF-8 bytes");
        saved.economy().registerFood(new FoodCatalog.Food("legacy:unicode_name","客".repeat(22_000),0,1,false,false));
        String tooLarge=saved.economy().toJson().toString();
        helper.assertTrue(tooLarge.length()<65_535&&tooLarge.getBytes(StandardCharsets.UTF_8).length>65_535,
                "The legacy regression distinguishes byte length from character count");
        legacy.putString("economy",tooLarge);var quarantined=FoodSavedData.load(legacy,registries);
        helper.assertTrue(!quarantined.healthy()&&legacy.equals(quarantined.save(new CompoundTag(),registries)),
                "Oversized legacy strings are never silently decoded, truncated or reset");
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
