package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit paid annex, funded sales, and endpoint attendance are component
 * prerequisites, not evidence of a naturally generated or travelled journey. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyBuildingUpgradeGameTests {
    @GameTest(template="empty",batch="huntersgates_native_shop_upgrade",timeoutTicks=300)
    public static void paidShopLightingUsesOriginalWorkerMaterialAndUnchangedDeed(GameTestHelper h)throws Exception{
        runUpgrade(h,false);
    }

    @GameTest(template="empty",batch="huntersgates_native_shop_storage_upgrade",timeoutTicks=300)
    public static void paidShopStorageRemainsEmptyAndPreservesInstallationReceipt(GameTestHelper h)throws Exception{
        runUpgrade(h,true);
    }

    private static void runUpgrade(GameTestHelper h,boolean storage)throws Exception{
        try(var f=new NativeSocietyGrowthAdmissionGameTests.Fixture(h,-39,true)){
            var level=f.level;var state=f.state;state.density(0);
            var source=f.plan.repairSupplier().orElseThrow();var target=f.proposal.facility();
            var apartment=f.plan.facilities().stream().filter(x->x.kind()==FacilityKind.APARTMENT).findFirst().orElseThrow();
            h.assertTrue(state.registerFacility(apartment.id(),apartment.kind().name(),apartment.countryId(),apartment.cityId(),apartment.address()),
                    "Original household registry supplies the component's finite existing people");
            h.assertTrue(InfrastructureServer.reserveLoaded(level,f.proposal).isPresent(),"Original loaded road admits the exact annex");
            var build=NativeSocietyGrowthWalkingGameTests.class.getDeclaredMethod("declarePaidBuilding",GameTestHelper.class,
                    NativeSocietyGrowthAdmissionGameTests.Fixture.class,InfrastructurePlan.Facility.class,InfrastructurePlan.Facility.class);
            build.setAccessible(true);var project=(DevelopmentProject)build.invoke(null,h,f,source,target);
            var commission=NativeSocietyGrowthWalkingGameTests.class.getDeclaredMethod("commission",
                    NativeSocietyGrowthAdmissionGameTests.Fixture.class,DevelopmentProject.class,InfrastructurePlan.Facility.class);
            commission.setAccessible(true);commission.invoke(null,f,project,target);
            var property=state.property(target.id());long deed=property.version();var owner=property.owner();
            var company=state.business(source.id());var shop=state.business(target.id());
            var worker=state.civilians().stream().filter(c->c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
            h.assertTrue(state.employ(worker.id(),source.id()),"The original local worker owns the existing engineer position");
            NativeSocietyMultiCityDevelopmentGameTests.field(worker,"location",source.id());
            NativeSocietyMultiCityDevelopmentGameTests.field(worker,"routine",Routine.WORKING);
            var light=new BlockPos(target.footprint().minX()+6,target.groundY()+4,target.footprint().minZ()+6);
            var point=storage?new BlockPos(target.footprint().minX()+3,target.groundY()+1,target.footprint().minZ()+10):light;
            var material=storage?Items.BARREL:Items.SEA_LANTERN;
            var policy=storage?"shop_storage_v1":"shop_lighting_v1";
            int threshold=storage?512:256,mask=storage?2:1;
            long invoice=storage?9:25;
            // Explicit foreign/manual lighting is present but must not be
            // credited as a paid installation by the municipal ledger.
            if(storage)level.setBlock(light,Blocks.SEA_LANTERN.defaultBlockState(),18);
            var planner=Class.forName("com.huntersandgates.citylife.CityBuildingUpgrade");
            var admit=planner.getDeclaredMethod("admit",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,InfrastructurePlan.Facility.class,long.class);
            admit.setAccessible(true);long cycle=CityLifeService.cycle(level.getServer());
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            h.assertTrue(level.getBlockState(point).isAir()&&!(Boolean)admit.invoke(null,level,state,plan,target,cycle),
                    "Unpaid demand cannot create an improvement or consume existing construction");
            int sales=0;for(long day=cycle+1;day<=cycle+(storage?4:2);day++)for(var c:state.civilians())
                if(sales<threshold/8&&state.purchaseNecessities(c.id(),target.id(),day))sales++;
            h.assertTrue(sales==threshold/8&&shop.totalSales()==threshold,"Existing civilian purchases fund this exact shop's own threshold");
            level.setBlock(point,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
            h.assertTrue(!(Boolean)admit.invoke(null,level,state,plan,target,cycle)
                    &&level.getBlockState(point).is(Blocks.DIAMOND_BLOCK),"A foreign furnishing cannot be overwritten");
            level.setBlock(point,Blocks.AIR.defaultBlockState(),18);
            long money=state.totalGold(),treasury=state.publicBalance(target.countryId()),seller=company.cash()+company.totalWages();
            h.assertTrue((Boolean)admit.invoke(null,level,state,plan,target,cycle)
                    &&!(Boolean)admit.invoke(null,level,state,plan,target,cycle)&&!state.ordinaryRetailRepairPending(target.id())
                    &&state.publicBalance(target.countryId())==treasury,"One optional upgrade request creates no fee and does not close the shop");
            var job=state.repairs().stream().filter(j->j.facility().equals(target.id())).findFirst().orElseThrow();
            var stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
            stock.setItem(0,new ItemStack(material));
            var procurement=Class.forName("com.huntersandgates.citylife.CityRepairProcurement");
            var request=procurement.getDeclaredMethod("request",ServerLevel.class,CityLifeState.class,RepairJob.class);
            var duty=procurement.getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,RepairJob.class,Civilian.class);
            request.setAccessible(true);duty.setAccessible(true);
            h.assertTrue((Boolean)request.invoke(null,level,state,job)&&worker.id().equals(job.repairWorker()),"Existing local engineer reserves the improvement");
            var body=EntityType.VILLAGER.create(level);body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            var sourcePoint=MunicipalRepairSupply.locker(source).east(2);
            body.moveTo(sourcePoint.getX()+.5,sourcePoint.getY(),sourcePoint.getZ()+.5,0,0);
            h.assertTrue(level.addFreshEntity(body),"Original worker publishes one native body");
            try{
                h.assertTrue((Boolean)duty.invoke(null,level,state,job,worker)&&stock.isEmpty()&&job.repairCargo()!=null
                        &&state.publicBalance(target.countryId())==treasury,"Pickup moves exactly one unpaid native material into original job custody");
                var copied=CityLifeCodec.decode(CityLifeCodec.encode(state));
                h.assertTrue(copied.repairs().stream().anyMatch(j->j.id().equals(job.id())&&policy.equals(j.upgradePolicy())
                        &&job.repairCargo().equals(j.repairCargo())),"The exact upgrade marker and material custody survive strict save decoding");
                // Declared endpoint attendance only; no transport pass claimed.
                NativeSocietyMultiCityDevelopmentGameTests.field(worker,"location",target.id());
                var stance=storage?point.east(2):point.below(3).south(2);
                body.moveTo(stance.getX()+.5,stance.getY(),stance.getZ()+.5,0,0);
                h.assertTrue(CityReconstruction.advance(level,state,cycle+1,8)==1&&job.complete()
                        &&level.getBlockState(point).is(storage?Blocks.BARREL:Blocks.SEA_LANTERN)&&job.repairCargo()==null
                        &&state.buildingUpgradeReceipt(target.id())==mask
                        &&state.publicBalance(target.countryId())==treasury-invoice&&company.cash()+company.totalWages()==seller+invoice
                        &&state.totalGold()==money&&property.owner().equals(owner)&&property.version()==deed
                        &&project.commissioned()&&project.cursor()==project.steps(),"One paid native improvement preserves the original deed, project and money");
                if(storage){
                    h.assertTrue(level.getBlockEntity(point) instanceof BarrelBlockEntity,"Additional storage is a real native container");
                    var installed=(BarrelBlockEntity)level.getBlockEntity(point);
                    h.assertTrue(installed.isEmpty(),"No contents were generated with the paid native barrel");
                    installed.setItem(0,new ItemStack(Items.EMERALD));
                }
                NativeSocietyMultiCityDevelopmentGameTests.field(worker,"location",source.id());
                body.moveTo(sourcePoint.getX()+.5,sourcePoint.getY(),sourcePoint.getZ()+.5,0,0);
                h.assertTrue(CityReconstruction.advance(level,state,cycle+31,8)==0
                        &&state.repairs().stream().noneMatch(j->j.id().equals(job.id()))
                        &&!(Boolean)admit.invoke(null,level,state,plan,target,cycle+31)&&state.totalGold()==money,
                        "An existing completed improvement cannot replay its payment after job cleanup");
                var reloaded=CityLifeCodec.decode(CityLifeCodec.encode(state));
                h.assertTrue(reloaded.buildingUpgradeReceipt(target.id())==mask&&reloaded.totalGold()==money,
                        "Only the paid native improvement's historical receipt persists; an external block receives no paid credit");
                if(storage)h.assertTrue(level.getBlockEntity(point) instanceof BarrelBlockEntity installed
                                &&installed.getItem(0).is(Items.EMERALD)&&installed.getItem(0).getCount()==1,
                        "Repeated upgrade scheduling leaves existing container contents untouched");
            }finally{body.discard();}
        }
        h.succeed();
    }
}
