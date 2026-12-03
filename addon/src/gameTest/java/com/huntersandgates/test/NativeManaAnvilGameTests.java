package com.huntersandgates.test;

import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import static com.huntersandgates.test.NativeForgePowerGameTests.*;

/**
 * Real placed native two-slot Mana Anvil, actual pattern/mode changes, real
 * fuel and physical timed output. Each intermediate is collected from the
 * native output slot and becomes the next stage's input.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeManaAnvilGameTests {
    private static final List<String> RECIPE_ORDER=List.of(
        "huntersgates:forgeworks/shaping/argentite_sword_blade",
        "huntersgates:forgeworks/argentite_sword",
        "huntersgates:forgeworks/shaping/argentite_dagger_blade",
        "huntersgates:forgeworks/argentite_dagger",
        "huntersgates:forgeworks/shaping/mithril_chestplate_blank",
        "huntersgates:forgeworks/preparation/runefrost_lining",
        "huntersgates:forgeworks/runefrost_chestplate");
    private static String mode(BlockEntity station){
        try{return ((Enum<?>)station.getClass().getMethod("mode").invoke(station)).name();}
        catch(ReflectiveOperationException e){throw new IllegalStateException("Native Mana Anvil mode API",e);}
    }

    private static boolean flag(Object owner,String name){
        try{return (Boolean)owner.getClass().getMethod(name).invoke(owner);}
        catch(ReflectiveOperationException e){throw new IllegalStateException("Audited native boolean API: "+name,e);}
    }

    // Read only: resolve the *actual physical inventory* with the pinned donor
    // recipe and report whether the same recipe is visible in its native cache.
    // This never assembles a result, ticks a machine, or writes a donor field.
    @SuppressWarnings("unchecked")
    private static String inspectRecipe(GameTestHelper helper,IItemHandler inventory,int patternSlot,
            NativeTwoSlotRecipeChecks.Stage stage){
        try{
            var level=helper.getLevel();
            var recipe=(Recipe<RecipeInput>)level.getRecipeManager().byKey(ResourceLocation.parse(stage.recipe()))
                .orElseThrow().value();
            var inputType=Class.forName("net.slrforge.recipe.StationRecipeInput");
            var input=(RecipeInput)inputType.getConstructor(List.class,ItemStack.class)
                .newInstance(List.of(inventory.getStackInSlot(0).copy(),inventory.getStackInSlot(1).copy()),
                    inventory.getStackInSlot(patternSlot).copy());
            boolean matches=recipe.matches(input,level);
            var resolve=(int[])recipe.getClass().getMethod("resolve",inputType).invoke(recipe,input);
            var cache=(List<?>)Class.forName("net.slrforge.util.StationRecipes")
                .getMethod("of",Level.class,RecipeType.class).invoke(null,level,recipe.getType());
            var matchingOutputs=new ArrayList<String>();
            for(var candidate:cache){
                var nativeRecipe=(Recipe<RecipeInput>)candidate;
                if(nativeRecipe.matches(input,level)){
                    matchingOutputs.add(nativeRecipe.getResultItem(level.registryAccess()).toString());
                }
            }
            String details="recipe="+stage.recipe()+", matches="+matches+", resolved="+Arrays.toString(resolve)
                +", nativeCacheSize="+cache.size()+", cacheContainsRecipe="+cache.contains(recipe)
                +", matchingOutputs="+matchingOutputs;
            helper.assertTrue(matches,"Actual station stacks must match the exact registered recipe: "+details);
            return details;
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Audited native recipe inspection API",e);}
    }

    private static final class Fixture {
        final GameTestHelper helper;
        final TestHunters actor;
        final BlockEntity station,pylon;
        final BlockPos fuelPos;
        final AbstractContainerMenu menu;
        final IItemHandler inventory;
        final int output,patternSlot;
        final Map<String,ItemStack> components=new LinkedHashMap<>();
        final List<NativeTwoSlotRecipeChecks.Stage> stages;
        final Set<String> expectedFinished;
        // The donor decides the yield of a real crystal; do not assume one
        // crystal covers an entire multi-stage route or write its mana fields.
        private static final int MAX_FUEL_CRYSTALS=9;
        BooleanSupplier fuelConsumed;
        int fuelCount,storedBeforeFuel;
        int initialMana,previousMana,charged;
        long started;
        int totalCost,peakProgress,peakMaxProgress;
        boolean observedCanCraft;
        String recipeInspection;
        com.huntersandgates.equipment.NativeStationWorkPlan.Plan workPlan;
        ItemStack pattern=ItemStack.EMPTY;

        Fixture(GameTestHelper helper,TestHunters actor,BlockEntity station,
                BlockPos fuelPos,List<NativeTwoSlotRecipeChecks.Stage> stages,Set<String> expectedFinished)throws Exception{
            this.helper=helper;this.actor=actor;this.station=station;this.stages=stages;
            this.expectedFinished=Set.copyOf(expectedFinished);
            this.fuelPos=fuelPos;
            pylon=helper.getLevel().getBlockEntity(fuelPos);
            helper.assertTrue(Class.forName("net.slrforge.block.entity.ManaPylonTileEntity").isInstance(pylon),
                "Actual adjacent native Mana Pylon controller");
            helper.assertTrue(integer(pylon,"storedMana")==0,"Physical pylon starts empty");
            inventory=stationInventory(station);
            menu=menu(helper,actor.player,station.getBlockPos(),1);
            output=integer(station,"outputSlot");patternSlot=integer(station,"patternSlot");
            helper.assertTrue(integer(station,"inputSlots")==2,"Actual native Anvil has exactly two input slots");
            helper.assertTrue(inventory!=null&&output>=2&&output<inventory.getSlots()
                &&patternSlot>=2&&patternSlot<inventory.getSlots()&&patternSlot!=output,"Real separate native pattern and output slots");
            helper.assertTrue(integer(menu,"mana")==0,"Native Mana Anvil initially unpowered");
            // Seed only real raw ingredients. No finished intermediate appears
            // here. The stage output must supply each subsequent component.
            var produced=new HashSet<String>();
            for(var stage:stages){
                for(String id:stage.inputs())if(!produced.contains(id)){
                    var existing=components.get(id);
                    if(existing==null)components.put(id,stack(helper,id));
                    else existing.grow(1);
                }
                produced.add(stage.output());
                totalCost+=stage.mana();
            }
            feedNextCrystal();
        }
        void feedNextCrystal(){
            helper.assertTrue(fuelCount<MAX_FUEL_CRYSTALS,
                "Bounded native fuel budget exhausted: count="+fuelCount+", stored="+integer(pylon,"storedMana")
                +", available="+integer(menu,"mana")+", required="+totalCost);
            storedBeforeFuel=integer(pylon,"storedMana");
            fuelConsumed=feedPylon(helper,actor.player,fuelPos);
            fuelCount++;
        }
        void ensureReady(){
            int stored=integer(pylon,"storedMana"),available=integer(menu,"mana");
            boolean consumed=fuelConsumed.getAsBoolean();
            String details=" [fuel="+fuelCount+", consumed="+consumed+", before="+storedBeforeFuel
                +", stored="+stored+", available="+available+", capacity="+integer(menu,"manaCapacity")
                +", required="+totalCost+"]";
            helper.assertTrue(consumed,"Wait for actual native pylon fuel absorption"+details);
            helper.assertTrue(stored>storedBeforeFuel,"Actual crystal must increase physical stored mana"+details);
            helper.assertTrue(available==stored,"Isolated native anvil must see its adjacent pylon's mana"+details);
            if(available<totalCost){
                feedNextCrystal();
                helper.assertTrue(false,"Wait for another real native crystal; previous fuel was insufficient"+details);
            }
        }
        void begin(){
            initialMana=integer(menu,"mana");previousMana=initialMana;
            helper.assertTrue(initialMana>=totalCost&&initialMana==integer(pylon,"storedMana")
                &&fuelConsumed.getAsBoolean(),"Record actual charged network without pending fuel");
        }
        void start(NativeTwoSlotRecipeChecks.Stage stage){
            String target=stage.pattern()==null?"ASSEMBLY":"SHAPING";
            helper.assertTrue(inventory.getStackInSlot(0).isEmpty()&&inventory.getStackInSlot(1).isEmpty()
                &&inventory.getStackInSlot(output).isEmpty()&&inventory.getStackInSlot(patternSlot).isEmpty(),
                "No residual input/output before next stage");
            if(!target.equals(mode(station))){
                helper.assertTrue(menu.clickMenuButton(actor.player,0),"Actual native mode-cycle button");
            }
            helper.assertTrue(target.equals(mode(station)),"Correct physical native mode: "+target);
            // Mode changes may affect slot exposure; physical layout stays fixed.
            helper.assertTrue(integer(station,"inputSlots")==2&&integer(station,"outputSlot")==output
                &&integer(station,"patternSlot")==patternSlot,"Native slot layout after mode change");
            var counts=new LinkedHashMap<String,Integer>();
            for(String id:stage.inputs())counts.merge(id,1,Integer::sum);
            helper.assertTrue(counts.size()<=2,"Physical stage fits two stack types");
            // Exercise production admission against the real native station,
            // not a replacement inventory or synthetic mana value. Keep all
            // original physical route assertions for donor control recipes too.
            workPlan=null;
            if(stage.recipe().startsWith("huntersgates:forgeworks/")){
                var patternStack=stage.pattern()==null?ItemStack.EMPTY:stack(helper,stage.pattern());
                var stock=components.values().stream().map(ItemStack::copy).toList();
                var planned=com.huntersandgates.equipment.NativeStationWorkPlan.plan(helper.getLevel(),
                    ResourceLocation.parse(stage.recipe()),stock,patternStack);
                helper.assertTrue(planned.isPresent(),"Reviewed native planner admits exact physical recipe "+stage.recipe());
                workPlan=planned.get();
                int manaBefore=integer(pylon,"storedMana");
                var reasons=new ArrayList<String>();
                var inspected=com.huntersandgates.equipment.NativeAnvilWorksite.inspect(helper.getLevel(),
                    station.getBlockPos(),workPlan,reasons::add);
                helper.assertTrue(inspected.isPresent(),"Native worksite admission for "+stage.recipe()+": "+reasons);
                var observation=inspected.get();
                helper.assertTrue(observation.station().equals(station.getBlockPos())
                    &&observation.pylon().equals(pylon.getBlockPos())&&observation.mode().equals(target)
                    &&observation.outputSlot()==output&&observation.patternSlot()==patternSlot
                    &&observation.storedPylonMana()==manaBefore&&integer(pylon,"storedMana")==manaBefore,
                    "Production admission observes actual station identity, mode, slots and pylon without spending mana");
                for(int i=0;i<inventory.getSlots();i++)helper.assertTrue(inventory.getStackInSlot(i).isEmpty(),
                    "Simulated native admission does not insert any item");
                helper.assertTrue(com.huntersandgates.equipment.NativeAnvilWorksite.inspect(helper.getLevel(),
                    pylon.getBlockPos(),workPlan).isEmpty(),"Pylon cannot masquerade as native anvil");
            }
            int slot=0;
            for(var required:counts.entrySet()){
                var available=components.get(required.getKey());
                helper.assertTrue(available!=null&&available.getCount()>=required.getValue(),
                    "Stage must consume actual previous output or seeded raw ingredient: "+required.getKey());
                var input=available.copy();input.setCount(required.getValue());available.shrink(required.getValue());
                insert(helper,inventory,slot++,input);
            }
            pattern=ItemStack.EMPTY;
            if(stage.pattern()!=null){
                pattern=stack(helper,stage.pattern());
                insert(helper,inventory,patternSlot,pattern);
            }
            if(workPlan!=null)helper.assertTrue(com.huntersandgates.equipment.NativeAnvilWorksite.inspect(
                helper.getLevel(),station.getBlockPos(),workPlan).isEmpty(),"Occupied physical station cannot admit another job");
            previousMana=integer(menu,"mana");
            helper.assertTrue(previousMana>=stage.mana(),"Enough actual network mana for current stage");
            started=helper.getLevel().getGameTime();
            peakProgress=0;peakMaxProgress=0;observedCanCraft=false;
            recipeInspection=inspectRecipe(helper,inventory,patternSlot,stage);
        }
        void awaitOutput(NativeTwoSlotRecipeChecks.Stage stage){
            int progress=integer(menu,"progress"),maxProgress=integer(menu,"maxProgress");
            peakProgress=Math.max(peakProgress,progress);
            peakMaxProgress=Math.max(peakMaxProgress,maxProgress);
            observedCanCraft|=flag(menu,"canCraft");
            String details=" ["+recipeInspection+", mode="+mode(station)+", usesPattern="+flag(station,"usesPattern")
                +", manual="+flag(menu,"isManual")+", elapsed="+(helper.getLevel().getGameTime()-started)
                +", progress="+progress+"/"+maxProgress+", peak="+peakProgress+"/"+peakMaxProgress
                +", everCanCraft="+observedCanCraft+", mana="+integer(menu,"mana")+", pylon="+integer(pylon,"storedMana")
                +", startMana="+previousMana+", input0="+inventory.getStackInSlot(0)
                +", input1="+inventory.getStackInSlot(1)+", pattern="+inventory.getStackInSlot(patternSlot)
                +", output="+inventory.getStackInSlot(output)+"]";
            helper.assertTrue(ItemStack.matches(inventory.getStackInSlot(output),stack(helper,stage.output())),
                "Native timed station output: "+stage.output()+details);
            helper.assertTrue(previousMana-integer(menu,"mana")==stage.mana(),"Exact mana debit: "+stage.output()+details);
        }
        void collect(NativeTwoSlotRecipeChecks.Stage stage){
            long elapsed=helper.getLevel().getGameTime()-started;
            helper.assertTrue(elapsed>=stage.time()-1&&elapsed<=stage.time()+20,
                "Native elapsed processing ticks: "+stage.output()+" "+elapsed);
            helper.assertTrue(inventory.getStackInSlot(0).isEmpty()&&inventory.getStackInSlot(1).isEmpty(),
                "Physical native station consumes exact packed inputs");
            if(!pattern.isEmpty()){
                helper.assertTrue(ItemStack.matches(inventory.getStackInSlot(patternSlot),pattern),
                    "Reusable native shaping pattern remains intact");
                removeInput(helper,inventory,patternSlot,pattern);
            }
            if(workPlan!=null)helper.assertTrue(com.huntersandgates.equipment.NativeAnvilWorksite.inspect(
                helper.getLevel(),station.getBlockPos(),workPlan).isEmpty(),"Uncollected actual output blocks another job");
            var collected=inventory.extractItem(output,1,false);
            helper.assertTrue(ItemStack.matches(collected,stack(helper,stage.output()))&&inventory.getStackInSlot(output).isEmpty(),
                "Collect exact actual physical output");
            helper.assertTrue(!components.containsKey(stage.output())||components.get(stage.output()).isEmpty(),
                "Do not manufacture duplicate intermediate");
            components.put(stage.output(),collected);
            charged+=stage.mana();
        }
        void finish(){
            helper.assertTrue(initialMana-integer(menu,"mana")==totalCost&&charged==totalCost
                &&initialMana-integer(pylon,"storedMana")==totalCost&&fuelConsumed.getAsBoolean(),
                "Exact cumulative mana debit across the complete timed native route, measured at station and physical pylon");
            var actual=new TreeSet<String>();
            components.forEach((id,item)->{if(!item.isEmpty())actual.add(id);});
            helper.assertTrue(actual.equals(expectedFinished),"Only actual expected finished products remain: "+actual);
            for(String id:expectedFinished){
                helper.assertTrue(components.get(id).getCount()==1,"Exactly one finished product: "+id);
            }
            helper.assertTrue(inventory.getStackInSlot(0).isEmpty()&&inventory.getStackInSlot(1).isEmpty()
                &&inventory.getStackInSlot(patternSlot).isEmpty()&&inventory.getStackInSlot(output).isEmpty(),
                "No duplicate output or leftover manufacturing component");
            actor.close();
        }
    }

    @GameTest(template="empty",batch="equipment_content",timeoutTicks=1100)
    public static void nativeTwoSlotAnvilProducesSwordAndInfusedArmor(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var stages=RECIPE_ORDER.stream().map(id->NativeTwoSlotRecipeChecks.STAGES.stream()
            .filter(s->s.recipe().equals(id)).findFirst().orElseThrow()).toList();
        runRoute(helper,stages,Set.of("huntersgates:argentite_sword","huntersgates:argentite_dagger","huntersgates:runefrost_chestplate"));
    }

    @GameTest(template="empty",batch="equipment_workshop_isolation",timeoutTicks=500)
    public static void nativeWorkshopIsolationRejectsSharedPylonNetwork(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var level=helper.getLevel();var actor=TestHunters.awakened(helper);
        try{
            var player=actor.player;
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            var station=helper.absolutePos(new BlockPos(3,2,3));
            player.setYRot(0F);player.setPos(station.getX()+.5,station.getY(),station.getZ()-1.5);
            place(helper,player,station,"slrforge:mana_anvil");
            var pylon=station.north();
            place(helper,player,pylon,"slrforge:mana_pylon");
            var controller=level.getBlockEntity(pylon);
            helper.assertTrue(!com.huntersandgates.equipment.NativeWorkshopIsolation.isolated(level,station,pylon,20),
                "Empty Pylon cannot authorize real material transfer");
            var fuel=feedPylon(helper,player,pylon);
            helper.startSequence().thenWaitUntil(()->helper.assertTrue(fuel.getAsBoolean()&&integer(controller,"storedMana")>=20,
                "Wait for physical Pylon to absorb an actual native crystal")).thenIdle(3).thenExecute(()->{
                int before=integer(controller,"storedMana");
                helper.assertTrue(com.huntersandgates.equipment.NativeWorkshopIsolation.isolated(level,station,pylon,20),
                    "One physical isolated Pylon with exact donor network identity and energy is eligible");
                helper.assertTrue(integer(controller,"storedMana")==before,"Isolation check never debits native mana");
                helper.assertTrue(!com.huntersandgates.equipment.NativeWorkshopIsolation.isolated(level,station,pylon,before+1),
                    "Insufficient actual mana is denied");
                helper.assertTrue(!com.huntersandgates.equipment.NativeWorkshopIsolation.isolated(level,station,pylon.above(),20),
                    "Upper Pylon block cannot masquerade as the real controller");
                var extra=pylon.relative(Direction.EAST);
                place(helper,player,extra,"slrforge:mana_pylon");
                helper.assertTrue(!com.huntersandgates.equipment.NativeWorkshopIsolation.isolated(level,station,pylon,20),
                    "An adjacent second physical network node invalidates the isolated pair");
                helper.assertTrue(integer(controller,"storedMana")==before,"Rejecting a connected network does not debit its mana");
                actor.close();
            }).thenSucceed();
        }catch(Exception|AssertionError failure){actor.close();throw failure;}
    }

    private static List<NativeTwoSlotRecipeChecks.Stage> endgameRoute(String weapon){
        return List.of("huntersgates:forgeworks/shaping/"+weapon+"_blade",
                "huntersgates:forgeworks/preparation/"+weapon+"_tempered_blade",
                "huntersgates:forgeworks/"+weapon).stream()
            .map(id->NativeTwoSlotRecipeChecks.STAGES.stream().filter(s->s.recipe().equals(id)).findFirst().orElseThrow()).toList();
    }
    @GameTest(template="empty",batch="equipment_endgame_anvil",timeoutTicks=2400)
    public static void nativeAnvilManufacturesVoidsteelSaber(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        runRoute(helper,endgameRoute("voidsteel_saber"),Set.of("huntersgates:voidsteel_saber"));
    }
    @GameTest(template="empty",batch="equipment_endgame_anvil",timeoutTicks=3000)
    public static void nativeAnvilManufacturesPrimordiumGreatblade(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        runRoute(helper,endgameRoute("primordium_greatblade"),Set.of("huntersgates:primordium_greatblade"));
    }

    @GameTest(template="empty",batch="equipment_artifact_anvil",timeoutTicks=1700)
    public static void nativeAnvilManufacturesRegenerationRing(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var stages=List.of("huntersgates:forgeworks/preparation/resonant_a_core","huntersgates:forgeworks/regeneration_ring").stream()
            .map(id->NativeTwoSlotRecipeChecks.STAGES.stream().filter(q->q.recipe().equals(id)).findFirst().orElseThrow()).toList();
        runRoute(helper,stages,Set.of("huntersgates:regeneration_ring"));
    }

    @GameTest(template="empty",batch="equipment_artifact_anvil",timeoutTicks=1700)
    public static void nativeAnvilManufacturesUniqueAegisPrecursor(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var stages=List.of("huntersgates:forgeworks/preparation/resonant_a_core","huntersgates:forgeworks/aegis_frame").stream()
            .map(id->NativeTwoSlotRecipeChecks.STAGES.stream().filter(q->q.recipe().equals(id)).findFirst().orElseThrow()).toList();
        runRoute(helper,stages,Set.of("huntersgates:aegis_frame"));
    }

    // Controls intentionally keep the original addon test mandatory. They
    // distinguish native assembly itself from repeated stacks and custom inputs.
    @GameTest(template="empty",batch="equipment_anvil_controls",timeoutTicks=1100)
    public static void nativeDonorAnvilAssemblesCrystalAlloySword(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var stage=donorStage(helper,"slrforge:assembly_d_crystal_alloy_sword","slrforge:crystal_alloy_sword_d",
            List.of("slrforge:crystal_alloy_sword_blade_d","slrforge:handle_d"));
        runRoute(helper,List.of(stage),Set.of(stage.output()));
    }

    @GameTest(template="empty",batch="equipment_anvil_controls",timeoutTicks=1100)
    public static void nativeDonorAnvilAssemblesPackedCrystalAlloyBow(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var stage=donorStage(helper,"slrforge:assembly_d_crystal_alloy_bow","slrforge:crystal_alloy_bow_d",
            List.of("slrforge:crystal_alloy_bow_limb_d","slrforge:crystal_alloy_bow_limb_d","slrforge:handle_d"));
        runRoute(helper,List.of(stage),Set.of(stage.output()));
    }

    private static NativeTwoSlotRecipeChecks.Stage donorStage(GameTestHelper helper,String id,String result,List<String> inputs){
        var level=helper.getLevel();
        var recipe=level.getRecipeManager().byKey(ResourceLocation.parse(id)).orElseThrow().value();
        int tier=integer(recipe,"tier"),mana=integer(recipe,"mana"),time=integer(recipe,"time");
        helper.assertTrue(tier==2&&mana>0&&time>0&&!flag(recipe,"usesPattern")
            &&ItemStack.matches(recipe.getResultItem(level.registryAccess()),stack(helper,result)),
            "Pinned native D assembly control contract: "+id);
        return new NativeTwoSlotRecipeChecks.Stage(id,result,inputs,null,tier,mana,time);
    }

    private static void runRoute(GameTestHelper helper,List<NativeTwoSlotRecipeChecks.Stage> stages,
            Set<String> expectedFinished)throws Exception{
        var level=helper.getLevel();
        var actor=TestHunters.awakened(helper);
        try{
            ServerPlayer player=actor.player;
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            var origin=helper.absolutePos(new BlockPos(3,2,3));
            player.setYRot(0F);player.setPos(origin.getX()+.5,origin.getY(),origin.getZ()-1.5);
            place(helper,player,origin,"slrforge:mana_anvil");
            var type=Class.forName("net.slrforge.block.entity.ManaAnvilTileEntity");
            var station=level.getBlockEntity(origin);
            helper.assertTrue(type.isInstance(station),"Actual native placed Mana Anvil");
            BlockPos pylon=null;
            for(Direction face:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                var candidate=origin.relative(face);
                if(level.getBlockState(candidate).isAir()&&level.getBlockState(candidate.above()).isAir()
                    &&level.getBlockState(candidate.below()).is(Blocks.STONE)){pylon=candidate;break;}
            }
            helper.assertTrue(pylon!=null,"Adjacent native Mana Pylon");
            place(helper,player,pylon,"slrforge:mana_pylon");
            var fixture=new Fixture(helper,actor,station,pylon,stages,expectedFinished);
            var sequence=helper.startSequence().thenWaitUntil(fixture::ensureReady).thenIdle(3).thenExecute(fixture::begin);
            for(var stage:stages){
                sequence.thenExecute(()->fixture.start(stage))
                    .thenWaitUntil(()->fixture.awaitOutput(stage))
                    .thenExecute(()->fixture.collect(stage)).thenIdle(3);
            }
            sequence.thenExecute(fixture::finish).thenSucceed();
        }catch(Exception|AssertionError failure){actor.close();throw failure;}
    }
}
