package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Two declared native cohorts exercise the existing owners concurrently.
 * Endpoint blocks, finite inputs and worker positions are fixture setup;
 * these components do not claim generated geometry or complete journeys. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMultiCityDevelopmentGameTests {
    private static final String BATCH="huntersgates_multi_city_development";
    private NativeSocietyMultiCityDevelopmentGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void independentCityConstructionKeepsLocalAdmissionWorkersAndCarriedStock(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            CityDevelopment.advance(f.level,f.state,1);
            h.assertTrue(f.state.developments().isEmpty(),"Ready reserved lots do not create retail demand");
            f.fundRetailDemand(h,0);f.fundRetailDemand(h,1);
            var first=f.site(0,FacilityKind.SHOP);var second=f.site(1,FacilityKind.SHOP);
            var blocked=DevelopmentBlueprint.steps(first).getFirst().position();
            f.level.setBlock(blocked,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
            var cisterns=MunicipalWaterFixtures.cells(f.site(1,FacilityKind.GOVERNMENT)).stream()
                    .filter(c->c.block()==Blocks.WATER_CAULDRON).toList();
            var originalWater=cisterns.stream().map(c->f.level.getBlockState(c.position())).toList();
            for(var c:cisterns)f.level.setBlock(c.position(),Blocks.WATER_CAULDRON.defaultBlockState()
                    .setValue(LayeredCauldronBlock.LEVEL,1),18);
            long total=f.state.totalGold(),treasury=f.state.publicBalance(0);
            CityDevelopment.advance(f.level,f.state,3);
            h.assertTrue(f.state.developments().isEmpty()&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==total,
                    "Foreign construction in one city and insufficient local water in the other reserve no money");
            f.level.setBlock(blocked,Blocks.AIR.defaultBlockState(),18);
            CityDevelopment.advance(f.level,f.state,3);
            var a=f.state.development(first.id());
            h.assertTrue(a!=null&&f.state.development(second.id())==null&&a.worker().equals(f.worker(0).id()),
                    "The clear city's original engineer starts while another city's low supply holds its own project");
            h.assertTrue(f.state.publicBalance(0)==treasury-a.escrow()&&f.state.totalGold()==total,
                    "Only the admitted local project owns committed treasury money");
            for(int i=0;i<cisterns.size();i++)f.level.setBlock(cisterns.get(i).position(),originalWater.get(i),18);
            CityDevelopment.advance(f.level,f.state,3);
            var b=f.state.development(second.id());
            h.assertTrue(b!=null&&b.worker().equals(f.worker(1).id())&&!a.worker().equals(b.worker())
                    &&a.supplier().equals(f.site(0,FacilityKind.WORKSHOP).id())
                    &&b.supplier().equals(f.site(1,FacilityKind.WORKSHOP).id()),
                    "Each admitted city keeps its own original employee and native workshop");
            long committed=a.escrow()+b.escrow();CityDevelopment.advance(f.level,f.state,3);
            h.assertTrue(f.state.developments().size()==2&&f.state.publicBalance(0)==treasury-committed&&f.state.totalGold()==total,
                    "Repeated scheduling cannot duplicate either commitment");
            for(int city=0;city<2;city++){
                var source=f.site(city,FacilityKind.WORKSHOP);var target=f.site(city,FacilityKind.SHOP);
                var project=f.state.development(target.id());var step=DevelopmentBlueprint.steps(target).getFirst();
                var barrel=f.stock(city);barrel.setItem(0,new ItemStack(step.item(),2));
                var point=MunicipalRepairSupply.locker(source);var body=f.body(f.worker(city),point.offset(2,0,0));
                f.physical(f.worker(city),body);
                h.assertTrue(barrel.isEmpty()&&((Number)read(project,"cargoCount")).intValue()==2,
                        "Two declared native inputs leave only their own city's workshop for its existing worker");
                field(f.worker(city),"location",project.anchor());
                var work=step.position();body.moveTo(work.getX()+2.5,work.getY(),work.getZ()+.5,0,0);
                f.physical(f.worker(city),body);
                h.assertTrue(project.cursor()==1&&((Number)read(project,"cargoCount")).intValue()==1
                        &&f.level.getBlockState(work).is(step.cells().getFirst().state().getBlock()),
                        "Each actual local worker installs one paid native unit and retains its own second unit");
            }
            var restored=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            h.assertTrue(restored.developments().size()==2&&restored.totalGold()==total,
                    "Both original projects, paid progress and money survive the same Society save boundary");
            for(var project:restored.developments())h.assertTrue(project.cursor()==1
                    &&((Number)read(project,"cargoCount")).intValue()==1
                    &&project.supplier().equals(f.state.development(project.facility()).supplier()),
                    "Reload preserves exact material custody and source identity independently");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void twoCityHousingSettlesSeparateOriginalDeedsWithoutNewResidents(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            f.fundRetailDemand(h,0);f.fundRetailDemand(h,1);CityDevelopment.advance(f.level,f.state,3);
            for(int city=0;city<2;city++)f.declarePrefix(h,city,f.site(city,FacilityKind.SHOP));
            CityDevelopment.advance(f.level,f.state,3);
            h.assertTrue(f.state.developments().size()==2&&f.state.developments().stream().allMatch(DevelopmentProject::commissioned),
                    "Both finite paid shop fixtures commission under their own local supply");
            for(int city=0;city<2;city++){
                final int local=city;var family=f.state.households().stream().filter(x->{var home=f.state.property(x.home());
                    return home.city()==local&&!x.members().contains(home.owner().id());}).findFirst().orElseThrow();
                for(var id:family.members()){
                    var person=f.state.civilian(id);long transfer=6200-person.gold();
                    @SuppressWarnings("unchecked") var funds=(Map<Integer,Long>)read(f.state,"publicFunds");
                    funds.put(0,f.state.publicBalance(0)-transfer);field(person,"gold",person.gold()+transfer);
                }
            }
            long total=f.state.totalGold();int people=f.state.civilians().size();
            CityDevelopment.advance(f.level,f.state,4);
            h.assertTrue(f.state.housingReservations().size()==2&&f.state.developments().size()==4
                    &&f.state.housingReservations().stream().allMatch(r->r.heldGold()==12000)&&f.state.totalGold()==total,
                    "Two eligible original families reserve separate saved deeds and existing construction funds");
            for(int city=0;city<2;city++)f.declarePrefix(h,city,f.site(city,FacilityKind.HOUSE));
            CityDevelopment.advance(f.level,f.state,4);CityDevelopment.advance(f.level,f.state,4);
            h.assertTrue(f.state.developments().stream().allMatch(DevelopmentProject::commissioned)
                    &&f.state.housingReservations().stream().allMatch(r->r.purchased()&&!r.occupied()&&r.heldGold()==0)
                    &&f.state.totalGold()==total&&f.state.civilians().size()==people,
                    "Each completed house settles its original deed once without creating inhabitants or money");
            for(var reservation:f.state.housingReservations())h.assertTrue(reservation.members().stream()
                    .allMatch(id->f.state.civilian(id).home().equals(reservation.origin()))
                    &&f.state.property(reservation.facility()).guests().containsAll(reservation.members()),
                    "Local deeds preserve each original home until the same family's actual arrival");
            var restored=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            h.assertTrue(restored.housingReservations().size()==2&&restored.totalGold()==total
                    &&restored.housingReservations().stream().allMatch(HousingReservation::purchased),
                    "Independent completed deeds survive the existing strict Society codec");
        }h.succeed();
    }

    static final class Fixture implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;final CityLifeState state;final InfrastructurePlan plan;final InfrastructureSavedData saved;
        final List<Villager> bodies=new ArrayList<>();final List<Civilian> workers=new ArrayList<>();
        Fixture(GameTestHelper h)throws Exception{
            this(h,false);
        }
        Fixture(GameTestHelper h,boolean construction)throws Exception{
            original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            try{
                int x=1_300_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_300_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var facilities=new ArrayList<InfrastructurePlan.Facility>();
                for(int city=0;city<2;city++){
                    int dx=x+city*384;String policy=city==0?InfrastructurePlan.HOUSING_TEMPLATE_POLICY:InfrastructurePlan.GROWTH_TEMPLATE_POLICY;
                    facilities.add(facility(city,FacilityKind.GOVERNMENT,dx,z,policy));
                    facilities.add(facility(city,FacilityKind.WORKSHOP,dx+48,z,city==0?InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY:InfrastructurePlan.GROWTH_SUPPLIER_TEMPLATE_POLICY));
                    facilities.add(facility(city,FacilityKind.SHOP,dx+96,z,policy));
                    facilities.add(facility(city,FacilityKind.SUPERMARKET,dx+128,z,policy));
                    facilities.add(facility(city,FacilityKind.RESTAURANT,dx+176,z,policy));
                    facilities.add(facility(city,FacilityKind.APARTMENT,dx+208,z,InfrastructurePlan.TEMPLATE_POLICY));
                    facilities.add(facility(city,FacilityKind.HOUSE,dx+64,z+48,policy));
                }
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                var declared=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
                plan=construction?declared.withConstructionWorkshops():declared;
                saved=InfrastructureSavedData.create(plan);original.active.put(level,saved);state.bind(plan.fingerprint());state.density(0);
                for(var facility:plan.facilities()){
                    var b=facility.footprint();
                    for(int cx=Math.floorDiv(b.minX(),16);cx<=Math.floorDiv(b.maxX(),16);cx++)for(int cz=Math.floorDiv(b.minZ(),16);cz<=Math.floorDiv(b.maxZ(),16);cz++){level.getChunk(cx,cz);saved.markComplete(cx,cz);}
                    for(int px=b.minX();px<=b.maxX();px++)for(int pz=b.minZ();pz<=b.maxZ();pz++)for(int y=facility.minimumY();y<=facility.maximumY();y++)
                        level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(facility,px,y,pz),18);
                    if(!facility.municipalDevelopmentLot())state.registerFacility(facility.id(),facility.kind().name(),0,facility.cityId(),facility.address());
                }
                for(var person:state.civilians())field(person,"routine",Routine.SHELTERED);
                for(int city=0;city<2;city++){
                    final int local=city;var worker=state.civilians().stream().filter(c->c.city()==local&&c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED).findFirst().orElseThrow();
                    h.assertTrue(state.employ(worker.id(),site(city,FacilityKind.WORKSHOP).id()),"Existing local resident becomes the original workshop's engineer");
                    field(worker,"location",site(city,FacilityKind.WORKSHOP).id());field(worker,"routine",Routine.WORKING);workers.add(worker);
                }
            }catch(Exception|Error failure){close();throw failure;}
        }
        InfrastructurePlan.Facility site(int city,FacilityKind kind){return plan.facility("f/0/"+city+"/"+kind.name().toLowerCase(Locale.ROOT)+"/0").orElseThrow();}
        Civilian worker(int city){return workers.get(city);}
        BarrelBlockEntity stock(int city){return (BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(site(city,FacilityKind.WORKSHOP)));}
        void fundRetailDemand(GameTestHelper h,int city){int paid=0;for(var person:state.civilians())if(person.city()==city&&paid<16
                &&state.purchaseNecessities(person.id(),site(city,FacilityKind.SUPERMARKET).id(),2))paid++;
            h.assertTrue(paid==16,"Sixteen real transactions fund this city's own retail demand");}
        Villager body(Civilian worker,BlockPos point){var body=EntityType.VILLAGER.create(level);body.setUUID(worker.id());body.setNoAi(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            body.moveTo(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);level.addFreshEntity(body);bodies.add(body);return body;}
        void physical(Civilian worker,Villager body)throws Exception{var method=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,Civilian.class,Villager.class);method.setAccessible(true);method.invoke(null,level,state,worker,body);}
        void declarePrefix(GameTestHelper h,int city,InfrastructurePlan.Facility facility)throws Exception{
            var project=state.development(facility.id());var steps=DevelopmentBlueprint.steps(facility);var stock=stock(city);var company=state.business(site(city,FacilityKind.WORKSHOP).id());
            h.assertTrue(project!=null&&stock.isEmpty(),"Declared paid native prefix belongs to an existing local project and empty source");
            var inputs=new LinkedHashMap<Item,Integer>();for(int i=project.cursor();i<steps.size();i++)inputs.merge(steps.get(i).item(),1,Integer::sum);
            int slot=0;for(var entry:inputs.entrySet()){int left=entry.getValue();while(left>0){int count=Math.min(entry.getKey().getDefaultMaxStackSize(),left);
                h.assertTrue(slot<stock.getContainerSize(),"Finite declared construction inputs fit the original native barrel");stock.setItem(slot++,new ItemStack(entry.getKey(),count));left-=count;}}
            long total=state.totalGold();
            for(int i=project.cursor();i<steps.size();i++){
                var step=steps.get(i);boolean taken=false;for(int j=0;j<stock.getContainerSize();j++)if(stock.getItem(j).is(step.item())){taken=stock.removeItem(j,1).getCount()==1;break;}
                h.assertTrue(taken&&InfrastructureGeneration.placeDevelopmentStep(level,facility,step),"Declared paid prefix consumes one original native material per actual placement");
                field(project,"cursor",i+1);field(project,"escrow",project.escrow()-1);field(company,"cash",company.cash()+1);
            }
            stock.setChanged();h.assertTrue(stock.isEmpty()&&state.totalGold()==total,"Paid native fixture conserves every declared input and original gold");
        }
        @Override public void close(){for(var body:bodies)body.discard();original.close();}
    }
    private static InfrastructurePlan.Facility facility(int city,FacilityKind kind,int x,int z,String template){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/"+city+"/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,city),kind,box,80,Direction.NORTH,template,InfrastructurePlan.rooms(kind,box,80));
    }
    static Object read(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
