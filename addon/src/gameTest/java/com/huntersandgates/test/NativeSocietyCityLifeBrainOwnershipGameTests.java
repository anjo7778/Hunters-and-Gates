package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.NativeRoadNavigation;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.worldgen.provider.CityGenerationProvider.Retail;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored original-biography publication component. This does not qualify
 * autonomous employment, movement, wages or a separate-process daily schedule. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCityLifeBrainOwnershipGameTests {
    private NativeSocietyCityLifeBrainOwnershipGameTests(){}
    /** Authored typed receipts exercise the actual binding guard. No native
     * building commission, autonomous commute or production is credited here. */
    @GameTest(template="empty",batch="huntersgates_native_home_brain",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+40)
    public static void registeredNativeHomeBindsOnlyItsOriginalCommuterBrain(GameTestHelper h)throws Exception{
        NativeSocietyCityLifeGameTests.whenResidenceReady(h,(fixture,observer)->{
            var level=fixture.level;
            var binding=new CityProviderBinding("huntersgates:cityworld","pinned-test",9,"minecraft:overworld","c".repeat(64));
            var root=InfrastructurePlan.nativeStorefrontBase(9,"a".repeat(64),binding);
            var beds=new ArrayList<NativeBuildingUse.Bed>();
            for(int z:List.of(5,10))beds.add(new NativeBuildingUse.Bed(
                    new NativeBuildingUse.Fixture(new BlockPos(5,70,z),"minecraft:red_bed","b".repeat(64)),
                    new NativeBuildingUse.Fixture(new BlockPos(4,70,z),"minecraft:red_bed","b".repeat(64)),Direction.EAST));
            var home=endpoint(binding,0,new NativeBuildingUse.Home(1,"",beds));
            var work=endpoint(binding,2,null);var plan=root.withStorefronts(List.of(home,work));
            var city=new CityLifeState();h.assertTrue(city.bind(root.fingerprint()),"The original native root binds once");
            for(var f:plan.facilities())h.assertTrue(city.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address()),
                    "The existing original property/household/business owners register each typed receipt once");
            var person=city.civilians().stream().filter(p->p.job()==CityLifeState.Job.CLERK).findFirst().orElseThrow();
            h.assertTrue(city.employ(person.id(),work.facilityId()),"An existing native resident owns its original employer");
            var configure=CityLifeService.class.getDeclaredMethod("configureNativeRoutine",net.minecraft.server.level.ServerLevel.class,
                    CityLifeState.class,CityLifeState.Civilian.class,Villager.class,InfrastructurePlan.class);configure.setAccessible(true);
            var body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"The original native view candidate exists");
            try{
                body.setUUID(person.id());body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                body.setPos(Vec3.atBottomCenterOf(fixture.apartment.entrance()));
                var position=body.position();var source=CityLifeCodec.encode(city);
                var nomination=GlobalPos.of(level.dimension(),fixture.apartment.entrance());
                body.getBrain().setMemory(MemoryModuleType.POTENTIAL_JOB_SITE,nomination);var brain=body.getBrain();
                configure.invoke(null,level,city,person,body,root);
                h.assertTrue(body.getBrain()==brain&&brain.getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).isPresent(),
                        "The root without the registered native home cannot replace an original brain");
                configure.invoke(null,level,city,person,body,plan);
                h.assertTrue(body.getBrain()==brain&&brain.getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).isEmpty()
                                &&brain.getMemory(MemoryModuleType.JOB_SITE).isEmpty()&&!body.isNoAi()&&!body.isNoGravity()
                                &&!body.noPhysics&&body.position().equals(position),
                        "Only the typed registered native commuter releases vanilla job competition without relocation or disabled physics");
                configure.invoke(null,level,city,person,body,plan);
                h.assertTrue(body.getBrain()==brain&&source.equals(CityLifeCodec.encode(city)),
                        "Repeated native binding retains its same brain and every original economic owner");
            }finally{body.discard();}
        });
    }
    private static NativeStorefrontEndpoint endpoint(CityProviderBinding binding,int chunk,NativeBuildingUse use){
        int x=chunk*16+2;var columns=new ArrayList<NativeParkingEndpoint.Column>();
        for(int px=x-1;px>=chunk*16-1;px--)columns.add(new NativeParkingEndpoint.Column(px,8,1120,"b".repeat(64)));
        return new NativeStorefrontEndpoint(NativeRoadNavigation.providerFingerprint(binding),"native/lot/"+chunk+"/0",
                "native/district/0/0",chunk,0,69,new SiteKey(0,0),use==null?new Retail("CORNER_SHOP","GREENGROCER"):null,
                new BlockPos(x,70,8),Direction.WEST,"b".repeat(64),
                new NativeParkingEndpoint.Column(x+1,8,1120,"b".repeat(64)),columns,null,use);
    }

    @GameTest(template="empty",batch="huntersgates_citylife_joined_brain",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+40)
    public static void nativeJoinedCityLifeViewRetainsItsOriginalScheduleAndBrain(GameTestHelper helper)throws Exception{
        NativeSocietyCityLifeGameTests.whenResidenceReady(helper,(fixture,observer)->{
            var person=fixture.state.civilians().stream().findFirst().orElseThrow();
            var level=fixture.level;var source=CityLifeCodec.encode(fixture.state);
            var at=fixture.apartment.entrance();var memory=GlobalPos.of(level.dimension(),at);
            Villager owned=null,unmanaged=null;
            try{
                helper.assertTrue(level.getEntity(person.id())==null,"The original ready biography has no competing native view");
                owned=EntityType.VILLAGER.create(level);unmanaged=EntityType.VILLAGER.create(level);
                helper.assertTrue(owned!=null&&unmanaged!=null,"Two original native body candidates are available");
                owned.setUUID(person.id());owned.setPersistenceRequired();owned.setPos(Vec3.atBottomCenterOf(at));
                owned.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                owned.getBrain().setMemory(MemoryModuleType.POTENTIAL_JOB_SITE,memory);
                helper.assertTrue(owned.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).isPresent(),
                        "The actual initial view contains a competing vanilla job nomination before publication");
                helper.assertTrue(level.addFreshEntity(owned),"The same original resident receives its normal native publication");
                CityLifeService.joined(level,owned);
                helper.assertTrue(level.getEntity(person.id())==owned&&owned.isAlive()&&!owned.isNoAi()
                                &&!owned.isNoGravity()&&!owned.noPhysics&&!owned.isPassenger()
                                &&owned.position().equals(Vec3.atBottomCenterOf(at))
                                &&owned.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).orElseThrow().equals(memory),
                        "An original legacy-city resident retains its native job nomination, AI, gravity, position and identity");
                var brain=owned.getBrain();CityLifeService.joined(level,owned);
                helper.assertTrue(owned.getBrain()==brain&&source.equals(CityLifeCodec.encode(fixture.state)),
                        "Repeated original publication observations preserve the original brain and every economic owner");
                unmanaged.getBrain().setMemory(MemoryModuleType.POTENTIAL_JOB_SITE,memory);
                var ordinaryBrain=unmanaged.getBrain();CityLifeService.joined(level,unmanaged);
                helper.assertTrue(unmanaged.getBrain()==ordinaryBrain
                                &&unmanaged.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).orElseThrow().equals(memory)
                                &&source.equals(CityLifeCodec.encode(fixture.state)),
                        "An ordinary unowned villager keeps its original job nomination without changing the city");
            }finally{
                if(owned!=null)owned.discard();if(unmanaged!=null)unmanaged.discard();
            }
        });
    }
}
