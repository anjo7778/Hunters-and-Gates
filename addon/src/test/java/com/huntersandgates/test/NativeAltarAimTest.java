package com.huntersandgates.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeAltarAimTest {
    private static BlockHitResult clip(Vec3 eye,Vec3 end) {
        BlockPos block=new BlockPos(4123,100,4246);
        return BlockGetter.traverseBlocks(eye,end,block,
            (target,at)->at.equals(target)?Shapes.block().clip(eye,end,at):null,
            target->BlockHitResult.miss(end,Direction.WEST,BlockPos.containing(end)));
    }
    @Test void capturedNativeAimHitsTheCornerThatTheIdealDoubleRayMisses() {
        // Original failed world, same eye/altar centre and actual native direction.
        // The real player pick remains authoritative in the native fixture.
        Vec3 eye=new Vec3(4125.5,100.62000000476837,4246.5);
        Vec3 aim=new Vec3(4122.5,100.10000002384186,4245.5);
        var rotation=NativeAltarAim.toward(eye,aim);
        assertEquals(9.337846F,rotation.pitch());
        assertEquals(108.43497F,rotation.yaw());
        var actualRecordedDirection=new Vec3(-0.9361547231674194,-0.16217021644115448,-0.3119538426399231);
        assertEquals(HitResult.Type.MISS,clip(eye,eye.add(aim.subtract(eye).normalize().scale(3))).getType());
        var nativeHit=clip(eye,eye.add(actualRecordedDirection.scale(3)));
        assertEquals(HitResult.Type.BLOCK,nativeHit.getType());
        assertEquals(new BlockPos(4123,100,4246),nativeHit.getBlockPos());
        assertEquals(4246.000156595507,nativeHit.getLocation().z);
    }
}
