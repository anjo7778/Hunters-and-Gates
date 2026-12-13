package com.huntersandgates.monarch;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

final class MonarchTrialRewardPreparationTest {
    @Test void provisionalAmountsFollowAuthoredNativeXpCurve() {
        assertEquals(8*(79*79-75*75),MonarchTrialRewardRules.amount("PARTIAL"));
        assertEquals(8*(108*108-100*100),MonarchTrialRewardRules.amount("COMPLETE"));
        assertEquals(8*(162*162-150*150),MonarchTrialRewardRules.amount("DIVINE"));
        for(var stage:new String[]{"DISCOVERY","ATTUNEMENT","UNKNOWN"})
            assertTrue(MonarchTrialRewardRules.credit(157.31,stage).isEmpty());
        assertEquals(157.31+4928,MonarchTrialRewardRules.credit(157.31,"PARTIAL").orElseThrow(),1e-7);
        for(double invalid:new double[]{-1,Double.NaN,Double.POSITIVE_INFINITY,Double.MAX_VALUE,Math.scalb(1.0,54)})
            assertTrue(MonarchTrialRewardRules.credit(invalid,"DIVINE").isEmpty());
    }
    @Test void receiptValidationRefusesMalformedAndForeignEntries() {
        var owner=UUID.randomUUID();
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putUUID("owner",owner);
        tag.putUUID("attempt",UUID.randomUUID());tag.putUUID("receipt",UUID.randomUUID());tag.putInt("xp",4928);
        var all=new CompoundTag();all.put("iron_body/PARTIAL",tag.copy());
        assertTrue(MonarchAuthorityRewards.valid(all,owner));
        assertFalse(MonarchAuthorityRewards.valid(all,UUID.randomUUID()));
        var bad=all.copy();bad.getCompound("iron_body/PARTIAL").putInt("xp",4929);
        assertFalse(MonarchAuthorityRewards.valid(bad,owner));
        bad=all.copy();bad.getCompound("iron_body/PARTIAL").putUUID("receipt",new UUID(0,0));
        assertFalse(MonarchAuthorityRewards.valid(bad,owner));
        bad=all.copy();bad.put("iron_body/DISCOVERY",tag.copy());
        assertFalse(MonarchAuthorityRewards.valid(bad,owner));
        bad=all.copy();bad.putString("frost/DIVINE","forged");
        assertFalse(MonarchAuthorityRewards.valid(bad,owner));
    }
    @Test void recoveryRecommendationsUseActualCondition() {
        assertTrue(MonarchTrialPreparationRules.injured(1.6,100));
        assertTrue(MonarchTrialPreparationRules.injured(79.99,100));
        assertFalse(MonarchTrialPreparationRules.injured(80,100));
        assertFalse(MonarchTrialPreparationRules.injured(Double.NaN,100));
        assertFalse(MonarchTrialPreparationRules.foodSupportsRecovery(13,true));
        assertTrue(MonarchTrialPreparationRules.foodSupportsRecovery(18,true));
        assertFalse(MonarchTrialPreparationRules.foodSupportsRecovery(20,false));
        assertTrue(MonarchTrialPreparationRules.lowMana(49,100));
        assertFalse(MonarchTrialPreparationRules.lowMana(50,100));
        assertTrue(MonarchTrialPreparationRules.needsRepair(80,100));
        assertFalse(MonarchTrialPreparationRules.needsRepair(79,100));
    }
}
