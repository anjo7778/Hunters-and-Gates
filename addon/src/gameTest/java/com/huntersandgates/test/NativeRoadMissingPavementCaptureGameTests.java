package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.*;

/** Authored native pre-damage/current-cover admission only. No work clock,
 * worker trip, material delivery, payment or restart is simulated here. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRoadMissingPavementCaptureGameTests {
    @GameTest(template="empty",batch="huntersgates_road_missing_pavement_capture",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+100)
    public static void actualMissingPavementRetainsOnlyDeferredClaimUntilOriginalNativeCoverExists(GameTestHelper h)throws Exception{
        var j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,"road-missing-pavement-capture-scene.json",true);
        NativeFixtureReadiness.run(h,"road_missing_pavement_capture",()->NativeFixtureReadiness.ready(j.level,j.chunks,j.source.groundY()+1)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(j.level.getServer())&&j.society.data.isWorldAgeInitialized(),100,
                ()->{try{inspect(h,j);}catch(Exception failure){throw new IllegalStateException(failure);}},j::close,()->"tick="+j.level.getGameTime()+",funds="+j.state.publicBalance(0));
    }
    private static void inspect(GameTestHelper h,NativeSocietyMunicipalJourneyGameTests.Journey j)throws Exception{
        var query=MunicipalDistributionServer.class.getDeclaredMethod("roadWorkPermit",ServerLevel.class,CityLifeState.class,BlockPos.class);query.setAccessible(true);
        var access=Class.forName("com.huntersandgates.citylife.MunicipalRoadAccess");
        var capture=access.getDeclaredMethod("capture",ServerLevel.class,CityLifeState.class,MunicipalRoadWorkAuthority.Permit.class);capture.setAccessible(true);
        var record=Class.forName("com.huntersandgates.citylife.MunicipalRoadRepair").getDeclaredMethod("recordThreatened",ServerLevel.class,CityLifeState.class,BlockPos.class);record.setAccessible(true);
        var recapture=access.getDeclaredMethod("captureRecorded",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);recapture.setAccessible(true);
        MunicipalRoadWorkAuthority.Permit permit=null;
        search:for(var fragment:j.roadConduits.fragments())for(var cell:fragment.cells()){
            if(cell.channel()!=MunicipalConduitGeometry.Channel.ELECTRICITY||cell.position().distSqr(j.civic.entrance())>32*32)continue;
            @SuppressWarnings("unchecked") var candidate=(Optional<MunicipalRoadWorkAuthority.Permit>)query.invoke(null,j.level,j.state,cell.position());
            if(candidate.isPresent()&&capture.invoke(null,j.level,j.state,candidate.get())!=null){permit=candidate.get();break search;}
        }
        h.assertTrue(permit!=null,"An actual intact original road first admits its native cover snapshot");
        var original=new LinkedHashMap<BlockPos,BlockState>();
        for(var plan:MunicipalRoadAccessPlan.repairCandidates(permit,j.plan,j.road))for(var position:plan.excavation()){
            var column=j.road.surface(position.getX(),position.getZ()).orElse(null);
            if(column!=null&&position.getY()==column.floorY()&&!j.level.getBlockState(position).isAir())original.put(position.immutable(),j.level.getBlockState(position));
        }
        h.assertTrue(original.size()>1,"All alternate original stair approaches have explicit actual pavement cells");
        long treasury=j.state.publicBalance(0),cash=j.company.cash(),sales=j.company.totalSales();
        for(var position:original.keySet())h.assertTrue(j.level.setBlock(position,Blocks.AIR.defaultBlockState(),2),"Only the declared existing-pavement fault removes actual original cover");
        var job=(CityLifeState.RepairJob)record.invoke(null,j.level,j.state,permit.position());
        h.assertTrue(job!=null,"A genuine intact recorded conduit keeps its claim despite currently missing pavement");
        var row=JsonParser.parseString(CityLifeCodec.encode(j.state)).getAsJsonObject().getAsJsonArray("repairs").asList().stream().map(e->e.getAsJsonObject()).filter(r->r.get("id").getAsString().equals(job.id().toString())).findFirst().orElseThrow();
        h.assertTrue(row.has("roadDeferred")&&!row.has("roadAccess")&&job.repairWorker()==null&&job.repairCargo()==null&&!job.complete(),
                "Missing original pavement grants only a deferred claim, never an air-valued completed surface or exposed write");
        h.assertTrue(recapture.invoke(null,j.level,j.state,job)==null&&record.invoke(null,j.level,j.state,permit.position())==null,
                "Neither repeated observation nor cold admission can infer future native pavement or duplicate the claim");
        var saved=CityLifeCodec.encode(j.state);h.assertTrue(saved.equals(CityLifeCodec.encode(CityLifeCodec.decode(saved))),"The unpaid original deferred owner round-trips exactly");
        for(var entry:original.entrySet())h.assertTrue(j.level.setBlock(entry.getKey(),entry.getValue(),2),"Only restoring the retained original actual native cover enables new inspection");
        h.assertTrue(recapture.invoke(null,j.level,j.state,job)!=null&&!job.complete()&&job.repairWorker()==null&&job.repairCargo()==null
                        &&j.state.publicBalance(0)==treasury&&j.company.cash()==cash&&j.company.totalSales()==sales,
                "Actual native restored pavement permits inspection without time, worker, cargo, money or automatic completion");
        j.passed=true;h.succeed();
    }
}
