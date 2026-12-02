package com.huntersandgates.test;

import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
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
        "huntersgates:forgeworks/argentite_sword",
        "huntersgates:forgeworks/shaping/mithril_chestplate_blank",
        "huntersgates:forgeworks/preparation/runefrost_lining",
        "huntersgates:forgeworks/runefrost_chestplate");
    private static String mode(BlockEntity station){
        try{return ((Enum<?>)station.getClass().getMethod("mode").invoke(station)).name();}
        catch(ReflectiveOperationException e){throw new IllegalStateException("Native Mana Anvil mode API",e);}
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
        // The donor decides the yield of a real crystal; do not assume one
        // crystal covers an entire multi-stage route or write its mana fields.
        private static final int MAX_FUEL_CRYSTALS=9;
        BooleanSupplier fuelConsumed;
        int fuelCount,storedBeforeFuel;
        int initialMana,previousMana,charged;
        long started;
        int totalCost;
        ItemStack pattern=ItemStack.EMPTY;

        Fixture(GameTestHelper helper,TestHunters actor,BlockEntity station,
                BlockPos fuelPos,List<NativeTwoSlotRecipeChecks.Stage> stages)throws Exception{
            this.helper=helper;this.actor=actor;this.station=station;this.stages=stages;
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
            previousMana=integer(menu,"mana");
            helper.assertTrue(previousMana>=stage.mana(),"Enough actual network mana for current stage");
            started=helper.getLevel().getGameTime();
        }
        void awaitOutput(NativeTwoSlotRecipeChecks.Stage stage){
            helper.assertTrue(ItemStack.matches(inventory.getStackInSlot(output),stack(helper,stage.output())),
                "Native timed station output: "+stage.output());
            helper.assertTrue(previousMana-integer(menu,"mana")==stage.mana(),"Exact mana debit: "+stage.output());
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
                "Exact cumulative mana debit across all four timed native stages, measured at station and physical pylon");
            var actual=new TreeSet<String>();
            components.forEach((id,item)->{if(!item.isEmpty())actual.add(id);});
            helper.assertTrue(actual.equals(Set.of("huntersgates:argentite_sword","huntersgates:runefrost_chestplate")),
                "Only actual finished sword and wearable chestplate remain");
            helper.assertTrue(components.get("huntersgates:argentite_sword").getCount()==1
                &&components.get("huntersgates:runefrost_chestplate").getCount()==1
                &&inventory.getStackInSlot(output).isEmpty(),"No duplicate output or leftover manufacturing component");
            actor.close();
        }
    }

    @GameTest(template="empty",batch="equipment_content",timeoutTicks=1100)
    public static void nativeTwoSlotAnvilProducesSwordAndInfusedArmor(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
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
            var stages=RECIPE_ORDER.stream().map(id->NativeTwoSlotRecipeChecks.STAGES.stream()
                .filter(s->s.recipe().equals(id)).findFirst().orElseThrow()).toList();
            var fixture=new Fixture(helper,actor,station,pylon,stages);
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
