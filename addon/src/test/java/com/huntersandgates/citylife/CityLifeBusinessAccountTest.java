package com.huntersandgates.citylife;

import java.util.UUID;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityLifeBusinessAccountTest {
    private static final String STORE = "f/0/0/shop/0";
    private static CityLifeState city() {
        var city = new CityLifeState(); assertTrue(city.bind("a".repeat(64)));
        assertTrue(city.registerFacility(STORE, "SHOP", 0, 0, "Market"));
        return city;
    }
    @Test void stableAccountUsesOnlyOriginalBusinessCashAndSurvivesOriginalCodec() {
        var city = city(); var account = CityLifeState.businessAccount(STORE);
        assertEquals(CityLifeState.identity("business:" + STORE), account);
        assertSame(city.business(STORE), city.businessAccount(account));
        long cash = city.business(STORE).cash(), total = city.totalGold();
        assertTrue(city.spendBusiness(account, 37));
        assertEquals(cash - 37, city.balanceBusiness(account));
        assertEquals(total - 37, city.totalGold()); assertEquals(37, city.externalOutflow());
        var restored = CityLifeCodec.decode(CityLifeCodec.encode(city));
        assertEquals(cash - 37, restored.balanceBusiness(account));
        assertTrue(restored.creditBusiness(account, 37));
        assertEquals(cash, restored.business(STORE).cash()); assertEquals(total, restored.totalGold());
        assertEquals(37, restored.externalInflow()); assertEquals(37, restored.externalOutflow());
        assertEquals(CityLifeCodec.encode(restored), CityLifeCodec.encode(CityLifeCodec.decode(CityLifeCodec.encode(restored))));
    }
    @Test void absentAndWrongIdentityCannotCreateAccountsOrAcceptEvenZeroMoney() {
        var city = city(); String before = CityLifeCodec.encode(city); long revision = city.changes();
        for (UUID account : new UUID[]{new UUID(0, 1), CityLifeState.identity(STORE), CityLifeState.businessAccount("missing")}) {
            assertNull(city.businessAccount(account)); assertEquals(0, city.balanceBusiness(account));
            assertFalse(city.spendBusiness(account, 0)); assertFalse(city.creditBusiness(account, 0));
            assertFalse(city.spendBusiness(account, 1)); assertFalse(city.creditBusiness(account, 1));
        }
        assertNull(city.businessAccount((UUID)null));
        assertEquals(before, CityLifeCodec.encode(city)); assertEquals(revision, city.changes());
    }
    @Test void insufficientMoneyAndInvalidAmountsAreReadOnly() {
        var city = city(); var account = CityLifeState.businessAccount(STORE);
        String before = CityLifeCodec.encode(city); long revision = city.changes();
        for (long amount : new long[]{-1, Long.MIN_VALUE, Long.MAX_VALUE, CityLifeState.MAX_MONEY + 1}) {
            assertFalse(city.spendBusiness(account, amount)); assertFalse(city.creditBusiness(account, amount));
        }
        assertFalse(city.spendBusiness(account, city.balanceBusiness(account) + 1));
        assertEquals(before, CityLifeCodec.encode(city)); assertEquals(revision, city.changes());
    }
    @Test void closedOriginalBusinessCanReceiveItsOwnRefund() {
        var city = city(); var account = CityLifeState.businessAccount(STORE); long cash = city.balanceBusiness(account);
        assertTrue(city.spendBusiness(account, 25));
        city.property(STORE).locked = true; city.property(STORE).listed = true;
        assertTrue(city.creditBusiness(account, 25)); assertEquals(cash, city.balanceBusiness(account));
    }
    @Test void exhaustedFlowCountersAndRevisionDoNotLoseMoney() {
        var city = city(); var account = CityLifeState.businessAccount(STORE); long cash = city.balanceBusiness(account);
        city.externalOutflow = CityLifeState.MAX_MONEY;
        assertFalse(city.canSpendBusiness(account, 1)); assertFalse(city.spendBusiness(account, 1));
        city.externalInflow = CityLifeState.MAX_MONEY;
        assertFalse(city.canCreditBusiness(account, 1)); assertFalse(city.creditBusiness(account, 1));
        city.externalInflow = 0; city.externalOutflow = 0; city.changes = Long.MAX_VALUE;
        assertFalse(city.spendBusiness(account, 0)); assertFalse(city.creditBusiness(account, 0));
        assertFalse(city.spendBusiness(account, 1)); assertFalse(city.creditBusiness(account, 1));
        assertEquals(cash, city.balanceBusiness(account)); assertEquals(Long.MAX_VALUE, city.changes());
    }
    @Test void fullBusinessWalletRejectsCreditBeforeMutation() {
        var city = city(); var account = CityLifeState.businessAccount(STORE);
        city.business(STORE).cash = CityLifeState.MAX_MONEY; long revision = city.changes();
        assertFalse(city.creditBusiness(account, 1)); assertFalse(city.canCreditBusiness(account, 1));
        assertEquals(CityLifeState.MAX_MONEY, city.balanceBusiness(account));
        assertEquals(0, city.externalInflow()); assertEquals(revision, city.changes());
    }
    private static CityLifeState employeeCity(){
        var city=city();assertTrue(city.registerFacility("f/0/0/apartment/0","APARTMENT",0,0,"Existing homes"));
        var person=city.civilians().stream().filter(c->c.job()==CityLifeState.Job.CLERK).findFirst().orElseThrow();
        assertTrue(city.employ(person.id(),STORE));person.location=STORE;person.position=new CityLifeState.Position(1,64,1);
        person.routine=CityLifeState.Routine.WORKING;assertTrue(city.payWork(person.id(),1));return city;
    }
    private static CityLifeState.Civilian employee(CityLifeState city){return city.civilian(city.business(STORE).employees().iterator().next());}
    @Test void receiverEligibilityReadsOriginalEmployeeWithoutAllocatingOrPayingAnotherWorker(){
        var city=employeeCity();var person=employee(city);String before=CityLifeCodec.encode(city);long revision=city.changes();
        for(int i=0;i<3;i++)assertTrue(city.regionalFreightEmployee(person.id(),STORE));
        assertFalse(city.regionalFreightEmployee(UUID.randomUUID(),STORE));assertFalse(city.regionalFreightEmployee(person.id(),"missing"));
        assertEquals(before,CityLifeCodec.encode(city));assertEquals(revision,city.changes());
        var restored=CityLifeCodec.decode(before);assertTrue(restored.regionalFreightEmployee(person.id(),STORE));
        assertEquals(city.totalGold(),restored.totalGold());assertEquals(city.civilians().size(),restored.civilians().size());
    }
    @Test void competingRoutineTravelInjuryOrChangedEmployerCannotReserveAReceiver(){
        List<Consumer<CityLifeState.Civilian>> changes=List.of(
                c->c.routine=CityLifeState.Routine.HOME,c->c.routine=CityLifeState.Routine.RESPONDING,
                c->c.location=c.home,c->c.destination="f/0/0/shop/1",c->c.trip=UUID.randomUUID(),
                c->c.health=15,c->c.recoveryUntil=3,c->c.workplace="f/0/0/shop/1",
                c->c.job=CityLifeState.Job.POLICE,c->c.lastPaidCycle=-1,c->c.position=null);
        for(var change:changes){var city=employeeCity();var person=employee(city);change.accept(person);
            assertFalse(city.regionalFreightEmployee(person.id(),STORE));}
        var city=employeeCity();var person=employee(city);city.business(STORE).employees.remove(person.id());
        assertFalse(city.regionalFreightEmployee(person.id(),STORE));
    }
    @Test void closedPremisesAndExistingIncidentOrTrainingAssignmentBlockReceiverEligibility(){
        var city=employeeCity();var person=employee(city);var property=city.property(STORE);
        property.locked=true;assertFalse(city.regionalFreightEmployee(person.id(),STORE));property.locked=false;
        property.listed=true;assertFalse(city.regionalFreightEmployee(person.id(),STORE));property.listed=false;
        property.renter=UUID.randomUUID();assertFalse(city.regionalFreightEmployee(person.id(),STORE));property.renter=null;
        var incident=city.reportIncident(UUID.randomUUID(),CityLifeState.IncidentKind.FIRE,0,0,"native-fire",person.position,2);
        incident.affected.add(person.id());assertFalse(city.regionalFreightEmployee(person.id(),STORE));
        incident.affected.clear();incident.workers.add(person.id());assertFalse(city.regionalFreightEmployee(person.id(),STORE));
        incident.status=CityLifeState.IncidentStatus.CLOSED;assertTrue(city.regionalFreightEmployee(person.id(),STORE));
        UUID training=UUID.randomUUID();city.trainingSessions.put(training,new CityLifeState.TrainingReservation(training,person.id(),STORE,
                CityLifeState.Equipment.DUMMY,CityLifeState.Grade.E,2));assertFalse(city.regionalFreightEmployee(person.id(),STORE));
    }
    @Test void onlyExactOriginalWorkshopEngineerCanJoinRetailFreightReceivers(){
        String workshop="native-storefront/"+"c".repeat(64);
        var city=new CityLifeState();assertTrue(city.bind("a".repeat(64)));
        assertTrue(city.registerFacility(workshop,"WORKSHOP",0,0,"Observed native workshop"));
        assertTrue(city.registerFacility("f/0/0/apartment/0","APARTMENT",0,0,"Existing homes"));
        var person=city.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
        assertTrue(city.employ(person.id(),workshop));person.location=workshop;person.position=new CityLifeState.Position(1,64,1);
        person.routine=CityLifeState.Routine.WORKING;assertTrue(city.payWork(person.id(),1));
        assertEquals(CityLifeState.Job.ENGINEER,person.job());String before=CityLifeCodec.encode(city);
        assertTrue(city.regionalFreightEmployee(person.id(),workshop));assertEquals(before,CityLifeCodec.encode(city));
        assertTrue(CityLifeCodec.decode(before).regionalFreightEmployee(person.id(),workshop));
        person.job=CityLifeState.Job.CLERK;assertFalse(city.regionalFreightEmployee(person.id(),workshop));
        var retail=employeeCity();var clerk=employee(retail);clerk.job=CityLifeState.Job.ENGINEER;assertFalse(retail.regionalFreightEmployee(clerk.id(),STORE));
    }
    @Test void respondingInjuredOrClosedWorkshopEngineerCannotBeReservedForCargo(){
        String workshop="f/0/0/workshop/0";var city=employeeCity();var person=employee(city);
        assertTrue(city.registerFacility(workshop,"WORKSHOP",0,0,"Original workshop"));
        // Move the explicit fixture's existing original employee between its
        // original owner assignments; no receiver is synthesized by the predicate.
        city.business(STORE).employees.remove(person.id());person.workplace="";
        assertTrue(city.employ(person.id(),workshop));person.location=workshop;
        assertTrue(city.regionalFreightEmployee(person.id(),workshop));
        person.routine=CityLifeState.Routine.RESPONDING;assertFalse(city.regionalFreightEmployee(person.id(),workshop));
        person.routine=CityLifeState.Routine.WORKING;person.destination=STORE;assertFalse(city.regionalFreightEmployee(person.id(),workshop));
        person.destination="";person.health=15;assertFalse(city.regionalFreightEmployee(person.id(),workshop));
        person.health=20;city.property(workshop).locked=true;assertFalse(city.regionalFreightEmployee(person.id(),workshop));
    }
}
