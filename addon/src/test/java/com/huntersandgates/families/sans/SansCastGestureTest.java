package com.huntersandgates.families.sans;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SansCastGestureTest {
    @Test void rangedPlaybackSurvivesTimeSyncWithoutReplayingOrExtending(){
        var aim=SansCastGesture.AIM;
        assertEquals(1,aim.presentationAge(-1,1,1));
        assertEquals(4,aim.presentationAge(200,4,4));
        assertEquals(9,aim.presentationAge(0,9,9));
        assertEquals(10,aim.presentationAge(0,0,10));
        assertEquals(10,aim.presentationAge(0,-1,2));
        assertEquals(10,aim.presentationAge(0,10,9));
        assertEquals(7,SansCastGesture.FLICK.presentationAge(7,3,4));
    }
    @Test void distinctRangedClipsPreserveLegacyIdsAndNeverMoveTheRoot(){
        assertEquals(0,SansCastGesture.NONE.ordinal());
        assertEquals(1,SansCastGesture.FLICK.ordinal());
        assertEquals(2,SansCastGesture.RAISE.ordinal());
        assertEquals(3,SansCastGesture.SLAM.ordinal());
        var poses=new java.util.HashSet<SansCastGesture.Angles>();
        for(var clip:SansCastGesture.values())if(clip.ranged()){
            assertTrue(poses.add(clip.sample("Shoulder_R",clip.seconds()*.65f)));
            for(int i=0;i<=100;i++){
                float time=clip.seconds()*i/100f;
                assertEquals(SansCastGesture.Angles.REST,clip.sample("Root",time));
                assertEquals(SansCastGesture.Angles.REST,clip.sample("Leg_R",time));
                for(var joint:clip.animatedJoints()){
                    var a=clip.sample(joint,time);
                    assertTrue(Float.isFinite(a.x())&&Float.isFinite(a.y())&&Float.isFinite(a.z()));
                }
            }
        }
        assertEquals(6,poses.size());
    }
    @Test void aimingHandMovesThroughExtensionAndRelease(){
        var clip=SansCastGesture.AIM;
        assertEquals(10,clip.durationTicks());
        for(var joint:clip.animatedJoints()){
            var early=clip.sample(joint,3.14f/20);
            var extended=clip.sample(joint,.325f);
            var release=clip.sample(joint,.40f);
            assertNotEquals(early,extended);assertNotEquals(extended,release);
            assertNotEquals(SansCastGesture.Angles.REST,release);
            assertNotEquals(release,clip.sample(joint,.45f));
            assertEquals(SansCastGesture.Angles.REST,clip.sample(joint,.50f));
        }
    }
    @Test void originalClipsAreFiniteArmOnlyAndReturnToRest(){
        for(var gesture:SansCastGesture.values())if(gesture!=SansCastGesture.NONE){
            assertTrue(gesture.durationTicks()>=8&&gesture.durationTicks()<=10);
            assertEquals(Set.of("Shoulder_R","Arm_R","Hand_R"),gesture.animatedJoints());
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
}
