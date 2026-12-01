package com.huntersandgates.test.client;

import com.huntersandgates.equipment.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.DungeonSiteAllocator;

/** Actual native generation, never fabricate a GenerationResult or manually allocate ore. */
public final class NativeOreTrialClientProbe {
    private static volatile Map<String,Object> evidence=Map.of();
    public static Map<String,Object> evidence(){return evidence;}

    public static void run(ServerPlayer player){
        var server=player.getServer();
        check(server!=null&&server.isSameThread(),"Native trial executes on server thread");
        var dimension=ResourceKey.create(Registries.DIMENSION,NativeOreTrial.DIMENSION);
        var level=server.getLevel(dimension);
        check(level!=null&&NativeOreTrial.definitionMatches(),"Native D dimension and authored definition");
        UUID lease=UUID.randomUUID();
        var site=DungeonSiteAllocator.claim(level,dimension,lease);
        check(site!=null,"Disposable native site");
        var registry=DungeonInstanceSavedData.get(level);
        var prior=new LinkedHashMap<BlockPos,BlockState>();
        UUID generatedId=null;
        try{
            int cx=site.getX()>>4,cz=site.getZ()>>4;
            // Test-only preload. The actual production hook has no chunk loader.
            for(int x=-1;x<=2;x++)for(int z=-1;z<=2;z++)level.getChunk(cx+x,cz+z);
            for(BlockPos mutable:BlockPos.betweenClosed(site.offset(-2,-2,-2),site.offset(16,8,14))){
                var p=mutable.immutable();
                check(level.getBlockEntity(p)==null,"Disposable site is clear");
                prior.put(p,level.getBlockState(p));
            }
            var result=DungeonRuntimeGenerator.generate(level,NativeOreTrial.DUNGEON,site,81273L,List.of(player),2);
            check(result.success()&&result.instanceId()!=null,"Actual native generator succeeded: "+result.message());
            generatedId=result.instanceId();
            var instance=registry.getInstance(generatedId).orElseThrow();
            check(NativeGateDepositContext.matchesGeneration(instance,result)
                &&instance.participants().contains(player.getUUID())&&instance.rooms().size()==1,
                "Native generation owns instance, participant and room");
            check(instance.encounters().size()==2&&instance.encounters().stream().filter(e->e.boss()).count()==1
                &&instance.encounters().stream().mapToInt(e->e.markers().size()).sum()==3,
                "Native generator persisted two slime and one orc markers");
            var first=instance.encounters().stream().filter(e->!e.boss()).findFirst().orElseThrow();
            var last=instance.encounters().stream().filter(e->e.boss()).findFirst().orElseThrow();
            check(first.sequenced()&&last.sequenced()&&first.sequenceKey().equals(last.sequenceKey())
                &&first.sequenceOrder()==0&&last.sequenceOrder()==1&&last.delayTicks()==20
                &&first.triggerBounds().isPresent(),"Actual native saved wave sequence and trigger");
            var authored=NativeMineGallery.resolve(level,instance.rooms().getFirst()).orElseThrow();
            var ore=EquipmentContent.ARGENTITE_ORE.get();
            var positions=authored.cells().stream().filter(p->level.getBlockState(p).is(ore)).toList();
            // No call to the deposit service preceded this assertion.
            check(positions.size()==6,"Native RETURN hook automatically filled six Argentite blocks; found "+positions.size());
            var ledger=GateDepositLedger.get(server);
            check(ledger.receipt(generatedId).orElseThrow().nativeThreat()==2,
                "Native D-only allocation receipt");
            var mined=positions.getFirst();
            var drops=Block.getDrops(level.getBlockState(mined),level,mined,null,null,new ItemStack(Items.IRON_PICKAXE));
            check(drops.size()==1&&drops.getFirst().is(EquipmentContent.RAW_ARGENTITE.get()),"Actual ore loot");
            check(level.setBlock(mined,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS),"Extract one block");
            // Explicit replay of the generation observer, not a second generator.
            NativeOreTrial.generated(level,NativeOreTrial.DUNGEON,result);
            check(level.getBlockState(mined).isAir()
                &&authored.cells().stream().filter(p->level.getBlockState(p).is(ore)).count()==5,
                "Automatic deposit observer cannot refill mined block");
            evidence=Map.of("definition",NativeOreTrial.DUNGEON.toString(),"dimension",dimension.location().toString(),
                "native_generator",true,"native_rank",2,"encounters",2,"spawn_markers",3,
                "automatic_ore_blocks",6,"no_refill",true,"actual_portal_entry",false);
        }finally{
            if(generatedId!=null){
                var instance=registry.getInstance(generatedId).orElse(null);
                if(instance!=null)for(var encounter:instance.encounters())
                    for(UUID mob:encounter.trackedMobs()){
                        var entity=level.getEntity(mob);
                        if(entity!=null)entity.discard();
                    }
                registry.remove(generatedId);registry.setDirty();
                DungeonSiteAllocator.releaseAll(level,generatedId);
            }
            prior.forEach((p,state)->level.setBlock(p,state,Block.UPDATE_CLIENTS));
            DungeonSiteAllocator.releaseAll(level,lease);
        }
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private NativeOreTrialClientProbe(){}
}
