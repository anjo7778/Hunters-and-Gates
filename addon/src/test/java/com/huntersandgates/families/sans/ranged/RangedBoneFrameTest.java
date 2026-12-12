package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class RangedBoneFrameTest {
    private RangedBoneFrame frame(){
        var nodes=new ArrayList<RangedBoneFrame.Node>();
        for(int i=0;i<384;i++)nodes.add(new RangedBoneFrame.Node(i,RangedBoneProgram.Kind.values()[i%3],RangedBoneProgram.Color.values()[i%3],new Vec3(i*.1,2,3),new Vec3(i*.1,4,3),i%2==0));
        return new RangedBoneFrame(8,new Vec3(0,2,0),nodes);
    }
    @Test void maximumFrameRetainsEveryPrimitiveAndGameplayColorWithinQuantization(){
        var original=frame();var decoded=RangedBoneFrame.decode(original.encode()).orElseThrow();assertEquals(384,decoded.nodes().size());assertEquals(original.revision(),decoded.revision());
        for(int i=0;i<384;i++){
            var a=original.nodes().get(i);var b=decoded.nodes().get(i);assertEquals(a.id(),b.id());assertEquals(a.color(),b.color());assertEquals(a.kind(),b.kind());assertEquals(a.charging(),b.charging());
            assertTrue(a.base().distanceTo(b.base())<=.0003);assertTrue(a.tip().distanceTo(b.tip())<=.0003);
        }
    }
    @Test void futureOrOversizedOrMalformedFrameDoesNotBecomeAVisual(){
        var future=frame().encode();future.putInt("schema",2);assertTrue(RangedBoneFrame.decode(future).isEmpty());
        var oversized=frame().encode();oversized.putIntArray("nodes",new int[3850]);assertTrue(RangedBoneFrame.decode(oversized).isEmpty());
        var wrong=frame().encode();wrong.putString("revision","8");assertTrue(RangedBoneFrame.decode(wrong).isEmpty());
        var unknown=frame().encode();unknown.putInt("server_damage",100);assertTrue(RangedBoneFrame.decode(unknown).isEmpty());
    }
    @Test void duplicateIdentityAndUnboundedCoordinatesCannotEnterDecodedFrame(){
        var duplicate=frame().encode();var raw=duplicate.getIntArray("nodes");raw[10]=raw[0];duplicate.putIntArray("nodes",raw);assertTrue(RangedBoneFrame.decode(duplicate).isEmpty());
        var escaped=frame().encode();raw=escaped.getIntArray("nodes");raw[4]=Integer.MIN_VALUE;escaped.putIntArray("nodes",raw);assertTrue(RangedBoneFrame.decode(escaped).isEmpty());
        var unknown=frame().encode();raw=unknown.getIntArray("nodes");raw[2]=3;unknown.putIntArray("nodes",raw);assertTrue(RangedBoneFrame.decode(unknown).isEmpty());
    }
}
