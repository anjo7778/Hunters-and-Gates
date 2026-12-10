package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.NativeRegionalFoodFreight;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.RegionalSupplyRoute;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.mixin.CityEntitySectionsAccessor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit original-owner reservation and disposable native-body controls.
 * This does not claim generated premises, primary-file ordering, road travel
 * or a process restart; the dedicated regional scene owns those proofs. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRegionalReceiverGameTests {
    private NativeRegionalReceiverGameTests(){}

    @GameTest(template="empty",batch="huntersgates_regional_receiver_views",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+40)
    public static void reservedReceiverRepublishesOnlyItsSavedObservedCellAndNeverDuplicatesHiddenBodies(GameTestHelper helper)throws Exception{
        var fixture=new ReceiverFixture(helper);
        NativeFixtureReadiness.run(helper,"regional_receiver_views",fixture::ready,40,()->{
            try{
                fixture.verify(helper);fixture.close();helper.succeed();
            }catch(Exception failure){throw new IllegalStateException("Original receiver view control failed",failure);}
        },fixture::close,fixture::diagnostic);
    }

    private static final class ReceiverFixture implements AutoCloseable {
        private final NativeSocietyCityLifeGameTests.Fixture society;
        private final TestHunters observer;
        private final List<Long> chunks=new ArrayList<>(),forced=new ArrayList<>();
        private final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        private final Map<MinecraftServer,FoodSavedData> foodOwners;
        private final FoodSavedData previousFood;
        private FoodSavedData food=new FoodSavedData();
        private final BlockPos observed,parking;
        private final UUID employee;
        private final long started=System.nanoTime();
        private boolean closed;

        @SuppressWarnings("unchecked") ReceiverFixture(GameTestHelper helper)throws Exception{
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var level=society.level;society.state.density(0);
            var person=society.state.civilians().stream().filter(c->c.workplace().isEmpty()
                    &&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            employee=person.id();
            helper.assertTrue(society.state.employ(employee,society.shop.id()),"The original employer accepts one declared fixture employee");
            for(var resident:society.state.civilians())initial(resident,"routine",CityLifeState.Routine.SHELTERED);
            var bounds=society.shop.footprint();
            observed=new BlockPos(bounds.minX()+3,society.shop.entrance().getY(),bounds.minZ()+5);
            parking=society.shop.entrance().west(16);
            for(int x=Math.floorDiv(bounds.minX(),16)-1;x<=Math.floorDiv(bounds.maxX(),16)+1;x++)
                for(int z=Math.floorDiv(bounds.minZ(),16)-1;z<=Math.floorDiv(bounds.maxZ(),16)+1;z++){
                    long key=ChunkPos.asLong(x,z);chunks.add(key);
                    if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}
                }
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=-1;y<=2;y++){
                var at=observed.offset(x,y,z);blocks.put(at,level.getBlockState(at));
                helper.assertTrue(level.getBlockEntity(at)==null,"The explicit saved-cell fixture cannot replace a block entity");
                level.setBlock(at,(y==-1?Blocks.SMOOTH_STONE:Blocks.AIR).defaultBlockState(),2);
            }
            observer=TestHunters.unawakened(helper);
            observer.player.setPos(Vec3.atBottomCenterOf(observed).add(3,0,0));level.addNewPlayer(observer.player);
            var active=FoodRuntime.class.getDeclaredField("ACTIVE");active.setAccessible(true);
            foodOwners=(Map<MinecraftServer,FoodSavedData>)active.get(null);
            previousFood=foodOwners.put(level.getServer(),food);
        }

        boolean ready(){return NativeFixtureReadiness.ready(society.level,chunks,observed.getY());}
        String diagnostic(){return NativeFixtureReadiness.describe(society.level,chunks,observed.getY(),started);}

        void verify(GameTestHelper helper)throws Exception{
            var level=society.level;var server=level.getServer();var city=society.state;
            var person=city.civilian(employee);
            initial(person,"location",society.shop.id());initial(person,"routine",CityLifeState.Routine.WORKING);
            initial(person,"position",position(society.shop.entrance()));
            helper.assertTrue(city.payWork(person.id(),CityLifeService.cycle(server)),"The original employer actually funds this employee's current eligibility");
            city.density(1);
            var create=CityLifeService.class.getDeclaredMethod("createView",net.minecraft.server.level.ServerLevel.class,
                    CityLifeState.Civilian.class,BlockPos.class,UUID.class);create.setAccessible(true);
            var original=(Villager)create.invoke(null,level,person,observed,null);
            helper.assertTrue(original!=null&&level.getEntity(person.id())==original,"Only original CityLife createView publishes the declared biography");
            helper.assertTrue(observed.distSqr(society.shop.entrance())>9&&observed.distSqr(parking)>9,
                    "The observed saved cell is away from both the store doorway and parking service");
            original.setHealth(18);original.setNoAi(true);
            helper.assertTrue(CityLifeService.captureRegionalFreightReceiver(level,person.id(),society.shop.id())==null
                            &&person.position().equals(position(society.shop.entrance()))&&person.health()==20,
                    "An unavailable native body cannot dirty the receiver's observed state during admission");
            original.setNoAi(false);
            var wageField=CityLifeState.Civilian.class.getDeclaredField("lastWageCycle");wageField.setAccessible(true);
            Object actualWageReceipt=wageField.get(person);
            try{
                // Declared legacy-field absence control. Preserve the exact
                // successful receipt from the actual original transfer.
                initial(person,"lastWageCycle",null);
                helper.assertTrue(CityLifeService.captureRegionalFreightReceiver(level,person.id(),society.shop.id())==null
                                &&person.position().equals(position(society.shop.entrance()))&&person.health()==20,
                        "A legacy attempt without successful current payroll cannot reserve or dirty a new receiver");
            }finally{initial(person,"lastWageCycle",actualWageReceipt);}
            helper.assertTrue(position(observed).equals(CityLifeService.captureRegionalFreightReceiver(level,person.id(),society.shop.id()))
                            &&person.health()==18,"Admission captures the eligible original body's actual cell and health");
            long money=city.totalGold(),wallet=person.gold();UUID id=person.id();
            var savedSociety=society.data.save(new CompoundTag(),level.registryAccess());
            var reloaded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(savedSociety,level.registryAccess());
            society.carrier.hg$setServices(reloaded.hg$getServices());city=CityLifeService.state(server);person=city.civilian(id);
            helper.assertTrue(city.regionalFreightEmployee(id,society.shop.id())&&person.position().equals(position(observed))
                            &&person.health()==18&&person.gold()==wallet,"The actual native Society codec retains admission eligibility and the observed cell");
            reserve(helper,id);
            // Existing cargo retains its original receiver across older
            // payloads. New-admission payroll checks must not strand it.
            initial(person,"lastWageCycle",null);
            helper.assertTrue(NativeRegionalFoodFreight.receiverReserved(server,id,society.shop.id()),
                    "Missing legacy payroll metadata cannot cancel an already owned cargo reservation");
            var cargo=food.economy().toJson();
            var materialize=CityLifeService.class.getDeclaredMethod("materialize",MinecraftServer.class,CityLifeState.class,
                    CityLifeState.Civilian.class,InfrastructurePlan.class);materialize.setAccessible(true);
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var counter=Entity.class.getDeclaredField("ENTITY_COUNTER");counter.setAccessible(true);
            var identities=(AtomicInteger)counter.get(null);
            UUID marker=UUID.randomUUID();original.getPersistentData().putUUID("regional_receiver_control",marker);
            int allocated=identities.get();
            for(int n=0;n<8;n++)materialize.invoke(null,server,city,person,plan);
            helper.assertTrue(identities.get()==allocated&&level.getEntity(id)==original&&original.blockPosition().equals(observed),
                    "A live reserved original is neither speculatively recreated nor relocated");
            var sections=((CityEntitySectionsAccessor)(Object)level).hg$entitySections();var chunk=new ChunkPos(observed);
            try{
                helper.assertTrue(original.shouldBeSaved()&&!original.saveAsPassenger(new CompoundTag()),
                        "The existing transient view policy retains one authoritative biography, not a second entity copy");
                sections.updateChunkStatus(chunk,Visibility.HIDDEN);
                helper.assertTrue(sections.isLoaded(id)&&level.getEntity(id)==null,"Native hidden sections retain the original reserved UUID");
                allocated=identities.get();
                for(int n=0;n<32;n++)materialize.invoke(null,server,city,person,plan);
                helper.assertTrue(identities.get()==allocated&&!original.isRemoved(),
                        "A hidden original prevents every speculative replacement allocation");
            }finally{sections.updateChunkStatus(chunk,Visibility.TICKING);}
            helper.assertTrue(level.getEntity(id)==original&&original.getPersistentData().getUUID("regional_receiver_control").equals(marker),
                    "Revealing the native section retains the same original body and its within-process marker");
            original.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            helper.assertTrue(!sections.isLoaded(id)&&level.getEntity(id)==null,
                    "Only native entity removal releases the UUID for original view republication");
            savedSociety=society.data.save(new CompoundTag(),level.registryAccess());
            reloaded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(savedSociety,level.registryAccess());
            society.carrier.hg$setServices(reloaded.hg$getServices());city=CityLifeService.state(server);person=city.civilian(id);
            food=FoodSavedData.load(food.save(new CompoundTag(),level.registryAccess()),level.registryAccess());foodOwners.put(server,food);
            helper.assertTrue(food.healthy()&&NativeRegionalFoodFreight.receiverReserved(server,id,society.shop.id())
                            &&food.economy().toJson().equals(cargo),"The actual native Food codec retains the same paused reservation and original cargo");

            allocated=identities.get();initial(person,"position",null);
            materialize.invoke(null,server,city,person,plan);
            helper.assertTrue(level.getEntity(id)==null&&identities.get()==allocated,"A missing saved position cannot fall back to a doorway or terminal");
            initial(person,"position",position(observed));level.setBlock(observed,Blocks.STONE.defaultBlockState(),2);
            materialize.invoke(null,server,city,person,plan);
            helper.assertTrue(level.getEntity(id)==null&&identities.get()==allocated,"An obstructed saved cell cannot publish at a different usable endpoint");
            level.setBlock(observed,Blocks.AIR.defaultBlockState(),2);city.density(0);
            materialize.invoke(null,server,city,person,plan);
            helper.assertTrue(level.getEntity(id)==null&&identities.get()==allocated,"A reservation respects the original disabled density policy");
            city.density(1);initial(person,"health",15);
            materialize.invoke(null,server,city,person,plan);
            helper.assertTrue(level.getEntity(id)==null&&identities.get()==allocated,"An injured saved employee cannot be republished for freight duty");
            initial(person,"health",18);observer.player.setPos(Vec3.atBottomCenterOf(observed).add(200,0,0));
            materialize.invoke(null,server,city,person,plan);
            helper.assertTrue(level.getEntity(id)==null&&identities.get()==allocated,"Far-off reservations cannot bypass native proximity publication");
            observer.player.setPos(Vec3.atBottomCenterOf(observed).add(3,0,0));
            materialize.invoke(null,server,city,person,plan);
            var restored=CityLifeService.transitBody(level,id);
            helper.assertTrue(restored!=null&&restored!=original&&restored.position().equals(Vec3.atBottomCenterOf(observed))
                            &&restored.getHealth()==18&&!restored.getPersistentData().hasUUID("regional_receiver_control"),
                    "A released transient view republishes the same original UUID only at its saved observed cell");
            int after=identities.get();
            for(int n=0;n<16;n++)materialize.invoke(null,server,city,person,plan);
            helper.assertTrue(identities.get()==after&&level.getEntity(id)==restored&&person.gold()==wallet&&city.totalGold()==money
                            &&food.economy().toJson().equals(cargo)&&society.data.getHunterProfile(id)==null,
                    "Repeated restoration preserves one body, original money, all cargo custody, and the independent civilian biography");
        }

        private void reserve(GameTestHelper helper,UUID receiver){
            String source="receiver_fixture:warehouse";UUID driver=UUID.randomUUID();var economy=food.economy();
            var dock=society.shop.entrance().west(80);var transfer=dock.west(8);
            economy.addBusiness(source,FoodEconomy.BusinessKind.WAREHOUSE,"Declared reservation source",foodPosition(dock),1000,64,0);
            economy.addCitizen(driver,"Declared source driver",FoodEconomy.CitizenKind.CIVILIAN,foodPosition(dock),30);
            economy.assignWorker(driver,source,FoodEconomy.WorkerRole.DRIVER,0,0);
            helper.assertTrue(economy.importStock(source,"minecraft:bread",4),"The explicit reservation uses four finite fixture loaves");
            economy.tick(0,64,FoodEconomy.UNLOADED);
            var route=new RegionalSupplyRoute(society.state.infrastructureFingerprint(),"receiver_fixture","e".repeat(64),source,
                    society.shop.id(),"food","native-parking/"+"a".repeat(64),"native-parking/"+"b".repeat(64),
                    foodPosition(dock),foodPosition(transfer),foodPosition(transfer.north(8)),foodPosition(parking),foodPosition(society.shop.entrance()),10);
            helper.assertTrue(economy.enrollRegionalRoute(route),"Only the original Food owner retains this declared reservation");
            var manifest=economy.requestCitySupply(source,society.shop.id(),route.doorway(),"minecraft:bread",4,100);
            helper.assertTrue(manifest!=null&&economy.attachRegionalShipment(manifest,route,receiver)
                            &&NativeRegionalFoodFreight.receiverReserved(society.level.getServer(),receiver,society.shop.id())
                            &&!food.settings().enabled(),"An original paused Food reservation still retains its exact employee identity");
        }

        @Override public void close(){
            if(closed)return;closed=true;var level=society.level;var server=level.getServer();
            observer.close();society.close();blocks.forEach((position,state)->level.setBlock(position,state,2));
            for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
            if(previousFood==null)foodOwners.remove(server);else foodOwners.put(server,previousFood);
        }
    }

    private static CityLifeState.Position position(BlockPos p){return new CityLifeState.Position(p.getX(),p.getY(),p.getZ());}
    private static FoodEconomy.Position foodPosition(BlockPos p){return new FoodEconomy.Position("minecraft:overworld",p.getX(),p.getY(),p.getZ());}
    private static void initial(CityLifeState.Civilian person,String name,Object value)throws ReflectiveOperationException{
        var field=CityLifeState.Civilian.class.getDeclaredField(name);field.setAccessible(true);field.set(person,value);
    }
}
