package com.huntersandgates.society.generation;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState.*;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.civic.CivicState.LicenseStatus.*;
import static com.huntersandgates.society.generation.IndependentResidence.*;
import static org.junit.jupiter.api.Assertions.*;

class NewcomerIdentityTest {
    private static final UUID OLD = new UUID(73, 1), NEW = new UUID(73, 2), FRIEND = new UUID(73, 3);
    private static final UUID PLAYER = new UUID(73, 4), GUILD = new UUID(73, 5), MASTER = new UUID(73, 6);

    private static void enroll(LifeState life, UUID id, long cycle) {
        life.enroll(id, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Serve", false, 24, false, cycle, 0, 0);
    }

    @Test void reservedIdentitiesAndMissingProfilesDoNotByThemselvesProveDeath() {
        var life = new LifeState();
        var civic = new CivicState();
        assertFalse(unclaimed(null, life, civic));
        assertTrue(unclaimed(NEW, life, civic));
        assertFalse(recordedLoss(NEW, 14, life, civic));
        enroll(life, OLD, 1);
        assertFalse(unclaimed(OLD, life, civic));
        assertFalse(recordedLoss(OLD, 14, life, civic));
        for (var status : List.of(UNREGISTERED, ACTIVE, SUSPENDED, RETIRED)) {
            var id = new UUID(74, status.ordinal());
            civic.observe(id, false, "Resident", 0, "E", status, 1);
            assertFalse(unclaimed(id, life, civic));
            assertFalse(recordedLoss(id, 14, life, civic));
        }
        civic.observe(PLAYER, true, "Player", 0, "E", DECEASED, 1);
        assertFalse(unclaimed(PLAYER, life, civic));
        assertFalse(recordedLoss(PLAYER, 14, life, civic));
    }

    @Test void datedDeathSurvivesEitherMissingProjectionAndFirstObservationWithoutMemorial() {
        var life = new LifeState();
        var civic = new CivicState();
        enroll(life, OLD, 1);
        assertTrue(life.observe(OLD, 8, 0, 0, false, true, 0, LifeState.Routine.DECEASED));
        civic.observe(FRIEND, false, "Resident", 0, "E", DECEASED, 8);
        life = LifeState.fromJson(life.toJson());
        civic = CivicState.fromJson(civic.toJson());
        assertNull(civic.memorial(FRIEND));
        for (var id : List.of(OLD, FRIEND)) {
            assertFalse(unclaimed(id, life, civic));
            assertFalse(recordedLoss(id, 7, life, civic));
            assertTrue(recordedLoss(id, 8, life, civic));
            assertTrue(recordedLoss(id, 14, life, civic));
        }
    }

    @Test void newcomerCannotAcquirePreviousGateRightsOrPrivateContactsOnReplay() {
        var life = new LifeState();
        var civic = new CivicState();
        var gate = new GateKey(new UUID(75, 1), "minecraft:overworld");
        var owner = new Ownership(GUILD, MASTER, 10);
        enroll(life, OLD, 1);
        enroll(life, FRIEND, 1);
        assertTrue(life.playerConversation(OLD, PLAYER, 2));
        assertTrue(life.relationshipEvent(OLD, FRIEND, LifeState.Activity.TRAINING, 3, "training", 1));
        civic.observe(OLD, false, "Previous", 0, "E", ACTIVE, 1);
        assertTrue(civic.gateRights().grant(new Grant(gate, OLD, Mode.PARTY, Authority.GUILD,
                MASTER, owner, -1, null, 4, 20), 4));
        assertTrue(life.observe(OLD, 8, 3, 2, false, true, 0, LifeState.Routine.DECEASED));
        civic.observe(OLD, false, "Previous", 0, "E", DECEASED, 8);
        life = LifeState.fromJson(life.toJson());
        civic = CivicState.fromJson(civic.toJson());
        assertNull(life.families().eligibleAdult(14, Set.of(OLD, FRIEND), "Test"));
        assertTrue(unclaimed(NEW, life, civic));
        assertFalse(unclaimed(OLD, life, civic));
        enroll(life, NEW, 14);
        life = LifeState.fromJson(life.toJson());
        assertFalse(unclaimed(NEW, life, civic));
        assertEquals(3, life.people().size());
        assertTrue(life.person(OLD).dead());
        assertEquals(2, life.person(OLD).lastConversationWith(PLAYER));
        assertNotNull(life.relationship(OLD, FRIEND));
        assertEquals(-1, life.person(NEW).lastConversationWith(PLAYER));
        assertNull(life.relationship(NEW, FRIEND));
        assertEquals(0, life.person(NEW).observedRaids());
        assertEquals(0, life.person(NEW).observedTraining());
        assertNull(civic.registration(NEW));
        assertTrue(civic.gateRights().hasGuildGrant(gate, OLD, Mode.PARTY, owner, 14));
        assertFalse(civic.gateRights().hasGuildGrant(gate, NEW, Mode.PARTY, owner, 14));
    }

    @Test void pendingGateJourneyCannotFollowTheVacancy() {
        var transport = new TransportState();
        var route = new TransportState.Route("bus", "district", "gate", TransportState.Mode.BUS,
                0, 100, 5, 2, 1, TransportState.ServiceStatus.READY, "verified", List.of("cell/0/0"));
        transport.register(route);
        var departed = new TransportState.Actor(TransportState.ActorKind.HUNTER, OLD);
        var newcomer = new TransportState.Actor(TransportState.ActorKind.HUNTER, NEW);
        var trip = transport.book(new UUID(75, 2), departed, TransportState.Purpose.GATE, List.of(route), 7, "");
        transport = TransportCodec.decode(TransportCodec.encode(transport));
        assertFalse(transport.cancel(newcomer, trip.id(), 8));
        assertEquals(departed, transport.trip(trip.id()).actor());
        assertEquals(1, transport.trips().size());
        assertEquals(0, transport.refund(newcomer));
    }
}
