package com.huntersandgates.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Physical donor-alloying baseline. Never inject mana, force a craft, or invoke recipe.assemble. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeForgePowerGameTests {
    private static ItemStack stack(GameTestHelper helper,String id){
        var key=ResourceLocation.parse(id);
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(key),"Native item exists: "+id);
        return new ItemStack(BuiltInRegistries.ITEM.get(key));
    }
    private static void place(GameTestHelper helper,ServerPlayer player,BlockPos pos,String id){
        var level=helper.getLevel();
        var item=stack(helper,id);
        helper.assertTrue(item.getItem() instanceof BlockItem,"Native block item: "+id);
        var blockItem=(BlockItem)item.getItem();
        helper.assertTrue(level.getBlockState(pos).isAir()&&level.getBlockState(pos.below()).is(Blocks.STONE),
            "Clear supported station placement");
        var prior=player.getMainHandItem().copy();
        try{
            player.setItemInHand(InteractionHand.MAIN_HAND,item);
            var hit=new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0,.5,0),Direction.UP,pos.below(),false);
            var result=blockItem.place(new BlockPlaceContext(player,InteractionHand.MAIN_HAND,item,hit));
            helper.assertTrue(result.consumesAction()&&level.getBlockState(pos).is(blockItem.getBlock()),
                "Actual native BlockItem placement: "+id);
        }finally{player.setItemInHand(InteractionHand.MAIN_HAND,prior);}
    }
    private static int integer(Object owner,String name){
        try{return ((Number)owner.getClass().getMethod(name).invoke(owner)).intValue();}
        catch(ReflectiveOperationException e){throw new IllegalStateException("Audited public native method failed: "+name,e);}
    }
    private static IItemHandler stationInventory(BlockEntity station)throws ReflectiveOperationException{
        return (IItemHandler)station.getClass().getMethod("getItemHandler",Direction.class).invoke(station,(Object)null);
    }
    private static AbstractContainerMenu menu(GameTestHelper helper,ServerPlayer player,BlockPos pos,int window){
        var level=helper.getLevel();
        var provider=level.getBlockState(pos).getMenuProvider(level,pos);
        if(provider==null&&level.getBlockEntity(pos) instanceof MenuProvider be)provider=be;
        helper.assertTrue(provider!=null,"Actual native menu provider at "+pos);
        var result=provider.createMenu(window,player.getInventory(),player);
        helper.assertTrue(result!=null,"Native menu created");
        return result;
    }
    private static BooleanSupplier feedPylon(GameTestHelper helper,ServerPlayer player,BlockPos pos){
        var level=helper.getLevel();
        var fuel=stack(helper,"sololeveling:mana_crystal_s");
        // Prefer native item capability, simulate before committing exactly once.
        List<Direction> faces=new ArrayList<>();
        faces.add(null);faces.addAll(List.of(Direction.values()));
        for(var face:faces){
            IItemHandler handler=level.getCapability(Capabilities.ItemHandler.BLOCK,pos,face);
            if(handler==null)continue;
            for(int slot=0;slot<handler.getSlots();slot++){
                if(!handler.getStackInSlot(slot).isEmpty()||!handler.insertItem(slot,fuel.copy(),true).isEmpty())continue;
                final int input=slot;
                helper.assertTrue(handler.insertItem(input,fuel.copy(),false).isEmpty(),"One actual S crystal inserted into native pylon");
                return ()->handler.getStackInSlot(input).isEmpty();
            }
        }
        // Native menu fallback: no guessed slot index, no player inventory insertion.
        var menu=menu(helper,player,pos,2);
        var candidates=menu.slots.stream().filter(slot->slot.container!=player.getInventory()
            &&slot.getItem().isEmpty()&&slot.mayPlace(fuel)).toList();
        helper.assertTrue(candidates.size()==1,"Native pylon exposes one unambiguous accepted fuel slot");
        var input=candidates.getFirst();
        input.set(fuel.copy());input.setChanged();
        helper.assertTrue(ItemStack.matches(input.getItem(),fuel)||input.getItem().isEmpty(),"Native pylon accepts one crystal");
        return ()->input.getItem().isEmpty();
    }
    private static void insert(GameTestHelper helper,IItemHandler inventory,int index,ItemStack item){
        helper.assertTrue(inventory.getStackInSlot(index).isEmpty()
            &&inventory.insertItem(index,item.copy(),true).isEmpty(),"Native station accepts exact input "+index);
        helper.assertTrue(inventory.insertItem(index,item.copy(),false).isEmpty()
            &&ItemStack.matches(inventory.getStackInSlot(index),item),"Native input inserted exactly once");
    }
    private static void removeInput(GameTestHelper helper,IItemHandler inventory,int index,ItemStack item){
        helper.assertTrue(ItemStack.matches(inventory.extractItem(index,item.getCount(),false),item)
            &&inventory.getStackInSlot(index).isEmpty(),"Unpowered input can be removed intact");
    }

    @GameTest(template="empty",batch="equipment_content",timeoutTicks=500)
    public static void nativePylonPowersRealTimedForgeAlloying(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var level=helper.getLevel();
        var actor=TestHunters.awakened(helper);
        try{
            var player=actor.player;
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            var origin=helper.absolutePos(new BlockPos(3,2,3));
            player.setYRot(0F);
            player.setPos(origin.getX()+.5,origin.getY(),origin.getZ()-1.5);
            place(helper,player,origin,"slrforge:forge");
            var forgeClass=Class.forName("net.slrforge.block.entity.ForgeTileEntity");
            var stations=new ArrayList<BlockEntity>();
            for(BlockPos p:BlockPos.betweenClosed(origin.offset(-1,0,-1),origin.offset(1,2,1))){
                var candidate=level.getBlockEntity(p);
                if(forgeClass.isInstance(candidate))stations.add(candidate);
            }
            helper.assertTrue(stations.size()==1,"Actual placed Forge has one native controller");
            var station=stations.getFirst();
            var inventory=stationInventory(station);
            int output=integer(station,"outputSlot");
            helper.assertTrue(inventory!=null&&integer(station,"inputSlots")>=2
                &&output>=2&&output<inventory.getSlots(),"Actual native forge inventory and output");
            var forgeMenu=menu(helper,player,station.getBlockPos(),1);
            helper.assertTrue(integer(forgeMenu,"mana")==0,"Unpowered native forge starts at zero network mana");

            BlockPos pylon=null;
            for(Direction face:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                var candidate=origin.relative(face);
                if(level.getBlockState(candidate).isAir()&&level.getBlockState(candidate.above()).isAir()
                    &&level.getBlockState(candidate.below()).is(Blocks.STONE)){pylon=candidate;break;}
            }
            helper.assertTrue(pylon!=null,"Adjacent native pylon placement");
            final BlockPos fuelPos=pylon;
            place(helper,player,fuelPos,"slrforge:mana_pylon");
            var recipe=level.getRecipeManager().byKey(ResourceLocation.parse("slrforge:crystal_alloy_e")).orElseThrow().value();
            helper.assertTrue(ResourceLocation.parse("slrforge:alloying").equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())),
                "Pinned native alloying recipe");
            int cost=integer(recipe,"mana"),duration=integer(recipe,"time");
            helper.assertTrue(cost==40&&duration==40,"Exact audited E-alloy cost and duration");
            var expected=recipe.getResultItem(level.registryAccess()).copy();
            helper.assertTrue(expected.is(stack(helper,"slrforge:crystal_alloy_e").getItem())&&!expected.isEmpty(),"Native expected output");
            var iron=stack(helper,"minecraft:iron_ingot");
            var crystal=stack(helper,"sololeveling:mana_crystal_e");
            insert(helper,inventory,0,iron);insert(helper,inventory,1,crystal);
            BooleanSupplier[] consumed={()->false};
            int[] manaBefore={0};long[] started={0L};
            helper.startSequence()
                .thenIdle(10)
                .thenExecute(()->{
                    helper.assertTrue(integer(forgeMenu,"mana")==0&&inventory.getStackInSlot(output).isEmpty()
                        &&ItemStack.matches(inventory.getStackInSlot(0),iron)&&ItemStack.matches(inventory.getStackInSlot(1),crystal),
                        "No output or ingredient consumption without native mana");
                    removeInput(helper,inventory,0,iron);removeInput(helper,inventory,1,crystal);
                    consumed[0]=feedPylon(helper,player,fuelPos);
                })
                .thenWaitUntil(()->helper.assertTrue(consumed[0].getAsBoolean()&&integer(forgeMenu,"mana")>=cost,
                    "Real pylon consumes S crystal and charges the connected forge"))
                .thenIdle(3)
                .thenExecute(()->{
                    manaBefore[0]=integer(forgeMenu,"mana");started[0]=level.getGameTime();
                    helper.assertTrue(manaBefore[0]>=cost&&inventory.getStackInSlot(output).isEmpty(),"Charged idle native forge");
                    insert(helper,inventory,0,iron);insert(helper,inventory,1,crystal);
                })
                .thenWaitUntil(()->helper.assertTrue(ItemStack.matches(inventory.getStackInSlot(output),expected),
                    "Native ticking produces actual crystal alloy output"))
                .thenWaitUntil(()->helper.assertTrue(manaBefore[0]-integer(forgeMenu,"mana")==cost,
                    "Exactly the audited network mana cost was debited"))
                .thenExecute(()->{
                    long elapsed=level.getGameTime()-started[0];
                    helper.assertTrue(elapsed>=duration-1&&elapsed<=duration+20,"Native recipe observes its processing time: "+elapsed);
                    helper.assertTrue(inventory.getStackInSlot(0).isEmpty()&&inventory.getStackInSlot(1).isEmpty(),
                        "Exactly two native ingredients consumed");
                    helper.assertTrue(ItemStack.matches(inventory.extractItem(output,expected.getCount(),false),expected),
                        "Actual output can be collected from native inventory");
                })
                .thenIdle(5)
                .thenExecute(()->{
                    helper.assertTrue(inventory.getStackInSlot(output).isEmpty()
                        &&manaBefore[0]-integer(forgeMenu,"mana")==cost,"No duplicate output or debit after collection");
                    actor.close();
                })
                .thenSucceed();
        }catch(Exception|AssertionError failure){actor.close();throw failure;}
    }
}
