package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The original generated finite yard supplies the raw inputs. Tool recovery
 * uses a separately declared real seller offer and the ordinary paid intake.
 * A declared paid shop prefix supplies current demand. After one initial body
 * spawn, only the ordinary joined worker drives mining, native furnace work,
 * bench production and pickup. No full manufactured shop or restart is claimed.
 * Callback cases deliberately interrupt those same real elapsed operations. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentRawSupplyGameTests {
    private static final String BATCH="huntersgates_development_raw_supply";
    private static final String RAW="com.huntersandgates.citylife.MunicipalRawSupply",DOOR="minecraft:iron_door";
    private enum Mode { JOURNEY, OUTPUT_CALLBACK, DESTINATION_CALLBACK, DEMAND_CALLBACK, TOOL_CALLBACK, WORLD_CALLBACK, GATES,
        TOOL_REPLACEMENT_GATES, TOOL_INTAKE_CALLBACKS, TOOL_RECOVERY_JOURNEY }

    @GameTest(template="empty",batch=BATCH+"_journey",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+4_801)
    public static void developmentEngineerMinesNativeOreSmeltsAndCollectsOriginalDoorBatch(GameTestHelper h)throws Exception{
        new Work(h,Mode.JOURNEY,Items.IRON_DOOR).start(4_800);
    }
    @GameTest(template="empty",batch=BATCH+"_output_callback",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void nativeRecipeCallbackCannotDuplicateTransferredFurnaceOutput(GameTestHelper h)throws Exception{
        new Work(h,Mode.OUTPUT_CALLBACK,Items.IRON_DOOR).start(2_400);
    }
    @GameTest(template="empty",batch=BATCH+"_destination_callback",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void nativeRecipeCallbackCannotOverwriteChangedReservedDestination(GameTestHelper h)throws Exception{
        new Work(h,Mode.DESTINATION_CALLBACK,Items.IRON_DOOR).start(2_400);
    }
    @GameTest(template="empty",batch=BATCH+"_demand_callback",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void nativeRecipeCallbackRechecksCurrentDevelopmentBeforeFurnacePublication(GameTestHelper h)throws Exception{
        new Work(h,Mode.DEMAND_CALLBACK,Items.IRON_DOOR).start(2_400);
    }
    @GameTest(template="empty",batch=BATCH+"_tool_callback",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void nativeRecipeCallbackCannotRecreateBorrowedMiningTool(GameTestHelper h)throws Exception{
        new Work(h,Mode.TOOL_CALLBACK,Items.IRON_DOOR).start(2_400);
    }
    @GameTest(template="empty",batch=BATCH+"_world_callback",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void nativeOreWriteCallbackCannotRecreateTransferredToolOrPublishStaleLoot(GameTestHelper h)throws Exception{
        new Work(h,Mode.WORLD_CALLBACK,Items.IRON_DOOR).start(2_400);
    }
    @GameTest(template="empty",batch=BATCH+"_gates",timeoutTicks=300)
    public static void developmentRawWorkRequiresExactFundedWorkerAndFiniteOriginalSource(GameTestHelper h)throws Exception{
        try(var f=new Work(h,Mode.GATES,Items.IRON_DOOR)){
            h.assertTrue(f.task(DOOR)!=null,"The current funded door step has one original finite iron task");
            long money=f.state.totalGold(),escrow=f.project.escrow();int health=(int)read(f.worker,"health");
            field(f.worker,"health",15);h.assertTrue(f.task(DOOR)==null&&!f.work(),"An ineligible assigned worker cannot authorize raw work");field(f.worker,"health",health);
            field(f.project,"escrow",escrow-1);h.assertTrue(f.task(DOOR)==null&&!f.work(),"A broken original funding commitment grants no mining or machine work");field(f.project,"escrow",escrow);
            field(f.project,"cargoReturn",true);h.assertTrue(f.task(DOOR)==null&&!f.work(),"Returning original cargo takes priority over raw processing");field(f.project,"cargoReturn",false);
            field(f.project,"cargoCount",1);field(f.project,"cargoItem",DOOR);
            h.assertTrue(f.task(DOOR)==null&&!f.work(),"Nonempty project custody cannot acquire a second upstream batch");
            field(f.project,"cargoCount",0);field(f.project,"cargoItem","");
            var assigned=f.project.worker();field(f.project,"worker",null);
            h.assertTrue(f.task(DOOR)==null&&!f.work(),"A detached former worker has no current project authority");field(f.project,"worker",assigned);
            @SuppressWarnings("unchecked") var employees=(Set<UUID>)read(f.company,"employees");
            employees.remove(f.worker.id());h.assertTrue(f.task(DOOR)==null&&!f.work(),"Original company employment is required");employees.add(f.worker.id());
            h.assertTrue(f.task("minecraft:iron_bars")==null,"A different craftable product cannot replace current original blueprint demand");
            var manager=f.level.getServer().getRecipeManager();var original=List.copyOf(manager.getRecipes());
            try{
                manager.replaceRecipes(original.stream().filter(r->!r.id().equals(ResourceLocation.parse(DOOR))).toList());
                h.assertTrue(f.task(DOOR)==null&&!f.work(),"An absent final native recipe cannot authorize upstream extraction");
            }finally{manager.replaceRecipes(original);}
            field(f.state,"reconstructionCommit",true);
            try{h.assertTrue(!f.work()&&(boolean)read(f.state,"reconstructionCommit"),"Nested raw work preserves the existing reconstruction guard");}
            finally{field(f.state,"reconstructionCommit",false);}
            h.assertTrue(f.task(DOOR)!=null&&!f.work(),"A selected raw task alone cannot substitute for an actual attended body");
            long iron=mask(MunicipalOreYard.Resource.IRON);field(f.state,"municipalOreSource",f.source.id());field(f.state,"municipalOreMask",iron);
            h.assertTrue(f.task(DOOR)==null&&!f.work(),"Saved exhausted-cell receipts forbid extracting even an externally restored original ore block");
            var loaded=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            h.assertTrue(loaded.municipalOreMask(f.source.id())==iron&&f.state.totalGold()==money&&f.project.escrow()==escrow
                    &&f.stock.getItem(0).is(Items.IRON_PICKAXE)&&f.stock.getItem(0).getDamageValue()==0&&f.stock.getItem(0).getCount()==1
                    &&count(f.stock,Items.RAW_IRON)==0&&count(f.stock,Items.IRON_INGOT)==0&&f.furnace.isEmpty(),
                    "All denied paths preserve the exact tool, empty machines, accounts and persisted finite-source limit");
            f.passed=true;
        }
        try(var f=new Work(h,Mode.GATES,Items.SMOOTH_QUARTZ)){
            h.assertTrue(f.task("minecraft:smooth_quartz")==null&&!f.work("minecraft:smooth_quartz")
                    &&f.state.municipalOreMask(f.source.id())==0&&f.furnace.isEmpty(),
                    "An original quartz step waits for a real source; the metal yard cannot invent a missing material chain");f.passed=true;
        }
        h.succeed();
    }

    @GameTest(template="empty",batch=BATCH+"_tool_replacement",timeoutTicks=300)
    public static void missingMunicipalMiningToolRequiresCurrentFiniteDemandAndPaidNativeIntake(GameTestHelper h)throws Exception{
        try(var f=new Work(h,Mode.TOOL_REPLACEMENT_GATES,Items.IRON_DOOR);var seller=TestHunters.unawakened(h)){
            var terminal=f.source.terminal();
            seller.player.setPos(Vec3.atBottomCenterOf(terminal.offset(0,0,-2)));
            seller.state().golds=100;
            var offered=new ItemStack(Items.IRON_PICKAXE);
            seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,offered.copy());
            long wallet=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player);
            long treasury=f.state.publicBalance(f.source.countryId()),money=f.state.totalGold(),escrow=f.project.escrow();
            h.assertTrue(f.task(DOOR)!=null&&!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "A usable issued tool already satisfies the original finite demand");
            var worn=offered.copy();worn.setDamageValue(worn.getMaxDamage()-1);f.stock.setItem(0,worn);
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "A remaining usable durability point is not authorization to buy another tool");
            f.stock.setItem(0,ItemStack.EMPTY);
            h.assertTrue(f.task(DOOR)==null,"A missing physical tool actually blocks mining");
            seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,worn.copy());
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "A damaged offer cannot be silently normalized to a new tool");
            seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,offered.copy());
            Object originalSource=read(f.state,"municipalOreSource");long originalMask=(long)read(f.state,"municipalOreMask");
            field(f.state,"municipalOreSource",f.source.id());field(f.state,"municipalOreMask",mask(MunicipalOreYard.Resource.IRON));
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "An exhausted finite iron receipt does not authorize another tool");
            field(f.state,"municipalOreSource",originalSource);field(f.state,"municipalOreMask",originalMask);
            field(f.project,"escrow",escrow-1);
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "Broken original funding cannot authorize a replacement tool");
            field(f.project,"escrow",escrow);
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.count()==1&&quote.total()==16&&quote.item().equals("minecraft:iron_pickaxe"),
                    "Only the live missing tool that unlocks the exact finite task receives a bounded quote");
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()+1).ok()
                    &&seller.player.getMainHandItem().is(Items.IRON_PICKAXE)&&f.stock.isEmpty(),
                    "An altered quote must not move the item");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().isEmpty()&&count(f.stock,Items.IRON_PICKAXE)==1
                    &&ItemStack.matches(f.stock.getItem(0),offered)&&f.task(DOOR)!=null,
                    "The original intake pays for exactly one real plain tool and restores mining eligibility");
            seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,offered.copy());
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().is(Items.IRON_PICKAXE)&&count(f.stock,Items.IRON_PICKAXE)==1
                    &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player)==wallet+16
                    &&f.state.publicBalance(f.source.countryId())==treasury-16&&f.state.totalGold()==money-16
                    &&f.project.escrow()==escrow&&f.state.municipalOreMask(f.source.id())==originalMask&&f.furnace.isEmpty(),
                    "A replay cannot buy excess tools, spend twice, alter construction escrow or regenerate ore");
            repairOnlyToolIntake(h,f,seller);
            f.passed=true;
        }
        h.succeed();
    }

    private static void repairOnlyToolIntake(GameTestHelper h,Work f,TestHunters seller)throws Exception{
        field(f.project,"cargoReturn",true);f.stock.setItem(0,ItemStack.EMPTY);
        try{
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "Without eligible development or a repair, another missing tool has no purchase authority");
            var worksite=f.plan.facility("f/0/0/government/0").orElseThrow();
            var cell=MunicipalPowerFixtures.cells(worksite).stream().filter(c->c.block()==Blocks.REDSTONE_BLOCK).findFirst().orElseThrow();
            h.assertTrue(f.level.getBlockState(cell.position()).is(Blocks.REDSTONE_BLOCK),"The repair starts from the actual original public feeder");
            CityReconstruction.observe(f.level,List.of(cell.position()));f.level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),3);
            var repair=f.state.repairs().stream().filter(j->j.facility().equals(worksite.id())&&!j.complete()).findFirst().orElseThrow();
            var originalSource=read(f.state,"municipalOreSource");long originalMask=(long)read(f.state,"municipalOreMask");
            field(f.state,"municipalOreSource",f.source.id());field(f.state,"municipalOreMask",mask(MunicipalOreYard.Resource.REDSTONE));
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "A real outstanding repair still cannot buy a tool for exhausted original redstone cells");
            field(f.state,"municipalOreSource",originalSource);field(f.state,"municipalOreMask",originalMask);
            long wallet=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player);
            long treasury=f.state.publicBalance(f.source.countryId()),money=f.state.totalGold(),escrow=f.project.escrow();
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals("minecraft:iron_pickaxe")&&quote.count()==1&&quote.total()==16
                    &&MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().isEmpty()&&count(f.stock,Items.IRON_PICKAXE)==1
                    &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player)==wallet+16
                    &&f.state.publicBalance(f.source.countryId())==treasury-16&&f.state.totalGold()==money-16
                    &&f.project.escrow()==escrow&&repair.cursor()==0&&repair.repairCargo()==null&&repair.repairWorker()==null
                    &&f.level.getBlockState(cell.position()).isAir()&&f.state.municipalOreMask(f.source.id())==originalMask,
                    "The original repair independently authorizes one paid tool; intake grants no repair, mining, labor or construction progress");
            f.toolPurchase=Map.of("repair_only",true,"item",quote.item(),"count",quote.count(),"payment",quote.total(),
                    "wallet_before",wallet,"wallet_after",com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player),
                    "treasury_before",treasury,"treasury_after",f.state.publicBalance(f.source.countryId()));
        }finally{field(f.project,"cargoReturn",false);}
    }

    @GameTest(template="empty",batch=BATCH+"_tool_intake_callbacks",timeoutTicks=300)
    public static void nativeRecipeCallbacksCannotPurchaseAChangedOfferedMiningTool(GameTestHelper h)throws Exception{
        try(var f=new Work(h,Mode.TOOL_INTAKE_CALLBACKS,Items.IRON_DOOR);var seller=TestHunters.unawakened(h)){
            seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));seller.state().golds=100;
            f.stock.setItem(0,ItemStack.EMPTY);
            long wallet=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player);
            long treasury=f.state.publicBalance(f.source.countryId()),money=f.state.totalGold(),escrow=f.project.escrow();
            var manager=f.level.getServer().getRecipeManager();var original=List.copyOf(manager.getRecipes());
            var key=ResourceLocation.parse(DOOR);var recipe=(CraftingRecipe)manager.byKey(key).orElseThrow().value();
            try{
                for(int stage=0;stage<3;stage++){
                    seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_PICKAXE));
                    boolean[] fired={false};int selected=stage;
                    var intercepted=new IntakeRecipe(recipe,selected,()->{
                        if(fired[0])return;fired[0]=true;
                        try{h.assertTrue((boolean)read(f.state,"reconstructionCommit"),"Native quote callbacks retain the reconstruction guard");}
                        catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                        h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                                "A native recipe callback cannot recursively acquire an intake quote");
                        var held=seller.player.getMainHandItem();held.setDamageValue(held.getMaxDamage());
                    });
                    var changed=new ArrayList<>(original);changed.removeIf(r->r.id().equals(key));changed.add(new RecipeHolder<>(key,intercepted));
                    manager.replaceRecipes(changed);
                    h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),"minecraft:iron_pickaxe",1,16).ok()&&fired[0]
                            &&seller.player.getMainHandItem().is(Items.IRON_PICKAXE)
                            &&seller.player.getMainHandItem().getDamageValue()==seller.player.getMainHandItem().getMaxDamage()
                            &&f.stock.isEmpty()&&f.furnace.isEmpty()
                            &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player)==wallet
                            &&f.state.publicBalance(f.source.countryId())==treasury&&f.state.totalGold()==money
                            &&f.project.escrow()==escrow&&f.state.municipalOreMask(f.source.id())==0
                            &&!(boolean)read(f.state,"reconstructionCommit"),
                            "A callback during matches, assembly or remainder lookup cannot replace the original offered components or spend funds");
                    f.intakeCallbackChecks++;
                }
            }finally{manager.replaceRecipes(original);}
            seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "After restoring the native recipe and a genuine new offer, the original finite demand remains available");
            f.passed=true;
        }
        h.succeed();
    }

    @GameTest(template="empty",batch=BATCH+"_tool_recovery_journey",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+4_801)
    public static void paidReplacementToolResumesOrdinaryMiningSmeltingAndDoorPickup(GameTestHelper h)throws Exception{
        var f=new Work(h,Mode.TOOL_RECOVERY_JOURNEY,Items.IRON_DOOR);
        try{
            try(var seller=TestHunters.unawakened(h)){
                seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));seller.state().golds=100;
                f.movedTool=f.stock.removeItem(0,1);f.stock.setChanged();
                h.assertTrue(f.movedTool.is(Items.IRON_PICKAXE)&&f.task(DOOR)==null,
                        "Declared loss removes the actual issued tool from workshop custody and blocks mining");
                var offered=new ItemStack(Items.IRON_PICKAXE);seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,offered);
                long wallet=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player),treasury=f.state.publicBalance(f.source.countryId());
                var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
                h.assertTrue(quote.available()&&quote.count()==1&&quote.total()==16
                        &&MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                        &&seller.player.getMainHandItem().isEmpty()&&ItemStack.matches(f.stock.getItem(0),new ItemStack(Items.IRON_PICKAXE))
                        &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player)==wallet+16
                        &&f.state.publicBalance(f.source.countryId())==treasury-16,
                        "The new physical offer enters workshop custody through one real treasury payment before ordinary work starts");
                f.toolPurchase=Map.of("item",quote.item(),"count",quote.count(),"payment",quote.total(),
                        "wallet_before",wallet,"wallet_after",com.nexshey.huntersociety.market.PlayerGuildFunds.balance(seller.player),
                        "treasury_before",treasury,"treasury_after",f.state.publicBalance(f.source.countryId()));
            }
            f.start(4_800);
        }catch(Exception|Error failure){f.close();throw failure;}
    }

    private static final class Work implements AutoCloseable {
        final GameTestHelper h;final Mode mode;final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;final CityLifeState state;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final Map<Integer,Long> miningStarted=new TreeMap<>();
        final List<Map<String,Object>> trace=new ArrayList<>();
        Map<String,Object> toolPurchase=Map.of();
        final long setupStarted=System.nanoTime();
        InfrastructurePlan plan;InfrastructurePlan.Facility source,target;
        CityLifeState.Civilian worker;CityLifeState.DevelopmentProject project;CityLifeState.Business company;
        List<DevelopmentBlueprint.Step> steps;BarrelBlockEntity stock;FurnaceBlockEntity furnace;
        Method select,operate,present;Villager body;TestHunters observer;ItemEntity foreign;
        List<RecipeHolder<?>> originalRecipes;Vec3 initial,previous;
        Consumer<BlockEvent.NeighborNotifyEvent> worldCallback;
        int prefix,oldCook,oldFinished,completedSmelts,authorizationCalls,intakeCallbackChecks,unavailableReservedIron,unavailableExtractedIron,changedDestination=-1;
        long started=-1,previousMask,money,escrow,workerGold,wages,supplierValue,cookingTicks,callbackTick=-1;
        double walked,largestStep;boolean joined,litObserved,callbackFired,nestedDenied,passed,closed;
        ItemStack movedTool=ItemStack.EMPTY;

        Work(GameTestHelper h,Mode mode,Item wanted)throws Exception{
            this.h=h;this.mode=mode;original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            try{
                state.density(0);
                var make=NativeSocietyCityDevelopmentGameTests.class.getDeclaredMethod("plan",int.class,int.class,String.class);make.setAccessible(true);
                int x=1_400_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),128)*256;
                int z=1_400_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),128)*256;
                plan=(InfrastructurePlan)make.invoke(null,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY);
                source=plan.repairSupplier().orElseThrow();target=plan.facility("f/0/0/shop/0").orElseThrow();
                buildOriginalGeometry();state.bind(plan.fingerprint());
                for(var facility:plan.facilities())if(!facility.municipalDevelopmentLot())
                    h.assertTrue(InfrastructureServer.isReady(level,facility.id())&&state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address()),
                            "Original intact native facilities retain the existing property and business owners");
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int bought=0;for(var person:state.civilians())if(bought<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))bought++;
                h.assertTrue(bought==16,"Existing funded resident purchases supply the original development admission threshold");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                h.assertTrue(state.employ(worker.id(),source.id()),"The original resident is employed by the actual public workshop");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));project=state.development();company=state.business(source.id());
                h.assertTrue(project!=null&&worker.id().equals(project.worker()),"Existing demand, utility and funding owners admit this project and engineer");
                steps=DevelopmentBlueprint.steps(target);while(prefix<steps.size()&&steps.get(prefix).item()!=wanted)prefix++;
                h.assertTrue(steps.size()==393&&prefix<steps.size(),"The original 393-step shop supplies the declared current material");
                long funded=state.totalGold();
                for(int i=0;i<prefix;i++)h.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared paid prefix uses only the original native construction writer");
                field(project,"cursor",prefix);field(project,"escrow",project.escrow()-prefix);field(company,"cash",company.cash()+prefix);
                h.assertTrue(state.totalGold()==funded&&InfrastructureGeneration.developmentClear(level,target,steps,prefix),"Declared completed work transfers existing escrow rather than creating funds");
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));furnace=(FurnaceBlockEntity)level.getBlockEntity(MunicipalOreYard.furnace(source));
                h.assertTrue(stock!=null&&furnace!=null&&furnace.isEmpty()&&stock.getItem(0).is(Items.IRON_PICKAXE)
                        &&ItemStack.matches(stock.getItem(0),new ItemStack(Items.IRON_PICKAXE))&&nonempty(stock)==1&&state.municipalOreMask(source.id())==0,
                        "Native original generation supplies exactly one issued plain pickaxe and no raw, fuel, ingot or finished stock");
                for(var cell:MunicipalOreYard.cells(source))h.assertTrue(level.getBlockState(cell.position()).is(cell.resource().block),"All forty-eight original finite source cells exist exactly once");
                var raw=Class.forName(RAW);select=raw.getDeclaredMethod("developmentTask",ServerLevel.class,CityLifeState.class,CityLifeState.DevelopmentProject.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class,String.class);select.setAccessible(true);
                operate=raw.getDeclaredMethod("developmentWork",ServerLevel.class,CityLifeState.class,CityLifeState.DevelopmentProject.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class,String.class);operate.setAccessible(true);
                present=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);present.setAccessible(true);
                if(mode!=Mode.GATES&&mode!=Mode.TOOL_REPLACEMENT_GATES&&mode!=Mode.TOOL_INTAKE_CALLBACKS){
                    observer=TestHunters.unawakened(h);observer.player.setPos(Vec3.atBottomCenterOf(source.entrance().north(3)));level.addNewPlayer(observer.player);original.registerPlayer(observer.player);
                }
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void buildOriginalGeometry(){
            for(var facility:plan.facilities()){
                var box=facility.footprint();
                for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)chunks.add(ChunkPos.asLong(x,z));
            }
            var box=source.footprint();
            for(int x=Math.floorDiv(box.minX(),16)-1;x<=Math.floorDiv(box.maxX(),16)+1;x++)for(int z=Math.floorDiv(box.minZ(),16)-1;z<=Math.floorDiv(box.maxZ(),16)+1;z++)chunks.add(ChunkPos.asLong(x,z));
            var saved=InfrastructureSavedData.create(plan);
            for(long key:chunks){
                var position=new ChunkPos(key);if(!level.getForcedChunks().contains(key)){level.setChunkForced(position.x,position.z,true);forced.add(key);}
                var chunk=RoadFurnitureGameTests.chunk(level,position);InfrastructureGeneration.build(chunk,plan);
                for(var facility:plan.atChunk(position.x,position.z)){
                    var f=facility.footprint();
                    for(int x=Math.max(f.minX(),position.getMinBlockX());x<=Math.min(f.maxX(),position.getMaxBlockX());x++)
                        for(int z=Math.max(f.minZ(),position.getMinBlockZ());z<=Math.min(f.maxZ(),position.getMaxBlockZ());z++)for(int y=70;y<=facility.maximumY();y++){
                            var at=new BlockPos(x,y,z);level.setBlock(at,chunk.getBlockState(at),2);
                            var authored=chunk.getBlockEntity(at);var live=level.getBlockEntity(at);
                            if(authored!=null&&live!=null)live.loadWithComponents(authored.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
                        }
                }
                if(plan.reservesChunk(position.x,position.z))saved.markComplete(position.x,position.z);
            }
            original.active.put(level,saved);
        }
        void start(int budget){
            NativeFixtureReadiness.run(h,"development_raw_"+mode.name().toLowerCase(Locale.ROOT),
                    ()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)
                            &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())&&original.data.isWorldAgeInitialized(),
                    budget,()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        Object task(String product)throws ReflectiveOperationException{return select.invoke(null,level,state,project,source,worker,product);}
        boolean work()throws ReflectiveOperationException{return work(DOOR);}
        boolean work(String product)throws ReflectiveOperationException{return (boolean)operate.invoke(null,level,state,project,source,worker,product);}
        int cargo()throws ReflectiveOperationException{return (int)read(project,"cargoCount");}
        private boolean journey(){return mode==Mode.JOURNEY||mode==Mode.TOOL_RECOVERY_JOURNEY;}
        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"One actual original engineer body can be published");
                body.setUUID(worker.id());body.setPersistenceRequired();initial=Vec3.atBottomCenterOf(source.entrance());previous=initial;body.setPos(initial);
                h.assertTrue(level.addFreshEntity(body),"Only this initial setup chooses the native entrance pose");return;
            }
            h.assertTrue(level.getEntity(worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity(),
                    "The same original body retains ordinary native AI, gravity and movement");
            double distance=body.position().distanceTo(previous);walked+=distance;largestStep=Math.max(largestStep,distance);previous=body.position();
            h.assertTrue(distance<=1.5,"Every post-spawn movement is a bounded native physics step");
            if(!joined){
                if(!body.onGround())return;
                money=state.totalGold();escrow=project.escrow();workerGold=worker.gold();wages=company.totalWages();supplierValue=providerValue();
                started=level.getGameTime();joined=true;
                if(!journey())installCallback();
                state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                capture("joined");return;
            }
            h.assertTrue(state.development()==project&&worker.id().equals(project.worker())&&project.cursor()==prefix&&project.escrow()==escrow
                    &&project.repairIndex()==-1&&state.totalGold()==money&&worker.gold()==workerGold&&company.totalWages()==wages&&providerValue()==supplierValue,
                    "Raw work, crafting and collection preserve original project funding, paid cursor, wages and accounts");
            h.assertTrue(!(boolean)read(state,"reconstructionCommit"),"Ordinary work always releases the shared reconstruction guard");
            observeMining();observeCooking();
            if(callbackFired){verifyCallback();return;}
            verifyFiniteCustody();
            if((level.getGameTime()-started)%20==0)capture("ordinary");
            if(cargo()==0)return;
            h.assertTrue(journey()&&read(project,"cargoItem").equals(DOOR)&&cargo()+count(stock,Items.IRON_DOOR)==3
                    &&count(stock,Items.IRON_INGOT)==0&&count(stock,Items.RAW_IRON)==0&&furnace.getItem(0).isEmpty()&&furnace.getItem(2).isEmpty()
                    &&Long.bitCount(state.municipalOreMask(source.id())&mask(MunicipalOreYard.Resource.IRON))==6&&completedSmelts==6&&cookingTicks>=1_200
                    &&Long.bitCount(state.municipalOreMask(source.id())&mask(MunicipalOreYard.Resource.COAL))>0&&litObserved
                    &&walked>10&&(boolean)present.invoke(null,level,body,source,MunicipalRepairSupply.locker(source)),
                    "Six actually mined and natively smelted iron inputs produce all three native doors before one separate attended original pickup");
            var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state));var saved=loaded.development();
            h.assertTrue(saved!=null&&saved.cursor()==prefix&&saved.escrow()==escrow&&(int)read(saved,"cargoCount")==cargo()
                    &&read(saved,"cargoItem").equals(DOOR)&&loaded.municipalOreMask(source.id())==state.municipalOreMask(source.id())
                    &&InfrastructureGeneration.developmentClear(level,target,steps,prefix)&&!InfrastructureServer.isReady(level,target.id()),
                    "The existing owner codec retains exact finite receipts and collected cargo without unearned construction or commissioning");
            capture("pickup");passed=true;close();h.succeed();
        }
        private void observeMining()throws ReflectiveOperationException{
            var field=Class.forName(RAW).getDeclaredField("WORK");field.setAccessible(true);
            // Attendance belongs to this exact supplier within the level;
            // another site's current mining record cannot witness our work.
            var sources=(Map<?,?>)((Map<?,?>)field.get(null)).get(level);
            var progress=sources==null?null:sources.get(source.id());
            if(progress!=null){
                h.assertTrue(component(progress,"demand")==project&&worker.id().equals(component(progress,"worker")),
                        "The original supplier's mining observation belongs to this exact funded project and engineer");
                int cell=(int)component(progress,"cell");var work=component(progress,"progress");
                long last=(long)component(work,"last");int ticks=(int)component(work,"ticks");
                miningStarted.putIfAbsent(cell,last-ticks);
                h.assertTrue(ticks>=0&&ticks<60&&last<=level.getGameTime(),"Ephemeral mining progress records only observed native world ticks");
            }
            long current=state.municipalOreMask(source.id()),added=current&~previousMask;
            h.assertTrue((current&previousMask)==previousMask,"Original extracted-cell receipts never reset during work");
            for(var cell:MunicipalOreYard.cells(source))if((added&(1L<<cell.index()))!=0){
                Long began=miningStarted.get(cell.index());
                h.assertTrue(began!=null&&level.getGameTime()-began>=60&&level.getBlockState(cell.position()).isAir(),
                        "Each original cell waits for at least sixty observed native ticks before actual extraction");capture("mined_"+cell.index());
            }
            previousMask=current;
        }
        private void observeCooking()throws ReflectiveOperationException{
            var tag=furnace.saveWithFullMetadata(level.registryAccess());int cook=tag.getInt("CookTime"),total=tag.getInt("CookTimeTotal");
            if(tag.getInt("BurnTime")>0)litObserved=true;
            int finished=count(stock,Items.IRON_INGOT)+count(furnace,Items.IRON_INGOT)+2*(count(stock,Items.IRON_DOOR)+cargo())
                    +(foreign!=null&&foreign.getItem().is(Items.IRON_INGOT)?foreign.getItem().getCount():0)+unavailableReservedIron;
            // A declared destination callback can invalidate one already
            // reserved native output; it earns no replacement or progress.
            int delta=finished-oldFinished;
            if(delta>0){h.assertTrue(delta==1&&total==200,"Each native smelt completes exactly one original iron recipe");completedSmelts+=delta;cookingTicks+=200-oldCook+cook;}
            else if(cook>oldCook)cookingTicks+=cook-oldCook;
            h.assertTrue(cook>=0&&cook<200&&cookingTicks<=Math.max(0,level.getGameTime()-started),
                    "Observed furnace cooking cannot exceed actual elapsed native world ticks");
            oldCook=cook;oldFinished=finished;
        }
        private void verifyFiniteCustody()throws ReflectiveOperationException{
            long receipt=state.municipalOreMask(source.id());int iron=Long.bitCount(receipt&mask(MunicipalOreYard.Resource.IRON));
            int coal=Long.bitCount(receipt&mask(MunicipalOreYard.Resource.COAL));
            h.assertTrue((receipt&~(mask(MunicipalOreYard.Resource.IRON)|mask(MunicipalOreYard.Resource.COAL)))==0&&iron<=6&&coal<=12,
                    "Current iron demand never extracts unrelated original redstone or copper cells or an extra finished batch");
            for(var cell:MunicipalOreYard.cells(source))h.assertTrue((receipt&(1L<<cell.index()))==0
                            ?level.getBlockState(cell.position()).is(cell.resource().block):level.getBlockState(cell.position()).isAir(),
                    "Native source geometry exactly matches the original finite extraction receipt");
            h.assertTrue(count(stock,Items.IRON_PICKAXE)==1&&stock.getItem(0).is(Items.IRON_PICKAXE)&&stock.getItem(0).getDamageValue()==iron+coal,
                    "The one workshop tool loses exactly one native durability per extracted cell");
            h.assertTrue(count(stock,Items.RAW_IRON)+count(furnace,Items.RAW_IRON)+oldFinished==iron,
                    "Every mined iron remains exactly once as actual raw stock, a native ingot or material in an actual crafted door");
            h.assertTrue(count(stock,Items.COAL)+count(furnace,Items.COAL)<=coal,"Only actually extracted coal can remain as original furnace fuel or supplier stock");
        }
        private void installCallback(){
            if(mode==Mode.WORLD_CALLBACK){
                var ore=MunicipalOreYard.cells(source).get(MunicipalOreYard.PER_KIND).position();
                worldCallback=event->{
                    if(event.getLevel()!=level||!event.getPos().equals(ore)||!level.getBlockState(ore).isAir())return;
                    try{callback();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                };
                NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,worldCallback);return;
            }
            var manager=level.getServer().getRecipeManager();originalRecipes=List.copyOf(manager.getRecipes());var key=ResourceLocation.parse(DOOR);
            var nativeRecipe=(CraftingRecipe)manager.byKey(key).orElseThrow().value();
            var replacement=new InterceptedRecipe(nativeRecipe,()->{try{callback();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}});
            var all=new ArrayList<>(originalRecipes);all.removeIf(r->r.id().equals(key));all.add(new RecipeHolder<>(key,replacement));manager.replaceRecipes(all);
        }
        private void callback()throws ReflectiveOperationException{
            if(callbackFired)return;
            boolean extraction=inside("extract"),transfer=inside("machineTransfer");
            if(mode==Mode.TOOL_CALLBACK||mode==Mode.WORLD_CALLBACK){if(!extraction)return;}
            else{
                if(!transfer)return;
                // Count only authorizations for collection of the first real
                // cooked output. The third runs after its source reservation.
                if(authorizationCalls==0&&!furnace.getItem(2).is(Items.IRON_INGOT))return;
                authorizationCalls++;
                if(authorizationCalls!=(mode==Mode.OUTPUT_CALLBACK?2:3))return;
            }
            h.assertTrue((boolean)read(state,"reconstructionCommit"),"A live native callback runs inside the existing reconstruction guard");
            nestedDenied=!work();h.assertTrue(nestedDenied,"The same callback cannot recursively enter raw development work");
            callbackFired=true;callbackTick=level.getGameTime();
            if(mode==Mode.DEMAND_CALLBACK){
                field(project,"cargoReturn",true);
            }else if(mode==Mode.OUTPUT_CALLBACK){
                var moved=furnace.removeItem(2,64);furnace.setChanged();
                h.assertTrue(moved.is(Items.IRON_INGOT)&&moved.getCount()==1,"Only the first actually cooked native ingot changes owner in this callback");
                foreign=new ItemEntity(level,body.getX(),body.getY()+1,body.getZ(),moved);foreign.setPickUpDelay(32_767);
                h.assertTrue(level.addFreshEntity(foreign),"The removed source output enters one separate actual native item owner");
            }else{
                int slot=firstSlot(stock,Items.IRON_PICKAXE);movedTool=stock.removeItem(slot,1);stock.setChanged();
                h.assertTrue(movedTool.is(Items.IRON_PICKAXE)&&movedTool.getCount()==1,"The callback moves the actual borrowed tool rather than creating an item");
                if(mode==Mode.TOOL_CALLBACK||mode==Mode.WORLD_CALLBACK){
                    foreign=new ItemEntity(level,body.getX(),body.getY()+1,body.getZ(),movedTool);foreign.setPickUpDelay(32_767);
                    h.assertTrue(level.addFreshEntity(foreign),"The original tool enters one separate actual native item owner");
                    if(mode==Mode.WORLD_CALLBACK)unavailableExtractedIron=1;
                }else{
                    changedDestination=1;
                    h.assertTrue(stock.getItem(changedDestination).isEmpty()&&furnace.getItem(2).isEmpty(),"The first real ingot is already reserved and its original empty destination has not been written");
                    stock.setItem(changedDestination,movedTool);stock.setChanged();unavailableReservedIron=1;
                }
            }
        }
        private void verifyCallback()throws ReflectiveOperationException{
            h.assertTrue(nestedDenied&&cargo()==0&&count(stock,Items.IRON_DOOR)==0&&project.cursor()==prefix&&project.escrow()==escrow,
                    "A normal-return native callback earns no batch, pickup, construction or payment");
            if(mode==Mode.OUTPUT_CALLBACK){
                h.assertTrue(completedSmelts==1&&cookingTicks>=200&&foreign!=null&&level.getEntity(foreign.getUUID())==foreign
                        &&foreign.getItem().is(Items.IRON_INGOT)&&foreign.getItem().getCount()==1
                        &&count(stock,Items.IRON_INGOT)==0&&furnace.getItem(2).isEmpty(),
                        "Authorization after a snapshot cannot recreate the ingot already transferred into another native owner");
            }else if(mode==Mode.DEMAND_CALLBACK){
                h.assertTrue((boolean)read(project,"cargoReturn")&&completedSmelts==1&&cookingTicks>=200
                        &&count(stock,Items.IRON_INGOT)==0&&furnace.getItem(2).is(Items.IRON_INGOT)&&furnace.getItem(2).getCount()==1,
                        "A recipe callback invalidating current demand after reservation refunds the exact unchanged native source and publishes no unauthorized output");
            }else if(mode==Mode.TOOL_CALLBACK||mode==Mode.WORLD_CALLBACK){
                long spent=mode==Mode.WORLD_CALLBACK?1L<<MunicipalOreYard.PER_KIND:0;
                var ore=MunicipalOreYard.cells(source).get(MunicipalOreYard.PER_KIND).position();
                h.assertTrue(state.municipalOreMask(source.id())==spent&&count(stock,Items.IRON_PICKAXE)==0&&foreign!=null
                        &&level.getEntity(foreign.getUUID())==foreign
                        &&ItemStack.matches(foreign.getItem(),movedTool)&&movedTool.getDamageValue()==0
                        &&count(stock,Items.RAW_IRON)==0&&furnace.isEmpty()&&miningStarted.containsKey(MunicipalOreYard.PER_KIND)
                        &&callbackTick-miningStarted.get(MunicipalOreYard.PER_KIND)>=60,
                        "After actual mining ticks, a native callback cannot recreate a moved borrowed tool or publish loot from its stale inventory");
                h.assertTrue(mode==Mode.WORLD_CALLBACK?level.getBlockState(ore).isAir()&&unavailableExtractedIron==1
                                :level.getBlockState(ore).is(MunicipalOreYard.Resource.IRON.block)&&unavailableExtractedIron==0,
                        "Pre-write cancellation preserves original ore; a completed native removal stays spent without a replacement item or invented refund");
            }else{
                h.assertTrue(count(stock,Items.IRON_PICKAXE)==1&&ItemStack.matches(stock.getItem(changedDestination),movedTool)
                        &&stock.getItem(0).isEmpty()&&count(stock,Items.IRON_INGOT)==0&&furnace.getItem(2).isEmpty()
                        &&Long.bitCount(state.municipalOreMask(source.id())&mask(MunicipalOreYard.Resource.IRON))==1
                        &&unavailableReservedIron==1&&completedSmelts==1&&cookingTicks>=200,
                        "Post-reservation authorization retains the moved tool and leaves one reserved ingot unavailable; it neither overwrites foreign stock nor claims atomic recovery");
            }
            capture("callback_retained");passed=true;close();h.succeed();
        }
        private long providerValue(){return company.cash()+company.totalWages()+company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        private void capture(String event)throws ReflectiveOperationException{
            var row=new LinkedHashMap<String,Object>();row.put("event",event);row.put("tick",level.getGameTime());row.put("mask",state.municipalOreMask(source.id()));
            row.put("body",body==null?List.of():List.of(body.getX(),body.getY(),body.getZ()));row.put("cargo",cargo());row.put("cursor",project.cursor());
            row.put("barrel",describe(stock));row.put("furnace",describe(furnace));row.put("cook_ticks",cookingTicks);row.put("smelts",completedSmelts);
            row.put("native_cook",furnace.saveWithFullMetadata(level.registryAccess()).getInt("CookTime"));row.put("mining_start",new TreeMap<>(miningStarted));trace.add(row);
        }
        private String diagnostics(){
            return NativeFixtureReadiness.describe(level,chunks,source==null?81:source.groundY()+1,setupStarted)+"/mode="+mode
                    +"/body="+(body==null?"absent":body.position())+"/path="+(body==null?"absent":body.getNavigation().getPath())
                    +"/mask="+(source==null?-1:state.municipalOreMask(source.id()))+"/barrel="+describe(stock)+"/furnace="+describe(furnace)
                    +"/foreign="+(foreign==null?"none":foreign.getItem())+"/smelts="+completedSmelts+"/cookTicks="+cookingTicks
                    +"/walked="+walked+"/largestStep="+largestStep+"/callback="+callbackFired;
        }
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException receiptFailure=null;
            try{
                var receipt=new LinkedHashMap<String,Object>();receipt.put("passed",passed);receipt.put("mode",mode.name());receipt.put("paid_prefix",prefix);
                receipt.put("scope",mode==Mode.TOOL_RECOVERY_JOURNEY
                        ?"Original finite yard and paid shop prefix; declared missing issued tool, one paid external replacement, ordinary native mining/smelting/crafting and first pickup."
                        :mode==Mode.TOOL_REPLACEMENT_GATES||mode==Mode.TOOL_INTAKE_CALLBACKS
                            ?"Original finite yard and paid shop prefix; synchronous paid tool intake admission or native recipe callback denials only."
                            :"Original generated finite ore yard and issued tool; declared paid shop prefix; real native ticks, ordinary worker and first pickup or bounded callback interruption only.");
                receipt.put("tool_purchase",toolPurchase);receipt.put("intake_callback_checks",intakeCallbackChecks);
                receipt.put("diagnostic",diagnostics());receipt.put("started",started);receipt.put("callback_tick",callbackTick);receipt.put("authorization_calls",authorizationCalls);
                receipt.put("nested_denied",nestedDenied);receipt.put("native_fuel_observed",litObserved);
                receipt.put("foreign_item",foreign==null?Map.of("present",false):Map.of("present",level.getEntity(foreign.getUUID())==foreign,
                        "uuid",foreign.getUUID().toString(),"stack",foreign.getItem().toString(),"damage",foreign.getItem().getDamageValue()));
                receipt.put("unavailable_reserved_iron",unavailableReservedIron);receipt.put("unavailable_extracted_iron",unavailableExtractedIron);receipt.put("trace",trace);
                var folder=java.nio.file.Path.of("development-journey-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("raw-development-"+mode.name().toLowerCase(Locale.ROOT)+"-"+prefix+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(receipt));
            }catch(Exception failure){
                com.mojang.logging.LogUtils.getLogger().error("Could not preserve raw development component receipt",failure);
                if(passed)receiptFailure=new IllegalStateException("Completed raw development component requires its original receipt",failure);
            }
            finally{
                if(originalRecipes!=null)level.getServer().getRecipeManager().replaceRecipes(originalRecipes);
                if(worldCallback!=null)NeoForge.EVENT_BUS.unregister(worldCallback);
                if(body!=null)body.discard();if(foreign!=null)foreign.discard();if(observer!=null)observer.close();
                for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);original.close();
            }
            if(receiptFailure!=null)throw receiptFailure;
        }
    }
    private static final class IntakeRecipe implements CraftingRecipe {
        final CraftingRecipe nativeRecipe;final int stage;final Runnable callback;
        IntakeRecipe(CraftingRecipe nativeRecipe,int stage,Runnable callback){this.nativeRecipe=nativeRecipe;this.stage=stage;this.callback=callback;}
        @Override public boolean matches(CraftingInput input,Level level){if(stage==0)callback.run();return nativeRecipe.matches(input,level);}
        @Override public ItemStack assemble(CraftingInput input,HolderLookup.Provider registry){if(stage==1)callback.run();return nativeRecipe.assemble(input,registry);}
        @Override public boolean canCraftInDimensions(int width,int height){return nativeRecipe.canCraftInDimensions(width,height);}
        @Override public ItemStack getResultItem(HolderLookup.Provider registry){return nativeRecipe.getResultItem(registry);}
        @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput input){if(stage==2)callback.run();return nativeRecipe.getRemainingItems(input);}
        @Override public RecipeSerializer<?> getSerializer(){return nativeRecipe.getSerializer();}
        @Override public CraftingBookCategory category(){return nativeRecipe.category();}
    }
    private static final class InterceptedRecipe implements CraftingRecipe {
        final CraftingRecipe nativeRecipe;final Runnable callback;
        InterceptedRecipe(CraftingRecipe nativeRecipe,Runnable callback){this.nativeRecipe=nativeRecipe;this.callback=callback;}
        @Override public boolean matches(CraftingInput input,Level level){callback.run();return nativeRecipe.matches(input,level);}
        @Override public ItemStack assemble(CraftingInput input,HolderLookup.Provider registry){return nativeRecipe.assemble(input,registry);}
        @Override public boolean canCraftInDimensions(int width,int height){return nativeRecipe.canCraftInDimensions(width,height);}
        @Override public ItemStack getResultItem(HolderLookup.Provider registry){return nativeRecipe.getResultItem(registry);}
        @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput input){return nativeRecipe.getRemainingItems(input);}
        @Override public RecipeSerializer<?> getSerializer(){return nativeRecipe.getSerializer();}
        @Override public CraftingBookCategory category(){return nativeRecipe.category();}
    }
    private static boolean inside(String method){return StackWalker.getInstance().walk(frames->frames.anyMatch(f->f.getClassName().equals(RAW)&&f.getMethodName().equals(method)));}
    private static long mask(MunicipalOreYard.Resource resource){return ((1L<<MunicipalOreYard.PER_KIND)-1)<<(resource.ordinal()*MunicipalOreYard.PER_KIND);}
    private static int firstSlot(Container inventory,Item item){for(int i=0;i<inventory.getContainerSize();i++)if(inventory.getItem(i).is(item))return i;return -1;}
    private static int count(Container inventory,Item item){int result=0;for(int i=0;i<inventory.getContainerSize();i++)if(inventory.getItem(i).is(item))result+=inventory.getItem(i).getCount();return result;}
    private static int nonempty(Container inventory){int result=0;for(int i=0;i<inventory.getContainerSize();i++)if(!inventory.getItem(i).isEmpty())result++;return result;}
    private static List<String> describe(Container inventory){if(inventory==null)return List.of();var result=new ArrayList<String>();for(int i=0;i<inventory.getContainerSize();i++)if(!inventory.getItem(i).isEmpty())result.add(i+":"+inventory.getItem(i));return result;}
    private static Object component(Object value,String name)throws ReflectiveOperationException{var m=value.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(value);}
    private static Object read(Object value,String name)throws ReflectiveOperationException{var f=value.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(value);}
    private static void field(Object value,String name,Object replacement)throws ReflectiveOperationException{var f=value.getClass().getDeclaredField(name);f.setAccessible(true);f.set(value,replacement);}
}
