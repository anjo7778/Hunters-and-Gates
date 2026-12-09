package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.roads.*;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real production-generated original road, exact saved authority and native
 * repair/cargo endpoints. The prior household and two worker endpoints are
 * declared component inputs; no naturally walked trip is inferred. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOriginalRoadRepairGameTests {
    private NativeSocietyOriginalRoadRepairGameTests(){}
    @GameTest(template="empty",batch="huntersgates_original_road_repair",timeoutTicks=600)
    public static void originalAnnexRoadRequiresNativeProofActualCargoAndSameCountryRepairInvoice(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyGrowthAdmissionGameTests.Fixture(h)){
            var source=f.plan.repairSupplier().orElseThrow();var level=f.level;var state=f.state;state.density(0);
            // Prior population belongs to the fixture ledger, before the road
            // incident; reconstruction may never add another identity.
            h.assertTrue(state.registerFacility("f/"+source.countryId()+"/"+source.cityId()+"/apartment/0","APARTMENT",source.countryId(),source.cityId(),"Declared existing workforce"),
                    "The component begins with an existing finite household in its original city ledger");
            var worker=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();h.assertTrue(state.employ(worker.id(),source.id()),"An existing local engineer works for the original source");
            var body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"The original engineer has an actual native body");
            body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            try{
                var point=source.entrance().north(16).east(2).below();var actual=level.getBlockState(point);
                var proof=RoadConstructionServer.originalSurface(level,point,source.id()).orElseThrow();
                h.assertTrue(actual.is(Blocks.GRAY_CONCRETE)&&proof.state().equals(actual)&&proof.country()==source.countryId()&&proof.city()==source.cityId(),
                        "The exact original frozen access spur proves this annex surface without nearest-city inference");
                var chunk=level.getChunk(point);String chunkProof=chunk.getData(RoadConstructionServer.CHUNK_PROOF);
                int completed=RoadConstructionServer.checkpointFor(level).orElseThrow().completedChunks();String road=f.road.fingerprint();
                long total=state.totalGold(),treasury=state.publicBalance(source.countryId());int people=state.civilians().size();long cycle=CityLifeService.cycle(level.getServer());
                chunk.removeData(RoadConstructionServer.CHUNK_PROOF);CityReconstruction.observe(level,List.of(point));
                h.assertTrue(state.repairs().isEmpty(),"Historical geometry and treasury cannot acquire a missing native chunk proof");chunk.setData(RoadConstructionServer.CHUNK_PROOF,chunkProof);
                var foreign=point.east(1);level.setBlock(foreign,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);CityReconstruction.observe(level,List.of(foreign));
                h.assertTrue(state.repairs().isEmpty(),"A later player surface replacement is never recorded as original roadway");
                CityReconstruction.observe(level,List.of(point));var job=state.repairs().stream().findFirst().orElseThrow();
                h.assertTrue(job.roadTarget()!=null&&job.roadTarget().fingerprint().equals(road)&&job.facility().equals(source.id()),
                        "The incident retains one exact original surface claim on its existing local supplier");
                level.setBlock(point,Blocks.AIR.defaultBlockState(),18);CityReconstruction.advance(level,state,cycle+1,8);
                h.assertTrue(!job.complete()&&level.getBlockState(point).isAir()&&state.publicBalance(source.countryId())==treasury,
                        "Treasury and a recorded roadway cannot replace finite material or actual attendance");
                var stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));h.assertTrue(stock!=null&&stock.isEmpty(),"The original native supplier begins with no fabricated repair inventory");
                endpoint(level,worker,body,source,MunicipalRepairSupply.locker(source));h.assertTrue(level.addFreshEntity(body),"The same existing engineer owns one native repair body");
                stock.setItem(0,new ItemStack(Items.GRAY_CONCRETE));CityReconstruction.advance(level,state,cycle+1,8);
                var duty=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,Civilian.class);duty.setAccessible(true);duty.invoke(null,level,state,worker);
                h.assertTrue(job.repairCargo()!=null&&job.repairCargo().supplier().equals(source.id())&&stock.isEmpty(),
                        "One actual native concrete item enters the original engineer's saved unpaid custody");
                h.assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(state)).repairs().stream().anyMatch(r->r.id().equals(job.id())&&r.repairCargo()!=null),
                        "Road work can retain same-supplier physical cargo through strict save decoding");
                var company=state.business(source.id());long provider=company.cash()+company.totalWages();
                var stance=point.north(2).above();var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
                h.assertTrue((Boolean)safe.invoke(null,level,stance,body),"The declared work endpoint stands on the actual original road without constructing a stance");
                body.setPos(Vec3.atBottomCenterOf(stance));field(worker,"location",source.id());field(worker,"destination","");field(worker,"trip",null);field(worker,"routine",Routine.WORKING);
                CityReconstruction.advance(level,state,cycle+1,8);
                h.assertTrue(job.complete()&&job.restored()==1&&job.repairCargo()==null&&job.repairPayment()==null&&job.repairEscrow()==0
                        &&level.getBlockState(point).equals(actual)&&state.publicBalance(source.countryId())==treasury-9
                        &&company.cash()+company.totalWages()==provider+9&&state.totalGold()==total,
                        "Attended repair restores one original native surface from one actual input and one conserved same-country invoice");
                CityReconstruction.advance(level,state,cycle+1,8);
                h.assertTrue(state.publicBalance(source.countryId())==treasury-9&&level.getBlockState(foreign).is(Blocks.DIAMOND_BLOCK)
                        &&state.civilians().size()==people&&f.road.fingerprint().equals(road)&&chunk.getData(RoadConstructionServer.CHUNK_PROOF).equals(chunkProof)
                        &&RoadConstructionServer.checkpointFor(level).orElseThrow().completedChunks()==completed,
                        "Replay preserves the later player block, every resident, and the unchanged original road geometry/completion authority");
            }finally{body.discard();}
        }h.succeed();
    }
    private static void endpoint(ServerLevel level,Civilian worker,Villager body,InfrastructurePlan.Facility facility,BlockPos target)throws Exception{
        field(worker,"location",facility.id());field(worker,"destination","");field(worker,"trip",null);field(worker,"routine",Routine.WORKING);
        var present=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);present.setAccessible(true);
        var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);var b=facility.footprint();
        for(int z=b.minZ();z<=b.maxZ();z++)for(int x=b.minX();x<=b.maxX();x++){
            var feet=new BlockPos(x,facility.groundY()+1,z);if(!(Boolean)safe.invoke(null,level,feet,body))continue;body.setPos(Vec3.atBottomCenterOf(feet));
            if(!new AABB(target).intersects(body.getBoundingBox())&&(Boolean)present.invoke(null,level,body,facility,target))return;
        }throw new AssertionError("No original safe supplier endpoint");
    }
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
