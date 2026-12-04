package com.huntersandgates.test.client;

import com.huntersandgates.equipment.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.DungeonSiteAllocator;
import net.solocraft.dungeon.runtime.DungeonTemplatePlacer;

/** Isolated integrated-server fixture: GameTest's flat world omits donor dimensions. */
public final class NativeGateDepositClientProbe {
    private static volatile Map<String,Object> evidence=Map.of();
    public static Map<String,Object> evidence(){return evidence;}
    public static void run(ServerPlayer player){
        var server=player.getServer();
        check(server!=null&&server.isSameThread(),"Native deposit probe runs on server thread");
        var dimension=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("sololeveling:dungeon_dimension_d"));
        var level=server.getLevel(dimension);
        check(level!=null,"Pinned D-rank native dungeon dimension is loaded");
        UUID id=UUID.randomUUID();
        var site=DungeonSiteAllocator.claim(level,dimension,id);
        check(site!=null,"Native site allocator provides disposable location");
        var registry=DungeonInstanceSavedData.get(level);
        var prior=new LinkedHashMap<BlockPos,BlockState>();
        try{
            int cx=site.getX()>>4,cz=site.getZ()>>4;
            // Only the test prepares the native chunks. Production placement
            // accepts already-loaded cells and never acquires new chunk tickets.
            for(int x=-1;x<=2;x++)for(int z=-1;z<=2;z++)level.getChunk(cx+x,cz+z);
            for(var rot:Rotation.values()){
                var prep=DungeonTemplatePlacer.prepare(level,NativeMineGallery.TEMPLATE,site,rot);
                check(prep.success()&&prep.template()!=null,"Actual SLR native template preparation: "+rot+" "+prep.message());
                var t=prep.template();var b=t.worldBounds();
                var record=new DungeonInstanceSavedData.PlacedRoom("mine",NativeMineGallery.TEMPLATE,rot,
                    new DungeonInstanceSavedData.Bounds(b.min(),b.max()));
                var authored=NativeMineGallery.resolve(level,record).orElseThrow();
                check(authored.cells().size()==32&&new HashSet<>(authored.cells()).size()==32,"All rotated deposit cells resolved: "+rot);
                check(authored.cells().stream().allMatch(record.bounds()::contains),"Cells in native room");
            }
            var prep=DungeonTemplatePlacer.prepare(level,NativeMineGallery.TEMPLATE,site,Rotation.CLOCKWISE_90);
            check(prep.success()&&prep.template()!=null,"Prepare original rotated gallery");
            var t=prep.template();var b=t.worldBounds();
            for(BlockPos p:BlockPos.betweenClosed(b.min(),b.max())){
                var cell=p.immutable();
                check(level.getBlockEntity(cell)==null,"Disposable gallery site contains no block entity");
                prior.put(cell,level.getBlockState(cell));
            }
            var placedTemplate=DungeonTemplatePlacer.place(level,t);
            check(placedTemplate.success(),"Native template placer constructed the actual gallery: "+placedTemplate.message());
            long now=level.getGameTime();
            var created=registry.create(id,ResourceLocation.parse("huntersgates:physical_deposit_fixture"),dimension,91L,2,now);
            check(created.success()&&created.value()!=null,"Actual native instance");
            var instance=created.value();
            var start=t.transformRelative(new BlockPos(7,1,1));
            var exit=t.transformRelative(new BlockPos(7,1,11));
            var room=new DungeonInstanceSavedData.PlacedRoom("mine",NativeMineGallery.TEMPLATE,Rotation.CLOCKWISE_90,
                new DungeonInstanceSavedData.Bounds(b.min(),b.max()));
            check(instance.setPlayerStart(start)&&instance.setExit(exit)&&instance.addRoom(room),"Native instance records");
            registry.setDirty();
            var approved=NativeMineGallery.resolve(level,room).orElseThrow();
            check(approved.cells().stream().allMatch(p->level.getBlockState(p).is(Blocks.STONE)||level.getBlockState(p).is(Blocks.TUFF)),"All approved faces contain original substrate");
            var protectedCell=t.transformRelative(new BlockPos(0,1,0));
            var protectedState=level.getBlockState(protectedCell);
            var result=new DungeonRuntimeGenerator.GenerationResult(true,DungeonRuntimeGenerator.GenerationFailure.NONE,
                "physical gallery fixture",id,start,exit,Direction.EAST,2,1,0,91L);
            var placed=NativeMineGallery.afterGeneration(level,result,2);
            check(placed.status()==GateDepositService.Status.PLACED&&placed.placed()==6,"Place six D-threat deposits: "+placed);
            var ore=EquipmentContent.ARGENTITE_ORE.get();
            var positions=approved.cells().stream().filter(p->level.getBlockState(p).is(ore)).toList();
            check(positions.size()==6&&level.getBlockState(protectedCell).equals(protectedState),"Finite ore and unchanged shell");
            var mined=positions.getFirst();
            var drops=Block.getDrops(level.getBlockState(mined),level,mined,null,null,new ItemStack(Items.IRON_PICKAXE));
            check(drops.size()==1&&drops.getFirst().is(EquipmentContent.RAW_ARGENTITE.get()),"Real ore loot from placed block");
            check(level.setBlock(mined,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS),"Remove extracted ore");
            var retry=NativeMineGallery.afterGeneration(level,result,2);
            check(retry.status()==GateDepositService.Status.REPLAY&&retry.placed()==0&&level.getBlockState(mined).isAir(),"No refill");
            var ledger=GateDepositLedger.get(server);
            var restored=GateDepositLedger.load(ledger.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            check(restored.healthy()&&restored.receipt(id).orElseThrow().plannedBlocks()==6
                &&restored.reserve(id,restored.receipt(id).orElseThrow())==GateDepositLedger.Claim.ALREADY_RESERVED,"Persistent allocation receipt");
            evidence=Map.of("dimension",dimension.location().toString(),"template",NativeMineGallery.TEMPLATE.toString(),
                "rotations_verified",4,"candidate_cells",32,"placed_ore",6,"native_ore_loot",true,
                "shell_preserved",true,"no_refill",true,"receipt_roundtrip",true);
        }finally{
            registry.remove(id);registry.setDirty();
            prior.forEach((p,state)->level.setBlock(p,state,Block.UPDATE_CLIENTS));
            DungeonSiteAllocator.releaseAll(level,id);
        }
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private NativeGateDepositClientProbe(){}
}
