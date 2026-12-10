package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Paid finite-input components and ordinary joined-worker journeys. Existing
 * native furnaces alone burn fuel and advance recipes. Initial paid prefixes
 * declare current original demand; no upstream natural source, accelerated
 * clock, recursive manufacture or full manufactured shop is claimed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyBuildingSmeltingGameTests {
    private static final String BATCH="huntersgates_building_smelting",RAW="com.huntersandgates.citylife.MunicipalRawSupply";
    private enum Mode { JOURNEY, CAPACITY, OUTPUT_CALLBACK, MACHINE_REPLACEMENT, REPAIR_AUTHORITY, GATES }
    private record Spec(Item product,Item raw,Item intermediate,int inputs,int outputs,Item extra){String id(){return key(product);}}
    private static final Spec QUARTZ=new Spec(Items.SMOOTH_QUARTZ,Items.QUARTZ_BLOCK,Items.SMOOTH_QUARTZ,1,1,Items.AIR);
    private static final Spec STONE=new Spec(Items.SMOOTH_STONE_SLAB,Items.STONE,Items.SMOOTH_STONE,3,6,Items.AIR);
    private static final Spec GLASS=new Spec(Items.LIGHT_BLUE_STAINED_GLASS,Items.SAND,Items.GLASS,8,8,Items.LIGHT_BLUE_DYE);

    @GameTest(template="empty",batch=BATCH+"_quartz",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void developmentEngineerSmeltsPaidQuartzAndCollectsOriginalSmoothQuartz(GameTestHelper h)throws Exception{new Work(h,QUARTZ,Mode.JOURNEY).start(2_400);}
    @GameTest(template="empty",batch=BATCH+"_stone",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+3_201)
    public static void developmentEngineerSmeltsPaidStoneAndCraftsOriginalSmoothStoneSlabs(GameTestHelper h)throws Exception{new Work(h,STONE,Mode.JOURNEY).start(3_200);}
    @GameTest(template="empty",batch=BATCH+"_glass",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+4_801)
    public static void developmentEngineerSmeltsPaidSandAndCraftsOriginalStainedGlass(GameTestHelper h)throws Exception{new Work(h,GLASS,Mode.JOURNEY).start(4_800);}
    @GameTest(template="empty",batch=BATCH+"_capacity",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void actualCookedBuildingOutputWaitsForNativeBarrelCapacity(GameTestHelper h)throws Exception{new Work(h,QUARTZ,Mode.CAPACITY).start(2_400);}
    @GameTest(template="empty",batch=BATCH+"_output",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void nativeSmeltingRecipeCallbackCannotDuplicateTransferredCookedBuildingOutput(GameTestHelper h)throws Exception{new Work(h,QUARTZ,Mode.OUTPUT_CALLBACK).start(2_400);}
    @GameTest(template="empty",batch=BATCH+"_replacement",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void nativeSmeltingAuthorizationCannotCollectReplacedMachineContents(GameTestHelper h)throws Exception{new Work(h,QUARTZ,Mode.MACHINE_REPLACEMENT).start(2_400);}
    @GameTest(template="empty",batch=BATCH+"_repair",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void repairSmeltingCallbackRechecksEmploymentAndRetainsForeignDestination(GameTestHelper h)throws Exception{new Work(h,QUARTZ,Mode.REPAIR_AUTHORITY).start(2_400);}
    @GameTest(template="empty",batch=BATCH+"_gates",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void buildingSmeltingRequiresCurrentNativeRecipesPlainInputsFuelAndFundedWorker(GameTestHelper h)throws Exception{new Work(h,GLASS,Mode.GATES).start(200);}

    private static final class ObservedFurnace extends FurnaceBlockEntity {
        boolean transferSnapshot,outputReserved;
        ObservedFurnace(BlockPos pos,BlockState block){super(pos,block);}
        @Override public ItemStack getItem(int slot){var stack=super.getItem(slot);if(slot==2&&inside("machineTransfer"))transferSnapshot=true;return stack;}
        @Override public void setItem(int slot,ItemStack stack){
            if(slot==2&&stack.isEmpty()&&!super.getItem(slot).isEmpty()&&inside("machineTransfer"))outputReserved=true;
            super.setItem(slot,stack);
        }
    }
    private static final class Work implements AutoCloseable {
        final GameTestHelper h;final Spec spec;final Mode mode;final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;final CityLifeState state;final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final List<Map<String,Object>> trace=new ArrayList<>();final long setupStarted=System.nanoTime();
        final List<Map<String,Object>> economyTrace=new ArrayList<>();Map<String,Object> previousEconomy;
        private record BusinessAccount(CityLifeState.Business business,CityLifeState.Property property,CityLifeState.Owner owner,
                                       long cycle,long cash,long wages,long sales,Map<CityLifeState.Good,Integer> stock){
            BusinessAccount{stock=Map.copyOf(stock);}
            BusinessAccount observation(long observedCycle,long observedCash,Map<CityLifeState.Good,Integer> observedStock){
                return new BusinessAccount(business,property,owner,observedCycle,observedCash,wages,sales,observedStock);
            }
        }
        Map<String,BusinessAccount> accountedBusinesses=Map.of();long restockTransfers;int restockControlChecks;
        InfrastructurePlan plan;InfrastructurePlan.Facility source,target;List<DevelopmentBlueprint.Step> steps=List.of();
        CityLifeState.DevelopmentProject project;CityLifeState.Civilian worker;CityLifeState.Business company;CityLifeState.RepairJob repair;
        BarrelBlockEntity stock;ObservedFurnace furnace;TestHunters seller;Villager body;ItemEntity foreign;
        List<RecipeHolder<?>> originalRecipes;Method select,operate,present;Vec3 previous;
        int prefix,oldCook,oldFinished,smelts,unavailableReserved;long started=-1,paid,money,treasury,outflow,wallet,escrow,gold,wages,companyValue,cookTicks,blockedAt=-1,callbackTick=-1;
        double walked,largestStep;boolean initialized,joined,loaded,lit,blocked,freed,callbackFired,nestedDenied,passed,closed;

        Work(GameTestHelper h,Spec spec,Mode mode)throws Exception{
            this.h=h;this.spec=spec;this.mode=mode;original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            try{
                state.density(0);var make=NativeSocietyCityDevelopmentGameTests.class.getDeclaredMethod("plan",int.class,int.class,String.class);make.setAccessible(true);
                int x=1_100_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),128)*256;
                int z=1_100_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),128)*256;
                plan=(InfrastructurePlan)make.invoke(null,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY);source=plan.repairSupplier().orElseThrow();
                target=plan.facility(mode==Mode.REPAIR_AUTHORITY?"f/0/0/supermarket/0":"f/0/0/shop/0").orElseThrow();
                buildOriginalGeometry();state.bind(plan.fingerprint());
                for(var f:plan.facilities())if(!f.municipalDevelopmentLot())h.assertTrue(InfrastructureServer.isReady(level,f.id())&&state.registerFacility(f.id(),f.kind().name(),0,0,f.address()),"The original commissioned facilities retain their existing owners");
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                h.assertTrue(state.employ(worker.id(),source.id()),"One existing resident is employed by the original workshop");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);company=state.business(source.id());
                if(mode==Mode.REPAIR_AUTHORITY)recordRepair();else admitDevelopment();
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));var pos=MunicipalOreYard.furnace(source);
                var generated=(FurnaceBlockEntity)level.getBlockEntity(pos);
                h.assertTrue(stock!=null&&generated!=null&&generated.isEmpty()&&nonempty(stock)==1&&ItemStack.matches(stock.getItem(0),new ItemStack(Items.IRON_PICKAXE)),"Original generation provides its plain issued tool and empty native furnace, with no smelting inputs");
                furnace=new ObservedFurnace(pos,level.getBlockState(pos));furnace.loadWithComponents(generated.saveWithFullMetadata(level.registryAccess()),level.registryAccess());level.setBlockEntity(furnace);
                h.assertTrue(level.getBlockEntity(pos)==furnace&&furnace.isEmpty(),"The observation fixture retains the actual original native furnace cell and ticking owner");
                select=raw("developmentTask",ServerLevel.class,CityLifeState.class,CityLifeState.DevelopmentProject.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class,String.class);
                operate=raw("developmentWork",ServerLevel.class,CityLifeState.class,CityLifeState.DevelopmentProject.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class,String.class);
                present=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);present.setAccessible(true);
                seller=TestHunters.unawakened(h);seller.player.setPos(Vec3.atBottomCenterOf(source.terminal().north(2)));level.addNewPlayer(seller.player);original.registerPlayer(seller.player);
                observeEconomy("initial_registered_owners",true);
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void admitDevelopment()throws Exception{
            int bought=0;for(var person:state.civilians())if(bought<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))bought++;
            h.assertTrue(bought==16,"Actual funded resident purchases admit the original development demand");
            CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));project=state.development();
            h.assertTrue(project!=null&&worker.id().equals(project.worker()),"Existing utility, funding and assignment owners admit the project");
            steps=DevelopmentBlueprint.steps(target);while(prefix<steps.size()&&steps.get(prefix).item()!=spec.product())prefix++;
            h.assertTrue(steps.size()==393&&prefix<steps.size(),"The original 393-step shop supplies this current material");long total=state.totalGold();
            for(int i=0;i<prefix;i++)h.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared paid prefix uses the original native writer");
            field(project,"cursor",prefix);field(project,"escrow",project.escrow()-prefix);field(company,"cash",company.cash()+prefix);
            h.assertTrue(state.totalGold()==total&&InfrastructureGeneration.developmentClear(level,target,steps,prefix),"Declared completed work transfers existing escrow without new funds");
        }
        private void recordRepair()throws Exception{
            var required=MunicipalRepairSupply.class.getDeclaredMethod("requiredItem",InfrastructurePlan.Facility.class,BlockPos.class,BlockState.class);required.setAccessible(true);
            BlockPos found=null;var box=target.footprint();
            outer:for(int y=target.groundY();y<=target.groundY()+3;y++)for(int x=box.minX()+2;x<box.maxX()-1;x++)for(int z=box.minZ()+2;z<box.maxZ()-1;z++){
                var pos=new BlockPos(x,y,z);var block=level.getBlockState(pos);
                if(block.is(Blocks.SMOOTH_QUARTZ)&&required.invoke(null,target,pos,block)!=null){found=pos;break outer;}
            }
            h.assertTrue(found!=null,"An actual original public quartz cell supplies this repair demand");CityReconstruction.observe(level,List.of(found));level.setBlock(found,Blocks.AIR.defaultBlockState(),3);
            repair=state.repairs().stream().filter(j->j.facility().equals(target.id())&&!j.complete()).findFirst().orElseThrow();
            h.assertTrue(repair.repairCargo()==null&&repair.repairWorker()==null,"Recorded native damage has no fabricated material or worker custody");
        }
        private void buildOriginalGeometry(){
            for(var f:plan.facilities()){var b=f.footprint();for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)chunks.add(ChunkPos.asLong(x,z));}
            var b=source.footprint();for(int x=Math.floorDiv(b.minX(),16)-1;x<=Math.floorDiv(b.maxX(),16)+1;x++)for(int z=Math.floorDiv(b.minZ(),16)-1;z<=Math.floorDiv(b.maxZ(),16)+1;z++)chunks.add(ChunkPos.asLong(x,z));
            var saved=InfrastructureSavedData.create(plan);
            for(long key:chunks){
                var position=new ChunkPos(key);if(!level.getForcedChunks().contains(key)){level.setChunkForced(position.x,position.z,true);forced.add(key);}
                var chunk=RoadFurnitureGameTests.chunk(level,position);InfrastructureGeneration.build(chunk,plan);
                for(var f:plan.atChunk(position.x,position.z)){var box=f.footprint();
                    for(int x=Math.max(box.minX(),position.getMinBlockX());x<=Math.min(box.maxX(),position.getMaxBlockX());x++)for(int z=Math.max(box.minZ(),position.getMinBlockZ());z<=Math.min(box.maxZ(),position.getMaxBlockZ());z++)for(int y=70;y<=f.maximumY();y++){
                        var at=new BlockPos(x,y,z);level.setBlock(at,chunk.getBlockState(at),2);var authored=chunk.getBlockEntity(at);var live=level.getBlockEntity(at);
                        if(authored!=null&&live!=null)live.loadWithComponents(authored.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
                    }
                }
                if(plan.reservesChunk(position.x,position.z))saved.markComplete(position.x,position.z);
            }
            original.active.put(level,saved);
        }
        void start(int budget){NativeFixtureReadiness.run(h,"building_smelt_"+mode.name().toLowerCase(Locale.ROOT)+"_"+key(spec.intermediate()),
                ()->{try{observeEconomy("readiness",false);return NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)&&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())&&original.data.isWorldAgeInitialized()&&initialRestockReady();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},
                budget,()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);}
        /** Let the original Society cursor finish its first real daily stock
         * settlement before this component takes exact financial baselines.
         * This only reads its checkpoint; no clock or restock is advanced. */
        private boolean initialRestockReady()throws ReflectiveOperationException{
            long cycle=CityLifeService.cycle(level.getServer());
            for(var business:state.businesses()){
                var property=state.property(business.facility());
                if(property!=null&&Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(property.kind())
                        &&(long)read(business,"lastRestockCycle")<cycle)return false;
            }
            return true;
        }
        private void initialize()throws ReflectiveOperationException{
            observeEconomy("before_financial_baseline",true);
            money=state.totalGold();treasury=state.publicBalance(source.countryId());outflow=state.externalOutflow();wallet=PlayerGuildFunds.balance(seller.player);
            escrow=project==null?0:project.escrow();gold=worker.gold();wages=company.totalWages();companyValue=providerValue();
            accountedBusinesses=businessAccounts();
            h.assertTrue(restockTransfer(accountedBusinesses,accountedBusinesses,CityLifeService.cycle(level.getServer()),treasury,0)==0,
                    "The account baseline retains the original public businesses and their bounded native stock");
            var inventory=seller.player.getInventory();for(int i=0;i<3;i++)h.assertTrue(inventory.getItem(i).isEmpty(),"Declared finite player input slots begin empty");
            inventory.setItem(0,new ItemStack(spec.raw(),spec.inputs()+2));inventory.setItem(1,new ItemStack(Items.COAL,2));if(spec.extra()!=Items.AIR)inventory.setItem(2,new ItemStack(spec.extra()));
            if(mode==Mode.GATES){gates();return;}
            buy(0,spec.inputs());buy(1,1);if(spec.extra()!=Items.AIR)buy(2,1);
            h.assertTrue(count(inventory,spec.raw())==2&&count(inventory,Items.COAL)==1,"Standing intake caps leave the actual extra raw and fuel in their original player owner");
            if(mode==Mode.CAPACITY)for(int i=9;i<=34;i++){h.assertTrue(inventory.getItem(i).isEmpty(),"Declared capacity blocker slots begin empty");inventory.setItem(i,new ItemStack(Items.COBBLESTONE,64));}
            if(mode==Mode.REPAIR_AUTHORITY){
                // One explicit component admission uses the original request,
                // without changing the recorded cycle or a scheduler clock.
                var request=Class.forName("com.huntersandgates.citylife.CityRepairProcurement").getDeclaredMethod("request",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);request.setAccessible(true);
                h.assertTrue((boolean)request.invoke(null,level,state,repair)&&worker.id().equals(repair.repairWorker()),"Actual paid input and fuel admit the original repair procurement assignment");
            }
            body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"The assigned original engineer has one actual native body");body.setUUID(worker.id());body.setPersistenceRequired();previous=Vec3.atBottomCenterOf(source.entrance());body.setPos(previous);
            h.assertTrue(level.addFreshEntity(body),"Only initial fixture setup chooses the body entrance pose");initialized=true;
        }
        private void step()throws ReflectiveOperationException{
            if(closed)return;observeEconomy("ordinary_tick",false);if(!initialized){initialize();return;}
            h.assertTrue(level.getEntity(worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity(),"Ordinary native AI, gravity and the same physical body remain active");
            double movement=body.position().distanceTo(previous);previous=body.position();walked+=movement;largestStep=Math.max(largestStep,movement);h.assertTrue(movement<=1.5,"Every post-spawn movement is a bounded native physics step");
            if(!joined){if(!body.onGround())return;started=level.getGameTime();joined=true;if(mode==Mode.OUTPUT_CALLBACK||mode==Mode.MACHINE_REPLACEMENT||mode==Mode.REPAIR_AUTHORITY)installCallback();
                state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);capture("joined");return;}
            assertAccounts();observeCooking();h.assertTrue(!(boolean)read(state,"reconstructionCommit"),"Ordinary furnace work releases the shared guard");
            if(callbackFired){verifyCallback();return;}
            h.assertTrue(state.municipalOreMask(source.id())==0&&ItemStack.matches(stock.getItem(0),new ItemStack(Items.IRON_PICKAXE)),"Supplied building inputs never create or extract a new raw source or wear the original tool");
            if(!loaded&&!furnace.getItem(0).isEmpty()){
                loaded=true;furnace.transferSnapshot=false;furnace.outputReserved=false;h.assertTrue(furnace.getItem(0).is(spec.raw())&&furnace.getItem(0).getCount()==spec.inputs()&&count(stock,spec.raw())==0,"The exact paid current batch moves into the one actual native furnace");
                seller.player.getInventory().selected=0;h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"Input already in the native furnace prevents paying for another copy of this batch");
                seller.player.getInventory().selected=1;h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"Stored or burning native fuel prevents an unnecessary second coal purchase");
                if(mode==Mode.CAPACITY){for(int i=1;i<stock.getContainerSize();i++){h.assertTrue(stock.getItem(i).isEmpty(),"Actual loading frees these native capacity slots");stock.setItem(i,seller.player.getInventory().removeItem(i+8,64));}stock.setChanged();blocked=true;}
                capture("native_loaded");
            }
            if(mode==Mode.CAPACITY&&blocked&&!freed&&smelts==1){
                if(blockedAt<0)blockedAt=level.getGameTime();
                h.assertTrue(furnace.getItem(2).is(spec.intermediate())&&furnace.getItem(2).getCount()==1&&count(stock,spec.intermediate())==0&&cargo()==0&&task()==null&&!work(),"A full native barrel leaves the actually cooked output in the furnace without overwrite, pickup or refund");
                if(level.getGameTime()-blockedAt>=40){seller.player.getInventory().setItem(9,stock.removeItem(1,64));stock.setChanged();freed=true;capture("actual_capacity_returned");}
            }
            if((level.getGameTime()-started)%20==0)capture("ordinary");if(cargo()==0)return;
            capture("pickup_candidate");
            h.assertTrue(project!=null&&read(project,"cargoItem").equals(spec.id())&&cargo()+count(stock,spec.product())==spec.outputs()
                    &&count(stock,spec.raw())==0&&furnace.getItem(0).isEmpty()&&furnace.getItem(2).isEmpty()&&smelts==spec.inputs()&&cookTicks>=200L*spec.inputs()
                    &&(spec.product()==spec.intermediate()||count(stock,spec.intermediate())==0)&&loaded&&lit&&walked>5
                    &&(boolean)present.invoke(null,level,body,source,MunicipalRepairSupply.locker(source))&&(mode!=Mode.CAPACITY||freed),
                    "Actual native fuel and complete cooking produce the full original batch before a separate attended pickup");
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(state)).development();h.assertTrue(saved!=null&&saved.cursor()==prefix&&saved.escrow()==escrow&&(int)read(saved,"cargoCount")==cargo(),"Existing owner serialization preserves the actual collected batch and unchanged construction commitment");
            capture("pickup");passed=true;close();h.succeed();
        }
        private void buy(int slot,int amount)throws ReflectiveOperationException{
            seller.player.getInventory().selected=slot;var held=seller.player.getMainHandItem();int before=held.getCount();var quote=MunicipalSupplyIntake.quote(seller.player,source.id());
            h.assertTrue(quote.available()&&quote.count()==amount&&quote.item().equals(key(held.getItem()))&&quote.total()>0,"Only exact current missing material receives a bounded funded quote");
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()+1).ok()&&held.getCount()==before,"A changed quote cannot settle different consideration");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()).ok()&&held.getCount()==before-amount,"Original intake moves actual paid player inputs into the existing source inventory");paid+=quote.total();assertAccounts();capture("paid_"+quote.item());
        }
        private void assertAccounts()throws ReflectiveOperationException{
            var observed=businessAccounts();
            long expectedTreasury=treasury-paid+restockTransfers;
            long transferred=restockTransfer(accountedBusinesses,observed,CityLifeService.cycle(level.getServer()),
                    expectedTreasury,state.publicBalance(source.countryId())-expectedTreasury);
            h.assertTrue(transferred>=0,"A treasury increase requires the original public business's advanced native restock checkpoint, exact ordered stock batch and cash debit: "+accounts());
            restockTransfers=Math.addExact(restockTransfers,transferred);accountedBusinesses=observed;
            h.assertTrue(state.totalGold()==money-paid&&state.publicBalance(source.countryId())==treasury-paid+restockTransfers&&state.externalOutflow()==outflow+paid&&PlayerGuildFunds.balance(seller.player)==wallet+paid
                    &&worker.gold()==gold&&company.totalWages()==wages&&providerValue()==companyValue,"Only original intake and independently witnessed native restock transfer accounts; processing grants no wages, supplier value or currency: "+accounts());
            if(project!=null)h.assertTrue(state.development()==project&&project.cursor()==prefix&&project.escrow()==escrow&&project.repairIndex()==-1,"Processing and pickup earn no original construction step or escrow payment");
            if(repair!=null)h.assertTrue(!repair.complete()&&repair.cursor()==0&&repair.repairCargo()==null,"The interrupted repair has no fabricated collection, paid progress or completion");
        }
        private Map<String,BusinessAccount> businessAccounts()throws ReflectiveOperationException{
            var accounts=new LinkedHashMap<String,BusinessAccount>();
            for(var business:state.businesses().stream().sorted(Comparator.comparing(CityLifeState.Business::facility)).toList()){
                var property=state.property(business.facility());
                accounts.put(business.facility(),new BusinessAccount(business,property,property==null?null:property.owner(),
                        (long)read(business,"lastRestockCycle"),business.cash(),business.totalWages(),business.totalSales(),business.stock()));
            }
            return Collections.unmodifiableMap(accounts);
        }
        /** Read-only accounting across native day boundaries. Reconstruct the
         * complete native batch in enum order against each original cash budget. */
        private static long restockTransfer(Map<String,BusinessAccount> before,Map<String,BusinessAccount> after,
                                             long cycle,long treasuryBefore,long treasuryGain){
            if(before.isEmpty()||!before.keySet().equals(after.keySet())||cycle<0||treasuryGain<0
                    ||treasuryBefore<0||treasuryBefore>CityLifeState.MAX_MONEY)return -1;
            long total=0;
            for(var entry:before.entrySet()){
                var old=entry.getValue();var now=after.get(entry.getKey());var property=old.property();
                if(property==null||old.business()!=now.business()||property!=now.property()
                        ||property.country()!=old.business().country()||!entry.getKey().equals(old.business().facility())
                        ||!CityLifeState.Owner.publicOwner(property.country()).equals(old.owner())||!old.owner().equals(now.owner())
                        ||old.wages()!=now.wages()||old.sales()!=now.sales()||old.cycle()<-1
                        ||now.cycle()<old.cycle()||now.cycle()>cycle||old.cash()<0||old.cash()>CityLifeState.MAX_MONEY)return -1;
                boolean advanced=now.cycle()>old.cycle();
                if(advanced&&!Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(property.kind()))return -1;
                long remaining=old.cash();var expectedStock=new EnumMap<CityLifeState.Good,Integer>(CityLifeState.Good.class);
                expectedStock.putAll(old.stock());
                for(var good:CityLifeState.Good.values()){
                    int previous=old.stock().getOrDefault(good,0),current=now.stock().getOrDefault(good,0);
                    if(!good.admitted(property.kind())&&(old.stock().containsKey(good)||now.stock().containsKey(good))
                            ||previous<0||previous>32||current<0||current>32)return -1;
                    if(advanced&&good.admitted(property.kind())){
                        int units=(int)Math.min(8,Math.min(32-previous,remaining/good.supplierPrice()));
                        if(units>0){remaining-=units*good.supplierPrice();expectedStock.put(good,previous+units);}
                    }
                }
                if(!expectedStock.equals(now.stock())||now.cash()!=remaining)return -1;
                total=Math.addExact(total,old.cash()-remaining);
            }
            // The fixture's complete batches must fit the public account. This
            // also makes treasury admission independent of business-cursor order.
            return total<=CityLifeState.MAX_MONEY-treasuryBefore&&total==treasuryGain?total:-1;
        }
        private void restockAccountingControls(){
            // Declared observation records exercise the accounting guard only;
            // no native clock, business, treasury or stock is changed.
            var original=accountedBusinesses.get(source.id());var beforeStock=new EnumMap<CityLifeState.Good,Integer>(CityLifeState.Good.class);
            beforeStock.put(CityLifeState.Good.IRON_INGOT,0);beforeStock.put(CityLifeState.Good.STICK,0);
            var before=original.observation(1,1_000,beforeStock);var afterStock=new EnumMap<>(beforeStock);
            afterStock.put(CityLifeState.Good.IRON_INGOT,8);afterStock.put(CityLifeState.Good.STICK,8);
            long cost=8*(CityLifeState.Good.IRON_INGOT.supplierPrice()+CityLifeState.Good.STICK.supplierPrice());
            var start=Map.of(source.id(),before);var paid=before.observation(2,1_000-cost,afterStock);
            h.assertTrue(restockTransfer(start,Map.of(source.id(),paid),2,1_000,cost)==cost,"A funded native workshop restocks both eight iron and eight sticks at their exact total price");
            h.assertTrue(restockTransfer(start,start,1,1_000,1)<0,"An unexplained treasury gain cannot be classified as restock");
            h.assertTrue(restockTransfer(start,Map.of(source.id(),before.observation(2,1_000,afterStock)),2,1_000,cost)<0,"Free stock cannot authorize a treasury transfer");
            h.assertTrue(restockTransfer(start,Map.of(source.id(),before.observation(1,1_000-cost,afterStock)),2,1_000,cost)<0,"A stale native checkpoint cannot authorize another stock transfer");
            var partial=new EnumMap<>(afterStock);partial.put(CityLifeState.Good.STICK,0);long partialCost=8*CityLifeState.Good.IRON_INGOT.supplierPrice();
            h.assertTrue(restockTransfer(start,Map.of(source.id(),before.observation(2,1_000-partialCost,partial)),2,1_000,partialCost)<0,"Balanced iron-only stock cannot omit the sticks the same native cash budget must buy");
            var unsupported=new EnumMap<>(afterStock);unsupported.put(CityLifeState.Good.BREAD,1);long unsupportedCost=cost+CityLifeState.Good.BREAD.supplierPrice();
            h.assertTrue(restockTransfer(start,Map.of(source.id(),before.observation(2,1_000-unsupportedCost,unsupported)),2,1_000,unsupportedCost)<0,"Balanced cash and treasury cannot authorize a good outside this native business kind");
            long limitedCash=2*CityLifeState.Good.IRON_INGOT.supplierPrice()+CityLifeState.Good.STICK.supplierPrice();
            var limited=before.observation(1,limitedCash,beforeStock);var limitedStart=Map.of(source.id(),limited);var ordered=new EnumMap<>(beforeStock);
            ordered.put(CityLifeState.Good.IRON_INGOT,2);ordered.put(CityLifeState.Good.STICK,1);
            h.assertTrue(restockTransfer(limitedStart,Map.of(source.id(),limited.observation(2,0,ordered)),2,1_000,limitedCash)==limitedCash,"The native enum order spends the limited budget on iron before sticks");
            var reversed=new EnumMap<>(beforeStock);reversed.put(CityLifeState.Good.STICK,8);long reversedCost=8*CityLifeState.Good.STICK.supplierPrice();
            h.assertTrue(restockTransfer(limitedStart,Map.of(source.id(),limited.observation(2,limitedCash-reversedCost,reversed)),2,1_000,reversedCost)<0,"A balanced alternative purchase order is not the native restock transition");
            h.assertTrue(restockTransfer(start,Map.of(source.id(),paid),2,CityLifeState.MAX_MONEY,cost)<0,"A full public account cannot receive a claimed restock batch");
            restockControlChecks=7;
        }
        private void observeCooking()throws ReflectiveOperationException{
            var tag=furnace.saveWithFullMetadata(level.registryAccess());int cook=tag.getInt("CookTime"),total=tag.getInt("CookTimeTotal");if(tag.getInt("BurnTime")>0)lit=true;
            int finished=count(stock,spec.intermediate())+count(furnace,spec.intermediate())+unavailableReserved+(foreign==null?0:foreign.getItem().getCount());
            if(spec.product()==spec.intermediate())finished+=cargo();else finished+=(count(stock,spec.product())+cargo())*spec.inputs()/spec.outputs();
            int change=finished-oldFinished;if(change>0){h.assertTrue(change==1&&total==200,"Each complete native recipe produces exactly one output after its unchanged cooking time");smelts++;cookTicks+=200-oldCook+cook;}else if(cook>oldCook)cookTicks+=cook-oldCook;
            h.assertTrue(change>=0&&cook>=0&&cook<200&&cookTicks<=Math.max(0,level.getGameTime()-started),"Observed smelting never exceeds actual elapsed native ticks");oldCook=cook;oldFinished=finished;
        }
        private void installCallback(){
            var manager=level.getServer().getRecipeManager();originalRecipes=List.copyOf(manager.getRecipes());var id=ResourceLocation.parse(key(spec.intermediate()));
            var nativeRecipe=(SmeltingRecipe)manager.byKey(id).orElseThrow().value();var replacement=new SmeltingRecipe(nativeRecipe.getGroup(),nativeRecipe.category(),nativeRecipe.getIngredients().getFirst(),nativeRecipe.getResultItem(level.registryAccess()).copy(),nativeRecipe.getExperience(),nativeRecipe.getCookingTime()){
                @Override public boolean matches(SingleRecipeInput input,Level queried){callback();return nativeRecipe.matches(input,queried);}
                @Override public NonNullList<ItemStack> getRemainingItems(SingleRecipeInput input){return nativeRecipe.getRemainingItems(input);}
            };
            manager.replaceRecipes(originalRecipes.stream().<RecipeHolder<?>>map(r->r.id().equals(id)?new RecipeHolder<>(id,replacement):r).toList());
        }
        private void callback(){
            if(callbackFired)return;
            if(mode==Mode.MACHINE_REPLACEMENT){
                if(!inside("furnaceWorkGuarded")||inside("machineTransfer")||!furnace.getItem(2).is(spec.intermediate()))return;
            }else if(!inside("machineTransfer")||!furnace.transferSnapshot
                    ||mode==Mode.OUTPUT_CALLBACK&&!furnace.getItem(2).is(spec.intermediate())
                    ||mode==Mode.REPAIR_AUTHORITY&&!furnace.outputReserved)return;
            callbackFired=true;callbackTick=level.getGameTime();
            try{
                h.assertTrue((boolean)read(state,"reconstructionCommit"),"Native recipe callbacks retain the original reconstruction owner");nestedDenied=!work();h.assertTrue(nestedDenied,"A native smelting callback cannot reenter the assigned transfer");
                if(mode==Mode.OUTPUT_CALLBACK||mode==Mode.MACHINE_REPLACEMENT){
                    var moved=furnace.removeItem(2,1);furnace.setChanged();h.assertTrue(moved.is(spec.intermediate())&&moved.getCount()==1,"The callback moves the actual natively cooked result at the declared authorization boundary");foreign=new ItemEntity(level,body.getX(),body.getY()+1,body.getZ(),moved);foreign.setPickUpDelay(32_767);h.assertTrue(level.addFreshEntity(foreign),"Actual cooked output enters one separate native owner");
                    if(mode==Mode.MACHINE_REPLACEMENT){var tool=stock.removeItem(0,1);h.assertTrue(ItemStack.matches(tool,new ItemStack(Items.IRON_PICKAXE)),"The replacement is the actual original tool, not a new fixture item");furnace.setItem(2,tool);stock.setChanged();furnace.setChanged();}
                }
                else{
                    @SuppressWarnings("unchecked") var employees=(Set<UUID>)read(company,"employees");h.assertTrue(employees.remove(worker.id()),"The callback removes actual current employer membership before publication");
                    h.assertTrue(furnace.getItem(2).isEmpty()&&stock.getItem(1).isEmpty(),"The cooked output is reserved while its original destination is still empty");var moved=stock.removeItem(0,1);h.assertTrue(ItemStack.matches(moved,new ItemStack(Items.IRON_PICKAXE)),"The callback moves the original actual issued tool");stock.setItem(1,moved);stock.setChanged();unavailableReserved=1;
                }
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        }
        private void verifyCallback()throws ReflectiveOperationException{
            h.assertTrue(nestedDenied&&smelts==1&&cookTicks>=200&&lit&&count(stock,spec.intermediate())==0&&count(furnace,spec.intermediate())==0&&cargo()==0&&state.municipalOreMask(source.id())==0,"After real native cooking, the interrupted transfer publishes no result, cargo, mining or payment");
            if(mode==Mode.OUTPUT_CALLBACK||mode==Mode.MACHINE_REPLACEMENT){
                h.assertTrue(foreign!=null&&level.getEntity(foreign.getUUID())==foreign&&ItemStack.matches(foreign.getItem(),new ItemStack(spec.intermediate()))&&unavailableReserved==0,"The cooked result survives exactly once in its actual foreign owner");
                h.assertTrue(mode==Mode.OUTPUT_CALLBACK?furnace.getItem(2).isEmpty()&&ItemStack.matches(stock.getItem(0),new ItemStack(Items.IRON_PICKAXE))
                        :ItemStack.matches(furnace.getItem(2),new ItemStack(Items.IRON_PICKAXE))&&count(stock,Items.IRON_PICKAXE)==0,"Authorization cannot adopt a newly foreign native machine stack into municipal collection");
            }
            else h.assertTrue(stock.getItem(0).isEmpty()&&ItemStack.matches(stock.getItem(1),new ItemStack(Items.IRON_PICKAXE))&&count(stock,Items.IRON_PICKAXE)==1&&unavailableReserved==1,"Changed employment and foreign destination deny publication and unsafe refund; one reserved quartz stays explicitly unavailable");
            capture("callback_retained");passed=true;close();h.succeed();
        }
        private void gates()throws ReflectiveOperationException{
            restockAccountingControls();
            var manager=level.getServer().getRecipeManager();var recipes=List.copyOf(manager.getRecipes());var id=ResourceLocation.parse(key(spec.intermediate()));var nativeRecipe=(SmeltingRecipe)manager.byKey(id).orElseThrow().value();
            var named=new ItemStack(spec.intermediate());named.set(DataComponents.CUSTOM_NAME,Component.literal("Declared incompatible cooked output"));
            var replacements=List.of(new SmeltingRecipe("",nativeRecipe.category(),Ingredient.of(spec.raw()),new ItemStack(spec.intermediate(),2),0,200),
                    new SmeltingRecipe("",nativeRecipe.category(),Ingredient.of(spec.raw()),named,0,200),new SmeltingRecipe("",nativeRecipe.category(),Ingredient.of(spec.raw()),new ItemStack(spec.intermediate()),0,1),
                    new SmeltingRecipe("",nativeRecipe.category(),Ingredient.of(spec.raw()),new ItemStack(spec.intermediate()),0,200){@Override public NonNullList<ItemStack> getRemainingItems(SingleRecipeInput input){return NonNullList.of(ItemStack.EMPTY,new ItemStack(Items.BUCKET));}});
            try{
                for(int n=-1;n<replacements.size();n++){
                    var selected=n<0?null:replacements.get(n);manager.replaceRecipes(recipes.stream().filter(r->selected!=null||!r.id().equals(id)).<RecipeHolder<?>>map(r->r.id().equals(id)?new RecipeHolder<>(id,selected):r).toList());
                    seller.player.getInventory().selected=0;h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,source.id()).available()&&task()==null&&!work(),"Absent, incompatible, shortened or remainder-bearing native smelting recipes authorize no input purchase or work");
                }
                manager.replaceRecipes(recipes.stream().filter(r->!r.id().equals(ResourceLocation.parse(spec.id()))).toList());h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,source.id()).available()&&task()==null,"An absent final bench recipe cannot authorize upstream sand purchases");
            }finally{manager.replaceRecipes(recipes);}
            var offered=seller.player.getInventory().getItem(0);offered.set(DataComponents.CUSTOM_NAME,Component.literal("Actual named input"));h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"Component-bearing raw input is neither purchased nor stripped");offered.remove(DataComponents.CUSTOM_NAME);
            buy(0,spec.inputs());h.assertTrue(task()==null&&!work()&&furnace.isEmpty(),"Actual raw material without supplied native fuel cannot start new building smelting or invent coal");
            buy(1,1);buy(2,1);h.assertTrue(task()!=null,"Current actual raw and fuel admit one native furnace task");
            long savedEscrow=project.escrow();field(project,"escrow",savedEscrow-1);h.assertTrue(task()==null&&!work(),"A broken original funding commitment denies raw work");field(project,"escrow",savedEscrow);
            int health=(int)read(worker,"health");field(worker,"health",15);h.assertTrue(task()==null&&!work(),"An ineligible assigned worker cannot process the current batch");field(worker,"health",health);
            field(project,"cargoReturn",true);h.assertTrue(task()==null&&!work(),"Original returning cargo takes precedence over smelting");field(project,"cargoReturn",false);
            var input=stock.getItem(firstSlot(stock,spec.raw()));input.set(DataComponents.CUSTOM_NAME,Component.literal("Actual named stored input"));h.assertTrue(task()==null,"Stored component-bearing raw inputs cannot be silently consumed");input.remove(DataComponents.CUSTOM_NAME);
            var fuel=stock.removeItem(firstSlot(stock,Items.COAL),1);fuel.set(DataComponents.CUSTOM_NAME,Component.literal("Actual named furnace fuel"));furnace.setItem(1,fuel);h.assertTrue(task()==null,"A foreign component-bearing fuel owner blocks municipal machine use");fuel=furnace.removeItem(1,1);fuel.remove(DataComponents.CUSTOM_NAME);stock.setItem(firstEmpty(stock),fuel);
            h.assertTrue(task()!=null&&!work()&&furnace.isEmpty(),"Selection still requires an actual attended body before any native transfer");field(state,"reconstructionCommit",true);
            try{h.assertTrue(!work()&&(boolean)read(state,"reconstructionCommit"),"Nested work preserves the existing shared guard");}finally{field(state,"reconstructionCommit",false);}
            assertAccounts();h.assertTrue(count(stock,spec.raw())==spec.inputs()&&count(stock,Items.COAL)==1&&count(stock,spec.extra())==1&&state.municipalOreMask(source.id())==0,"All denials preserve actual paid stock and finite source receipts");capture("denials");passed=true;close();h.succeed();
        }
        private Object task()throws ReflectiveOperationException{return select.invoke(null,level,state,project,source,worker,spec.id());}
        private boolean work()throws ReflectiveOperationException{
            if(repair==null)return (boolean)operate.invoke(null,level,state,project,source,worker,spec.id());
            var owner=Class.forName("com.huntersandgates.citylife.CityRepairProcurement");var destination=owner.getDeclaredMethod("destination",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);destination.setAccessible(true);var d=destination.invoke(null,level,state,repair);
            return (boolean)raw("work",ServerLevel.class,CityLifeState.class,Class.forName(owner.getName()+"$Destination"),InfrastructurePlan.Facility.class,CityLifeState.Civilian.class).invoke(null,level,state,d,source,worker);
        }
        private int cargo()throws ReflectiveOperationException{return project==null?0:(int)read(project,"cargoCount");}
        private long providerValue(){return company.cash()+company.totalWages()+company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        private Map<String,Object> accounts(){
            if(company==null||seller==null||worker==null||source==null)return Map.of();
            var values=new LinkedHashMap<String,Object>();
            values.put("expected_then_actual_total_gold",List.of(money-paid,state.totalGold()));
            values.put("expected_then_actual_treasury",List.of(treasury-paid+restockTransfers,state.publicBalance(source.countryId())));
            values.put("witnessed_native_restock_transfers",restockTransfers);
            values.put("expected_then_actual_external_outflow",List.of(outflow+paid,state.externalOutflow()));
            values.put("expected_then_actual_player_wallet",List.of(wallet+paid,PlayerGuildFunds.balance(seller.player)));
            values.put("expected_then_actual_worker_gold",List.of(gold,worker.gold()));
            values.put("expected_then_actual_wages",List.of(wages,company.totalWages()));
            values.put("expected_then_actual_provider_value",List.of(companyValue,providerValue()));
            return values;
        }
        private void observeEconomy(String event,boolean force)throws ReflectiveOperationException{
            var values=new LinkedHashMap<String,Object>();values.put("cycle",CityLifeService.cycle(level.getServer()));values.put("total_gold",state.totalGold());values.put("treasury",state.publicBalance(source.countryId()));values.put("external_outflow",state.externalOutflow());
            var businesses=new ArrayList<Map<String,Object>>();
            for(var observed:businessAccounts().values()){
                var row=new LinkedHashMap<String,Object>();row.put("facility",observed.business().facility());var property=observed.property();row.put("kind",property==null?"absent":property.kind());
                row.put("last_restock_cycle",observed.cycle());row.put("cash",observed.cash());row.put("wages",observed.wages());row.put("sales",observed.sales());
                var stock=new TreeMap<String,Object>();observed.stock().forEach((good,count)->stock.put(good.name(),Map.of("count",count,"supplier_price",good.supplierPrice())));row.put("stock",stock);businesses.add(row);
            }
            values.put("businesses",businesses);
            if(force||!values.equals(previousEconomy)){var row=new LinkedHashMap<String,Object>();row.put("event",event);row.put("tick",level.getGameTime());row.put("observed",values);if(economyTrace.size()==256)economyTrace.removeFirst();economyTrace.add(row);previousEconomy=values;}
        }
        private void capture(String event)throws ReflectiveOperationException{
            var row=new LinkedHashMap<String,Object>();row.put("event",event);row.put("tick",level.getGameTime());row.put("body",body==null?List.of():List.of(body.getX(),body.getY(),body.getZ()));row.put("stock",describe(stock));row.put("machine",describe(furnace));row.put("cargo",cargo());row.put("cargo_item",project==null?"":read(project,"cargoItem"));
            row.put("walked",walked);row.put("capacity_released",freed);row.put("native_loaded",loaded);row.put("native_fuel_observed",lit);
            row.put("locker_attended",body!=null&&(boolean)present.invoke(null,level,body,source,MunicipalRepairSupply.locker(source)));row.put("cook_ticks",cookTicks);row.put("smelts",smelts);row.put("paid",paid);row.put("accounts",accounts());trace.add(row);
        }
        private String diagnostics(){return NativeFixtureReadiness.describe(level,chunks,source==null?72:source.groundY()+1,setupStarted)+"/mode="+mode+"/material="+spec.id()+"/body="+(body==null?"absent":body.position())+"/stock="+describe(stock)+"/furnace="+describe(furnace)+"/smelts="+smelts+"/cookTicks="+cookTicks+"/walked="+walked+"/callback="+callbackFired;}
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException receiptFailure=null;
            try{var receipt=new LinkedHashMap<String,Object>();receipt.put("passed",passed);receipt.put("mode",mode.name());receipt.put("material",spec.id());receipt.put("paid_prefix",prefix);receipt.put("diagnostic",diagnostics());
                receipt.put("scope","Explicit finite paid player inputs; original furnace native elapsed cooking and joined worker; declared current prefix or initial repair procurement component admission only. No natural source or full manufactured shop claim.");
                receipt.put("paid",paid);receipt.put("started",started);receipt.put("native_cooking_ticks",cookTicks);receipt.put("native_smelts",smelts);receipt.put("native_fuel_observed",lit);receipt.put("walked",walked);receipt.put("largest_step",largestStep);receipt.put("callback_tick",callbackTick);receipt.put("nested_denied",nestedDenied);receipt.put("unavailable_reserved_output",unavailableReserved);receipt.put("foreign_item",foreign==null?Map.of():Map.of("uuid",foreign.getUUID().toString(),"present",level.getEntity(foreign.getUUID())==foreign,"stack",foreign.getItem().toString()));receipt.put("accounts",accounts());receipt.put("trace",trace);receipt.put("economy_trace",economyTrace);receipt.put("restock_accounting_negative_controls",restockControlChecks);
                var folder=java.nio.file.Path.of("development-journey-evidence");Files.createDirectories(folder);Files.writeString(folder.resolve("building-smelting-"+BuiltInRegistries.ITEM.getKey(spec.intermediate()).getPath()+"-"+mode.name().toLowerCase(Locale.ROOT)+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(receipt));
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve native building-smelting receipt",failure);if(passed)receiptFailure=new IllegalStateException("A completed native component requires its original receipt",failure);}
            finally{if(originalRecipes!=null)level.getServer().getRecipeManager().replaceRecipes(originalRecipes);if(body!=null)body.discard();if(foreign!=null)foreign.discard();if(seller!=null)seller.close();for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);original.close();}
            if(receiptFailure!=null)throw receiptFailure;
        }
    }
    private static Method raw(String name,Class<?>... args)throws ReflectiveOperationException{var method=Class.forName(RAW).getDeclaredMethod(name,args);method.setAccessible(true);return method;}
    private static boolean inside(String method){return StackWalker.getInstance().walk(frames->frames.anyMatch(f->f.getClassName().equals(RAW)&&f.getMethodName().equals(method)));}
    private static String key(Item item){return BuiltInRegistries.ITEM.getKey(item).toString();}
    private static int count(Container inventory,Item item){int count=0;for(int i=0;i<inventory.getContainerSize();i++)if(inventory.getItem(i).is(item))count+=inventory.getItem(i).getCount();return count;}
    private static int firstSlot(Container inventory,Item item){for(int i=0;i<inventory.getContainerSize();i++)if(inventory.getItem(i).is(item))return i;return -1;}
    private static int firstEmpty(Container inventory){for(int i=0;i<inventory.getContainerSize();i++)if(inventory.getItem(i).isEmpty())return i;return -1;}
    private static int nonempty(Container inventory){int count=0;for(int i=0;i<inventory.getContainerSize();i++)if(!inventory.getItem(i).isEmpty())count++;return count;}
    private static List<String> describe(Container inventory){if(inventory==null)return List.of();var result=new ArrayList<String>();for(int i=0;i<inventory.getContainerSize();i++)if(!inventory.getItem(i).isEmpty())result.add(i+":"+inventory.getItem(i));return result;}
    private static Object read(Object value,String name)throws ReflectiveOperationException{var field=value.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(value);}
    private static void field(Object value,String name,Object replacement)throws ReflectiveOperationException{var field=value.getClass().getDeclaredField(name);field.setAccessible(true);field.set(value,replacement);}
}
