package com.huntersandgates.citylife;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityLifeStateTest {
    private static CityLifeState populated(){
        var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));
        for(int n=0;n<4;n++)state.registerFacility("f/0/0/house/"+n,"HOUSE",0,0,(n+1)+" Cedar Avenue");
        state.registerFacility("f/0/0/shop/0","SHOP",0,0,"20 Cedar Avenue");
        state.registerFacility("f/0/0/hospital/0","HOSPITAL",0,0,"22 Cedar Avenue");
        state.registerFacility("f/0/0/training_center/0","TRAINING_CENTER",0,0,"24 Cedar Avenue");
        assertFalse(state.civilians().isEmpty());return state;
    }
    @Test void automaticHouseholdsHaveIndependentCivilianIdentityAndConservedCapital(){
        var state=populated();assertEquals(1_000_000,state.initialCapital());assertEquals(state.initialCapital(),state.totalGold());
        assertTrue(state.civilians().stream().allMatch(c->c.adultAge()>=18&&c.home()!=null&&c.household()!=null));
        for(var household:state.households())for(UUID id:household.members())assertEquals(household.id(),state.civilian(id).household());
        assertEquals(state.households().size()*2,state.civilians().size());
        assertFalse(state.bind("b".repeat(64)),"Changed physical plan cannot silently move occupants or deeds");
    }
    @Test void repeatedCommissioningCannotMintCapitalOrRerollPeople(){
        var state=populated();String before=CityLifeCodec.encode(state);long total=state.totalGold();
        assertFalse(state.registerFacility("f/0/0/shop/0","SHOP",0,0,"20 Cedar Avenue"));
        assertEquals(before,CityLifeCodec.encode(state));assertEquals(total,state.totalGold());
        assertThrows(IllegalArgumentException.class,()->state.registerFacility("f/0/0/shop/0","SHOP",1,0,"20 Cedar Avenue"));
    }
    @Test void wagesRequireActualWorkAndCannotReplayOnSameOrOlderCycle(){
        var state=populated();var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        assertTrue(state.employ(person.id(),"f/0/0/shop/0"));long start=person.gold();long total=state.totalGold();
        assertFalse(state.payWork(person.id(),5));person.routine=Routine.WORKING;
        assertTrue(state.payWork(person.id(),5));assertEquals(start+30,person.gold());
        assertFalse(state.payWork(person.id(),5));assertFalse(state.payWork(person.id(),4));assertEquals(total,state.totalGold());
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));assertFalse(restored.payWork(person.id(),5));assertEquals(total,restored.totalGold());
    }
    @Test void printSuppliesUseOnlyFundedShopStockAndConserveBothWalletPaths(){
        var state=populated();String shop="f/0/0/shop/0",restaurant="f/0/0/restaurant/0";
        state.registerFacility(restaurant,"RESTAURANT",0,0,"Dining hall");
        long before=state.totalGold();
        assertEquals(-1,state.pressSupplyQuote(shop,Good.PRESS_PAPER,false,false));
        assertTrue(state.restock(shop,10));assertTrue(state.restock(restaurant,10));
        assertEquals(before,state.totalGold());assertFalse(state.restock(shop,10));
        assertTrue(state.business(restaurant).stock().keySet().stream().noneMatch(Good::pressSupply));
        var stock=state.business(shop).stock();
        long cost=state.pressSupplyQuote(shop,Good.PRESS_BOOK,false,false);
        assertEquals(8,cost);
        assertFalse(state.commitPressSupply(shop,Good.PRESS_BOOK,false,false,cost+1));
        assertTrue(state.commitPressSupply(shop,Good.PRESS_BOOK,false,false,cost));
        assertEquals(before+cost,state.totalGold());
        assertEquals(cost,state.externalInflow());
        assertEquals(stock.get(Good.PRESS_BOOK)-1,state.business(shop).stock().get(Good.PRESS_BOOK));
        assertEquals(stock.get(Good.PRESS_INK)-1,state.business(shop).stock().get(Good.PRESS_INK));
        long publicBefore=state.publicBalance(0),cityBefore=state.totalGold();
        long display=state.pressSupplyQuote(shop,Good.PRESS_MAP,true,true);
        assertEquals(16,display);
        assertTrue(state.commitPressSupply(shop,Good.PRESS_MAP,true,true,display));
        assertEquals(cityBefore,state.totalGold());assertEquals(publicBefore-display,state.publicBalance(0));
        assertEquals(stock.get(Good.PRESS_FRAME)-1,state.business(shop).stock().get(Good.PRESS_FRAME));
        assertEquals(-1,state.pressSupplyQuote(restaurant,Good.PRESS_MAP,true,true));
        assertEquals(-1,state.pressSupplyQuote(shop,Good.BREAD,false,false));
        assertEquals(CityLifeCodec.encode(state),CityLifeCodec.encode(CityLifeCodec.decode(CityLifeCodec.encode(state))));
    }
    @Test void realConsumerPurchasePaysBusinessOncePerDay(){
        var state=populated();var person=state.civilians().iterator().next();long total=state.totalGold();long buyer=person.gold();
        long business=state.business("f/0/0/shop/0").cash();
        assertTrue(state.purchaseNecessities(person.id(),"f/0/0/shop/0",10));
        assertFalse(state.purchaseNecessities(person.id(),"f/0/0/shop/0",10));
        assertFalse(state.purchaseNecessities(person.id(),"f/0/0/hospital/0",11));
        assertEquals(buyer-8,person.gold());assertEquals(business+8,state.business("f/0/0/shop/0").cash());assertEquals(total,state.totalGold());
    }
    @Test void parkingWaitsForEveryLocalInspectionAcrossRestart(){
        var state=populated();
        String parking="f/0/0/parking/0",other="f/0/0/garage/0";
        state.registerFacility(parking,"PARKING",0,0,"30 Cedar Avenue");
        state.registerFacility(other,"GARAGE",0,0,"32 Cedar Avenue");
        var first=new RepairBlock(new Position(12,80,9),"minecraft:stone",java.util.Map.of());
        var second=new RepairBlock(new Position(13,80,9),"minecraft:stone",java.util.Map.of());
        var inspected=new RepairJob(UUID.randomUUID(),parking,List.of(first),1);
        var pending=new RepairJob(UUID.randomUUID(),parking,List.of(second),2);
        state.repairs.put(inspected.id,inspected);
        state.repairs.put(pending.id,pending);
        inspected.cursor=1;
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(restored.hasPendingRepair(parking));
        assertFalse(restored.hasPendingRepair(other));
        assertFalse(restored.ordinaryRetailRepairPending(parking));
        restored.repairs.get(pending.id).cursor=1;
        assertFalse(restored.hasPendingRepair(parking));
        assertEquals(0,restored.repairs.get(inspected.id).restored);
    }
    @Test void pendingPublicRetailRepairSurvivesSaveAndDeniesOrdinaryPurchaseUntilInspected(){
        var state=populated();String shop="f/0/0/shop/0";
        var person=state.civilians().iterator().next();
        var job=new RepairJob(UUID.randomUUID(),shop,List.of(new RepairBlock(new Position(5,80,9),"minecraft:bricks",java.util.Map.of())),1);
        state.repairs.put(job.id,job);
        assertTrue(state.ordinaryRetailRepairPending(shop));
        assertFalse(state.ordinaryRetailRepairPending("f/0/0/hospital/0"));
        long gold=person.gold(),total=state.totalGold(),cash=state.business(shop).cash();
        var stock=state.business(shop).stock();
        assertFalse(state.purchaseNecessities(person.id(),shop,2));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(restored.ordinaryRetailRepairPending(shop));
        assertFalse(restored.purchaseNecessities(person.id(),shop,2));
        assertEquals(gold,restored.civilian(person.id()).gold());
        assertEquals(cash,restored.business(shop).cash());
        assertEquals(stock,restored.business(shop).stock());
        assertEquals(total,restored.totalGold());
        // Completion of inspection does not fabricate a restored block count.
        restored.repairs.get(job.id).cursor=1;
        assertFalse(restored.ordinaryRetailRepairPending(shop));
        assertTrue(restored.purchaseNecessities(person.id(),shop,2));
        assertFalse(restored.purchaseNecessities(person.id(),shop,2));
        assertEquals(total,restored.totalGold());
    }
    @Test void municipalPowerObservationsAreBoundedAndRetainLegacySaveCompatibility(){
        var state=populated();String shop="f/0/0/shop/0",source="f/0/0/government/0";
        String original=CityLifeCodec.encode(state);
        assertEquals(-1,state.municipalPowerObservation(shop));
        assertEquals(original,CityLifeCodec.encode(CityLifeCodec.decode(original)));
        state.registerFacility(source,"GOVERNMENT",0,0,"Civic service");
        assertTrue(state.recordPowerObservation(source,7));
        assertFalse(state.recordPowerObservation(source,7));
        assertTrue(state.recordPowerObservation(shop,1));
        assertEquals(6,MunicipalPowerService.capacity(7));
        assertEquals(2,MunicipalPowerService.capacity(4));
        assertEquals(0,MunicipalPowerService.capacity(0));
        assertEquals(-1,MunicipalPowerService.capacity(-1));
        assertThrows(IllegalArgumentException.class,()->state.recordPowerObservation(shop,2));
        assertThrows(IllegalArgumentException.class,()->state.recordPowerObservation("missing",1));
        String saved=CityLifeCodec.encode(state);
        var restored=CityLifeCodec.decode(saved);
        assertEquals(7,restored.municipalPowerObservation(source));
        assertEquals(1,restored.municipalPowerObservation(shop));
        assertEquals(saved,CityLifeCodec.encode(restored));
        assertTrue(restored.forgetPowerObservation(source));
        assertEquals(-1,CityLifeCodec.decode(CityLifeCodec.encode(restored)).municipalPowerObservation(source));
        var invalid=JsonParser.parseString(saved).getAsJsonObject();
        invalid.getAsJsonArray("powerObservations").get(1).getAsJsonObject().addProperty("mask",2);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(invalid.toString()));
    }
    @Test void workshopsReceiveFinitePaidSupplyWithoutPollutingFoodStock(){
        var state=populated();String workshop="f/0/0/workshop/0",shop="f/0/0/shop/0";
        assertTrue(state.registerFacility(workshop,"WORKSHOP",0,0,"26 Cedar Avenue"));
        var business=state.business(workshop);long money=state.totalGold(),cash=business.cash(),treasury=state.publicBalance(0);
        assertEquals(0,business.stock().get(Good.IRON_INGOT));
        assertTrue(state.restock(workshop,1));
        long paid=8*(Good.IRON_INGOT.supplierPrice()+Good.STICK.supplierPrice());
        assertEquals(cash-paid,business.cash());assertEquals(treasury+paid,state.publicBalance(0));
        assertEquals(8,business.stock().get(Good.IRON_INGOT));assertEquals(8,business.stock().get(Good.STICK));
        assertFalse(state.restock(workshop,1));assertFalse(state.restock(workshop,0));
        for(long cycle=2;cycle<=8;cycle++)state.restock(workshop,cycle);
        assertEquals(32,business.stock().get(Good.IRON_INGOT));assertEquals(32,business.stock().get(Good.STICK));
        assertTrue(state.restock(shop,8));assertFalse(state.business(shop).stock().containsKey(Good.STICK));
        assertFalse(business.stock().containsKey(Good.BREAD));assertEquals(money,state.totalGold());
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(business.stock(),restored.business(workshop).stock());assertFalse(restored.restock(workshop,8));
        assertEquals(money,restored.totalGold());
        // A pre-expansion workshop with no stock remains a valid legacy record.
        business.stock.clear();
        var legacy=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(legacy.restock(workshop,9));assertEquals(8,legacy.business(workshop).stock().get(Good.IRON_INGOT));
    }
    @Test void installedSharedWorkshopPolicyFollowsPaidDeedAndRejectsPrivateOrInvalidOwnership(){
        var state=populated();String workshop="f/0/0/workshop/0";
        assertTrue(state.registerFacility(workshop,"WORKSHOP",0,0,"26 Cedar Avenue"));
        assertTrue(state.sharedNativeWorkshop(workshop));
        assertFalse(state.sharedNativeWorkshop("f/0/0/shop/0"));
        assertFalse(state.sharedNativeWorkshop("missing"));
        var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED).findFirst().orElseThrow();
        assertTrue(state.employ(person.id(),workshop));
        person.location=workshop;person.routine=Routine.WORKING;
        assertTrue(state.creditCivilian(person.id(),10_000));
        var deed=state.property(workshop);long version=deed.version(),total=state.totalGold();
        assertTrue(state.tryAcquireBusiness(person.id(),workshop));
        assertEquals(person.id(),deed.owner().id());assertEquals(version+1,deed.version());
        assertEquals(total,state.totalGold());assertTrue(state.sharedNativeWorkshop(workshop));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(restored.sharedNativeWorkshop(workshop));assertEquals(total,restored.totalGold());
        deed.locked=true;assertFalse(state.sharedNativeWorkshop(workshop));deed.locked=false;
        person.health=0;assertFalse(state.sharedNativeWorkshop(workshop));person.health=20;
        state.business(workshop).employees.remove(person.id());assertFalse(state.sharedNativeWorkshop(workshop));
        state.business(workshop).employees.add(person.id());assertTrue(state.sharedNativeWorkshop(workshop));
        deed.owner=Owner.player(UUID.randomUUID());assertFalse(state.sharedNativeWorkshop(workshop));
    }
    @Test void employedCivilianBuysExistingBusinessAndReceivesOnlyRealSurplus(){
        var state=populated();String shop="f/0/0/shop/0";
        var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        var deed=state.property(shop);var business=state.business(shop);
        assertTrue(state.employ(person.id(),shop));assertFalse(state.tryAcquireBusiness(person.id(),shop));
        person.location=shop;person.routine=Routine.WORKING;
        assertFalse(state.tryAcquireBusiness(person.id(),shop),"Unfunded employee cannot acquire the company");
        assertTrue(state.creditCivilian(person.id(),10_000));
        long balance=person.gold(),company=business.cash(),treasury=state.publicBalance(0),total=state.totalGold(),version=deed.version();
        assertTrue(state.tryAcquireBusiness(person.id(),shop));
        assertEquals(OwnerKind.CIVILIAN,deed.owner().kind());assertEquals(person.id(),deed.owner().id());
        assertEquals(version+1,deed.version());assertEquals(balance-1000-company,person.gold());
        assertEquals(treasury+1000+company,state.publicBalance(0));assertEquals(company,business.cash());
        assertTrue(deed.mayEnter(UUID.randomUUID(),100));assertFalse(state.tryAcquireBusiness(person.id(),shop));
        assertEquals(total,state.totalGold());
        // Prepare real working capital in this isolated test by transferring, not minting, money.
        state.publicFunds.put(0,state.publicBalance(0)-2000);business.cash+=2000;
        long before=person.gold();
        state.restock(shop,5);long dividend=person.gold()-before;
        assertTrue(dividend>0&&dividend<=100);assertEquals(total,state.totalGold());
        state.restock(shop,5);assertEquals(before+dividend,person.gold());
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(deed.owner(),restored.property(shop).owner());
        assertEquals(business.employees(),restored.business(shop).employees());
        assertEquals(business.cash(),restored.business(shop).cash());assertEquals(total,restored.totalGold());
        assertFalse(restored.restock(shop,5));
    }
    @Test void sharedWalletBoundaryRejectsDebtOverflowAndNegativeTransfers(){
        var state=populated();var id=state.civilians().iterator().next().id();long balance=state.civilian(id).gold();
        assertFalse(state.spendCivilian(id,-1));assertFalse(state.spendCivilian(id,balance+1));assertFalse(state.creditCivilian(id,CityLifeState.MAX_MONEY));
        assertTrue(state.spendCivilian(id,12));assertTrue(state.creditPublic(0,12));
        assertEquals(state.initialCapital(),state.totalGold());assertEquals(12,state.externalInflow());assertEquals(12,state.externalOutflow());
        assertEquals(CityLifeCodec.encode(state),CityLifeCodec.encode(CityLifeCodec.decode(CityLifeCodec.encode(state))));
    }
    @Test void lockedPropertiesCheckOwnerRentalDeadlineAndRevocableGuests(){
        var state=populated();var p=state.property("f/0/0/house/0");UUID owner=UUID.randomUUID(),guest=UUID.randomUUID(),stranger=UUID.randomUUID();
        p.owner=Owner.player(owner);p.listed=false;p.guests.clear();p.renter=UUID.randomUUID();p.rentalUntil=20;
        assertTrue(p.mayEnter(owner,100));assertTrue(p.mayEnter(p.renter,19));assertFalse(p.mayEnter(p.renter,20));
        assertFalse(state.grant(stranger,p.id(),guest,true));assertTrue(state.grant(owner,p.id(),guest,true));assertTrue(p.mayEnter(guest,30));
        assertTrue(state.grant(owner,p.id(),guest,false));assertFalse(p.mayEnter(guest,30));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));assertEquals(owner,restored.property(p.id()).owner().id());assertFalse(restored.property(p.id()).mayEnter(guest,30));
    }
    @Test void fullCheckpointKeepsCivilianLocationTripEmploymentAndSessionIdentity(){
        var state=populated();var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        state.employ(person.id(),"f/0/0/shop/0");person.trip=UUID.randomUUID();person.destination=person.workplace();person.routine=Routine.COMMUTING;
        person.position=new Position(12,71,-80);state.trainingSessions.put(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                new TrainingReservation(UUID.randomUUID(),UUID.fromString("00000000-0000-0000-0000-000000000001"),"f/0/0/training_center/0",Equipment.DUMMY,Grade.E,100));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));assertEquals(person.trip(),restored.civilian(person.id()).trip());
        assertEquals(person.position(),restored.civilian(person.id()).position());assertEquals(1,restored.trainingSessions().size());
        assertEquals(CityLifeCodec.encode(state),CityLifeCodec.encode(restored));
    }
    @Test void forgedMoneyAndBrokenHouseholdReferencesAreRejected(){
        var state=populated();var money=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        money.getAsJsonArray("civilians").get(0).getAsJsonObject().addProperty("gold",900_000);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(money.toString()));
        var home=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();home.getAsJsonArray("households").remove(0);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(home.toString()));
    }
    @Test void nativeAirlinePassengersKeepActualCruisingAltitudeAcrossCheckpoint(){
        var state=populated();var person=state.civilians().iterator().next();
        person.position=new Position(12,387,-80);person.trip=UUID.randomUUID();
        long balance=person.gold();var restored=CityLifeCodec.decode(CityLifeCodec.encode(state)).civilian(person.id());
        assertEquals(person.position(),restored.position());assertEquals(person.trip(),restored.trip());assertEquals(balance,restored.gold());
        assertThrows(IllegalArgumentException.class,()->new Position(0,4096,0));
        var malformed=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        malformed.getAsJsonArray("civilians").get(0).getAsJsonObject().getAsJsonObject("position").addProperty("y",4096);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(malformed.toString()));
    }
    @Test void exactSchemaRejectsMissingUnknownWrongTypesAndOversizedLists(){
        var base=CityLifeCodec.encode(populated());
        for(String field:List.of("schema","density","properties","trainingSessions")){
            var root=JsonParser.parseString(base).getAsJsonObject();root.remove(field);assertThrows(RuntimeException.class,()->CityLifeCodec.decode(root.toString()));
        }
        var future=JsonParser.parseString(base).getAsJsonObject();future.addProperty("schema",2);assertThrows(RuntimeException.class,()->CityLifeCodec.decode(future.toString()));
        var wrong=JsonParser.parseString(base).getAsJsonObject();wrong.addProperty("density","24");assertThrows(RuntimeException.class,()->CityLifeCodec.decode(wrong.toString()));
        var extra=JsonParser.parseString(base).getAsJsonObject();extra.addProperty("unownedWallet",4);assertThrows(RuntimeException.class,()->CityLifeCodec.decode(extra.toString()));
    }
    @Test void interruptedParcelKeepsExactEscrowAndActualReturnTerminalAcrossCheckpoint(){
        var state=populated();String origin="f/0/0/shop/0",destination="f/0/0/hospital/0",garage="f/0/0/parking/0";
        state.registerFacility(garage,"PARKING",0,0,"Actual recovery terminal");
        var parcel=new Parcel(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),origin,destination,"{id:original,count:7,components:exact}",3);
        parcel.trip=UUID.randomUUID();state.parcels.put(parcel.id(),parcel);
        var legacy=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(parcel.id());
        assertNull(legacy.recovery());assertFalse(legacy.recovering());assertEquals(parcel.item,legacy.item);
        parcel.recovery=new ParcelRecovery(UUID.randomUUID(),UUID.randomUUID(),9);
        var pending=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(parcel.id());
        assertEquals(parcel.recovery(),pending.recovery());assertTrue(pending.recovering());assertEquals(ParcelStatus.IN_TRANSIT,pending.status());
        assertEquals(parcel.item,pending.item);assertEquals(-1,pending.completedCycle());
        parcel.status=ParcelStatus.RETURNED;parcel.completedCycle=5;parcel.returnFacility=garage;
        var arrived=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(parcel.id());
        assertEquals(garage,arrived.collectionFacility());assertFalse(arrived.recovering());assertEquals(parcel.item,arrived.item);
        assertEquals(origin,arrived.origin());assertEquals(destination,arrived.destination());assertEquals(parcel.trip(),arrived.trip());
        var malformed=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        malformed.getAsJsonArray("parcels").get(0).getAsJsonObject().remove("returnFacility");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(malformed.toString()));
        var badGeneration=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        badGeneration.getAsJsonArray("parcels").get(0).getAsJsonObject().getAsJsonObject("recovery").addProperty("generation",0);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(badGeneration.toString()));
    }
    @Test void guildCrystalParcelRetainsExactEscrowAndRejectsForeignOwnership(){
        var state=populated();String origin="f/0/0/shop/0",destination="f/0/0/resource_depot/0";
        state.registerFacility(destination,"RESOURCE_DEPOT",0,0,"Resource depot");
        UUID guild=UUID.randomUUID();var parcel=new Parcel(UUID.randomUUID(),guild,guild,origin,destination,"{id:original,count:7}",3);
        parcel.guildCrystalRank=3;parcel.trip=UUID.randomUUID();state.parcels.put(parcel.id(),parcel);
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(parcel.id());
        assertTrue(restored.guildOwned());assertEquals(3,restored.guildCrystalRank().intValue());
        assertEquals(guild,restored.sender());assertEquals(guild,restored.recipient());assertEquals(parcel.item,restored.item);
        var foreign=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        foreign.getAsJsonArray("parcels").get(0).getAsJsonObject().addProperty("recipient",UUID.randomUUID().toString());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(foreign.toString()));
        var wrongDepot=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        wrongDepot.getAsJsonArray("parcels").get(0).getAsJsonObject().addProperty("destination","f/0/0/hospital/0");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(wrongDepot.toString()));
        var badRank=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        badRank.getAsJsonArray("parcels").get(0).getAsJsonObject().addProperty("guildCrystalRank",10);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(badRank.toString()));
    }
    @Test void emptyLegacyMigrationIsAnExactStableEmptyState(){
        var state=new CityLifeState();var recovered=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(0,recovered.totalGold());assertTrue(recovered.civilians().isEmpty());assertTrue(recovered.properties().isEmpty());assertEquals("",recovered.infrastructureFingerprint());
    }
    @Test void incidentIdempotencyKeepsActualSourceAndBoundedAffectedResidents(){
        var state=populated();UUID id=UUID.randomUUID();var first=state.reportIncident(id,IncidentKind.GATE_BREAK,0,0,"native:incident",new Position(5,71,6),10);
        first.affected.add(state.civilians().iterator().next().id());
        assertSame(first,state.reportIncident(id,IncidentKind.FIRE,1,0,"other",new Position(100,90,100),11));
        state.resolveNativeIncident(id);var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(IncidentKind.GATE_BREAK,restored.incident(id).kind());assertEquals(first.affected(),restored.incident(id).affected());assertTrue(restored.incident(id).nativeResolved);
    }
    @Test void practiceReportsCannotDuplicateAndCarryNoCurrencyOrRaidReward(){
        var state=populated();long money=state.totalGold();var report=new TrainingReport(UUID.randomUUID(),UUID.randomUUID(),"f/0/0/training_center/0",Equipment.PRECISION,Grade.E,10,610,8,42.5,6,true,"Completed practice");
        state.trainingReport(report);state.trainingReport(report);assertEquals(1,state.reports().size());assertEquals(money,state.totalGold());
        assertEquals(report,CityLifeCodec.decode(CityLifeCodec.encode(state)).reports().iterator().next());
    }
    @Test void nativeHunterJourneyKeepsOperationViewAndTicketWithoutDuplicateIdentity(){
        var state=populated();UUID hunter=UUID.randomUUID(),operation=UUID.randomUUID();
        var journey=new HunterJourney(hunter,operation,JourneyKind.GUILD_GATE,"f/0/0/house/0","f/0/0/shop/0",new Position(10,71,20),9);
        journey.view=UUID.randomUUID();journey.trip=UUID.randomUUID();journey.stage=JourneyStage.TRAVELLING;
        journey.previousGroup=UUID.randomUUID();journey.nextAttemptTick=200;state.hunterJourneys.put(hunter,journey);
        long gold=state.totalGold();var restored=CityLifeCodec.decode(CityLifeCodec.encode(state)).hunterJourney(hunter);
        assertEquals(operation,restored.operation());assertEquals(journey.view(),restored.view());assertEquals(journey.trip(),restored.trip());
        assertEquals(JourneyStage.TRAVELLING,restored.stage());assertEquals(gold,state.totalGold());assertNull(state.civilian(hunter));
        var duplicate=new HunterJourney(UUID.randomUUID(),operation,JourneyKind.GUILD_GATE,journey.origin(),journey.destination(),journey.target(),9);
        duplicate.view=journey.view;state.hunterJourneys.put(duplicate.hunter,duplicate);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        state.hunterJourneys.remove(duplicate.hunter);journey.trip=null;
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
    }
    @Test void noPartialOrUnbackedNecessitiesPaymentEvenAfterReopen(){
        var state=populated();String shop="f/0/0/shop/0";
        UUID buyer=state.civilians().iterator().next().id();
        var stock=state.business(shop).stock;
        stock.replaceAll((good,count)->0);
        for(int bread=0;bread<=1;bread++){
            stock.put(Good.BREAD,bread);stock.put(Good.APPLE,bread);
            String before=CityLifeCodec.encode(state);
            var reopened=CityLifeCodec.decode(before);
            assertFalse(reopened.purchaseNecessities(buyer,shop,10));
            assertEquals(before,CityLifeCodec.encode(reopened));
        }
        stock.put(Good.BAKED_POTATO,1);
        assertTrue(state.purchaseNecessities(buyer,shop,10));
        assertEquals(1,state.business(shop).stock().get(Good.BREAD).intValue());
    }
    @Test void necessitiesConsumeExactValueOnceAcrossCountersAndReload(){
        var state=populated();String shop="f/0/0/shop/0", restaurant="f/0/0/restaurant/0";
        state.registerFacility(restaurant,"RESTAURANT",0,0,"24 Forest Lane");
        var buyer=state.civilians().iterator().next();var store=state.business(shop);
        var before=store.stock();long gold=buyer.gold(),cash=store.cash(),all=state.totalGold();
        assertTrue(state.purchaseNecessities(buyer.id(),shop,10));
        var next=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(gold-8,next.civilian(buyer.id()).gold());
        assertEquals(cash+8,next.business(shop).cash());assertEquals(all,next.totalGold());
        assertEquals(8,next.business(shop).totalSales());
        var after=next.business(shop).stock();
        assertEquals(before.get(Good.APPLE)-1,after.get(Good.APPLE).intValue());
        assertEquals(before.get(Good.BAKED_POTATO)-1,after.get(Good.BAKED_POTATO).intValue());
        assertEquals(before.get(Good.BREAD),after.get(Good.BREAD));
        var snapshot=CityLifeCodec.encode(next);
        assertFalse(next.purchaseNecessities(buyer.id(),restaurant,10));
        assertFalse(next.purchaseNecessities(buyer.id(),shop,9));
        assertEquals(snapshot,CityLifeCodec.encode(next));
    }
    @Test void twoLoavesCoverAnEightGoldShortageWithoutTakingTheLastApple(){
        var state=populated();String facility="f/0/0/supermarket/0";
        state.registerFacility(facility,"SUPERMARKET",0,0,"1 Market Lane");
        var buyer=state.civilians().iterator().next();
        var store=state.business(facility);
        store.stock.put(Good.BAKED_POTATO,0);store.stock.put(Good.APPLE,1);store.stock.put(Good.BREAD,2);
        assertTrue(state.purchaseNecessities(buyer.id(),facility,21));
        var next=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(0,next.business(facility).stock().get(Good.BREAD).intValue());
        assertEquals(1,next.business(facility).stock().get(Good.APPLE).intValue());
        assertFalse(next.purchaseNecessities(buyer.id(),facility,22));
    }
    @Test void necessitiesOverflowRefusalPreservesTheEntireStore(){
        var state=populated();String shop="f/0/0/shop/0";
        var buyer=state.civilians().iterator().next();
        state.business(shop).totalSales=Long.MAX_VALUE-7;
        var before=CityLifeCodec.encode(state);
        assertFalse(state.purchaseNecessities(buyer.id(),shop,10));
        assertEquals(before,CityLifeCodec.encode(state));
        state.business(shop).totalSales=Long.MAX_VALUE-8;
        assertTrue(state.purchaseNecessities(buyer.id(),shop,10));
        assertEquals(Long.MAX_VALUE,CityLifeCodec.decode(CityLifeCodec.encode(state)).business(shop).totalSales());
    }

    private static final class Attached implements SocietyServicesCarrier {
        SocietyServicesState services;
        net.minecraft.nbt.Tag quarantine;
        public SocietyServicesState hg$getServices() { return services; }
        public net.minecraft.nbt.Tag hg$getQuarantinedServices() { return quarantine; }
        public void hg$setServices(SocietyServicesState state) { throw new AssertionError("Unexpected write"); }
        public void hg$setQuarantinedServices(net.minecraft.nbt.Tag tag) { throw new AssertionError("Unexpected write"); }
    }

    @Test void newResponseUsesTheAttachedJourneyWithoutCreatingOrRepairingServices() {
        var owner = new Attached();
        var hunter = UUID.randomUUID();
        assertTrue(SocietyServicesCarrier.travelAllowsNewResponse(owner, hunter));
        assertNull(owner.services);
        assertFalse(SocietyServicesCarrier.travelAllowsNewResponse(null, hunter));
        assertFalse(SocietyServicesCarrier.travelAllowsNewResponse(owner, null));
        owner.quarantine = new net.minecraft.nbt.CompoundTag();
        assertFalse(SocietyServicesCarrier.travelAllowsNewResponse(owner, hunter));
        owner.services = new SocietyServicesState();
        assertFalse(SocietyServicesCarrier.travelAllowsNewResponse(owner, hunter));
        owner.quarantine = null;
        assertTrue(SocietyServicesCarrier.travelAllowsNewResponse(owner, hunter));
    }

    @Test void newResponseChecksEveryJourneyStageForOnlyTheSelectedHunter() {
        var owner = new Attached();
        owner.services = new SocietyServicesState();
        UUID hunter = UUID.randomUUID(), free = UUID.randomUUID();
        for (var kind : JourneyKind.values()) {
            var j = new HunterJourney(hunter,UUID.randomUUID(),kind,"f/0/0/house/0","f/0/0/shop/0",
                    new Position(10,71,20),9);
            owner.services.cityLife().hunterJourneys.put(hunter,j);
            for (var stage : JourneyStage.values()) {
                j.stage = stage;
                boolean released = stage == JourneyStage.ARRIVED || stage == JourneyStage.CANCELLED;
                assertEquals(released,SocietyServicesCarrier.travelAllowsNewResponse(owner,hunter),kind+" "+stage);
                assertTrue(SocietyServicesCarrier.travelAllowsNewResponse(owner,free));
                assertSame(j,owner.services.cityLife().hunterJourney(hunter));
                assertEquals(stage,j.stage());
            }
        }
    }

    @Test void aReloadedEmergencyPassengerStillOwnsTheTicketUntilTheJourneyCloses() {
        var state = populated();
        UUID hunter = UUID.randomUUID(), operation = UUID.randomUUID(), ticket = UUID.randomUUID();
        var j = new HunterJourney(hunter,operation,JourneyKind.EMERGENCY,"f/0/0/house/0","f/0/0/shop/0",
                new Position(10,71,20),9);
        j.view = UUID.randomUUID();
        j.trip = ticket;
        j.stage = JourneyStage.TRAVELLING;
        state.hunterJourneys.put(hunter,j);
        var restored = CityLifeCodec.decode(CityLifeCodec.encode(state)).hunterJourney(hunter);
        var owner = new Attached();
        owner.services = new SocietyServicesState();
        owner.services.cityLife().hunterJourneys.put(hunter,restored);
        assertFalse(SocietyServicesCarrier.travelAllowsNewResponse(owner,hunter));
        assertEquals(ticket,restored.trip());
        assertEquals(operation,restored.operation());
        restored.stage = JourneyStage.ARRIVED;
        assertTrue(SocietyServicesCarrier.travelAllowsNewResponse(owner,hunter));
    }
}
