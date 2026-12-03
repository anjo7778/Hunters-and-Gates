package com.huntersandgates.formation;

import com.huntersandgates.formation.FormationLayout.Point;
import com.huntersandgates.families.sans.SkeletalCataclysmRules;

/** Bounded original field arrangements for the licensed FxUndertale bone mesh. */
public final class BoneLayout {
    public enum Pattern { SPIKES,WALL,PRISON,WAVE,ARMOR,BLUE,STORM,AUTONOMOUS,CATACLYSM }
    private BoneLayout(){}
    public static Point offset(Pattern pattern,int index,int count,Point aim,int age,int charge){
        if(count<1||count>64||index<0||index>=count)throw new IllegalArgumentException("Invalid bone allocation");
        var forward=new Point(aim.x(),0,aim.z()).normal();var side=new Point(forward.z(),0,-forward.x());
        double angle=index*Math.PI*2/count;
        Point result=switch(pattern){
            case WALL -> side.scale((index%8-(Math.min(count,8)-1)*.5)*.7).add(Point.UP.scale(index/8*1.6));
            case WAVE -> side.scale((index-(count-1)*.5)*.65).add(forward.scale(Math.min(16,Math.max(0,age-charge)*.3)));
            case PRISON -> side.scale(Math.cos(angle)*1.7).add(forward.scale(Math.sin(angle)*1.7));
            case ARMOR -> side.scale(Math.cos(angle+age*.025)*1.1).add(forward.scale(Math.sin(angle+age*.025)*1.1));
            case STORM -> side.scale(Math.cos(angle+age*.06)*(1+index%3*.8)).add(forward.scale(Math.sin(angle+age*.06)*(1+index%3*.8))).add(Point.UP.scale(index%3*.35));
            case BLUE -> side.scale(Math.cos(angle)*1.4).add(forward.scale(Math.sin(angle)*1.4));
            case CATACLYSM -> {
                if(count!=SkeletalCataclysmRules.NODES)throw new IllegalArgumentException("Invalid Cataclysm allocation");
                double a=SkeletalCataclysmRules.angle(index),r=SkeletalCataclysmRules.radius(index);
                yield new Point(Math.cos(a)*r,0,Math.sin(a)*r);
            }
            case SPIKES,AUTONOMOUS -> side.scale(Math.cos(angle)*.6).add(forward.scale(Math.sin(angle)*.6));
        };
        return result.lengthSquared()>256?result.normal().scale(16):result;
    }
}
