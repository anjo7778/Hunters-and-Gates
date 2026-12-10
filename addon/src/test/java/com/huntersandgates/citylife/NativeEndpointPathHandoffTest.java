package com.huntersandgates.citylife;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Value controls only; genuine native retirement/movement is required by GameTests. */
class NativeEndpointPathHandoffTest {
    private static final BlockPos GOAL=new BlockPos(12,80,-4);
    private static Path path(BlockPos end,boolean reachable){return new Path(List.of(new Node(end.getX(),end.getY(),end.getZ())),GOAL,reachable);}
    @Test void onlyTheOriginalPathRetirementWithinItsControlCadenceCanQualify(){
        var path=path(GOAL,true);var proof=new HunterCityTravel.EndpointPath(path,GOAL,100);
        assertFalse(proof.completed(GOAL,100));assertFalse(proof.completed(GOAL,101));
        path.advance();assertTrue(proof.completed(GOAL,101));assertTrue(proof.completed(GOAL,110));
        assertFalse(proof.completed(GOAL,100));assertFalse(proof.completed(GOAL,99));assertFalse(proof.completed(GOAL,111));
        assertFalse(proof.completed(GOAL.east(),101));
        var ancientPath=path(GOAL,true);var ancient=new HunterCityTravel.EndpointPath(ancientPath,GOAL,Long.MIN_VALUE);ancientPath.advance();
        assertFalse(ancient.completed(GOAL,Long.MAX_VALUE));
    }
    @Test void unreachableMismatchedEmptyAndAlreadyRetiredPathsCannotCreateProof(){
        assertThrows(IllegalArgumentException.class,()->new HunterCityTravel.EndpointPath(path(GOAL,false),GOAL,100));
        assertThrows(IllegalArgumentException.class,()->new HunterCityTravel.EndpointPath(path(GOAL.east(),true),GOAL,100));
        assertThrows(IllegalArgumentException.class,()->new HunterCityTravel.EndpointPath(new Path(List.of(),GOAL,true),GOAL,100));
        var retired=path(GOAL,true);retired.advance();assertThrows(IllegalArgumentException.class,()->new HunterCityTravel.EndpointPath(retired,GOAL,100));
    }
}
