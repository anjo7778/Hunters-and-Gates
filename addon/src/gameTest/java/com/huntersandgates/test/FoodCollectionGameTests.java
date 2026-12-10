package com.huntersandgates.test;

import com.huntersandgates.food.FoodCollectionTeams;
import com.huntersandgates.food.FoodItems;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;

import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodWorldActors;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real inspected monster drops, native collection movement, funded physical sales and ownership denial. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodCollectionGameTests {
    @SuppressWarnings("unchecked")
    private static void attachFixtureDistrict(FoodSavedData saved,FoodSavedData.District district){
        try{var field=FoodSavedData.class.getDeclaredField("districts");field.setAccessible(true);
            ((java.util.List<FoodSavedData.District>)field.get(saved)).add(district);
        }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
    }
    private static final String CUT="huntersgates:edible_monster_cut";

    @GameTest(template="food_site",timeoutTicks=400)
    public static void actualCollectionTeamPicksUpFiniteCutsAndSellsAtStaffedKitchen(GameTestHelper helper){
        var level=helper.getLevel();var saved=new FoodSavedData();
        BlockPos base=helper.absolutePos(new BlockPos(5,8,6));String districtId="collection_native";
        // The fixture commissions only this kitchen geometry; no global runtime or active pack is changed.
        var district=new FoodSavedData.District(districtId,level.dimension().location().toString(),base.offset(0,0,-69));
        var businessId=FoodEconomy.businessId(districtId,FoodEconomy.BusinessKind.STEAKHOUSE);
        var site=district.plan().site(businessId);
        var kitchen=FoodDistrictPlan.plan(site.floorOrigin(),List.of(new FoodDistrictPlan.BusinessSpec(businessId,"STEAKHOUSE","Collection kitchen")));
        helper.assertTrue(FoodDistrictBuilder.preflight(level,kitchen).allowed(),"Collection kitchen fixture must occupy clear native space");
        for(int cursor=0;cursor<kitchen.placements().size();){
            var progress=FoodDistrictBuilder.placeStep(level,kitchen,cursor,512);
            helper.assertTrue(progress.pausedReason().isEmpty(),"Native kitchen construction must finish");cursor=progress.nextBlock();
        }
        district.nextBlock=district.plan().placements().size();district.commissioned=true;attachFixtureDistrict(saved,district);
        saved.economy().addBusiness(businessId,FoodEconomy.BusinessKind.STEAKHOUSE,"Collection kitchen",FoodRuntime.position(level,site.counter()),1000,2048,4);
        UUID chef=UUID.randomUUID();saved.economy().addCitizen(chef,"Native chef",FoodEconomy.CitizenKind.CIVILIAN,FoodRuntime.position(level,site.kitchen()),20);
        saved.economy().assignWorker(chef,businessId,FoodEconomy.WorkerRole.CHEF,0,0);
        helper.assertTrue(FoodWorldActors.ensureOnce(level,chef,"Native chef",businessId,"CHEF",site.kitchen(),true).created(),"A real kitchen employee must exist");
        UUID collector=UUID.randomUUID();BlockPos start=site.entrance();
        saved.economy().addCitizen(collector,"Collection Hunter",FoodEconomy.CitizenKind.HUNTER,FoodRuntime.position(level,start),40);
        var actor=FoodWorldActors.ensureOnce(level,collector,"Collection Hunter",businessId,"CUSTOMER",start,true).actor();
        helper.assertTrue(actor!=null,"A real native collection worker must exist");
        var drop=new ItemEntity(level,start.getX()+.5,start.getY(),start.getZ()+.5,new ItemStack(FoodItems.EDIBLE_MONSTER_CUT.get(),2));
        drop.setNoPickUpDelay();level.addFreshEntity(drop);
        saved.economy().tick(0,64,FoodEconomy.UNLOADED);
        long before=saved.economy().totalMoney(),buyerBefore=saved.economy().business(businessId).balance();
        FoodCollectionTeams.advance(level.getServer(),saved,4);
        helper.assertTrue(!drop.isAlive()&&saved.economy().citizen(collector).pantry().getOrDefault(CUT,0)==2,
                "Exactly the two native drop items must leave the world and enter the collector's saved custody");
        helper.assertTrue(saved.economy().business(businessId).stock().getOrDefault(CUT,0)==0,"Pickup alone cannot settle a remote sale");
        helper.succeedWhen(()->{
            FoodCollectionTeams.advance(level.getServer(),saved,4);
            helper.assertTrue(saved.economy().business(businessId).stock().getOrDefault(CUT,0)==2,"Collector must physically deliver to the actual staffed kitchen");
            helper.assertTrue(saved.economy().citizen(collector).pantry().getOrDefault(CUT,0)==0&&saved.economy().balance(collector)==64,
                    "Sale must consume owned cargo and credit only the real funded price");
            helper.assertTrue(saved.economy().totalMoney()==before&&saved.economy().business(businessId).balance()==buyerBefore-24,
                    "Kitchen debit and collector proceeds must conserve the finite economy money");
            long settled=saved.economy().totalMoney();FoodCollectionTeams.advance(level.getServer(),saved,4);
            helper.assertTrue(saved.economy().business(businessId).stock().get(CUT)==2&&saved.economy().totalMoney()==settled,
                    "Repeating the collection pass cannot recreate the consumed drop or duplicate its payment");
            FoodCollectionTeams.clear(saved);
        });
    }

    @GameTest(template="food_site",timeoutTicks=40)
    public static void collectionRefusesReservedDropsUninspectedMeatAndInjuredWorkers(GameTestHelper helper){
        var level=helper.getLevel();var saved=new FoodSavedData();BlockPos floor=helper.absolutePos(new BlockPos(5,6,5));
        for(int x=0;x<5;x++)for(int z=0;z<5;z++)level.setBlock(floor.offset(x,0,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
        BlockPos start=floor.offset(2,1,2);UUID id=UUID.randomUUID();
        saved.economy().addCitizen(id,"Inspection collector",FoodEconomy.CitizenKind.HUNTER,FoodRuntime.position(level,start),40);
        var actor=FoodWorldActors.ensureOnce(level,id,"Inspection collector","test","CUSTOMER",start,true).actor();
        var reserved=new ItemEntity(level,start.getX()+.4,start.getY(),start.getZ()+.4,new ItemStack(FoodItems.EDIBLE_MONSTER_CUT.get(),3));
        reserved.setTarget(UUID.randomUUID());reserved.setNoPickUpDelay();level.addFreshEntity(reserved);
        var raw=new ItemEntity(level,start.getX()+.6,start.getY(),start.getZ()+.6,new ItemStack(Items.ROTTEN_FLESH,7));raw.setNoPickUpDelay();level.addFreshEntity(raw);
        FoodCollectionTeams.advance(level.getServer(),saved,4);
        helper.assertTrue(saved.economy().citizen(id).pantry().isEmpty()&&reserved.getItem().getCount()==3&&raw.getItem().getCount()==7,
                "Another actor's reserved loot and uninspected ingredients must remain untouched");
        reserved.setTarget(null);actor.setHealth(1);
        FoodCollectionTeams.advance(level.getServer(),saved,4);
        helper.assertTrue(saved.economy().citizen(id).pantry().isEmpty()&&reserved.getItem().getCount()==3,
                "An injured worker must not be forced into a collection routine");
        FoodCollectionTeams.clear(saved);helper.succeed();
    }

    @GameTest(template="food_site",timeoutTicks=40)
    public static void deadCollectionWorkerReleasesSavedCargoOnceForRealRecovery(GameTestHelper helper){
        var level=helper.getLevel();var saved=new FoodSavedData();BlockPos floor=helper.absolutePos(new BlockPos(5,6,5));
        for(int x=0;x<5;x++)for(int z=0;z<5;z++)level.setBlock(floor.offset(x,0,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
        BlockPos start=floor.offset(2,1,2);UUID id=UUID.randomUUID();
        saved.economy().addCitizen(id,"Cargo owner",FoodEconomy.CitizenKind.HUNTER,FoodRuntime.position(level,start),40);
        saved.economy().importPantry(id,CUT,5);
        var actor=FoodWorldActors.ensureOnce(level,id,"Cargo owner","test","CUSTOMER",start,true).actor();
        FoodCollectionTeams.died(level.getServer(),saved,actor);
        helper.assertTrue(saved.economy().citizen(id).pantry().get(CUT)==5,"An alive collector cannot be forced to drop owned custody");
        actor.setHealth(0);FoodCollectionTeams.died(level.getServer(),saved,actor);FoodCollectionTeams.died(level.getServer(),saved,actor);
        var drops=level.getEntitiesOfClass(ItemEntity.class,actor.getBoundingBox().inflate(4),e->e.getItem().is(FoodItems.EDIBLE_MONSTER_CUT.get()));
        helper.assertTrue(saved.economy().citizen(id).pantry().getOrDefault(CUT,0)==0&&drops.stream().mapToInt(e->e.getItem().getCount()).sum()==5,
                "Actual death must transfer exactly five saved cuts into recoverable native drop custody once");
        helper.assertTrue(drops.stream().allMatch(e->e.getTarget()==null),"A deceased owner's cargo must remain recoverable by surviving collection teams");
        var restored=FoodSavedData.load(saved.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
        helper.assertTrue(restored.healthy()&&restored.economy().citizen(id).pantry().getOrDefault(CUT,0)==0,
                "A subsequent save/reload cannot resurrect the already dropped cargo in the dead pantry");
        FoodCollectionTeams.clear(saved);helper.succeed();
    }
}
