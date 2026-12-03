package com.huntersandgates.test;

import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.food.world.FoodWorldActors;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native destruction observation plus compressed save/rejoin/offscreen authorization regressions. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodSuspensionGameTests {
    @GameTest(template="food_site",timeoutTicks=60)
    public static void reservedHarvestResumesOnlyAfterPaidFarmerHasActualMaturePlants(GameTestHelper helper){
        var level=helper.getLevel();var saved=new FoodSavedData();BlockPos base=helper.absolutePos(new BlockPos(5,8,6));
        var district=new FoodSavedData.District("resumed_native",level.dimension().location().toString(),base);
        String id=FoodEconomy.businessId(district.id,FoodEconomy.BusinessKind.FARM);var site=district.plan().site(id);
        var plan=FoodDistrictPlan.plan(base,List.of(new FoodDistrictPlan.BusinessSpec(id,"FARM","Reserved crop farm")));
        helper.assertTrue(FoodDistrictBuilder.preflight(level,plan).allowed(),"The loaded farm must use clear native fixture terrain");
        for(int cursor=0;cursor<plan.placements().size();){var result=FoodDistrictBuilder.placeStep(level,plan,cursor,512);
            helper.assertTrue(result.pausedReason().isEmpty(),"Native farm placement must finish safely");cursor=result.nextBlock();}
        district.commissioned=true;district.nextBlock=district.plan().placements().size();attach(saved,district);
        saved.economy().addBusiness(id,FoodEconomy.BusinessKind.FARM,"Reserved crop farm",FoodRuntime.position(level,site.counter()),1000,128,0);
        UUID farmer=UUID.randomUUID();saved.economy().addCitizen(farmer,"Paid native farmer",FoodEconomy.CitizenKind.CIVILIAN,FoodRuntime.position(level,site.production()),0);
        saved.economy().assignWorker(farmer,id,FoodEconomy.WorkerRole.FARMER,0,0);saved.economy().importStock(id,"minecraft:wheat_seeds",1);
        helper.assertTrue(FoodWorldActors.ensureOnce(level,farmer,"Paid native farmer",id,"FARMER",site.production(),true).created(),"The loaded worker must be a real native actor at its station");
        saved.economy().tick(0,64,new FoodRuntime.NativeGate(level.getServer(),saved));
        saved.economy().tick(3000,64,new FoodRuntime.NativeGate(level.getServer(),saved));
        helper.assertTrue(saved.economy().business(id).activeJobs()==1&&saved.economy().business(id).stock().getOrDefault("minecraft:wheat",0)==0,
                "An elapsed paid job must wait for real crop maturity rather than returning its output early");
        var mature=site.cropPlots().stream().filter(p->level.getBlockState(p).is(Blocks.WHEAT)).limit(4).toList();
        helper.assertTrue(mature.size()==4,"The fixture must contain four real native wheat plants");
        for(var plot:mature)level.setBlock(plot,((net.minecraft.world.level.block.CropBlock)Blocks.WHEAT).getStateForAge(7),2);
        saved.economy().tick(3100,64,new FoodRuntime.NativeGate(level.getServer(),saved));
        helper.assertTrue(saved.economy().business(id).stock().getOrDefault("minecraft:wheat",0)==4
                        &&mature.stream().allMatch(p->!((net.minecraft.world.level.block.CropBlock)Blocks.WHEAT).isMaxAge(level.getBlockState(p))),
                "Resuming the reserved job must transfer exactly the native harvest and reset those same plants once");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60)
    public static void unloadedNativeHarvestKeepsEscrowWhileFiniteIngredientProcessingContinues(GameTestHelper helper){
        var level=helper.getLevel();var saved=new FoodSavedData();
        var district=new FoodSavedData.District("unloaded_native",level.dimension().location().toString(),new BlockPos(640000,160,640000));
        district.commissioned=true;district.nextBlock=district.plan().placements().size();attach(saved,district);
        String farm=FoodEconomy.businessId(district.id,FoodEconomy.BusinessKind.FARM);
        String factory=FoodEconomy.businessId(district.id,FoodEconomy.BusinessKind.FOOD_FACTORY);
        for(var kind:List.of(FoodEconomy.BusinessKind.FARM,FoodEconomy.BusinessKind.GREENHOUSE,FoodEconomy.BusinessKind.AGRICULTURAL_CENTER,
                FoodEconomy.BusinessKind.LIVESTOCK,FoodEconomy.BusinessKind.FISHERY,FoodEconomy.BusinessKind.FOOD_FACTORY)){
            String id=FoodEconomy.businessId(district.id,kind);var site=district.plan().site(id);
            helper.assertTrue(!FoodDistrictBuilder.anyLoaded(level,site),"The native fixture must start with genuinely unloaded site chunks");
            saved.economy().addBusiness(id,kind,"Unloaded "+kind,FoodRuntime.position(level,site.counter()),1000,128,0);
            saved.observeSiteReadiness(id,true);
        }
        UUID farmer=UUID.randomUUID(),chef=UUID.randomUUID();
        saved.economy().addCitizen(farmer,"Offscreen farmer",FoodEconomy.CitizenKind.CIVILIAN,FoodRuntime.position(level,district.plan().site(farm).production()),0);
        saved.economy().addCitizen(chef,"Offscreen processor",FoodEconomy.CitizenKind.CIVILIAN,FoodRuntime.position(level,district.plan().site(factory).kitchen()),0);
        saved.economy().assignWorker(farmer,farm,FoodEconomy.WorkerRole.FARMER,0,0);
        saved.economy().assignWorker(chef,factory,FoodEconomy.WorkerRole.CHEF,0,0);
        saved.economy().importStock(farm,"minecraft:wheat_seeds",1);saved.economy().importStock(factory,"minecraft:wheat",3);
        var gate=new FoodRuntime.NativeGate(level.getServer(),saved);
        saved.economy().tick(0,128,gate);saved.economy().tick(3000,128,new FoodRuntime.NativeGate(level.getServer(),saved));
        helper.assertTrue(saved.economy().business(farm).activeJobs()==1
                        &&saved.economy().business(farm).stock().getOrDefault("minecraft:wheat_seeds",0)==0
                        &&saved.economy().business(farm).stock().getOrDefault("minecraft:wheat",0)==0,
                "An unloaded farm must retain its paid seed reservation without inventing a native wheat harvest");
        helper.assertTrue(saved.economy().business(factory).stock().getOrDefault("minecraft:bread",0)==1
                        &&saved.economy().business(factory).stock().getOrDefault("minecraft:wheat",0)==0,
                "The same unloaded scheduler may transform exactly three already owned wheat into one bread");
        for(var business:saved.economy().businesses())for(var recipe:FoodCatalog.recipes())
            if(recipe.businesses().contains(business.kind())&&FoodProductionSites.requiresPhysicalProduction(business.kind().name(),recipe))
                helper.assertTrue(!gate.commitProduction(business,recipe),"No unloaded native crop, birth, slaughter, egg, milk, fish or water job may commit: "+recipe.id());
        var restored=FoodSavedData.load(saved.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
        helper.assertTrue(restored.healthy()&&restored.economy().business(farm).activeJobs()==1
                        &&restored.economy().business(farm).stock().getOrDefault("minecraft:wheat",0)==0,
                "Save/rejoin must preserve the waiting native reservation without a catch-up harvest");
        for(var business:saved.economy().businesses())helper.assertTrue(!FoodDistrictBuilder.anyLoaded(level,district.plan().site(business.id())),
                "Native production policy and processing must never load a chunk to satisfy work");
        helper.succeed();
    }

    @GameTest(template="food_site",timeoutTicks=60)
    public static void destroyedKitchenCannotResumeOffscreenOrAfterReloadUntilActualRepair(GameTestHelper helper)throws Exception{
        var level=helper.getLevel();var saved=new FoodSavedData();BlockPos base=helper.absolutePos(new BlockPos(5,8,6));
        var district=new FoodSavedData.District("suspension_native",level.dimension().location().toString(),base.offset(-46,0,-69));
        String id=FoodEconomy.businessId(district.id,FoodEconomy.BusinessKind.BAKERY);
        var site=district.plan().site(id);
        var plan=FoodDistrictPlan.plan(site.floorOrigin(),List.of(new FoodDistrictPlan.BusinessSpec(id,"BAKERY","Suspension bakery")));
        helper.assertTrue(FoodDistrictBuilder.preflight(level,plan).allowed(),"Native suspension fixture must start on clear loaded terrain");
        for(int cursor=0;cursor<plan.placements().size();){var result=FoodDistrictBuilder.placeStep(level,plan,cursor,512);
            helper.assertTrue(result.pausedReason().isEmpty(),"Native bakery fixture must finish safely");cursor=result.nextBlock();}
        district.commissioned=true;district.nextBlock=district.plan().placements().size();attach(saved,district);
        saved.economy().addBusiness(id,FoodEconomy.BusinessKind.BAKERY,"Suspension bakery",FoodRuntime.position(level,site.counter()),500,128,4);
        var gate=new FoodRuntime.NativeGate(level.getServer(),saved);
        helper.assertTrue(gate.workAllowed(saved.economy().business(id))&&saved.offscreenWorkAllowed(id),"An intact physically observed bakery may work offscreen");
        BlockPos oven=site.floorOrigin().offset(13,1,14);var ovenState=level.getBlockState(oven);
        level.setBlockAndUpdate(oven,Blocks.AIR.defaultBlockState());
        helper.assertTrue(!new FoodRuntime.NativeGate(level.getServer(),saved).workAllowed(saved.economy().business(id))
                        &&saved.suspendedSites().contains(id)&&!saved.offscreenWorkAllowed(id),
                "Destroying the actual oven must persistently revoke unloaded production authorization");
        var bytes=new ByteArrayOutputStream();NbtIo.writeCompressed(saved.save(new CompoundTag(),level.registryAccess()),bytes);
        var tag=NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()),NbtAccounter.unlimitedHeap());
        var restored=FoodSavedData.load(tag,level.registryAccess());
        helper.assertTrue(restored.healthy()&&!restored.isDirty()&&!restored.offscreenWorkAllowed(id)&&restored.suspendedSites().equals(saved.suspendedSites()),
                "Compressed reload must retain the destruction observation instead of treating absence of a loaded body as repair");
        // This directly exercises the saved authorization used by the actual unloaded NativeGate branch.
        for(int i=0;i<3;i++)helper.assertTrue(!restored.offscreenWorkAllowed(id),"Repeated offscreen queries cannot heal a damaged facility");
        level.setBlockAndUpdate(oven,ovenState);
        helper.assertTrue(new FoodRuntime.NativeGate(level.getServer(),restored).workAllowed(restored.economy().business(id))
                        &&restored.offscreenWorkAllowed(id)&&restored.suspendedSites().isEmpty()&&restored.isDirty(),
                "Only a newly observed actual native repair restores and saves offscreen production permission");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void malformedSuspensionRecordsQuarantineRatherThanEraseDamage(GameTestHelper helper){
        var saved=new FoodSavedData();String id="known-food-site";
        saved.economy().addBusiness(id,FoodEconomy.BusinessKind.BAKERY,"Native bakery",new FoodEconomy.Position("minecraft:overworld",0,100,0),100,128,2);
        saved.observeSiteReadiness(id,false);var valid=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
        var missing=valid.copy();missing.remove("suspended_sites");reject(helper,missing,id);
        var wrong=valid.copy();wrong.putString("suspended_sites","disabled");reject(helper,wrong,id);
        var unknown=valid.copy();var unknownSites=new ListTag();unknownSites.add(StringTag.valueOf("unknown-owner"));unknown.put("suspended_sites",unknownSites);reject(helper,unknown,id);
        var duplicate=valid.copy();var duplicateSites=new ListTag();duplicateSites.add(StringTag.valueOf(id));duplicateSites.add(StringTag.valueOf(id));duplicate.put("suspended_sites",duplicateSites);reject(helper,duplicate,id);
        var restored=FoodSavedData.load(valid,helper.getLevel().registryAccess());
        helper.assertTrue(restored.healthy()&&!restored.offscreenWorkAllowed(id),"The valid counterpart must remain usable and suspended");
        helper.succeed();
    }
    private static void reject(GameTestHelper helper,CompoundTag input,String id){
        CompoundTag original=input.copy();var restored=FoodSavedData.load(input,helper.getLevel().registryAccess());
        helper.assertTrue(!restored.healthy()&&!restored.offscreenWorkAllowed(id)&&original.equals(restored.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "Malformed native damage records must preserve the exact source payload and deny production");
    }
    @SuppressWarnings("unchecked") private static void attach(FoodSavedData saved,FoodSavedData.District district){
        try{var field=FoodSavedData.class.getDeclaredField("districts");field.setAccessible(true);((List<FoodSavedData.District>)field.get(saved)).add(district);}
        catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
    }
}
