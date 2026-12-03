package com.huntersandgates.families.sans;

public final class OsteoforgeSkillRulesChecks {
    private static int count;
    private static void check(boolean b){if(!b)throw new AssertionError("Check "+count);count++;}
    public static void main(String[] args){
        for(int max=1;max<=100000;max++){
            check(OsteoforgeSkillRules.price(max)==(max+19)/20);
        }
        check(OsteoforgeSkillRules.price(0)==-1);check(OsteoforgeSkillRules.price(Double.NaN)==-1);
        check(OsteoforgeSkillRules.price(Double.POSITIVE_INFINITY)==-1);check(OsteoforgeSkillRules.price(Double.MAX_VALUE)==-1);
        check(!OsteoforgeSkillRules.eligible(false,10000));check(!OsteoforgeSkillRules.eligible(true,4));check(OsteoforgeSkillRules.eligible(true,5));
        for(boolean morph:new boolean[]{false,true})for(int i=-20;i<=240;i++){
            var p=OsteoforgeSkillRules.pose(i/10d,morph);check(p.rise()>=0&&p.rise()<=1);check(p.flight()>=0&&p.flight()<=1);check(p.morph()>=0&&p.morph()<=1);check(p.scale()>=.1&&p.scale()<=1);
        }
        check(OsteoforgeSkillRules.pose(8,false).rise()==0);check(OsteoforgeSkillRules.pose(15,false).rise()==1);
        check(OsteoforgeSkillRules.pose(15,false).flight()==0);check(OsteoforgeSkillRules.pose(19,false).flight()==1);
        check(OsteoforgeSkillRules.pose(0,true).morph()==0);check(OsteoforgeSkillRules.pose(12,true).morph()==1);
        System.out.println("Osteoforge pricing and presentation: "+count+" checks passed");
    }
}
