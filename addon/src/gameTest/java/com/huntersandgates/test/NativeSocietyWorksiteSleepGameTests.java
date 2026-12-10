package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.behavior.SleepInBed;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Declared paid SHOP and HOUSE prefixes, finite native inputs and original
 * household savings are setup. Each body has ordinary AI/gravity from its first
 * publication. HOME/REST are explicit native-behavior inputs, with an actual
 * acquired POI ticket. Authorized household positives declare one initial
 * night and restore the prior fixture day. No game-time advancement, later
 * body position or sleeping state is supplied. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorksiteSleepGameTests {
    private NativeSocietyWorksiteSleepGameTests() {}
    @GameTest(template="empty",batch="huntersgates_worksite_sleep_worker",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void originalEngineerCannotSleepInItsPaidUncommissionedWorksiteBed(GameTestHelper h)throws Exception{new Probe(h,Mode.WORKER).start();}
    @GameTest(template="empty",batch="huntersgates_worksite_sleep_foreign",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void anotherOriginalCivilianRetainsItsOwnNativeHomeAndSleep(GameTestHelper h)throws Exception{new Probe(h,Mode.OTHER_CIVILIAN).start();}
    @GameTest(template="empty",batch="huntersgates_worksite_sleep_unmanaged",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void unmanagedVillagerRetainsNativeWorksiteBedAdmission(GameTestHelper h)throws Exception{new Probe(h,Mode.UNMANAGED_BODY).start();}
    @GameTest(template="empty",batch="huntersgates_worksite_sleep_other_bed",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void originalEngineerRetainsNativeSleepOutsideItsWorksite(GameTestHelper h)throws Exception{new Probe(h,Mode.OTHER_BED).start();}
    @GameTest(template="empty",batch="huntersgates_worksite_sleep_completed",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void commissionedHouseRetainsOrdinaryNativeBedAdmission(GameTestHelper h)throws Exception{new Probe(h,Mode.COMMISSIONED).start();}

    private enum Mode { WORKER, OTHER_CIVILIAN, UNMANAGED_BODY, OTHER_BED, COMMISSIONED }
    private static final class ObservedVillager extends Villager {
        final Probe probe;
        int sleepCalls,successfulSleeps; BlockPos entered; Vec3 beforeEntry,afterEntry; boolean nativeSleeping;
        ObservedVillager(ServerLevel level,Probe probe){super(EntityType.VILLAGER,level);this.probe=probe;}
        @Override public void startSleeping(BlockPos position){
            sleepCalls++;probe.observeAdmission(this,position);entered=position.immutable();beforeEntry=position();
            super.startSleeping(position);
            afterEntry=position();nativeSleeping=isSleeping()&&getSleepingPos().filter(position::equals).isPresent();
            if(nativeSleeping)successfulSleeps++;
        }
    }
    private static final class Probe implements AutoCloseable {
        final GameTestHelper h;final Mode mode;final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;final CityLifeState state;final Set<Long> chunks=new LinkedHashSet<>(),forced=new LinkedHashSet<>();
        final Map<BlockPos,BlockState> before=new LinkedHashMap<>(),authored=new LinkedHashMap<>();
        final List<Map<String,Object>> frames=new ArrayList<>(),admissions=new ArrayList<>();final long setupStarted=System.nanoTime();
        InfrastructurePlan.Facility target,source;DevelopmentProject project;Civilian worker,person;Business company;
        BarrelBlockEntity stock;BlockPos bed;CityResidenceActivity.Assignment positiveHome;ObservedVillager body;TestHunters observer;Vec3 previous;boolean closed,passed,directDenied,homeRetired;
        final long originalDay;boolean declaredNight;
        long total,escrow;int cursor;UUID projectWorker;String stockBefore;int observedTicks,lastObservedEntityTick;

        Probe(GameTestHelper h,Mode mode)throws Exception{
            this.h=h;this.mode=mode;original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;originalDay=level.getDayTime();
            try{
                state.density(0);int x=1_260_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_260_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var oldPlan=NativeSocietyCityDevelopmentGameTests.class.getDeclaredMethod("plan",int.class,int.class,String.class);oldPlan.setAccessible(true);
                var old=(InfrastructurePlan)oldPlan.invoke(null,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY);
                var facilities=new ArrayList<InfrastructurePlan.Facility>();
                for(var f:old.facilities())facilities.add(new InfrastructurePlan.Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),
                        f.municipalPowerPilot()?InfrastructurePlan.HOUSING_TEMPLATE_POLICY:f.templateId(),f.rooms()));
                var box=new InfrastructurePlan.Footprint(x+64,z+48,x+79,z+63);
                target=new InfrastructurePlan.Facility("f/0/0/house/0",new SiteKey(0,0),FacilityKind.HOUSE,box,80,Direction.NORTH,
                        InfrastructurePlan.HOUSING_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.HOUSE,box,80));facilities.add(target);
                var make=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);make.setAccessible(true);
                var plan=(InfrastructurePlan)make.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
                var saved=InfrastructureSavedData.create(plan);original.active.put(level,saved);state.bind(plan.fingerprint());source=plan.repairSupplier().orElseThrow();
                for(var f:facilities){
                    var b=f.footprint();for(int cx=Math.floorDiv(b.minX(),16);cx<=Math.floorDiv(b.maxX(),16);cx++)for(int cz=Math.floorDiv(b.minZ(),16);cz<=Math.floorDiv(b.maxZ(),16);cz++){
                        level.getChunk(cx,cz);saved.markComplete(cx,cz);
                    }
                    for(int px=b.minX();px<=b.maxX();px++)for(int pz=b.minZ();pz<=b.maxZ();pz++)for(int y=f.minimumY();y<=f.maximumY();y++)
                        level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(f,px,y,pz),18);
                    if(!f.municipalDevelopmentLot())h.assertTrue(state.registerFacility(f.id(),f.kind().name(),0,0,f.address()),"Original finite facilities register once");
                }
                for(var civilian:state.civilians())field(civilian,"routine",Routine.SHELTERED);
                int purchases=0;for(var civilian:state.civilians())if(purchases<16&&state.purchaseNecessities(civilian.id(),"f/0/0/supermarket/0",2))purchases++;
                h.assertTrue(purchases==16,"Sixteen actual purchases fund the original declared prior-shop demand");
                worker=state.civilians().stream().filter(c->c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED&&c.workplace().isEmpty())
                        .filter(c->(mode!=Mode.OTHER_BED&&mode!=Mode.COMMISSIONED)||CityResidenceActivity.assignment(level,state,c).isPresent()).findFirst().orElseThrow();
                h.assertTrue(state.employ(worker.id(),source.id()),"The original public supplier employs an existing engineer");
                field(worker,"routine",Routine.WORKING);field(worker,"location",source.id());field(worker,"lastRoutineSlot",level.getGameTime()/6000);
                company=state.business(source.id());stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                h.assertTrue(stock!=null&&stock.isEmpty(),"Original native source stock starts empty");
                long cycle=CityLifeService.cycle(level.getServer());CityDevelopment.advance(level,state,cycle);
                var shop=plan.facility(state.development().facility()).orElseThrow();
                declarePrefix(shop,state.development(),DevelopmentBlueprint.steps(shop).size());CityDevelopment.advance(level,state,cycle);
                h.assertTrue(state.development().commissioned()&&state.housing()==null,"Prior paid native shop commissions before declared household savings");
                var family=state.households().stream().filter(f->!f.members().contains(state.property(f.home()).owner().id())).findFirst().orElseThrow();
                for(var id:family.members()){
                    var civilian=state.civilian(id);long grant=6200-civilian.gold();
                    @SuppressWarnings("unchecked") var funds=(Map<Integer,Long>)read(state,"publicFunds");
                    funds.put(0,state.publicBalance(0)-grant);field(civilian,"gold",civilian.gold()+grant);
                }
                CityDevelopment.advance(level,state,cycle);project=state.development(target.id());
                h.assertTrue(project!=null&&worker.id().equals(project.worker())&&state.housing().heldGold()==12000,"Original savings, land and utility owners admit the funded HOUSE");
                var steps=DevelopmentBlueprint.steps(target);declarePrefix(target,project,mode==Mode.COMMISSIONED?steps.size():244);
                bed=steps.stream().flatMap(s->s.cells().stream()).filter(c->c.state().getBlock() instanceof BedBlock
                        &&c.state().getValue(BedBlock.PART)==BedPart.HEAD).findFirst().orElseThrow().position();
                h.assertTrue(level.getBlockState(bed).is(Blocks.LIGHT_BLUE_BED),"The declared paid prefix contains the actual original bed head");
                if(mode==Mode.COMMISSIONED){CityDevelopment.advance(level,state,cycle);h.assertTrue(project.commissioned()&&InfrastructureServer.isReady(level,target.id()),"Only normal full-blueprint commission establishes the completed-house control");}
                else h.assertTrue(project.cursor()==244&&!project.commissioned()&&state.property(target.id())==null,"The original worksite remains uncommissioned at the observed paid prefix");
                person=worker;
                if(mode==Mode.OTHER_CIVILIAN){
                    person=state.civilians().stream().filter(c->!c.id().equals(worker.id())&&c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED&&c.workplace().isEmpty())
                            .filter(c->CityResidenceActivity.assignment(level,state,c).isPresent()).findFirst().orElseThrow();
                    h.assertTrue(state.employ(person.id(),source.id()),"A different existing engineer owns its independent native HOME control");
                    field(person,"routine",Routine.WORKING);field(person,"location",source.id());
                }
                // Commissioning settles the deed, but deliberately leaves the
                // applicant in its original household until actual move-in.
                // This local admission component keeps that existing HOME;
                // the full housing journey separately proves new-home use.
                if(mode!=Mode.WORKER&&mode!=Mode.UNMANAGED_BODY){
                    // PR326's household owner is authoritative over native
                    // sleep. Positive controls use this actual person's own
                    // admitted bed and initial HOME routine, never a working
                    // engineer's arbitrary discovered worksite HOME.
                    // Readiness may span real scheduler ticks. Keep this declared
                    // initial civilian sheltered until its one body publication.
                    field(person,"routine",Routine.SHELTERED);field(person,"location",person.home());
                    positiveHome=CityResidenceActivity.assignment(level,state,person).orElseThrow();bed=positiveHome.bed();
                    h.assertTrue(!positiveHome.facility().id().equals(target.id()),
                            "A paid or commissioned worksite cannot replace the civilian's original assigned HOME before actual move-in");
                }
                var chunk=new ChunkPos(bed);for(int cx=chunk.x-1;cx<=chunk.x+1;cx++)for(int cz=chunk.z-1;cz<=chunk.z+1;cz++){
                    level.getChunk(cx,cz);long key=ChunkPos.asLong(cx,cz);chunks.add(key);
                    if(!level.getForcedChunks().contains(key)){level.setChunkForced(cx,cz,true);forced.add(key);}
                }
                observer=TestHunters.unawakened(h);observer.player.setPos(Vec3.atBottomCenterOf(positiveHome==null?target.entrance():positiveHome.facility().entrance()));level.addNewPlayer(observer.player);
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void declarePrefix(InfrastructurePlan.Facility f,DevelopmentProject p,int count)throws Exception{
            var steps=DevelopmentBlueprint.steps(f);var inputs=new LinkedHashMap<Item,Integer>();
            for(int i=p.cursor();i<count;i++)inputs.merge(steps.get(i).item(),1,Integer::sum);
            h.assertTrue(stock.isEmpty(),"Each finite declared prefix starts with empty original native stock");int slot=0;
            for(var input:inputs.entrySet())for(int left=input.getValue();left>0;left-=input.getKey().getDefaultMaxStackSize()){
                h.assertTrue(slot<stock.getContainerSize(),"The finite prefix inputs fit in original native storage");
                stock.setItem(slot++,new ItemStack(input.getKey(),Math.min(left,input.getKey().getDefaultMaxStackSize())));
            }
            long money=state.totalGold();
            for(int i=p.cursor();i<count;i++){
                var step=steps.get(i);boolean taken=false;
                for(int j=0;j<stock.getContainerSize();j++)if(stock.getItem(j).is(step.item())){taken=stock.removeItem(j,1).getCount()==1;break;}
                h.assertTrue(taken&&InfrastructureGeneration.placeDevelopmentStep(level,f,step),"Declared paid cells consume exact real inputs through the native writer");
                field(p,"cursor",i+1);field(p,"escrow",p.escrow()-1);field(company,"cash",company.cash()+1);
            }
            stock.setChanged();h.assertTrue(stock.isEmpty()&&state.totalGold()==money,"Declared prefix conserves native material and existing money");
        }
        void start(){NativeFixtureReadiness.run(h,"worksite_sleep_"+mode,()->NativeFixtureReadiness.ready(level,chunks,bed.getY())
                    &&level.getPoiManager().getType(bed).filter(t->t.is(PoiTypes.HOME)).isPresent(),100,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostic);}
        void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                if(positiveHome!=null){
                    h.assertTrue(person.routine()==Routine.SHELTERED&&person.trip()==null&&person.destination().isEmpty(),
                            "Readiness preserves the declared initial household; no pending native departure is cleared or cancelled");
                    level.setDayTime(18_000);declaredNight=true;
                    field(person,"routine",Routine.HOME);field(person,"location",person.home());
                }
                body=new ObservedVillager(level,this);body.setUUID(mode==Mode.UNMANAGED_BODY?UUID.randomUUID():person.id());body.setPersistenceRequired();
                if(mode!=Mode.UNMANAGED_BODY)body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);BlockPos feet=null;
                for(var candidate:List.of(bed.east(),bed.west(),bed.south(),bed.north().east(),bed.north().west()))
                    if((Boolean)safe.invoke(null,level,candidate,body)&&bed.closerToCenterThan(Vec3.atBottomCenterOf(candidate),2)
                            &&(positiveHome==null||positiveHome.unit().room().bounds().contains(Vec3.atBottomCenterOf(candidate)))){feet=candidate;break;}
                h.assertTrue(feet!=null,"An original clear loaded floor lets native sleep admission see the real bed within two blocks");
                body.setPos(Vec3.atBottomCenterOf(feet));previous=body.position();
                field(person,"lastRoutineSlot",level.getGameTime()/6000);
                if(mode!=Mode.UNMANAGED_BODY)state.density(1);
                h.assertTrue(level.addFreshEntity(body)&&!body.isNoAi()&&!body.isNoGravity(),"The original identity publishes once with ordinary native AI and gravity");
                // The ordinary join callback installs the Citylife profession
                // and may rebuild the Brain. Declare native behavior inputs
                // afterward in this same initial setup frame, before any tick.
                h.assertTrue(level.getPoiManager().getFreeTickets(bed)==1,"The actual native HOME starts unclaimed");
                var claimed=level.getPoiManager().take(t->t.is(PoiTypes.HOME),(type,pos)->pos.equals(bed),bed,1);
                h.assertTrue(claimed.filter(bed::equals).isPresent()&&level.getPoiManager().getFreeTickets(bed)==0,"This body actually reserves the exact native HOME ticket");
                body.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(level.dimension(),bed));
                body.getBrain().setActiveActivityIfPossible(Activity.REST);
                h.assertTrue(body.getBrain().isActive(Activity.REST)
                        &&body.getBrain().getMemory(MemoryModuleType.HOME).filter(p->p.pos().equals(bed)).isPresent()
                        &&body.getBrain().checkMemory(MemoryModuleType.LAST_WOKEN,MemoryStatus.REGISTERED)
                        &&body.getBrain().getMemory(MemoryModuleType.LAST_WOKEN).isEmpty()
                        &&!body.isPassenger()&&bed.closerToCenterThan(body.position(),2)
                        &&!level.getBlockState(bed).getValue(BedBlock.OCCUPIED),
                        "The actual joined native Brain and unoccupied bed satisfy the ordinary sleep-start preconditions");
                total=state.totalGold();escrow=project.escrow();cursor=project.cursor();projectWorker=project.worker();stockBefore=stock.saveWithoutMetadata(level.registryAccess()).toString();
                if(mode==Mode.WORKER){
                    var beforeAttempt=body.position();boolean started=new SleepInBed().tryStart(level,body,level.getGameTime());
                    directDenied=!started;
                    h.assertTrue(!started&&body.sleepCalls==0&&!body.isSleeping()&&body.position().equals(beforeAttempt)
                            &&body.getBrain().getMemory(MemoryModuleType.HOME).filter(p->p.pos().equals(bed)).isPresent()
                            &&level.getPoiManager().getFreeTickets(bed)==0,"Actual native pre-admission refuses this worker without moving it or inventing sleep/POI bookkeeping");
                }
                observe("published");return;
            }
            h.assertTrue(body.isAlive()&&!body.isRemoved()&&level.getEntity(body.getUUID())==body&&!body.isNoAi()&&!body.isNoGravity(),"Every observation retains the original ordinary-AI native body");
            if(body.tickCount==lastObservedEntityTick)return;
            h.assertTrue(body.tickCount==lastObservedEntityTick+1,"Each observation follows exactly one original native body tick");
            lastObservedEntityTick=body.tickCount;
            h.assertTrue(project.cursor()==cursor&&project.escrow()==escrow&&Objects.equals(project.worker(),projectWorker)
                    &&state.totalGold()==total&&stockBefore.equals(stock.saveWithoutMetadata(level.registryAccess()).toString()),"Sleep admission does not settle a construction unit or alter original funding and stock");
            observe("native_tick");
            if(mode==Mode.WORKER){
                h.assertTrue(body.position().distanceTo(previous)<=1.5&&body.sleepCalls==0&&!body.isSleeping(),"The active worker keeps ordinary movement; no synthetic bed-entry distance exemption exists");previous=body.position();
                if(!homeRetired){
                    h.assertTrue(body.getBrain().getMemory(MemoryModuleType.HOME).isEmpty()&&level.getPoiManager().getFreeTickets(bed)==1,
                            "The first native pre-AI pass releases this body's actual unauthorized ticket and only its unfinished-worksite HOME");
                    homeRetired=true;
                }
                // AcquirePoi may claim a native HOME again after its initial
                // 0–19 tick delay. Do not suppress or mistake that ordinary
                // behavior for failed retirement; every attempted sleep still
                // passes the original admission hook on subsequent ticks.
                if(++observedTicks<12)return;
            }else{
                if(body.successfulSleeps==0)return;
                h.assertTrue(body.successfulSleeps==1&&body.isSleeping()&&bed.equals(body.entered)&&body.nativeSleeping
                        &&body.afterEntry.equals(new Vec3(bed.getX()+.5,bed.getY()+.6875,bed.getZ()+.5))
                        &&body.getBrain().getMemory(MemoryModuleType.HOME).filter(p->p.pos().equals(bed)).isPresent()
                        &&level.getPoiManager().getFreeTickets(bed)==0,"The distinct control keeps its admitted household or unmanaged native HOME ticket and exactly one actual successful sleep entry");
            }
            passed=true;close();h.succeed();
        }
        void put(BlockPos point,BlockState value){before.putIfAbsent(point.immutable(),level.getBlockState(point));authored.put(point.immutable(),value);level.setBlock(point,value,18);}
        void observeAdmission(ObservedVillager actor,BlockPos requested){
            if(admissions.size()>=8)return;
            var row=new LinkedHashMap<String,Object>();admissions.add(row);
            row.put("tick",level.getGameTime());row.put("day_time",level.getDayTime());row.put("requested_bed",requested.toString());
            row.put("on_ground",actor.onGround());row.put("position",List.of(actor.getX(),actor.getY(),actor.getZ()));
            row.put("routine",person.routine().name());row.put("home",person.home());row.put("location",person.location());
            row.put("destination",person.destination());row.put("trip",String.valueOf(person.trip()));
            row.put("canonical",level.getEntity(actor.getUUID())==actor&&state.civilian(actor.getUUID())==person);
            row.put("hurt_memory",actor.getBrain().hasMemoryValue(MemoryModuleType.HURT_BY));
            row.put("hostile_memory",actor.getBrain().hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE));
            var assigned=CityResidenceActivity.assignment(level,state,person).orElse(null);
            row.put("assigned_bed",assigned==null?"":assigned.bed().toString());
            if(assigned==null)return;
            try{
                var real=CityResidenceActivity.class.getDeclaredMethod("realBed",ServerLevel.class,CityResidenceActivity.Assignment.class);real.setAccessible(true);
                var stand=CityResidenceActivity.class.getDeclaredMethod("standing",ServerLevel.class,CityResidenceActivity.Assignment.class,Entity.class);stand.setAccessible(true);
                var ready=CityResidenceActivity.class.getDeclaredMethod("readyToSleep",ServerLevel.class,CityResidenceActivity.Assignment.class,Villager.class,BlockPos.class);ready.setAccessible(true);
                var settled=CityResidenceActivity.class.getDeclaredMethod("settled",Civilian.class);settled.setAccessible(true);
                var point=(BlockPos)stand.invoke(null,level,assigned,actor);
                row.put("settled",settled.invoke(null,person));row.put("real_bed",real.invoke(null,level,assigned));
                row.put("standing",String.valueOf(point));row.put("ready_to_sleep",ready.invoke(null,level,assigned,actor,point));
                row.put("actual_bed",level.getBlockState(assigned.bed()).toString());
            }catch(ReflectiveOperationException failure){row.put("observation_error",failure.toString());}
        }
        void observe(String stage){
            if(frames.size()>=101||body==null)return;var frame=new LinkedHashMap<String,Object>();
            frame.put("stage",stage);frame.put("tick",level.getGameTime());frame.put("entity_tick",body.tickCount);frame.put("position",List.of(body.getX(),body.getY(),body.getZ()));
            frame.put("sleep_calls",body.sleepCalls);frame.put("successful_sleep_entries",body.successfulSleeps);frame.put("sleeping",body.isSleeping());frame.put("home",body.getBrain().getMemory(MemoryModuleType.HOME).map(Object::toString).orElse(""));
            frame.put("free_home_tickets",level.getPoiManager().getFreeTickets(bed));frame.put("cursor",project.cursor());frame.put("escrow",project.escrow());frames.add(frame);
        }
        String diagnostic(){return "mode="+mode+"/body="+(body==null?"none":body.position())+"/sleep_calls="+(body==null?0:body.sleepCalls)+"/"+NativeFixtureReadiness.describe(level,chunks,bed==null?81:bed.getY(),setupStarted);}
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                var proof=new LinkedHashMap<String,Object>();proof.put("passed",passed);proof.put("mode",mode.name());proof.put("direct_native_admission_denied",directDenied);proof.put("original_home_retired",homeRetired);
                proof.put("scope","Declared finite native prefixes and native HOME/REST behavior inputs; actual owned POI reservation, native sleep admission and normal AI ticks only. Household positives declare one initial night; no game-time advancement, construction journey or restart claim.");
                proof.put("native_admission_observations",admissions);proof.put("declared_initial_night",declaredNight);proof.put("original_fixture_day",originalDay);
                proof.put("frames",frames);proof.put("diagnostic",diagnostic());
                var file=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-journey-evidence/worksite-sleep-"+mode.name().toLowerCase(Locale.ROOT)+".json");
                Files.createDirectories(file.getParent());Files.writeString(file,new GsonBuilder().setPrettyPrinting().create().toJson(proof));
            }catch(Exception failure){if(passed)throw new IllegalStateException("Native sleep controls require their receipt",failure);}
            finally{
                if(body!=null)body.discard();
                if(observer!=null)observer.close();
                for(var entry:before.entrySet())if(DevelopmentBlueprint.matches(level.getBlockState(entry.getKey()),authored.get(entry.getKey())))level.setBlock(entry.getKey(),entry.getValue(),18);
                for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
                try{original.close();}finally{if(declaredNight)level.setDayTime(originalDay);}
            }
        }
    }
    private static Object read(Object value,String name)throws ReflectiveOperationException{var field=value.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(value);}
    private static void field(Object value,String name,Object next)throws ReflectiveOperationException{var field=value.getClass().getDeclaredField(name);field.setAccessible(true);field.set(value,next);}
}
