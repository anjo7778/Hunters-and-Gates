package com.huntersandgates.families.sans;

/** Stable, player-only summon eligibility and exact native mana debit. */
public final class ColossusSkillRules {
    public static final String ID="sans_gaster_colossus";
    public static final int LEVEL=50, SUMMON_PERCENT=18, COOLDOWN_TICKS=600;
    private ColossusSkillRules(){}
    public static boolean eligible(boolean player,int level,boolean advanced){return player&&level>=LEVEL&&advanced;}
    /** Native mana debit is integer-valued. An unrepresentable amount must not activate a summon. */
    public static int summonCost(double maximum){
        if(!Double.isFinite(maximum)||maximum<=0)return -1;
        double amount=Math.ceil(maximum*(SUMMON_PERCENT/100.0));
        return amount>=1&&amount<=Integer.MAX_VALUE?(int)amount:-1;
    }
    public static boolean affordable(double current,int cost){return Double.isFinite(current)&&cost>0&&current>=cost;}
}
