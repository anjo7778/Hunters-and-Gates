package com.huntersandgates.citylife;

import com.huntersandgates.equipment.EquipmentPriceRules.Kind;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class WorkshopCounterPolicyTest {
    private static final String PLAN = "d".repeat(64);
    private static final String SHOP = "workshop";
    private final CityLifeState city = new CityLifeState();
    private final CityLifeState.Civilian employee;

    WorkshopCounterPolicyTest() {
        city.bind(PLAN);
        city.registerFacility(SHOP,"WORKSHOP",0,0,"Workshop");
        city.registerFacility("home/1","HOUSE",0,0,"Home");
        employee = city.civilians().iterator().next();
        employee.job = city.business(SHOP).job();
        employee.workplace = employee.location = SHOP;
        employee.routine = CityLifeState.Routine.WORKING;
        city.business(SHOP).employees.add(employee.id());
    }

    private boolean available(CityLifeState state) {
        return WorkshopCounterPolicy.available(state,PLAN,SHOP,0,0);
    }

    @Test void planAndPropertyMustMatchAfterReload() {
        var loaded = CityLifeCodec.decode(CityLifeCodec.encode(city));
        assertTrue(available(loaded));
        assertFalse(WorkshopCounterPolicy.available(loaded,"b".repeat(64),SHOP,0,0));
        assertFalse(WorkshopCounterPolicy.available(loaded,PLAN,SHOP,1,0));
        assertFalse(WorkshopCounterPolicy.available(loaded,PLAN,SHOP,0,1));
        assertFalse(WorkshopCounterPolicy.available(loaded,PLAN,"home/1",0,0));
        var property = loaded.property(SHOP);
        property.locked = true;
        assertFalse(available(loaded));
        property.locked = false;
        property.listed = true;
        assertFalse(available(loaded));
        property.listed = false;
        property.owner = new CityLifeState.Owner(CityLifeState.OwnerKind.PLAYER,employee.id());
        assertFalse(available(loaded));
    }

    @Test void pendingRepairsCloseOnlyTheAffectedWorkshopUntilComplete() {
        city.registerFacility("neighbor","WORKSHOP",0,0,"Other workshop");
        var block = new CityLifeState.RepairBlock(new CityLifeState.Position(1,70,1),"minecraft:lectern",Map.of());
        var job = new CityLifeState.RepairJob(new UUID(1,2),SHOP,List.of(block),0);
        city.repairs.put(job.id(),job);
        var loaded = CityLifeCodec.decode(CityLifeCodec.encode(city));
        assertFalse(available(loaded));
        assertTrue(WorkshopCounterPolicy.available(loaded,PLAN,"neighbor",0,0));
        var restored = loaded.repairs.get(job.id());
        restored.cursor = restored.restored = 1;
        assertTrue(available(loaded));
    }

    @Test void staffMustRemainAssignedAndWorkingHere() {
        var id = employee.id();
        assertTrue(WorkshopCounterPolicy.onDuty(CityLifeCodec.decode(CityLifeCodec.encode(city)),SHOP,id));
        employee.location = employee.home();
        assertFalse(WorkshopCounterPolicy.onDuty(city,SHOP,id));
        employee.location = SHOP;
        employee.trip = new UUID(0,1);
        assertFalse(WorkshopCounterPolicy.onDuty(city,SHOP,id));
        employee.trip = null;
        employee.job = CityLifeState.Job.COOK;
        assertFalse(WorkshopCounterPolicy.onDuty(city,SHOP,id));
        employee.job = city.business(SHOP).job();
        city.business(SHOP).employees.clear();
        assertFalse(WorkshopCounterPolicy.onDuty(city,SHOP,id));
    }

    @Test void matchingJobRecordsCannotTurnAClerkIntoAWorkshopEngineer() {
        assertEquals(CityLifeState.Job.ENGINEER,city.business(SHOP).job());
        var saved = CityLifeCodec.encode(city).replace("\"ENGINEER\"","\"CLERK\"");
        var loaded = CityLifeCodec.decode(saved);
        assertEquals(CityLifeState.Job.CLERK,loaded.civilian(employee.id()).job());
        assertEquals(CityLifeState.Job.CLERK,loaded.business(SHOP).job());
        assertFalse(available(loaded));
        assertEquals(saved,CityLifeCodec.encode(loaded));
    }

    @Test void aSecondEngineerCannotTakeOverAnExistingQuote() {
        var second = city.civilians().stream().filter(c -> !c.id().equals(employee.id())).findFirst().orElseThrow();
        second.job = CityLifeState.Job.CLERK;
        assertTrue(city.employ(second.id(),SHOP));
        second.location = SHOP;
        second.routine = CityLifeState.Routine.WORKING;
        var loaded = CityLifeCodec.decode(CityLifeCodec.encode(city));
        var business = loaded.business(SHOP);
        var roster = WorkshopCounterPolicy.candidates(business,null);
        assertEquals(2,roster.size());
        var quoted = roster.getLast();
        assertTrue(WorkshopCounterPolicy.onDuty(loaded,SHOP,quoted));
        assertEquals(List.of(quoted),WorkshopCounterPolicy.candidates(business,quoted));
        business.employees.remove(quoted);
        assertTrue(WorkshopCounterPolicy.candidates(business,quoted).isEmpty());
        assertEquals(List.of(roster.getFirst()),WorkshopCounterPolicy.candidates(business,null));
        assertTrue(WorkshopCounterPolicy.onDuty(loaded,SHOP,roster.getFirst()));
    }

    @Test void workshopQuoteExpiresWithTheDeskClick() {
        assertFalse(WorkshopCounterPolicy.currentQuote(-1,0));
        assertFalse(WorkshopCounterPolicy.currentQuote(50,49));
        assertTrue(WorkshopCounterPolicy.currentQuote(50,50));
        assertTrue(WorkshopCounterPolicy.currentQuote(50,1249));
        assertFalse(WorkshopCounterPolicy.currentQuote(50,1250));
        assertFalse(WorkshopCounterPolicy.currentQuote(50,Long.MAX_VALUE));
    }

    @Test void workshopInputsStayOutOfFinishedEquipmentRows() {
        for (Kind kind : List.of(Kind.ORE,Kind.RAW,Kind.INGOT,Kind.COMPONENT,Kind.RUNESTONE))
            assertFalse(WorkshopCounterPolicy.finishedGear(kind));
        for (Kind kind : List.of(Kind.ARMOR,Kind.WEAPON,Kind.ARTIFACT))
            assertTrue(WorkshopCounterPolicy.finishedGear(kind));
    }
}
