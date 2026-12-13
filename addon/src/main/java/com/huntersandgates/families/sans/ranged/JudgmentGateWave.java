package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.world.phys.Vec3;

/** Snapshot geometry only. A reversal after commitment can beat the entire volley. */
final class JudgmentGateWave {
    private JudgmentGateWave(){}
    static boolean append(List<RangedBoneProgram.Bone> bones,JudgmentGateLayout.Zone zone,
                          Vec3 origin,Vec3 caster,Vec3 eye,Vec3 velocity){
        var axis=eye.subtract(caster);
        var side=new Vec3(-axis.z,0,axis.x).normalize();
        if(side.lengthSqr()<.9)side=new Vec3(1,0,0);
        double drift=velocity.dot(side);
        double guess=Math.abs(drift)<.03?(zone.index()%2==0?1:-1):Math.signum(drift);
        for(int i=0;i<3;i++){
            var kind=zone.heavy()&&i==0?RangedBoneProgram.Kind.HEAVY:RangedBoneProgram.Kind.STANDARD;
            // Current line, likely exit, then a possible cutback. Vary the
            // lead within the same four-tick visual observation bound.
            double offset=i==0?0:i==1?1.25*guess:-1.25*guess;
            var aim=eye.add(velocity.scale(i==0?2:i==1?4:1)).add(side.scale(offset));
            var delta=aim.subtract(origin);
            if(delta.lengthSqr()<.01||delta.length()>RangedGatePlanning.RANGE
                    ||caster.distanceTo(aim)>RangedGatePlanning.RANGE)return false;
            int travel=(int)Math.ceil(Math.max(0,delta.length()-kind.length)/.85);
            int launch=Math.max(kind.charge,zone.fireTick()-6+i*2-travel);
            if(bones.size()>zone.index()*3)launch=Math.max(launch,bones.getLast().fireTick()+1);
            if(launch+18>=RangedGatePlanning.LIFETIME||travel>18)return false;
            bones.add(new RangedBoneProgram.Bone(bones.size(),zone.index(),kind,RangedBoneProgram.Color.WHITE,
                    zone.target(),origin,aim,delta.normalize().scale(.85),launch,launch+18));
        }
        return true;
    }

    // Match the server's swept rod on each tick. Stop at the first loaded
    // obstruction even if the predicted tip would continue past it.
    static List<RangedThreatTrajectory.Segment> forecast(RangedBoneProgram.Bone b,int age,Vec3 clippedEnd){
        var segments=new ArrayList<RangedThreatTrajectory.Segment>();
        var start=b.baseAt(age);
        double limit=start.distanceToSqr(clippedEnd);
        for(int t=Math.max(age+1,b.fireTick());t<=Math.min(age+4,b.lastTick());t++){
            var from=b.baseAt(t-1);
            if(start.distanceToSqr(from)>=limit)break;
            var tip=b.tipAt(t);
            boolean blocked=start.distanceToSqr(tip)>=limit;
            segments.add(new RangedThreatTrajectory.Segment(t-age,from,blocked?clippedEnd:tip,b.kind().radius*2));
            if(blocked)break;
        }
        return segments;
    }
}
