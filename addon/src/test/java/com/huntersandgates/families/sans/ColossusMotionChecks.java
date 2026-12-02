package com.huntersandgates.families.sans;

import static com.huntersandgates.families.sans.ColossusMotion.*;

public final class ColossusMotionChecks {
    private static int checks;
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    public static void main(String[] args){
        for(int x=-4;x<=4;x++)for(int y=-4;y<=4;y++)for(int z=-4;z<=4;z++){
            Step goal=new Step(x,y,z);
            Step move=choose(goal,.3,true,s->true);
            check(move.length()<=.300000001,"Flight is bounded");
            check(move.length()<=goal.length()+1e-9,"No overshooting destination");
            check(move.x()*x+move.y()*y+move.z()*z>=0,"Direct flight goes toward goal");
            check(choose(goal,.3,false,s->true).y()==0,"Ground step has no vertical motion");
            check(choose(goal,.3,true,s->false).equals(Step.ZERO),"No movement through unavailable terrain");
        }
        Step direct=choose(new Step(5,2,0),.25,true,s->s.y()==0);
        check(direct.x()>0&&direct.y()==0,"Blocked direct ascent falls back to horizontal");
        Step altitude=choose(new Step(5,2,0),.25,true,s->s.x()==0&&s.z()==0&&s.y()>0);
        check(altitude.y()>0,"Blocked horizontal path can ascend");
        Step detour=choose(new Step(5,0,0),.25,false,s->s.z()>0);
        check(detour.x()>0&&detour.z()>0,"Ground detour only on clear volume");
        check(choose(new Step(0,0,0),.3,true,s->true).equals(Step.ZERO),"Idle remains stationary");
        check(choose(new Step(1,0,0),Double.NaN,true,s->true).equals(Step.ZERO),"Invalid speed denied");
        check(choose(new Step(1,0,0),1,true,s->true).equals(Step.ZERO),"Excessive speed denied");
        check(choose(new Step(Double.MAX_VALUE,Double.MAX_VALUE,0),.3,true,s->true).equals(Step.ZERO),"Overflow direction denied");
        System.out.println("Colossus movement: "+checks+" checks passed");
    }
}
