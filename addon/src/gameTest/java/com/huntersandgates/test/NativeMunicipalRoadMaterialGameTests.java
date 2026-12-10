package com.huntersandgates.test;

import com.huntersandgates.citylife.MunicipalRoadTool;
import com.huntersandgates.citylife.MunicipalRoadCoverPolicy;
import com.huntersandgates.citylife.MunicipalRoadMaterial;
import com.huntersandgates.transport.roads.RoadSurfacePalette;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native inventory/equipment/loot API components. The stock and scene are
 * explicitly authored fixtures; these cases do not certify a public source,
 * a traveled commute, mining time, autonomous excavation or disk restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMunicipalRoadMaterialGameTests {
    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_road_cover_native_custody")
    public static void nativeExcavationInventoryKeepsExactJobOwnershipAndNeverBorrowsUnrelatedMaterials(GameTestHelper h){
        var level=h.getLevel();var body=EntityType.VILLAGER.create(level);var pos=h.absolutePos(new BlockPos(2,1,2));
        body.setPos(pos.getX()+2.5,pos.getY(),pos.getZ()+.5);h.assertTrue(level.addFreshEntity(body),"One original native fixture inventory carrier is present");
        try{
            var owner=new MunicipalRoadMaterial.Owner(UUID.randomUUID(),"a".repeat(64));var inventory=body.getInventory();
            var unrelated=new ItemStack(Items.COBBLESTONE,8);inventory.setItem(0,unrelated);
            for(int index=0;index<2;index++)level.setBlock(pos.offset(index,0,0),Blocks.STONE.defaultBlockState(),2);
            for(int index=0;index<2;index++){
                var cell=pos.offset(index,0,0);var drops=Block.getDrops(level.getBlockState(cell),level,cell,null,body,new ItemStack(Items.IRON_PICKAXE));
                h.assertTrue(drops.size()==1&&drops.getFirst().is(Items.COBBLESTONE)&&drops.getFirst().getCount()==1,"The fixture's actual native stone loot is one cobblestone");
                h.assertTrue(level.setBlock(cell,Blocks.AIR.defaultBlockState(),2),"The original fixture stone is genuinely removed before its output enters inventory");
                var actual=drops.getFirst();MunicipalRoadMaterial.mark(actual,owner);
                h.assertTrue(MunicipalRoadMaterial.put(inventory,actual,owner)&&actual.isEmpty(),"Exactly that native output transfers into the existing worker inventory");
            }
            h.assertTrue(MunicipalRoadMaterial.count(inventory,owner,Items.COBBLESTONE)==2&&inventory.getItem(0)==unrelated&&unrelated.getCount()==8,
                    "Same-job recovered stacks merge while original unmarked inventory remains distinct");
            var foreign=new MunicipalRoadMaterial.Owner(UUID.randomUUID(),owner.infrastructure());
            h.assertTrue(MunicipalRoadMaterial.take(inventory,foreign,Items.COBBLESTONE,1).isEmpty()
                    &&MunicipalRoadMaterial.take(inventory,owner,Items.COBBLESTONE,3).isEmpty()
                    &&MunicipalRoadMaterial.count(inventory,owner,Items.COBBLESTONE)==2&&unrelated.getCount()==8,
                    "Another job and an insufficient owned quantity cannot consume unrelated native stock");
            var taken=MunicipalRoadMaterial.take(inventory,owner,Items.COBBLESTONE,1).orElseThrow();
            h.assertTrue(taken.getCount()==1&&MunicipalRoadMaterial.ownership(taken).filter(owner::equals).isPresent()
                    &&MunicipalRoadMaterial.count(inventory,owner,Items.COBBLESTONE)==1&&unrelated.getCount()==8,
                    "A world-write reservation moves exactly one owned item and leaves the other actual items intact");
            h.assertTrue(MunicipalRoadMaterial.put(inventory,taken,owner)&&taken.isEmpty()&&MunicipalRoadMaterial.count(inventory,owner,Items.COBBLESTONE)==2,
                    "A genuine returned reservation restores its native inventory quantity without duplication");
            var saved=body.saveWithoutId(new CompoundTag()).getList("Inventory",Tag.TAG_COMPOUND);int retained=0;
            for(int index=0;index<saved.size();index++){
                var stack=ItemStack.parseOptional(level.registryAccess(),saved.getCompound(index));
                if(MunicipalRoadMaterial.ownership(stack).filter(owner::equals).isPresent())retained+=stack.getCount();
            }
            h.assertTrue(retained==2,"Actual original villager inventory NBT retains the exact recovered material ownership and count");
            var full=new net.minecraft.world.SimpleContainer(1);full.setItem(0,new ItemStack(Items.DIRT,64));
            var blocked=MunicipalRoadMaterial.take(inventory,owner,Items.COBBLESTONE,1).orElseThrow();
            h.assertTrue(!MunicipalRoadMaterial.put(full,blocked,owner)&&blocked.getCount()==1&&full.getItem(0).is(Items.DIRT)&&full.getItem(0).getCount()==64,
                    "Unavailable native capacity preserves the actual input and every unrelated destination slot");
            h.assertTrue(MunicipalRoadMaterial.put(inventory,blocked,owner)&&blocked.isEmpty(),"The retained actual input can return through its original native inventory boundary");
            var returnPos=pos;level.setBlock(returnPos,Blocks.BARREL.defaultBlockState(),2);
            var source=(BarrelBlockEntity)level.getBlockEntity(returnPos);
            h.assertTrue(!MunicipalRoadMaterial.returnTo(level,source,body,owner,()->false)
                    &&MunicipalRoadMaterial.count(inventory,owner,Items.COBBLESTONE)==2,
                    "Denied source authority cannot remove actual unused recovered material");
            boolean returned=MunicipalRoadMaterial.returnTo(level,source,body,owner,()->true);
            var sight=level.clip(new net.minecraft.world.level.ClipContext(body.getEyePosition(),net.minecraft.world.phys.Vec3.atCenterOf(returnPos),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,body));
            h.assertTrue(returned,"Actual native return admission: body="+body.position()+", registered="+(level.getEntity(body.getUUID())==body)
                    +", source="+returnPos+", sourceRemoved="+source.isRemoved()+", sight="+sight.getType()+"/"+sight.getBlockPos()
                    +", source0="+source.getItem(0)+", personal0="+inventory.getItem(0)+", originalPersonal="+(inventory.getItem(0)==unrelated)
                    +", owned="+MunicipalRoadMaterial.count(inventory,owner,Items.COBBLESTONE));
            h.assertTrue(source.getItem(0).is(Items.COBBLESTONE)&&source.getItem(0).getCount()==2
                    &&MunicipalRoadMaterial.ownership(source.getItem(0)).isEmpty()
                    &&MunicipalRoadMaterial.count(inventory,owner,Items.COBBLESTONE)==0
                    &&inventory.getItem(0)==unrelated&&unrelated.getCount()==8,
                    "Actual attended return moves only the original recovered native stack and preserves unrelated personal inventory");
        }finally{body.discard();}
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_road_tool_native_custody")
    public static void nativeRoadToolMovesOneFiniteBarrelStackAndKeepsOwnershipThroughEquipmentWearAndNbt(GameTestHelper h){
        var level=h.getLevel();var sourcePos=new BlockPos(2,1,2);h.setBlock(sourcePos.below(),Blocks.STONE);h.setBlock(sourcePos,Blocks.BARREL);
        h.setBlock(new BlockPos(3,0,2),Blocks.STONE);
        var source=(BarrelBlockEntity)level.getBlockEntity(h.absolutePos(sourcePos));
        var supplied=new ItemStack(Items.IRON_PICKAXE);supplied.setDamageValue(17);source.setItem(0,supplied);
        var body=EntityType.VILLAGER.create(level);var stand=h.absolutePos(new BlockPos(3,1,2));body.setPos(stand.getX()+.5,stand.getY(),stand.getZ()+.5);
        h.assertTrue(level.addFreshEntity(body)&&level.getEntity(body.getUUID())==body,"One actual native fixture worker is published");
        try{
            var denied=MunicipalRoadTool.issue(level,source,body,"a".repeat(64),"f/1/0/workshop/0",7,()->false);
            h.assertTrue(denied.isEmpty()&&source.getItem(0)==supplied&&body.getMainHandItem().isEmpty(),"Denied source authority never removes or tags a tool");
            var unrelated=new ItemStack(Items.DIRT);body.setItemInHand(InteractionHand.MAIN_HAND,unrelated);
            h.assertTrue(MunicipalRoadTool.issue(level,source,body,"a".repeat(64),"f/1/0/workshop/0",7,()->true).isEmpty()
                    &&source.getItem(0)==supplied&&body.getMainHandItem()==unrelated,"Issuing a tool cannot overwrite unrelated held material");
            body.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);source.setItem(4,unrelated);
            int beforeChance=Float.floatToRawIntBits(body.saveWithoutId(new CompoundTag()).getList("HandDropChances",Tag.TAG_FLOAT).getFloat(0));
            var lease=MunicipalRoadTool.issue(level,source,body,"a".repeat(64),"f/1/0/workshop/0",7,()->true).orElseThrow();
            h.assertTrue(source.getItem(0).isEmpty()&&source.getItem(4)==unrelated&&body.getMainHandItem()==supplied
                    &&MunicipalRoadTool.ownership(body.getMainHandItem()).filter(lease::equals).isPresent()
                    &&lease.dropChanceBits()==beforeChance,"Exactly the original finite source stack moves into native equipment with its original drop policy retained");
            var wrong=new MunicipalRoadTool.Lease(lease.infrastructure(),lease.supplier(),lease.propertyVersion(),UUID.randomUUID(),lease.dropChanceBits());
            h.assertTrue(!MunicipalRoadTool.release(body.getMainHandItem(),wrong)&&MunicipalRoadTool.ownership(body.getMainHandItem()).isPresent(),"A different lease cannot strip real tool ownership");
            h.assertTrue(MunicipalRoadTool.wear(level,body,lease)&&body.getMainHandItem().getDamageValue()==18
                    &&source.getItem(0).isEmpty(),"One actual native durability event wears the equipped finite tool once");
            var saved=(CompoundTag)body.getMainHandItem().save(level.registryAccess());var decoded=ItemStack.parseOptional(level.registryAccess(),saved);
            h.assertTrue(decoded.getDamageValue()==18&&MunicipalRoadTool.ownership(decoded).filter(lease::equals).isPresent(),"Actual native ItemStack NBT retains damage and the exact equipment lease");
            var unknown=decoded.copy();var custom=unknown.get(DataComponents.CUSTOM_DATA).copyTag();custom.putBoolean("foreign",true);unknown.set(DataComponents.CUSTOM_DATA,CustomData.of(custom));
            h.assertTrue(MunicipalRoadTool.ownership(unknown).isEmpty()&&!MunicipalRoadTool.release(unknown,lease),"Foreign native components cannot be silently rewritten into ordinary source stock");
            h.assertTrue(MunicipalRoadTool.release(decoded,lease)&&MunicipalRoadTool.ordinary(decoded)
                    &&MunicipalRoadTool.ownership(body.getMainHandItem()).isPresent(),"Inspecting a decoded stack never changes the original equipped item");
            h.assertTrue(!MunicipalRoadTool.returnTo(level,source,body,wrong,()->true)
                    &&!MunicipalRoadTool.returnTo(level,source,body,lease,()->false)
                    &&source.getItem(0).isEmpty()&&body.getMainHandItem()==supplied,
                    "A foreign lease or denied source owner cannot move the actual returning tool");
            h.assertTrue(MunicipalRoadTool.returnTo(level,source,body,lease,()->true)
                    &&body.getMainHandItem().isEmpty()&&source.getItem(0)==supplied
                    &&source.getItem(0).getDamageValue()==18&&MunicipalRoadTool.ordinary(source.getItem(0))
                    &&source.getItem(4)==unrelated
                    &&Float.floatToRawIntBits(body.saveWithoutId(new CompoundTag()).getList("HandDropChances",Tag.TAG_FLOAT).getFloat(0))==beforeChance,
                    "Actual attended return preserves the original worn native stack and restores the worker's prior drop policy");
            h.assertTrue(!MunicipalRoadTool.returnTo(level,source,body,lease,()->true)&&source.getItem(0)==supplied,
                    "An already returned native tool cannot be returned or recreated a second time");
        }finally{body.discard();}
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_road_cover_native_loot")
    public static void nativeRoadCoverRulesUseActualLootAndOriginalPavementQuantities(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(2,1,2));var tool=new ItemStack(Items.IRON_PICKAXE);
        var states=new ArrayList<BlockState>(List.of(Blocks.STONE_BRICKS.defaultBlockState(),Blocks.STONE.defaultBlockState(),
                Blocks.DEEPSLATE.defaultBlockState(),Blocks.GRASS_BLOCK.defaultBlockState(),Blocks.GRAY_CONCRETE.defaultBlockState(),
                Blocks.YELLOW_CONCRETE.defaultBlockState(),Blocks.SMOOTH_STONE.defaultBlockState(),Blocks.IRON_BLOCK.defaultBlockState(),
                Blocks.COPPER_BLOCK.defaultBlockState(),Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.DOUBLE)));
        var asphalt=RoadSurfacePalette.roadsLayered().surface(new RoadConstructionPlan.Column(72,2,false,false),0,0);states.add(asphalt);
        for(var before:states){
            level.setBlock(pos,before,2);var drops=Block.getDrops(before,level,pos,null,null,tool);
            h.assertTrue(drops.size()==1,"Original native cover has one bounded ordinary loot stack: "+before+" => "+drops);
            var cover=MunicipalRoadCoverPolicy.actualOutput(before,drops.getFirst());
            h.assertTrue(cover!=null&&cover.items()==drops.getFirst().getCount(),"Actual native loot determines the exact retained backfill material: "+before+" => "+drops);
            if(before.is(Blocks.STONE))h.assertTrue(cover.replacement().is(Blocks.COBBLESTONE),"Plain native mining does not invent silk-touch stone");
            if(before.is(Blocks.DEEPSLATE))h.assertTrue(cover.replacement().is(Blocks.COBBLED_DEEPSLATE),"Native deepslate backfill uses its actual compacted output");
            if(before.is(Blocks.GRASS_BLOCK))h.assertTrue(cover.replacement().is(Blocks.DIRT),"Grass excavation retains the actual native dirt output");
            var wrong=drops.getFirst().copy();wrong.grow(1);h.assertTrue(MunicipalRoadCoverPolicy.actualOutput(before,wrong)==null,"A mismatched native quantity cannot become work material");
            var renamed=drops.getFirst().copy();renamed.set(DataComponents.CUSTOM_NAME,Component.literal("Foreign material"));
            h.assertTrue(MunicipalRoadCoverPolicy.actualOutput(before,renamed)==null,"Unreviewed item components cannot be consumed as ordinary backfill");
        }
        var layers=(IntegerProperty)asphalt.getBlock().getStateDefinition().getProperty("layers");
        h.assertTrue(MunicipalRoadCoverPolicy.actualOutput(asphalt.setValue(layers,8),new ItemStack(asphalt.getBlock()))==null,"Partial native pavement waits for its separate placement-state custody contract");
        for(var denied:List.of(Blocks.DIAMOND_ORE,Blocks.CHEST,Blocks.WATER,Blocks.SAND,Blocks.BEDROCK))
            h.assertTrue(!MunicipalRoadCoverPolicy.admitted(denied.defaultBlockState()),"Road access cannot authorize arbitrary resources, containers, fluids, unstable fill or protected construction");
        h.succeed();
    }
}
