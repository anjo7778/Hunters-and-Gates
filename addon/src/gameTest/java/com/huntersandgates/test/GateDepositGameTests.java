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
    public static void exactConfirmedOreCellsPersistWithoutGrantingLegacyOrReplay(GameTestHelper helper)throws Exception{
        var ledger=new GateDepositLedger();var instance=UUID.randomUUID();
        var receipt=new GateDepositLedger.Receipt("huntersgates:test_gate",3,10);
        var first=new GateDepositPlan.Placement(new GateDepositPlan.Cell(3,80,4),GateDepositPlan.Metal.ARGENTITE);
        var second=new GateDepositPlan.Placement(new GateDepositPlan.Cell(2,80,4),GateDepositPlan.Metal.MITHRIL);
        var actual=List.of(first,second);
        var confirm=GateDepositLedger.class.getDeclaredMethod("confirmPlaced",UUID.class,GateDepositLedger.Receipt.class,List.class);
        confirm.setAccessible(true);
        helper.assertTrue(ledger.reserve(instance,receipt)==GateDepositLedger.Claim.RESERVED
                &&ledger.confirmedPlacements(instance).isEmpty(),"Reservation alone has no confirmed physical cells");
        helper.assertTrue((Boolean)confirm.invoke(ledger,instance,receipt,actual)
                &&ledger.confirmedPlacements(instance).orElseThrow().equals(List.of(second,first)),
            "One finite, coordinate-sorted partial placement witness");
        helper.assertTrue(!(Boolean)confirm.invoke(ledger,instance,receipt,List.of(first))
                &&ledger.reserve(instance,receipt)==GateDepositLedger.Claim.ALREADY_RESERVED,
            "Original immutable witness cannot be amended or replayed");
        var registry=helper.getLevel().registryAccess();var tag=ledger.save(new CompoundTag(),registry);
        var bytes=new ByteArrayOutputStream();NbtIo.writeCompressed(tag,bytes);
        var reloaded=GateDepositLedger.load(NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()),
            NbtAccounter.unlimitedHeap()),registry);
        helper.assertTrue(reloaded.healthy()&&!reloaded.isDirty()
                &&reloaded.confirmedPlacements(instance).orElseThrow().equals(List.of(second,first))
                &&!(Boolean)confirm.invoke(reloaded,instance,receipt,actual),
            "Actual compressed save retains exact confirmed cells and denies a later witness");
        helper.assertTrue(reloaded.originalCandidate(instance,first.cell())
                &&reloaded.originalCandidate(instance,second.cell()),"New receipt retains original candidates");
        helper.assertTrue(reloaded.retireOriginal(receipt.dimension(),first.cell())
                &&!reloaded.retireOriginal(receipt.dimension(),first.cell()),"Retire once; no repeated original claim");
        var retired=GateDepositLedger.load(reloaded.save(new CompoundTag(),registry),registry);
        helper.assertTrue(retired.healthy()&&!retired.originalCandidate(instance,first.cell())
                &&retired.originalCandidate(instance,second.cell())
                &&retired.confirmedPlacements(instance).orElseThrow().equals(List.of(second,first)),
            "Retirement persists while immutable historical witnesses remain");
        var version2=tag.copy();version2.putInt("schema",2);
        version2.getList("receipts",Tag.TAG_COMPOUND).getCompound(0).remove("original_cells");
        var older=GateDepositLedger.load(version2,registry);
        helper.assertTrue(older.healthy()&&older.confirmedPlacements(instance).isPresent()
                &&!older.originalCandidate(instance,first.cell())&&!older.originalCandidate(instance,second.cell()),
            "Version two retains history but never assumes original ownership");
        var invalidActive=tag.copy();
        var active=invalidActive.getList("receipts",Tag.TAG_COMPOUND).getCompound(0).getList("original_cells",Tag.TAG_COMPOUND);
        active.add(active.getCompound(0).copy());
        helper.assertTrue(!GateDepositLedger.load(invalidActive,registry).healthy(),
            "Duplicate original candidate quarantines ledger");
        var legacy=tag.copy();legacy.putInt("schema",1);
        var legacyRow=legacy.getList("receipts",Tag.TAG_COMPOUND).getCompound(0);
        legacyRow.remove("confirmed_cells");legacyRow.remove("original_cells");
        var migrated=GateDepositLedger.load(legacy,registry);
        helper.assertTrue(migrated.healthy()&&migrated.receipt(instance).filter(receipt::equals).isPresent()
                &&migrated.confirmedPlacements(instance).isEmpty()
                &&!(Boolean)confirm.invoke(migrated,instance,receipt,actual),
            "Legacy count receipt cannot be promoted to invented ore locations");
        var duplicate=tag.copy();var cells=duplicate.getList("receipts",Tag.TAG_COMPOUND).getCompound(0).getList("confirmed_cells",Tag.TAG_COMPOUND);
        cells.add(cells.getCompound(0).copy());
        var invalid=GateDepositLedger.load(duplicate,registry);
        helper.assertTrue(!invalid.healthy()&&duplicate.equals(invalid.save(new CompoundTag(),registry)),
            "Duplicated coordinates quarantine the exact original save");
        var wrongMetal=tag.copy();
        wrongMetal.getList("receipts",Tag.TAG_COMPOUND).getCompound(0).getList("confirmed_cells",Tag.TAG_COMPOUND).getCompound(0)
            .putString("metal","PRIMORDIUM");
        helper.assertTrue(!GateDepositLedger.load(wrongMetal,registry).healthy(),"Wrong rank metal cannot enter saved provenance");
        var interrupted=new GateDepositLedger();var interruptedId=UUID.randomUUID();
        helper.assertTrue(interrupted.reserve(interruptedId,receipt)==GateDepositLedger.Claim.RESERVED,"Interrupted reservation");
        var restored=GateDepositLedger.load(interrupted.save(new CompoundTag(),registry),registry);
        helper.assertTrue(restored.confirmedPlacements(interruptedId).isEmpty()
            &&!(Boolean)confirm.invoke(restored,interruptedId,receipt,actual),"Restart cannot retroactively confirm uncertain blocks");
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
