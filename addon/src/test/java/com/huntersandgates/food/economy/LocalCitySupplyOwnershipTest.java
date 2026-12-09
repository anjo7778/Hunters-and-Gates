package com.huntersandgates.food.economy;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.transport.service.BusinessFreightManifest;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.food.economy.RegionalShipment.CargoPhase.*;
import static com.huntersandgates.food.economy.RegionalShipment.DriverLeg.*;
import static org.junit.jupiter.api.Assertions.*;

/** Original Food/City owners and declared domain handoffs only. These
 * controls prove local-controller exclusion, not native movement or saves. */
final class LocalCitySupplyOwnershipTest {
    private static final String STORE="f/0/0/shop/0",OTHER="f/0/0/shop/1",SOURCE="warehouse",BREAD="minecraft:bread";
    private static final UUID DRIVER=new UUID(0,941),RECEIVER=new UUID(0,942);
    private static final CityLifeState.FoodSupplyAuthority FINITE=CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY;
    private static FoodEconomy.Position pos(int x,int z){return new FoodEconomy.Position("minecraft:overworld",x,64,z);}
    private record Fixture(FoodEconomy food,CityLifeState city){}
    private static Fixture fixture(){
        var food=new FoodEconomy();
        food.addBusiness(SOURCE,FoodEconomy.BusinessKind.WAREHOUSE,"Original warehouse",pos(0,0),100,128,0);
        food.addCitizen(DRIVER,"Original driver",FoodEconomy.CitizenKind.CIVILIAN,pos(0,0),30);
        food.assignWorker(DRIVER,SOURCE,FoodEconomy.WorkerRole.DRIVER,0,0);
        food.importStock(SOURCE,BREAD,8);food.tick(0,128,FoodEconomy.UNLOADED);
        var city=new CityLifeState();city.bind("a".repeat(64));city.registerFacility(STORE,"SHOP",0,0,"Original market");
        assertTrue(city.bindFiniteFoodSupplier(STORE,SOURCE));
        return new Fixture(food,city);
    }
    private static RegionalSupplyRoute route(String destination,String commodity){
        // Both this source-to-door local distance and the regional terminal
        // legs satisfy their existing bounds; geometry cannot choose owner.
        return new RegionalSupplyRoute("a".repeat(64),"district","b".repeat(64),SOURCE,destination,commodity,
                "native-parking/"+"c".repeat(64),"native-parking/"+"d".repeat(64),
                pos(0,0),pos(-2,0),pos(-10,0),pos(10,4),pos(10,0),10);
    }
    private static FoodEconomy copy(FoodEconomy food){return FoodEconomy.fromJson(food.toJson());}
    private static CityLifeState copy(CityLifeState city){return CityLifeCodec.decode(CityLifeCodec.encode(city));}
    private static FoodEconomy.CitySupplyManifest local(Fixture f,FoodEconomy saved){
        return CitySupplyAdmission.reserveNextLocal(f.food,saved,f.city,copy(f.city),STORE,SOURCE,pos(10,0),true,DRIVER::equals);
    }
    private static CitySupplyCoordinator.Result localStep(FoodEconomy food,FoodEconomy saved,CityLifeState city,
                                                          CityLifeState savedCity,FoodEconomy.CitySupplyManifest manifest){
        return CitySupplyCoordinator.localStep(food,saved,city,savedCity,manifest,FINITE,true);
    }
    private static void unchanged(FoodEconomy live,FoodEconomy saved,CityLifeState city,CityLifeState savedCity,Runnable check){
        var a=live.toJson();var b=saved.toJson();var c=CityLifeCodec.encode(city);var d=CityLifeCodec.encode(savedCity);
        check.run();assertEquals(a,live.toJson());assertEquals(b,saved.toJson());
        assertEquals(c,CityLifeCodec.encode(city));assertEquals(d,CityLifeCodec.encode(savedCity));
    }
    private static void blocked(CitySupplyCoordinator.Result result){
        assertEquals(CitySupplyRecovery.Decision.BLOCKED,result.decision());assertFalse(result.cityChanged());assertFalse(result.foodChanged());
    }
    private static FoodEconomy.CitySupplyManifest regional(Fixture f){
        var route=route(STORE,"food");assertTrue(f.food.enrollRegionalRoute(route));
        var manifest=CitySupplyAdmission.reserveNext(f.food,copy(f.food),f.city,copy(f.city),STORE,SOURCE,pos(10,0),true,DRIVER::equals);
        assertNotNull(manifest,"The regional controller retains its original admission API");
        assertTrue(f.food.attachRegionalShipment(manifest,route,RECEIVER));return manifest;
    }
    private static void advance(FoodEconomy food,FoodEconomy.CitySupplyManifest manifest,
                                RegionalShipment.CargoPhase phase,RegionalShipment.DriverLeg leg,RegionalShipment.Carrier carrier){
        var current=food.regionalShipment(manifest.sequence()).orElseThrow();
        assertTrue(food.advanceRegionalShipment(current,current.with(phase,leg,null,carrier)));
    }
    private static void readyRegional(FoodEconomy food,FoodEconomy.CitySupplyManifest manifest){
        var route=food.regionalShipment(manifest.sequence()).orElseThrow().route();
        var exact=BusinessFreightManifest.from(manifest,route.originParking(),route.destinationParking());
        var carrier=new RegionalShipment.Carrier(exact.tripId(),exact.cargo(),route.originParking(),route.destinationParking());
        advance(food,manifest,TO_ORIGIN,TO_TERMINAL,null);advance(food,manifest,AT_ORIGIN,AT_TERMINAL,null);
        advance(food,manifest,LOADING,AT_TERMINAL,carrier);advance(food,manifest,CARRIER,RETURN_TRANSFER,carrier);
        advance(food,manifest,CARRIER,RETURN_DOCK,carrier);advance(food,manifest,CARRIER,HOME,carrier);
        advance(food,manifest,AT_DESTINATION,HOME,carrier);advance(food,manifest,WITH_RECEIVER,HOME,carrier);
        advance(food,manifest,DELIVERED,HOME,carrier);
    }
    private static void readyLocal(FoodEconomy food,FoodEconomy.CitySupplyManifest manifest){
        var declared=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView business){return true;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment){return true;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView shipment){return false;}
            public boolean customerPresent(UUID who,String business){return false;}
            public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView shipment){return manifest.equals(m);}
            public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView shipment){return manifest.equals(m);}
        };
        food.tick(1,128,declared);food.tick(food.shipments().getFirst().dueAt(),128,declared);
        assertEquals(CitySupplyRecovery.Source.READY,food.citySupplyEvidence(manifest));
    }

    @Test void eitherOriginalEnrollmentBlocksFreshLocalReservationWithoutSpendingOrAllocating(){
        var f=fixture();var beforeEnrollment=copy(f.food);var savedCity=copy(f.city);
        assertTrue(f.food.enrollRegionalRoute(route(STORE,"food")));
        unchanged(f.food,beforeEnrollment,f.city,savedCity,()->assertNull(local(f,beforeEnrollment)));
        var savedEnrollment=copy(f.food);var oldLive=new Fixture(beforeEnrollment,f.city);
        unchanged(beforeEnrollment,savedEnrollment,f.city,savedCity,()->assertNull(local(oldLive,savedEnrollment)));
        assertFalse(CitySupplyAdmission.localReservationAllowed(null,STORE));
        assertNull(CitySupplyAdmission.reserveNextLocal(f.food,null,f.city,savedCity,STORE,SOURCE,pos(10,0),true,DRIVER::equals));
    }

    @Test void anEarlierUnattachedLocalShipmentCompletesItsOriginalSaveSequenceAfterRegionalEnrollment(){
        var f=fixture();var manifest=local(f,copy(f.food));assertNotNull(manifest);
        assertTrue(f.food.enrollRegionalRoute(route(STORE,"food")));readyLocal(f.food,manifest);
        var ready=copy(f.food);var originalCity=copy(f.city);
        long source=f.food.business(SOURCE).balance(),cash=f.city.business(STORE).cash();
        int stock=f.city.business(STORE).stock().get(CityLifeState.Good.BREAD);
        assertTrue(CitySupplyCoordinator.localShipment(f.food,manifest));
        assertEquals(CitySupplyRecovery.Decision.APPLY_RECEIVER,localStep(f.food,ready,f.city,originalCity,manifest).decision());
        assertEquals(CitySupplyRecovery.Decision.WAIT_FOR_RECEIVER_SAVE,localStep(f.food,ready,f.city,originalCity,manifest).decision());
        var applied=copy(f.city);
        assertEquals(CitySupplyRecovery.Decision.ACKNOWLEDGE_SOURCE,localStep(f.food,ready,f.city,applied,manifest).decision());
        assertEquals(CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_ACK_SAVE,localStep(f.food,ready,f.city,applied,manifest).decision());
        var paid=copy(f.food);
        assertEquals(CitySupplyRecovery.Decision.COMPLETE,localStep(f.food,paid,f.city,applied,manifest).decision());
        assertEquals(source+manifest.payment(),f.food.business(SOURCE).balance());
        assertEquals(cash-manifest.payment(),f.city.business(STORE).cash());
        assertEquals(stock+manifest.quantity(),f.city.business(STORE).stock().get(CityLifeState.Good.BREAD));
        assertEquals(1,f.food.completedDeliveries());
        assertNull(local(f,paid),"Future orders now belong to the explicitly enrolled regional route");
    }

    @Test void readyRegionalCargoCannotUseTheLocalReceiverOrSourceSettlementPath(){
        var f=fixture();var manifest=regional(f);readyRegional(f.food,manifest);
        var saved=copy(f.food);var savedCity=copy(f.city);
        assertEquals(CitySupplyRecovery.Source.READY,saved.citySupplyEvidence(manifest));
        unchanged(f.food,saved,f.city,savedCity,()->blocked(localStep(f.food,saved,f.city,savedCity,manifest)));
        // The real regional coordinator remains available with these same
        // declared receipts; only the competing local entrypoint is refused.
        assertEquals(CitySupplyRecovery.Decision.APPLY_RECEIVER,
                CitySupplyCoordinator.step(f.food,f.city,manifest,saved.citySupplyEvidence(manifest),Optional.of(savedCity),FINITE,true).decision());
        var applied=copy(f.city);
        unchanged(f.food,saved,f.city,applied,()->blocked(localStep(f.food,saved,f.city,applied,manifest)));
        assertEquals(CitySupplyRecovery.Source.READY,f.food.citySupplyEvidence(manifest),"Local settlement cannot release the reserved regional driver");
    }

    @Test void liveOrPrimaryAttachmentAloneBlocksLocalMutationDuringAnInterruptedSave(){
        var f=fixture();assertTrue(f.food.enrollRegionalRoute(route(STORE,"food")));
        var manifest=CitySupplyAdmission.reserveNext(f.food,copy(f.food),f.city,copy(f.city),STORE,SOURCE,pos(10,0),true,DRIVER::equals);
        assertNotNull(manifest);var unattached=copy(f.food);
        assertTrue(f.food.attachRegionalShipment(manifest,route(STORE,"food"),RECEIVER));
        var attached=copy(f.food);var savedCity=copy(f.city);
        unchanged(f.food,unattached,f.city,savedCity,()->blocked(localStep(f.food,unattached,f.city,savedCity,manifest)));
        unchanged(unattached,attached,f.city,savedCity,()->blocked(localStep(unattached,attached,f.city,savedCity,manifest)));
    }

    @Test void retainedRegionalTerminalReceiptsRemainExcludedAfterSourceAcknowledgement(){
        var f=fixture();var manifest=regional(f);readyRegional(f.food,manifest);
        var ready=copy(f.food);var originalCity=copy(f.city);
        assertEquals(CitySupplyRecovery.Decision.APPLY_RECEIVER,
                CitySupplyCoordinator.step(f.food,f.city,manifest,ready.citySupplyEvidence(manifest),Optional.of(originalCity),FINITE,true).decision());
        var applied=copy(f.city);
        assertEquals(CitySupplyRecovery.Decision.ACKNOWLEDGE_SOURCE,
                CitySupplyCoordinator.step(f.food,f.city,manifest,ready.citySupplyEvidence(manifest),Optional.of(applied),FINITE,true).decision());
        var terminal=f.food.regionalShipment(manifest.sequence()).orElseThrow();var paid=copy(f.food);
        assertNull(f.food.pendingCitySupply(STORE));assertFalse(CitySupplyCoordinator.localShipment(f.food,manifest));
        unchanged(f.food,ready,f.city,applied,()->blocked(localStep(f.food,ready,f.city,applied,manifest)));
        assertTrue(f.food.forgetRegionalTerminal(terminal));
        unchanged(f.food,paid,f.city,applied,()->blocked(localStep(f.food,paid,f.city,applied,manifest)));
        assertNull(local(f,copy(f.food)),"Removing a completed terminal cannot transfer future route ownership to the local pilot");
    }

    @Test void unrelatedRegionalCommoditiesAndDestinationsDoNotDisableOriginalLocalFood(){
        var f=fixture();assertTrue(f.food.enrollRegionalRoute(route(STORE,"minecraft:paper")));
        assertTrue(f.food.enrollRegionalRoute(route(OTHER,"food")));
        assertTrue(CitySupplyAdmission.localReservationAllowed(f.food,STORE));
        var manifest=local(f,copy(f.food));assertNotNull(manifest);
        assertEquals(STORE,manifest.destination());assertEquals(SOURCE,manifest.source());
        assertTrue(CitySupplyCoordinator.localShipment(f.food,manifest));
    }
}
