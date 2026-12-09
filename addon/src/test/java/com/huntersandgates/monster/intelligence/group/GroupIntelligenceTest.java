package com.huntersandgates.monster.intelligence.group;

import org.junit.jupiter.api.Test;

final class GroupIntelligenceTest {
    @Test void localCommunicationAndProvenance(){GroupIntelligenceAssertions.localCommunicationAndProvenance();}
    @Test void commandAndCapabilityLimits(){GroupIntelligenceAssertions.commandAndCapabilityLimits();}
    @Test void boundedGroupPersistenceAndReplay()throws Exception{GroupIntelligenceAssertions.boundedGroupPersistenceAndReplay();}
    @Test void maxGroupCapacity()throws Exception{GroupIntelligenceAssertions.maxGroupCapacity();}
    @Test void messengerCannotKnowFutureHomeReports(){GroupIntelligenceAssertions.messengerCannotKnowFutureHomeReports();}
}
