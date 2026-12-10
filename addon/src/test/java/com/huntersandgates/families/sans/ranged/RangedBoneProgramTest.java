package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class RangedBoneProgramTest {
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
