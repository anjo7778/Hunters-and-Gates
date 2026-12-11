package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedBlasterFrame;
import com.huntersandgates.families.sans.ranged.RangedBlasterGeometryPlan;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedBlasterFrameTest {
    private RangedBlasterFrame valid(){return new RangedBlasterFrame(7,new Vec3(100,64,100),List.of(
            new RangedBlasterFrame.Node(4,RangedBlasterGeometryPlan.Kind.TITAN,new Vec3(100,66,100),new Vec3(120,66,100),
                    24,24,RangedBlasterFrame.Phase.FIRING)));}
    @Test void exactWidthKindAndPaidPhaseRemainBoundedDataWithoutAnEntityPerNode(){
        var original=valid();var decoded=RangedBlasterFrame.decode(original.encode()).orElseThrow();
        assertEquals(original,decoded);assertEquals(4,decoded.nodes().getFirst().beamWidth());
        assertThrows(UnsupportedOperationException.class,()->decoded.nodes().clear());
    }
    @Test void nativeReachBoundarySurvivesFixedPointVisualQuantization(){
        var end=new Vec3(128*Math.cos(.73),0,128*Math.sin(.73));
        var original=new RangedBlasterFrame(1,Vec3.ZERO,List.of(new RangedBlasterFrame.Node(0,
                RangedBlasterGeometryPlan.Kind.STANDARD,Vec3.ZERO,end,8,8,RangedBlasterFrame.Phase.FIRING)));
        var decoded=RangedBlasterFrame.decode(original.encode()).orElseThrow();
        assertTrue(decoded.nodes().getFirst().end().distanceTo(end)<.001);
        assertTrue(decoded.nodes().getFirst().end().length()<128.001);
    }
    @Test void copiedUnknownOrUnboundedNativeFieldsCannotDecodeAsValidVisualInstructions(){
        var future=valid().encode();future.putInt("schema",2);assertTrue(RangedBlasterFrame.decode(future).isEmpty());
        var mistyped=valid().encode();mistyped.putInt("revision",7);assertTrue(RangedBlasterFrame.decode(mistyped).isEmpty());
        var unknown=valid().encode();var raw=unknown.getIntArray("nodes");raw[9]=2;unknown.putIntArray("nodes",raw);
        assertTrue(RangedBlasterFrame.decode(unknown).isEmpty());
        var overflow=valid().encode();raw=overflow.getIntArray("nodes");raw[1]=Integer.MIN_VALUE;overflow.putIntArray("nodes",raw);
        assertTrue(RangedBlasterFrame.decode(overflow).isEmpty());
    }
    @Test void duplicateNodesOrPrematureFiringAreRejectedRatherThanMultiplyingOneSource(){
        var frame=valid();var one=frame.nodes().getFirst();
        assertThrows(IllegalArgumentException.class,()->new RangedBlasterFrame(1,frame.anchor(),List.of(one,one)));
        assertThrows(IllegalArgumentException.class,()->new RangedBlasterFrame.Node(1,RangedBlasterGeometryPlan.Kind.TITAN,
                one.origin(),one.end(),1,24,RangedBlasterFrame.Phase.FIRING));
        var extra=frame.encode();extra.putBoolean("paid",true);assertTrue(RangedBlasterFrame.decode(extra).isEmpty());
    }
}
