package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit native annex fixture: original production road/building writers
 * supply the blocks and receipts. This proves loaded land admission and
 * ownership, not a full generated-world journey or completed district. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGrowthAdmissionGameTests {
    private NativeSocietyGrowthAdmissionGameTests(){}

    @GameTest(template="empty",batch="huntersgates_growth_native_admission",timeoutTicks=600)
    public static void nativeRoadProofAndOccupiedLandGateTheExactUnfundedReservation(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            long gold=f.state.totalGold();int people=f.state.civilians().size();
            h.assertTrue(InfrastructureGrowthPlanner.admissible(f.level,f.plan,f.proposal),
                    "Actual completed native pavement, a commissioned original workshop and clear supported soil admit the exact proposal");
            var frontage=f.proposal.frontage();var roadChunk=f.level.getChunk(frontage.getX()>>4,frontage.getZ()>>4);
            String proof=roadChunk.getData(RoadConstructionServer.CHUNK_PROOF);roadChunk.removeData(RoadConstructionServer.CHUNK_PROOF);
            h.assertTrue(!InfrastructureGrowthPlanner.admissible(f.level,f.plan,f.proposal),"A geometry hint without its loaded native road proof reserves nothing");
            roadChunk.setData(RoadConstructionServer.CHUNK_PROOF,proof);
            var pavement=frontage.below();var original=f.level.getBlockState(pavement);f.level.setBlock(pavement,Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(!InfrastructureGrowthPlanner.admissible(f.level,f.plan,f.proposal),"Historical completion cannot hide a missing native approach surface");
            f.level.setBlock(pavement,original,18);
            var obstacle=f.proposal.facility().entrance().relative(Direction.EAST,4);
            f.level.setBlock(obstacle,Blocks.CHEST.defaultBlockState(),18);var chest=(ChestBlockEntity)f.level.getBlockEntity(obstacle);chest.setItem(0,new ItemStack(Items.EMERALD,3));
            h.assertTrue(InfrastructureServer.reserveLoaded(f.level,f.proposal).isEmpty()&&f.saved.plan().growthReservations().isEmpty()
                    &&f.level.getBlockEntity(obstacle)==chest&&chest.getItem(0).getCount()==3,
                    "An occupied site and its real inventory survive failed land admission without any reservation");
            chest.clearContent();f.level.setBlock(obstacle,Blocks.AIR.defaultBlockState(),18);
            var lot=f.proposal.facility();var box=lot.footprint();
            var volume=new net.minecraft.world.phys.AABB(box.minX(),lot.minimumY(),box.minZ(),box.maxX()+1,lot.maximumY()+1,box.maxZ()+1);
            // This owned body is component setup, not evidence that a journey
            // occupant was moved or removed to make its site available.
            try(var occupant=TestHunters.unawakened(h)) {
                occupant.player.setPos(box.minX()+4.5,lot.groundY(),box.maxZ()+1+occupant.player.getBbWidth()/2.0-.05);
                f.level.addNewPlayer(occupant.player);
                h.assertTrue(f.level.getEntity(occupant.player.getUUID())==occupant.player&&occupant.player.isAlive()
                        &&!volume.contains(occupant.player.position())&&volume.intersects(occupant.player.getBoundingBox())
                        &&f.level.getEntities((net.minecraft.world.entity.Entity)null,volume,
                                entity->entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith()).contains(occupant.player),
                        "The original native query observes the exact living control body whose center is outside but bounding box intersects the lot");
                h.assertTrue(!InfrastructureGrowthPlanner.admissible(f.level,f.plan,f.proposal)
                        &&InfrastructureServer.reserveLoaded(f.level,f.proposal).isEmpty()&&f.saved.plan().growthReservations().isEmpty()
                        &&f.state.totalGold()==gold&&f.state.civilians().size()==people,
                        "An actual living body holds the original land guard without reserving land or changing city money or population");
            }
            h.assertTrue(InfrastructureGrowthPlanner.admissible(f.level,f.plan,f.proposal),
                    "Removing only the owned component body restores original land admissibility with the same geometry and road proof");
            var committed=InfrastructureServer.reserveLoaded(f.level,f.proposal);
            h.assertTrue(committed.filter(f.proposal::equals).isPresent()&&f.saved.plan().generationPlan().fingerprint().equals(f.plan.fingerprint())
                    &&f.saved.plan().growthReservations().equals(List.of(f.proposal))
                    &&f.state.totalGold()==gold&&f.state.civilians().size()==people&&f.state.property(f.proposal.facility().id())==null,
                    "The exact reservation adds only durable land identity; economy, population and property retain their original owners");
            var steps=DevelopmentBlueprint.steps(lot);
            h.assertTrue(!f.saved.ready(lot.id())&&f.level.getBlockState(steps.getFirst().position()).isAir()
                    &&InfrastructureGeneration.developmentClear(f.level,lot,steps,0)
                    &&InfrastructureServer.reserveLoaded(f.level,f.proposal).isEmpty(),
                    "The real clear lot retains zero paid progress and cannot acquire duplicate reservations or readiness");
            var copy=InfrastructureSavedData.load(f.saved.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
            h.assertTrue(copy.healthy()&&copy.plan().growthReservations().equals(List.of(f.proposal))&&!copy.ready(lot.id())
                    &&roadChunk.getData(RoadConstructionServer.CHUNK_PROOF).equals(proof),
                    "Native save/reload preserves the one unbuilt reservation without changing its existing road proof");
            h.assertTrue(InfrastructureGrowthPlanner.pedestrianPath(f.level,f.proposal).isEmpty(),
                    "An unpaid empty walk-up cannot advertise a physical last-mile path");
            // One explicitly declared physical floor cell tests only the
            // read-only path authority; it is not credited as paid progress.
            var stepUp=lot.entrance().below();f.level.setBlock(stepUp,ModernFacilityTemplates.block(lot,stepUp.getX(),stepUp.getY(),stepUp.getZ()),18);
            var path=InfrastructureGrowthPlanner.pedestrianPath(f.level,f.proposal).orElseThrow();
            h.assertTrue(path.size()<=192&&path.getFirst().equals(f.plan.repairSupplier().orElseThrow().entrance())&&path.getLast().equals(lot.entrance()),
                    "The last mile uses the original anchor, existing loaded road and real one-block walk-up");
            for(int i=1;i<path.size();i++){
                var a=path.get(i-1);var b=path.get(i);
                h.assertTrue(Math.abs(a.getX()-b.getX())+Math.abs(a.getZ()-b.getZ())==1&&Math.abs(a.getY()-b.getY())<=1,
                        "No path segment jumps over unproven terrain or relocates a traveler");
            }
            f.level.setBlock(pavement,Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(InfrastructureGrowthPlanner.pedestrianPath(f.level,f.proposal).isEmpty(),"Real damage still holds the observed last-mile path");
            f.level.setBlock(pavement,original,18);f.level.setBlock(stepUp,Blocks.AIR.defaultBlockState(),18);
        }
        h.succeed();
    }

    static final class Fixture implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;final CityLifeState state;
        final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        final Map<ChunkPos,String> infrastructureProofs=new LinkedHashMap<>(),roadProofs=new LinkedHashMap<>();
        Map<ServerLevel,Object> cityActive,roadActive,furnitureActive;Object oldCity,oldRoad,oldFurniture;
        InfrastructurePlan plan;InfrastructureSavedData saved;RoadConstructionPlan road;InfrastructurePlan.GrowthReservation proposal;
        Fixture(GameTestHelper h)throws Exception{this(h,-39,false);}
        /** The long automatic journey declares its original apartment and a
         * nearer empty soil window before any native body is published. The
         * existing admission/walking/transfer component geometry is unchanged. */
        Fixture(GameTestHelper h,int annexMinZOffset,boolean apartment)throws Exception{
            original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            try{
                var countries=CountryServer.data(level.getServer()).state().countries();var country=countries.getFirst();
                var terrain=CityTerrainSurvey.survey(level.getSeed(),countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
                var cities=CitySitePlan.of(level.getSeed(),terrain.countries());
                int x=country.bounds().minX()+192,z=country.bounds().minZ()+192;var site=new SiteKey(country.id(),0);
                var rows=new ArrayList<InfrastructurePlan.Facility>();
                var supplier=facility(site,FacilityKind.WORKSHOP,x,z,InfrastructurePlan.CONSTRUCTION_SUPPLIER_TEMPLATE_POLICY);rows.add(supplier);
                int offset=160;
                for(var kind:List.of(FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT,FacilityKind.SHOP,FacilityKind.HOUSE)){
                    rows.add(facility(site,kind,x+offset,z,InfrastructurePlan.HOUSING_TEMPLATE_POLICY));offset+=80;
                }
                if(apartment)rows.add(facility(site,FacilityKind.APARTMENT,x+offset,z,InfrastructurePlan.TEMPLATE_POLICY));
                String graph=InfrastructurePlan.hash("declared-growth-native-road-graph");
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                plan=(InfrastructurePlan)constructor.newInstance(level.getSeed(),cities.fingerprint(),graph,rows,List.of(),List.of());
                saved=InfrastructureSavedData.create(plan);state.bind(plan.fingerprint());original.active.put(level,saved);
                state.registerFacility(supplier.id(),supplier.kind().name(),supplier.countryId(),supplier.cityId(),supplier.address());
                var geometryType=Class.forName("com.huntersandgates.worldgen.WorldCityServer$ActivePlan");
                var geometryConstructor=geometryType.getDeclaredConstructor(CitySitePlan.class,CityTerrainSurvey.Result.class,CityTerrainSampler.Diagnostics.class);geometryConstructor.setAccessible(true);
                cityActive=map(WorldCityServer.class,"PLANS");oldCity=cityActive.put(level,geometryConstructor.newInstance(cities,terrain,null));
                int roadX=supplier.entrance().getX();
                var vertices=List.of(new RoadConstructionPlan.Vertex(new Point(roadX,z-80),144),new RoadConstructionPlan.Vertex(new Point(roadX,z),144));
                var spur=new RoadConstructionPlan.AccessSpur(supplier.id(),site,new Point(roadX,z),71,List.of(new Point(roadX,z-80),new Point(roadX,z)));
                var unsigned=new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,graph,cities.fingerprint(),terrain.fingerprint(),
                        new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY,RoadConstructionPlan.MIN_SURVEY_CELL),
                        List.of(spur),List.of(),List.of(),List.of(),vertices,List.of(new RoadConstructionPlan.Span(0,1)),"");
                var signed=new RoadConstructionPlan.Snapshot(unsigned.policy(),unsigned.graph(),unsigned.geometry(),unsigned.terrain(),unsigned.surveyPolicy(),
                        unsigned.access(),unsigned.streets(),unsigned.samples(),unsigned.cityGrades(),unsigned.vertices(),unsigned.spans(),RoadConstructionPlan.fingerprint(unsigned));
                var roadConstructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);roadConstructor.setAccessible(true);
                road=(RoadConstructionPlan)roadConstructor.newInstance(signed);
                var furnitureUnsigned=new RoadFurniturePlan.Snapshot(RoadFurniturePlan.POLICY,road.fingerprint(),plan.fingerprint(),Map.of(),List.of(),List.of(),"");
                var furnitureSigned=new RoadFurniturePlan.Snapshot(furnitureUnsigned.policy(),furnitureUnsigned.road(),furnitureUnsigned.infrastructure(),
                        furnitureUnsigned.labels(),furnitureUnsigned.signals(),furnitureUnsigned.signs(),RoadFurniturePlan.fingerprint(furnitureUnsigned));
                var furnitureConstructor=RoadFurniturePlan.class.getDeclaredConstructor(RoadFurniturePlan.Snapshot.class);furnitureConstructor.setAccessible(true);
                var furniture=(RoadFurniturePlan)furnitureConstructor.newInstance(furnitureSigned);var roadSaved=RoadConstructionSavedData.create(road,furniture);
                furnitureActive=map(RoadFurnitureServer.class,"ACTIVE");oldFurniture=furnitureActive.get(level);RoadFurnitureServer.initialize(level,road,furniture);
                var activeType=Class.forName("com.huntersandgates.transport.roads.RoadConstructionServer$Active");
                var activeConstructor=activeType.getDeclaredConstructor(RoadConstructionPlan.class,RoadConstructionSavedData.class,RoadConstructionServer.Diagnostics.class,RoadSurfacePalette.class);activeConstructor.setAccessible(true);
                roadActive=map(RoadConstructionServer.class,"ACTIVE");oldRoad=roadActive.put(level,activeConstructor.newInstance(road,roadSaved,new RoadConstructionServer.Diagnostics(false,0,0),RoadSurfacePalette.legacy()));
                var chunkFactory=InfrastructureConstructionGameTests.class.getDeclaredMethod("chunk",GameTestHelper.class,ChunkPos.class,int.class);chunkFactory.setAccessible(true);
                var sb=supplier.footprint();
                for(int cz=sb.minZ()>>4;cz<=sb.maxZ()>>4;cz++)for(int cx=sb.minX()>>4;cx<=sb.maxX()>>4;cx++){
                    var position=new ChunkPos(cx,cz);var proto=(ProtoChunk)chunkFactory.invoke(null,h,position,60);InfrastructureGeneration.build(proto,plan);
                    var live=level.getChunk(cx,cz);infrastructureProofs.put(position,live.hasData(InfrastructureServer.CHUNK_PROOF)?live.getData(InfrastructureServer.CHUNK_PROOF):null);
                    for(int zz=Math.max(sb.minZ(),position.getMinBlockZ());zz<=Math.min(sb.maxZ(),position.getMaxBlockZ());zz++)
                        for(int xx=Math.max(sb.minX(),position.getMinBlockX());xx<=Math.min(sb.maxX(),position.getMaxBlockX());xx++)
                            for(int y=60;y<=supplier.maximumY();y++){var p=new BlockPos(xx,y,zz);put(p,proto.getBlockState(p));}
                    live.setData(InfrastructureServer.CHUNK_PROOF,proto.getData(InfrastructureServer.CHUNK_PROOF));saved.markComplete(cx,cz);
                }
                for(int cz=(z-88)>>4;cz<=z>>4;cz++)for(int cx=(roadX-8)>>4;cx<=(roadX+8)>>4;cx++){
                    var position=new ChunkPos(cx,cz);if(!road.reservesChunk(cx,cz))continue;
                    // The annex requires an at-grade original shoulder. A
                    // terrain top of 60 under this floor at 71 correctly
                    // produces a bridge with impassable protective shoulders.
                    var proto=(ProtoChunk)chunkFactory.invoke(null,h,position,71);var built=RoadConstruction.build(proto,road);
                    h.assertTrue(built.bridgeColumns()==0&&built.tunnelColumns()==0,
                            "Declared at-grade terrain lets the original native road writer supply an open shoulder without a bridge or tunnel barrier");
                    RoadFurnitureGeneration.build(proto,road,furniture,level.registryAccess());
                    var live=level.getChunk(cx,cz);roadProofs.put(position,live.hasData(RoadConstructionServer.CHUNK_PROOF)?live.getData(RoadConstructionServer.CHUNK_PROOF):null);
                    for(int zz=position.getMinBlockZ();zz<=position.getMaxBlockZ();zz++)for(int xx=position.getMinBlockX();xx<=position.getMaxBlockX();xx++)
                        if(road.surface(xx,zz).isPresent())for(int y=60;y<=79;y++){var p=new BlockPos(xx,y,zz);put(p,proto.getBlockState(p));}
                    live.setData(RoadConstructionServer.CHUNK_PROOF,road.fingerprint());roadSaved.markComplete(cx,cz,road);
                }
                var box=new InfrastructurePlan.Footprint(roadX+8,z+annexMinZOffset,roadX+23,z+annexMinZOffset+15);
                var target=new InfrastructurePlan.Facility("f/"+site.countryId()+"/0/shop/1",site,FacilityKind.SHOP,box,72,Direction.WEST,
                        InfrastructurePlan.EXTENSION_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.SHOP,box,72));
                proposal=new InfrastructurePlan.GrowthReservation(target,supplier.id(),supplier.id(),target.entrance().relative(target.facing(),2).below(),road.fingerprint());
                for(int zz=box.minZ();zz<=box.maxZ();zz++)for(int xx=box.minX();xx<=box.maxX();xx++){
                    level.getChunk(xx>>4,zz>>4);put(new BlockPos(xx,71,zz),Blocks.DIRT.defaultBlockState());
                    for(int y=72;y<=target.maximumY();y++)put(new BlockPos(xx,y,zz),Blocks.AIR.defaultBlockState());
                }
            }catch(Exception|Error failure){close();throw failure;}
        }
        private static InfrastructurePlan.Facility facility(SiteKey site,FacilityKind kind,int x,int z,String policy){
            var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
            return new InfrastructurePlan.Facility("f/"+site.countryId()+"/"+site.cityId()+"/"+kind.name().toLowerCase(Locale.ROOT)+"/0",site,kind,box,71,Direction.NORTH,policy,InfrastructurePlan.rooms(kind,box,71));
        }
        void put(BlockPos p,BlockState block){
            if(!blocks.containsKey(p)){if(level.getBlockEntity(p)!=null)throw new IllegalStateException("Native fixture cannot replace an existing inventory");blocks.put(p,level.getBlockState(p));}
            level.setBlock(p,block,18);
        }
        @SuppressWarnings("unchecked") private static Map<ServerLevel,Object> map(Class<?> type,String name)throws Exception{
            var field=type.getDeclaredField(name);field.setAccessible(true);return (Map<ServerLevel,Object>)field.get(null);
        }
        @Override public void close(){
            var reverse=new ArrayList<>(blocks.entrySet());java.util.Collections.reverse(reverse);for(var entry:reverse)level.setBlock(entry.getKey(),entry.getValue(),18);
            infrastructureProofs.forEach((p,proof)->{var chunk=level.getChunkSource().getChunkNow(p.x,p.z);if(chunk!=null){if(proof==null)chunk.removeData(InfrastructureServer.CHUNK_PROOF);else chunk.setData(InfrastructureServer.CHUNK_PROOF,proof);}});
            roadProofs.forEach((p,proof)->{var chunk=level.getChunkSource().getChunkNow(p.x,p.z);if(chunk!=null){if(proof==null)chunk.removeData(RoadConstructionServer.CHUNK_PROOF);else chunk.setData(RoadConstructionServer.CHUNK_PROOF,proof);}});
            if(cityActive!=null){cityActive.remove(level);if(oldCity!=null)cityActive.put(level,oldCity);}
            if(roadActive!=null){roadActive.remove(level);if(oldRoad!=null)roadActive.put(level,oldRoad);}
            if(furnitureActive!=null){furnitureActive.remove(level);if(oldFurniture!=null)furnitureActive.put(level,oldFurniture);}
            original.close();
        }
    }
}
