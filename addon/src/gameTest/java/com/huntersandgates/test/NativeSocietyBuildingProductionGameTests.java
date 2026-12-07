package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite endpoint components, with an explicitly positioned original body.
 * Native recipes, inventory, payment and custody are real. These components
 * do not establish a traveled supply chain or a complete manufactured shop. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyBuildingProductionGameTests {
    private static final String BATCH="huntersgates_city_building_production";
    private static final String DOOR="minecraft:iron_door",IRON="minecraft:iron_ingot";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void buildingInputsUseEveryExactRegisteredNativeRecipe(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyCityLifeGameTests.Fixture(h,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT)){
            var source=InfrastructureServer.planFor(f.level).orElseThrow().repairSupplier().orElseThrow();
            var locker=MunicipalRepairSupply.locker(source);author(f.level,source,locker);author(f.level,source,bench(source));
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);var prepare=method("prepare",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);
            var inputs=List.of(Items.IRON_INGOT,Items.SMOOTH_QUARTZ,Items.SMOOTH_STONE,Items.SMOOTH_QUARTZ,
                    Items.OAK_LOG,Items.OAK_PLANKS,Items.OAK_PLANKS,Items.OAK_PLANKS,Items.IRON_INGOT);
            var outputs=List.of(Items.IRON_DOOR,Items.SMOOTH_QUARTZ_SLAB,Items.SMOOTH_STONE_SLAB,Items.SMOOTH_QUARTZ_STAIRS,
                    Items.OAK_PLANKS,Items.OAK_STAIRS,Items.OAK_PRESSURE_PLATE,Items.CRAFTING_TABLE,Items.BUCKET);
            int[] used={6,3,3,6,1,6,2,4,3},made={3,6,6,4,4,4,1,1,1};long money=f.state.totalGold();
            for(int i=0;i<inputs.size();i++){
                Item input=inputs.get(i),output=outputs.get(i);String key=BuiltInRegistries.ITEM.getKey(output).toString();
                // Late raw input and an earlier empty result slot exercise the
                // same ordering that can expose output before a naive removal.
                stock.clearContent();stock.setItem(26,new ItemStack(input,used[i]));stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
                var before=snapshot(stock);var batch=prepare.invoke(null,f.level,f.state,source,key);
                h.assertTrue(batch!=null,"Installed native recipe accepts the exact construction pattern: "+key);
                var after=batchSlots(batch,"after");var reserved=batchSlots(batch,"reserved");
                h.assertTrue(count(after,output)==made[i]&&count(after,input)==0&&count(reserved,input)==0&&count(reserved,output)==0
                        &&ItemStack.matches(after.get(4),before.get(4))&&same(stock,before)&&f.state.totalGold()==money
                        &&!(boolean)read(f.state,"reconstructionCommit"),"Read-only native preflight conserves every slot and releases its guard: "+key);
                field(f.state,"reconstructionCommit",true);
                try{h.assertTrue(prepare.invoke(null,f.level,f.state,source,key)!=null&&(boolean)read(f.state,"reconstructionCommit"),
                        "Availability preserves the ordinary reconstruction caller's existing guard: "+key);}
                finally{field(f.state,"reconstructionCommit",false);}
                stock.setItem(26,new ItemStack(input,Math.max(0,used[i]-1)));
                h.assertTrue(prepare.invoke(null,f.level,f.state,source,key)==null,"Missing native ingredient cannot be supplied by a recipe label: "+key);
                var named=new ItemStack(input,used[i]);named.set(DataComponents.CUSTOM_NAME,Component.literal("Retained custom ingredient"));stock.setItem(26,named);
                h.assertTrue(prepare.invoke(null,f.level,f.state,source,key)==null&&ItemStack.matches(stock.getItem(26),named),
                        "Component-bearing input is preserved, never stripped to satisfy a recipe: "+key);
                for(int slot=0;slot<27;slot++)stock.setItem(slot,new ItemStack(Items.COBBLESTONE,64));
                stock.setItem(26,new ItemStack(input,used[i]+1));var full=snapshot(stock);
                h.assertTrue(prepare.invoke(null,f.level,f.state,source,key)==null&&same(stock,full),
                        "A remaining input stack cannot hide missing capacity for the complete native batch: "+key);
            }
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void developmentEngineerCraftsFiniteDoorBatchBeforeOriginalPickup(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            f.seed(6);h.assertTrue(f.inputDemand(IRON)==6&&f.inputDemand("minecraft:diamond")==0,"Only the current direct native recipe creates raw demand");
            f.position(MunicipalRepairSupply.locker(f.source),bench(f.source));f.physical();
            h.assertTrue(count(f.stock,Items.IRON_INGOT)==6&&count(f.stock,Items.IRON_DOOR)==0&&f.unchangedAccounts(),
                    "A supported body attending only the locker cannot perform bench work");
            f.position(bench(f.source),MunicipalRepairSupply.locker(f.source));
            int health=(int)read(f.worker,"health");field(f.worker,"health",15);h.assertTrue(!f.produce()&&count(f.stock,Items.IRON_INGOT)==6,"An ineligible original worker cannot process stock");field(f.worker,"health",health);
            f.physical();
            h.assertTrue(count(f.stock,Items.IRON_INGOT)==0&&count(f.stock,Items.IRON_DOOR)==3&&f.cargo()==0&&f.unchangedAccounts(),
                    "Original bench attendance converts six actual ingots into all three native doors without placement or monetary credit");
            f.physical();h.assertTrue(count(f.stock,Items.IRON_DOOR)==3&&f.cargo()==0&&f.inputDemand(IRON)==0,
                    "Finished stock prevents another batch or a remote bench pickup");
            f.position(MunicipalRepairSupply.locker(f.source),bench(f.source));f.physical();
            h.assertTrue(f.cargo()>0&&count(f.stock,Items.IRON_DOOR)+f.cargo()==3&&f.retained.getItem().is(Items.IRON_DOOR)
                    &&f.retained.getItem().getCount()==1&&f.unchangedAccounts(),
                    "A separate original pickup conserves the batch and retained fixture door without premature payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void productionCallbacksCannotPublishOutputBeforeInputsOrReenter(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            f.position(bench(f.source),MunicipalRepairSupply.locker(f.source));var callback=f.installCallbackBarrel();
            for(boolean afterWrite:List.of(false,true))for(boolean output:List.of(false,true)){
                f.seed(6);boolean[] fired={false};var injected=new InjectedFailure();
                BiConsumer<Integer,ItemStack> hook=(slot,value)->{
                    if(output?!value.is(Items.IRON_DOOR):slot!=26||!value.isEmpty())return;
                    callback.beforeWrite=null;callback.afterWrite=null;fired[0]=true;
                    try{
                        h.assertTrue((boolean)read(f.state,"reconstructionCommit"),"Every native setter callback runs inside the shared guard");
                        if(output)h.assertTrue(count(callback,Items.IRON_INGOT)==0,"All late ingredients leave native stock before any early output is exposed");
                        h.assertTrue(!f.produce(),"Nested processing cannot consume the same original inputs");f.physical();
                        h.assertTrue(f.cargo()==0&&f.unchangedAccounts(),"Nested ordinary development cannot collect or pay during a production callback");
                    }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                    throw injected;
                };
                if(afterWrite)callback.afterWrite=hook;else callback.beforeWrite=hook;
                Throwable caught=null;try{f.produce();}catch(InvocationTargetException failure){caught=failure.getCause();}
                boolean published=output&&afterWrite;
                h.assertTrue(caught==injected&&fired[0]&&count(callback,Items.IRON_INGOT)==(published?0:6)
                        &&count(callback,Items.IRON_DOOR)==(published?3:0)&&count(callback,Items.GOLD_INGOT)==5
                        &&!(boolean)read(f.state,"reconstructionCommit")&&f.cargo()==0&&f.unchangedAccounts(),
                        "Verified unpublished reservations refund; retained output never recreates its consumed inputs (output="+output+", after="+afterWrite+")");
                if(published)h.assertTrue(!f.produce()&&count(callback,Items.IRON_DOOR)==3,"A retained result cannot replay after a throwing native setter");
            }
            f.seed(6);boolean[] readFired={false};callback.onRead=()->{
                try{readFired[0]=true;h.assertTrue((boolean)read(f.state,"reconstructionCommit")&&!f.produce(),
                        "Native inventory getter callbacks are guarded before recipe preflight completes");}
                catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
            };
            h.assertTrue(f.produce()&&readFired[0]&&count(callback,Items.IRON_DOOR)==3&&count(callback,Items.IRON_INGOT)==0,
                    "One ordinary batch completes after a denied read callback reentry");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void liveNativeRecipeAndCurrentDevelopmentDemandGateProduction(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            f.seed(6);f.position(bench(f.source),MunicipalRepairSupply.locker(f.source));
            var manager=f.level.getServer().getRecipeManager();var original=List.copyOf(manager.getRecipes());
            var key=ResourceLocation.parse(DOOR);var holder=manager.byKey(key).orElseThrow();var recipe=(CraftingRecipe)holder.value();
            try{
                manager.replaceRecipes(original.stream().filter(r->!r.id().equals(key)).toList());
                h.assertTrue(f.inputDemand(IRON)==0&&!f.produce()&&count(f.stock,Items.IRON_INGOT)==6,
                        "An absent actual recipe cannot authorize raw intake or processing");
                replace(manager,original,key,new InterceptedRecipe(recipe,null,true));
                h.assertTrue(f.inputDemand(IRON)==0&&!f.produce()&&count(f.stock,Items.IRON_INGOT)==6,
                        "A replaced recipe with a different actual result cannot authorize intake or processing");
                boolean[] fired={false};
                replace(manager,original,key,new InterceptedRecipe(recipe,()->{
                    try{fired[0]=true;h.assertTrue((boolean)read(f.state,"reconstructionCommit")&&!f.produce(),
                            "Registered recipe callbacks cannot recursively process the same inventory");field(f.project,"cargoReturn",true);}
                    catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                },false));
                h.assertTrue(!f.produce()&&fired[0]&&count(f.stock,Items.IRON_INGOT)==6&&count(f.stock,Items.IRON_DOOR)==0,
                        "Demand invalidated by an actual recipe callback is rechecked before reservation");
            }finally{manager.replaceRecipes(original);field(f.project,"cargoReturn",false);}
            long escrow=f.project.escrow();field(f.project,"escrow",escrow-1);
            h.assertTrue(f.inputDemand(IRON)==0&&!f.produce(),"An invalid existing funding commitment cannot authorize another batch");field(f.project,"escrow",escrow);
            var future=DevelopmentBlueprint.steps(f.target).get(f.project.cursor()+1).position();var old=f.level.getBlockState(future);
            try{
                f.level.setBlock(future,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
                h.assertTrue(f.inputDemand(IRON)==0&&!f.produce()&&count(f.stock,Items.IRON_INGOT)==6,
                        "A changed later construction cell holds raw demand and processing without overwriting the site");
            }finally{f.level.setBlock(future,old,18);}
            h.assertTrue(f.unchangedAccounts()&&!(boolean)read(f.state,"reconstructionCommit"),"Every denied recipe or demand path leaves original accounts and guard intact");
        }
        repairIntakeRequiresNativeRecipe(h);h.succeed();
    }

    private static void repairIntakeRequiresNativeRecipe(GameTestHelper h)throws Exception{
        var ctor=Class.forName("com.huntersandgates.test.NativeSocietyMaterialReconstructionGameTests$Fixture").getDeclaredConstructor(GameTestHelper.class);ctor.setAccessible(true);
        try(var fixture=(AutoCloseable)ctor.newInstance(h);var seller=TestHunters.unawakened(h)){
            var reset=fixture.getClass().getDeclaredMethod("reset");reset.setAccessible(true);reset.invoke(fixture);
            var damage=fixture.getClass().getDeclaredMethod("damage",BlockState.class);damage.setAccessible(true);damage.invoke(fixture,Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
            var level=(ServerLevel)read(fixture,"level");var source=(InfrastructurePlan.Facility)read(fixture,"source");
            author(level,source,source.terminal());seller.player.setPos(Vec3.atBottomCenterOf(source.terminal().north(2)));
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.SMOOTH_QUARTZ,3));
            var quote=MunicipalSupplyIntake.quote(seller.player,source.id());
            h.assertTrue(quote.available()&&quote.count()==3&&quote.item().equals("minecraft:smooth_quartz"),
                    "An original current slab repair can bootstrap its exact three-ingredient native recipe");
            var manager=level.getServer().getRecipeManager();var original=List.copyOf(manager.getRecipes());var key=ResourceLocation.parse("minecraft:smooth_quartz_slab");
            var recipe=(CraftingRecipe)manager.byKey(key).orElseThrow().value();
            try{
                manager.replaceRecipes(original.stream().filter(r->!r.id().equals(key)).toList());
                h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"A removed native repair recipe cannot authorize unusable raw purchases");
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.SMOOTH_QUARTZ_SLAB));
                h.assertTrue(MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"An actual finished repair item needs no manufacturing recipe");
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.SMOOTH_QUARTZ,3));replace(manager,original,key,new InterceptedRecipe(recipe,null,true));
                h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"An incompatible actual repair result cannot authorize raw purchases");
            }finally{manager.replaceRecipes(original);}
        }
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void directRecipeIntakeUsesFinitePlayerStockAndOriginalAccountLimits(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var seller=TestHunters.unawakened(h)){
            f.seed(2);var terminal=f.source.terminal();author(f.level,f.source,terminal);
            seller.player.setPos(Vec3.atBottomCenterOf(terminal.north(2)));seller.state().golds=100;
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT,10));
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals(IRON)&&quote.count()==4&&quote.total()==16,
                    "Existing two ingots reduce the current six-input recipe to one exact four-item intake quote");
            @SuppressWarnings("unchecked") var funds=(Map<Integer,Long>)read(f.state,"publicFunds");
            long treasury=f.state.publicBalance(f.source.countryId()),outflow=f.state.externalOutflow();
            try{
                funds.put(f.source.countryId(),100L);
                h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),"The existing public reserve still bounds ingredient intake");
                funds.put(f.source.countryId(),treasury);field(f.state,"externalOutflow",CityLifeState.MAX_MONEY);
                h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),"The existing external-outflow limit still bounds ingredient intake");
            }finally{funds.put(f.source.countryId(),treasury);field(f.state,"externalOutflow",outflow);}
            long wallet=PlayerGuildFunds.balance(seller.player),money=f.state.totalGold();
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),IRON,quote.count(),quote.total()+1).ok()
                    &&count(f.stock,Items.IRON_INGOT)==2&&seller.player.getMainHandItem().getCount()==10&&PlayerGuildFunds.balance(seller.player)==wallet,
                    "A changed client quote cannot choose an alternate input price or transfer custody");
            var named=new ItemStack(Items.IRON_INGOT,10);named.set(DataComponents.CUSTOM_NAME,Component.literal("Not ordinary intake"));
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,named);
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),"Custom ingredient components remain owned by the seller");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT,10));
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),IRON,quote.count(),quote.total()).ok()
                    &&count(f.stock,Items.IRON_INGOT)==6&&count(f.stock,Items.GOLD_INGOT)==5&&seller.player.getMainHandItem().getCount()==6
                    &&PlayerGuildFunds.balance(seller.player)==wallet+16&&f.state.publicBalance(f.source.countryId())==treasury-16
                    &&f.state.totalGold()==money-16&&f.state.externalOutflow()==outflow+16&&f.cargo()==0&&f.project.cursor()==f.cursor&&f.project.escrow()==f.escrow,
                    "The original public account buys only the actual missing ingredients into original native stock, without construction credit");
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),IRON,quote.count(),quote.total()).ok(),
                    "A now-stocked direct recipe cannot purchase its ingredients twice");
        }h.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;final AutoCloseable original;final ServerLevel level;final CityLifeState state;
        final InfrastructurePlan.Facility source,target;final CityLifeState.DevelopmentProject project;
        final CityLifeState.Civilian worker;final CityLifeState.Business company;final Villager body;ItemEntity retained;
        final long money,escrow,cash,wages,gold;final int cursor;BarrelBlockEntity stock;
        final Method physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);
        final Method produce=method("produceDevelopment",ServerLevel.class,CityLifeState.class,CityLifeState.DevelopmentProject.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class,String.class);
        final Method inputDemand=method("developmentInputDemand",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);
        Fixture(GameTestHelper h)throws Exception{
            helper=h;var ctor=Class.forName("com.huntersandgates.test.NativeSocietyDevelopmentWriteGameTests$Fixture").getDeclaredConstructor(GameTestHelper.class);ctor.setAccessible(true);
            original=(AutoCloseable)ctor.newInstance(h);
            try{
            level=(ServerLevel)read(original,"level");state=(CityLifeState)read(original,"state");source=(InfrastructurePlan.Facility)read(original,"source");target=(InfrastructurePlan.Facility)read(original,"target");
            project=state.development();worker=(CityLifeState.Civilian)read(original,"worker");company=state.business(source.id());body=(Villager)read(original,"body");stock=(BarrelBlockEntity)read(original,"stock");
            h.assertTrue(cargo()==1&&read(project,"cargoItem").equals(DOOR)&&stock.isEmpty(),"The existing paid-prefix fixture carries exactly one actual door and has an empty source");
            retained=new ItemEntity(level,body.getX(),body.getY(),body.getZ(),new ItemStack(Items.IRON_DOOR));
            h.assertTrue(level.addFreshEntity(retained),"The fixture's original carried door remains a separate real native item");
            field(project,"cargoCount",0);field(project,"cargoItem","");field(worker,"location",source.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);author(level,source,bench(source));physical.setAccessible(true);
            money=state.totalGold();escrow=project.escrow();cash=company.cash();wages=company.totalWages();gold=worker.gold();cursor=project.cursor();
            }catch(Exception|Error failure){
                if(retained!=null)retained.discard();
                try{original.close();}catch(Exception cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }
        void seed(int iron){stock.clearContent();stock.setItem(26,new ItemStack(Items.IRON_INGOT,iron));stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));}
        int cargo()throws ReflectiveOperationException{return (int)read(project,"cargoCount");}
        int inputDemand(String item)throws ReflectiveOperationException{return (int)inputDemand.invoke(null,level,state,source,item);}
        boolean produce()throws ReflectiveOperationException{return (boolean)produce.invoke(null,level,state,project,source,worker,DOOR);}
        void physical()throws ReflectiveOperationException{physical.invoke(null,level,state,worker,body);}
        boolean unchangedAccounts(){return state.totalGold()==money&&project.escrow()==escrow&&project.cursor()==cursor&&company.cash()==cash&&company.totalWages()==wages&&worker.gold()==gold;}
        void position(BlockPos endpoint,BlockPos excluded)throws Exception{
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
            var present=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);present.setAccessible(true);
            var b=source.footprint();
            for(int z=b.minZ();z<=b.maxZ();z++)for(int x=b.minX();x<=b.maxX();x++){
                var p=new BlockPos(x,source.groundY()+1,z);if(!(boolean)safe.invoke(null,level,p,body))continue;body.setPos(Vec3.atBottomCenterOf(p));
                if((boolean)present.invoke(null,level,body,source,endpoint)&&!(boolean)present.invoke(null,level,body,source,excluded))return;
            }
            throw new IllegalStateException("Original native floor has no exclusively attended component endpoint: "+endpoint);
        }
        CallbackBarrel installCallbackBarrel(){
            var pos=MunicipalRepairSupply.locker(source);var callback=new CallbackBarrel(pos,level.getBlockState(pos));
            level.setBlockEntity(callback);helper.assertTrue(level.getBlockEntity(pos)==callback,"The callback component retains the original native barrel cell and block entity owner");stock=callback;return callback;
        }
        @Override public void close()throws Exception{retained.discard();original.close();}
    }
    private static final class InjectedFailure extends RuntimeException {}
    private static final class CallbackBarrel extends BarrelBlockEntity {
        BiConsumer<Integer,ItemStack> beforeWrite,afterWrite;Runnable onRead;
        CallbackBarrel(BlockPos pos,BlockState block){super(pos,block);}
        @Override public ItemStack getItem(int slot){if(onRead!=null){var call=onRead;onRead=null;call.run();}return super.getItem(slot);}
        @Override public void setItem(int slot,ItemStack value){if(beforeWrite!=null)beforeWrite.accept(slot,value);super.setItem(slot,value);if(afterWrite!=null)afterWrite.accept(slot,value);}
    }
    private static final class InterceptedRecipe implements CraftingRecipe {
        final CraftingRecipe original;Runnable callback;final boolean wrongOutput;
        InterceptedRecipe(CraftingRecipe recipe,Runnable callback,boolean wrongOutput){this.original=recipe;this.callback=callback;this.wrongOutput=wrongOutput;}
        @Override public boolean matches(CraftingInput input,Level level){if(callback!=null){var call=callback;callback=null;call.run();}return original.matches(input,level);}
        @Override public ItemStack assemble(CraftingInput input,HolderLookup.Provider registry){return wrongOutput?new ItemStack(Items.DIAMOND):original.assemble(input,registry);}
        @Override public boolean canCraftInDimensions(int width,int height){return original.canCraftInDimensions(width,height);}
        @Override public ItemStack getResultItem(HolderLookup.Provider registry){return original.getResultItem(registry);}
        @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput input){return original.getRemainingItems(input);}
        @Override public RecipeSerializer<?> getSerializer(){return original.getSerializer();}
        @Override public CraftingBookCategory category(){return original.category();}
    }
    private static void replace(RecipeManager manager,List<RecipeHolder<?>> original,ResourceLocation id,CraftingRecipe recipe){
        var recipes=new ArrayList<>(original);recipes.removeIf(r->r.id().equals(id));recipes.add(new RecipeHolder<>(id,recipe));manager.replaceRecipes(recipes);
    }
    private static Method method(String name,Class<?>... types)throws ReflectiveOperationException{
        var method=Class.forName("com.huntersandgates.citylife.MunicipalRepairProduction").getDeclaredMethod(name,types);method.setAccessible(true);return method;
    }
    private static BlockPos bench(InfrastructurePlan.Facility f){return new BlockPos(f.footprint().minX()+9,f.groundY()+1,f.footprint().maxZ()-4);}
    private static void author(ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos){level.setBlock(pos,ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ()),3);}
    private static List<ItemStack> snapshot(BarrelBlockEntity stock){var result=new ArrayList<ItemStack>();for(int i=0;i<stock.getContainerSize();i++)result.add(stock.getItem(i).copy());return result;}
    private static boolean same(BarrelBlockEntity stock,List<ItemStack> before){for(int i=0;i<before.size();i++)if(!ItemStack.matches(stock.getItem(i),before.get(i)))return false;return true;}
    private static int count(BarrelBlockEntity stock,Item item){return count(snapshot(stock),item);}
    private static int count(List<ItemStack> stock,Item item){return stock.stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();}
    @SuppressWarnings("unchecked") private static List<ItemStack> batchSlots(Object batch,String name)throws ReflectiveOperationException{var method=batch.getClass().getDeclaredMethod(name);method.setAccessible(true);return (List<ItemStack>)method.invoke(batch);}
    private static Object read(Object target,String name)throws ReflectiveOperationException{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
}
