package com.huntersandgates.families.sans;

import static com.huntersandgates.families.sans.SansJudgmentNativePlan.*;
import static com.huntersandgates.families.sans.SansJudgmentTimeline.*;

public final class SansJudgmentNativePlanChecks {
    private static int checks;
    private static void check(boolean ok) { checks++; if (!ok) throw new AssertionError("Native plan check "+checks); }
    private static void near(double a,double b) { check(Math.abs(a-b)<1e-8); }
    public static void main(String[] args) {
        checks=0;
        check(bones().size()==6);
        int spawns=0,commands=0;
        for(int age=-20;age<=260;age++) {
            final int t=age;
            var b=spawn(age);var c=command(age);
            check(b.isPresent()==bones().stream().anyMatch(x->x.start()==t));
            check(c.isPresent()==(t==finale().command()||bones().stream().anyMatch(x->x.command()==t)));
            if(b.isPresent())spawns++;
            if(c.isPresent())commands++;
        }
        check(spawns==6&&commands==7);
        int previous=0;
        for(var b:bones()) {
            check(b.slot()>=0&&b.slot()<6);check(b.start()>b.command());
            check(b.impact()==strikes().get(b.slot()).impact());
            check(b.impact()-b.start()==BONE_CHARGE&&b.end()-b.impact()==BONE_FIRE);
            check(b.start()>=previous-1);previous=b.end();
        }
        check(previous<=VOLLEY_START);
        check(VOLLEY_START+VOLLEY_CHARGE+VOLLEY_FIRE<=OVERHEAD_START);
        check(OVERHEAD_START+VOLLEY_CHARGE+VOLLEY_FIRE==DURATION);
        for(int angle=0;angle<360;angle++){
            double h=Math.toRadians(angle);
            var from=new Point(32,70,-19);var to=from.add(new Point(Math.sin(h)*9,2,Math.cos(h)*9));
            var p=plane(from,to,0);var normal=new Point(Math.sin(h),0,Math.cos(h));
            for(var b:bones()){
                var v=p.direction(b.direction());near(v.dot(v),1);near(v.dot(normal),0);
                check(relativeDirection(p,b.direction(),-angle)==b.direction());
                var reversed=relativeDirection(p,b.direction(),180-angle);
                check(reversed==switch(b.direction()){case LEFT->Direction.RIGHT;case RIGHT->Direction.LEFT;default->b.direction();});
            }
            var fallback=plane(from,from,angle);near(fallback.direction(Direction.RIGHT).dot(new Point(Math.sin(-h),0,Math.cos(-h))),0);
        }
        System.out.println("Passed "+checks+" native plan assertions");
    }
}
