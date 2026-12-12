package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.AuthorityLedger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RangedAuthorityRulesTest {
    @Test void territoryAndMergedUltimateKeepTheirOriginalRoutes(){
        assertEquals(RangedAuthorityRules.Mode.DOMAIN,RangedAuthorityRules.mode("sans_judgment_domain").orElseThrow());
        assertEquals(RangedAuthorityRules.Mode.GATE,RangedAuthorityRules.mode("sans_gaster_armageddon").orElseThrow());
        assertEquals(RangedAuthorityRules.Mode.GATE,RangedAuthorityRules.mode("sans_skeletal_cataclysm").orElseThrow());
        for(String root:new String[]{"sans_final_judgment","gaster_blaster","sans_gaster_colossus","unknown"})
            assertTrue(RangedAuthorityRules.mode(root).isEmpty());
    }
    @Test void noTerritoryRadiusComesFromMissingOrOldAttunement(){
        for(var mode:RangedAuthorityRules.Mode.values()){
            assertEquals(0,RangedAuthorityRules.radius(mode,null));
            assertEquals(0,RangedAuthorityRules.radius(mode,AuthorityLedger.Stage.ATTUNED));
        }
        assertEquals(16,RangedAuthorityRules.radius(RangedAuthorityRules.Mode.DOMAIN,AuthorityLedger.Stage.PARTIAL));
        assertEquals(32,RangedAuthorityRules.radius(RangedAuthorityRules.Mode.DOMAIN,AuthorityLedger.Stage.COMPLETE));
        assertEquals(32,RangedAuthorityRules.radius(RangedAuthorityRules.Mode.GATE,AuthorityLedger.Stage.PARTIAL));
    }
    @Test void PriceWorkTracksAreaAndActualTargetCountWithinTheBound(){
        var domain=RangedAuthorityRules.Mode.DOMAIN;
        assertEquals(1,RangedAuthorityRules.weight(domain,16,0));
        assertEquals(4,RangedAuthorityRules.weight(domain,32,0));
        assertEquals(5,RangedAuthorityRules.weight(domain,16,16));
        assertEquals(10,RangedAuthorityRules.weight(RangedAuthorityRules.Mode.GATE,32,16));
        assertThrows(IllegalArgumentException.class,()->RangedAuthorityRules.weight(domain,96,0));
        assertThrows(IllegalArgumentException.class,()->RangedAuthorityRules.weight(domain,16,17));
        assertThrows(IllegalArgumentException.class,()->RangedAuthorityRules.weight(domain,16,-1));
    }
    @Test void manifestationIntensityHasAnEarnedMaximumAndFiniteDamage(){
        var low=RangedManifestationRules.Intensity.LOW;var medium=RangedManifestationRules.Intensity.MEDIUM;var full=RangedManifestationRules.Intensity.FULL;
        assertEquals(low,RangedManifestationRules.maximum(null));
        assertEquals(low,RangedManifestationRules.maximum(AuthorityLedger.Stage.ATTUNED));
        assertEquals(medium,RangedManifestationRules.maximum(AuthorityLedger.Stage.PARTIAL));
        assertEquals(full,RangedManifestationRules.maximum(AuthorityLedger.Stage.COMPLETE));
        assertEquals(115,RangedManifestationRules.enhancedDamage(100,low),1e-10);
        assertEquals(130,RangedManifestationRules.enhancedDamage(100,medium));
        assertEquals(150,RangedManifestationRules.enhancedDamage(100,full));
        assertEquals(Float.MAX_VALUE,RangedManifestationRules.enhancedDamage(Float.MAX_VALUE,full));
        assertThrows(IllegalArgumentException.class,()->RangedManifestationRules.enhancedDamage(Double.NaN,full));
    }
    @Test void domainControlBonusIsBoundedWithoutAnIndependentDamageChannel(){
        assertEquals(1,RangedAuthorityRules.gravityMultiplier(null));
        assertEquals(1,RangedAuthorityRules.gravityMultiplier(AuthorityLedger.Stage.ATTUNED));
        assertEquals(1.25,RangedAuthorityRules.gravityMultiplier(AuthorityLedger.Stage.PARTIAL));
        assertEquals(1.35,RangedAuthorityRules.gravityMultiplier(AuthorityLedger.Stage.COMPLETE));
        assertEquals(200,RangedAuthorityRules.GATE_TICKS);
        assertEquals(RangedManifestationRules.INTERVAL_TICKS,RangedAuthorityRules.UPKEEP_TICKS);
    }
    @Test void paidCapacityHasHardBoundsAndCombinedControlNeverMultipliesBonuses(){
        var full=RangedManifestationRules.Intensity.FULL;var medium=RangedManifestationRules.Intensity.MEDIUM;
        assertEquals(8,RangedManifestationRules.enhancedCapacity(8,72,null));
        assertEquals(24,RangedManifestationRules.enhancedCapacity(16,72,full));
        assertEquals(72,RangedManifestationRules.enhancedCapacity(48,72,full));
        assertEquals(384,RangedManifestationRules.enhancedCapacity(256,384,full));
        assertEquals(1.5,RangedManifestationRules.combinedGravity(full,1.35));
        assertEquals(1.5,RangedManifestationRules.combinedGravity(medium,1.25));
        assertEquals(1,RangedManifestationRules.combinedGravity(null,1));
        assertThrows(IllegalArgumentException.class,()->RangedManifestationRules.combinedGravity(full,2));
    }
    @Test void soulControlResistanceKeepsAnActualPositiveWindow(){
        assertEquals(17,RangedManifestationRules.resistedControl(20,null));
        assertEquals(5,RangedManifestationRules.resistedControl(20,RangedManifestationRules.Intensity.FULL));
        assertEquals(1,RangedManifestationRules.resistedControl(1,RangedManifestationRules.Intensity.FULL));
        assertEquals(0,RangedManifestationRules.resistedControl(0,RangedManifestationRules.Intensity.FULL));
    }
}
