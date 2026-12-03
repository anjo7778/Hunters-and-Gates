package com.huntersandgates.families.sans;
public final class ColossusSkillRulesChecks {
    private static int count;
    private static void check(boolean ok){if(!ok)throw new AssertionError("Check "+count);count++;}
    public static void main(String[] args){
        for(int level=0;level<=10000;level++){
            check(ColossusSkillRules.eligible(true,level,true)==(level>=50));
            check(!ColossusSkillRules.eligible(false,level,true));
            check(!ColossusSkillRules.eligible(true,level,false));
        }
        for(int maximum=1;maximum<=10000;maximum++){
            int cost=ColossusSkillRules.summonCost(maximum);
            check(cost==(maximum*18+99)/100);
            check(ColossusSkillRules.affordable(cost,cost));
            check(!ColossusSkillRules.affordable(cost-.01,cost));
        }
        check(ColossusSkillRules.summonCost(Double.NaN)==-1);
        check(ColossusSkillRules.summonCost(Double.POSITIVE_INFINITY)==-1);
        check(ColossusSkillRules.summonCost(Double.MAX_VALUE)==-1);
        check(ColossusSkillRules.summonCost(0)==-1);
        check(!ColossusSkillRules.affordable(Double.NaN,18));
        check(!ColossusSkillRules.affordable(100,-1));
        System.out.println("Colossus native price and eligibility: "+count+" checks passed");
    }
}
