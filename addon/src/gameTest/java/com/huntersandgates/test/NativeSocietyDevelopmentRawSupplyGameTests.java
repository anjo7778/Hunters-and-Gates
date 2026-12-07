package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored original workshop/finite48-cell stockpile, one real tool, five
 * declared ingots and one coal. No natural regional extraction or freight is
 * claimed. The moving case uses normal engineer hooks and native elapsed
 * mining, furnace, crafting and pickup owners without placement or a clock
 * override; other cases are synchronous demand-admission components. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentRawSupplyGameTests {
    private NativeSocietyDevelopmentRawSupplyGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_raw_supply_walk",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_201)
    public static void developmentEngineerMinesSmeltsCraftsAndCollectsFiniteInputs(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    @GameTest(template="empty",batch="huntersgates_development_raw_supply_admission",timeoutTicks=160)
    public static void onlyCurrentOwnedSupportedDemandCanRequestFiniteRawWork(GameTestHelper helper)throws Exception{
        try(var f=new Fixture(helper,0,0)){
            var task=f.task();helper.assertTrue(task!=null,"Current funded iron-bars demand sees the actual finite original ore and tool");
            var copied=CityLifeCodec.decode(CityLifeCodec.encode(f.state)).development();
            helper.assertTrue(f.rawTask.invoke(null,f.level,f.state,copied,f.source,f.worker)==null,
                    "A decoded lookalike outside the authoritative project collection cannot reserve original raw work");
            var other=f.state.civilians().stream().filter(c->!c.id().equals(f.worker.id())).findFirst().orElseThrow();
            helper.assertTrue(f.rawTask.invoke(null,f.level,f.state,f.project,f.source,other)==null,
                    "Another original resident cannot take the assigned development worker's raw task");
            var property=f.state.property(f.source.id());field(property,"locked",true);
            try{helper.assertTrue(f.task()==null,"A locked original supplier never grants access through the new development adapter");}
            finally{field(property,"locked",false);}
            // Observe the actual existing intake path without purchasing or
            // changing the declared five ingots and one coal.
            var intake=MunicipalSupplyIntake.class.getDeclaredMethod("demand",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.Facility.class,List.class,ItemStack.class,String.class);
            intake.setAccessible(true);
            var stockBefore=java.util.stream.IntStream.range(0,f.stock.getContainerSize())
                    .mapToObj(i->f.stock.getItem(i).copy()).toList();
            helper.assertTrue((Integer)intake.invoke(null,f.level,f.state,f.source,stockBefore,
                            new ItemStack(Items.RAW_IRON),"minecraft:raw_iron")==1
                            &&(Integer)intake.invoke(null,f.level,f.state,f.source,stockBefore,
                            new ItemStack(Items.COAL),"minecraft:coal")==0
                            &&(Integer)intake.invoke(null,f.level,f.state,f.source,stockBefore,
                            new ItemStack(Items.RAW_COPPER),"minecraft:raw_copper")==0,
                    "The existing funded intake sees exactly one missing raw iron, no duplicate stored fuel and no unrelated ore");
            // Declare a read-only native in-process inventory control.
            // Move the original coal into its real furnace, and declare one
            // raw input. No cooking time, output or fee is simulated.
            var originalCoal=f.stock.getItem(2).copy();
            f.stock.setItem(2,ItemStack.EMPTY);
            try{
                f.furnace.setItem(0,new ItemStack(Items.RAW_IRON));
                f.furnace.setItem(1,originalCoal.copy());
                var inProcessStock=java.util.stream.IntStream.range(0,f.stock.getContainerSize())
                        .mapToObj(i->f.stock.getItem(i).copy()).toList();
                helper.assertTrue((Integer)intake.invoke(null,f.level,f.state,f.source,inProcessStock,
                                new ItemStack(Items.RAW_IRON),"minecraft:raw_iron")==0
                                &&(Integer)intake.invoke(null,f.level,f.state,f.source,inProcessStock,
                                new ItemStack(Items.COAL),"minecraft:coal")==0,
                        "Matching native queued ore and loaded fuel suppress the duplicate purchases");
                f.furnace.setItem(1,ItemStack.EMPTY);
                helper.assertTrue((Integer)intake.invoke(null,f.level,f.state,f.source,inProcessStock,
                                new ItemStack(Items.COAL),"minecraft:coal")==1,
                        "Queued raw ore still requires fuel when neither the native furnace nor barrel has any");
                f.furnace.setItem(0,new ItemStack(Items.RAW_COPPER));
                helper.assertTrue((Integer)intake.invoke(null,f.level,f.state,f.source,inProcessStock,
                                new ItemStack(Items.RAW_IRON),"minecraft:raw_iron")==1,
                        "Unrelated native ore cannot satisfy the original iron input");
            }finally{
                f.furnace.setItem(0,ItemStack.EMPTY);
                f.furnace.setItem(1,ItemStack.EMPTY);
                f.stock.setItem(2,originalCoal);
            }
            // One additional finite finished input is declared for this
            // synchronous priority control and stays in the actual barrel.
            f.stock.setItem(4,new ItemStack(Items.IRON_BARS));
            var stockWithProduct=java.util.stream.IntStream.range(0,f.stock.getContainerSize())
                    .mapToObj(i->f.stock.getItem(i).copy()).toList();
            helper.assertTrue((Integer)intake.invoke(null,f.level,f.state,f.source,stockWithProduct,
                            new ItemStack(Items.RAW_IRON),"minecraft:raw_iron")==0,
                    "Existing actual finished stock also suppresses upstream purchase demand");
            helper.assertTrue(f.task()==null&&!f.work()&&f.stock.getItem(4).is(Items.IRON_BARS)
                            &&f.stock.getItem(4).getCount()==1&&f.state.municipalOreMask(f.source.id())==0,
                    "Existing actual finished stock wins before any finite ore is extracted or a furnace is fed");
            helper.assertTrue(f.project.cursor()==0&&f.cargo()==0&&f.project.escrow()==f.escrow&&f.state.totalGold()==f.money
                            &&f.furnace.isEmpty()&&f.stock.getItem(0).getDamageValue()==0&&f.state.repairs().isEmpty(),
                    "Admission controls cannot create a repair job, item custody, fee, tool wear or paid progress");
        }
        try(var f=new Fixture(helper,2,1)){
            helper.assertTrue(f.steps.get(2).item()==Items.WHITE_CONCRETE&&f.task()==null&&!f.work(),
                    "The exact next concrete cell has no supported raw recipe and remains an actual-stock hold despite nearby ore");
            helper.assertTrue(f.project.cursor()==2&&f.project.escrow()==f.escrow&&f.state.totalGold()==f.money
                            &&f.state.municipalOreMask(f.source.id())==0&&f.stock.getItem(0).getDamageValue()==0&&f.furnace.isEmpty(),
                    "Unsupported material demand cannot consume finite source resources or settle construction money");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_development_raw_supply_funding",timeoutTicks=160)
    public static void missingPaidCellNeedsItsExistingReplacementLaborGoldBeforeRawWork(GameTestHelper helper)throws Exception{
        try(var f=new Fixture(helper,2,2)){
            var paid=f.steps.getFirst();for(var cell:paid.cells())f.level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),3);
            CityDevelopment.advance(f.level,f.state,CityLifeService.cycle(f.level.getServer()));
            helper.assertTrue(f.project.repairIndex()==0&&f.project.cursor()==2&&f.task()!=null,
                    "The original project observes actual lost paid work and its funded replacement input demand");
            // Declare a conserved scarcity fixture: existing public funds are
            // held by one existing household member, not deleted or minted.
            var holder=f.state.civilians().stream().filter(c->!c.id().equals(f.worker.id())).findFirst().orElseThrow();
            @SuppressWarnings("unchecked") var publicFunds=(Map<Integer,Long>)value(f.state,"publicFunds");
            long publicGold=f.state.publicBalance(0),held=holder.gold();publicFunds.put(0,0L);field(holder,"gold",held+publicGold);
            helper.assertTrue(f.state.totalGold()==f.money&&f.state.publicBalance(0)==0&&f.task()==null&&!f.work(),
                    "A real missing paid cell cannot start finite raw processing without its additional existing labor gold");
            helper.assertTrue(f.project.cursor()==2&&f.project.escrow()==f.escrow&&f.cargo()==0
                            &&f.state.municipalOreMask(f.source.id())==0&&f.stock.getItem(0).getDamageValue()==0&&f.furnace.isEmpty(),
                    "An unfunded replacement preserves original prefix escrow, source resources and absent carried custody");
            publicFunds.put(0,publicGold);field(holder,"gold",held);
            helper.assertTrue(f.state.totalGold()==f.money&&f.task()!=null,
                    "Restoring the same existing funding reopens the original demand without a debit during admission");
        }
        helper.succeed();
    }

    private static final class Work implements AutoCloseable {
        final GameTestHelper helper;final Fixture f;final long setupStarted=System.nanoTime();
        final List<Map<String,Object>> observations=new ArrayList<>();
        Villager body;TestHunters observer;Vec3 initial,previous;
        long started=-1,firstOre=-1,firstLoaded=-1,firstOutput=-1;
        double walked,largestStep;boolean joined,closed,passed,receiptWritten;
        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;f=new Fixture(helper,0,3);
            try{observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(f.source.entrance().offset(3,0,0)));f.level.addNewPlayer(observer.player);}
            catch(Exception|Error failure){f.close();throw failure;}
        }
        void start(){NativeFixtureReadiness.run(helper,"development_raw_supply_walk",
                ()->NativeFixtureReadiness.ready(f.level,f.chunks,f.source.groundY()+1),1_200,
                ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);}
        private void step()throws Exception{
            if(closed)return;
            long now=f.level.getGameTime();
            if(body==null){
                body=EntityType.VILLAGER.create(f.level);helper.assertTrue(body!=null,"The existing assigned engineer receives one normal native view");
                body.setUUID(f.worker.id());body.setPersistenceRequired();initial=Vec3.atBottomCenterOf(f.source.entrance());body.setPos(initial);previous=initial;
                helper.assertTrue(f.level.addFreshEntity(body),"Only setup positions the original worker at the unchanged original workshop entrance");
                started=now;observe("initial_publication");return;
            }
            observe("before_step");
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity()
                            &&f.level.getEntity(f.worker.id())==body,
                    "The same worker retains ordinary native movement, gravity and existing identity");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            helper.assertTrue(delta<=1.5&&body.getY()>=f.source.groundY()+1-.001,"All actual motion stays above the original source floor at ordinary native speed");
            if(!joined){
                if(!body.onGround())return;
                helper.assertTrue(body.position().equals(initial),"Ordinary gravity establishes the original entrance before active work");
                f.state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(f.level,body);joined=true;return;
            }
            long mask=f.state.municipalOreMask(f.source.id());
            if(mask!=0&&firstOre<0){firstOre=now;helper.assertTrue(firstOre-started>=60,"An original ore receipt cannot appear before sixty actual native ticks");}
            if(!f.furnace.getItem(0).isEmpty()&&firstLoaded<0)firstLoaded=now;
            if(firstOutput<0&&(!f.furnace.getItem(2).isEmpty()||f.count(Items.IRON_INGOT)>5||f.count(Items.IRON_BARS)>0||f.cargo()>0)){
                firstOutput=now;helper.assertTrue(firstLoaded>=0&&firstOutput-firstLoaded>=f.cookTicks-1,
                        "The actual native smelting recipe elapses before its real output reaches crafting or carried custody");
            }
            helper.assertTrue(f.project.cursor()==0&&f.project.escrow()==f.escrow&&f.state.totalGold()==f.money
                            &&f.state.externalInflow()==f.inflow&&f.state.externalOutflow()==f.outflow
                            &&f.company.cash()+f.company.totalWages()+f.stockValue()==f.supplierValue&&f.state.repairs().isEmpty(),
                    "Finite extraction, processing and unpaid pickup create no placement, repair job or work fee and conserve original money");
            helper.assertTrue(mask==0||mask==(1L<<f.ore.index()),"Only the exact current iron input may consume one original finite stockpile cell");
            if(f.cargo()==0)return;
            helper.assertTrue(firstOre>=0&&firstOutput>=0&&f.cargo()==2&&"minecraft:iron_bars".equals(value(f.project,"cargoItem"))
                            &&f.count(Items.IRON_BARS)==14&&f.count(Items.IRON_INGOT)==0&&f.count(Items.RAW_IRON)==0
                            &&f.count(Items.COAL)==0&&f.furnace.getItem(0).isEmpty()&&f.furnace.getItem(2).isEmpty(),
                    "Five declared ingots plus one actually mined and smelted ingot produce sixteen real bars: two carried and fourteen still stored");
            helper.assertTrue(mask==(1L<<f.ore.index())&&f.level.getBlockState(f.ore.position()).isAir()
                            &&f.stock.getItem(0).is(Items.IRON_PICKAXE)&&f.stock.getItem(0).getDamageValue()==1&&walked>6,
                    "Actual within-workshop movement consumes one original ore cell with one finite tool wear receipt");
            var decoded=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            helper.assertTrue(decoded.municipalOreMask(f.source.id())==mask&&decoded.development().cursor()==0
                            &&((Number)value(decoded.development(),"cargoCount")).intValue()==2,
                    "The existing saved Society owner retains exact depletion and original unpaid development cargo");
            helper.assertTrue(!InfrastructureServer.isReady(f.level,f.target.id())&&f.state.property(f.target.id())==null,
                    "Producing real inputs does not claim a completed building");
            passed=true;observe("actual_bars_pickup");writeReport();close();helper.succeed();
        }
        private void observe(String phase)throws ReflectiveOperationException{
            if(body==null||observations.size()>=256)return;
            long elapsed=f.level.getGameTime()-started;if(phase.equals("before_step")&&elapsed>32&&elapsed%10!=0)return;
            var row=new LinkedHashMap<String,Object>();row.put("phase",phase);row.put("tick",f.level.getGameTime());row.put("position",List.of(body.getX(),body.getY(),body.getZ()));
            row.put("on_ground",body.onGround());row.put("cursor",f.project.cursor());row.put("cargo",f.cargo());row.put("ore_mask",f.state.municipalOreMask(f.source.id()));
            row.put("stock",Map.of("ingots",f.count(Items.IRON_INGOT),"raw_iron",f.count(Items.RAW_IRON),"coal",f.count(Items.COAL),"bars",f.count(Items.IRON_BARS),"tool_wear",f.stock.getItem(0).getDamageValue()));
            row.put("furnace",List.of(f.furnace.getItem(0).toString(),f.furnace.getItem(1).toString(),f.furnace.getItem(2).toString()));row.put("path",path(body.getNavigation().getPath()));
            row.put("money",f.state.totalGold());row.put("inflow",f.state.externalInflow());row.put("outflow",f.state.externalOutflow());row.put("provider_value",f.company.cash()+f.company.totalWages()+f.stockValue());
            observations.add(row);
        }
        private String diagnostics(){return NativeFixtureReadiness.describe(f.level,f.chunks,f.source.groundY()+1,setupStarted)
                +"/body="+(body==null?"absent":body.position())+"/mask="+f.state.municipalOreMask(f.source.id())+"/ore="+firstOre+"/load="+firstLoaded+"/output="+firstOutput+"/path="+(body==null?"none":path(body.getNavigation().getPath()));}
        private void writeReport()throws Exception{
            if(receiptWritten)return;var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("status",passed?"finite_native_supply_collected":"stopped_before_collection");
            report.put("scope","Authored original local ore yard, one actual pickaxe, five ingots and one coal; normal existing engineer mining/native furnace/crafting/pickup. No regional freight, renewable source, building placement or process restart claim.");
            report.put("budget",1_200);report.put("started",started);report.put("finished",f.level.getGameTime());report.put("ore_tick",firstOre);report.put("furnace_load_tick",firstLoaded);report.put("native_output_tick",firstOutput);report.put("native_cooking_ticks",f.cookTicks);
            report.put("walked",walked);report.put("largest_step",largestStep);report.put("diagnostic",diagnostics());report.put("observations",observations);
            var file=f.level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-journey-evidence/finite-raw-supply.json");Files.createDirectories(file.getParent());
            Files.writeString(file,new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n",java.nio.file.StandardOpenOption.CREATE_NEW);receiptWritten=true;
        }
        @Override public void close(){
            if(closed)return;closed=true;Throwable error=null;
            try{observe("before_cleanup");writeReport();}catch(Exception|Error failure){error=failure;com.mojang.logging.LogUtils.getLogger().error("Could not preserve finite development supply evidence",failure);}
            finally{try{if(body!=null)body.discard();}finally{try{if(observer!=null)observer.close();}finally{f.close();}}}
            if(passed&&error!=null)throw new IllegalStateException("Successful native supply needs its actual receipt",error);
        }
    }
    private static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture original;final ServerLevel level;final CityLifeState state;
        final InfrastructurePlan.Facility target,source;final CityLifeState.DevelopmentProject project;
        final CityLifeState.Civilian worker;final CityLifeState.Business company;final List<DevelopmentBlueprint.Step> steps;
        final BarrelBlockEntity stock;final FurnaceBlockEntity furnace;final MunicipalOreYard.Cell ore;
        final Method rawTask,rawWork;final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final boolean mobGriefing;final long money,inflow,outflow,escrow,supplierValue;final int cookTicks;boolean closed;
        Fixture(GameTestHelper helper,int prefix,int variant)throws Exception{
            original=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=original.level;state=original.state;
            mobGriefing=level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            try{
                state.density(0);int x=1_070_000+variant*180_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),128)*1_024;
                int z=1_070_000+variant*180_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),128)*1_024;
                var facilities=new ArrayList<InfrastructurePlan.Facility>();
                facilities.add(facility(FacilityKind.GOVERNMENT,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.WORKSHOP,x+48,z,InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.SHOP,x+88,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.SUPERMARKET,x+160,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.RESTAURANT,x+208,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.APARTMENT,x+256,z,InfrastructurePlan.TEMPLATE_POLICY));
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
                var saved=InfrastructureSavedData.create(plan);original.active.put(level,saved);state.bind(plan.fingerprint());
                source=plan.repairSupplier().orElseThrow();target=plan.facility("f/0/0/shop/0").orElseThrow();
                for(var f:plan.facilities()){
                    var b=f.footprint();for(int cx=Math.floorDiv(b.minX(),16);cx<=Math.floorDiv(b.maxX(),16);cx++)for(int cz=Math.floorDiv(b.minZ(),16);cz<=Math.floorDiv(b.maxZ(),16);cz++){
                        retain(new ChunkPos(cx,cz));saved.markComplete(cx,cz);
                    }
                    for(int px=b.minX();px<=b.maxX();px++)for(int pz=b.minZ();pz<=b.maxZ();pz++)for(int y=f.minimumY();y<=f.maximumY();y++)
                        level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(f,px,y,pz),18);
                    if(!f.municipalDevelopmentLot())helper.assertTrue(state.registerFacility(f.id(),f.kind().name(),0,0,f.address()),"Existing facility owners register the finite authored component once");
                }
                var b=source.footprint();for(int cx=Math.floorDiv(b.minX(),16)-1;cx<=Math.floorDiv(b.maxX(),16)+1;cx++)for(int cz=Math.floorDiv(b.minZ(),16)-1;cz<=Math.floorDiv(b.maxZ(),16)+1;cz++)retain(new ChunkPos(cx,cz));
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int sales=0;for(var person:state.civilians())if(sales<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))sales++;
                helper.assertTrue(sales==16,"Actual finite resident purchases create the original128-gold realized demand");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id()),"One existing original resident takes the original public workshop job");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));project=state.development();company=state.business(source.id());steps=DevelopmentBlueprint.steps(target);
                helper.assertTrue(project!=null&&worker.id().equals(project.worker())&&project.anchor().equals(source.id())&&project.escrow()==5393&&steps.size()==393,
                        "Original land, observed demand, treasury, utilities and existing-worker gates admit the exact funded project");
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));furnace=(FurnaceBlockEntity)level.getBlockEntity(MunicipalOreYard.furnace(source));
                helper.assertTrue(stock!=null&&stock.isEmpty()&&furnace!=null&&furnace.isEmpty(),"Manually authored original template inventories begin empty with no hidden inputs");
                helper.assertTrue(prefix==0||prefix==2,"Only the declared zero or two-cell prefix is a fixture input");
                if(prefix>0){
                    stock.setItem(0,new ItemStack(Items.IRON_BARS,prefix));long before=state.totalGold();
                    for(int i=0;i<prefix;i++)helper.assertTrue(steps.get(i).item()==Items.IRON_BARS&&stock.removeItem(0,1).is(Items.IRON_BARS)
                            &&InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Each declared paid bar prefix consumes one real native item through the original writer");
                    field(project,"cursor",prefix);field(project,"escrow",project.escrow()-prefix);field(company,"cash",company.cash()+prefix);
                    helper.assertTrue(state.totalGold()==before&&stock.isEmpty(),"The declared prefix transfers existing escrow and contains no duplicated native input");
                }
                stock.setItem(0,new ItemStack(Items.IRON_PICKAXE));stock.setItem(1,new ItemStack(Items.IRON_INGOT,5));stock.setItem(2,new ItemStack(Items.COAL));stock.setChanged();
                ore=MunicipalOreYard.cells(source).stream().filter(c->c.resource()==MunicipalOreYard.Resource.IRON).findFirst().orElseThrow();
                helper.assertTrue(MunicipalOreYard.cells(source).size()==48&&level.getBlockState(ore.position()).is(Blocks.IRON_ORE)&&state.municipalOreMask(source.id())==0,
                        "The source owns exactly the original finite48-cell yard and no depletion receipt");
                var nativeRecipe=level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING,new SingleRecipeInput(new ItemStack(Items.RAW_IRON)),level).orElseThrow();
                cookTicks=nativeRecipe.value().getCookingTime();helper.assertTrue(cookTicks>0,"Native recipe time is observed without changing its progress or clock");
                var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
                rawTask=raw.getDeclaredMethod("developmentTask",ServerLevel.class,CityLifeState.class,CityLifeState.DevelopmentProject.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class);rawTask.setAccessible(true);
                rawWork=raw.getDeclaredMethod("workDevelopment",ServerLevel.class,CityLifeState.class,CityLifeState.DevelopmentProject.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class);rawWork.setAccessible(true);
                level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,level.getServer());
                money=state.totalGold();inflow=state.externalInflow();outflow=state.externalOutflow();escrow=project.escrow();supplierValue=company.cash()+company.totalWages()+stockValue();
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void retain(ChunkPos chunk){long key=chunk.toLong();chunks.add(key);level.getChunk(chunk.x,chunk.z);if(!level.getForcedChunks().contains(key)){level.setChunkForced(chunk.x,chunk.z,true);forced.add(key);}}
        Object task()throws Exception{return rawTask.invoke(null,level,state,project,source,worker);}
        boolean work()throws Exception{return (Boolean)rawWork.invoke(null,level,state,project,source,worker);}
        int cargo()throws ReflectiveOperationException{return ((Number)value(project,"cargoCount")).intValue();}
        int count(Item item){int result=0;for(int slot=0;slot<stock.getContainerSize();slot++)if(stock.getItem(slot).is(item))result+=stock.getItem(slot).getCount();return result;}
        long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        @Override public void close(){if(closed)return;closed=true;try{level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(mobGriefing,level.getServer());for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);}finally{original.close();}}
    }
    private static Map<String,Object> path(Path path){return path==null?Map.of("present",false):Map.of("present",true,"target",path.getTarget().toShortString(),"end",path.getEndNode()==null?"none":path.getEndNode().asBlockPos().toShortString(),"reached",path.canReach(),"done",path.isDone(),"index",path.getNextNodeIndex(),"count",path.getNodeCount());}
    private static Object value(Object owner,String name)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
    private static void field(Object owner,String name,Object value)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);}
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,String policy){var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,80,Direction.NORTH,policy,InfrastructurePlan.rooms(kind,box,80));}
}
