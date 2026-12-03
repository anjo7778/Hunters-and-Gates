package com.huntersandgates.integration;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TraversalCastPolicyTest {
    @Test void ordinaryLocomotionAndReadinessDoNotBlock(){
        for(String action:List.of("FastRun","FastSwim","BreakfallReady","QuickTurn"))
            assertFalse(TraversalCastPolicy.ownsFullBody(action),action);
    }
    @Test void incompatibleNativeActionsAndUnknownActionsBlock(){
        for(String action:List.of("Crawl","Slide","Vault","Roll","Dodge","ClimbUp","ClingToCliff","ClimbPoles","CatLeap","ChargeJump","Dive",
            "Flipping","HangDown","HideInBlock","HorizontalWallRun","JumpFromBar","RideZipline","SkyDive","Tap","VerticalWallRun","WallJump","WallSlide","StartSwimByCrawl","FutureAction"))
            assertTrue(TraversalCastPolicy.ownsFullBody(action),action);
        assertTrue(TraversalCastPolicy.ownsFullBody(null));
    }
}
