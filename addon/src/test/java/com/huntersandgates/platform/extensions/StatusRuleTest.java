package com.huntersandgates.platform.extensions;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Pure capability boundaries: deliberately independent of Minecraft entity/registry classes. */
class StatusRuleTest {
    @Test void exactEffectAndFiniteBoundsAreRequired(){
        var rule=new StatusRule("minecraft:slow_falling",StatusRule.Relation.SELF,0,120);
        assertTrue(rule.permits("minecraft:slow_falling",StatusRule.Target.SELF,0,120));
        assertFalse(rule.permits("minecraft:levitation",StatusRule.Target.SELF,0,120));
        assertFalse(rule.permits("minecraft:slow_falling",StatusRule.Target.SELF,1,120));
        assertFalse(rule.permits("minecraft:slow_falling",StatusRule.Target.SELF,0,121));
        assertFalse(rule.permits("minecraft:slow_falling",StatusRule.Target.SELF,-1,120));
        assertFalse(rule.permits("minecraft:slow_falling",StatusRule.Target.SELF,0,0));
        assertFalse(rule.permits("minecraft:slow_falling",null,0,120));
    }
    @Test void relationsNeverBroadenIntoUnreviewedTargets(){
        var self=new StatusRule("minecraft:slow_falling",StatusRule.Relation.SELF,0,120);
        var ally=new StatusRule("minecraft:slow_falling",StatusRule.Relation.ALLY_OR_SELF,0,120);
        var hostile=new StatusRule("minecraft:slowness",StatusRule.Relation.HOSTILE,4,120);
        for(var target:StatusRule.Target.values()){
            assertEquals(target==StatusRule.Target.SELF,self.permits(self.effectId(),target,0,10));
            assertEquals(target==StatusRule.Target.SELF||target==StatusRule.Target.ALLY,ally.permits(ally.effectId(),target,0,10));
            assertEquals(target==StatusRule.Target.HOSTILE,hostile.permits(hostile.effectId(),target,4,10));
        }
    }
    @Test void rulesRejectMalformedIdsNullsAndExcessiveAmplificationOrDuration(){
        for(String id:new String[]{"slow_falling","minecraft:Slow_Falling","minecraft:","a:b:c","a:b c"})
            assertThrows(IllegalArgumentException.class,()->new StatusRule(id,StatusRule.Relation.SELF,0,1));
        assertThrows(IllegalArgumentException.class,()->new StatusRule(null,StatusRule.Relation.SELF,0,1));
        assertThrows(IllegalArgumentException.class,()->new StatusRule("minecraft:slow_falling",null,0,1));
        for(int amplifier:new int[]{-1,5})assertThrows(IllegalArgumentException.class,()->new StatusRule("minecraft:slow_falling",StatusRule.Relation.SELF,amplifier,1));
        for(int ticks:new int[]{0,-1,1201})assertThrows(IllegalArgumentException.class,()->new StatusRule("minecraft:slow_falling",StatusRule.Relation.SELF,0,ticks));
    }
    @Test void reviewedCapabilitiesAreImmutableSnapshotsAndEmptyIsDenied(){
        var rules=new ArrayList<StatusRule>();var rule=new StatusRule("minecraft:slow_falling",StatusRule.Relation.SELF,0,120);
        rules.add(rule);var snapshot=StatusRule.reviewed(rules,120);rules.clear();
        assertEquals(Set.of(rule),snapshot);assertThrows(UnsupportedOperationException.class,()->snapshot.clear());
        assertTrue(StatusRule.reviewed(List.of(),120).isEmpty());
    }
    @Test void registrationRejectsAmbiguousOrUnboundedRuleCollections(){
        var self=new StatusRule("minecraft:slow_falling",StatusRule.Relation.SELF,0,120);
        var ally=new StatusRule("minecraft:slow_falling",StatusRule.Relation.ALLY_OR_SELF,0,120);
        assertThrows(IllegalArgumentException.class,()->StatusRule.reviewed(List.of(self,ally),120));
        assertThrows(IllegalArgumentException.class,()->StatusRule.reviewed(List.of(self),119));
        assertThrows(IllegalArgumentException.class,()->StatusRule.reviewed(null,120));
        assertThrows(IllegalArgumentException.class,()->StatusRule.reviewed(Arrays.asList((StatusRule)null),120));
        var excessive=new ArrayList<StatusRule>();for(int i=0;i<9;i++)excessive.add(new StatusRule("reviewed:effect_"+i,StatusRule.Relation.SELF,0,10));
        assertThrows(IllegalArgumentException.class,()->StatusRule.reviewed(excessive,120));
    }
}
