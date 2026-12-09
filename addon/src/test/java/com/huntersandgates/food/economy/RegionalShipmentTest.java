package com.huntersandgates.food.economy;

import com.google.gson.JsonObject;
import com.huntersandgates.transport.service.BusinessFreightManifest;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.food.economy.RegionalShipment.CargoPhase.*;
import static com.huntersandgates.food.economy.RegionalShipment.DriverLeg.*;
import static org.junit.jupiter.api.Assertions.*;

/** Original owner transition and save-format invariants. Native body/vehicle
 * attendance and primary filesystem ordering are separate runtime proofs. */
final class RegionalShipmentTest {
    private static final String SOURCE="district:warehouse",SHOP="f/0/0/shop/0";
    private static final String A="native-parking/"+"a".repeat(64),B="native-parking/"+"b".repeat(64),C="native-parking/"+"c".repeat(64);
    private static final UUID DRIVER=new UUID(0,801),RECEIVER=new UUID(0,802);
    private static FoodEconomy.Position pos(int x,int z){return new FoodEconomy.Position("minecraft:overworld",x,64,z);}
    private record Fixture(FoodEconomy food,FoodEconomy.CitySupplyManifest manifest,RegionalSupplyRoute route){}
    private static Fixture fixture(){
        var food=new FoodEconomy();
        food.addBusiness(SOURCE,FoodEconomy.BusinessKind.WAREHOUSE,"Original warehouse",pos(35,21),1000,128,0);
        food.addCitizen(DRIVER,"Original driver",FoodEconomy.CitizenKind.CIVILIAN,pos(35,21),30);
        food.assignWorker(DRIVER,SOURCE,FoodEconomy.WorkerRole.DRIVER,0,0);
        food.importStock(SOURCE,"minecraft:bread",8);food.tick(0,128,FoodEconomy.UNLOADED);
        var route=new RegionalSupplyRoute("d".repeat(64),"district","e".repeat(64),SOURCE,SHOP,"food",A,B,
                pos(35,21),pos(-2,21),pos(-2,1),pos(300,20),pos(300,0),10);
        assertTrue(food.enrollRegionalRoute(route));
        var manifest=food.requestCitySupply(SOURCE,SHOP,route.doorway(),"minecraft:bread",5,100);
        assertNotNull(manifest);assertTrue(food.attachRegionalShipment(manifest,route,RECEIVER));
        return new Fixture(food,manifest,route);
    }
    private static RegionalShipment current(Fixture f){return f.food.regionalShipment(f.manifest.sequence()).orElseThrow();}
    private static RegionalShipment.Carrier carrier(Fixture f){
        var bound=BusinessFreightManifest.from(f.manifest,A,B);
        return new RegionalShipment.Carrier(bound.tripId(),bound.cargo(),A,B);
    }
    private static RegionalShipment advance(Fixture f,RegionalShipment next){
        assertTrue(f.food.advanceRegionalShipment(current(f),next));
        assertEquals(next,FoodEconomy.fromJson(f.food.toJson()).regionalShipment(f.manifest.sequence()).orElseThrow());
        return next;
    }
    private static RegionalShipment origin(Fixture f){
        var moving=advance(f,current(f).with(TO_ORIGIN,TO_TERMINAL,null,null));
        return advance(f,moving.with(AT_ORIGIN,AT_TERMINAL,null,null));
    }
    private static RegionalShipment carried(Fixture f){
        var waiting=origin(f);var reference=carrier(f);
        var loading=advance(f,waiting.with(LOADING,AT_TERMINAL,null,reference));
        var carried=advance(f,loading.with(CARRIER,RETURN_TRANSFER,null,reference));
        carried=advance(f,carried.with(CARRIER,RETURN_DOCK,null,reference));
        return advance(f,carried.with(CARRIER,HOME,null,reference));
    }
    private static RegionalShipment delivered(Fixture f){
        var cargo=carried(f);
        cargo=advance(f,cargo.with(AT_DESTINATION,HOME,null,cargo.carrier()));
        cargo=advance(f,cargo.with(WITH_RECEIVER,HOME,null,cargo.carrier()));
        return advance(f,cargo.with(DELIVERED,HOME,null,cargo.carrier()));
    }
    private static void corrupted(JsonObject healthy,Consumer<JsonObject> mutation){
        var changed=healthy.deepCopy();mutation.accept(changed);
        assertThrows(IllegalArgumentException.class,()->FoodEconomy.fromJson(changed));
    }
    private static JsonObject cargo(JsonObject json){return json.getAsJsonObject("shipments").getAsJsonObject("shipment:1").getAsJsonObject("regional");}

    @Test void aSaveRetryMayPersistOnlyTheRetainedNextPhysicalStep(){
        var f=fixture();var initial=current(f);
        var first=initial.with(TO_ORIGIN,TO_TERMINAL,null,null);
        var docked=first.with(AT_ORIGIN,AT_TERMINAL,null,null);
        assertTrue(FoodEconomy.regionalFollows(initial,first));
        assertTrue(FoodEconomy.regionalFollows(first,docked));
        assertFalse(FoodEconomy.regionalFollows(first,initial),"A newer primary must not be replaced by rolled-back live custody");
        assertFalse(FoodEconomy.regionalFollows(initial,docked),"A failed save cannot conceal multiple unverified handoffs");
        var other=new RegionalShipment(first.manifest(),first.route(),first.driver(),new UUID(0,999),first.phase(),first.driverLeg(),null,null);
        assertFalse(FoodEconomy.regionalFollows(initial,other),"A changed receiver is a conflict, not an unsaved forward step");
        assertFalse(FoodEconomy.regionalFollows(null,first));
        assertEquals(initial,current(f),"Checking primary/save ordering never mutates the live cargo");
    }

    @Test void bookingAndLoadedCargoAreDifferentDurablePhases(){
        var f=fixture();var before=f.food.toJson();
        f.food.tick(10_000,128,FoodEconomy.UNLOADED);
        assertEquals(TO_ORIGIN,current(f).phase());assertNull(f.food.readyCitySupply(f.manifest.shipmentId()));
        assertEquals(8,f.food.totalCommodity("minecraft:bread"));
        var initial=current(f);var waiting=origin(f);var reference=carrier(f);
        assertFalse(f.food.advanceRegionalShipment(waiting,waiting.with(CARRIER,AT_TERMINAL,null,reference)),
                "A ticket cannot skip the explicit native loading phase");
        var loading=advance(f,waiting.with(LOADING,AT_TERMINAL,null,reference));
        assertEquals(CitySupplyRecovery.Source.RESERVED,f.food.citySupplyEvidence(f.manifest));
        assertFalse(f.food.advanceRegionalShipment(initial,loading),"A stale callback cannot overwrite newer custody");
        var inTruck=advance(f,loading.with(CARRIER,RETURN_TRANSFER,null,reference));
        assertFalse(f.food.advanceRegionalShipment(inTruck,inTruck.with(DELIVERED,RETURN_TRANSFER,null,reference)),
                "Road custody cannot skip the actual destination employee and doorway");
        assertNull(f.food.readyCitySupply(f.manifest.shipmentId()));
        assertEquals(5,f.food.shipments().getFirst().quantity());
        assertEquals(2,before.get("schema").getAsInt());
    }

    @Test void receiverArrivalAndSourceDriverHomeAreBothRequiredBeforeInvoice(){
        var f=fixture();var waiting=origin(f);var reference=carrier(f);
        var cargo=advance(f,waiting.with(LOADING,AT_TERMINAL,null,reference));
        cargo=advance(f,cargo.with(CARRIER,RETURN_TRANSFER,null,reference));
        cargo=advance(f,cargo.with(AT_DESTINATION,RETURN_TRANSFER,null,reference));
        cargo=advance(f,cargo.with(WITH_RECEIVER,RETURN_TRANSFER,null,reference));
        cargo=advance(f,cargo.with(DELIVERED,RETURN_TRANSFER,null,reference));
        assertFalse(cargo.ready());assertFalse(f.food.canAcknowledgeCitySupply(f.manifest));
        cargo=advance(f,cargo.with(DELIVERED,RETURN_DOCK,null,reference));
        assertNull(f.food.readyCitySupply(f.manifest.shipmentId()));
        cargo=advance(f,cargo.with(DELIVERED,HOME,null,reference));
        assertTrue(cargo.ready());assertEquals(f.manifest,f.food.readyCitySupply(f.manifest.shipmentId()));
        assertTrue(f.food.canAcknowledgeCitySupply(f.manifest));
    }

    @Test void paidTerminalRetainsEmployeeAndBlocksNewCargoUntilExactRetirement(){
        var f=fixture();var terminal=delivered(f);
        assertTrue(f.food.acknowledgeDurableCitySupply(f.manifest));
        var reopened=FoodEconomy.fromJson(f.food.toJson());
        assertEquals(terminal,reopened.regionalShipment(f.manifest.sequence()).orElseThrow());
        assertEquals(CitySupplyRecovery.Source.RETIRED,reopened.citySupplyEvidence(f.manifest));
        assertNull(reopened.requestCitySupply(SOURCE,SHOP,f.route.doorway(),"minecraft:bread",1,100));
        assertTrue(reopened.forgetRegionalTerminal(terminal));assertFalse(reopened.forgetRegionalTerminal(terminal));
        assertTrue(reopened.regionalShipments().isEmpty());
        assertNotNull(reopened.requestCitySupply(SOURCE,SHOP,f.route.doorway(),"minecraft:bread",1,100));
        assertEquals(CitySupplyRecovery.Source.RETIRED,reopened.citySupplyEvidence(f.manifest),
                "Ticket retirement never erases the paid original invoice");
    }

    @Test void cancellationRestoresOnlyOriginalCargoAtTheSourceDock(){
        var f=fixture();var waiting=origin(f);
        var returning=advance(f,waiting.with(WITH_RETURN_DRIVER,RETURN_TRANSFER,null,null));
        assertFalse(f.food.returnRegionalSupply(returning));
        returning=advance(f,returning.with(WITH_RETURN_DRIVER,RETURN_DOCK,null,null));
        var returned=advance(f,returning.with(RETURNED,HOME,null,null));
        long cash=f.food.business(SOURCE).balance();
        assertTrue(f.food.returnRegionalSupply(returned));assertFalse(f.food.returnRegionalSupply(returned));
        assertEquals(8,f.food.business(SOURCE).stock().get("minecraft:bread"));assertEquals(8,f.food.totalCommodity("minecraft:bread"));
        assertEquals(cash,f.food.business(SOURCE).balance());assertNull(f.food.latestCitySupplyAcknowledgement(SHOP));
        assertEquals(0,f.food.completedDeliveries());assertTrue(f.food.citySupplyReturnEvidence(f.manifest));
        var reopened=FoodEconomy.fromJson(f.food.toJson());
        assertTrue(reopened.citySupplyReturnEvidence(f.manifest));assertEquals(returned,reopened.regionalShipment(f.manifest.sequence()).orElseThrow());
        assertEquals(CitySupplyRecovery.Source.CONFLICT,reopened.citySupplyEvidence(f.manifest),
                "Returned stock is never mistaken for a paid receipt");
    }

    @Test void fullSourceRetainsReturningCargoUntilThereIsActualSpace(){
        var f=fixture();var waiting=origin(f);
        var returned=advance(f,waiting.with(WITH_RETURN_DRIVER,RETURN_TRANSFER,null,null));
        returned=advance(f,returned.with(WITH_RETURN_DRIVER,RETURN_DOCK,null,null));
        returned=advance(f,returned.with(RETURNED,HOME,null,null));
        assertTrue(f.food.importStock(SOURCE,"minecraft:bread",125));var full=f.food.toJson();
        assertFalse(f.food.returnRegionalSupply(returned));assertEquals(full,f.food.toJson());
        assertTrue(f.food.exportStock(SOURCE,"minecraft:bread",5));assertTrue(f.food.returnRegionalSupply(returned));
        assertEquals(128,f.food.business(SOURCE).stock().get("minecraft:bread"));
    }

    @Test void repeatedRecoveryBindsFreshTripsToTheSameOriginalManifestAndActualPriorCustody(){
        var f=fixture();var cargo=carried(f);long total=f.food.totalCommodity("minecraft:bread");
        for(int generation=1;generation<=2;generation++){
            var prior=cargo.carrier();var recovery=new RegionalShipment.Recovery(prior.trip(),prior.cargo(),prior.origin(),prior.destination(),
                    new UUID(0,900+generation),new UUID(0,910+generation),generation,"");
            cargo=advance(f,cargo.with(RECOVERY,HOME,recovery,prior));
            String terminal=generation==1?C:A;
            recovery=recovery.at(terminal);cargo=advance(f,cargo.with(RECOVERY,HOME,recovery,prior));
            var rebound=BusinessFreightManifest.fromRecovery(f.manifest,recovery.previousTrip(),recovery.previousCargo(),
                    recovery.previousOrigin(),recovery.previousDestination(),recovery.vehicle(),recovery.incident(),
                    recovery.generation(),terminal,B);
            var replacement=new RegionalShipment.Carrier(rebound.tripId(),rebound.cargo(),terminal,B);
            assertNotEquals(prior.trip(),replacement.trip());
            assertFalse(f.food.advanceRegionalShipment(cargo,cargo.with(CARRIER,HOME,recovery,replacement)),
                    "Booking a replacement never proves the new native truck has loaded");
            cargo=advance(f,cargo.with(RELOADING,HOME,recovery,replacement));
            assertFalse(cargo.ready());assertNull(f.food.readyCitySupply(f.manifest.shipmentId()));
            cargo=advance(f,cargo.with(CARRIER,HOME,recovery,replacement));
            assertEquals(f.manifest,cargo.manifest());assertEquals(total,f.food.totalCommodity("minecraft:bread"));
            assertNull(f.food.readyCitySupply(f.manifest.shipmentId()));assertEquals(1,f.food.externalSupplies().size());
        }
        assertEquals(HOME,cargo.driverLeg(),"Recovery reuses terminal custody without respawning the original source driver");
    }

    @Test void forgedPayerDigestPhaseOrReceiverCannotBecomeOriginalCargo(){
        var f=fixture();var reference=carrier(f);var original=current(f);
        var forged=new BusinessFreightManifest(f.manifest.sequence(),new UUID(0,999),"f".repeat(64));
        var wrongPayer=new RegionalShipment.Carrier(forged.tripId(),forged.cargo(),A,B);
        assertThrows(IllegalArgumentException.class,()->original.with(LOADING,AT_TERMINAL,null,wrongPayer));
        var wrongDigest=new BusinessFreightManifest(f.manifest.sequence(),BusinessFreightManifest.parse(reference.cargo()).payer(),"f".repeat(64));
        var changed=new RegionalShipment.Carrier(wrongDigest.tripId(),wrongDigest.cargo(),A,B);
        assertThrows(IllegalArgumentException.class,()->original.with(LOADING,AT_TERMINAL,null,changed));
        assertThrows(IllegalArgumentException.class,()->original.with(TO_ORIGIN,HOME,null,null));
        assertThrows(IllegalArgumentException.class,()->original.with(AT_ORIGIN,TO_TERMINAL,null,null));
        assertThrows(IllegalArgumentException.class,()->original.with(LOADING,AT_TERMINAL,null,null));
        assertThrows(IllegalArgumentException.class,()->original.with(RELOADING,HOME,null,reference));
        assertThrows(IllegalArgumentException.class,()->new RegionalShipment(f.manifest,f.route,DRIVER,DRIVER,TO_ORIGIN,TO_TRANSFER,null,null));
    }

    @Test void completedTowAtDestinationRetainsTheExactCancelledCarrierForReceiverHandoff(){
        var f=fixture();var loaded=carried(f);var carrier=loaded.carrier();
        var recovery=new RegionalShipment.Recovery(carrier.trip(),carrier.cargo(),carrier.origin(),carrier.destination(),
                new UUID(0,951),new UUID(0,952),1,B);
        var arrived=loaded.with(AT_DESTINATION,HOME,recovery,carrier);
        var received=arrived.with(WITH_RECEIVER,HOME,recovery,carrier);
        assertTrue(received.with(DELIVERED,HOME,recovery,carrier).ready());
        assertThrows(IllegalArgumentException.class,()->loaded.with(CARRIER,HOME,recovery,carrier),
                "A completed tow does not reopen the cancelled predecessor as an active road journey");
        var elsewhere=recovery.at(C);
        assertThrows(IllegalArgumentException.class,()->loaded.with(AT_DESTINATION,HOME,elsewhere,carrier),
                "Recovery at a different terminal still needs a separately qualified physical journey");
    }

    @Test void currentSourceSaveRejectsMissingRoutesSwappedIdentityAndUnloadedCarrierClaims(){
        var f=fixture();var healthy=f.food.toJson();
        corrupted(healthy,json->json.addProperty("schema",1));
        corrupted(healthy,json->json.remove("regionalRoutes"));
        corrupted(healthy,json->cargo(json).addProperty("receiver",DRIVER.toString()));
        corrupted(healthy,json->cargo(json).getAsJsonObject("route").addProperty("districtFingerprint","f".repeat(64)));
        corrupted(healthy,json->cargo(json).addProperty("driverLeg","HOME"));
        var waiting=origin(f);advance(f,waiting.with(LOADING,AT_TERMINAL,null,carrier(f)));healthy=f.food.toJson();
        corrupted(healthy,json->cargo(json).remove("carrier"));
        corrupted(healthy,json->{cargo(json).addProperty("phase","DELIVERED");cargo(json).addProperty("driverLeg","HOME");});
        corrupted(healthy,json->cargo(json).getAsJsonObject("manifest").addProperty("payment",19));
        var invalid=new BusinessFreightManifest(f.manifest.sequence(),BusinessFreightManifest.from(f.manifest,A,B).payer(),"f".repeat(64));
        corrupted(healthy,json->{var carrier=cargo(json).getAsJsonObject("carrier");carrier.addProperty("cargo",invalid.cargo());carrier.addProperty("trip",invalid.tripId().toString());});
    }

    @Test void legacySourceRoundtripStaysSchemaOneUntilRegionalStateActuallyExists(){
        var legacy=new FoodEconomy();var saved=legacy.toJson();
        assertEquals(1,saved.get("schema").getAsInt());
        for(String field:java.util.List.of("regionalRoutes","regionalTerminals","cityGoodsAcknowledgements","citySupplyReturns"))assertFalse(saved.has(field));
        assertEquals(saved,FoodEconomy.fromJson(saved).toJson());
        var f=fixture();assertEquals(2,f.food.toJson().get("schema").getAsInt());
        assertEquals(f.food.toJson(),FoodEconomy.fromJson(f.food.toJson()).toJson());
    }
}
