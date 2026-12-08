package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.NativeCitySupplySettlement;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the real transformed native save, including its existing wallet owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyServicesGameTests {
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void nativeWalletAndLargeSocialCheckpointSaveTogether(GameTestHelper helper) throws Exception {
        var nativeData = new HunterSocietySavedData();
        var owner = (SocietyServicesCarrier) (Object) nativeData;
        var services = new SocietyServicesState(); owner.hg$setServices(services);
        UUID id = new UUID(356, 1);
        var hunter = new SocietyHunterProfile(id, null, "Save identity", "C", "Tank");
        hunter.marketGold = 98765; nativeData.putHunterProfile(hunter);
        for (int i = 0; i < 320; i++) services.life().enroll(new UUID(356, i + 1), LifeState.Career.HUNTER,
                LifeState.Specialty.PROTECTION, "Protect nearby people", false, 30, false, 5, 0, 0);
        services.life().settings(false, true); services.advancePolicyRevision();
        var tag = nativeData.save(new CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(tag.getCompound(SocietyServicesStorage.TAG_KEY).getByteArray("life").length > 65_535,
                "A social population larger than NBT UTF limits uses the native owner's byte-array checkpoint");
        var buffer = new ByteArrayOutputStream(); NbtIo.writeCompressed(tag, buffer);
        var decoded = NbtIo.readCompressed(new ByteArrayInputStream(buffer.toByteArray()), NbtAccounter.unlimitedHeap());
        var loaded = load(decoded, helper.getLevel().registryAccess());
        var restored = ((SocietyServicesCarrier) (Object) loaded).hg$getServices();
        helper.assertTrue(restored != null && loaded.getHunterProfile(id).marketGold == 98765
                        && restored.life().people().size() == 320 && !restored.life().autonomousCareers()
                        && restored.policyRevision() == 1 && restored.life().toJson().equals(services.life().toJson()),
                "Real native serialization retains wallets, identities and social settings in the same checkpoint");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void primaryCityCheckpointReadsOnlyCompleteSavedSocietyEnvelope(GameTestHelper helper)throws Exception{
        var directory=java.nio.file.Files.createTempDirectory("hg-city-society-checkpoint-");
        try{
            var registries=helper.getLevel().registryAccess();var nativeData=new HunterSocietySavedData();
            var owner=(SocietyServicesCarrier)(Object)nativeData;var state=new SocietyServicesState();
            owner.hg$setServices(state);
            var city=state.cityLife();city.bind("a".repeat(64));
            city.registerFacility("f/0/0/shop/0","SHOP",0,0,"Original store");
            var storage=new net.minecraft.world.level.storage.DimensionDataStorage(directory.toFile(),
                    net.minecraft.util.datafix.DataFixers.getDataFixer(),registries);
            storage.set("isolated_society_fixture",nativeData);
            var primary=directory.resolve("isolated_society_fixture.dat");
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).isEmpty(),
                    "No native primary is not an empty city checkpoint");
            nativeData.setDirty();storage.save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            String original=com.huntersandgates.citylife.CityLifeCodec.encode(city);
            var loaded=SocietyServicesStorage.readPrimaryCity(primary).orElseThrow();
            helper.assertTrue(loaded!=city&&original.equals(com.huntersandgates.citylife.CityLifeCodec.encode(loaded)),
                    "Exact city evidence is decoded independently from the original native owner");
            city.registerFacility("f/0/0/restaurant/0","RESTAURANT",0,0,"Unsaved restaurant");
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).orElseThrow().business("f/0/0/restaurant/0")==null,
                    "Unsaved live business data cannot alter the primary observation");
            nativeData.setDirty();storage.save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).orElseThrow().business("f/0/0/restaurant/0")!=null,
                    "The subsequent native save establishes the new business");
            var root=NbtIo.readCompressed(primary,NbtAccounter.create(64L*1024*1024));
            var corrupt=root.copy();
            corrupt.getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY).putByteArray("life",new byte[]{(byte)0xff});
            NbtIo.writeCompressed(corrupt,primary);
            byte[] bad=java.nio.file.Files.readAllBytes(primary);
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).isEmpty()
                            &&java.util.Arrays.equals(bad,java.nio.file.Files.readAllBytes(primary)),
                    "A malformed sibling domain blocks otherwise intact city evidence without replacing bytes");
            var legacy=root.copy();var envelope=legacy.getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
            envelope.putInt("schema",1);envelope.remove("citylife");envelope.remove("transport");
            NbtIo.writeCompressed(legacy,primary);
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).isEmpty(),
                    "A legacy Society envelope with no actual city domain is unavailable, never an empty city");
            NbtIo.writeCompressed(root,primary);
            var recovery=directory.resolve("isolated_society_fixture.dat_old");
            java.nio.file.Files.move(primary,recovery,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).isEmpty()
                            &&SocietyServicesStorage.readPrimaryCity(recovery).isEmpty()
                            &&java.nio.file.Files.isRegularFile(recovery),
                    "The primary reader never substitutes the retained recovery copy");
        }finally{
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            try(var files=java.nio.file.Files.walk(directory)){
                for(var path:files.sorted(java.util.Comparator.reverseOrder()).toList())java.nio.file.Files.deleteIfExists(path);
            }
        }
        helper.succeed();
    }

    /** Original native save owners, with independently reopened caches.
     * Declared arrival and finite authority; no live-world activation or
     * physical routing evidence is claimed by this component test. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void cityFoodSettlementUsesOrderedNativeOwnerCheckpoints(GameTestHelper helper)throws Exception{
        var directory=java.nio.file.Files.createTempDirectory("hg-city-food-settlement-");
        try{
            var level=helper.getLevel();var registries=level.registryAccess();
            var foodOwner=new com.huntersandgates.food.FoodSavedData();
            foodOwner.settings(new com.huntersandgates.food.FoodSettings(true,com.huntersandgates.food.FoodSettings.Hunger.NORMAL));
            var food=foodOwner.economy();
            var pos=new com.huntersandgates.food.economy.FoodEconomy.Position("minecraft:overworld",0,64,0);
            String store="f/0/0/shop/0",item="minecraft:bread";
            food.addBusiness("warehouse",com.huntersandgates.food.economy.FoodEconomy.BusinessKind.WAREHOUSE,"Warehouse",pos,100,128,0);
            UUID driver=UUID.randomUUID();
            food.addCitizen(driver,"Driver",com.huntersandgates.food.economy.FoodEconomy.CitizenKind.CIVILIAN,pos,30);
            food.assignWorker(driver,"warehouse",com.huntersandgates.food.economy.FoodEconomy.WorkerRole.DRIVER,0,0);
            food.importStock("warehouse",item,10);
            food.tick(0,128,com.huntersandgates.food.economy.FoodEconomy.UNLOADED);
            var nativeOwner=new HunterSocietySavedData();var carrier=(SocietyServicesCarrier)(Object)nativeOwner;
            var state=new SocietyServicesState();carrier.hg$setServices(state);
            var city=state.cityLife();city.bind("a".repeat(64));city.registerFacility(store,"SHOP",0,0,"Market");
            helper.assertTrue(city.bindFiniteFoodSupplier(store,"warehouse"),"Declared finite enrollment belongs to the actual city owner");
            var storage=new net.minecraft.world.level.storage.DimensionDataStorage(directory.toFile(),
                    net.minecraft.util.datafix.DataFixers.getDataFixer(),registries);
            storage.set(com.huntersandgates.food.FoodSavedData.NAME,foodOwner);
            storage.set("isolated_society_fixture",nativeOwner);
            foodOwner.setDirty();nativeOwner.setDirty();storage.save();
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            var manifest=food.requestCitySupply("warehouse",store,
                    new com.huntersandgates.food.economy.FoodEconomy.Position(pos.dimension(),10,64,0),item,5,100);
            helper.assertTrue(manifest!=null,"Actual warehouse cargo is reserved");
            var gate=new com.huntersandgates.food.economy.FoodEconomy.WorkGate(){
                public boolean workAllowed(com.huntersandgates.food.economy.FoodEconomy.BusinessView b){return true;}
                public boolean requiresPhysicalDelivery(com.huntersandgates.food.economy.FoodEconomy.ShipmentView s){return true;}
                public boolean deliveryArrived(com.huntersandgates.food.economy.FoodEconomy.ShipmentView s){return false;}
                public boolean customerPresent(UUID who,String b){return false;}
                public boolean cityPickupAllowed(com.huntersandgates.food.economy.FoodEconomy.CitySupplyManifest m,com.huntersandgates.food.economy.FoodEconomy.ShipmentView s){return manifest.equals(m);}
                public boolean cityDeliveryArrived(com.huntersandgates.food.economy.FoodEconomy.CitySupplyManifest m,com.huntersandgates.food.economy.FoodEconomy.ShipmentView s){return manifest.equals(m);}
            };
            food.tick(1,128,gate);food.tick(food.shipments().getFirst().dueAt(),128,gate);
            long price=manifest.payment(),money=city.totalGold()+food.totalMoney();
            long supplier=food.business("warehouse").balance(),cash=city.business(store).cash(),goods=food.totalCommodity(item);
            var bread=com.huntersandgates.citylife.CityLifeState.Good.BREAD;
            int stock=city.business(store).stock().get(bread);
            var finite=com.huntersandgates.citylife.CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY;
            var sourcePath=directory.resolve(com.huntersandgates.food.FoodSavedData.NAME+".dat");
            var cityPath=directory.resolve("isolated_society_fixture.dat");
            var receipt=com.huntersandgates.food.economy.CitySupplyCoordinator.receipt(manifest);
            var unavailable=com.huntersandgates.food.economy.CitySupplyRecovery.Decision.BLOCKED;
            var ready=com.huntersandgates.food.economy.CitySupplyRecovery.Source.READY;
            var retired=com.huntersandgates.food.economy.CitySupplyRecovery.Source.RETIRED;
            var first=com.huntersandgates.food.NativeCitySupplySettlement.advance(level,storage,foodOwner,nativeOwner,manifest,finite,true);
            helper.assertTrue(first.decision()==com.huntersandgates.food.economy.CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_READY_SAVE
                    &&first.checkpointVerified()&&!first.cityChanged()&&!first.foodChanged()
                    &&com.huntersandgates.food.FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==ready
                    &&city.business(store).lastFoodIntake()==null,
                    "The ready source is written and verified before the receiver changes");
            byte[] originalCity=java.nio.file.Files.readAllBytes(cityPath);
            var backup=directory.resolve("isolated_society_fixture.dat_old");
            java.nio.file.Files.move(cityPath,backup,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            var blocked=com.huntersandgates.food.NativeCitySupplySettlement.advance(level,storage,foodOwner,nativeOwner,manifest,finite,true);
            helper.assertTrue(blocked.decision()==unavailable&&!blocked.checkpointVerified()
                    &&city.business(store).stock().get(bread)==stock&&city.business(store).cash()==cash
                    &&food.business("warehouse").balance()==supplier&&!java.nio.file.Files.exists(cityPath)
                    &&java.util.Arrays.equals(originalCity,java.nio.file.Files.readAllBytes(backup)),
                    "Recovery-only receiver blocks both ledgers and preserves its bytes");
            java.nio.file.Files.move(backup,cityPath);
            var second=com.huntersandgates.food.NativeCitySupplySettlement.advance(level,storage,foodOwner,nativeOwner,manifest,finite,true);
            helper.assertTrue(second.decision()==com.huntersandgates.food.economy.CitySupplyRecovery.Decision.APPLY_RECEIVER
                    &&second.checkpointVerified()&&second.cityChanged()&&!second.foodChanged()
                    &&city.business(store).stock().get(bread)==stock+5&&city.business(store).cash()==cash-price
                    &&receipt.equals(SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow().business(store).lastFoodIntake())
                    &&com.huntersandgates.food.FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==ready,
                    "The native city receipt and debit are saved without premature supplier payment");
            // Independent cache reopening, not just an in-memory codec copy.
            var reopenedStorage=new net.minecraft.world.level.storage.DimensionDataStorage(directory.toFile(),
                    net.minecraft.util.datafix.DataFixers.getDataFixer(),registries);
            var reopenedFood=com.huntersandgates.food.FoodSavedData.readExisting(reopenedStorage,directory);
            var factory=new net.minecraft.world.level.saveddata.SavedData.Factory<HunterSocietySavedData>(HunterSocietySavedData::new,
                    (tag,lookup)->{
                        try{return load(tag,lookup);}catch(Exception failure){throw new IllegalStateException(failure);}
                    },null);
            var reopenedOwner=reopenedStorage.get(factory,"isolated_society_fixture");
            helper.assertTrue(reopenedOwner!=null&&reopenedFood!=null&&reopenedFood.healthy(),"Both original primaries reopen independently");
            var reopenedCity=((SocietyServicesCarrier)(Object)reopenedOwner).hg$getServices().cityLife();
            var third=com.huntersandgates.food.NativeCitySupplySettlement.advance(level,reopenedStorage,reopenedFood,reopenedOwner,manifest,finite,true);
            helper.assertTrue(third.decision()==com.huntersandgates.food.economy.CitySupplyRecovery.Decision.ACKNOWLEDGE_SOURCE
                    &&third.checkpointVerified()&&!third.cityChanged()&&third.foodChanged()
                    &&reopenedFood.economy().business("warehouse").balance()==supplier+price
                    &&reopenedFood.economy().totalCommodity(item)==goods-5
                    &&reopenedCity.totalGold()+reopenedFood.economy().totalMoney()==money
                    &&com.huntersandgates.food.FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==retired,
                    "One exact supplier credit retires the original cargo after saved receiver acknowledgement");
            byte[] paidSource=java.nio.file.Files.readAllBytes(sourcePath),paidCity=java.nio.file.Files.readAllBytes(cityPath);
            var fourth=com.huntersandgates.food.NativeCitySupplySettlement.advance(level,reopenedStorage,reopenedFood,reopenedOwner,manifest,finite,true);
            helper.assertTrue(fourth.decision()==com.huntersandgates.food.economy.CitySupplyRecovery.Decision.COMPLETE
                    &&fourth.checkpointVerified()&&!fourth.cityChanged()&&!fourth.foodChanged()
                    &&reopenedFood.economy().completedDeliveries()==1
                    &&java.util.Arrays.equals(paidSource,java.nio.file.Files.readAllBytes(sourcePath))
                    &&java.util.Arrays.equals(paidCity,java.nio.file.Files.readAllBytes(cityPath)),
                    "A repeated complete settlement changes neither native owner file");
        }finally{
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            try(var files=java.nio.file.Files.walk(directory)){
                for(var path:files.sorted(java.util.Comparator.reverseOrder()).toList())java.nio.file.Files.deleteIfExists(path);
            }
        }
        helper.succeed();
    }

    /** Exercises the scheduler's shared per-destination visit with original
     * native owners in isolated storage. Arrival and mapping are declared;
     * this is neither a physical route nor a separate-process crash test.
     * Direct domain acknowledgement establishes the unsaved source window;
     * no injected filesystem-save failure is claimed. */
    @GameTest(template = "empty", timeoutTicks = 240)
    public static void cityFoodPersistenceVisitsDoNotRequireFreshDeliveryEligibility(GameTestHelper helper)throws Exception{
        for(boolean closed:new boolean[]{false,true}){
            var directory=java.nio.file.Files.createTempDirectory("hg-city-food-persistence-");
            try{
                var level=helper.getLevel();var registries=level.registryAccess();
                String supplier="warehouse",store="f/0/0/shop/0";
                var pos=new FoodEconomy.Position("minecraft:overworld",0,64,0);
                var door=new FoodEconomy.Position(pos.dimension(),10,64,0);
                var foodOwner=new FoodSavedData();foodOwner.settings(new FoodSettings(true,FoodSettings.Hunger.NORMAL));
                var food=foodOwner.economy();UUID driver=UUID.randomUUID();
                food.addBusiness(supplier,FoodEconomy.BusinessKind.WAREHOUSE,"Warehouse",pos,1000,128,0);
                food.addCitizen(driver,"Driver",FoodEconomy.CitizenKind.CIVILIAN,pos,30);
                food.assignWorker(driver,supplier,FoodEconomy.WorkerRole.DRIVER,0,0);
                var goods=java.util.List.of(CityLifeState.Good.BREAD,CityLifeState.Good.APPLE,
                        CityLifeState.Good.BAKED_POTATO,CityLifeState.Good.COOKED_BEEF);
                for(var good:goods)food.importStock(supplier,good.item(),8);
                food.tick(0,128,FoodEconomy.UNLOADED);
                var nativeOwner=new HunterSocietySavedData();var state=new SocietyServicesState();
                ((SocietyServicesCarrier)(Object)nativeOwner).hg$setServices(state);
                var city=state.cityLife();city.bind("a".repeat(64));city.registerFacility(store,"SHOP",0,0,"Market");
                // Establish the fixture's existing 24-unit stock before finite
                // enrollment; four real eight-unit deliveries will fill it.
                helper.assertTrue(city.restock(store,0)&&city.bindFiniteFoodSupplier(store,supplier),
                        "Existing stock is established before the fixture's finite enrollment");
                var storage=new net.minecraft.world.level.storage.DimensionDataStorage(directory.toFile(),
                        net.minecraft.util.datafix.DataFixers.getDataFixer(),registries);
                storage.set(FoodSavedData.NAME,foodOwner);storage.set("isolated_society_fixture",nativeOwner);
                foodOwner.setDirty();nativeOwner.setDirty();storage.save();
                net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
                var sourcePath=directory.resolve(FoodSavedData.NAME+".dat");
                var cityPath=directory.resolve("isolated_society_fixture.dat");
                long money=food.totalMoney()+city.totalGold();
                FoodEconomy.CitySupplyManifest last=null;
                for(int i=0;i<goods.size();i++){
                    var good=goods.get(i);
                    var manifest=food.requestCitySupply(supplier,store,door,good.item(),8,1000);
                    helper.assertTrue(manifest!=null,"Each delivery reserves only original finite warehouse goods");
                    if(i==0){
                        food.setBusinessOpen(supplier,false);
                        NativeCitySupplySettlement.visitMapped(level,storage,foodOwner,nativeOwner,store,supplier,door,false,
                                id->{throw new AssertionError("A closed route must not inspect fresh driver eligibility");});
                        helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==CitySupplyRecovery.Source.RESERVED
                                        &&manifest.equals(food.pendingCitySupply(store))&&city.business(store).lastFoodIntake()==null,
                                "An existing pickup reservation saves while operation is closed, without settling the receiver");
                        food.setBusinessOpen(supplier,true);
                    }
                    var gate=new FoodEconomy.WorkGate(){
                        public boolean workAllowed(FoodEconomy.BusinessView b){return true;}
                        public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView s){return true;}
                        public boolean deliveryArrived(FoodEconomy.ShipmentView s){return false;}
                        public boolean customerPresent(UUID who,String b){return false;}
                        public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
                        public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
                    };
                    food.tick(food.now()+1,128,gate);food.tick(food.shipments().getFirst().dueAt(),128,gate);
                    NativeCitySupplySettlement.visitMapped(level,storage,foodOwner,nativeOwner,store,supplier,door,true,id->false);
                    helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==CitySupplyRecovery.Source.READY,
                            "Declared arrival must be persisted before receiver application");
                    byte[] beforeReceiver=java.nio.file.Files.readAllBytes(cityPath);
                    NativeCitySupplySettlement.visitMapped(level,storage,foodOwner,nativeOwner,store,supplier,door,false,id->true);
                    helper.assertTrue(java.util.Arrays.equals(beforeReceiver,java.nio.file.Files.readAllBytes(cityPath))
                                    &&!CitySupplyCoordinator.receipt(manifest).equals(city.business(store).lastFoodIntake()),
                            "A closed route still cannot apply an unaccepted receiver receipt");
                    NativeCitySupplySettlement.visitMapped(level,storage,foodOwner,nativeOwner,store,supplier,door,true,id->false);
                    helper.assertTrue(CitySupplyCoordinator.receipt(manifest).equals(
                                    SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow().business(store).lastFoodIntake()),
                            "Actual native receiver checkpoint precedes domain acknowledgement");
                    helper.assertTrue(food.acknowledgeDurableCitySupply(manifest),"Declare the exact unsaved source acknowledgement window");
                    foodOwner.setDirty();last=manifest;
                    if(i+1<goods.size()){
                        NativeCitySupplySettlement.visitMapped(level,storage,foodOwner,nativeOwner,store,supplier,door,true,driver::equals);
                        helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,manifest)==CitySupplyRecovery.Source.RETIRED
                                        &&food.pendingCitySupply(store)==null&&!city.foodSupplyDemand(store).isEmpty(),
                                "Repairing an acknowledgement cannot admit new cargo in the same visit, even with demand and a driver");
                    }
                }
                helper.assertTrue(last!=null&&city.foodSupplyDemand(store).isEmpty(),"The last real shipment fills every food deficit");
                food.setCitizenAvailability(driver,false);food.setBusinessOpen(supplier,!closed);foodOwner.setDirty();
                helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,last)==CitySupplyRecovery.Source.READY
                                &&food.citySupplyEvidence(last)==CitySupplyRecovery.Source.RETIRED,
                        "The original primary still has ready cargo while the live supplier is already paid");
                var expectedFood=food.toJson();byte[] expectedCity=java.nio.file.Files.readAllBytes(cityPath);
                long deliveries=food.completedDeliveries();
                var wrongDoor=new FoodEconomy.Position(door.dimension(),door.x()+1,door.y(),door.z());
                NativeCitySupplySettlement.visitMapped(level,storage,foodOwner,nativeOwner,store,supplier,wrongDoor,!closed,id->false);
                NativeCitySupplySettlement.visitMapped(level,storage,foodOwner,nativeOwner,store,"foreign-source",door,!closed,id->false);
                helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,last)==CitySupplyRecovery.Source.READY,
                        "A previous paid acknowledgement cannot be repaired through a different source or destination position");
                NativeCitySupplySettlement.visitMapped(level,storage,foodOwner,nativeOwner,store,supplier,door,!closed,
                        id->{throw new AssertionError("No fresh driver may be required for a full store's acknowledgement retry");});
                helper.assertTrue(FoodSavedData.primaryCitySupplyEvidence(directory,registries,last)==CitySupplyRecovery.Source.RETIRED
                                &&FoodSavedData.readPrimary(directory,registries).orElseThrow().economy().toJson().equals(expectedFood)
                                &&food.toJson().equals(expectedFood)&&food.pendingCitySupply(store)==null
                                &&food.completedDeliveries()==deliveries&&food.totalMoney()+city.totalGold()==money
                                &&java.util.Arrays.equals(expectedCity,java.nio.file.Files.readAllBytes(cityPath)),
                        "Full-store acknowledgement persists with no driver, including closure, without extra money, cargo or receiver writes");
                byte[] paidSource=java.nio.file.Files.readAllBytes(sourcePath);
                NativeCitySupplySettlement.visitMapped(level,storage,foodOwner,nativeOwner,store,supplier,door,!closed,id->false);
                helper.assertTrue(java.util.Arrays.equals(paidSource,java.nio.file.Files.readAllBytes(sourcePath))
                                &&java.util.Arrays.equals(expectedCity,java.nio.file.Files.readAllBytes(cityPath)),
                        "A repeated recovery visit does not rewrite either completed owner");
            }finally{
                net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
                try(var files=java.nio.file.Files.walk(directory)){
                    for(var path:files.sorted(java.util.Comparator.reverseOrder()).toList())java.nio.file.Files.deleteIfExists(path);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void futureAndCorruptServiceExtensionsSurviveNativeSave(GameTestHelper helper) throws Exception {
        var owner = (SocietyServicesCarrier) (Object) new HunterSocietySavedData();
        owner.hg$setServices(new SocietyServicesState());
        var tag = ((HunterSocietySavedData) (Object) owner).save(new CompoundTag(), helper.getLevel().registryAccess());
        CompoundTag future = tag.copy();
        future.getCompound(SocietyServicesStorage.TAG_KEY).putInt("schema", 72);
        future.getCompound(SocietyServicesStorage.TAG_KEY).putString("future_evidence", "must survive");
        assertPreserved(helper, future);
        CompoundTag malformed = tag.copy();
        malformed.getCompound(SocietyServicesStorage.TAG_KEY).putByteArray("life", new byte[]{(byte) 0xff});
        assertPreserved(helper, malformed);
        CompoundTag wrongType = tag.copy(); wrongType.put(SocietyServicesStorage.TAG_KEY, StringTag.valueOf("future format"));
        assertPreserved(helper, wrongType);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void legacyNativeSaveDoesNotInventServicesDuringRead(GameTestHelper helper) throws Exception {
        var legacy = new HunterSocietySavedData();
        var nativeTag = legacy.save(new CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(!nativeTag.contains(SocietyServicesStorage.TAG_KEY), "An untouched native save has no fabricated extension");
        var loaded = load(nativeTag, helper.getLevel().registryAccess());
        var carrier = (SocietyServicesCarrier) (Object) loaded;
        helper.assertTrue(carrier.hg$getServices() == null && carrier.hg$getQuarantinedServices() == null,
                "Legacy enrollment is deferred until the authoritative world actually runs services");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void combinedSocietyEnvelopeRetainsBothLegacyDomainsAndRejectsAmbiguity(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        var owner = (SocietyServicesCarrier)(Object)data;
        var state = new SocietyServicesState();
        owner.hg$setServices(state);
        UUID hunter = new UUID(317,710), guild = new UUID(317,711);
        state.autonomousSummits(true);
        state.autonomousTactics(true);
        var ledger=state.raidDebriefs();
        helper.assertTrue(ledger.record(hunter,guild,5,4,
                com.huntersandgates.society.raid.RaidDebriefLedger.Outcome.SUCCESS,
                new com.huntersandgates.society.raid.RaidDebriefLedger.Counters(3,2,1),
                new com.huntersandgates.society.raid.RaidDebriefLedger.Counters(4,3,1),
                com.huntersandgates.society.raid.RaidDebriefLedger.Condition.INJURED,60,2),
                "Explicit committed debrief fixture");
        var city=state.cityLife();
        city.bind("a".repeat(64));
        city.registerFacility("f/0/0/house/0","HOUSE",0,0,"1 Oak Way");
        city.registerFacility("f/0/0/hospital/0","HOSPITAL",0,0,"2 Oak Way");
        var transport=state.transport();
        var route=new com.huntersandgates.transport.service.TransportState.Route(
                "fixture/combined","f/0/0/house/0","f/0/0/hospital/0",
                com.huntersandgates.transport.service.TransportState.Mode.WALK,0,32,0,2,1,
                com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,
                "explicit_combined_save_fixture",java.util.List.of());
        transport.register(route);
        var registries=helper.getLevel().registryAccess();
        var saved=data.save(new CompoundTag(),registries);
        var envelope=saved.getCompound(SocietyServicesStorage.TAG_KEY);
        helper.assertTrue(envelope.getInt("schema")==SocietyServicesStorage.SCHEMA&&
                envelope.contains("raid_debriefs")&&envelope.contains("citylife")&&envelope.contains("transport"),
                "Unified envelope retains every native owner");
        var restored=((SocietyServicesCarrier)(Object)load(saved,registries)).hg$getServices();
        helper.assertTrue(restored!=null&&restored.autonomousSummits()&&restored.autonomousTactics()&&
                restored.policyRevision()==state.policyRevision()&&
                java.util.Arrays.equals(restored.raidDebriefs().encode(),ledger.encode())&&
                com.huntersandgates.citylife.CityLifeCodec.encode(restored.cityLife()).equals(
                        com.huntersandgates.citylife.CityLifeCodec.encode(city))&&
                com.huntersandgates.transport.service.TransportCodec.encode(restored.transport()).equals(
                        com.huntersandgates.transport.service.TransportCodec.encode(transport)),
                "Both native domains and their actual records survive one save/reload");

        var founding=saved.copy();var a=founding.getCompound(SocietyServicesStorage.TAG_KEY);
        a.putInt("schema",1);a.remove("citylife");a.remove("transport");
        var oldFounding=((SocietyServicesCarrier)(Object)load(founding,registries)).hg$getServices();
        helper.assertTrue(oldFounding!=null&&oldFounding.autonomousSummits()&&oldFounding.autonomousTactics()&&
                java.util.Arrays.equals(oldFounding.raidDebriefs().encode(),ledger.encode())&&
                oldFounding.cityLife().properties().isEmpty()&&oldFounding.transport().trips().isEmpty(),
                "Original founding envelope migrates known settings and debriefs without inventing city data");

        var cityOnly=saved.copy();var b=cityOnly.getCompound(SocietyServicesStorage.TAG_KEY);
        b.putInt("schema",2);b.remove("autonomous_summits");b.remove("autonomous_tactics");b.remove("raid_debriefs");
        var oldCity=((SocietyServicesCarrier)(Object)load(cityOnly,registries)).hg$getServices();
        helper.assertTrue(oldCity!=null&&!oldCity.autonomousSummits()&&!oldCity.autonomousTactics()&&
                oldCity.raidDebriefs().size()==0&&
                com.huntersandgates.citylife.CityLifeCodec.encode(oldCity.cityLife()).equals(
                        com.huntersandgates.citylife.CityLifeCodec.encode(city))&&
                com.huntersandgates.transport.service.TransportCodec.encode(oldCity.transport()).equals(
                        com.huntersandgates.transport.service.TransportCodec.encode(transport)),
                "City schema migrates exact city and transport state without inventing debriefs");

        var ambiguous=cityOnly.copy();ambiguous.getCompound(SocietyServicesStorage.TAG_KEY).putBoolean("autonomous_tactics",true);
        assertPreserved(helper,ambiguous);
        var malformed=saved.copy();malformed.getCompound(SocietyServicesStorage.TAG_KEY).putByte("autonomous_summits",(byte)2);
        assertPreserved(helper,malformed);
        var badDebrief=saved.copy();badDebrief.getCompound(SocietyServicesStorage.TAG_KEY).putByteArray("raid_debriefs",new byte[]{0});
        assertPreserved(helper,badDebrief);
        var missing=saved.copy();missing.getCompound(SocietyServicesStorage.TAG_KEY).remove("transport");
        assertPreserved(helper,missing);
        var unknown=saved.copy();unknown.getCompound(SocietyServicesStorage.TAG_KEY).putString("future_domain","retain");
        assertPreserved(helper,unknown);
        helper.succeed();
    }

    private static void assertPreserved(GameTestHelper helper, CompoundTag input) throws Exception {
        var loaded = load(input, helper.getLevel().registryAccess());
        var carrier = (SocietyServicesCarrier) (Object) loaded;
        helper.assertTrue(carrier.hg$getServices() == null && carrier.hg$getQuarantinedServices() != null
                        && loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).get(SocietyServicesStorage.TAG_KEY)
                        .equals(input.get(SocietyServicesStorage.TAG_KEY)),
                "Unknown or malformed service data remains byte-for-byte NBT intact without partial module writes");
    }
    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }
}
