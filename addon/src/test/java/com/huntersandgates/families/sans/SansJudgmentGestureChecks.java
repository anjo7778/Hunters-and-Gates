package com.huntersandgates.families.sans;
import java.util.*;
final class SansJudgmentGestureChecks {
    private static int count;
    private static void check(boolean ok){count++;if(!ok)throw new AssertionError("Gesture check "+count);}
    public static void main(String[] args){
        count=0;var poses=new HashSet<SansCastGesture.Angles>();
        check(SansCastGesture.NONE.ordinal()==0&&SansCastGesture.FLICK.ordinal()==1&&SansCastGesture.RAISE.ordinal()==2&&SansCastGesture.SLAM.ordinal()==3);
        for(var dir:SansJudgmentTimeline.Direction.values()){
            var clip=SansCastGesture.judgment(dir);
            check(clip.durationTicks()==10&&clip.animatedJoints().equals(dir==SansJudgmentTimeline.Direction.LEFT?
                    Set.of("Shoulder_L","Arm_L","Hand_L"):Set.of("Shoulder_R","Arm_R","Hand_R")));
            check(poses.add(clip.sample(clip.arm().joint("Shoulder"),.32f)));
            for(var joint:clip.animatedJoints()){
                var keys=clip.keyframes(joint);check(keys.getFirst().seconds()==0&&keys.getLast().seconds()==clip.seconds());
                check(keys.getFirst().rotation().equals(SansCastGesture.Angles.REST)&&keys.getLast().rotation().equals(SansCastGesture.Angles.REST));
                for(int i=1;i<keys.size();i++)check(keys.get(i).seconds()>keys.get(i-1).seconds());
                for(int i=0;i<=100;i++){
                    var a=clip.sample(joint,i/200f);check(Float.isFinite(a.x())&&Float.isFinite(a.y())&&Float.isFinite(a.z()));
                    check(Math.max(Math.abs(a.x()),Math.max(Math.abs(a.y()),Math.abs(a.z())))<=1.6f);
                }
            }
            check(clip.keyframes("Root").isEmpty()&&clip.keyframes("Thigh_R").isEmpty());
        }
        check(SansCastGesture.forAbility("gaster_blaster")==SansCastGesture.FLICK);
        check(SansCastGesture.forAbility("sans_soul_slam")==SansCastGesture.SLAM);
        System.out.println("Passed "+count+" directional gesture assertions");
    }
}
