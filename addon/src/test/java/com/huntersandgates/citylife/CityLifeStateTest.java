package com.huntersandgates.citylife;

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
    private static com.huntersandgates.transport.service.TransportState.Trip freightTicket(
            Parcel parcel,UUID id,UUID sender,String origin,String destination,String cargo,
            com.huntersandgates.transport.service.TransportState.ActorKind actorKind,
            com.huntersandgates.transport.service.TransportState.Status status,boolean physical){
        var actor=new com.huntersandgates.transport.service.TransportState.Actor(actorKind,sender);
        boolean terminal=status==com.huntersandgates.transport.service.TransportState.Status.ARRIVED
                ||status==com.huntersandgates.transport.service.TransportState.Status.CANCELLED;
        return new com.huntersandgates.transport.service.TransportState.Trip(id,actor,
                com.huntersandgates.transport.service.TransportState.Purpose.FREIGHT,origin,destination,
                List.of("test-route"),0,status,1,1,2,0,5,0,physical?UUID.randomUUID():null,
                cargo,physical,terminal?2:-1);
    }
    @Test void freightReleaseRequiresTheExactOriginalTicketAndOutcome(){
        var actorKind=com.huntersandgates.transport.service.TransportState.ActorKind.GUILD;
        var arrived=com.huntersandgates.transport.service.TransportState.Status.ARRIVED;
        var cancelled=com.huntersandgates.transport.service.TransportState.Status.CANCELLED;
        UUID guild=UUID.randomUUID();var parcel=new Parcel(UUID.randomUUID(),guild,guild,
                "f/0/0/shop/0","f/0/0/resource_depot/0","{id:original,count:7}",1);
        parcel.guildCrystalRank=3;parcel.trip=UUID.randomUUID();
        var ticket=freightTicket(parcel,parcel.trip,guild,parcel.origin,parcel.destination,parcel.id.toString(),actorKind,arrived,false);
        assertTrue(parcel.matchesTicket(ticket));assertFalse(parcel.releaseAuthorized(ticket));
        parcel.status=ParcelStatus.READY;
        assertTrue(parcel.releaseAuthorized(ticket));
        assertFalse(parcel.releaseAuthorized(freightTicket(parcel,UUID.randomUUID(),guild,parcel.origin,parcel.destination,parcel.id.toString(),actorKind,arrived,false)));
        assertFalse(parcel.releaseAuthorized(freightTicket(parcel,parcel.trip,UUID.randomUUID(),parcel.origin,parcel.destination,parcel.id.toString(),actorKind,arrived,false)));
        assertFalse(parcel.releaseAuthorized(freightTicket(parcel,parcel.trip,guild,parcel.destination,parcel.origin,parcel.id.toString(),actorKind,arrived,false)));
        assertFalse(parcel.releaseAuthorized(freightTicket(parcel,parcel.trip,guild,parcel.origin,parcel.destination,UUID.randomUUID().toString(),actorKind,arrived,false)));
        assertFalse(parcel.releaseAuthorized(freightTicket(parcel,parcel.trip,guild,parcel.origin,parcel.destination,parcel.id.toString(),com.huntersandgates.transport.service.TransportState.ActorKind.PLAYER,arrived,false)));
        assertFalse(parcel.releaseAuthorized(freightTicket(parcel,parcel.trip,guild,parcel.origin,parcel.destination,parcel.id.toString(),actorKind,arrived,true)));
        var returned=freightTicket(parcel,parcel.trip,guild,parcel.origin,parcel.destination,parcel.id.toString(),actorKind,cancelled,false);
        assertFalse(parcel.releaseAuthorized(returned));
        parcel.status=ParcelStatus.RETURNED;assertTrue(parcel.releaseAuthorized(returned));assertFalse(parcel.releaseAuthorized(ticket));
        parcel.recovery=new ParcelRecovery(UUID.randomUUID(),UUID.randomUUID(),1);
        assertFalse(parcel.releaseAuthorized(returned));
        parcel.returnFacility="f/0/0/parking/0";assertTrue(parcel.releaseAuthorized(returned));
    }
    @Test void duplicateFreightTicketsAndConcurrentGuildShipmentsAreRejectedOnReload(){
        var state=populated();String origin="f/0/0/shop/0",destination="f/0/0/resource_depot/0";
        state.registerFacility(destination,"RESOURCE_DEPOT",0,0,"Resource depot");
        UUID guild=UUID.randomUUID();
        var a=new Parcel(UUID.randomUUID(),guild,guild,origin,destination,"{id:original,count:7}",1);
        var b=new Parcel(UUID.randomUUID(),guild,guild,origin,destination,"{id:original,count:9}",1);
        a.guildCrystalRank=3;b.guildCrystalRank=3;a.trip=UUID.randomUUID();b.trip=a.trip;
        state.parcels.put(a.id(),a);state.parcels.put(b.id(),b);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        b.trip=UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        a.status=ParcelStatus.CLAIMED;a.item="";a.completedCycle=2;
        assertEquals(2,CityLifeCodec.decode(CityLifeCodec.encode(state)).parcels.size());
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
}
