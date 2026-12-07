package com.huntersandgates.monarch;

/** Integer construct maintenance, drawn from the existing equipment durability reserve. */
public final class MonarchCreationRepairRules {
    private MonarchCreationRepairRules() {}
    public static int healthForBudget(int budget,float health,float maximum){
        if(budget<2||!Float.isFinite(health)||!Float.isFinite(maximum)||health<=0||maximum<=health)return 0;
        return Math.min(Math.min(2,budget/2),(int)Math.floor(maximum-health));
    }
    public static int unitsForHealth(int restored){
        if(restored<0||restored>2)throw new IllegalArgumentException("Construct repair exceeds a pulse");
        return restored*2;
    }
}
