package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class InstitutionVisitTest {
    private static final String PLAN = "b".repeat(64);
    private static final String HOUSE = "auction";
    private static final UUID ACTOR = new UUID(1,2);
    private final CityLifeState state = new CityLifeState();

    InstitutionVisitTest() {
        state.bind(PLAN);
        state.registerFacility(HOUSE,"AUCTION_HOUSE",0,0,"Auction");
        state.registerFacility("other","AUCTION_HOUSE",0,0,"Other auction");
    }

    private InstitutionVisit visit(CityLifeState city) {
        return InstitutionVisit.current(city,PLAN,HOUSE,FacilityKind.AUCTION_HOUSE,0,0,ACTOR,8);
    }

    @Test void changingActorPropertyVersionOrLoadedRecordRequiresFreshVisit() {
        var first = visit(state);
        assertNotNull(first);
        assertFalse(first.continues(null));
        assertTrue(visit(state).continues(first));
        assertFalse(InstitutionVisit.current(state,PLAN,HOUSE,FacilityKind.AUCTION_HOUSE,0,0,new UUID(1,3),8).continues(first));
        assertFalse(InstitutionVisit.current(state,PLAN,"other",FacilityKind.AUCTION_HOUSE,0,0,ACTOR,8).continues(first));
        var json = CityLifeCodec.encode(state);
        var loaded = CityLifeCodec.decode(json);
        assertFalse(visit(loaded).continues(first));
        assertEquals(json,CityLifeCodec.encode(loaded));
        state.property(HOUSE).version++;
        assertFalse(visit(state).continues(first));
    }

    @Test void wrongPlanKindGeographyOrUnregisteredSiteIsUnavailable() {
        state.registerFacility("shop","SHOP",0,0,"Shop");
        assertNull(InstitutionVisit.current(state,"e".repeat(64),HOUSE,FacilityKind.AUCTION_HOUSE,0,0,ACTOR,8));
        assertNull(InstitutionVisit.current(state,PLAN,HOUSE,FacilityKind.AUCTION_HOUSE,1,0,ACTOR,8));
        assertNull(InstitutionVisit.current(state,PLAN,HOUSE,FacilityKind.AUCTION_HOUSE,0,1,ACTOR,8));
        assertNull(InstitutionVisit.current(state,PLAN,"shop",FacilityKind.AUCTION_HOUSE,0,0,ACTOR,8));
        assertNull(InstitutionVisit.current(state,PLAN,"unregistered",FacilityKind.AUCTION_HOUSE,0,0,ACTOR,8));
    }

    @Test void unboundStateMissingActorAndInvalidCycleDenyBeforeVisit() {
        var unbound = new CityLifeState();
        unbound.registerFacility(HOUSE,"AUCTION_HOUSE",0,0,"Auction");
        assertNull(InstitutionVisit.current(unbound,"",HOUSE,FacilityKind.AUCTION_HOUSE,0,0,ACTOR,8));
        assertNull(InstitutionVisit.current(state,PLAN,HOUSE,FacilityKind.AUCTION_HOUSE,0,0,null,8));
        assertNull(InstitutionVisit.current(state,PLAN,HOUSE,FacilityKind.AUCTION_HOUSE,0,0,ACTOR,-1));
    }

    @Test void associationAndGuildVisitsAreBoundToTheirOwnDeedAndKind() {
        for (var kind : List.of(FacilityKind.ASSOCIATION, FacilityKind.GUILD_HQ)) {
            String site = "office/" + kind.ordinal();
            state.registerFacility(site,kind.name(),0,0,"Office");
            var first = InstitutionVisit.current(state,PLAN,site,kind,0,0,ACTOR,8);
            assertNotNull(first);
            assertNull(InstitutionVisit.current(state,PLAN,HOUSE,kind,0,0,ACTOR,8));
            assertNull(InstitutionVisit.current(state,PLAN,site,FacilityKind.AUCTION_HOUSE,0,0,ACTOR,8));
            var loaded = CityLifeCodec.decode(CityLifeCodec.encode(state));
            assertFalse(InstitutionVisit.current(loaded,PLAN,site,kind,0,0,ACTOR,8).continues(first));
            state.property(site).locked = true;
            assertNull(InstitutionVisit.current(state,PLAN,site,kind,0,0,ACTOR,8));
        }
    }

    @Test void accessIsReevaluatedBeforeAnAction() {
        var deed = state.property(HOUSE);
        deed.locked = true;
        assertNull(visit(state));
        deed.guests.add(ACTOR);
        assertNotNull(visit(state));
        deed.guests.remove(ACTOR);
        assertNull(visit(state));
        deed.locked = false;
        deed.listed = true;
        assertNull(visit(state));
    }

    private CityLifeState.RepairJob closeOffice(String office) {
        var block = new CityLifeState.RepairBlock(new CityLifeState.Position(2,69,0),"minecraft:stone",Map.of());
        var job = new CityLifeState.RepairJob(UUID.randomUUID(),office,List.of(block),8);
        state.repairs.put(job.id(),job);
        return job;
    }

    private InstitutionVisit registration(String office, long day) {
        return InstitutionVisit.current(state,PLAN,office,FacilityKind.ASSOCIATION,0,0,ACTOR,day);
    }

    @Test void branchReopenedBetweenRequestsRequiresANewAssociationForm() {
        String office = "office/1";
        state.registerFacility(office,"ASSOCIATION",0,0,"Office");
        var original = registration(office,8);
        long version = state.property(office).version();
        var job = closeOffice(office);
        assertNull(registration(office,8));
        job.restored = job.cursor = 1;
        var reopened = registration(office,9);
        assertNotNull(reopened);
        assertEquals(version,state.property(office).version());
        assertFalse(reopened.continues(original));
        assertTrue(registration(office,9).continues(reopened));
        var second = closeOffice(office);
        second.cursor = 1;
        assertFalse(registration(office,9).continues(reopened));
    }

    @Test void aPrunedAssociationRepairStillEndsOnlyTheOlderSession() {
        String office = "office/1";
        state.registerFacility(office,"ASSOCIATION",0,0,"Office");
        var before = registration(office,8);
        var deed = state.property(office);
        long version = deed.version();
        String original = CityLifeCodec.encode(state);
        var cell = new CityLifeState.RepairBlock(new CityLifeState.Position(2,69,0),"minecraft:stone",Map.of());
        var job = new CityLifeState.RepairJob(UUID.randomUUID(),office,List.of(cell),8);
        state.recordRepair(job);
        job.cursor = job.restored = 1;
        var reopened = registration(office,9);
        state.repairs.remove(job.id());
        var later = registration(office,39);
        assertFalse(later.continues(before));
        assertTrue(later.continues(reopened));
        assertEquals(version,deed.version());
        assertEquals(original,CityLifeCodec.encode(state));
        var loaded = CityLifeCodec.decode(original);
        assertFalse(InstitutionVisit.current(loaded,PLAN,office,FacilityKind.ASSOCIATION,0,0,ACTOR,39)
                .continues(later));
    }

    @Test void anotherOfficeOrRoutineHistoryCleanupDoesNotInvalidateFreshForms() {
        String office = "office/1", other = "office/2";
        state.registerFacility(office,"ASSOCIATION",0,0,"Office");
        state.registerFacility(other,"ASSOCIATION",0,0,"Office");
        var old = closeOffice(office);
        old.cursor = 1;
        var form = registration(office,9);
        var nearby = closeOffice(other);
        assertTrue(registration(office,9).continues(form));
        nearby.cursor = 1;
        assertTrue(registration(office,9).continues(form));
        state.repairs.remove(old.id());
        assertTrue(registration(office,9).continues(form));
    }

    @Test void pendingRepairClosesOnlyItsOwnHouseAcrossReload() {
        var block = new CityLifeState.RepairBlock(new CityLifeState.Position(0,60,0),"minecraft:lectern",Map.of());
        var job = new CityLifeState.RepairJob(new UUID(3,4),HOUSE,List.of(block),5);
        state.repairs.put(job.id(),job);
        var loaded = CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertNull(visit(loaded));
        assertNotNull(InstitutionVisit.current(loaded,PLAN,"other",FacilityKind.AUCTION_HOUSE,0,0,ACTOR,8));
        loaded.repairs.get(job.id()).cursor = 1;
        assertNotNull(visit(loaded));
    }
}
