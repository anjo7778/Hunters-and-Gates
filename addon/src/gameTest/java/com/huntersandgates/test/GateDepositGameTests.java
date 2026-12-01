package com.huntersandgates.test;

import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.equipment.GateDepositService;
import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class GateDepositGameTests {
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void depositReceiptsSurviveCompressedSaveAndDenyDuplicateClaims(GameTestHelper helper)throws Exception{
        var ledger=new GateDepositLedger();
        var instance=UUID.randomUUID();
        var receipt=new GateDepositLedger.Receipt("huntersgates:test_gate",4,14);
        helper.assertTrue(ledger.reserve(instance,receipt)==GateDepositLedger.Claim.RESERVED,"First allocation is reserved");
        helper.assertTrue(ledger.reserve(instance,new GateDepositLedger.Receipt("huntersgates:other_gate",9,20))
            ==GateDepositLedger.Claim.ALREADY_RESERVED,"Same instance cannot refill under changed dimension/threat");
        var registry=helper.getLevel().registryAccess();
        var tag=ledger.save(new CompoundTag(),registry);
        var output=new ByteArrayOutputStream();NbtIo.writeCompressed(tag,output);
        var copy=NbtIo.readCompressed(new ByteArrayInputStream(output.toByteArray()),NbtAccounter.unlimitedHeap());
        var loaded=GateDepositLedger.load(copy,registry);
        helper.assertTrue(loaded.healthy()&&!loaded.isDirty()&&loaded.size()==1
            &&loaded.receipt(instance).orElseThrow().equals(receipt),"Native compressed NBT retains immutable receipt");
        helper.assertTrue(loaded.reserve(instance,receipt)==GateDepositLedger.Claim.ALREADY_RESERVED,"Save/rejoin does not refill ore");
        var future=tag.copy();future.putInt("schema",999);
        var invalid=GateDepositLedger.load(future,registry);
        helper.assertTrue(!invalid.healthy()&&!invalid.isDirty()
            &&invalid.reserve(UUID.randomUUID(),receipt)==GateDepositLedger.Claim.UNAVAILABLE
            &&future.equals(invalid.save(new CompoundTag(),registry)),"Unknown ledger preserved read-only");
        var duplicate=tag.copy();var entries=duplicate.getList("receipts",Tag.TAG_COMPOUND);entries.add(entries.getCompound(0).copy());
        helper.assertTrue(!GateDepositLedger.load(duplicate,registry).healthy(),"Corrupt duplicate records do not reset receipts");
        helper.succeed();
    }

    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void overworldCannotBeUsedAsGateDeposit(GameTestHelper helper){
        var cell=new BlockPos(1,2,1);helper.setBlock(cell,Blocks.STONE);
        var pos=helper.absolutePos(cell);
        var result=GateDepositService.placeFresh(helper.getLevel(),UUID.randomUUID(),2,pos,List.of(pos));
        helper.assertTrue(result.status()==GateDepositService.Status.INVALID_CONTEXT&&result.placed()==0,
            "Ordinary world is not a native gate");
        helper.assertTrue(helper.getLevel().getBlockState(pos).is(Blocks.STONE),"No world mutation");
        helper.succeed();
    }

    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void realOreLootTablesRespectToolTierSilkTouchAndFortune(GameTestHelper helper){
        var level=helper.getLevel();
        var pos=helper.absolutePos(new BlockPos(1,2,1));
        var normal=new ItemStack(Items.DIAMOND_PICKAXE);
        var iron=new ItemStack(Items.IRON_PICKAXE);
        var wood=new ItemStack(Items.WOODEN_PICKAXE);
        var silk=normal.copy();var fortune=normal.copy();
        var enchantments=level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        silk.enchant(enchantments.getHolderOrThrow(Enchantments.SILK_TOUCH),1);
        fortune.enchant(enchantments.getHolderOrThrow(Enchantments.FORTUNE),3);
        for(var metal:GateDepositPlan.Metal.values()){
            var oreId=ResourceLocation.parse(metal.oreId());var rawId=ResourceLocation.parse(metal.rawId());
            helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(oreId)&&BuiltInRegistries.ITEM.containsKey(rawId),"Registered ore and raw metal");
            var ore=BuiltInRegistries.BLOCK.get(oreId);var raw=BuiltInRegistries.ITEM.get(rawId);var state=ore.defaultBlockState();
            helper.assertTrue(normal.isCorrectToolForDrops(state)&&!wood.isCorrectToolForDrops(state),"Correct diamond tool and rejected wooden tool");
            boolean ironAllowed=metal==GateDepositPlan.Metal.ARGENTITE||metal==GateDepositPlan.Metal.MITHRIL;
            helper.assertTrue(iron.isCorrectToolForDrops(state)==ironAllowed,"Native iron/diamond requirement: "+oreId);
            level.setBlock(pos,state,Block.UPDATE_CLIENTS);
            var basic=Block.getDrops(state,level,pos,null,null,normal);
            helper.assertTrue(basic.size()==1&&basic.getFirst().is(raw)&&basic.getFirst().getCount()==1,"Real normal loot "+oreId);
            var intact=Block.getDrops(state,level,pos,null,null,silk);
            helper.assertTrue(intact.size()==1&&intact.getFirst().is(ore.asItem())&&intact.getFirst().getCount()==1,"Real Silk Touch loot "+oreId);
            var bonus=Block.getDrops(state,level,pos,null,null,fortune);
            int n=bonus.stream().mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(!bonus.isEmpty()&&bonus.stream().allMatch(s->s.is(raw))&&n>=1&&n<=4,"Bounded real Fortune III loot "+oreId);
        }
        level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        helper.succeed();
    }
}
