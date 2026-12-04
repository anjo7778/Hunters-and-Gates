package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeSocietyAltarPlacementObservationGameTests;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Test-only actual-call observation; this class registers no GameTest. */
@Mixin(targets="fr.saruki.slrdungeons.dungeon.DivineAltars",remap=false)
public abstract class NativeSocietyDivineAltarObservationGameTests {
    @WrapMethod(method="spawnSet(Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/server/level/ServerLevel;)I",require=1)
    private static int huntersgates$set(DungeonMobEntity boss,ServerLevel level,Operation<Integer> original){
        var scope=NativeSocietyAltarPlacementObservationGameTests.beginSet(boss,level);
        int value=0;boolean returned=false;
        try{value=original.call(boss,level);returned=true;return value;}
        finally{NativeSocietyAltarPlacementObservationGameTests.endSet(scope,value,returned);}
    }

    @WrapOperation(method="spawnSet",at=@At(value="INVOKE",target="Lfr/saruki/slrdungeons/dungeon/DivineAltars;findSpot(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;IILjava/util/List;)Lnet/minecraft/world/phys/Vec3;"),require=1)
    private static Vec3 huntersgates$spot(ServerLevel level,DungeonMobEntity boss,int dx,int dz,List<Vec3> taken,Operation<Vec3> original){
        var scope=NativeSocietyAltarPlacementObservationGameTests.beginSpot(level,boss,dx,dz,taken);
        Vec3 value=null;boolean returned=false;
        try{value=original.call(level,boss,dx,dz,taken);returned=true;return value;}
        finally{NativeSocietyAltarPlacementObservationGameTests.endSpot(scope,value,returned);}
    }

    @WrapOperation(method="findSpot",at=@At(value="INVOKE",target="Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;blockPosition()Lnet/minecraft/core/BlockPos;"),require=1)
    private static BlockPos huntersgates$feet(DungeonMobEntity boss,Operation<BlockPos> original){
        var value=original.call(boss);
        NativeSocietyAltarPlacementObservationGameTests.actualFeet(boss,value);
        return value;
    }

    @WrapOperation(method="findSpot",at=@At(value="INVOKE",target="Lfr/saruki/slrdungeons/dungeon/DivineAltars;firstReachable(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Ljava/util/List;Ljava/util/List;)Lnet/minecraft/core/BlockPos;",ordinal=0),require=1)
    private static BlockPos huntersgates$primary(ServerLevel level,DungeonMobEntity boss,List<BlockPos> candidates,List<Vec3> taken,Operation<BlockPos> original){
        var value=original.call(level,boss,candidates,taken);
        NativeSocietyAltarPlacementObservationGameTests.actualReachable(level,boss,"primary",value);
        return value;
    }

    @WrapOperation(method="findSpot",at=@At(value="INVOKE",target="Lfr/saruki/slrdungeons/dungeon/DivineAltars;firstReachable(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Ljava/util/List;Ljava/util/List;)Lnet/minecraft/core/BlockPos;",ordinal=1),require=1)
    private static BlockPos huntersgates$fallback(ServerLevel level,DungeonMobEntity boss,List<BlockPos> candidates,List<Vec3> taken,Operation<BlockPos> original){
        var value=original.call(level,boss,candidates,taken);
        NativeSocietyAltarPlacementObservationGameTests.actualReachable(level,boss,"fallback",value);
        return value;
    }

    @WrapOperation(method="spawnSet",at=@At(value="INVOKE",target="Lfr/saruki/slrdungeons/dungeon/DivineAltars;spawnAltar(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/nbt/CompoundTag;"),require=1)
    private static CompoundTag huntersgates$spawn(ServerLevel level,DungeonMobEntity boss,Vec3 position,Operation<CompoundTag> original){
        var value=original.call(level,boss,position);
        NativeSocietyAltarPlacementObservationGameTests.actualSpawnRecord(level,boss,value);
        return value;
    }
}
