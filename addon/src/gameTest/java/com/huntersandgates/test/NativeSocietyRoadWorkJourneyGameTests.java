package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

/** Fresh authored original-template street, native commissioning ore/tool and
 * the existing funded engineer. Every later production, trip, native dig,
 * material use, payment and return belongs to the original runtime owners.
 * Natural generation, lost-cover recovery and process restart are separate. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRoadWorkJourneyGameTests {
    private static final int WORK_TICKS=8_000;
    @GameTest(template="empty",batch="huntersgates_complete_native_road_work",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+2)
    public static void originalEngineerProducesTravelsExcavatesRestoresBackfillsAndReturnsItsFiniteNativeTool(GameTestHelper h)throws Exception{
        var run=new Work(h);
        NativeFixtureReadiness.run(h,"complete_native_road_work",
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),
                NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+1,
                ()->{try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}},run::close,run::diagnostic);
    }
    @GameTest(template="empty",batch="huntersgates_mid_work_native_tool_replacement",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+2)
    public static void originalEngineerReplacesAnActuallyBrokenNativeToolAndFinishesItsSameRoadJob(GameTestHelper h)throws Exception{
        var run=new Work(h,true);
        NativeFixtureReadiness.run(h,"complete_native_road_work_tool_replacement",
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),
                NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+1,
                ()->{try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}},run::close,run::diagnostic);
    }
    static final class Work implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyMunicipalJourneyGameTests.Journey j;
        final boolean replacementTool;final String receiptFile;final Set<UUID> toolLeases=new LinkedHashSet<>();boolean sawToolBreak,sawManufacture;
        final List<Map<String,Object>> milestones=new ArrayList<>();final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        final Set<UUID> tickets=new LinkedHashSet<>();
        BlockPos target;CityLifeState.RepairJob job;NativeJourneyVillager body;
        Vec3 previous;long previousTick,waiting=-1,started=-1,baselineGold,baselineWages,baselineSales,baselineCompany;
        long baselinePool,baselineSettled,baselineCity,baselineInflow,baselineOutflow;
        double walked,largestStep;boolean sawCook,sawCargo,sawLease,sawDig,sawRestoration,sawClosure,passed,closed;
        MunicipalRoadTool.Lease lease;NativeSocietyPaidHunterIncomeObservation income;
        Work(GameTestHelper h)throws Exception{this(h,false);}
        Work(GameTestHelper h,boolean replacementTool)throws Exception{
            this.h=h;this.replacementTool=replacementTool;receiptFile=replacementTool?"complete-native-road-work-tool-replacement.json":"complete-native-road-work.json";
            j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,replacementTool?"road-work-tool-replacement-scene.json":"road-work-scene.json",true);
            if(replacementTool){
                // Declared initial native fixture inputs only. Every later
                // durability event, trip and manufacture belongs to runtime.
                ItemStack original=null;for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).is(Items.IRON_PICKAXE)){original=j.sourceStock.getItem(slot);break;}
                h.assertTrue(original!=null&&count(Items.IRON_PICKAXE)==1,"One original native tool starts the separate finite replacement scenario");
                original.setDamageValue(original.getMaxDamage()-7);
                int inputs=0;for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).isEmpty()){
                    j.sourceStock.setItem(slot,inputs==0?new ItemStack(Items.IRON_INGOT,3):new ItemStack(Items.OAK_LOG));if(++inputs==2)break;
                }
                h.assertTrue(inputs==2,"Three iron ingots and one oak log are finite declared original recipe inputs, never later restocks");
            }
        }
        JsonObject access(){return JsonParser.parseString(CityLifeCodec.encode(j.state)).getAsJsonObject().getAsJsonArray("repairs").asList().stream()
                .map(JsonElement::getAsJsonObject).filter(r->r.get("id").getAsString().equals(job.id().toString())).findFirst().orElseThrow().getAsJsonObject("roadAccess");}
        void admit()throws Exception{
            var query=MunicipalDistributionServer.class.getDeclaredMethod("roadWorkPermit",ServerLevel.class,CityLifeState.class,BlockPos.class);query.setAccessible(true);
            var type=Class.forName("com.huntersandgates.citylife.MunicipalRoadRepair");
            var record=type.getDeclaredMethod("recordThreatened",ServerLevel.class,CityLifeState.class,BlockPos.class);record.setAccessible(true);
            search:for(var fragment:j.roadConduits.fragments())for(var cell:fragment.cells()){
                if(cell.channel()!=MunicipalConduitGeometry.Channel.ELECTRICITY)continue;
                double distance=cell.position().distSqr(j.civic.entrance());if(distance<64||distance>32*32)continue;
                @SuppressWarnings("unchecked") var permit=(Optional<MunicipalRoadWorkAuthority.Permit>)query.invoke(null,j.level,j.state,cell.position());
                if(permit.isEmpty())continue;
                var claimed=(CityLifeState.RepairJob)record.invoke(null,j.level,j.state,cell.position());
                if(claimed!=null){job=claimed;target=cell.position();break search;}
            }
            h.assertTrue(job!=null&&j.level.getBlockState(target).is(Blocks.COPPER_BLOCK),"Actual intact native public road cells admit one original pre-damage access record");
            j.job=job;
            h.assertTrue(j.level.setBlock(target,Blocks.AIR.defaultBlockState(),2)&&j.level.getBlockState(target).isAir(),"Only the declared native fault removes the original recorded conduit");
            h.assertTrue(record.invoke(null,j.level,j.state,target)==null,"An already missing native cell cannot mint another pre-damage authority or replay its material claim");
            waiting=j.level.getGameTime();capture("actual_pre_damage_claim_and_fault",true);
        }
        void publish()throws Exception{
            field(j.worker,"routine",CityLifeState.Routine.WORKING);field(j.worker,"lastRoutineSlot",j.level.getGameTime()/6_000);
            CityReconstruction.advance(j.level,j.state,CityLifeService.cycle(j.level.getServer()),8);
            h.assertTrue(j.worker.id().equals(job.repairWorker()),"The real matured demand reserves the original existing workshop engineer");
            h.assertTrue(j.level.getEntity(j.worker.id())==null,"Initial publication has no existing native view to replace");
            j.state.density(1);body=new NativeJourneyVillager(j.level,j.state);j.body=body;
            body.setUUID(j.worker.id());body.setPersistenceRequired();body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            previous=Vec3.atBottomCenterOf(j.source.entrance());body.setPos(previous);
            h.assertTrue(j.level.addFreshEntity(body)&&j.level.getEntity(j.worker.id())==body&&!body.isNoAi()&&!body.isNoGravity(),
                    "One initial original UUID is published with normal native movement and gravity");
            started=previousTick=j.level.getGameTime();baselineGold=j.worker.gold();baselineWages=j.company.totalWages();baselineSales=j.company.totalSales();baselineCompany=j.company.cash()+j.company.totalWages();
            var money=money();baselinePool=number(money,"total");baselineSettled=number(money,"settledCountryZero");baselineCity=j.state.totalGold();baselineInflow=j.state.externalInflow();baselineOutflow=j.state.externalOutflow();
            var focus=j.society.data.allHunterProfiles().stream().filter(p->p!=null&&p.hunterId!=null&&p.marketGold>0).findFirst().orElseThrow();
            income=new NativeSocietyPaidHunterIncomeObservation(j.level.getServer(),j.society.data,focus,focus.marketGold,true);
            capture("same_native_engineer_published",true);
        }
        boolean ownedRide(){
            var ticket=j.worker.trip()==null?null:TransportService.trip(j.level.getServer(),j.worker.trip());
            var state=TransportService.state(j.level.getServer());var registration=ticket==null?null:state.vehicle(ticket.vehicle());
            return ticket!=null&&!ticket.terminal()&&ticket.materialized()&&ticket.actor().equals(new Actor(ActorKind.CIVILIAN,j.worker.id()))
                    &&registration!=null&&body.getVehicle()!=null&&registration.entityId().equals(body.getVehicle().getUUID())
                    &&j.level.getEntity(registration.entityId())==body.getVehicle()&&body.getVehicle().getPassengers().contains(body)
                    &&body.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)&&ticket.id().equals(body.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
        }
        void step()throws Exception{
            if(closed)return;if(job==null){admit();return;}
            long now=j.level.getGameTime();
            if(started<0){
                if(CityLifeService.cycle(j.level.getServer())>job.observedCycle())publish();
                else{
                    h.assertTrue(now-waiting<NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS,"Original demand must mature through its unchanged native clock: "+diagnostic());
                    if((now-waiting)%1_000==0)capture("waiting_original_native_demand_cycle",true);
                }
                return;
            }
            h.assertTrue(now==previousTick+1&&now-started<WORK_TICKS,"The complete original workforce journey retains its actual native tick budget: "+diagnostic());
            h.assertTrue(j.level.getEntity(j.worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isNoGravity()
                    &&(!body.isNoAi()||ownedRide()),"Every work frame retains the same original living native body with ordinary physics or its exact actual seat");
            var frame=body.movement(previous,previousTick);h.assertTrue(frame.valid(),"Native work movement cannot borrow another seating/exit or hide a relocation: "+frame);
            walked+=frame.ordinaryDistance();largestStep=Math.max(largestStep,frame.ordinaryDistance());previous=body.position();previousTick=now;
            if(j.worker.trip()!=null)tickets.add(j.worker.trip());
            var a=access();
            if(job.repairCargo()!=null){
                h.assertTrue(job.repairCargo().supplier().equals(j.source.id())&&job.repairCargo().carrier().equals(j.worker.id())&&job.repairCargo().item().equals("minecraft:copper_block"),"Only the actual source replacement is in the original worker's unpaid repair custody");sawCargo=true;
            }
            var actualLease=MunicipalRoadTool.ownership(body.getMainHandItem());
            if(actualLease.isPresent()){
                h.assertTrue(sawCargo||a.get("placed").getAsBoolean(),"The original native raw production finishes before borrowing its only source tool");
                if(lease==null)lease=actualLease.get();
                toolLeases.add(actualLease.get().id());
                h.assertTrue((replacementTool||lease.equals(actualLease.get()))&&count(Items.IRON_PICKAXE)==0&&CityLifeService.persistedNativeView(body),"One exact actual tool and persistent original body carry the saved lease through work");sawLease=true;
            }
            if(replacementTool&&sawLease&&!a.has("tool")&&!a.get("placed").getAsBoolean()&&body.getMainHandItem().isEmpty()&&count(Items.IRON_PICKAXE)==0)sawToolBreak=true;
            if(replacementTool&&sawToolBreak&&count(Items.IRON_PICKAXE)==1&&count(Items.IRON_INGOT)==0&&count(Items.OAK_LOG)==0
                    &&count(Items.OAK_PLANKS)==2&&count(Items.STICK)==2)sawManufacture=true;
            if(a.get("harvested").getAsLong()!=0)sawDig=true;
            if(a.get("placed").getAsBoolean()){
                h.assertTrue(sawCargo&&sawLease&&sawDig,"A paid road placement follows real replacement custody, actual tool travel and native excavation");
                if(j.level.getBlockState(target).is(Blocks.COPPER_BLOCK))sawRestoration=true;
            }
            var furnace=j.level.getBlockEntity(MunicipalOreYard.furnace(j.source));
            if(furnace instanceof AbstractFurnaceBlockEntity nativeFurnace){var nativeTag=nativeFurnace.saveWithFullMetadata(j.level.registryAccess());if(nativeTag.getShort("CookTime")>0)sawCook=true;}
            if(a.get("excavation").getAsInt()>0&&!a.get("placed").getAsBoolean()){
                var from=Vec3.atBottomCenterOf(target).add(-12,3,0);var to=from.add(24,0,0);
                if(com.huntersandgates.transport.roads.RoadFurnitureServer.shouldStop(j.level,from,to,new Vec3(1,0,0)))sawClosure=true;
            }
            var money=money();long settlement=number(money,"settledCountryZero")-baselineSettled;long workerPaid=0;
            for(var ticket:TransportService.state(j.level.getServer()).trips())if(ticket.actor().equals(new Actor(ActorKind.CIVILIAN,j.worker.id())))workerPaid=Math.addExact(workerPaid,ticket.paid());
            h.assertTrue(income.problem()==null&&number(money,"total")==baselinePool+income.totalCredited(),"Original whole-account money changes only through exact observed native market receipts: "+income.problem());
            h.assertTrue(j.state.totalGold()==baselineCity+settlement-workerPaid&&j.state.externalInflow()==baselineInflow+settlement&&j.state.externalOutflow()==baselineOutflow+workerPaid,
                    "Original city accounts retain actual fare escrow/settlement and no synthetic repair income");
            h.assertTrue(j.worker.gold()==baselineGold+j.company.totalWages()-baselineWages-workerPaid,"The original worker pays its exact original trips from savings and ordinary employer wages");
            if((now-started)%20==0)capture("ordinary_native_road_work",false);
            if(!job.complete())return;
            h.assertTrue(sawCook&&sawCargo&&sawLease&&sawDig&&sawRestoration&&sawClosure&&walked>32,
                    "Completion requires actual native production, finite material/tool travel, excavation, physical road hold, restoration and return: "+diagnostic());
            h.assertTrue(j.worker.trip()==null&&j.worker.destination().isEmpty()&&j.worker.location().equals(j.source.id())
                    &&j.company.totalSales()==baselineSales+18&&j.company.cash()+j.company.totalWages()==baselineCompany+19,
                    "Actual attended restoration transfers exactly the original eighteen-gold material price and one work fee before the same engineer returns");
            h.assertTrue(a.get("backfill").getAsInt()==a.getAsJsonArray("parts").size()&&!a.has("tool")&&job.repairCargo()==null
                    &&!CityLifeService.persistedNativeView(body)&&MunicipalPowerFixtures.intact(j.level.getBlockState(target),Blocks.COPPER_BLOCK),
                    "The original saved job retires only after actual backfill, tool return and a physically functioning native conduit");
            h.assertTrue(count(Items.IRON_PICKAXE)==1&&sourceToolDamage()>0,"The same finite native tool returns worn to original stock without reissue");
            h.assertTrue(CityLifeCodec.encode(j.state).equals(CityLifeCodec.encode(CityLifeCodec.decode(CityLifeCodec.encode(j.state)))),"The complete saved work, country authority and material receipts round-trip exactly");
            if(replacementTool)h.assertTrue(sawToolBreak&&sawManufacture&&toolLeases.size()==2&&count(Items.IRON_INGOT)==0&&count(Items.OAK_LOG)==0
                    &&count(Items.OAK_PLANKS)==2&&count(Items.STICK)==2,"The actual mid-work break requires a real return, complete finite native manufacture, second exact tool lease, resumed same work and worn replacement return");
            passed=j.passed=true;capture("complete_native_road_work_and_return",true);close();h.succeed();
        }
        Object money()throws Exception{var method=j.getClass().getDeclaredMethod("moneyBoundary");method.setAccessible(true);return method.invoke(j);}
        int count(net.minecraft.world.item.Item item){int n=0;for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).is(item))n+=j.sourceStock.getItem(slot).getCount();return n;}
        int sourceToolDamage(){for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).is(Items.IRON_PICKAXE))return j.sourceStock.getItem(slot).getDamageValue();return -1;}
        Map<String,Object> capture(String stage,boolean milestone){
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",j.level.getGameTime());row.put("cycle",CityLifeService.cycle(j.level.getServer()));
            row.put("worker",j.worker.id());row.put("location",j.worker.location());row.put("destination",j.worker.destination());row.put("trip",j.worker.trip());
            row.put("body",body==null?null:List.of(body.getX(),body.getY(),body.getZ()));row.put("body_lookup",body!=null&&j.level.getEntity(j.worker.id())==body);
            row.put("worker_routine",j.worker.routine());row.put("worker_health",j.worker.health());
            if(body!=null){
                row.put("on_ground",body.onGround());row.put("navigation_done",body.getNavigation().isDone());
                var path=body.getNavigation().getPath();row.put("navigation_target",path==null?null:path.getTarget().toShortString());
                row.put("navigation_reachable",path!=null&&path.canReach());
                try{
                    var work=Class.forName("com.huntersandgates.citylife.MunicipalRoadWork");
                    var current=work.getDeclaredMethod("current",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);current.setAccessible(true);
                    var present=work.getDeclaredMethod("body",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);present.setAccessible(true);
                    row.put("work_current",current.invoke(null,j.level,j.state,job));row.put("body_eligible",present.invoke(null,j.level,j.state,job)==body);
                }catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
            }
            row.put("replacement_variant",replacementTool);row.put("tool_leases",new ArrayList<>(toolLeases));row.put("saw_tool_break",sawToolBreak);row.put("saw_native_manufacture",sawManufacture);
            row.put("held",body==null?null:body.getMainHandItem().toString());row.put("walked",walked);row.put("target",target==null?null:target.toShortString());
            row.put("job",job==null?null:JsonParser.parseString(CityLifeCodec.encode(j.state)).getAsJsonObject().get("repairs"));
            row.put("treasury",j.state.publicBalance(0));row.put("company_cash",j.company.cash());row.put("company_sales",j.company.totalSales());row.put("company_wages",j.company.totalWages());row.put("worker_gold",j.worker.gold());
            row.put("source_inventory",j.sourceStock.saveWithFullMetadata(j.level.registryAccess()).toString());
            if(body!=null)row.put("native_body",body.saveWithoutId(new CompoundTag()).toString());
            tail.addLast(row);while(tail.size()>64)tail.removeFirst();if(milestone)milestones.add(row);return row;
        }
        String diagnostic(){return "waiting="+waiting+",started="+started+",tick="+j.level.getGameTime()+",worker="+j.worker.location()+"->"+j.worker.destination()+",body="+(body==null?null:body.position())+",job="+(job==null?null:job.complete())+",walked="+walked+",cook="+sawCook+",cargo="+sawCargo+",tool="+sawLease+",dig="+sawDig+",restored="+sawRestoration;}
        public void close(){
            if(closed)return;closed=true;RuntimeException failure=null;
            try{
                capture(passed?"passed_before_cleanup":"failed_before_cleanup",true);var report=new LinkedHashMap<String,Object>();
                report.put("passed",passed);report.put("scope","Original authored seven-reservation country road scene; native finite commissioning ore/tool, actual production, original worker travel, excavation/backfill/payment/return. No natural generation, crash atomicity, deceased-worker recovery or process restart claim.");
                report.put("infrastructure",j.plan.fingerprint());report.put("roads",j.road.fingerprint());report.put("work_tick_limit",WORK_TICKS);report.put("native_cycle_wait_limit",NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS);
                report.put("replacement_variant",replacementTool);report.put("declared_replacement_inputs",replacementTool?"Original single tool with seven durability; exactly three initial iron ingots and one oak log; no later item/fund injections":"Original full-durability commissioned tool only");report.put("tool_leases",toolLeases);report.put("saw_tool_break",sawToolBreak);report.put("saw_native_manufacture",sawManufacture);
                report.put("started",started);report.put("completed_tick",j.level.getGameTime());report.put("walked",walked);report.put("largest_ordinary_step",largestStep);report.put("tickets",tickets);report.put("milestones",milestones);report.put("tail",tail);report.put("diagnostic",diagnostic());
                var directory=Path.of("road-custody-evidence");Files.createDirectories(directory);Files.writeString(directory.resolve(receiptFile),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }catch(Exception error){failure=new IllegalStateException("Native work requires its retained original evidence",error);}
            finally{if(income!=null)income.close();try{j.close();}catch(RuntimeException error){if(failure==null)failure=error;else failure.addSuppressed(error);}}
            if(failure!=null)throw failure;
        }
    }
    private static long number(Object object,String name)throws Exception{var method=object.getClass().getDeclaredMethod(name);method.setAccessible(true);return ((Number)method.invoke(object)).longValue();}
    private static void field(Object object,String name,Object value)throws Exception{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);}
}
