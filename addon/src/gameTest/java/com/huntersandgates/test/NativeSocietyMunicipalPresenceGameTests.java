package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalPlantFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.MunicipalPlantCustody;
import com.huntersandgates.citylife.MunicipalPlantOperations;
import com.huntersandgates.citylife.MunicipalRepairSupply;
import com.huntersandgates.citylife.MunicipalUtilityLoading;
import com.huntersandgates.citylife.MunicipalWaterMaintenance;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored local-worksite regression with a real distant hospital customer.
 * The existing presence owner must create the original employee. Only native
 * navigation and inventory callbacks can extract, carry and deliver stock.
 * This is not a generated-district or inter-property commute receipt. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalPresenceGameTests {
    private NativeSocietyMunicipalPresenceGameTests() {}

    @GameTest(template="empty",batch="huntersgates_distant_municipal_presence",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1201)
    public static void distantHospitalCustomerKeepsOriginalEngineerWorkingAndRetainsCargoOnDeparture(GameTestHelper helper)throws Exception {
        new Journey(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_distant_municipal_presence_guards",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+61)
    public static void distantMunicipalPresenceRejectsUnassignedPrivateStaleAndZeroDensityOwners(GameTestHelper helper)throws Exception {
        new Guards(helper).start();
    }

    @GameTest(template="empty",batch="huntersgates_distant_municipal_global_repair",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+121)
    public static void departedCustomerRetiresAssignedEngineerBeforeGlobalRepairOutsidePersonCursor(GameTestHelper helper)throws Exception {
        new RepairDeparture(helper).start();
    }

    /** Admission only: an actual paid original duty ticket may publish its
     * original employee at a ticking leased endpoint, beyond the customer's
     * ordinary view radius. This does not claim an authored road journey. */
    @GameTest(template="empty",batch="huntersgates_distant_municipal_transit",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+61)
    public static void distantPaidMunicipalDutyAdmitsOnlyItsOriginalTransitPassenger(GameTestHelper helper)throws Exception {
        var f=new Fixture(helper);
        NativeFixtureReadiness.run(helper,"distant_municipal_transit",()->f.ready(60),60,()->{
            try {
                f.requireCycle(60);f.declareDuty();f.state.density(1);
                var supplierStock=(BarrelBlockEntity)f.level.getBlockEntity(MunicipalRepairSupply.locker(f.supplier));
                supplierStock.setItem(0,new ItemStack(Items.CHARCOAL));supplierStock.setChanged();
                MunicipalPlantOperations.advance(f.level,f.state,f.plan,CityLifeService.cycle(f.level.getServer()));
                var job=f.job();
                helper.assertTrue(job!=null&&job.worker().equals(f.worker.id())&&job.supplier().equals(f.supplier.id())
                                &&job.phase()==MunicipalPlantCustody.Phase.PICKUP&&job.count()==0,
                        "The original finite supplier creates only the original engineer's unladen procurement reservation");
                var transport=TransportService.state(f.level.getServer());
                transport.register(new TransportState.Route("municipal/transit/admission",f.source.id(),f.supplier.id(),
                        TransportState.Mode.TAXI,0,256,1,64,1,TransportState.ServiceStatus.READY,"authored-admission-only",List.of()));
                long before=f.worker.gold();
                var purchase=TransportService.requestTrip(f.level.getServer(),f.worker.id(),TransportState.ActorKind.CIVILIAN,
                        f.source.id(),f.supplier.id(),TransportState.Purpose.COMMUTE,1);
                helper.assertTrue(purchase.ok()&&f.worker.gold()==before-1,"The original account actually pays the declared taxi fare");
                field(f.worker,"trip",purchase.tripId());field(f.worker,"destination",f.supplier.id());field(f.worker,"routine",CityLifeState.Routine.COMMUTING);
                var boarding=f.source.entrance();var originalStock=f.nativeOwners();long total=f.state.totalGold();
                f.assertDistantCustomer();
                f.state.density(0);
                helper.assertTrue(CityLifeService.prepareTransitPassenger(f.level,f.worker.id(),purchase.tripId(),boarding)==null,"Zero density cannot publish a remote duty passenger");
                helper.assertTrue(CityLifeService.mayAdvanceOffscreen(f.level.getServer(),purchase.tripId()),
                        "Explicit zero civilian density retains its ordinary offscreen simulation policy");
                f.state.density(1);var jobs=plantJobs(f.state);jobs.remove(f.source.id());
                helper.assertTrue(CityLifeService.prepareTransitPassenger(f.level,f.worker.id(),purchase.tripId(),boarding)==null,"An unrelated paid commute cannot borrow public utility demand");
                helper.assertTrue(CityLifeService.mayAdvanceOffscreen(f.level.getServer(),purchase.tripId()),
                        "An unrelated remote commute keeps its original logical policy without an assigned physical duty");
                jobs.put(f.source.id(),job);
                var owner=f.state.property(f.source.id()).owner();field(f.state.property(f.source.id()),"owner",CityLifeState.Owner.player(f.observer.player.getUUID()));
                helper.assertTrue(CityLifeService.prepareTransitPassenger(f.level,f.worker.id(),purchase.tripId(),boarding)==null,"A private property cannot borrow a stale public lease");
                helper.assertTrue(CityLifeService.mayAdvanceOffscreen(f.level.getServer(),purchase.tripId()),
                        "A private facility cannot borrow the public physical-duty hold");
                field(f.state.property(f.source.id()),"owner",owner);
                f.observer.player.setGameMode(GameType.SPECTATOR);
                helper.assertTrue(CityLifeService.prepareTransitPassenger(f.level,f.worker.id(),purchase.tripId(),boarding)==null,"Spectator demand cannot publish an unattended duty passenger");
                helper.assertTrue(CityLifeService.mayAdvanceOffscreen(f.level.getServer(),purchase.tripId()),
                        "Spectator-only demand does not claim a physical public-duty hold");
                f.observer.player.setGameMode(GameType.SURVIVAL);
                helper.assertTrue(transport.options().trafficDensity()>0,
                        "This control uses actual enabled traffic, not the explicit zero-traffic simulation mode");
                helper.assertTrue(!CityLifeService.mayAdvanceOffscreen(f.level.getServer(),purchase.tripId()),
                        "The original paid assigned duty cannot finish logically while its actual distant customer requires physical transit");
                var body=CityLifeService.prepareTransitPassenger(f.level,f.worker.id(),purchase.tripId(),boarding);
                helper.assertTrue(body!=null&&body.getUUID().equals(f.worker.id())&&body.isAlive()
                                &&f.level.getEntity(f.worker.id())==body&&f.level.isPositionEntityTicking(body.blockPosition()),
                        "Real customer demand admits the exact paid original engineer at its original ticking endpoint beyond96 blocks");
                helper.assertTrue(CityLifeService.prepareTransitPassenger(f.level,f.worker.id(),purchase.tripId(),boarding)==body
                                &&f.job()==job&&job.count()==0&&originalStock.equals(f.nativeOwners())&&f.state.totalGold()==total
                                &&supplierStock.getItem(0).getCount()==1,
                        "Repeated boarding retains one native identity and the untouched finite cargo owners and money");
                helper.assertTrue(!CityLifeService.mayAdvanceOffscreen(f.level.getServer(),purchase.tripId()),
                        "Publishing the actual original engineer cannot reopen offscreen arrival while it walks to its paid taxi");
                f.materialize(f.state,f.worker,f.plan);
                helper.assertTrue(f.level.getEntity(f.worker.id())==body&&!body.isRemoved()&&body.isAlive(),
                        "Ordinary presence advancement retains the same distant paid duty passenger while it walks to board");
                f.observer.player.setGameMode(GameType.SPECTATOR);f.materialize(f.state,f.worker,f.plan);
                helper.assertTrue(body.isRemoved()&&f.level.getEntity(f.worker.id())==null&&f.job()==job&&job.count()==0
                                &&supplierStock.getItem(0).is(Items.CHARCOAL)&&supplierStock.getItem(0).getCount()==1
                                &&f.worker.trip().equals(purchase.tripId())&&f.state.totalGold()==total,
                        "Real customer demand ending retires the unboarded view without cancelling custody, consuming stock or refunding the fare");
                f.close();helper.succeed();
            } catch(ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
        },f::close,f::diagnostic);
    }

    /** Admission only. One explicitly authored pre-existing carried bucket is
     * debited from its original native barrel before declaring saved custody.
     * This does not claim extraction, pickup travel or a completed delivery. */
    @GameTest(template="empty",batch="huntersgates_distant_municipal_loaded_transit",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+61)
    public static void distantPaidLoadedRepairDutyCannotFinishBeforePhysicalArrival(GameTestHelper helper)throws Exception{
        var f=new Fixture(helper);
        NativeFixtureReadiness.run(helper,"distant_municipal_loaded_transit",()->f.ready(60),60,()->{
            try{
                f.requireCycle(60);f.declareDuty();f.state.density(1);
                var cistern=MunicipalWaterFixtures.cistern(f.source,0);f.put(cistern,Blocks.CAULDRON.defaultBlockState());
                var observe=MunicipalWaterMaintenance.class.getDeclaredMethod("observe",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,long.class);observe.setAccessible(true);
                observe.invoke(null,f.level,f.state,f.plan,CityLifeService.cycle(f.level.getServer()));
                var job=f.state.repairs().stream().filter(j->j.facility().equals(f.source.id())
                        &&j.work()==CityLifeState.RepairWork.WATER_REFILL).findFirst().orElseThrow();
                var supplierStock=(BarrelBlockEntity)f.level.getBlockEntity(MunicipalRepairSupply.locker(f.supplier));
                helper.assertTrue(supplierStock.isEmpty(),"The declared carried component begins with no hidden supplier item");
                supplierStock.setItem(0,new ItemStack(Items.WATER_BUCKET));
                var held=supplierStock.removeItem(0,1);supplierStock.setChanged();
                helper.assertTrue(held.is(Items.WATER_BUCKET)&&held.getCount()==1&&supplierStock.isEmpty(),
                        "One declared native item is removed exactly once before saved component custody, never duplicated");
                field(job,"repairWorker",f.worker.id());
                var cargo=new CityLifeState.RepairCargo(f.supplier.id(),f.worker.id(),"minecraft:water_bucket",job.cursor());
                field(job,"repairCargo",cargo);
                field(f.worker,"location",f.supplier.id());field(f.worker,"destination","");
                var boarding=f.supplier.entrance();
                field(f.worker,"position",new CityLifeState.Position(boarding.getX(),boarding.getY(),boarding.getZ()));
                var transport=TransportService.state(f.level.getServer());
                transport.register(new TransportState.Route("municipal/transit/loaded-admission",f.supplier.id(),f.source.id(),
                        TransportState.Mode.TAXI,0,256,1,64,1,TransportState.ServiceStatus.READY,"authored-loaded-admission-only",List.of()));
                long before=f.worker.gold();
                var purchase=TransportService.requestTrip(f.level.getServer(),f.worker.id(),TransportState.ActorKind.CIVILIAN,
                        f.supplier.id(),f.source.id(),TransportState.Purpose.COMMUTE,1);
                helper.assertTrue(purchase.ok()&&f.worker.gold()==before-1,"The original carrier actually pays its native taxi fare");
                field(f.worker,"trip",purchase.tripId());field(f.worker,"destination",f.source.id());field(f.worker,"routine",CityLifeState.Routine.COMMUTING);
                f.assertDistantCustomer();long total=f.state.totalGold();var stock=f.nativeOwners();
                helper.assertTrue(!CityLifeService.mayAdvanceOffscreen(f.level.getServer(),purchase.tripId()),
                        "The exact still-assigned finite cargo carrier cannot finish its paid remote leg logically before physical arrival");
                var body=CityLifeService.prepareTransitPassenger(f.level,f.worker.id(),purchase.tripId(),boarding);
                helper.assertTrue(body!=null&&body.getUUID().equals(f.worker.id())&&body.isAlive()
                                &&f.level.getEntity(f.worker.id())==body,
                        "The loaded original carrier remains eligible to board at its real original supplier");
                helper.assertTrue(job.repairCargo().equals(cargo)&&supplierStock.isEmpty()&&stock.equals(f.nativeOwners())
                                &&f.state.totalGold()==total&&f.level.getBlockState(cistern).is(Blocks.CAULDRON),
                        "Transit admission neither delivers nor consumes the retained bucket, supplies water, or spends another fare");
                // The original owner releases the work reservation, explicitly
                // preserving the active paid trip and its original finite cargo.
                // Recovery must finish that trip physically before returning.
                var crew=Class.forName("com.huntersandgates.citylife.CityRepairCrew");
                var release=crew.getDeclaredMethod("release",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);
                release.setAccessible(true);release.invoke(null,f.level,f.state,job);
                helper.assertTrue(job.repairWorker()==null&&job.repairCargo().equals(cargo)
                                &&purchase.tripId().equals(f.worker.trip())&&f.worker.destination().equals(f.source.id())
                                &&f.state.totalGold()==total,
                        "Original release preserves the actual paid leg and finite cargo without refund, movement or reassignment");
                helper.assertTrue(!CityLifeService.mayAdvanceOffscreen(f.level.getServer(),purchase.tripId()),
                        "Released finite cargo must finish its unchanged paid leg physically before the original supplier-return duty");
                helper.assertTrue(CityLifeService.prepareTransitPassenger(f.level,f.worker.id(),purchase.tripId(),boarding)==body
                                &&job.repairCargo().equals(cargo)&&supplierStock.isEmpty()&&stock.equals(f.nativeOwners())
                                &&f.state.totalGold()==total&&f.level.getBlockState(cistern).is(Blocks.CAULDRON),
                        "Release retains the same native carrier without teleporting, delivering, duplicating cargo, filling water or spending another fare");
                f.close();helper.succeed();
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        },f::close,f::diagnostic);
    }

    private static final class Journey {
        final GameTestHelper h;
        final Fixture f;
        int phase;
        long started=-1,phaseTick;
        long total,treasury,workerGold,companyCash,wages,sales;
        Villager body,retired;
        Vec3 previous,firstBodyPosition;
        long firstBodyTick=-1,firstCarryTick=-1,lastCarryTick=-1;
        int bodyReplacements;
        double walked,largestStep;
        MunicipalPlantCustody.Job filterDelivery,retainedCargo;
        String savedCargo;
        List<CompoundTag> coldStock;

        Journey(GameTestHelper helper)throws Exception { h=helper;f=new Fixture(helper); }
        void start() {
            NativeFixtureReadiness.run(h,"distant_municipal_worker_presence",()->f.ready(1200),1200,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},
                    f::close,this::diagnostic);
        }
        void step()throws ReflectiveOperationException {
            f.requireCycle(1200);
            if(started<0) {
                h.assertTrue(f.level.getEntity(f.worker.id())==null&&f.job()==null,
                        "A distant resident begins without a manually created body or manufactured plant custody");
                f.declareDuty();f.state.density(1);
                f.stock().setItem(0,new ItemStack(Items.CHARCOAL));
                f.stock().setItem(1,new ItemStack(Items.OAK_LOG));f.stock().setChanged();
                for(var company:f.state.businesses())f.state.restock(company.facility(),CityLifeService.cycle(f.level.getServer()));
                started=f.level.getGameTime();treasury=f.state.publicBalance(0);total=f.state.totalGold();
                workerGold=f.worker.gold();var company=f.state.business(f.supplier.id());
                companyCash=company.cash();wages=company.totalWages();sales=company.totalSales();
            }
            // The ordinary service may finish the current delivery and retire
            // its now-unassigned distant view. Retain the last actual native
            // movement of that same observed body before this lawful removal.
            if(body!=null&&previous!=null&&f.level.getEntity(f.worker.id())==body&&!body.isRemoved())
                sampleMovement(body);
            f.service();
            h.assertTrue(f.state.totalGold()==total&&f.state.externalInflow()==0&&f.state.externalOutflow()==0,
                    "Distant municipal work transfers only the original money and never creates capital");
            if(f.observer!=null)f.assertDistantCustomer();
            if((f.level.getGameTime()-started)%200==0)
                com.mojang.logging.LogUtils.getLogger().info("HG_DISTANT_MUNICIPAL_PRESENCE_PROGRESS {}",diagnostic());
            var actual=f.level.getEntity(f.worker.id());
            if(actual instanceof Villager current) {
                h.assertTrue(current.getUUID().equals(f.worker.id())&&current.isAlive()&&!current.isNoAi()
                                &&current.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                                &&f.level.isPositionEntityTicking(current.blockPosition()),
                        "The existing presence owner publishes the original living native engineer in a genuinely ticking plant");
                if(body==null) {
                    body=current;previous=current.position();
                    if(firstBodyPosition==null) { firstBodyPosition=current.position();firstBodyTick=f.level.getGameTime(); }
                }
                else if(body!=current) {
                    h.assertTrue(body.isRemoved(),"A later original worker view cannot overlap the native owner of an earlier completed duty");
                    body=current;previous=current.position();bodyReplacements++;
                }
                sampleMovement(current);
            }
            if(phase==0) {
                var job=f.job();
                if(job!=null&&job.work()==MunicipalPlantCustody.Work.FILTER&&job.phase()==MunicipalPlantCustody.Phase.CARRY) {
                    h.assertTrue(job.count()==1&&f.stock().getItem(0).isEmpty()&&f.filter().isEmpty(),
                            "Actual native pickup removes the single declared charcoal before any filter delivery");
                    if(firstCarryTick<0)firstCarryTick=f.level.getGameTime();
                    lastCarryTick=f.level.getGameTime();
                    filterDelivery=job;
                }
                if(f.filter().getItem(0).isEmpty())return;
                boolean delivered=filterDelivery!=null&&filterDelivery.phase()==MunicipalPlantCustody.Phase.HOLD&&filterDelivery.count()==0
                                &&f.filter().getItem(0).is(Items.CHARCOAL)&&f.filter().getItem(0).getCount()==1
                                &&walked>2&&largestStep<2.5;
                String detail=delivered?"":filterDeliveryDiagnostic(job);
                if(!delivered)com.mojang.logging.LogUtils.getLogger().error("HG_DISTANT_MUNICIPAL_FILTER_DELIVERY_MISMATCH {}",detail);
                h.assertTrue(delivered,
                        "Native AI walks from the original stock owner and delivers exactly its one real charcoal to the separate filter owner"
                                +(detail.isEmpty()?"":"; "+detail));
                assertMoney(1);phase=1;
            } else if(phase==1) {
                var job=f.job();
                if(job==null||job.work()!=MunicipalPlantCustody.Work.INPUT||job.phase()!=MunicipalPlantCustody.Phase.CARRY)return;
                h.assertTrue(job.count()==1&&job.item().equals("minecraft:oak_log")&&f.stock().isEmpty()
                                &&f.furnace(job.bank()).getItem(0).isEmpty()&&body!=null&&f.level.getEntity(f.worker.id())==body,
                        "The same original engineer holds exactly the log physically extracted from the finite locker");
                retainedCargo=job;retired=body;f.removeObserver();
                // Ordinary subsequent native service/entity ticks must retire
                // this view before its next extraction or delivery. The test
                // calls no materialize, work, movement or arrival callback.
                h.assertTrue(f.job()==retainedCargo&&retainedCargo.count()==1&&retainedCargo.phase()==MunicipalPlantCustody.Phase.CARRY,
                        "Actual customer departure leaves the original one-log custody intact");
                savedCargo=cargo(CityLifeCodec.decode(CityLifeCodec.encode(f.state)));
                coldStock=f.nativeOwners();assertMoney(1);phase=2;phaseTick=f.level.getGameTime();
                com.mojang.logging.LogUtils.getLogger().info("HG_DISTANT_MUNICIPAL_DEPARTURE cargo={} native={} {}",savedCargo,coldStock,diagnostic());
            } else if(phase==2) {
                var currentCargo=cargo(CityLifeCodec.decode(CityLifeCodec.encode(f.state)));
                var currentStock=f.nativeOwners();
                String detail="departure_elapsed="+(f.level.getGameTime()-phaseTick)+"/current_body="+(actual==null?"none":actual.getUUID()+":"+actual.isRemoved())
                        +"/original_body_removed="+retired.isRemoved()+"/same_body="+(actual==retired)+"/same_job="+(f.job()==retainedCargo)
                        +"/before_cargo="+savedCargo+"/after_cargo="+currentCargo+"/before_native="+coldStock+"/after_native="+currentStock;
                boolean unchanged=(actual==null||actual==retired)&&f.job()==retainedCargo
                        &&savedCargo.equals(currentCargo)&&coldStock.equals(currentStock);
                if(!unchanged)com.mojang.logging.LogUtils.getLogger().error("HG_DISTANT_MUNICIPAL_DEPARTURE_MISMATCH {}",detail);
                h.assertTrue(unchanged,"Absent demand preserves exact saved cargo, native stock and body ownership; see HG_DISTANT_MUNICIPAL_DEPARTURE_MISMATCH");
                assertMoney(1);
                if(f.level.getGameTime()-phaseTick>=20)
                    h.assertTrue(retired.isRemoved()&&actual==null,
                            "Ordinary native presence owners retire the unobserved engineer before another material action");
                if(!MunicipalUtilityLoading.leases(f.level).isEmpty()||!f.cold()||f.level.getGameTime()-phaseTick<60)return;
                h.assertTrue(f.full(),"Customer departure releases simulation while only the fixture's original FULL retention remains");
                body=null;previous=null;f.observe();phase=3;
            } else if(phase==3) {
                if(f.furnace(retainedCargo.bank()).getItem(0).isEmpty())return;
                h.assertTrue(body!=null&&body!=retired&&retired.isRemoved()&&retainedCargo.phase()==MunicipalPlantCustody.Phase.HOLD
                                &&retainedCargo.count()==0&&f.furnace(retainedCargo.bank()).getItem(0).is(Items.OAK_LOG)
                                &&f.furnace(retainedCargo.bank()).getItem(0).getCount()==1&&f.stock().isEmpty()
                                &&f.filter().getItem(0).getCount()==1&&largestStep<2.5,
                        "Returning real demand restores only the original identity, which natively completes its retained one-log delivery");
                assertMoney(2);
                h.assertTrue(f.state.civilians().size()==2&&f.state.density()==1,
                        "Demand creates no population and preserves the original one-view density setting");
                com.mojang.logging.LogUtils.getLogger().info("HG_DISTANT_MUNICIPAL_PRESENCE_COMPLETE {}",diagnostic());
                f.close();h.succeed();
            }
        }
        void sampleMovement(Villager current) {
            double step=current.position().distanceTo(previous);walked+=step;largestStep=Math.max(largestStep,step);previous=current.position();
        }
        void assertMoney(long deliveries) {
            var company=f.state.business(f.supplier.id());
            h.assertTrue(f.state.publicBalance(0)==treasury-deliveries&&f.worker.gold()==workerGold+45
                            &&company.cash()==companyCash+deliveries-45&&company.totalWages()==wages+45&&company.totalSales()==sales,
                    "Each completed native local delivery costs one original work fee, with exactly one funded engineer wage");
        }
        String cargo(CityLifeState state) {
            var jobs=NativeSocietyMunicipalPlantOperationsGameTests.PlantFixture.jobs(state);
            h.assertTrue(jobs.size()==1,"The original codec retains one exclusive plant custody record");
            var job=jobs.getFirst();return job.facility()+"/"+job.supplier()+"/"+job.worker()+"/"+job.work()+"/"+job.bank()+"/"+job.item()+"/"+job.phase()+"/"+job.count();
        }
        String filterDeliveryDiagnostic(MunicipalPlantCustody.Job currentJob) {
            var slot=f.filter().getItem(0);
            var declared=Vec3.atBottomCenterOf(MunicipalRepairSupply.locker(f.source).east(3));
            var filter=Vec3.atCenterOf(MunicipalWaterFixtures.filterStorage(f.source));
            var actual=f.level.getEntity(f.worker.id());
            return "receipt_observed="+(filterDelivery!=null)
                    +"/receipt_hold="+(filterDelivery!=null&&filterDelivery.phase()==MunicipalPlantCustody.Phase.HOLD)
                    +"/receipt_empty="+(filterDelivery!=null&&filterDelivery.count()==0)
                    +"/filter_charcoal="+slot.is(Items.CHARCOAL)+"/filter_count_one="+(slot.getCount()==1)+"/filter_slot="+slot
                    +"/walked_over_two="+(walked>2)+"/walked="+walked+"/step_under_limit="+(largestStep<2.5)+"/largest_step="+largestStep
                    +"/tick="+f.level.getGameTime()+"/elapsed="+(f.level.getGameTime()-started)+"/worker_uuid="+f.worker.id()
                    +"/declared_start="+declared+"/filter_center="+filter+"/first_body="+firstBodyPosition+"/first_body_tick="+firstBodyTick
                    +"/first_body_from_declared="+(firstBodyPosition==null?"none":firstBodyPosition.distanceTo(declared))
                    +"/current_body="+(actual==null?"none":actual.position())+"/same_body="+(actual==body)+"/body_replacements="+bodyReplacements
                    +"/body_ticks="+(body==null?-1:body.tickCount)+"/body_ticking="+(body!=null&&f.level.isPositionEntityTicking(body.blockPosition()))
                    +"/first_carry_tick="+firstCarryTick+"/last_carry_tick="+lastCarryTick
                    +"/receipt="+jobDiagnostic(filterDelivery)+"/current_job="+jobDiagnostic(currentJob)+"/same_job="+(currentJob==filterDelivery);
        }
        String jobDiagnostic(MunicipalPlantCustody.Job job) {
            return job==null?"none":job.facility()+":"+job.supplier()+":"+job.worker()+":"+job.work()+":"+job.bank()+":"+job.item()+":"+job.phase()+":"+job.count();
        }
        String diagnostic() {
            return "phase="+phase+"/elapsed="+(started<0?-1:f.level.getGameTime()-started)+"/walked="+walked
                    +"/largest_step="+largestStep+"/worker="+(body==null?"none":body.position())+"/"+f.diagnostic();
        }
    }

    private static final class Guards {
        final GameTestHelper h;
        final Fixture f;
        boolean ran;
        Guards(GameTestHelper helper)throws Exception { h=helper;f=new Fixture(helper); }
        void start() {
            NativeFixtureReadiness.run(h,"distant_municipal_presence_guards",()->f.ready(60),60,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},
                    f::close,f::diagnostic);
        }
        void step()throws ReflectiveOperationException {
            if(ran)return;f.requireCycle(60);ran=true;f.declareDuty();f.state.density(1);
            f.stock().setItem(0,new ItemStack(Items.CHARCOAL));f.stock().setChanged();
            MunicipalPlantOperations.advance(f.level,f.state,f.plan,CityLifeService.cycle(f.level.getServer()));
            h.assertTrue(f.job()!=null&&f.job().count()==0&&f.job().phase()==MunicipalPlantCustody.Phase.PICKUP,
                    "Only an original unladen plant reservation exists before presence admission guards");
            var stock=f.nativeOwners();long gold=f.state.totalGold(),tick=f.level.getGameTime(),day=f.level.getDayTime(),cycle=CityLifeService.cycle(f.level.getServer());
            f.assertDistantCustomer();
            f.state.density(0);deny(f.state,f.worker,f.plan,"Zero density remains an absolute absence setting");f.state.density(1);
            var jobs=plantJobs(f.state);var assigned=jobs.remove(f.source.id());
            deny(f.state,f.worker,f.plan,"An unassigned remote employee cannot gain a native view from a nearby customer of another facility");jobs.put(f.source.id(),assigned);
            var sourceOwner=f.state.property(f.source.id()).owner();
            field(f.state.property(f.source.id()),"owner",CityLifeState.Owner.player(f.observer.player.getUUID()));
            deny(f.state,f.worker,f.plan,"A private source cannot borrow an earlier public lease");field(f.state.property(f.source.id()),"owner",sourceOwner);
            var supplierOwner=f.state.property(f.supplier.id()).owner();
            field(f.state.property(f.supplier.id()),"owner",CityLifeState.Owner.player(f.observer.player.getUUID()));
            deny(f.state,f.worker,f.plan,"A private workshop cannot publish a distant municipal employee");field(f.state.property(f.supplier.id()),"owner",supplierOwner);
            field(f.worker,"workplace",f.source.id());
            deny(f.state,f.worker,f.plan,"Wrong employment cannot satisfy the original municipal engineer association");field(f.worker,"workplace",f.supplier.id());
            field(f.worker,"health",15);deny(f.state,f.worker,f.plan,"An ineligible injured worker cannot obtain distant work presence");field(f.worker,"health",20);
            var copied=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            deny(copied,copied.civilian(f.worker.id()),f.plan,"An independently decoded nonauthoritative city cannot borrow the live lease");
            var copiedPlan=InfrastructureSavedData.load(f.completion.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess()).plan();
            deny(f.state,f.worker,copiedPlan,"An independently decoded nonauthoritative plan cannot borrow the live lease");
            f.observer.player.setGameMode(GameType.SPECTATOR);
            deny(f.state,f.worker,f.plan,"An existing ticket cannot turn spectator demand into municipal worker presence");f.observer.player.setGameMode(GameType.SURVIVAL);
            h.assertTrue(stock.equals(f.nativeOwners())&&gold==f.state.totalGold()&&tick==f.level.getGameTime()
                            &&day==f.level.getDayTime()&&cycle==CityLifeService.cycle(f.level.getServer())&&f.job()==assigned&&assigned.count()==0,
                    "All rejected presence requests preserve exact finite inventories, money, native clocks and original custody");
            f.materialize(f.state,f.worker,f.plan);
            var body=f.level.getEntity(f.worker.id());
            h.assertTrue(body instanceof Villager&&body.isAlive()&&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                            &&stock.equals(f.nativeOwners())&&gold==f.state.totalGold()&&f.job()==assigned&&assigned.count()==0,
                    "Restoring the original valid assignment admits its unique native body without performing work or creating stock");
            f.materialize(f.state,f.worker,f.plan);
            h.assertTrue(f.level.getEntity(f.worker.id())==body&&f.state.civilians().size()==2&&f.state.density()==1,
                    "Repeated original presence advancement retains one actual UUID and the unchanged finite population budget");
            f.close();h.succeed();
        }
        void deny(CityLifeState state,CityLifeState.Civilian worker,InfrastructurePlan plan,String message) {
            f.materialize(state,worker,plan);h.assertTrue(f.level.getEntity(f.worker.id())==null,message);
        }
    }

    /** Admission component with a declared mature, unladen original refill
     * assignment and an initial on-duty worksite location. No commute is
     * claimed. A real native twenty-tick service boundary and original global
     * reconstruction owner must enforce departure before any material write. */
    private static final class RepairDeparture {
        final GameTestHelper h;
        final Fixture f;
        CityLifeState.RepairJob repair;
        BlockPos cistern;
        Villager retired;
        boolean departed;
        long departureTick,total,treasury,gold,cash,wages,sales;
        RepairDeparture(GameTestHelper helper)throws Exception { h=helper;f=new Fixture(helper); }
        void start() {
            NativeFixtureReadiness.run(h,"distant_municipal_global_repair",()->f.ready(120)&&CityLifeService.cycle(f.level.getServer())>0,120,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},
                    f::close,()->"departed="+departed+"/departure_tick="+departureTick+"/repair="+(repair==null?"none":repair.cursor()+":"+repair.restored())+"/"+f.diagnostic());
        }
        void step()throws ReflectiveOperationException {
            f.requireCycle(120);
            if(!departed) {
                if(f.level.getGameTime()%20!=0)return;
                long now=f.level.getGameTime(),cycle=CityLifeService.cycle(f.level.getServer());
                h.assertTrue(lastServiceTick(f.level.getServer())!=now,
                        "The observed native twenty-tick boundary has not already advanced CityLife; no cache or clock reset is used");
                f.declareDuty();f.state.density(1);cistern=MunicipalWaterFixtures.cistern(f.source,0);
                f.level.setBlock(cistern,Blocks.CAULDRON.defaultBlockState(),3);
                f.stock().setItem(0,new ItemStack(Items.WATER_BUCKET));f.stock().setChanged();
                var observe=MunicipalWaterMaintenance.class.getDeclaredMethod("observe",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,long.class);
                observe.setAccessible(true);invoke(observe,null,f.level,f.state,f.plan,cycle-1);
                h.assertTrue(f.state.repairs().size()==1,"Only the declared dry original cistern creates this mature refill input");
                repair=f.state.repairs().iterator().next();field(repair,"repairWorker",f.worker.id());
                var stance=f.initialStance(cistern);
                h.assertTrue(f.level.getBlockState(stance).isAir()&&f.level.getBlockState(stance.above()).isAir(),
                        "Declared initial repair attendance uses an original clear worksite stance");
                field(f.worker,"position",new CityLifeState.Position(stance.getX(),stance.getY(),stance.getZ()));
                f.materialize(f.state,f.worker,f.plan);
                h.assertTrue(f.level.getEntity(f.worker.id()) instanceof Villager,
                        "Original presence admission creates the existing assigned engineer at its declared initial worksite");
                retired=(Villager)f.level.getEntity(f.worker.id());
                var crew=Class.forName("com.huntersandgates.citylife.CityRepairCrew");
                var ready=crew.getDeclaredMethod("readyWorker",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class,
                        CityLifeState.Property.class,CityLifeState.Business.class);ready.setAccessible(true);
                h.assertTrue(invoke(ready,null,f.level,f.state,repair,f.state.property(f.source.id()),f.state.business(f.supplier.id()))==f.worker
                                &&repair.observedCycle()==cycle-1&&!repair.complete()&&repair.cursor()==0&&repair.restored()==0&&repair.repairCargo()==null,
                        "The unchanged repair owner confirms actual native attendance and eligibility before any refill, custody or payment");
                for(var company:f.state.businesses())f.state.restock(company.facility(),cycle);
                var company=f.state.business(f.supplier.id());total=f.state.totalGold();treasury=f.state.publicBalance(0);
                gold=f.worker.gold();cash=company.cash();wages=company.totalWages();sales=company.totalSales();
                var nativeBefore=f.nativeOwners();String repairBefore=repairState();
                var people=new ArrayList<>(f.state.civilians());int other=people.getFirst()==f.worker?1:0;
                h.assertTrue(people.size()==2&&people.get(other)!=f.worker,"Another original resident provides the one-person service slice");
                field(f.state,"personCursor",other);f.assertDistantCustomer();f.removeObserver();
                f.service(1);
                h.assertTrue(lastServiceTick(f.level.getServer())==now&&integer(f.state,"personCursor")==other+1
                                &&f.level.getGameTime()==now&&CityLifeService.cycle(f.level.getServer())==cycle,
                        "One real global service pass runs at its native boundary while the assigned engineer remains outside the person cursor");
                boolean unchanged=retired.isRemoved()&&f.level.getEntity(f.worker.id())==null&&nativeBefore.equals(f.nativeOwners())
                        &&f.level.getBlockState(cistern).is(Blocks.CAULDRON)&&repairBefore.equals(repairState());
                if(!unchanged)com.mojang.logging.LogUtils.getLogger().error("HG_DISTANT_MUNICIPAL_REPAIR_DEPARTURE_MISMATCH before={} after={} repair_before={} repair_after={} body_removed={}",
                        nativeBefore,f.nativeOwners(),repairBefore,repairState(),retired.isRemoved());
                h.assertTrue(unchanged,"The global work owner retires the unobserved engineer before bucket consumption or cistern write; see HG_DISTANT_MUNICIPAL_REPAIR_DEPARTURE_MISMATCH");
                assertMoney(0);departed=true;departureTick=now;f.observe();return;
            }
            f.service();
            if(!repair.complete())return;
            h.assertTrue(f.level.getGameTime()>departureTick&&repair.restored()==1&&MunicipalWaterFixtures.waterLevel(f.level.getBlockState(cistern))==3
                            &&f.stock().getItem(0).is(Items.BUCKET)&&f.stock().getItem(0).getCount()==1&&repair.repairCargo()==null,
                    "Returning actual demand lets the original global owner consume exactly one real water bucket, fill once and retain its empty bucket");
            assertMoney(1);
            com.mojang.logging.LogUtils.getLogger().info("HG_DISTANT_MUNICIPAL_GLOBAL_REPAIR departure_tick={} completion_tick={} repair={} native={}",
                    departureTick,f.level.getGameTime(),repairState(),f.nativeOwners());
            f.close();h.succeed();
        }
        void assertMoney(long deliveries) {
            var company=f.state.business(f.supplier.id());long paid=deliveries==0?0:45;
            h.assertTrue(f.state.totalGold()==total&&f.state.externalInflow()==0&&f.state.externalOutflow()==0
                            &&f.state.publicBalance(0)==treasury-deliveries&&f.worker.gold()==gold+paid
                            &&company.cash()==cash+deliveries-paid&&company.totalWages()==wages+paid&&company.totalSales()==sales,
                    "Only a completed native refill settles its one work fee and one existing funded engineer wage");
        }
        String repairState() { return repair.id()+"/"+repair.repairWorker()+"/"+repair.observedCycle()+"/"+repair.cursor()+"/"+repair.restored()
                +"/"+repair.repairCargo()+"/"+repair.bucketReturnPending(); }
    }

    private static final class Fixture implements AutoCloseable {
        private static final int NATIVE_CYCLE_TICKS=24_000;
        private static final TicketType<ChunkPos> FULL_ONLY=TicketType.create("huntersgates_municipal_presence_test_full",Comparator.comparingLong(ChunkPos::toLong));
        final GameTestHelper h;
        final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;
        final CityLifeState state;
        final InfrastructurePlan plan;
        final InfrastructurePlan.Facility source,supplier,customer,home;
        final InfrastructureSavedData completion;
        final CityLifeState.Civilian worker;
        final Set<Long> retained=new LinkedHashSet<>(),expected=new LinkedHashSet<>();
        final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        final Method loading,materialize;
        TestHunters observer;
        boolean prepared,closed;
        long gameplayStarted=-1,initialCycle=-1,initialLastSimulationTick=-1,initialCycleRemaining=-1;

        Fixture(GameTestHelper helper)throws Exception {
            h=helper;original=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=original.level;state=original.state;
            try {
                CityLifeService.stopped(level.getServer());state.density(0);
                int x=1_600_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),32)*4096;
                int z=1_600_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),32)*4096;
                source=facility(FacilityKind.GOVERNMENT,x,z,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
                supplier=facility(FacilityKind.WORKSHOP,x+256,z,InfrastructurePlan.OPERATING_SUPPLIER_TEMPLATE_POLICY);
                customer=facility(FacilityKind.HOSPITAL,x+512,z,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
                var base=facility(FacilityKind.HOUSE,x+768,z,InfrastructurePlan.TEMPLATE_POLICY);
                home=new InfrastructurePlan.Facility("f/0/1/house/1",base.site(),base.kind(),base.footprint(),base.groundY(),base.facing(),base.templateId(),base.rooms());
                var all=List.of(source,supplier,customer,home);
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
                constructor.setAccessible(true);plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),all,List.of(),List.of());
                state.bind(plan.fingerprint());completion=InfrastructureSavedData.create(plan);
                for(var facility:all) {
                    for(long key:chunks(facility))if(retained.add(key)) {
                        var pos=new ChunkPos(key);h.assertTrue(!level.getForcedChunks().contains(key),"Distant presence fixture begins without forced chunks");
                        level.getChunkSource().addRegionTicket(FULL_ONLY,pos,0,pos);level.getChunk(pos.x,pos.z);
                    }
                    var box=facility.footprint();
                    for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++)completion.markComplete(cx,cz);
                    state.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address());
                    if(facility==source||facility==supplier) {
                        for(int y=facility.groundY();y<=facility.groundY()+4;y++)for(int bx=box.minX();bx<=box.maxX();bx++)for(int bz=box.minZ();bz<=box.maxZ();bz++) {
                            var block=ModernFacilityTemplates.block(facility,bx,y,bz);if(block!=null)put(new BlockPos(bx,y,bz),block);
                        }
                    } else for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
                        var pos=facility.entrance().offset(dx,0,dz);put(pos.below(),Blocks.SMOOTH_STONE.defaultBlockState());
                        put(pos,Blocks.AIR.defaultBlockState());put(pos.above(),Blocks.AIR.defaultBlockState());
                    }
                }
                expected.addAll(chunks(source));expected.addAll(chunks(supplier));
                for(int index=0;index<MunicipalWaterFixtures.OPERATING_CISTERNS;index++)put(MunicipalWaterFixtures.cistern(source,index),MunicipalWaterFixtures.contents(3));
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT).min(Comparator.comparing(CityLifeState.Civilian::id)).orElseThrow();
                if(!state.employ(worker.id(),supplier.id()))throw new IllegalStateException("Original municipal employment failed");
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                original.active.put(level,completion);
                loading=MunicipalUtilityLoading.class.getDeclaredMethod("advance",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class);loading.setAccessible(true);
                materialize=CityLifeService.class.getDeclaredMethod("materialize",MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,InfrastructurePlan.class);materialize.setAccessible(true);
                h.assertTrue(stock().isEmpty()&&filter().isEmpty(),"Native authored inventories contain no undeclared initial plant stock");
            } catch(Exception|Error failure) { close();throw failure; }
        }
        InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,String policy) {
            return NativeSocietyMunicipalGenerationGameTests.OperatingFixture.facility(kind,1,x,z,policy);
        }
        void put(BlockPos position,BlockState block) {
            if(!blocks.containsKey(position)) {
                h.assertTrue(level.getBlockEntity(position)==null,"Disposable presence component cannot replace an existing inventory");
                blocks.put(position,level.getBlockState(position));
            }
            level.setBlock(position,block,3);
        }
        boolean ready(int gameplayTicks) {
            if(!prepared) {
                if(!full())return false;
                h.assertTrue(cold()&&MunicipalUtilityLoading.leases(level).isEmpty(),"Remote municipal owners start FULL-only, with no native simulation or municipal presence");
                observe();prepared=true;
            }
            invoke(loading,null,level,state,plan);
            return NativeFixtureReadiness.ready(level,expected,81)
                    &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())
                    &&original.data.isWorldAgeInitialized()&&6_000-Math.floorMod(level.getGameTime(),6_000)>1_200
                    &&cycleRemaining()>gameplayTicks;
        }
        long cycleRemaining() {
            long now=level.getGameTime(),last=original.data.getLastSimulationTick();
            return last<0||last>now?0:Math.max(0,NATIVE_CYCLE_TICKS-(now-last));
        }
        void requireCycle(int gameplayTicks) {
            if(gameplayStarted<0) {
                h.assertTrue(cycleRemaining()>gameplayTicks,
                        "The declared presence component fits its original gameplay window before the next native Society cycle");
                gameplayStarted=level.getGameTime();initialCycle=CityLifeService.cycle(level.getServer());
                initialLastSimulationTick=original.data.getLastSimulationTick();initialCycleRemaining=cycleRemaining();
                com.mojang.logging.LogUtils.getLogger().info("HG_DISTANT_MUNICIPAL_INITIAL_WINDOW gameplay_ticks={} {}",gameplayTicks,diagnostic());
            }
            boolean sameCycle=CityLifeService.cycle(level.getServer())==initialCycle;
            if(!sameCycle)com.mojang.logging.LogUtils.getLogger().error("HG_DISTANT_MUNICIPAL_CYCLE_MISMATCH {}",diagnostic());
            h.assertTrue(sameCycle,"The original presence component remains inside its initially observed native Society cycle");
        }
        void declareDuty()throws ReflectiveOperationException {
            h.assertTrue(level.getEntity(worker.id())==null&&worker.trip()==null,"Initial fixture duty never replaces an existing body or transport journey");
            var pos=MunicipalRepairSupply.locker(source).east(3);
            h.assertTrue(level.getBlockState(pos).isAir()&&level.getBlockState(pos.above()).isAir(),"Declared starting stance uses original clear plant geometry");
            field(worker,"location",source.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            field(worker,"lastRoutineSlot",level.getGameTime()/6_000);field(worker,"position",new CityLifeState.Position(pos.getX(),pos.getY(),pos.getZ()));
        }
        BlockPos initialStance(BlockPos target)throws ReflectiveOperationException {
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);
            safe.setAccessible(true);
            // Select only an initial component location. This reads original
            // geometry and native collision/sight rules; no world block or
            // actual entity is cleared, created or moved by the search.
            for(var direction:Direction.Plane.HORIZONTAL)for(int distance=2;distance<=4;distance++) {
                var candidate=target.relative(direction,distance);var feet=Vec3.atBottomCenterOf(candidate);
                if(!source.usableBounds().contains(feet)||feet.distanceToSqr(Vec3.atCenterOf(target))>36
                        ||!Boolean.TRUE.equals(invoke(safe,null,level,candidate,null)))continue;
                boolean loaded=true;
                for(int x=Math.min(candidate.getX(),target.getX())>>4;x<=Math.max(candidate.getX(),target.getX())>>4;x++)
                    for(int z=Math.min(candidate.getZ(),target.getZ())>>4;z<=Math.max(candidate.getZ(),target.getZ())>>4;z++)
                        if(!level.hasChunk(x,z))loaded=false;
                if(!loaded)continue;
                var hit=level.clip(new ClipContext(feet.add(0,EntityType.VILLAGER.getDimensions().eyeHeight(),0),Vec3.atCenterOf(target),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty()));
                if(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(target))return candidate;
            }
            throw new IllegalStateException("No original safe initial worksite stance for "+target);
        }
        void observe() {
            if(observer!=null)throw new IllegalStateException("Duplicate hospital customer");
            observer=TestHunters.unawakened(h);observer.observeNativePresences();observer.player.setGameMode(GameType.SURVIVAL);
            var pos=customer.entrance();observer.player.teleportTo(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        }
        void removeObserver() { if(observer!=null) { observer.close();observer=null; } }
        void assertDistantCustomer() {
            h.assertTrue(observer!=null&&level.players().stream().allMatch(player->source.usableBounds().distanceToSqr(player.position())>256*256
                            &&supplier.usableBounds().distanceToSqr(player.position())>192*192)
                            &&customer.usableBounds().distanceToSqr(observer.player.position())<96*96,
                    "The actual hospital customer remains beyond ordinary plant and workshop civilian presence throughout native work");
        }
        void service() { service(16); }
        void service(int budget) { CityLifeService.advance(level.getServer(),original.data,state,CityLifeService.cycle(level.getServer()),budget); }
        void materialize(CityLifeState city,CityLifeState.Civilian person,InfrastructurePlan currentPlan) { invoke(materialize,null,level.getServer(),city,person,currentPlan); }
        BarrelBlockEntity stock() { return (BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source)); }
        BarrelBlockEntity filter() { return (BarrelBlockEntity)level.getBlockEntity(MunicipalWaterFixtures.filterStorage(source)); }
        FurnaceBlockEntity furnace(int bank) { return (FurnaceBlockEntity)level.getBlockEntity(MunicipalPlantFixtures.furnace(source,bank)); }
        MunicipalPlantCustody.Job job() { return plantJobs(state).get(source.id()); }
        List<CompoundTag> nativeOwners() {
            var tags=new ArrayList<CompoundTag>();tags.add(stock().saveWithoutMetadata(level.registryAccess()));tags.add(filter().saveWithoutMetadata(level.registryAccess()));
            for(int bank=0;bank<3;bank++)tags.add(furnace(bank).saveWithoutMetadata(level.registryAccess()));
            return List.copyOf(tags);
        }
        boolean full() { return retained.stream().allMatch(k->level.getChunkSource().getChunkNow(ChunkPos.getX(k),ChunkPos.getZ(k))!=null); }
        boolean cold() { return expected.stream().noneMatch(k->level.isPositionEntityTicking(new ChunkPos(k).getMiddleBlockPosition(81))); }
        String diagnostic() {
            var job=job();return "tick="+level.getGameTime()+"/full="+full()+"/cold="+cold()+"/leases="+MunicipalUtilityLoading.leases(level)
                    +"/gameplayStarted="+gameplayStarted+"/initialCycle="+initialCycle+"/initialLastSimulationTick="+initialLastSimulationTick
                    +"/initialCycleRemaining="+initialCycleRemaining+"/cycle="+CityLifeService.cycle(level.getServer())
                    +"/lastSimulationTick="+original.data.getLastSimulationTick()+"/cycleRemaining="+cycleRemaining()
                    +"/job="+(job==null?"none":job.work()+":"+job.phase()+":"+job.count())+"/location="+worker.location()
                    +"/routine="+worker.routine()+"/trip="+worker.trip()+"/native="+nativeOwners();
        }
        @Override public void close() {
            if(closed)return;closed=true;
            try {
                removeObserver();CityLifeService.stopped(level.getServer());
                for(var person:state.civilians()) { var body=level.getEntity(person.id());if(body!=null)body.discard(); }
                for(var cell:blocks.entrySet()) { level.removeBlockEntity(cell.getKey());level.setBlock(cell.getKey(),cell.getValue(),3); }
            } finally {
                for(long key:retained) { var pos=new ChunkPos(key);level.getChunkSource().removeRegionTicket(FULL_ONLY,pos,0,pos); }
                original.close();
            }
        }
    }

    private static Set<Long> chunks(InfrastructurePlan.Facility facility) {
        var result=new LinkedHashSet<Long>();var box=facility.footprint();
        for(int x=(box.minX()-2)>>4;x<=(box.maxX()+2)>>4;x++)for(int z=(box.minZ()-2)>>4;z<=(box.maxZ()+2)>>4;z++)result.add(ChunkPos.asLong(x,z));
        return Set.copyOf(result);
    }
    @SuppressWarnings("unchecked") private static Map<String,MunicipalPlantCustody.Job> plantJobs(CityLifeState state) {
        try { var field=CityLifeState.class.getDeclaredField("plantOperations");field.setAccessible(true);return (Map<String,MunicipalPlantCustody.Job>)field.get(state); }
        catch(ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }
    private static void field(Object object,String name,Object value)throws ReflectiveOperationException {
        NativeSocietyMunicipalGenerationGameTests.OperatingFixture.field(object,name,value);
    }
    private static int integer(Object object,String name)throws ReflectiveOperationException {
        var field=object.getClass().getDeclaredField(name);field.setAccessible(true);return field.getInt(object);
    }
    @SuppressWarnings("unchecked") private static long lastServiceTick(MinecraftServer server)throws ReflectiveOperationException {
        var field=CityLifeService.class.getDeclaredField("LAST_TICK");field.setAccessible(true);
        return ((Map<MinecraftServer,Long>)field.get(null)).getOrDefault(server,-1L);
    }
    private static Object invoke(Method method,Object instance,Object...arguments) {
        try { return method.invoke(instance,arguments); }
        catch(InvocationTargetException failure) {
            if(failure.getCause() instanceof RuntimeException error)throw error;
            if(failure.getCause() instanceof Error error)throw error;
            throw new IllegalStateException(failure.getCause());
        } catch(ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }
}
