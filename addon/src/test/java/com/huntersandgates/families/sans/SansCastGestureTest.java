package com.huntersandgates.families.sans;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SansCastGestureTest {
    @Test void originalClipsAreFiniteArmOnlyAndReturnToRest(){
        for(var gesture:SansCastGesture.values())if(gesture!=SansCastGesture.NONE){
            assertTrue(gesture.durationTicks()>=8&&gesture.durationTicks()<=10);
            assertEquals(gesture==SansCastGesture.JUDGMENT_LEFT?Set.of("Shoulder_L","Arm_L","Hand_L"):
                    Set.of("Shoulder_R","Arm_R","Hand_R"),gesture.animatedJoints());
            for(String joint:gesture.animatedJoints()){
                var keys=gesture.keyframes(joint);assertEquals(SansCastGesture.Angles.REST,keys.getFirst().rotation());
                assertEquals(SansCastGesture.Angles.REST,keys.getLast().rotation());assertEquals(gesture.seconds(),keys.getLast().seconds());
                for(int i=1;i<keys.size();i++)assertTrue(keys.get(i).seconds()>keys.get(i-1).seconds());
                assertEquals(SansCastGesture.Angles.REST,gesture.sample(joint,-1));assertEquals(SansCastGesture.Angles.REST,gesture.sample(joint,gesture.seconds()+1));
            }
        }
    }
    @Test void automaticMobilityAndOtherFamiliesDoNotAcquireCastGestures(){
        for(String id:Set.of("shortcut","sans_chain_shortcut","sans_emergency_shortcut","sans_instinctive_dodge","sans_karmic_retribution","fire_1","missing"))
            assertEquals(SansCastGesture.NONE, SansCastGesture.forAbility(id));
        assertEquals(SansCastGesture.NONE, SansCastGesture.forAbility(null));
        assertEquals(SansCastGesture.FLICK,SansCastGesture.forAbility("gaster_blaster"));
        assertEquals(SansCastGesture.RAISE,SansCastGesture.forAbility("sans_blue_soul"));
        assertEquals(SansCastGesture.SLAM,SansCastGesture.forAbility("sans_soul_slam"));
    }
    @Test void raisedAndDownwardMotionsHaveDifferentDirectionsAndBoundedSamples(){
        assertTrue(SansCastGesture.RAISE.sample("Shoulder_R",.2f).x()>SansCastGesture.RAISE.sample("Shoulder_R",.32f).x());
        assertTrue(SansCastGesture.SLAM.sample("Shoulder_R",.08f).x()<SansCastGesture.SLAM.sample("Shoulder_R",.20f).x());
        for(var gesture:SansCastGesture.values())for(String joint:gesture.animatedJoints())for(int tick=0;tick<=40;tick++){
            var angle=gesture.sample(joint,tick/100f);assertTrue(Float.isFinite(angle.x())&&Float.isFinite(angle.y())&&Float.isFinite(angle.z()));
        }
    }
    @Test void judgmentLeftMirrorsTheWholeRightArmAndNeverKeysTheOtherSide(){
        var left=SansCastGesture.JUDGMENT_LEFT;var right=SansCastGesture.JUDGMENT_RIGHT;
        assertEquals(SansCastGesture.Arm.LEFT,left.arm());
        assertEquals(SansCastGesture.Arm.RIGHT,right.arm());
        for(String part:Set.of("Shoulder","Arm","Hand")){
            assertTrue(left.keyframes(part+"_R").isEmpty());assertTrue(right.keyframes(part+"_L").isEmpty());
            for(float time:new float[]{.04f,.10f,.19f,.28f,.40f,.46f}){
                var l=left.sample(part+"_L",time);var r=right.sample(part+"_R",time);
                assertEquals(r.x(),l.x(),.00001f);assertEquals(-r.y(),l.y(),.00001f);assertEquals(-r.z(),l.z(),.00001f);
            }
        }
        assertTrue(left.sample("Shoulder_L",.32f).y()>.8f);
        assertTrue(right.sample("Shoulder_R",.32f).y()<-.8f);
        assertTrue(SansCastGesture.JUDGMENT_UP.sample("Shoulder_R",.32f).x()<
                SansCastGesture.JUDGMENT_DOWN.sample("Shoulder_R",.32f).x());
        for(var gesture:SansCastGesture.values())for(String joint:Set.of("Root","Torso","Head","Thigh_L","Thigh_R"))
            assertTrue(gesture.keyframes(joint).isEmpty(),gesture+" keys "+joint);
    }
}
