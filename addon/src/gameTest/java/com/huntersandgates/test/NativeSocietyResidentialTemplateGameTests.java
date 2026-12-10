package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.ResidentialFixtures;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native authored-layout and pathfinding components. Explicitly placed
 * fixtures do not certify natural world generation or completed NPC travel. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyResidentialTemplateGameTests {
    private static final String BATCH="huntersgates_citylife";
    private NativeSocietyResidentialTemplateGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void apartmentBedsAndEmptyStorageHaveNativeRoutesThroughEveryFloor(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true)){
            var old=fixture.apartment;
            var apartment=new InfrastructurePlan.Facility(old.id(),old.site(),old.kind(),old.footprint(),old.groundY(),old.facing(),
                    InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY,old.rooms());
            var units=ResidentialFixtures.units(apartment);var level=fixture.level;var box=apartment.footprint();
            helper.assertTrue(units.size()==12&&units.stream().allMatch(u->u.beds().size()==2&&u.storage().size()==1),
                    "The existing twelve two-adult households each have an authored unit");
            int nativeHeads=0;
            for(int y=apartment.groundY();y<=apartment.groundY()+16;y++)for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++){
                var block=ModernFacilityTemplates.block(apartment,x,y,z);
                level.setBlock(new BlockPos(x,y,z),block,18);
                if(block.getBlock() instanceof BedBlock&&block.getValue(BedBlock.PART)==BedPart.HEAD)nativeHeads++;
            }
            helper.assertTrue(nativeHeads==24,"All rendered head blocks are counted independently of unit declarations");
            var walker=EntityType.VILLAGER.create(level);helper.assertTrue(walker!=null,"Native villager navigation is available");
            walker.setNoAi(true);walker.setOnGround(true);
            var heads=new HashSet<BlockPos>();var lockers=new HashSet<BlockPos>();
            try{
                for(var unit:units){
                    int y=unit.room().minY();
                    helper.assertTrue(unit.index()>=0&&unit.index()<12,"Stable unit index stays within the registered cohort");
                    for(var head:unit.beds()){
                        var state=level.getBlockState(head);var foot=head.north();
                        helper.assertTrue(heads.add(head)&&state.getBlock() instanceof BedBlock&&state.getValue(BedBlock.PART)==BedPart.HEAD
                                &&state.getValue(BedBlock.FACING)==Direction.SOUTH&&level.getBlockState(foot).is(state.getBlock())
                                &&level.getBlockState(foot).getValue(BedBlock.PART)==BedPart.FOOT
                                &&unit.room().bounds().contains(Vec3.atCenterOf(head)),"Each assignment names one distinct complete native bed inside its unit");
                        var beside=head.south();walker.getNavigation().stop();
                        walker.setPos(box.minX()+15.5,y,box.minZ()+15.5);walker.setOnGround(true);
                        helper.assertTrue(exact(walker.getNavigation().createPath(beside,0),beside),
                                "The native navigator reaches unit "+unit.index()+" bedside from its shared floor hall");
                    }
                    for(var locker:unit.storage())helper.assertTrue(lockers.add(locker)
                            &&level.getBlockEntity(locker) instanceof BarrelBlockEntity barrel&&barrel.isEmpty(),
                            "Each household has a distinct real empty native container");
                }
                for(int floor=0;floor<2;floor++){
                    var start=new BlockPos(box.minX()+26,apartment.groundY()+floor*5+1,box.minZ()+3);
                    var landing=start.offset(0,5,6);walker.getNavigation().stop();
                    walker.setPos(Vec3.atBottomCenterOf(start));walker.setOnGround(true);
                    helper.assertTrue(exact(walker.getNavigation().createPath(landing,0),landing),
                            "The unchanged native staircase still joins floors "+floor+" and "+(floor+1));
                }
            }finally{walker.discard();}
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void legacyHomesKeepOnlyTheirRealBedsAndFreshPolicySurvivesNativeSave(GameTestHelper helper)throws Exception{
        for(var kind:List.of(FacilityKind.APARTMENT,FacilityKind.HOUSE,FacilityKind.HOTEL,FacilityKind.PENTHOUSE,FacilityKind.MANSION,FacilityKind.ISLAND_ESTATE)){
            var legacy=facility(kind,InfrastructurePlan.TEMPLATE_POLICY);
            var units=ResidentialFixtures.units(legacy);
            helper.assertTrue(units.size()==(kind==FacilityKind.PENTHOUSE?2:kind.floors())&&units.stream().allMatch(u->u.beds().size()==1),
                    "Saved legacy "+kind+" exposes its physical capacity without inventing beds");
            for(var unit:units)for(var head:unit.beds()){
                var state=ModernFacilityTemplates.block(legacy,head.getX(),head.getY(),head.getZ());
                helper.assertTrue(state.getBlock() instanceof BedBlock&&state.getValue(BedBlock.PART)==BedPart.HEAD,
                        "Legacy positions still match their unchanged template, including private upper floors and island offsets");
            }
        }
        var oldHouse=facility(FacilityKind.HOUSE,InfrastructurePlan.TEMPLATE_POLICY);
        var infill=facility(FacilityKind.HOUSE,InfrastructurePlan.HOUSING_TEMPLATE_POLICY);
        var fresh=facility(FacilityKind.HOUSE,InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY);
        helper.assertTrue(ResidentialFixtures.units(fresh).getFirst().beds().size()==2
                &&ResidentialFixtures.units(infill).getFirst().beds().size()==1
                &&ModernFacilityTemplates.block(oldHouse,-88,81,-57).isAir()
                &&ModernFacilityTemplates.block(infill,-88,81,-57).isAir(),"Only the fresh house gets its second native bed");
        for(var head:ResidentialFixtures.units(fresh).getFirst().beds())helper.assertTrue(
                ModernFacilityTemplates.block(fresh,head.getX(),head.getY(),head.getZ()).getValue(BedBlock.PART)==BedPart.HEAD,
                "Both fresh-house member positions name real bed heads");
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
        constructor.setAccessible(true);
        var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(fresh),List.of(),List.of());
        var checkpoint=InfrastructureSavedData.create(plan);
        var loaded=InfrastructureSavedData.load(checkpoint.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
        helper.assertTrue(loaded.healthy()&&loaded.plan().fingerprint().equals(plan.fingerprint())
                &&loaded.plan().facilities().equals(plan.facilities())
                &&ResidentialFixtures.units(loaded.plan().facilities().getFirst()).equals(ResidentialFixtures.units(fresh)),
                "The original native infrastructure save preserves exact v6 policy, rooms and derived unit assignments");
        helper.succeed();
    }

    private static InfrastructurePlan.Facility facility(FacilityKind kind,String policy){
        var box=new InfrastructurePlan.Footprint(-96,-64,-96+kind.width()-1,-64+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,80,
                Direction.NORTH,policy,InfrastructurePlan.rooms(kind,box,80));
    }
    private static boolean exact(Path path,BlockPos target){
        return path!=null&&path.canReach()&&path.getTarget().equals(target)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(target);
    }
}
