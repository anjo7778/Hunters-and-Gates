package com.huntersandgates.families.sans;

public final class ColossusRidingChecks {
    private static int count;
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);count++;}
    public static void main(String[] args){
        for(int yaw=-360;yaw<=360;yaw+=15)for(int pitch=-90;pitch<=90;pitch+=15)
            for(double forward:new double[]{-2,-1,0,1,2})for(double strafe:new double[]{-2,-1,0,1,2}){
                var input=ColossusRiding.direction(yaw,pitch,forward,strafe);
                check(input.length()<=1.000000001,"Input cannot create diagonal speed boost");
                if(forward==0)check(input.y()==0,"Strafe does not change altitude");
                if(forward==0&&strafe==0)check(input.length()==0,"No automatic motion");
                var step=ColossusMotion.choose(input,.38,true,s->false);
                check(step.length()==0,"Blocked path cannot move rider");
            }
        check(ColossusRiding.direction(0,-30,1,0).y()>0,"Look up and forward climbs");
        check(ColossusRiding.direction(0,30,1,0).y()<0,"Look down and forward descends");
        check(ColossusRiding.direction(0,0,1,0).z()>0,"Forward follows heading");
        check(ColossusRiding.direction(90,0,1,0).x()<0,"Yaw follows heading");
        check(ColossusRiding.direction(0,0,0,1).x()>0,"Strafe follows heading");
        check(ColossusRiding.direction(Double.NaN,0,1,1).length()==0,"Invalid input denied");
        System.out.println("Colossus riding: "+count+" checks passed");
    }
}
