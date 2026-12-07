package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import java.util.function.BiConsumer;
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
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Direct-recipe endpoint components. Finite ingredients are explicit player
 * fixture inputs and enter stock through the original funded public intake.
 * A declared paid prefix and separately positioned NoAI body prove native
 * bench/pickup custody, not ingredient sourcing, autonomous travel or a full
 * manufactured shop. No work clock or furnace progress is advanced here. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMixedBuildingProductionGameTests {
    private static final String BATCH="huntersgates_mixed_building";
    private enum Mode { ORDINARY, PARTIAL, INTERRUPTED }
    private record Spec(Item output,Item first,int firstCount,Item second,int secondCount,int made){String id(){return key(output);}}
    private static final Spec BARREL=new Spec(Items.BARREL,Items.OAK_PLANKS,6,Items.OAK_SLAB,2,1);
    private static final Spec SMOKER=new Spec(Items.SMOKER,Items.OAK_LOG,4,Items.FURNACE,1,1);
    private static final Spec LECTERN=new Spec(Items.LECTERN,Items.OAK_SLAB,4,Items.BOOKSHELF,1,1);
    private static final Spec GLASS=new Spec(Items.LIGHT_BLUE_STAINED_GLASS,Items.GLASS,8,Items.LIGHT_BLUE_DYE,1,8);
    private static final Spec LANTERN=new Spec(Items.SEA_LANTERN,Items.PRISMARINE_SHARD,4,Items.PRISMARINE_CRYSTALS,5,1);
    private static final List<Spec> RECIPES=List.of(BARREL,SMOKER,LECTERN,GLASS,LANTERN);

    @GameTest(template="empty",batch=BATCH+"_barrel",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void originalBenchBuildsBarrelFromFinitePlainPlanksAndSlabs(GameTestHelper h)throws Exception{new Work(h,BARREL,Mode.ORDINARY).start();}
    @GameTest(template="empty",batch=BATCH+"_smoker",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void originalBenchBuildsSmokerFromFinitePlainLogsAndFurnace(GameTestHelper h)throws Exception{new Work(h,SMOKER,Mode.ORDINARY).start();}
    @GameTest(template="empty",batch=BATCH+"_lectern",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void originalBenchBuildsLecternFromFiniteSlabsAndBookshelf(GameTestHelper h)throws Exception{new Work(h,LECTERN,Mode.ORDINARY).start();}
    @GameTest(template="empty",batch=BATCH+"_glass",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void originalBenchColorsEightGlassBlocksFromActualGlassAndDye(GameTestHelper h)throws Exception{new Work(h,GLASS,Mode.ORDINARY).start();}
    @GameTest(template="empty",batch=BATCH+"_lantern",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void originalBenchBuildsSeaLanternFromActualPrismarineIngredients(GameTestHelper h)throws Exception{new Work(h,LANTERN,Mode.ORDINARY).start();}
    @GameTest(template="empty",batch=BATCH+"_partial",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void currentMixedRecipeBoundsPartialIngredientIntakeAndNativeValidation(GameTestHelper h)throws Exception{new Work(h,GLASS,Mode.PARTIAL).start();}
    @GameTest(template="empty",batch=BATCH+"_interrupted",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void mixedIngredientReservationCallbackRetainsForeignCustodyWithoutOutput(GameTestHelper h)throws Exception{new Work(h,GLASS,Mode.INTERRUPTED).start();}

    @GameTest(template="empty",batch=BATCH+"_preflight",timeoutTicks=300)
    public static void everyMixedRecipeRejectsMissingIngredientsCustomComponentsAndBlockedCapacity(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyCityLifeGameTests.Fixture(h,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT)){
            var source=InfrastructureServer.planFor(f.level).orElseThrow().repairSupplier().orElseThrow();
            var locker=MunicipalRepairSupply.locker(source);author(f.level,source,locker);author(f.level,source,bench(source));
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);var prepare=production("prepare",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);
            long money=f.state.totalGold();
            for(var s:RECIPES){
                // These are declared finite preflight inputs, never gameplay
                // source generation. Preflight itself must change no owner.
                stock.clearContent();stock.setItem(24,new ItemStack(s.first,s.firstCount));stock.setItem(26,new ItemStack(s.second,s.secondCount));stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
                var before=snapshot(stock);var batch=prepare.invoke(null,f.level,f.state,source,s.id());
                h.assertTrue(batch!=null,"Actual registered shaped recipe accepts the declared exact mixed grid: "+s.id());
                var reserved=batchSlots(batch,"reserved");var after=batchSlots(batch,"after");
                h.assertTrue(count(reserved,s.first)==0&&count(reserved,s.second)==0&&count(reserved,s.output)==0
                        &&count(after,s.output)==s.made&&count(after,s.first)==0&&count(after,s.second)==0
                        &&ItemStack.matches(after.get(4),before.get(4))&&same(stock,before),
                        "Every ingredient is reserved before the whole component-free native result, with untouched unrelated stock: "+s.id());
                stock.setItem(24,new ItemStack(s.first,s.firstCount+1));stock.setItem(26,s.secondCount==1?ItemStack.EMPTY:new ItemStack(s.second,s.secondCount-1));before=snapshot(stock);
                h.assertTrue(prepare.invoke(null,f.level,f.state,source,s.id())==null&&same(stock,before),
                        "Equal total item count cannot substitute the wrong ingredient for one missing part: "+s.id());
                stock.setItem(24,new ItemStack(s.first,s.firstCount));var named=new ItemStack(s.second,s.secondCount);
                named.set(DataComponents.CUSTOM_NAME,Component.literal("Retained mixed ingredient"));stock.setItem(26,named);before=snapshot(stock);
                h.assertTrue(prepare.invoke(null,f.level,f.state,source,s.id())==null&&same(stock,before),
                        "A component-bearing ingredient remains owned and cannot be stripped into a recipe input: "+s.id());
                for(int i=0;i<27;i++)stock.setItem(i,new ItemStack(Items.COBBLESTONE,64));
                stock.setItem(24,new ItemStack(s.first,s.firstCount+1));stock.setItem(26,new ItemStack(s.second,s.secondCount+1));before=snapshot(stock);
                h.assertTrue(prepare.invoke(null,f.level,f.state,source,s.id())==null&&same(stock,before),
                        "Both residual ingredient stacks preserve the genuine lack of output capacity: "+s.id());
                stock.setItem(24,new ItemStack(s.first,s.firstCount));before=snapshot(stock);batch=prepare.invoke(null,f.level,f.state,source,s.id());
                h.assertTrue(batch!=null&&count(batchSlots(batch,"after"),s.output)==s.made&&count(batchSlots(batch,"after"),s.second)==1&&same(stock,before),
                        "An actually freed ingredient slot can hold the complete native output while retaining surplus: "+s.id());
                h.assertTrue(f.state.totalGold()==money&&!(boolean)read(f.state,"reconstructionCommit"),"Read-only mixed preflight changes no account and releases its guard");
            }
        }h.succeed();
    }

    private static final class Work implements AutoCloseable {
        final GameTestHelper h;final Spec spec;final Mode mode;final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;final CityLifeState state;final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final List<Map<String,Object>> trace=new ArrayList<>();final long setupStarted=System.nanoTime();
        InfrastructurePlan plan;InfrastructurePlan.Facility source,target;List<DevelopmentBlueprint.Step> steps;
        CityLifeState.DevelopmentProject project;CityLifeState.Civilian worker;CityLifeState.Business company;
        ObservedBarrel stock;Villager body;TestHunters seller;ItemEntity foreign;
        Method physical,produce,requirement,present,safe;int prefix,unavailableReservedFirst;
        long money,treasury,outflow,wallet,escrow,cash,wages,gold,paid;
        boolean outputObserved,interrupted,nestedDenied,passed,closed;

        Work(GameTestHelper h,Spec spec,Mode mode)throws Exception{
            this.h=h;this.spec=spec;this.mode=mode;original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            try{
                state.density(0);var make=NativeSocietyCityDevelopmentGameTests.class.getDeclaredMethod("plan",int.class,int.class,String.class);make.setAccessible(true);
                int x=1_250_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),128)*256;
                int z=1_250_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),128)*256;
                plan=(InfrastructurePlan)make.invoke(null,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY);source=plan.repairSupplier().orElseThrow();target=plan.facility("f/0/0/shop/0").orElseThrow();
                buildOriginalGeometry();state.bind(plan.fingerprint());
                for(var f:plan.facilities())if(!f.municipalDevelopmentLot())h.assertTrue(InfrastructureServer.isReady(level,f.id())&&state.registerFacility(f.id(),f.kind().name(),0,0,f.address()),"Original native facilities retain their existing property and business owners");
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int bought=0;for(var person:state.civilians())if(bought<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))bought++;
                h.assertTrue(bought==16,"Actual funded resident purchases supply original development demand");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                h.assertTrue(state.employ(worker.id(),source.id()),"One existing resident holds the original workshop employment");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));project=state.development();company=state.business(source.id());
                h.assertTrue(project!=null&&worker.id().equals(project.worker()),"Original utility, funding and worker owners admit the current project");
                steps=DevelopmentBlueprint.steps(target);while(prefix<steps.size()&&steps.get(prefix).item()!=spec.output)prefix++;
                h.assertTrue(steps.size()==393&&prefix<steps.size(),"The exact original shop blueprint contains this direct product");long conserved=state.totalGold();
                for(int i=0;i<prefix;i++)h.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared paid prefix uses the original native writer");
                field(project,"cursor",prefix);field(project,"escrow",project.escrow()-prefix);field(company,"cash",company.cash()+prefix);
                h.assertTrue(state.totalGold()==conserved&&InfrastructureGeneration.developmentClear(level,target,steps,prefix),"Declared prefix transfers existing escrow without creating funds");
                var locker=MunicipalRepairSupply.locker(source);var generated=(BarrelBlockEntity)level.getBlockEntity(locker);
                h.assertTrue(generated!=null&&generated.getItem(0).is(Items.IRON_PICKAXE)&&nonempty(generated)==1,"Original generation supplies its one issued tool and no production inputs");
                stock=new ObservedBarrel(locker,level.getBlockState(locker));stock.loadWithComponents(generated.saveWithFullMetadata(level.registryAccess()),level.registryAccess());level.setBlockEntity(stock);
                h.assertTrue(level.getBlockEntity(locker)==stock&&ItemStack.matches(stock.getItem(0),new ItemStack(Items.IRON_PICKAXE)),"The callback fixture retains the exact original native barrel cell and issued tool");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                produce=production("produceDevelopment",ServerLevel.class,CityLifeState.class,CityLifeState.DevelopmentProject.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class,String.class);
                requirement=production("developmentInputDemand",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);
                present=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);present.setAccessible(true);
                safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
                seller=TestHunters.unawakened(h);seller.player.setPos(Vec3.atBottomCenterOf(source.terminal().north(2)));level.addNewPlayer(seller.player);original.registerPlayer(seller.player);
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void buildOriginalGeometry(){
            for(var f:plan.facilities()){
                var b=f.footprint();for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)chunks.add(ChunkPos.asLong(x,z));
            }
            var b=source.footprint();for(int x=Math.floorDiv(b.minX(),16)-1;x<=Math.floorDiv(b.maxX(),16)+1;x++)for(int z=Math.floorDiv(b.minZ(),16)-1;z<=Math.floorDiv(b.maxZ(),16)+1;z++)chunks.add(ChunkPos.asLong(x,z));
            var saved=InfrastructureSavedData.create(plan);
            for(long key:chunks){
                var pos=new ChunkPos(key);if(!level.getForcedChunks().contains(key)){level.setChunkForced(pos.x,pos.z,true);forced.add(key);}
                var chunk=RoadFurnitureGameTests.chunk(level,pos);InfrastructureGeneration.build(chunk,plan);
                for(var f:plan.atChunk(pos.x,pos.z)){
                    var box=f.footprint();for(int x=Math.max(box.minX(),pos.getMinBlockX());x<=Math.min(box.maxX(),pos.getMaxBlockX());x++)
                        for(int z=Math.max(box.minZ(),pos.getMinBlockZ());z<=Math.min(box.maxZ(),pos.getMaxBlockZ());z++)for(int y=70;y<=f.maximumY();y++){
                            var at=new BlockPos(x,y,z);level.setBlock(at,chunk.getBlockState(at),2);var authored=chunk.getBlockEntity(at);var live=level.getBlockEntity(at);
                            if(authored!=null&&live!=null)live.loadWithComponents(authored.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
                        }
                }
                if(plan.reservesChunk(pos.x,pos.z))saved.markComplete(pos.x,pos.z);
            }
            original.active.put(level,saved);
        }
        void start(){
            NativeFixtureReadiness.run(h,"mixed_production_"+spec.output+"_"+mode,
                    ()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)&&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())&&original.data.isWorldAgeInitialized(),
                    200,()->{if(closed)return;try{run();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void run()throws ReflectiveOperationException{
            body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"The original engineer has an actual native component body");
            body.setUUID(worker.id());body.setPersistenceRequired();body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            position(bench(source),MunicipalRepairSupply.locker(source));h.assertTrue(level.addFreshEntity(body)&&level.getEntity(worker.id())==body,"Declared initial supported bench attendance uses the original worker identity");
            money=state.totalGold();treasury=state.publicBalance(source.countryId());outflow=state.externalOutflow();wallet=PlayerGuildFunds.balance(seller.player);
            escrow=project.escrow();cash=company.cash();wages=company.totalWages();gold=worker.gold();
            var inventory=seller.player.getInventory();h.assertTrue(inventory.getItem(0).isEmpty()&&inventory.getItem(1).isEmpty()&&inventory.getItem(2).isEmpty(),"Declared finite input slots start empty");
            inventory.setItem(0,new ItemStack(spec.first,mode==Mode.PARTIAL?10:spec.firstCount));inventory.setItem(1,new ItemStack(spec.second,mode==Mode.PARTIAL?2:spec.secondCount));
            if(mode==Mode.PARTIAL){var later=inventory.removeItem(0,7);inventory.setItem(2,later);buy(0,3);buy(2,5);
                h.assertTrue(inventory.getItem(2).getCount()==2&&!MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"Actual partial stock reduces the second glass purchase to five and denies buying its two remaining offered items");}
            else buy(0,spec.firstCount);
            invokePhysical();h.assertTrue(count(stock,spec.first)==spec.firstCount&&count(stock,spec.output)==0&&cargo()==0,
                    "One complete ingredient alone cannot publish any mixed output or acquire cargo");
            buy(1,spec.secondCount);h.assertTrue(count(stock,spec.first)==spec.firstCount&&count(stock,spec.second)==spec.secondCount,"Both finite ingredients have entered original stock through real funded intake");
            if(mode==Mode.PARTIAL)nativeRecipeDenials();
            // Repositioning here is an explicitly declared endpoint component,
            // not a walk or an extra periodic scheduler driver.
            position(bench(source),MunicipalRepairSupply.locker(source));
            stock.beforeWrite=(slot,value)->{
                if(!value.is(spec.output))return;
                try{
                    h.assertTrue(count(stock,spec.first)==0&&count(stock,spec.second)==0&&(boolean)read(state,"reconstructionCommit"),"Both distinct ingredients leave native stock before any result becomes visible");
                    nestedDenied=!produce();h.assertTrue(nestedDenied,"A native result callback cannot recursively process the same batch");outputObserved=true;
                }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
            };
            if(mode==Mode.INTERRUPTED){interruptReservation();return;}
            invokePhysical();assertAccounts();
            h.assertTrue(outputObserved&&nestedDenied&&count(stock,spec.output)==spec.made&&count(stock,spec.first)==0&&count(stock,spec.second)==0&&cargo()==0,
                    "Original attended bench work consumes every actual ingredient and retains the full native mixed result without construction payment");
            invokePhysical();h.assertTrue(count(stock,spec.output)==spec.made&&cargo()==0,"Finished stock prevents another batch and bench attendance is not locker attendance");
            position(MunicipalRepairSupply.locker(source),bench(source));invokePhysical();assertAccounts();
            h.assertTrue(cargo()>0&&read(project,"cargoItem").equals(spec.id())&&cargo()+count(stock,spec.output)==spec.made
                    &&state.municipalOreMask(source.id())==0&&ItemStack.matches(stock.getItem(0),new ItemStack(Items.IRON_PICKAXE)),
                    "A separate original attended pickup conserves the full mixed result without mining, placing or paying for a build step");
            if(mode==Mode.PARTIAL)h.assertTrue(count(inventory,Items.GLASS)==2&&count(inventory,Items.LIGHT_BLUE_DYE)==1,"Actual unpurchased player ingredients remain in their native owner");
            var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state));h.assertTrue(loaded.development().cursor()==prefix&&loaded.development().escrow()==escrow
                    &&(int)read(loaded.development(),"cargoCount")==cargo()&&read(loaded.development(),"cargoItem").equals(spec.id()),"Existing saved project custody preserves the one actual pickup");
            capture("mixed_pickup");passed=true;close();h.succeed();
        }
        private void buy(int selected,int amount)throws ReflectiveOperationException{
            seller.player.getInventory().selected=selected;var held=seller.player.getMainHandItem();var item=held.getItem();int before=held.getCount();
            var quote=MunicipalSupplyIntake.quote(seller.player,source.id());h.assertTrue(quote.available()&&quote.item().equals(key(item))&&quote.count()==amount&&quote.total()>0,"Only the actual missing current ingredient gets its exact bounded quote");
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()+1).ok()&&held.getCount()==before,"A changed client quote cannot settle different consideration");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()).ok()&&held.getCount()==before-amount,"Original public intake transfers only the actual offered ingredients");
            paid+=quote.total();assertAccounts();capture("intake_"+key(item));
        }
        private void nativeRecipeDenials()throws ReflectiveOperationException{
            var manager=level.getServer().getRecipeManager();var originalRecipes=List.copyOf(manager.getRecipes());var id=ResourceLocation.parse(spec.id());
            var nativeRecipe=(ShapedRecipe)manager.byKey(id).orElseThrow().value();var before=snapshot(stock);
            try{
                h.assertTrue((int)requirement.invoke(null,level,state,source,key(spec.first))==8,"Current native recipe authorizes exactly eight standing glass inputs");
                manager.replaceRecipes(originalRecipes.stream().filter(r->!r.id().equals(id)).toList());deniedNative(before);
                var wrongGrid=ShapedRecipePattern.of(Map.of('G',Ingredient.of(Items.GLASS),'D',Ingredient.of(Items.LIGHT_BLUE_DYE)),"DGG","GGG","GGG");
                replace(manager,originalRecipes,id,new ShapedRecipe(nativeRecipe.getGroup(),nativeRecipe.category(),wrongGrid,new ItemStack(spec.output,spec.made)));deniedNative(before);
                replace(manager,originalRecipes,id,new ShapedRecipe(nativeRecipe.getGroup(),nativeRecipe.category(),nativeRecipe.pattern,new ItemStack(spec.output,spec.made-1)));deniedNative(before);
                var named=new ItemStack(spec.output,spec.made);named.set(DataComponents.CUSTOM_NAME,Component.literal("Not an ordinary native result"));
                replace(manager,originalRecipes,id,new ShapedRecipe(nativeRecipe.getGroup(),nativeRecipe.category(),nativeRecipe.pattern,named));deniedNative(before);
                replace(manager,originalRecipes,id,new ShapedRecipe(nativeRecipe.getGroup(),nativeRecipe.category(),nativeRecipe.pattern,new ItemStack(spec.output,spec.made)){
                    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput input){var remainder=NonNullList.withSize(input.size(),ItemStack.EMPTY);remainder.set(0,new ItemStack(Items.BUCKET));return remainder;}
                });deniedNative(before);
            }finally{manager.replaceRecipes(originalRecipes);}
            h.assertTrue((int)requirement.invoke(null,level,state,source,key(spec.first))==8&&same(stock,before),"Restoring the actual native recipe restores only standing demand, without producing stock");
        }
        private void deniedNative(List<ItemStack> before)throws ReflectiveOperationException{
            h.assertTrue((int)requirement.invoke(null,level,state,source,key(spec.first))==0&&!produce()&&same(stock,before)&&cargo()==0,
                    "An absent recipe, wrong shape, wrong quantity, component-bearing result or remainder cannot authorize intake or production");assertAccounts();
        }
        private void interruptReservation()throws ReflectiveOperationException{
            var first=stock.removeItem(firstSlot(stock,spec.first),spec.firstCount);var second=stock.removeItem(firstSlot(stock,spec.second),spec.secondCount);
            h.assertTrue(first.getCount()==spec.firstCount&&second.getCount()==spec.secondCount&&stock.getItem(24).isEmpty()&&stock.getItem(26).isEmpty(),"Only already purchased actual inputs are rearranged into declared late native slots");
            stock.setItem(24,first);stock.setItem(26,second);stock.setChanged();
            stock.afterWrite=(slot,value)->{
                if(slot!=24||!value.isEmpty()||interrupted)return;
                try{
                    h.assertTrue((boolean)read(state,"reconstructionCommit")&&!produce()&&stock.getItem(26).getCount()==spec.secondCount,"The callback occurs after only the first ingredient reservation, while the second still has its original owner");
                    var moved=stock.removeItem(26,spec.secondCount);stock.setChanged();foreign=new ItemEntity(level,body.getX(),body.getY()+1,body.getZ(),moved);foreign.setPickUpDelay(32_767);
                    h.assertTrue(level.addFreshEntity(foreign),"The later ingredient changes custody into one real native item entity");interrupted=true;unavailableReservedFirst=spec.firstCount;
                }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
            };
            h.assertTrue(!produce()&&interrupted&&!outputObserved&&count(stock,spec.output)==0&&count(stock,spec.first)==0&&count(stock,spec.second)==0
                    &&foreign!=null&&level.getEntity(foreign.getUUID())==foreign&&ItemStack.matches(foreign.getItem(),new ItemStack(spec.second,spec.secondCount))
                    &&unavailableReservedFirst==8&&cargo()==0,
                    "A normal-return partial-reservation callback preserves foreign dye and publishes no glass; the eight reserved inputs remain explicitly unavailable rather than being unsafely refunded");
            assertAccounts();capture("interrupted_reservation");passed=true;close();h.succeed();
        }
        private void assertAccounts()throws ReflectiveOperationException{
            h.assertTrue(state.development()==project&&worker.id().equals(project.worker())&&project.cursor()==prefix&&project.escrow()==escrow&&project.repairIndex()==-1
                    &&state.totalGold()==money-paid&&state.publicBalance(source.countryId())==treasury-paid&&state.externalOutflow()==outflow+paid
                    &&PlayerGuildFunds.balance(seller.player)==wallet+paid&&company.cash()==cash&&company.totalWages()==wages&&worker.gold()==gold
                    &&!(boolean)read(state,"reconstructionCommit"),"Only the original ingredient purchase changes existing accounts; bench work and pickup add no fee, wage, construction credit or new budget");
        }
        private boolean produce()throws ReflectiveOperationException{return (boolean)produce.invoke(null,level,state,project,source,worker,spec.id());}
        private void invokePhysical()throws ReflectiveOperationException{physical.invoke(null,level,state,worker,body);}
        private int cargo()throws ReflectiveOperationException{return (int)read(project,"cargoCount");}
        private void position(BlockPos endpoint,BlockPos excluded)throws ReflectiveOperationException{
            var b=source.footprint();for(int z=b.minZ();z<=b.maxZ();z++)for(int x=b.minX();x<=b.maxX();x++){
                var at=new BlockPos(x,source.groundY()+1,z);if(!(boolean)safe.invoke(null,level,at,body))continue;body.setPos(Vec3.atBottomCenterOf(at));
                if((boolean)present.invoke(null,level,body,source,endpoint)&&!(boolean)present.invoke(null,level,body,source,excluded))return;
            }
            throw new IllegalStateException("Original supported floor has no separately attended component endpoint");
        }
        private void capture(String event)throws ReflectiveOperationException{
            var row=new LinkedHashMap<String,Object>();row.put("event",event);row.put("tick",level.getGameTime());row.put("barrel",describe(stock));row.put("player",describe(seller.player.getInventory()));
            row.put("cargo",cargo());row.put("cursor",project.cursor());row.put("escrow",project.escrow());row.put("actual_payment",paid);row.put("output_observed",outputObserved);trace.add(row);
        }
        private String diagnostics(){return NativeFixtureReadiness.describe(level,chunks,source==null?81:source.groundY()+1,setupStarted)+"/recipe="+spec.id()+"/mode="+mode+"/stock="+describe(stock)+"/foreign="+(foreign==null?"none":foreign.getItem());}
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException receiptFailure=null;
            try{
                var receipt=new LinkedHashMap<String,Object>();receipt.put("passed",passed);receipt.put("product",spec.id());receipt.put("mode",mode.name());receipt.put("paid_prefix",prefix);
                receipt.put("scope","Declared finite player ingredients and paid original prefix; original public intake, explicitly positioned native bench attendance and separate original pickup only.");
                receipt.put("declared_inputs",Map.of(key(spec.first),mode==Mode.PARTIAL?10:spec.firstCount,key(spec.second),mode==Mode.PARTIAL?2:spec.secondCount));
                receipt.put("output_observed_after_all_reservations",outputObserved);receipt.put("unavailable_reserved_first",unavailableReservedFirst);receipt.put("actual_payment",paid);
                receipt.put("foreign_item",foreign==null?Map.of("present",false):Map.of("present",level.getEntity(foreign.getUUID())==foreign,"stack",foreign.getItem().toString(),"uuid",foreign.getUUID().toString()));
                receipt.put("diagnostic",diagnostics());receipt.put("trace",trace);var folder=java.nio.file.Path.of("development-journey-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("mixed-production-"+BuiltInRegistries.ITEM.getKey(spec.output).getPath()+"-"+mode.name().toLowerCase(Locale.ROOT)+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(receipt));
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve mixed production receipt",failure);if(passed)receiptFailure=new IllegalStateException("Completed mixed production requires its native receipt",failure);}
            finally{if(stock!=null){stock.beforeWrite=null;stock.afterWrite=null;}if(body!=null)body.discard();if(foreign!=null)foreign.discard();if(seller!=null)seller.close();for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);original.close();}
            if(receiptFailure!=null)throw receiptFailure;
        }
    }
    private static final class ObservedBarrel extends BarrelBlockEntity {
        BiConsumer<Integer,ItemStack> beforeWrite,afterWrite;
        ObservedBarrel(BlockPos pos,BlockState state){super(pos,state);}
        @Override public void setItem(int slot,ItemStack value){if(beforeWrite!=null)beforeWrite.accept(slot,value);super.setItem(slot,value);if(afterWrite!=null)afterWrite.accept(slot,value);}
    }
    private static Method production(String name,Class<?>... types)throws ReflectiveOperationException{var m=Class.forName("com.huntersandgates.citylife.MunicipalRepairProduction").getDeclaredMethod(name,types);m.setAccessible(true);return m;}
    private static void replace(RecipeManager manager,List<RecipeHolder<?>> original,ResourceLocation id,CraftingRecipe replacement){var all=new ArrayList<>(original);all.removeIf(r->r.id().equals(id));all.add(new RecipeHolder<>(id,replacement));manager.replaceRecipes(all);}
    private static String key(Item item){return BuiltInRegistries.ITEM.getKey(item).toString();}
    private static BlockPos bench(InfrastructurePlan.Facility f){return new BlockPos(f.footprint().minX()+9,f.groundY()+1,f.footprint().maxZ()-4);}
    private static void author(ServerLevel level,InfrastructurePlan.Facility f,BlockPos at){level.setBlock(at,ModernFacilityTemplates.block(f,at.getX(),at.getY(),at.getZ()),3);}
    private static List<ItemStack> snapshot(Container stock){var result=new ArrayList<ItemStack>();for(int i=0;i<stock.getContainerSize();i++)result.add(stock.getItem(i).copy());return result;}
    private static boolean same(Container stock,List<ItemStack> expected){if(stock.getContainerSize()!=expected.size())return false;for(int i=0;i<expected.size();i++)if(!ItemStack.matches(stock.getItem(i),expected.get(i)))return false;return true;}
    private static int count(Container stock,Item item){return count(snapshot(stock),item);}
    private static int count(List<ItemStack> stock,Item item){return stock.stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();}
    private static int firstSlot(Container stock,Item item){for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(item))return i;return -1;}
    private static int nonempty(Container stock){int result=0;for(int i=0;i<stock.getContainerSize();i++)if(!stock.getItem(i).isEmpty())result++;return result;}
    private static List<String> describe(Container stock){if(stock==null)return List.of();var result=new ArrayList<String>();for(int i=0;i<stock.getContainerSize();i++)if(!stock.getItem(i).isEmpty())result.add(i+":"+stock.getItem(i));return result;}
    @SuppressWarnings("unchecked") private static List<ItemStack> batchSlots(Object batch,String name)throws ReflectiveOperationException{var m=batch.getClass().getDeclaredMethod(name);m.setAccessible(true);return (List<ItemStack>)m.invoke(batch);}
    private static Object read(Object target,String name)throws ReflectiveOperationException{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
}
