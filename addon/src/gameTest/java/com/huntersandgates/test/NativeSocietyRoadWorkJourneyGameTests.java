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
    @GameTest(template="empty",batch="huntersgates_replayed_long_native_road_cover",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+2)
    public static void originalEngineerRecoversLongRoadCoverAtTheEarlierStalledNativeGeometry(GameTestHelper h)throws Exception{
        var run=new Work(h,false,false,true,new com.huntersandgates.transport.RoadNetworkPlan.Point(1116384,708544));
        NativeFixtureReadiness.run(h,"replayed_long_native_road_cover",
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),
                NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+1,
                ()->{try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}},run::close,run::diagnostic);
    }
    @GameTest(template="empty",batch="huntersgates_long_native_road_cover",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+2)
    public static void originalEngineerBuysMissingNativeCoverAcrossALongPaidRouteAndActuallyReopensRoad(GameTestHelper h)throws Exception{
        var run=new Work(h,false,false,true);
        NativeFixtureReadiness.run(h,"long_native_road_cover",
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),
                NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+1,
                ()->{try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}},run::close,run::diagnostic);
    }
    @GameTest(template="empty",batch="huntersgates_overlapping_native_road_work",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+2*WORK_TICKS+2)
    public static void originalEngineerFinishesTwoActualOverlappingFaultsWithoutReusingMaterialOrPayment(GameTestHelper h)throws Exception{
        var run=new Work(h,false,true);
        NativeFixtureReadiness.run(h,"overlapping_native_road_work",
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),
                NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+2*WORK_TICKS+1,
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
    @GameTest(template="empty",batch="huntersgates_ci_7625_long_road_geometry",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+2)
    public static void originalEngineerReplaysRecordedCiLongCoverGeometryWithoutExtraIntentInjection(GameTestHelper h)throws Exception{
        var run=new Work(h,false,false,true,new com.huntersandgates.transport.RoadNetworkPlan.Point(1_208_544,667_584),"ci-7625-long-cover",false);
        NativeFixtureReadiness.run(h,"ci_7625_long_road_geometry",
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),
                NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+WORK_TICKS+1,
                ()->{try{run.step();}catch(Exception error){throw new IllegalStateException(error);}},run::close,run::diagnostic);
    }
    static final class Work implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyMunicipalJourneyGameTests.Journey j;
        final boolean replayedGeometry;boolean staleWorkshopIntent,workIntentRecovered;
        final boolean overlappingFault,missingCover;boolean coverFault,sawCoverCargo;final int workLimit;CityLifeState.RepairJob firstJob,secondJob;final Set<UUID> cargoJobs=new LinkedHashSet<>(),digJobs=new LinkedHashSet<>();
        final boolean replacementTool;final String receiptFile;final Set<UUID> toolLeases=new LinkedHashSet<>();boolean sawToolBreak,sawManufacture;
        final List<Map<String,Object>> milestones=new ArrayList<>();final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        final Set<UUID> tickets=new LinkedHashSet<>();
        BlockPos target;CityLifeState.RepairJob job;NativeJourneyVillager body;
        Vec3 previous;long previousTick,waiting=-1,started=-1,baselineGold,baselineWages,baselineSales,baselineCompany;
        long baselinePool,baselineSettled,baselineCity,baselineInflow,baselineOutflow;
        long baselineAbstractStockCost;
        double walked,largestStep;boolean sawCook,sawCargo,sawLease,sawDig,sawRestoration,sawClosure,passed,closed;
        MunicipalRoadTool.Lease lease;NativeSocietyPaidHunterIncomeObservation income;
        Work(GameTestHelper h)throws Exception{this(h,false);}
        Work(GameTestHelper h,boolean replacementTool)throws Exception{this(h,replacementTool,false);}
        Work(GameTestHelper h,boolean replacementTool,boolean overlappingFault)throws Exception{
            this(h,replacementTool,overlappingFault,false);
        }
        Work(GameTestHelper h,boolean replacementTool,boolean overlappingFault,boolean missingCover)throws Exception{
            this(h,replacementTool,overlappingFault,missingCover,null);
        }
        Work(GameTestHelper h,boolean replacementTool,boolean overlappingFault,boolean missingCover,com.huntersandgates.transport.RoadNetworkPlan.Point sceneOrigin)throws Exception{
            this(h,replacementTool,overlappingFault,missingCover,sceneOrigin,null);
        }
        Work(GameTestHelper h,boolean replacementTool,boolean overlappingFault,boolean missingCover,com.huntersandgates.transport.RoadNetworkPlan.Point sceneOrigin,String receiptPrefix)throws Exception{
            this(h,replacementTool,overlappingFault,missingCover,sceneOrigin,receiptPrefix,true);
        }
        Work(GameTestHelper h,boolean replacementTool,boolean overlappingFault,boolean missingCover,com.huntersandgates.transport.RoadNetworkPlan.Point sceneOrigin,String receiptPrefix,boolean competingIntentControl)throws Exception{
            if(receiptPrefix!=null&&!receiptPrefix.matches("[a-z0-9-]{1,64}"))throw new IllegalArgumentException("Invalid separate native receipt name");
            if(missingCover&&(replacementTool||overlappingFault))throw new IllegalArgumentException("Separate lost-cover native work contract");
            this.missingCover=missingCover;this.replayedGeometry=sceneOrigin!=null&&competingIntentControl;
            if(replacementTool&&overlappingFault)throw new IllegalArgumentException("Separate native work contracts");
            this.h=h;this.replacementTool=replacementTool;this.overlappingFault=overlappingFault;
            workLimit=overlappingFault?NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+2*WORK_TICKS:WORK_TICKS;
            receiptFile=receiptPrefix!=null?receiptPrefix+"-pre-casualty-helper.json":missingCover?(sceneOrigin==null?"complete-native-road-work-long-cover.json":"complete-native-road-work-long-cover-replayed.json"):overlappingFault?"complete-native-road-work-overlap.json":replacementTool?"complete-native-road-work-tool-replacement.json":"complete-native-road-work.json";
            j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,receiptPrefix!=null?receiptPrefix+"-scene.json":missingCover?(sceneOrigin==null?"road-work-long-cover-scene.json":"road-work-long-cover-replayed-scene.json"):overlappingFault?"road-work-overlap-scene.json":replacementTool?"road-work-tool-replacement-scene.json":"road-work-scene.json",true,overlappingFault||missingCover,missingCover,sceneOrigin);
            if(missingCover){
                boolean inserted=false;for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).isEmpty()){
                    j.sourceStock.setItem(slot,new ItemStack(Items.COBBLESTONE));inserted=true;break;
                }
                h.assertTrue(inserted&&count(Items.COBBLESTONE)==1&&j.path.distance()>192,"One finite initial source cobblestone and an original route beyond WALK admission define the separate paid cover scenario");
            }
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
            j.state.density(1);body=new NativeJourneyVillager(j.level,j.state);j.body=body;if(missingCover)body.observeWorkTransfers();
            body.setUUID(j.worker.id());body.setPersistenceRequired();body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            previous=Vec3.atBottomCenterOf(j.source.entrance());body.setPos(previous);
            h.assertTrue(j.level.addFreshEntity(body)&&j.level.getEntity(j.worker.id())==body&&!body.isNoAi()&&!body.isNoGravity(),
                    "One initial original UUID is published with normal native movement and gravity");
            started=previousTick=j.level.getGameTime();baselineGold=j.worker.gold();baselineWages=j.company.totalWages();baselineSales=j.company.totalSales();baselineCompany=j.company.cash()+j.company.totalWages();baselineAbstractStockCost=abstractStockCost();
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
            h.assertTrue(now==previousTick+1&&now-started<workLimit,"The complete original workforce journey retains its actual native tick budget: "+diagnostic());
            h.assertTrue(j.level.getEntity(j.worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isNoGravity()
                    &&(!body.isNoAi()||ownedRide()),"Every work frame retains the same original living native body with ordinary physics or its exact actual seat");
            var frame=body.movement(previous,previousTick);h.assertTrue(frame.valid(),"Native work movement cannot borrow another seating/exit or hide a relocation: "+frame);
            walked+=frame.ordinaryDistance();largestStep=Math.max(largestStep,frame.ordinaryDistance());previous=body.position();previousTick=now;
            if(j.worker.trip()!=null)tickets.add(j.worker.trip());
            verifyMoney();
            if(overlappingFault&&firstJob!=null&&job==firstJob&&firstJob.complete()){
                h.assertTrue(firstJob.restored()==1,"The original first fault really settled and finished before its queued successor");job=secondJob;j.job=job;capture("original_first_job_returned_and_released_overlap",true);
            }
            var a=access();
            if(a==null){
                var row=JsonParser.parseString(CityLifeCodec.encode(j.state)).getAsJsonObject().getAsJsonArray("repairs").asList().stream().map(JsonElement::getAsJsonObject).filter(r->r.get("id").getAsString().equals(job.id().toString())).findFirst().orElseThrow();
                h.assertTrue(overlappingFault&&job==secondJob&&row.has("roadDeferred")&&job.repairWorker()==null&&job.repairCargo()==null&&!job.complete(),"A queued actual second fault grants no worker, cargo or exposed write before its own current cover admission");
                if((now-started)%20==0)capture("queued_second_fault_waits_ordinary_native_maturity",false);return;
            }
            if(job.repairCargo()!=null){
                h.assertTrue(job.repairCargo().supplier().equals(j.source.id())&&job.repairCargo().carrier().equals(j.worker.id())&&job.repairCargo().item().equals("minecraft:copper_block"),"Only the actual source replacement is in the original worker's unpaid repair custody");sawCargo=true;cargoJobs.add(job.id());
            }
            var actualLease=MunicipalRoadTool.ownership(body.getMainHandItem());
            if(actualLease.isPresent()){
                h.assertTrue(sawCargo||a.get("placed").getAsBoolean(),"The original native raw production finishes before borrowing its only source tool");
                if(lease==null)lease=actualLease.get();
                toolLeases.add(actualLease.get().id());
                h.assertTrue((replacementTool||overlappingFault||lease.equals(actualLease.get()))&&count(Items.IRON_PICKAXE)==0&&CityLifeService.persistedNativeView(body),"One exact actual tool and persistent original body carry the saved lease through work");sawLease=true;
            }
            if(replacementTool&&sawLease&&!a.has("tool")&&!a.get("placed").getAsBoolean()&&body.getMainHandItem().isEmpty()&&count(Items.IRON_PICKAXE)==0)sawToolBreak=true;
            if(replacementTool&&sawToolBreak&&count(Items.IRON_PICKAXE)==1&&count(Items.IRON_INGOT)==0&&count(Items.OAK_LOG)==0
                    &&count(Items.OAK_PLANKS)==2&&count(Items.STICK)==2)sawManufacture=true;
            if(a.get("harvested").getAsLong()!=0){sawDig=true;digJobs.add(job.id());}
            if(a.get("placed").getAsBoolean()){
                h.assertTrue(sawCargo&&sawLease&&sawDig,"A paid road placement follows real replacement custody, actual tool travel and native excavation");
                if(j.level.getBlockState(target).is(Blocks.COPPER_BLOCK))sawRestoration=true;
            }
            if(overlappingFault&&secondJob==null&&a.get("placed").getAsBoolean()&&!job.complete()){
                h.assertTrue(a.has("settledMaterial")&&j.level.getBlockState(target).is(Blocks.COPPER_BLOCK),"The real paid first write precedes its separate new native fault");
                var record=Class.forName("com.huntersandgates.citylife.MunicipalRoadRepair").getDeclaredMethod("recordThreatened",ServerLevel.class,CityLifeState.class,BlockPos.class);record.setAccessible(true);
                firstJob=job;secondJob=(CityLifeState.RepairJob)record.invoke(null,j.level,j.state,target);
                h.assertTrue(secondJob!=null&&secondJob.repairWorker()==null&&secondJob.repairCargo()==null,"Original intact pre-damage authority retains the second actual claim while old excavation is still owned");
                var saved=CityLifeCodec.encode(j.state);h.assertTrue(saved.equals(CityLifeCodec.encode(CityLifeCodec.decode(saved))),"The actual active/queued same-cell owners round-trip without payment or stock");
                h.assertTrue(j.level.setBlock(target,Blocks.AIR.defaultBlockState(),2)&&j.level.getBlockState(target).isAir(),"Only the declared second native fault removes the actually paid original conduit");
                h.assertTrue(record.invoke(null,j.level,j.state,target)==null,"A missing target cannot duplicate a queued actual pre-damage claim");capture("second_actual_pre_damage_claim_waits_old_access",true);
            }
            if(replayedGeometry&&!staleWorkshopIntent&&a.get("excavation").getAsInt()>0&&!a.get("placed").getAsBoolean()){
                // One declared competing vanilla POI instruction, not a body
                // relocation or disabled AI. The original active work owner
                // must recover the same worker through native movement.
                body.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,
                        new net.minecraft.world.entity.ai.memory.WalkTarget(j.source.entrance(),.8f,0));
                staleWorkshopIntent=true;capture("declared_competing_native_workshop_walk",true);
            }
            if(replayedGeometry&&staleWorkshopIntent){
                var intent=body.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).orElse(null);
                if(intent!=null&&!intent.getTarget().currentBlockPosition().equals(j.source.entrance()))workIntentRecovered=true;
            }
            if(missingCover&&!coverFault&&a.get("backfill").getAsInt()>0){
                var parts=a.getAsJsonArray("parts");var part=parts.get(parts.size()-a.get("backfill").getAsInt()).getAsJsonObject();
                var before=part.getAsJsonObject("before").getAsJsonObject("position");var position=new BlockPos(before.get("x").getAsInt(),before.get("y").getAsInt(),before.get("z").getAsInt());
                h.assertTrue(part.get("item").getAsString().equals("minecraft:cobblestone")&&j.level.getBlockState(position).is(Blocks.COBBLESTONE),"Only actually restored original cobblestone is removed by the declared second native cover fault");
                h.assertTrue(j.level.setBlock(position,Blocks.AIR.defaultBlockState(),2)&&j.level.getBlockState(position).isAir(),"The actual missing cover needs fresh finite source material, never a harvest replay");
                coverFault=true;capture("actual_backfilled_native_cover_removed",true);
            }
            if(missingCover&&a.has("coverCargo"))sawCoverCargo=true;
            var furnace=j.level.getBlockEntity(MunicipalOreYard.furnace(j.source));
            if(furnace instanceof AbstractFurnaceBlockEntity nativeFurnace){var nativeTag=nativeFurnace.saveWithFullMetadata(j.level.registryAccess());if(nativeTag.getShort("CookTime")>0)sawCook=true;}
            if(a.get("excavation").getAsInt()>0&&!a.get("placed").getAsBoolean()){
                var from=Vec3.atBottomCenterOf(target).add(-12,3,0);var to=from.add(24,0,0);
                if(com.huntersandgates.transport.roads.RoadFurnitureServer.shouldStop(j.level,from,to,new Vec3(1,0,0)))sawClosure=true;
            }
            if((now-started)%20==0)capture("ordinary_native_road_work",false);
            if(!job.complete())return;
            h.assertTrue(sawCook&&sawCargo&&sawLease&&sawDig&&sawRestoration&&sawClosure&&walked>32,
                    "Completion requires actual native production, finite material/tool travel, excavation, physical road hold, restoration and return: "+diagnostic());
            h.assertTrue(j.worker.trip()==null&&j.worker.destination().isEmpty()&&j.worker.location().equals(j.source.id())
                    &&j.company.totalSales()==baselineSales+18*(overlappingFault?2:1)+(missingCover?2:0)&&j.company.cash()+j.company.totalWages()+abstractStockCost()-baselineAbstractStockCost==baselineCompany+19*(overlappingFault?2:1)+(missingCover?2:0),
                    "Each actual attended restoration transfers exactly its original material price and work fee; actual legacy workshop stock purchases retain their separately priced cost before the same engineer returns");
            h.assertTrue(a.get("backfill").getAsInt()==a.getAsJsonArray("parts").size()&&!a.has("tool")&&job.repairCargo()==null
                    &&!CityLifeService.persistedNativeView(body)&&MunicipalPowerFixtures.intact(j.level.getBlockState(target),Blocks.COPPER_BLOCK),
                    "The original saved job retires only after actual backfill, tool return and a physically functioning native conduit");
            h.assertTrue(count(Items.IRON_PICKAXE)==1&&sourceToolDamage()>0,"The same finite native tool returns worn to original stock without reissue");
            h.assertTrue(CityLifeCodec.encode(j.state).equals(CityLifeCodec.encode(CityLifeCodec.decode(CityLifeCodec.encode(j.state)))),"The complete saved work, country authority and material receipts round-trip exactly");
            if(replacementTool)h.assertTrue(sawToolBreak&&sawManufacture&&toolLeases.size()==2&&count(Items.IRON_INGOT)==0&&count(Items.OAK_LOG)==0
                    &&count(Items.OAK_PLANKS)==2&&count(Items.STICK)==2,"The actual mid-work break requires a real return, complete finite native manufacture, second exact tool lease, resumed same work and worn replacement return");
            if(overlappingFault)h.assertTrue(firstJob!=null&&firstJob.complete()&&firstJob.restored()==1&&secondJob==job&&secondJob.restored()==1
                    &&cargoJobs.size()==2&&digJobs.size()==2&&toolLeases.size()==2,"Both actual faults require distinct original material custody, native digging, actual payment, full backfill and returned tool before completion");
            if(missingCover){
                int paidLongRides=0,walkingTransfers=0;
                for(var ticket:TransportService.state(j.level.getServer()).trips())if(ticket.actor().equals(new Actor(ActorKind.CIVILIAN,j.worker.id()))&&tickets.contains(ticket.id())){
                    var routes=ticket.routes().stream().map(id->TransportService.state(j.level.getServer()).route(id)).toList();
                    if(ticket.paid()>0&&routes.stream().anyMatch(r->r.mode()==Mode.TAXI&&r.distance()>192))paidLongRides++;
                    if(routes.size()>1&&routes.stream().anyMatch(r->r.mode()==Mode.WALK)
                            &&routes.stream().filter(r->r.mode()==Mode.WALK).allMatch(r->r.distance()<=192&&r.fare()==0))walkingTransfers++;
                }
                h.assertTrue(paidLongRides>=2&&walkingTransfers>=2,"Actual paid long commutes and separately completed mixed public transfers with original bounded zero-fare walking legs must both occur");
            }
            if(missingCover)h.assertTrue(coverFault&&sawCoverCargo&&count(Items.COBBLESTONE)==0&&tickets.size()>=4&&j.path.distance()>192,
                    "A real post-backfill fault consumes the one finite source cover through actual paid long-road commutes and usable original public walking transfers, exact extra material settlement, complete physical backfill and worn tool return");
            if(replayedGeometry)h.assertTrue(staleWorkshopIntent&&workIntentRecovered,
                    "The actual competing vanilla workshop instruction is replaced by the original admitted work duty without moving, replacing or disabling its native actor");
            passed=j.passed=true;capture("complete_native_road_work_and_return",true);close();h.succeed();
        }
        void verifyMoney()throws Exception{
            var money=money();long settlement=number(money,"settledCountryZero")-baselineSettled;long workerPaid=0;
            for(var ticket:TransportService.state(j.level.getServer()).trips())if(ticket.actor().equals(new Actor(ActorKind.CIVILIAN,j.worker.id())))workerPaid=Math.addExact(workerPaid,ticket.paid());
            h.assertTrue(income.problem()==null&&number(money,"total")==baselinePool+income.totalCredited(),"Original whole-account money changes only through exact observed native market receipts: "+income.problem());
            h.assertTrue(j.state.totalGold()==baselineCity+settlement-workerPaid&&j.state.externalInflow()==baselineInflow+settlement&&j.state.externalOutflow()==baselineOutflow+workerPaid,
                    "Original city accounts retain actual fare escrow/settlement and no synthetic repair income");
            h.assertTrue(j.worker.gold()==baselineGold+j.company.totalWages()-baselineWages-workerPaid,"The original worker pays its exact original trips from savings and ordinary employer wages");
        }
        // The native recipe/barrel never reads this separate legacy stock.
        // Its actual ordinary daily purchases still debit the same employer
        // during a two-slot journey and must retain their exact cost.
        long abstractStockCost(){return j.company.stock().entrySet().stream().mapToLong(e->Math.multiplyExact((long)e.getValue(),e.getKey().supplierPrice())).sum();}
        Object money()throws Exception{var method=j.getClass().getDeclaredMethod("moneyBoundary");method.setAccessible(true);return method.invoke(j);}
        int count(net.minecraft.world.item.Item item){int n=0;for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).is(item))n+=j.sourceStock.getItem(slot).getCount();return n;}
        int sourceToolDamage(){for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).is(Items.IRON_PICKAXE))return j.sourceStock.getItem(slot).getDamageValue();return -1;}
        /** Diagnosis only after the unchanged original work deadline has
         * failed. Native path queries never move this body, edit memory,
         * change the failed result or participate in acceptance. The original
         * before-cleanup capture is taken before these bounded queries. */
        Map<String,Object> postFailureExitPaths(){
            var row=new LinkedHashMap<String,Object>();
            row.put("scope","POST_FAILURE_NATIVE_PATH_DIAGNOSIS_ONLY_NO_ACCEPTANCE");
            if(passed||body==null||job==null||started<0||j.level.getGameTime()-started<workLimit)return row;
            var f=InfrastructureServer.facility(j.level,job.facility()).orElse(null);if(f==null)return row;
            row.put("inside_original_facility",f.usableBounds().contains(body.position()));
            var probes=new ArrayList<Map<String,Object>>();
            var entry=f.entrance();
            for(var feet:List.of(entry,entry.relative(f.facing().getOpposite(),1),entry.relative(f.facing(),2))){
                var probe=new LinkedHashMap<String,Object>();probe.put("original_entrance_candidate",feet.toShortString());
                probe.put("loaded",j.level.hasChunkAt(feet));
                if(j.level.hasChunkAt(feet)){
                    probe.put("native_block",j.level.getBlockState(feet).toString());
                    var path=body.getNavigation().createPath(feet,0);
                    probe.put("native_path_exists",path!=null);probe.put("native_path_reaches",path!=null&&path.canReach());
                    probe.put("native_path_end",path==null||path.getEndNode()==null?null:path.getEndNode().asBlockPos().toShortString());
                }
                probes.add(probe);
            }
            row.put("original_native_entrance_paths",probes);return row;
        }
        Map<String,Object> capture(String stage,boolean milestone){
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",j.level.getGameTime());row.put("cycle",CityLifeService.cycle(j.level.getServer()));
            row.put("worker",j.worker.id());row.put("location",j.worker.location());row.put("destination",j.worker.destination());row.put("trip",j.worker.trip());
            row.put("body",body==null?null:List.of(body.getX(),body.getY(),body.getZ()));row.put("body_lookup",body!=null&&j.level.getEntity(j.worker.id())==body);
            row.put("worker_routine",j.worker.routine());row.put("worker_health",j.worker.health());
            if(j.worker.trip()!=null){
                var ticket=TransportService.trip(j.level.getServer(),j.worker.trip());
                if(ticket!=null){
                    row.put("actual_trip",Map.of("id",ticket.id(),"status",ticket.status(),"route",ticket.currentRoute(),"materialized",ticket.materialized(),"elapsed",ticket.elapsed()));
                    if(ticket.vehicle()!=null)row.put("actual_vehicle",com.huntersandgates.transport.vehicle.RoadTrafficServer.diagnostics(j.level,ticket.vehicle()));
                }
            }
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
            row.put("actual_legacy_workshop_stock",j.company.stock());row.put("actual_legacy_workshop_stock_cost",abstractStockCost());row.put("initial_legacy_workshop_stock_cost",baselineAbstractStockCost);
            if(body!=null&&job!=null&&!job.complete())try{
                var actualAccess=access();
                if(actualAccess!=null&&actualAccess.get("placed").getAsBoolean()&&actualAccess.get("backfill").getAsInt()<actualAccess.getAsJsonArray("parts").size()){
                    int index=actualAccess.getAsJsonArray("parts").size()-1-actualAccess.get("backfill").getAsInt();
                    var part=actualAccess.getAsJsonArray("parts").get(index).getAsJsonObject();var p=part.getAsJsonObject("before").getAsJsonObject("position");
                    var position=new BlockPos(p.get("x").getAsInt(),p.get("y").getAsInt(),p.get("z").getAsInt());
                    var work=Class.forName("com.huntersandgates.citylife.MunicipalRoadWork");
                    var occupied=work.getDeclaredMethod("protectedOrOccupied",ServerLevel.class,BlockPos.class);occupied.setAccessible(true);
                    var observed=new LinkedHashMap<String,Object>();observed.put("index",index);observed.put("target",position.toShortString());
                    observed.put("actual",j.level.getBlockState(position).toString());observed.put("attended",MunicipalRoadWorkAttendance.read(j.level,body,position));
                    observed.put("protected_or_occupied",occupied.invoke(null,j.level,position));
                    observed.put("occupants",j.level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(position),e->e instanceof net.minecraft.world.entity.LivingEntity||e.canBeCollidedWith()).stream().limit(8).map(e->e.getClass().getSimpleName()+"/"+e.getUUID()+"/"+e.position()).toList());
                    var stances=new ArrayList<String>();var spawn=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);spawn.setAccessible(true);
                    for(int rise=-2;rise<=6;rise++)for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL)for(int distance=1;distance<=3;distance++){
                        var feet=position.relative(direction,distance).above(rise);var point=Vec3.atBottomCenterOf(feet);
                        if(point.distanceToSqr(Vec3.atCenterOf(position))>36||!(Boolean)spawn.invoke(null,j.level,feet,body))continue;
                        var hit=j.level.clip(new net.minecraft.world.level.ClipContext(point.add(0,body.getEyeHeight(),0),Vec3.atCenterOf(position),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,body));
                        if(hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS||hit.getBlockPos().equals(position))stances.add(feet.toShortString());
                    }
                    observed.put("supported_clear_stances",stances);row.put("actual_backfill_gate",observed);
                }
            }catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
            row.put("source_inventory",j.sourceStock.saveWithFullMetadata(j.level.registryAccess()).toString());
            if(body!=null)row.put("native_body",body.saveWithoutId(new CompoundTag()).toString());
            if(body!=null&&job!=null)row.put("passive_original_work_gates",NativeRoadWorkRefusalObservation.read(j.level,j.state,job,j.worker,body));
            tail.addLast(row);while(tail.size()>64)tail.removeFirst();if(milestone)milestones.add(row);return row;
        }
        String diagnostic(){return "waiting="+waiting+",started="+started+",tick="+j.level.getGameTime()+",worker="+j.worker.location()+"->"+j.worker.destination()+",body="+(body==null?null:body.position())+",job="+(job==null?null:job.complete())+",walked="+walked+",cook="+sawCook+",cargo="+sawCargo+",tool="+sawLease+",dig="+sawDig+",restored="+sawRestoration;}
        public void close(){
            if(closed)return;closed=true;RuntimeException failure=null;
            try{
                capture(passed?"passed_before_cleanup":"failed_before_cleanup",true);var report=new LinkedHashMap<String,Object>();
                report.put("passed",passed);report.put("scope",(missingCover?"Original authored eight-reservation country road scene with a real public bus stop; ":"Original authored seven-reservation country road scene; ")+" native finite commissioning ore/tool, actual production, original worker travel, excavation/backfill/payment/return. No natural generation, crash atomicity, deceased-worker recovery or process restart claim.");
                report.put("infrastructure",j.plan.fingerprint());report.put("roads",j.road.fingerprint());report.put("work_tick_limit",workLimit);report.put("native_cycle_wait_limit",NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS);
                report.put("declared_cover_inputs",missingCover?"One actual initial supplier cobblestone; only a declared second physical fault removes one actually backfilled block; no later item or fund injection":"No extra cover input");
                var actualTransport=TransportService.state(j.level.getServer());
                report.put("actual_worker_itineraries",actualTransport.trips().stream().filter(t->tickets.contains(t.id())&&t.actor().equals(new Actor(ActorKind.CIVILIAN,j.worker.id())))
                        .map(t->Map.of("ticket",t,"routes",t.routes().stream().map(actualTransport::route).toList())).toList());
                report.put("replayed_geometry",replayedGeometry);report.put("declared_competing_workshop_walk",staleWorkshopIntent);report.put("native_work_intent_recovered",workIntentRecovered);
                report.put("missing_cover_variant",missingCover);report.put("actual_cover_fault",coverFault);report.put("actual_cover_cargo",sawCoverCargo);report.put("original_work_route_distance",j.path.distance());
                report.put("overlap_variant",overlappingFault);report.put("cargo_jobs",cargoJobs);report.put("dig_jobs",digJobs);report.put("first_job",firstJob==null?null:firstJob.id());report.put("second_job",secondJob==null?null:secondJob.id());
                report.put("replacement_variant",replacementTool);report.put("declared_replacement_inputs",replacementTool?"Original single tool with seven durability; exactly three initial iron ingots and one oak log; no later item/fund injections":"Original full-durability commissioned tool only");report.put("tool_leases",toolLeases);report.put("saw_tool_break",sawToolBreak);report.put("saw_native_manufacture",sawManufacture);
                report.put("started",started);report.put("completed_tick",j.level.getGameTime());report.put("walked",walked);report.put("largest_ordinary_step",largestStep);report.put("tickets",tickets);report.put("milestones",milestones);report.put("tail",tail);report.put("diagnostic",diagnostic());if(!passed&&started>=0&&j.level.getGameTime()-started>=workLimit)report.put("post_failure_native_exit_path_probe",postFailureExitPaths());
                var directory=Path.of("road-custody-evidence");Files.createDirectories(directory);Files.writeString(directory.resolve(receiptFile),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }catch(Exception error){failure=new IllegalStateException("Native work requires its retained original evidence",error);}
            finally{if(income!=null)income.close();try{j.close();}catch(RuntimeException error){if(failure==null)failure=error;else failure.addSuppressed(error);}}
            if(failure!=null)throw failure;
        }
    }
    private static final class MunicipalRoadWorkAttendance{
        static boolean read(ServerLevel level,net.minecraft.world.entity.npc.Villager body,BlockPos target)throws ReflectiveOperationException{
            var method=Class.forName("com.huntersandgates.citylife.MunicipalRoadWork").getDeclaredMethod("attended",ServerLevel.class,net.minecraft.world.entity.npc.Villager.class,BlockPos.class);method.setAccessible(true);
            return (Boolean)method.invoke(null,level,body,target);
        }
    }
    private static long number(Object object,String name)throws Exception{var method=object.getClass().getDeclaredMethod(name);method.setAccessible(true);return ((Number)method.invoke(object)).longValue();}
    private static void field(Object object,String name,Object value)throws Exception{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);}
}
