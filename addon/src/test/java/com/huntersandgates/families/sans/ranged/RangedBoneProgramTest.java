package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class RangedBoneProgramTest {
    @Test void prisonsRequireCompleteDistinctTargetGroupsAndFullWeightedCapacity(){
        assertTrue(RangedBoneProgram.prisonCount(384,RangedBoneProgram.Kind.STANDARD,2,9).isEmpty());
        assertTrue(RangedBoneProgram.prisonCount(384,RangedBoneProgram.Kind.STANDARD,1,16).isEmpty());
        assertTrue(RangedBoneProgram.prisonCount(23,RangedBoneProgram.Kind.HEAVY,2,8).isEmpty());
        assertEquals(8,RangedBoneProgram.prisonCount(24,RangedBoneProgram.Kind.HEAVY,2,0).orElseThrow());
        assertEquals(16,RangedBoneProgram.prisonCount(128,RangedBoneProgram.Kind.COLOSSAL,2,16).orElseThrow());
        assertEquals(128,RangedBoneProgram.prisonCount(384,RangedBoneProgram.Kind.STANDARD,32,0).orElseThrow());
        assertThrows(IllegalArgumentException.class,()->program(RangedPreferences.BonePattern.PRISON,9,RangedBoneProgram.Kind.STANDARD));
        assertThrows(IllegalArgumentException.class,()->program(RangedPreferences.BonePattern.PRISON,16,RangedBoneProgram.Kind.STANDARD));
    }
    @Test void smallBarrageKeepsActualLanesCenteredInsteadOfUsingPhantomBones(){
        for(int count:new int[]{1,2,3,4,7,8,9,12}){
            var p=program(RangedPreferences.BonePattern.BARRAGE,count,RangedBoneProgram.Kind.STANDARD);
            for(int group=0;group<=(count-1)/8;group++){
                int selected=group;var row=p.bones().stream().filter(b->b.emitter()==selected).toList();
                assertEquals(0,row.stream().mapToDouble(b->b.origin().x).average().orElseThrow(),1e-12);
            }
            assertEquals(count,p.weightedPoints());assertEquals(40,p.nativeEntryPrice());
        }
    }
    private RangedBoneProgram.Program program(RangedPreferences.BonePattern pattern,int count,RangedBoneProgram.Kind kind){
        var target=new RangedBoneProgram.Target(UUID.fromString("cd026b8d-ad8a-4a04-92ec-aedc3b066842"),new Vec3(0,1,12),new Vec3(0,2.6,12),Vec3.ZERO);
        return RangedBoneProgram.layout(new Vec3(0,1,0),new Vec3(0,2.6,0),new Vec3(0,0,1),pattern,
                Collections.nCopies(count,kind),Collections.nCopies(count,RangedBoneProgram.Color.WHITE),Collections.nCopies(count,target),100,40);
    }
    @Test void maximumStandardWorkUsesFiniteGroupedEmittersAndEveryPoint(){
        var p=program(RangedPreferences.BonePattern.BARRAGE,384,RangedBoneProgram.Kind.STANDARD);
        assertEquals(384,p.bones().size());assertEquals(384,p.weightedPoints());assertTrue(p.bones().stream().allMatch(b->b.emitter()<64&&b.lastTick()<=1024));
        assertThrows(IllegalArgumentException.class,()->program(RangedPreferences.BonePattern.BARRAGE,49,RangedBoneProgram.Kind.COLOSSAL));
    }
    @Test void realPrimitiveMotionRemainsAlongItsDamageCapsule(){
        for(var pattern:RangedPreferences.BonePattern.values())if(pattern!=RangedPreferences.BonePattern.ADAPTIVE)
            for(var bone:program(pattern,8,RangedBoneProgram.Kind.STANDARD).bones()){
                assertEquals(bone.origin(),bone.baseAt(bone.fireTick()-1));
                if(bone.velocity().lengthSqr()>0)assertTrue(bone.velocity().cross(bone.aim().subtract(bone.origin())).lengthSqr()<1e-12);
            }
    }
    @Test void coloredBonesUseActualTranslationWithAnExclusiveMovementCondition(){
        for(double distance:new double[]{0,.0004,.000401,1,100}){
            boolean blue=RangedBoneProgram.condition(RangedBoneProgram.Color.BLUE,distance),orange=RangedBoneProgram.condition(RangedBoneProgram.Color.ORANGE,distance);
            assertNotEquals(blue,orange);assertTrue(RangedBoneProgram.condition(RangedBoneProgram.Color.WHITE,distance));
        }
        assertFalse(RangedBoneProgram.condition(RangedBoneProgram.Color.BLUE,Double.NaN));
    }
    @Test void selectedOutputAndSizeApplyOnceAcrossTheFinitePaidWorkload(){
        var standard=program(RangedPreferences.BonePattern.BARRAGE,1,RangedBoneProgram.Kind.STANDARD);
        var colossal=program(RangedPreferences.BonePattern.BARRAGE,1,RangedBoneProgram.Kind.COLOSSAL);
        assertEquals(standard.nativeDamage(standard.bones().getFirst())*5,colossal.nativeDamage(colossal.bones().getFirst()),.0001);
        assertThrows(IllegalArgumentException.class,()->standard.nativeDamage(colossal.bones().getFirst()));
    }
}
