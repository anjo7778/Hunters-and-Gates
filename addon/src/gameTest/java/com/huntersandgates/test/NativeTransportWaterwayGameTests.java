package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.WaterwayPlan;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native curve and persistence tests. A synthetic ocean here is not a generated-world ferry claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportWaterwayGameTests {
    @GameTest(template="empty",timeoutTicks=600,batch="huntersgates_native_transport_water")
    public static void frozenNativeFerryCurvesRequireContinuousWaterAndPreserveExactSurvey(GameTestHelper helper)throws Exception{
        var facilities=plan(List.of(port(0,0,0),port(1,256,-128)));
        int[] calls={0};var wet=WaterwayPlan.survey(facilities,(x,z,y)->{calls[0]++;return true;});
        helper.assertTrue(!wet.connections().isEmpty(),"Two docks on the test ocean must have a real valid native boat curve: "+wet.exclusions());
        helper.assertTrue(calls[0]==wet.probes().size()&&calls[0]<=WaterwayPlan.MAX_COLUMNS,"Every sampled column is cached and the complete survey is bounded");
        for(var connection:wet.connections())for(var rail:connection.rails()){
            helper.assertTrue(rail.isValid()&&rail.getTransportMode()==org.mtr.core.data.TransportMode.BOAT,"A ferry link must be actual native BOAT geometry");
            var radius=rail.railMath.getHorizontalRadii();helper.assertTrue((radius.leftDouble()==0||radius.leftDouble()>=8)&&(radius.rightDouble()==0||radius.rightDouble()>=8),"Boat curvature must satisfy the admitted turning contract");
        }
        Class<?> savedType=Class.forName("com.huntersandgates.transport.service.WaterwayPlan$Saved");
        var constructor=savedType.getDeclaredConstructor(WaterwayPlan.class,CompoundTag.class);constructor.setAccessible(true);
        SavedData original=(SavedData)constructor.newInstance(wet,null);var encoded=original.save(new CompoundTag(),helper.getLevel().registryAccess());
        var load=savedType.getDeclaredMethod("load",CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
        SavedData restored=(SavedData)load.invoke(null,encoded,helper.getLevel().registryAccess());
        helper.assertTrue(encoded.equals(restored.save(new CompoundTag(),helper.getLevel().registryAccess())),"The frozen native curves and all column proofs survive exact native save/reload");
        var future=encoded.copy();future.putInt("schema",99);future.putString("future","preserve");restored=(SavedData)load.invoke(null,future,helper.getLevel().registryAccess());
        helper.assertTrue(future.equals(restored.save(new CompoundTag(),helper.getLevel().registryAccess())),"Unknown water records are preserved rather than silently resurveyed");
        var dry=WaterwayPlan.survey(facilities,(x,z,y)->false);
        helper.assertTrue(dry.connections().isEmpty()&&!dry.exclusions().isEmpty(),"A port label cannot provision a ferry across dry terrain");
        var barrier=WaterwayPlan.survey(facilities,(x,z,y)->x<96||x>192);
        helper.assertTrue(barrier.connections().isEmpty(),"No native ferry curve may cross the continuous dry barrier");
        helper.succeed();
    }
    private static InfrastructurePlan.Facility port(int city,int x,int z){
        var box=new InfrastructurePlan.Footprint(x,z,x+63,z+31);
        return new InfrastructurePlan.Facility("f/0/"+city+"/port/0",new SiteKey(0,city),FacilityKind.PORT,box,63,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.PORT,box,63));
    }
    @GameTest(template="empty",timeoutTicks=600,batch="huntersgates_native_transport_water")
    public static void nearbyIslandFerryFitsNativeTurnsInsideAProvedNarrowInlet(GameTestHelper helper)throws Exception{
        // Translation of the real port/island orientations and 16-by-176 m
        // reservation offset admitted in normal-noise seed 70. The bounded
        // synthetic inlet here is a geometry regression, not terrain evidence.
        var box=new InfrastructurePlan.Footprint(0,0,63,63);
        var island=new InfrastructurePlan.Facility("f/0/0/island_estate/0",new SiteKey(0,0),FacilityKind.ISLAND_ESTATE,box,64,Direction.NORTH,
                InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.ISLAND_ESTATE,box,64));
        var harborBox=new InfrastructurePlan.Footprint(16,176,79,207);
        var harbor=new InfrastructurePlan.Facility("f/0/0/port/0",new SiteKey(0,0),FacilityKind.PORT,harborBox,63,Direction.SOUTH,
                InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.PORT,harborBox,63));
        var facilities=plan(List.of(harbor,island));
        var inlet=WaterwayPlan.survey(facilities,(x,z,y)->x>=-16&&x<=128&&z>=67&&z<=173);
        helper.assertTrue(inlet.connections().size()==1,"The adjacent real dock geometry must fit a bounded native turn inside its wet inlet: "+inlet.exclusions());
        helper.assertTrue(inlet.probes().size()<=WaterwayPlan.MAX_COLUMNS,
                "The accepted ferry must retain the original exact-column budget");
        for(var rail:inlet.connections().getFirst().rails())for(double d=0;d<=rail.railMath.getLength();d+=.5){
            var p=rail.railMath.getPosition(d,false);
            helper.assertTrue(p.x()>=-13&&p.x()<=125&&p.z()>=70&&p.z()<=170,"An accepted curve cannot exceed the surveyed water hull envelope");
        }
        var blocked=WaterwayPlan.survey(facilities,(x,z,y)->x>=-16&&x<=128&&z>=67&&z<=173&&(z<110||z>120));
        helper.assertTrue(blocked.connections().isEmpty(),"Compact native turns must still reject a solid dry barrier across the entire inlet");
        helper.succeed();
    }
    private static InfrastructurePlan plan(List<InfrastructurePlan.Facility> facilities)throws Exception{
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
        return (InfrastructurePlan)constructor.newInstance(11L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
    }
}
