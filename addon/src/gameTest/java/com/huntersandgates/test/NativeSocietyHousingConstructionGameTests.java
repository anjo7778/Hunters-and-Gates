package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite native endpoint components: an explicitly authored paid prior shop,
 * existing household savings, and a paid construction prefix are fixture inputs.
 * They prove native units/custody/registration. They do not claim natural full
 * house construction, later household travel, occupancy or process restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyHousingConstructionGameTests {
    private static final String BATCH="huntersgates_housing_native_units";
    private NativeSocietyHousingConstructionGameTests(){}
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void attendedBedConsumesOneRealInputForBothOriginalNativeHalves(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,false)){
            long total=f.state.totalGold(),escrow=f.project.escrow(),provider=f.company.cash()+f.company.totalWages();int people=f.state.civilians().size();
            f.work();
            h.assertTrue(f.project.cursor()==f.prefix+1&&f.cargo()==0&&f.stock.isEmpty()&&f.project.escrow()==escrow-1
                    &&f.company.cash()+f.company.totalWages()==provider+1&&f.state.totalGold()==total,
                    "One physically attended bed step consumes its one actual carried bed and one existing labor coin");
            for(var cell:f.step.cells())h.assertTrue(DevelopmentBlueprint.matches(f.level.getBlockState(cell.position()),cell.state())
                    &&f.level.getBlockEntity(cell.position())!=null&&!f.level.getBlockEntity(cell.position()).isRemoved(),
                    "Both original native bed halves and their block entities survive notification");
            f.work();
            h.assertTrue(f.project.cursor()==f.prefix+1&&f.cargo()==0&&f.project.escrow()==escrow-1&&f.state.totalGold()==total
                    &&f.state.civilians().size()==people&&f.state.developments().size()==2&&f.state.development().commissioned()
                    &&InfrastructureServer.isReady(f.level,f.shop.id())&&!InfrastructureServer.isReady(f.level,f.target.id())
                    &&f.state.property(f.target.id())==null,"Repeat handling preserves the old shop and cannot register or populate the unfinished house");
            h.assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(f.state)).developments().size()==2,"Both original construction receipts survive strict save decoding");
        }h.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void foreignBedHeadRetainsOneInputWithoutFeeOrReplacementDemand(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,false)){
            boolean[] fired={false};long total=f.state.totalGold(),escrow=f.project.escrow(),provider=f.company.cash()+f.company.totalWages();
            var head=f.step.cells().getLast().position();
            Consumer<BlockEvent.NeighborNotifyEvent> listener=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.step.position())){
                    fired[0]=true;f.level.setBlock(head,Blocks.BARREL.defaultBlockState(),18);
                    var barrel=(BarrelBlockEntity)f.level.getBlockEntity(head);if(barrel==null)throw new AssertionError("Declared foreign barrel missing");
                    barrel.setItem(0,new ItemStack(Items.EMERALD));
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,listener);
            try{f.work();}finally{NeoForge.EVENT_BUS.unregister(listener);}
            var foreign=f.level.getBlockEntity(head);
            h.assertTrue(fired[0]&&foreign instanceof BarrelBlockEntity barrel&&barrel.getItem(0).is(Items.EMERALD)
                    &&f.project.cursor()==f.prefix&&f.cargo()==0&&f.project.escrow()==escrow
                    &&f.company.cash()+f.company.totalWages()==provider&&f.state.totalGold()==total,
                    "Changed native bed contents retain the one reserved input without rollback deletion, fee or cursor credit");
            var demand=CityDevelopment.class.getDeclaredMethod("intakeDemand",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);demand.setAccessible(true);
            h.assertTrue((Integer)demand.invoke(null,f.level,f.state,f.source,"minecraft:light_blue_bed")==0
                    &&CityLifeCodec.decode(CityLifeCodec.encode(f.state)).development(f.target.id()).cursor()==f.prefix,
                    "The retained fragment holds further procurement and survives saving without recreating its bed input");
        }h.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void paidNativeHouseCommissionSettlesTheExistingDeedWithoutSpawningOccupants(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,true)){
            long total=f.state.totalGold();int people=f.state.civilians().size();var family=f.state.households().stream().filter(x->x.id().equals(f.state.housing().household())).findFirst().orElseThrow();
            String oldHome=family.home();var ids=family.members();
            h.assertTrue(f.project.cursor()==f.project.steps()&&f.project.escrow()==0&&!f.project.commissioned()
                    &&f.state.housing().heldGold()==12000&&f.state.property(f.target.id())==null,
                    "Declared finite paid native cells do not by themselves settle or register a deed");
            CityDevelopment.advance(f.level,f.state,4);CityDevelopment.advance(f.level,f.state,4);
            h.assertTrue(f.project.commissioned()&&InfrastructureServer.isReady(f.level,f.target.id())&&f.state.housing().purchased()
                    &&f.state.housing().heldGold()==0&&!f.state.housing().occupied()&&f.state.totalGold()==total
                    &&f.state.civilians().size()==people&&f.state.business(f.target.id())==null,
                    "Original owner registers empty HOUSE/0 and settles the held price once without population or money injection");
            h.assertTrue(f.state.households().stream().filter(x->x.id().equals(family.id())).findFirst().orElseThrow().home().equals(oldHome)
                    &&ids.stream().allMatch(id->f.state.civilian(id).home().equals(oldHome))
                    &&f.state.property(oldHome).guests().containsAll(ids)&&f.state.property(f.target.id()).guests().containsAll(ids),
                    "Ready geometry and a deed cannot substitute for the same members' actual later arrival; their old access remains");
            h.assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(f.state)).housing().purchased(),"Commissioned and not-yet-occupied ownership survives its save boundary");
        }h.succeed();
    }
    private static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture original;final ServerLevel level;final CityLifeState state;
        final InfrastructurePlan.Facility target,source,shop;final InfrastructureSavedData saved;final DevelopmentProject project;
        final Civilian worker;final Business company;final BarrelBlockEntity stock;final List<DevelopmentBlueprint.Step> steps;
        final DevelopmentBlueprint.Step step;final int prefix;final Method physical;Villager body;
        Fixture(GameTestHelper h,boolean complete)throws Exception{
            original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            try{
                state.density(0);int x=1_050_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_050_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var oldPlan=NativeSocietyCityDevelopmentGameTests.class.getDeclaredMethod("plan",int.class,int.class,String.class);oldPlan.setAccessible(true);
                var old=(InfrastructurePlan)oldPlan.invoke(null,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY);var facilities=new ArrayList<InfrastructurePlan.Facility>();
                for(var f:old.facilities())facilities.add(new InfrastructurePlan.Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),
                        f.municipalPowerPilot()?InfrastructurePlan.HOUSING_TEMPLATE_POLICY:f.templateId(),f.rooms()));
                var box=new InfrastructurePlan.Footprint(x+64,z+48,x+79,z+63);
                target=new InfrastructurePlan.Facility("f/0/0/house/0",new SiteKey(0,0),FacilityKind.HOUSE,box,80,Direction.NORTH,InfrastructurePlan.HOUSING_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.HOUSE,box,80));facilities.add(target);
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
                saved=InfrastructureSavedData.create(plan);original.active.put(level,saved);state.bind(plan.fingerprint());source=plan.repairSupplier().orElseThrow();shop=plan.facility("f/0/0/shop/0").orElseThrow();
                for(var f:plan.facilities()){
                    var b=f.footprint();for(int cx=Math.floorDiv(b.minX(),16);cx<=Math.floorDiv(b.maxX(),16);cx++)for(int cz=Math.floorDiv(b.minZ(),16);cz<=Math.floorDiv(b.maxZ(),16);cz++){level.getChunk(cx,cz);saved.markComplete(cx,cz);}
                    for(int px=b.minX();px<=b.maxX();px++)for(int pz=b.minZ();pz<=b.maxZ();pz++)for(int y=f.minimumY();y<=f.maximumY();y++)level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(f,px,y,pz),18);
                    if(!f.municipalDevelopmentLot())state.registerFacility(f.id(),f.kind().name(),0,0,f.address());
                }
                for(var person:state.civilians())field(person,"routine",Routine.SHELTERED);
                int sales=0;for(var person:state.civilians())if(sales<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))sales++;
                h.assertTrue(sales==16,"Prior shop request uses real finite ordinary purchases");
                worker=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();h.assertTrue(state.employ(worker.id(),source.id()),"Use the existing original engineer");
                field(worker,"location",source.id());field(worker,"routine",Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6000);
                company=state.business(source.id());stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));h.assertTrue(stock!=null&&stock.isEmpty(),"Declared supplier stock starts empty");
                CityDevelopment.advance(level,state,3);h.assertTrue(state.development()!=null,"Original paid demand admits the prior shop");
                declarePrefix(h,shop,state.development(),DevelopmentBlueprint.steps(shop),DevelopmentBlueprint.steps(shop).size());
                CityDevelopment.advance(level,state,3);h.assertTrue(state.development().commissioned()&&state.housing()==null,"Prior authored shop is commissioned; unfunded households cannot create house demand");
                var family=state.households().stream().filter(f->!f.members().contains(state.property(f.home()).owner().id())).findFirst().orElseThrow();
                for(var id:family.members()){
                    var person=state.civilian(id);long grant=6200-person.gold();
                    @SuppressWarnings("unchecked") var funds=(Map<Integer,Long>)read(state,"publicFunds");funds.put(0,state.publicBalance(0)-grant);field(person,"gold",person.gold()+grant);
                }
                // The household is solvent but a foreign native block makes
                // this original lot unbuildable. No deed or labor funds may
                // move until the ordinary opening checks admit it.
                var blocked=DevelopmentBlueprint.steps(target).getFirst().position();
                var originalBlock=level.getBlockState(blocked);
                h.assertTrue(originalBlock.isAir(),"Deferred home starts with no free construction at its first step");
                long before=state.totalGold(),treasury=state.publicBalance(0);
                var wallets=family.members().stream().map(id->state.civilian(id).gold()).toList();
                level.setBlock(blocked,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
                CityDevelopment.advance(level,state,3);
                h.assertTrue(state.housing()==null&&state.development(target.id())==null
                        &&state.publicBalance(0)==treasury&&state.totalGold()==before
                        &&family.members().stream().map(id->state.civilian(id).gold()).toList().equals(wallets)
                        &&level.getBlockState(blocked).is(Blocks.DIAMOND_BLOCK),
                        "Blocked lot preserves original household wallets, treasury and foreign native block");
                level.setBlock(blocked,originalBlock,18);
                CityDevelopment.advance(level,state,3);project=state.development(target.id());h.assertTrue(project!=null&&state.housing().heldGold()==12000&&worker.id().equals(project.worker()),"Actual existing savings and utility/funding gates admit one home project");
                steps=DevelopmentBlueprint.steps(target);int bed=0;while(steps.get(bed).item()!=Items.LIGHT_BLUE_BED)bed++;prefix=bed;step=steps.get(prefix);
                declarePrefix(h,target,project,steps,complete?steps.size():prefix);
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,Civilian.class,Villager.class);physical.setAccessible(true);
                if(!complete){
                    stock.setItem(0,new ItemStack(Items.LIGHT_BLUE_BED));var held=stock.removeItem(0,1);stock.setChanged();
                    h.assertTrue(held.is(Items.LIGHT_BLUE_BED)&&held.getCount()==1&&stock.isEmpty(),"One declared real bed enters carried custody exactly once");
                    field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(held.getItem()).toString());field(project,"cargoCount",1);
                    body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"Native endpoint worker exists");body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);
                    var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
                    var present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);boolean attended=false;
                    for(int pz=box.minZ();pz<=box.maxZ()&&!attended;pz++)for(int px=box.minX();px<=box.maxX()&&!attended;px++){
                        var feet=new BlockPos(px,target.groundY()+1,pz);if(!(Boolean)safe.invoke(null,level,feet,body))continue;body.setPos(Vec3.atBottomCenterOf(feet));
                        if(step.cells().stream().noneMatch(c->new AABB(c.position()).intersects(body.getBoundingBox()))&&(Boolean)present.invoke(null,level,body,step.position()))attended=true;
                    }
                    h.assertTrue(attended&&level.addFreshEntity(body),"Declared endpoint has original loaded collision-safe native attendance");
                }
            }catch(Exception|Error failure){if(body!=null)body.discard();original.close();throw failure;}
        }
        private void declarePrefix(GameTestHelper h,InfrastructurePlan.Facility facility,DevelopmentProject project,List<DevelopmentBlueprint.Step> steps,int count)throws Exception{
            var inputs=new LinkedHashMap<Item,Integer>();for(int i=project.cursor();i<count;i++)inputs.merge(steps.get(i).item(),1,Integer::sum);
            int slot=0;for(var entry:inputs.entrySet()){int remaining=entry.getValue();while(remaining>0){int n=Math.min(entry.getKey().getDefaultMaxStackSize(),remaining);h.assertTrue(slot<stock.getContainerSize(),"Finite declared prefix inputs fit the original barrel");stock.setItem(slot++,new ItemStack(entry.getKey(),n));remaining-=n;}}
            long total=state.totalGold();
            for(int i=project.cursor();i<count;i++){
                var next=steps.get(i);boolean taken=false;for(int j=0;j<stock.getContainerSize();j++)if(stock.getItem(j).is(next.item())){var input=stock.removeItem(j,1);taken=input.getCount()==1;break;}
                h.assertTrue(taken&&InfrastructureGeneration.placeDevelopmentStep(level,facility,next),"Declared prior prefix consumes its finite original native item and survives original placement");
                field(project,"cursor",i+1);field(project,"escrow",project.escrow()-1);field(company,"cash",company.cash()+1);
            }
            stock.setChanged();h.assertTrue(stock.isEmpty()&&state.totalGold()==total,"Authored prefix conserves all declared native stock and existing currency");
        }
        void work()throws Exception{physical.invoke(null,level,state,worker,body);}int cargo()throws Exception{return ((Number)read(project,"cargoCount")).intValue();}
        @Override public void close(){if(body!=null)body.discard();original.close();}
    }
    private static Object read(Object target,String name)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
}
