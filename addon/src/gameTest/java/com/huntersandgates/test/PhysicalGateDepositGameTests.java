package com.huntersandgates.test;

import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.GateDepositService;
import com.huntersandgates.equipment.NativeGateDepositContext;
import com.huntersandgates.equipment.EquipmentContent;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class PhysicalGateDepositGameTests {
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=120)
    public static void physicalNativeDimensionDepositPlacesFiniteOreAndCannotRefill(GameTestHelper helper){
        var server=helper.getLevel().getServer();
        ServerLevel target=null;
        for(var level:server.getAllLevels()){
            String namespace=level.dimension().location().getNamespace();
            if(!level.dimension().equals(Level.OVERWORLD)&&!level.dimension().equals(Level.NETHER)
                &&!level.dimension().equals(Level.END)&&namespace.equals("sololeveling")){
                target=level;break;
            }
        }
        helper.assertTrue(target!=null,"Pinned SLR provides a non-vanilla dimension");
        final ServerLevel level=target;
        // Disposable test world only. Preload the precise neighboring chunks that
        // production placement requires; production code never requests new chunks.
        var base=new BlockPos(150002,96,-149998);
        int cx=base.getX()>>4,cz=base.getZ()>>4;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunk(cx+x,cz+z);
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            helper.assertTrue(level.getChunkSource().getChunkNow(cx+x,cz+z)!=null,"Fixture neighbors loaded");
        var registry=DungeonInstanceSavedData.get(level);
        var id=UUID.randomUUID();
        var created=registry.create(id,ResourceLocation.parse("huntersgates:physical_deposit_fixture"),
            level.dimension(),91L,2,level.getGameTime());
        helper.assertTrue(created.success()&&created.value()!=null,"Actual native saved instance");
        var instance=created.value();
        var start=base.offset(0,1,0);var exit=base.offset(10,1,10);
        var cells=new ArrayList<BlockPos>();
        for(int x=2;x<6;x++)for(int z=2;z<4;z++)cells.add(base.offset(x,0,z));
        var protectedCell=base.offset(2,0,4);
        var prior=new LinkedHashMap<BlockPos,BlockState>();
        var touched=new ArrayList<>(cells);touched.add(protectedCell);
        for(var p:touched)prior.put(p,level.getBlockState(p));
        try{
            helper.assertTrue(instance.setPlayerStart(start)&&instance.setExit(exit),"Native entrances registered");
            helper.assertTrue(instance.addRoom("mine",ResourceLocation.parse("huntersgates:physical_deposit_room"),Rotation.NONE,
                new DungeonInstanceSavedData.Bounds(base,base.offset(10,4,10))),"Native mining room record");
            registry.setDirty();
            for(var p:cells)level.setBlock(p,Blocks.STONE.defaultBlockState(),Block.UPDATE_CLIENTS);
            level.setBlock(protectedCell,Blocks.STONE_BRICKS.defaultBlockState(),Block.UPDATE_CLIENTS);
            var result=new DungeonRuntimeGenerator.GenerationResult(true,
                DungeonRuntimeGenerator.GenerationFailure.NONE,"physical fixture",id,start,exit,Direction.NORTH,2,1,0,91L);
            // The fixture constructs a successful result from native records; it
            // does not claim the generator itself ran or opened a portal.
            var placed=NativeGateDepositContext.afterGeneration(level,result,2,base,cells);
            helper.assertTrue(placed.status()==GateDepositService.Status.PLACED&&placed.placed()==6,
                "Actually place six D-threat Argentite blocks in the native dimension: "+placed);
            var ore=EquipmentContent.ARGENTITE_ORE.get();
            var positions=cells.stream().filter(p->level.getBlockState(p).is(ore)).toList();
            helper.assertTrue(positions.size()==6&&level.getBlockState(protectedCell).is(Blocks.STONE_BRICKS),
                "Finite allocation and unchanged non-candidate structure");
            var mined=positions.getFirst();
            var state=level.getBlockState(mined);
            var drops=Block.getDrops(state,level,mined,null,null,new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(drops.size()==1&&drops.getFirst().is(EquipmentContent.RAW_ARGENTITE.get()),"Native ore loot at placed cell");
            helper.assertTrue(level.setBlock(mined,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS),"Simulate completed extraction");
            var retry=NativeGateDepositContext.afterGeneration(level,result,2,base,cells);
            helper.assertTrue(retry.status()==GateDepositService.Status.REPLAY&&retry.placed()==0
                &&level.getBlockState(mined).isAir(),"Repeated generation cannot refill extracted ore");
            var ledger=GateDepositLedger.get(server);
            var saved=ledger.save(new CompoundTag(),level.registryAccess());
            var loaded=GateDepositLedger.load(saved,level.registryAccess());
            helper.assertTrue(loaded.healthy()&&loaded.receipt(id).orElseThrow().plannedBlocks()==6
                &&loaded.reserve(id,loaded.receipt(id).orElseThrow())==GateDepositLedger.Claim.ALREADY_RESERVED,
                "Actual placement receipt persists without another allocation");
        }finally{
            registry.remove(id);
            registry.setDirty();
            prior.forEach((p,state)->level.setBlock(p,state,Block.UPDATE_CLIENTS));
        }
        helper.succeed();
    }
}
