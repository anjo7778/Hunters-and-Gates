package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.city.infrastructure.MunicipalOreYard;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

/** Full native work, one actual casualty and the original replacement crew.
 * Original commissioning inputs and8000 work ticks; no later goods, money,
 * actor relocation, altered native clocks, AI/gravity or safety exception. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRoadCasualtyJourneyGameTests {
    @GameTest(template="empty",batch="huntersgates_complete_native_road_casualty",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+24_000+8_002)
    public static void originalNativeRepairSurvivesActualWorkerDeathAndReturnsTheSameFiniteToolWithinItsOriginalBudget(GameTestHelper h)throws Exception{
        var run=new Scene(h);
        NativeFixtureReadiness.run(h,"complete_native_road_casualty",()->NativeFixtureReadiness.ready(run.first.j.level,run.first.j.chunks,72)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.first.j.level.getServer())&&run.first.j.society.data.isWorldAgeInitialized(),32_001,
                ()->{try{run.step();}catch(Exception e){throw new IllegalStateException(e);}},run::close,run::diagnostic);
    }
    @GameTest(template="empty",batch="huntersgates_complete_native_unpaid_road_casualty",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+24_000+8_002)
    public static void originalUnpaidNativeConduitAndWornToolSurviveActualExcavationDeathWithoutAnotherStockDebitOrMaterialSale(GameTestHelper h)throws Exception{
        var run=new Scene(h,true);
        NativeFixtureReadiness.run(h,"complete_native_unpaid_road_casualty",()->NativeFixtureReadiness.ready(run.first.j.level,run.first.j.chunks,72)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.first.j.level.getServer())&&run.first.j.society.data.isWorldAgeInitialized(),32_001,
                ()->{try{run.step();}catch(Exception e){throw new IllegalStateException(e);}},run::close,run::diagnostic);
    }
    @GameTest(template="empty",batch="huntersgates_complete_native_unpaid_cover_casualty",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+24_000+8_002)
    public static void originalUnpaidNativeCoverSurvivesActualSourceDeathAndOriginalLongPaidRouteWithoutAnotherStockDebit(GameTestHelper h)throws Exception{
        var run=new Scene(h,false,true);
        NativeFixtureReadiness.run(h,"complete_native_unpaid_cover_casualty",()->NativeFixtureReadiness.ready(run.first.j.level,run.first.j.chunks,72)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.first.j.level.getServer())&&run.first.j.society.data.isWorldAgeInitialized(),32_001,
                ()->{try{run.step();}catch(Exception e){throw new IllegalStateException(e);}},run::close,run::diagnostic);
    }
    static final class Scene implements AutoCloseable{
        final GameTestHelper h;final NativeSocietyRoadWorkJourneyGameTests.Work first;final boolean unpaid,cover;boolean coverFault;
        final CityLifeState.Civilian replacement;final List<Map<String,Object>> milestones=new ArrayList<>();final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        final Set<UUID> tickets=new LinkedHashSet<>(),leases=new LinkedHashSet<>();
        NativeJourneyVillager successor;Vec3 previousFirst,previousSecond;long previousTick=-1,dead=-1,completed=-1,secondGold;
        double firstWalk,secondWalk,largest;int deathWear=-1;boolean cook,cargo,dig,closedRoad,restored,picked,passed,closed;
        Scene(GameTestHelper h)throws Exception{this(h,false);}
        Scene(GameTestHelper h,boolean unpaid)throws Exception{this(h,unpaid,false);}
        Scene(GameTestHelper h,boolean unpaid,boolean cover)throws Exception{
            if(unpaid&&cover)throw new IllegalArgumentException("Separate exact native death boundaries");
            this.h=h;this.unpaid=unpaid;this.cover=cover;first=new NativeSocietyRoadWorkJourneyGameTests.Work(h,false,false,cover,null,cover?"complete-native-unpaid-cover-casualty":unpaid?"complete-native-unpaid-road-casualty":"complete-native-road-casualty");
            var j=first.j;
            replacement=j.state.civilians().stream().filter(c->!c.id().equals(j.worker.id())&&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
            h.assertTrue(j.state.employ(replacement.id(),j.source.id()),"The initial original households supply a second existing engineer, without generating a person or wage");
        }
        void publishSuccessor()throws Exception{
            var j=first.j;set(replacement,"location",j.source.id());set(replacement,"routine",CityLifeState.Routine.WORKING);set(replacement,"lastRoutineSlot",j.level.getGameTime()/6_000);
            BlockPos feet=null;
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",net.minecraft.server.level.ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
            search:for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
                var p=j.source.entrance().offset(x,0,z);
                if(j.source.usableBounds().contains(Vec3.atBottomCenterOf(p))&&(Boolean)safe.invoke(null,j.level,p,null)){feet=p;break search;}
            }
            h.assertTrue(feet!=null,"The second initial native body uses actually supported unobstructed original workshop floor, without changing terrain");
            j.state.density(2);successor=new NativeJourneyVillager(j.level,j.state);successor.observeWorkTransfers();successor.setUUID(replacement.id());successor.setPersistenceRequired();
            successor.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);successor.setDropChance(EquipmentSlot.MAINHAND,.42f);successor.setPos(Vec3.atBottomCenterOf(feet));
            h.assertTrue(j.level.getEntity(replacement.id())==null&&j.level.addFreshEntity(successor),"Both original household engineers publish only once at their initially declared real supplier endpoints");
            previousFirst=first.body.position();previousSecond=successor.position();previousTick=first.started;secondGold=replacement.gold();capture("both_initial_existing_native_engineers",true);
        }
        void frame(CityLifeState.Civilian person,NativeJourneyVillager body,Vec3 previous,boolean second)throws Exception{
            var j=first.j;
            h.assertTrue(j.level.getEntity(person.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isNoGravity()&&(!body.isNoAi()||ownedSeat(person,body)),"Each living original identity retains its exact native body, AI, gravity and only its actual paid seat");
            var moved=body.movement(previous,previousTick);
            if(!moved.valid()||moved.ordinaryDistance()>1.5){
                var row=new LinkedHashMap<String,Object>();row.put("stage","unqualified_native_movement_boundary");row.put("tick",j.level.getGameTime());row.put("actor",person.id());row.put("frame",moved);row.put("native_observation",body.observation());milestones.add(row);
            }
            h.assertTrue(moved.valid()&&moved.ordinaryDistance()<=1.5,"Each native work frame preserves the original bounded ordinary movement and its exact boarding/seat/exit proof: "+moved);
            largest=Math.max(largest,moved.ordinaryDistance());if(second)secondWalk+=moved.ordinaryDistance();else firstWalk+=moved.ordinaryDistance();
            if(person.trip()!=null)tickets.add(person.trip());
        }
        boolean ownedSeat(CityLifeState.Civilian person,NativeJourneyVillager body){
            var j=first.j;var transport=TransportService.state(j.level.getServer());var trip=person.trip()==null?null:transport.trip(person.trip());var vehicle=trip==null?null:transport.vehicle(trip.vehicle());
            return trip!=null&&!trip.terminal()&&trip.materialized()&&trip.actor().equals(new Actor(ActorKind.CIVILIAN,person.id()))&&vehicle!=null
                    &&body.getVehicle()!=null&&vehicle.entityId().equals(body.getVehicle().getUUID())&&j.level.getEntity(vehicle.entityId())==body.getVehicle()
                    &&body.getVehicle().getPassengers().contains(body)&&body.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)&&trip.id().equals(body.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
        }
        void step()throws Exception{
            var j=first.j;if(first.job==null){first.admit();return;}
            if(first.started<0){
                if(CityLifeService.cycle(j.level.getServer())>first.job.observedCycle()){first.publish();publishSuccessor();}
                else h.assertTrue(j.level.getGameTime()-first.waiting<24_000,"The original actual road demand matures through its unchanged native cycle");
                return;
            }
            long now=j.level.getGameTime();h.assertTrue(now==previousTick+1&&now-first.started<8_000,"Actual casualty, replacement, backfill and return retain the original single-job8000 work ticks: "+diagnostic());
            if(dead<0)frame(j.worker,first.body,previousFirst,false);
            else h.assertTrue(!first.body.isAlive()&&j.worker.health()==0&&j.worker.routine()==CityLifeState.Routine.DECEASED,"The actual original casualty cannot be replaced by a resurrected or rewritten first identity");
            frame(replacement,successor,previousSecond,true);verifyMoney();
            var a=first.access();if(first.job.repairCargo()!=null){h.assertTrue(first.job.repairCargo().carrier().equals(unpaid&&dead>=0?replacement.id():j.worker.id())&&first.job.repairCargo().supplier().equals(j.source.id())&&first.job.repairCargo().item().equals("minecraft:copper_block"),"Actual original unpaid native-produced copper stays with its original first worker before the casualty");cargo=true;}
            for(var body:List.of(first.body,successor))MunicipalRoadTool.ownership(body.getMainHandItem()).ifPresent(lease->leases.add(lease.id()));
            var furnace=j.level.getBlockEntity(MunicipalOreYard.furnace(j.source));if(furnace instanceof AbstractFurnaceBlockEntity f&&f.saveWithFullMetadata(j.level.registryAccess()).getShort("CookTime")>0)cook=true;
            dig|=a.get("harvested").getAsLong()!=0;restored|=a.get("placed").getAsBoolean()&&j.level.getBlockState(first.target).is(Blocks.COPPER_BLOCK);
            if(a.get("excavation").getAsInt()>0&&!a.get("placed").getAsBoolean()){
                var from=Vec3.atBottomCenterOf(first.target).add(-12,3,0);closedRoad|=com.huntersandgates.transport.roads.RoadFurnitureServer.shouldStop(j.level,from,from.add(24,0,0),new Vec3(1,0,0));
            }
            if(cover&&!coverFault&&a.get("backfill").getAsInt()>0){
                var parts=a.getAsJsonArray("parts");var part=parts.get(parts.size()-a.get("backfill").getAsInt()).getAsJsonObject();
                var saved=part.getAsJsonObject("before").getAsJsonObject("position");var position=new BlockPos(saved.get("x").getAsInt(),saved.get("y").getAsInt(),saved.get("z").getAsInt());
                h.assertTrue(part.get("item").getAsString().equals("minecraft:cobblestone")&&j.level.getBlockState(position).is(Blocks.COBBLESTONE),"Only the actual first restored original cover is removed by this declared native fault");
                h.assertTrue(j.level.setBlock(position,Blocks.AIR.defaultBlockState(),2)&&j.level.getBlockState(position).isAir(),"Real post-backfill cover loss requires the one finite initial source replacement; no replayed harvest");
                coverFault=true;capture("actual_backfilled_cover_lost_before_unpaid_source_casualty",true);
            }
            boolean deathPoint=cover?coverFault&&a.has("coverCargo")&&j.worker.trip()==null&&j.worker.destination().isEmpty()&&j.worker.location().equals(j.source.id())&&!first.body.isPassenger()
                    :unpaid?cargo&&dig&&!a.get("placed").getAsBoolean()&&a.get("excavation").getAsInt()>0&&a.get("excavation").getAsInt()<a.getAsJsonArray("parts").size()
                    :restored&&a.get("backfill").getAsInt()>0&&a.get("backfill").getAsInt()<a.getAsJsonArray("parts").size();
            if(dead<0&&deathPoint&&a.get("pendingCount").getAsInt()==0){
                h.assertTrue(cook&&cargo&&dig&&closedRoad&&leases.size()==1&&(unpaid?first.job.repairCargo()!=null&&!a.has("settledMaterial")&&j.company.totalSales()==first.baselineSales
                        :a.has("settledMaterial")&&first.job.repairCargo()==null),"The declared actual native death occurs at its exact original funded-or-unpaid work boundary, after real finite production and excavation");
                deathWear=first.body.getMainHandItem().getDamageValue();capture(cover?"actual_unpaid_cover_at_source_before_native_casualty":unpaid?"actual_unpaid_conduit_before_native_casualty":"actual_paid_restoration_before_native_casualty",true);first.body.kill();dead=now;
                a=first.access();h.assertTrue(a.has("recovery")&&j.worker.health()==0&&first.body.getMainHandItem().isEmpty(),"Actual uncanceled native death, rather than a fabricated event or a logical health edit, transfers finite native custody");
                if(unpaid)h.assertTrue(first.job.repairCargo()==null&&a.getAsJsonObject("recovery").has("unpaidConduit")&&j.company.totalSales()==first.baselineSales,
                        "The sole actually produced unpaid conduit moves into original recovery metadata, without an extra stock withdrawal, payment or simultaneous live job cargo owner");
                if(cover)h.assertTrue(!a.has("coverCargo")&&a.getAsJsonObject("recovery").has("unpaidCover")&&first.count(Items.COBBLESTONE)==0
                        &&j.company.totalSales()==first.baselineSales+18,"Only the original one physically collected unpaid cover and worn tool enter native death recovery at their actual source, with no second stock extraction or cover sale");
                capture("actual_original_native_worker_death",true);
            }
            if(dead>=0&&!a.has("recovery")&&MunicipalRoadTool.ownership(successor.getMainHandItem()).isPresent())picked=true;
            int tools=first.count(Items.IRON_PICKAXE)+(first.body.getMainHandItem().is(Items.IRON_PICKAXE)?first.body.getMainHandItem().getCount():0)+(successor.getMainHandItem().is(Items.IRON_PICKAXE)?successor.getMainHandItem().getCount():0);
            if(a.has("recovery"))for(var raw:a.getAsJsonObject("recovery").getAsJsonArray("pending"))if(raw.getAsJsonObject().get("kind").getAsString().equals("TOOL"))tools++;
            for(var entity:j.level.getAllEntities())if(entity instanceof ItemEntity item&&MunicipalRoadTool.ownership(item.getItem()).filter(lease->leases.contains(lease.id())).isPresent())tools+=item.getItem().getCount();
            h.assertTrue(tools==1,"Exactly one actual original finite pickaxe exists across source/native equipment/sole pending escrow/actual loaded drops on every frame");
            previousFirst=first.body.position();previousSecond=successor.position();previousTick=now;
            if((now-first.started)%20==0)capture("ordinary_native_casualty_work",false);
            if(!first.job.complete())return;
            h.assertTrue(dead>=0&&picked&&cook&&cargo&&dig&&restored&&closedRoad&&leases.size()==1&&firstWalk>32&&secondWalk>32,
                    "Completion follows actual native first-worker production and paid repair, actual death, actual existing successor travel/pickup and original physical backfill");
            h.assertTrue(first.job.restored()==1&&first.job.repairWorker()==null&&first.job.repairCargo()==null&&a.get("backfill").getAsInt()==a.getAsJsonArray("parts").size()
                    &&!a.has("recovery")&&!a.has("tool")&&!a.get("uncertain").getAsBoolean()&&replacement.trip()==null&&replacement.destination().isEmpty()&&replacement.location().equals(j.source.id())
                    &&successor.getMainHandItem().isEmpty()&&first.count(Items.IRON_PICKAXE)==1&&(unpaid?first.sourceToolDamage()>=deathWear:first.sourceToolDamage()==deathWear),
                    "The same worn real tool returns once to its original actual supplier after all native backfill and the original crew release");
            var chances=successor.saveWithoutId(new CompoundTag()).getList("HandDropChances",Tag.TAG_FLOAT);h.assertTrue(Float.floatToRawIntBits(chances.getFloat(0))==Float.floatToRawIntBits(.42f),"Actual source return restores the successor's own original native equipment setting");
            var restore=CityReconstruction.class.getDeclaredMethod("restore",CityLifeState.RepairBlock.class);restore.setAccessible(true);
            long harvested=a.get("harvested").getAsLong();int index=0;
            for(var raw:a.getAsJsonArray("parts")){
                var part=raw.getAsJsonObject();var block=part.getAsJsonObject((harvested&(1L<<index++))!=0?"after":"before");var p=block.getAsJsonObject("position");
                var properties=new TreeMap<String,String>();block.getAsJsonObject("properties").entrySet().forEach(e->properties.put(e.getKey(),e.getValue().getAsString()));
                var saved=new CityLifeState.RepairBlock(new CityLifeState.Position(p.get("x").getAsInt(),p.get("y").getAsInt(),p.get("z").getAsInt()),block.get("block").getAsString(),properties);
                h.assertTrue(j.level.getBlockState(new BlockPos(saved.position().x(),saved.position().y(),saved.position().z())).equals(restore.invoke(null,saved)),"Every exact original harvested cover cell is actually backfilled; untouched original native cells retain their true before state");
            }
            h.assertTrue(j.company.totalSales()==first.baselineSales+(cover?20:18)&&j.company.cash()+j.company.totalWages()+first.abstractStockCost()-first.baselineAbstractStockCost==first.baselineCompany+(cover?21:19),"One real18-gold material receipt and one real1-gold restoration fund both real workers without another repair debit, with exact ordinary stock/wages");
            long paid=ticketRows().stream().filter(t->t.paid()>0).count();h.assertTrue(paid>=(cover?2:3)&&ticketRows().stream().allMatch(t->t.status()==Status.ARRIVED&&!t.materialized()&&t.refundable()==0),"Both real engineers retain all actually completed and funded native itineraries");
            if(cover){
                long longPaid=ticketRows().stream().filter(t->t.paid()>0&&t.routes().stream().map(id->TransportService.state(j.level.getServer()).route(id)).anyMatch(r->r.mode()==Mode.TAXI&&r.distance()>192)).count();
                long mixed=ticketRows().stream().filter(t->t.routes().size()>1&&t.routes().stream().map(id->TransportService.state(j.level.getServer()).route(id)).anyMatch(r->r.mode()==Mode.WALK)
                        &&t.routes().stream().map(id->TransportService.state(j.level.getServer()).route(id)).filter(r->r.mode()==Mode.WALK).allMatch(r->r.distance()<=192&&r.fare()==0)).count();
                h.assertTrue(coverFault&&first.count(Items.COBBLESTONE)==0&&j.path.distance()>192&&longPaid>=2&&mixed>=2,
                        "Actual source casualty recovery preserves both original long funded commutes and separately proved mixed public transfers with bounded ordinary walking legs");
            }
            completed=now;passed=true;capture("complete_native_casualty_backfill_and_same_tool_return",true);h.succeed();
        }
        List<Trip> ticketRows(){var j=first.j;return TransportService.state(j.level.getServer()).trips().stream().filter(t->t.actor().kind()==ActorKind.CIVILIAN&&(t.actor().id().equals(j.worker.id())||t.actor().id().equals(replacement.id()))).toList();}
        void verifyMoney()throws Exception{
            var j=first.j;var money=first.money();long settlement=number(money,"settledCountryZero")-first.baselineSettled,paid=ticketRows().stream().mapToLong(Trip::paid).sum();
            h.assertTrue(first.income.problem()==null&&number(money,"total")==first.baselinePool+first.income.totalCredited(),"Every native casualty frame permits only exact originally observed native market income/receipts in its whole-account boundary");
            h.assertTrue(j.state.totalGold()==first.baselineCity+settlement-paid&&j.state.externalInflow()==first.baselineInflow+settlement&&j.state.externalOutflow()==first.baselineOutflow+paid,"The same original city accounts retain exact actual fare escrow and settlement without casualty credits or material refunds");
            h.assertTrue(j.worker.gold()+replacement.gold()==first.baselineGold+secondGold+j.company.totalWages()-first.baselineWages-paid,"The two original actual workers alone receive their real employer wages and pay all their original trips");
        }
        Map<String,Object> capture(String stage,boolean milestone){
            var j=first.j;var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",j.level.getGameTime());row.put("dead_tick",dead);row.put("first",j.worker.id());row.put("successor",replacement.id());row.put("first_walk",firstWalk);row.put("successor_walk",secondWalk);
            row.put("first_body",first.body==null?null:first.body.saveWithoutId(new CompoundTag()).toString());row.put("successor_body",successor==null?null:successor.saveWithoutId(new CompoundTag()).toString());row.put("access",first.job==null?null:first.access());row.put("first_work_refusals",NativeRoadWorkRefusalObservation.read(j.level,j.state,first.job,j.worker,first.body));row.put("source_inventory",j.sourceStock.saveWithFullMetadata(j.level.registryAccess()).toString());row.put("tickets",ticketRows());row.put("city_gold",j.state.totalGold());row.put("company_cash",j.company.cash());row.put("company_wages",j.company.totalWages());row.put("company_sales",j.company.totalSales());tail.add(row);while(tail.size()>64)tail.removeFirst();if(milestone)milestones.add(row);return row;
        }
        String diagnostic(){return "started="+first.started+",tick="+first.j.level.getGameTime()+",death="+dead+",picked="+picked+",first_walk="+firstWalk+",successor_walk="+secondWalk+",replacement="+replacement.location()+"->"+replacement.destination();}
        public void close(){if(closed)return;closed=true;try{
            capture(passed?"passed_before_cleanup":"failed_before_cleanup",true);var report=new LinkedHashMap<String,Object>();report.put("passed",passed);report.put("unpaid_conduit",unpaid);report.put("unpaid_cover",cover);report.put("actual_cover_fault",coverFault);report.put("actual_return_tool_wear",first.sourceToolDamage());report.put("scope","Fresh authored original seven-reservation native street, original finite commissioning ore/tool, actual production, paid native trips, first-worker native excavation and restoration, one actual native death, existing successor actual pickup/backfill/same-tool return within original8000 work ticks. No natural generation, crash, restart, unpaid/cover-cargo or repeated-casualty claim.");
            report.put("initial_inputs","Only original native commissioning ore/tool and two existing household employees initially published on actual workshop floor; no later item, fund, relocation, AI/gravity, clock or safety bypass.");report.put("started",first.started);report.put("completed",completed);report.put("work_limit",8_000);report.put("death",dead);report.put("actual_death_tool_wear",deathWear);report.put("lease_ids",leases);report.put("largest_ordinary_step",largest);report.put("milestones",milestones);report.put("tail",tail);report.put("diagnostic",diagnostic());report.put("first_native_movement",first.body==null?null:first.body.observation());report.put("successor_native_movement",successor==null?null:successor.observation());report.put("original_market_problem",first.income==null?null:first.income.problem());
            var dir=Path.of("road-custody-evidence");Files.createDirectories(dir);Files.writeString(dir.resolve(cover?"complete-native-unpaid-cover-casualty-journey.json":unpaid?"complete-native-unpaid-road-casualty-journey.json":"complete-native-road-casualty-journey.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
        }catch(Exception e){throw new IllegalStateException(e);}finally{if(first.income!=null)first.income.close();first.j.passed=passed;try{first.j.close();}finally{if(successor!=null&&first.j.level.getEntity(successor.getUUID())==successor)successor.discard();}}}
    }
    private static long number(Object value,String field)throws Exception{var m=value.getClass().getDeclaredMethod(field);m.setAccessible(true);return (Long)m.invoke(value);}
    private static void set(Object owner,String field,Object value)throws Exception{var f=owner.getClass().getDeclaredField(field);f.setAccessible(true);f.set(owner,value);}
}
