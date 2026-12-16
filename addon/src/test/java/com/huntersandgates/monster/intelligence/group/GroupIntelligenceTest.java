package com.huntersandgates.monster.intelligence.group;

import com.huntersandgates.monster.intelligence.model.*;
import com.huntersandgates.monster.intelligence.model.TacticalContext.Action;
import java.io.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class GroupIntelligenceTest {
    private static final IntelligenceSettings SETTINGS = IntelligenceSettings.defaults();
    private static final UUID HUNTER = new UUID(41, 9);
    private static final Observation.Point INITIAL = new Observation.Point(4, 64, 0);
    private static final Observation.Point REPORTED = new Observation.Point(9, 64, 2);

    private static MonsterMind member(long id, int leadership) {
        var traits = new CognitionTraits(65,75,60,75,70,70,75,60,80,leadership,60,80,
                CognitionTraits.Personality.LOYAL);
        return new MonsterMind(new UUID(41, id), traits);
    }

    private static GroupTactics.Member present(MonsterMind mind) {
        return new GroupTactics.Member(mind.id(), mind.traits(), 1, true, false, false, true, true, false);
    }

    private static GroupCommunication.Contact call(MonsterMind sender, MonsterMind receiver, int distance, boolean heard) {
        return new GroupCommunication.Contact(sender.id(), receiver.id(), new Observation.Point(0,64,0),
                new Observation.Point(distance,64,0), true, true, GroupCommunication.Channel.CALL,
                heard, true, 12, .75, false);
    }

    private static MonsterMind restart(MonsterMind mind) throws IOException {
        var bytes = new ByteArrayOutputStream();
        mind.write(new DataOutputStream(bytes));
        return MonsterMind.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
    }

    private static Decision unseen(MonsterMind mind, long now) {
        return mind.decide(TacticalContext.builder(now).target(HUNTER, false, false, 0)
                .actions(Action.SEARCH, Action.OBSERVE).build(), SETTINGS);
    }

    @Test void commandDoesNotBroadcastAPositionAndOnlyRealContactSupportsSearch() throws IOException {
        var leader = member(1, 95);
        var deputy = member(2, 70);
        var scout = member(3, 40);
        var plan = GroupTactics.plan(List.of(present(leader), present(deputy), present(scout)), null, 0, false, false);
        assertEquals(leader.id(), plan.commander().orElseThrow());
        for (var mind : List.of(leader, deputy)) {
            assertTrue(mind.refreshTarget(new MonsterMind.TargetMemory(HUNTER, INITIAL, 1,
                    Observation.Sense.VISUAL, .95, mind.id()), 1, SETTINGS));
            assertNull(unseen(mind, 500).targetId());
        }
        var fact = new Observation(new UUID(42, 1), HUNTER, scout.id(), "charge", Observation.Sense.VISUAL,
                Observation.Outcome.SEEN, 500, REPORTED, .9);
        assertTrue(scout.observe(fact, 500, SETTINGS));
        assertEquals(0, GroupCommunication.communicate(scout, deputy, call(scout, deputy, 13, true), 510, SETTINGS));
        assertEquals(0, GroupCommunication.communicate(scout, deputy, call(scout, deputy, 8, false), 510, SETTINGS));
        assertEquals(Action.OBSERVE, unseen(deputy, 510).action());
        var link = call(scout, deputy, 12, true);
        assertEquals(1, GroupCommunication.communicate(scout, deputy, link, 510, SETTINGS));
        assertEquals(Action.SEARCH, unseen(deputy, 510).action());
        assertEquals(0, GroupCommunication.communicate(deputy, leader, call(deputy, leader, 5, true), 511, SETTINGS));
        assertNull(unseen(leader, 511).targetId());

        // Rebuild from local members only. An unloaded commander is not a witnessed casualty.
        deputy = restart(deputy);
        scout = restart(scout);
        // A new runtime entry has no retained target UUID. Memory alone cannot nominate a live Hunter.
        var unbound = deputy.decide(TacticalContext.builder(600).actions(Action.SEARCH, Action.OBSERVE).build(), SETTINGS);
        assertEquals(Action.OBSERVE, unbound.action());
        assertNull(unbound.targetId());
        var local = GroupTactics.plan(List.of(present(deputy), present(scout)), null, 0, false, false);
        assertEquals(deputy.id(), local.commander().orElseThrow());
        assertFalse(local.succession());
        assertTrue(local.forMember(leader.id()).isEmpty());
        assertEquals(0, GroupCommunication.communicate(scout, deputy, link, 600, SETTINGS));
        var memory = deputy.target(HUNTER, 700, SETTINGS).orElseThrow();
        assertEquals(REPORTED, memory.position());
        assertEquals(500, memory.observedTick());
        assertEquals(scout.id(), memory.sourceId());
        assertEquals(Observation.Sense.ALLY_REPORT, memory.sense());
        assertEquals(Action.SEARCH, unseen(deputy, 700).action());
        assertEquals(Action.OBSERVE, unseen(deputy, 701).action());
        assertNull(unseen(deputy, 701).targetId());
        assertNull(unseen(restart(leader), 701).targetId());
        var noise = new Observation(new UUID(42, 3), null, deputy.id(), "footstep", Observation.Sense.AUDITORY,
                Observation.Outcome.SEEN, 702, INITIAL, .35);
        assertTrue(deputy.observe(noise, 702, SETTINGS));
        var anonymous = unseen(deputy, 702);
        assertEquals(Action.SEARCH, anonymous.action());
        assertNull(anonymous.targetId());
        assertTrue(GroupCommunication.reports(deputy, leader, call(deputy, leader, 4, true), 702, SETTINGS).isEmpty());
    }

    @Test void staleCallCannotDisplaceLongerLivedVisualMemoryAcrossGroupReload() throws IOException {
        var scout = member(3, 40);
        var deputy = member(2, 70);
        assertTrue(deputy.refreshTarget(new MonsterMind.TargetMemory(HUNTER, INITIAL, 10,
                Observation.Sense.VISUAL, .95, deputy.id()), 10, SETTINGS));
        var fact = new Observation(new UUID(42, 2), HUNTER, scout.id(), "charge", Observation.Sense.VISUAL,
                Observation.Outcome.SEEN, 20, REPORTED, .9);
        assertTrue(scout.observe(fact, 20, SETTINGS));
        var onTime = restart(deputy);
        var link = call(scout, deputy, 8, true);
        assertEquals(1, GroupCommunication.communicate(scout, onTime, link, 220, SETTINGS));
        assertEquals(REPORTED, onTime.target(HUNTER, 220, SETTINGS).orElseThrow().position());
        assertEquals(1, GroupCommunication.communicate(scout, deputy, link, 221, SETTINGS));
        deputy = restart(deputy);
        assertEquals(Action.SEARCH, unseen(deputy, 222).action());
        assertEquals(INITIAL, deputy.target(HUNTER, 222, SETTINGS).orElseThrow().position());
        assertEquals(0, GroupCommunication.communicate(scout, deputy, link, 222, SETTINGS));
        assertNull(unseen(deputy, 436).targetId());
        var stranger = member(4, 25);
        assertEquals(1, GroupCommunication.communicate(scout, stranger, call(scout, stranger, 8, true), 222, SETTINGS));
        assertNull(unseen(restart(stranger), 223).targetId());
    }

    @Test void localCommunicationAndProvenance(){GroupIntelligenceAssertions.localCommunicationAndProvenance();}
    @Test void commandAndCapabilityLimits(){GroupIntelligenceAssertions.commandAndCapabilityLimits();}
    @Test void boundedGroupPersistenceAndReplay()throws Exception{GroupIntelligenceAssertions.boundedGroupPersistenceAndReplay();}
    @Test void maxGroupCapacity()throws Exception{GroupIntelligenceAssertions.maxGroupCapacity();}
    @Test void messengerCannotKnowFutureHomeReports(){GroupIntelligenceAssertions.messengerCannotKnowFutureHomeReports();}
}
