package com.huntersandgates.food;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.FoodFiniteGoodsSource;
import com.huntersandgates.food.economy.RegionalShipment;
import com.huntersandgates.food.economy.RegionalSupplyRoute;
import com.huntersandgates.transport.service.FoodFreightBooking;
import com.huntersandgates.transport.service.RegionalVehicleCheckpoint;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.food.economy.RegionalShipment.CargoPhase.*;
import static com.huntersandgates.food.economy.RegionalShipment.DriverLeg.*;
import static org.junit.jupiter.api.Assertions.*;

/** Independently decoded original-owner authorization controls. Declared
 * body NBT is never a native collision, publication, primary-file write,
 * driven journey, tow, or physical handoff in these domain tests. */
final class NativeRegionalRecoveryCheckpointTest {
    private static final String SOURCE="checkpoint:warehouse",STORE="f/0/0/shop/0",INFRA="a".repeat(64);
    private static final String ORIGIN="native-parking/"+"b".repeat(64),DESTINATION="native-parking/"+"c".repeat(64);
    private static final UUID DRIVER=new UUID(0,710),RECEIVER=new UUID(0,711),VEHICLE=new UUID(0,712),
            ENTITY=new UUID(0,713),INCIDENT=new UUID(0,714),OTHER=new UUID(0,799);
    private static final long GENERATION=3;
    private enum Cut { CARRIER, DESTINATION, RECOVERY_MATERIALIZED, RECOVERY_CANCELLED }
    private static FoodEconomy.Position point(int x){return new FoodEconomy.Position("minecraft:overworld",x,70,0);}

    private static final class Fixture {
        FoodEconomy food=new FoodEconomy(),savedFood;
        CityLifeState city=new CityLifeState(),savedCity;
        TransportState transport=new TransportState(),savedTransport;
        FoodEconomy.CitySupplyManifest manifest;
        RegionalShipment.Carrier carrier;

        Fixture(Cut cut,String item){
            food.addBusiness(SOURCE,FoodEconomy.BusinessKind.WAREHOUSE,"Original declared source",point(0),1000,128,0);
            if(item.equals("minecraft:paper"))food.registerFood(new FoodCatalog.Food(item,"Original paper",0,2,false,false));
            food.addCitizen(DRIVER,"Original driver",FoodEconomy.CitizenKind.CIVILIAN,point(0),30);
            food.assignWorker(DRIVER,SOURCE,FoodEconomy.WorkerRole.DRIVER,0,0);
            assertTrue(food.importStock(SOURCE,item,8));food.tick(0,128,FoodEconomy.UNLOADED);
            assertTrue(city.bind(INFRA));assertTrue(city.registerFacility(STORE,"SHOP",0,0,"Original market"));
            if(FoodEconomy.cityFood(item))assertTrue(city.bindFiniteFoodSupplier(STORE,SOURCE));
            manifest=food.requestCitySupply(SOURCE,STORE,point(300),item,8,100);assertNotNull(manifest);
            var route=new RegionalSupplyRoute(INFRA,"checkpoint_district","d".repeat(64),SOURCE,STORE,
                    FoodEconomy.cityFood(item)?"food":item,ORIGIN,DESTINATION,point(0),point(0),point(0),point(300),point(300),25);
            assertTrue(food.enrollRegionalRoute(route));assertTrue(food.attachRegionalShipment(manifest,route,RECEIVER));
            observe(TO_ORIGIN,TO_TERMINAL,null,null);observe(AT_ORIGIN,AT_TERMINAL,null,null);
            var road=new TransportState.Route("native-service/freight/checkpoint",ORIGIN,DESTINATION,
                    TransportState.Mode.FREIGHT_ROAD,0,300,25,30,1,TransportState.ServiceStatus.READY,"declared-original-road",List.of("cell/0/0"));
            transport.register(road);
            var booking=FoodFreightBooking.book(food,copy(food),city,copy(city),transport,manifest,ORIGIN,DESTINATION,List.of(road),10,25);
            assertEquals(FoodFreightBooking.Decision.CREATED,booking.decision());
            var trip=booking.trip();carrier=new RegionalShipment.Carrier(trip.id(),trip.cargo(),trip.origin(),trip.destination());
            observe(LOADING,AT_TERMINAL,null,carrier);
            transport.registerVehicle(new TransportState.Vehicle(VEHICLE,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),
                    "huntersgates:freight_truck",ORIGIN,TransportState.VehicleStatus.STORED,ENTITY,null,null,-1,0,true,Set.of(),42,90,""));
            assertTrue(transport.materialize(trip.id(),VEHICLE,10));
            observe(CARRIER,RETURN_TRANSFER,null,carrier);observe(CARRIER,RETURN_DOCK,null,carrier);observe(CARRIER,HOME,null,carrier);
            var body=body(trip.id());
            transport.captureVehicle(VEHICLE,body.toString(),42,90,TransportState.VehicleStatus.TRAVELLING);
            assertNotNull(city.reportIncident(INCIDENT,CityLifeState.IncidentKind.ROAD_ACCIDENT,0,0,"native-vehicle:"+VEHICLE,
                    new CityLifeState.Position(150,70,0),11));
            if(cut==Cut.DESTINATION)observe(AT_DESTINATION,HOME,null,carrier);
            if(cut==Cut.RECOVERY_MATERIALIZED||cut==Cut.RECOVERY_CANCELLED)
                observe(RECOVERY,HOME,new RegionalShipment.Recovery(carrier.trip(),carrier.cargo(),ORIGIN,DESTINATION,VEHICLE,INCIDENT,GENERATION,""),carrier);
            if(cut==Cut.RECOVERY_CANCELLED){
                body.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.TRIP);
                assertTrue(transport.interruptPhysicalPublicFreight(VEHICLE,11,body.toString()));
            }
            save();
        }
        RegionalShipment shipment(){return food.regionalShipment(manifest.sequence()).orElseThrow();}
        void observe(RegionalShipment.CargoPhase phase,RegionalShipment.DriverLeg leg,RegionalShipment.Recovery recovery,RegionalShipment.Carrier carrier){
            var before=shipment();assertTrue(food.advanceRegionalShipment(before,before.with(phase,leg,recovery,carrier)));
        }
        void save(){savedFood=copy(food);savedCity=copy(city);savedTransport=copy(transport);}
        Optional<CompoundTag> authorize(){return RegionalRecoveryCheckpoint.recoveryBodyCheckpoint(food,city,transport,
                savedFood,savedCity,savedTransport,VEHICLE,ENTITY,GENERATION);}
        List<String> state(){return List.of(food.toJson().toString(),CityLifeCodec.encode(city),TransportCodec.encode(transport).toString(),
                savedFood.toJson().toString(),CityLifeCodec.encode(savedCity),TransportCodec.encode(savedTransport).toString(),
                Long.toString(transport.changes()),Long.toString(savedTransport.changes()),
                Long.toString(city.changes()),Long.toString(savedCity.changes()));}
        void reject(){var before=state();assertTrue(authorize().isEmpty());assertEquals(before,state(),"Authorization must never repair an owner while reading it");}
        void changeBody(Consumer<CompoundTag> change)throws Exception{
            var vehicle=transport.vehicle(VEHICLE);var body=TagParser.parseTag(vehicle.nativeData());change.accept(body);
            transport.captureVehicle(VEHICLE,body.toString(),vehicle.odometer(),vehicle.condition(),vehicle.status());
        }
    }
    private static Fixture fixture(Cut cut){return new Fixture(cut,"minecraft:bread");}
    private static FoodEconomy copy(FoodEconomy owner){return FoodEconomy.fromJson(owner.toJson());}
    private static CityLifeState copy(CityLifeState owner){return CityLifeCodec.decode(CityLifeCodec.encode(owner));}
    private static TransportState copy(TransportState owner){return TransportCodec.decode(TransportCodec.encode(owner));}

    @Test void originalFoodPrimaryUsesRawSnapshotWhenDecodedJsonKeyOrderChanges(){
        var owner=new FoodSavedData();var expected=owner.save(new CompoundTag(),null);
        var economy=owner.economy().toJson();var keys=new ArrayList<>(economy.keySet());Collections.reverse(keys);
        var reordered=new JsonObject();for(String key:keys)reordered.add(key,economy.get(key));
        expected.putByteArray("economy",reordered.toString().getBytes(StandardCharsets.UTF_8));
        var before=expected.copy();var decoded=FoodSavedData.load(expected.copy(),null);
        assertTrue(decoded.healthy());assertEquals(reordered,decoded.economy().toJson());
        assertNotEquals(expected,decoded.save(new CompoundTag(),null),"The control must exercise a harmless JSON key-order change");
        assertTrue(RegionalSupplyCheckpoint.matchesFoodPrimarySnapshot(expected,expected.copy(),expected.copy(),null));
        assertEquals(before,expected,"Checkpoint observation must not canonicalize or mutate the original bytes");
    }

    @Test void originalFoodPrimaryRejectsMissingChangedOrQuarantinedSnapshots(){
        var owner=new FoodSavedData();owner.economy=fixture(Cut.CARRIER).food;
        var expected=owner.save(new CompoundTag(),null);
        assertTrue(RegionalSupplyCheckpoint.matchesFoodPrimarySnapshot(expected,expected.copy(),expected.copy(),null));
        assertFalse(RegionalSupplyCheckpoint.matchesFoodPrimarySnapshot(expected,null,expected.copy(),null));
        for(int defect=0;defect<4;defect++){
            var changed=expected.copy();
            if(defect==0)changed.putBoolean("enabled",!changed.getBoolean("enabled"));
            else if(defect==1)changed.putString("schema","1");
            else if(defect==2)changed.remove("materialized");
            else{
                var economy=JsonParser.parseString(new String(changed.getByteArray("economy"),StandardCharsets.UTF_8)).getAsJsonObject();
                economy.getAsJsonObject("businesses").getAsJsonObject(SOURCE).getAsJsonObject("stock").addProperty("minecraft:bread",999);
                changed.putByteArray("economy",economy.toString().getBytes(StandardCharsets.UTF_8));
            }
            assertFalse(RegionalSupplyCheckpoint.matchesFoodPrimarySnapshot(expected,changed,expected.copy(),null),"stored defect "+defect);
            assertFalse(RegionalSupplyCheckpoint.matchesFoodPrimarySnapshot(expected,expected.copy(),changed,null),"live defect "+defect);
        }
        var malformed=expected.copy();malformed.putInt("schema",99);
        assertFalse(RegionalSupplyCheckpoint.matchesFoodPrimarySnapshot(malformed,malformed.copy(),malformed.copy(),null),
                "Matching bytes cannot authorize a quarantined Food owner");
    }

    @Test void eachOriginalAccidentSaveBoundaryAuthorizesOnlyAnIsolatedCopy()throws Exception{
        for(var cut:Cut.values())for(var item:List.of("minecraft:bread","minecraft:paper")){
            var f=new Fixture(cut,item);var before=f.state();var expected=TagParser.parseTag(f.transport.vehicle(VEHICLE).nativeData());
            var first=f.authorize().orElseThrow(()->new AssertionError("Missing original checkpoint at "+cut+" for "+item));
            assertEquals(expected,first);assertEquals(before,f.state());
            first.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.VEHICLE);first.put("Pos",doubles(1,1,1));
            assertEquals(expected,f.authorize().orElseThrow());assertEquals(before,f.state(),"Returned NBT must not alias either original owner");
        }
    }

    @Test void liveOnlySourceHandoffOrDifferentReceiverCannotAuthorizeAColdSnapshot(){
        var f=fixture(Cut.CARRIER);var original=f.shipment();
        f.observe(RECOVERY,HOME,new RegionalShipment.Recovery(f.carrier.trip(),f.carrier.cargo(),ORIGIN,DESTINATION,VEHICLE,INCIDENT,GENERATION,""),f.carrier);
        f.reject();
        var json=f.savedFood.toJson();json.getAsJsonObject("shipments").getAsJsonObject(f.manifest.shipmentId())
                .getAsJsonObject("regional").addProperty("receiver",OTHER.toString());
        f.food=copy(f.savedFood);f.savedFood=FoodEconomy.fromJson(json);assertEquals(original,f.shipment());f.reject();
    }

    @Test void absentOrDifferentOriginalPrimaryOwnersCannotAuthorize(){
        var foodMissing=fixture(Cut.CARRIER);foodMissing.savedFood=new FoodEconomy();foodMissing.reject();
        var cityMissing=fixture(Cut.CARRIER);cityMissing.savedCity=new CityLifeState();cityMissing.reject();
        var transportMissing=fixture(Cut.CARRIER);transportMissing.savedTransport=new TransportState();transportMissing.reject();
        var bodyChanged=fixture(Cut.RECOVERY_CANCELLED);var v=bodyChanged.transport.vehicle(VEHICLE);
        bodyChanged.transport.captureVehicle(VEHICLE,v.nativeData(),v.odometer()+1,v.condition(),v.status());bodyChanged.reject();
        var wrongRoot=fixture(Cut.CARRIER);
        wrongRoot.savedCity=editCity(wrongRoot.savedCity,json->json.addProperty("infrastructure","f".repeat(64)));wrongRoot.reject();
    }

    @Test void materializedSnapshotsRequireTheirExactNativeTripAndCancelledSnapshotsRequireDetachment()throws Exception{
        for(var cut:List.of(Cut.CARRIER,Cut.DESTINATION,Cut.RECOVERY_MATERIALIZED)){
            var f=fixture(cut);f.changeBody(body->body.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.TRIP));f.save();f.reject();
        }
        var f=fixture(Cut.RECOVERY_CANCELLED);
        f.changeBody(body->body.getCompound("NeoForgeData").putUUID(RegionalVehicleCheckpoint.TRIP,f.carrier.trip()));f.save();f.reject();
    }

    @Test void onlyTheOriginalPublicUnrentedVehicleAndNativeEntityCanReplay(){
        for(var status:List.of(TransportState.VehicleStatus.STORED,TransportState.VehicleStatus.RECOVERING,TransportState.VehicleStatus.WRECKED)){
            var f=fixture(Cut.RECOVERY_CANCELLED);var v=f.transport.vehicle(VEHICLE);
            f.transport.captureVehicle(VEHICLE,v.nativeData(),v.odometer(),v.condition(),status);f.save();f.reject();
        }
        var privateOwner=fixture(Cut.CARRIER);replaceVehicle(privateOwner,new TransportState.Actor(TransportState.ActorKind.PLAYER,OTHER),ENTITY,null,-1,ORIGIN);privateOwner.save();privateOwner.reject();
        var rented=fixture(Cut.CARRIER);replaceVehicle(rented,rented.transport.vehicle(VEHICLE).owner(),ENTITY,OTHER,100,ORIGIN);rented.save();rented.reject();
        var otherEntity=fixture(Cut.CARRIER);var altered=TransportCodec.encode(otherEntity.transport);
        altered.getList("vehicles",Tag.TAG_COMPOUND).getCompound(0).putUUID("entity",OTHER);
        otherEntity.transport=TransportCodec.decode(altered);otherEntity.save();otherEntity.reject();
        var otherGarage=fixture(Cut.CARRIER);replaceVehicle(otherGarage,otherGarage.transport.vehicle(VEHICLE).owner(),ENTITY,null,-1,DESTINATION);otherGarage.save();otherGarage.reject();
    }

    @Test void incompleteForeignOrMalformedNativeSnapshotsCannotBorrowValidOwnerRecords()throws Exception{
        List<Consumer<CompoundTag>> changes=List.of(body->body.remove("Pos"),body->body.putUUID("UUID",OTHER),
                body->body.getCompound("NeoForgeData").putUUID(RegionalVehicleCheckpoint.VEHICLE,OTHER),
                body->body.getCompound("NeoForgeData").putLong(RegionalVehicleCheckpoint.GENERATION,GENERATION+1),
                body->body.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.ACCIDENT),
                body->body.getCompound("NeoForgeData").getCompound(RegionalVehicleCheckpoint.KEY).putInt("schema",2),
                body->body.getCompound("NeoForgeData").getCompound(RegionalVehicleCheckpoint.KEY).putUUID("trip",OTHER));
        for(var change:changes){var f=fixture(Cut.RECOVERY_CANCELLED);f.changeBody(change);f.save();f.reject();}
        var malformed=fixture(Cut.RECOVERY_CANCELLED);var v=malformed.transport.vehicle(VEHICLE);
        malformed.transport.captureVehicle(VEHICLE,"not native NBT",v.odometer(),v.condition(),v.status());malformed.save();malformed.reject();
    }

    @Test void changedMissingClosedOrResolvedOriginalIncidentsNeverAuthorize(){
        List<Consumer<JsonObject>> changes=List.of(row->row.addProperty("kind","FIRE"),row->row.addProperty("source","native-vehicle:"+OTHER),
                row->row.addProperty("country",1),row->row.addProperty("city",1),row->row.getAsJsonObject("position").addProperty("x",151),
                row->row.addProperty("status","CLOSED"),row->row.addProperty("nativeResolved",true));
        for(var change:changes){
            var f=fixture(Cut.CARRIER);f.savedCity=editCity(f.savedCity,json->change.accept(json.getAsJsonArray("incidents").get(0).getAsJsonObject()));f.reject();
        }
        var missing=fixture(Cut.CARRIER);missing.savedCity=editCity(missing.savedCity,json->json.getAsJsonArray("incidents").remove(0));missing.reject();
        var resolvedBoth=fixture(Cut.RECOVERY_CANCELLED);resolvedBoth.city.resolveNativeIncident(INCIDENT);resolvedBoth.save();resolvedBoth.reject();
    }

    @Test void originalReceiverReceiptsBlockReplayInEitherOwner(){
        for(var item:List.of("minecraft:bread","minecraft:paper"))for(boolean primary:List.of(false,true)){
            var f=new Fixture(Cut.RECOVERY_CANCELLED,item);var receiver=primary?f.savedCity:f.city;
            if(FoodEconomy.cityFood(item))assertEquals(CityLifeState.FoodIntakeResult.ACCEPTED,
                    receiver.settleFoodIntake(CitySupplyCoordinator.receipt(f.manifest),CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
            else assertEquals(CityLifeState.FiniteGoodsIntakeResult.ACCEPTED,receiver.settleFiniteGoodsIntake(FoodFiniteGoodsSource.receipt(f.manifest),
                    new CityLifeState.FiniteGoodsAdmission(INFRA,STORE,CityLifeState.Good.PRESS_PAPER,FoodFiniteGoodsSource.supplier(SOURCE))));
            f.reject();
        }
    }

    @Test void cancelledTicketCannotStandInForAnUnsavedSourceRecoveryAndPartialTicketChangesFailClosed()throws Exception{
        var f=fixture(Cut.CARRIER);var body=TagParser.parseTag(f.transport.vehicle(VEHICLE).nativeData());
        body.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.TRIP);
        assertTrue(f.transport.interruptPhysicalPublicFreight(VEHICLE,11,body.toString()));f.save();f.reject();
        var pending=fixture(Cut.RECOVERY_MATERIALIZED);body=TagParser.parseTag(pending.transport.vehicle(VEHICLE).nativeData());
        body.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.TRIP);
        assertTrue(pending.transport.interruptPhysicalPublicFreight(VEHICLE,11,body.toString()));pending.reject();
    }

    @Test void completedTowOrWrongRecoveryIdentityCannotReplayThePreTowBody(){
        var completed=fixture(Cut.RECOVERY_CANCELLED);var s=completed.shipment();
        completed.observe(RECOVERY,HOME,s.recovery().at(DESTINATION),s.carrier());completed.save();completed.reject();
        for(String key:List.of("incident","vehicle","generation")){
            var f=fixture(Cut.RECOVERY_CANCELLED);var json=f.food.toJson();
            var recovery=json.getAsJsonObject("shipments").getAsJsonObject(f.manifest.shipmentId()).getAsJsonObject("regional").getAsJsonObject("recovery");
            if(key.equals("generation"))recovery.addProperty(key,GENERATION+1);else recovery.addProperty(key,OTHER.toString());
            f.food=FoodEconomy.fromJson(json);f.save();f.reject();
        }
    }

    @Test void wrongRequestedIdentityAndMissingOwnersDoNotModifyAnyLedger(){
        var f=fixture(Cut.CARRIER);var before=f.state();
        assertTrue(RegionalRecoveryCheckpoint.recoveryBodyCheckpoint(f.food,f.city,f.transport,f.savedFood,f.savedCity,f.savedTransport,OTHER,ENTITY,GENERATION).isEmpty());
        assertTrue(RegionalRecoveryCheckpoint.recoveryBodyCheckpoint(f.food,f.city,f.transport,f.savedFood,f.savedCity,f.savedTransport,VEHICLE,OTHER,GENERATION).isEmpty());
        assertTrue(RegionalRecoveryCheckpoint.recoveryBodyCheckpoint(f.food,f.city,f.transport,f.savedFood,f.savedCity,f.savedTransport,VEHICLE,ENTITY,GENERATION+1).isEmpty());
        assertTrue(RegionalRecoveryCheckpoint.recoveryBodyCheckpoint(null,f.city,f.transport,f.savedFood,f.savedCity,f.savedTransport,VEHICLE,ENTITY,GENERATION).isEmpty());
        assertTrue(RegionalRecoveryCheckpoint.recoveryBodyCheckpoint(f.food,f.city,f.transport,f.savedFood,null,f.savedTransport,VEHICLE,ENTITY,GENERATION).isEmpty());
        assertEquals(before,f.state());
    }

    @Test void anOrphanNativeMarkerRequiresBothUnchangedPreIncidentOwners()throws Exception{
        for(var cut:List.of(Cut.CARRIER,Cut.DESTINATION)){
            var f=orphan(cut);var marker=marker(f,INCIDENT);var before=f.state();
            assertTrue(mayClear(f,marker));assertEquals(before,f.state(),"Orphan authorization cannot itself clear or write any owner");
            assertTrue(f.authorize().isEmpty(),"A clean pre-incident snapshot cannot authorize replay of an accident that was never saved");
            f.city.reportIncident(INCIDENT,CityLifeState.IncidentKind.ROAD_ACCIDENT,0,0,"native-vehicle:"+VEHICLE,new CityLifeState.Position(150,70,0),11);
            before=f.state();assertFalse(mayClear(f,marker));assertEquals(before,f.state(),"Even a live-only original incident prevents forgetting that marker");
        }
        var primary=orphan(Cut.CARRIER);primary.savedCity.reportIncident(INCIDENT,CityLifeState.IncidentKind.ROAD_ACCIDENT,0,0,
                "native-vehicle:"+VEHICLE,new CityLifeState.Position(150,70,0),11);
        var before=primary.state();assertFalse(mayClear(primary,marker(primary,INCIDENT)));assertEquals(before,primary.state());
    }

    @Test void orphanCleanupCannotEraseSavedNativeAccidentsOrMalformedGenerationAuthority()throws Exception{
        List<Consumer<CompoundTag>> changes=List.of(
                body->body.getCompound("NeoForgeData").putUUID(RegionalVehicleCheckpoint.ACCIDENT,INCIDENT),
                body->body.getCompound("NeoForgeData").putString(RegionalVehicleCheckpoint.ACCIDENT,"unknown"),
                body->body.getCompound("NeoForgeData").putInt(RegionalVehicleCheckpoint.GENERATION,(int)GENERATION),
                body->body.getCompound("NeoForgeData").putString(RegionalVehicleCheckpoint.KEY,"unknown"),
                body->body.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.TRIP));
        for(var change:changes){
            var f=orphan(Cut.CARRIER);f.changeBody(change);f.save();var before=f.state();
            assertFalse(mayClear(f,marker(f,INCIDENT)));assertEquals(before,f.state());
        }
    }

    @Test void orphanCleanupCannotBypassCustodyTicketVehicleOrReceiptConflicts()throws Exception{
        var sourceRecovery=orphan(Cut.RECOVERY_MATERIALIZED);assertFalse(mayClear(sourceRecovery,marker(sourceRecovery,INCIDENT)));
        var f=orphan(Cut.CARRIER);var before=f.state();
        assertFalse(mayClear(f,new RegionalVehicleCheckpoint.Marker(OTHER,INCIDENT,GENERATION,f.carrier.trip())));
        assertFalse(mayClear(f,new RegionalVehicleCheckpoint.Marker(VEHICLE,INCIDENT,GENERATION+1,f.carrier.trip())));
        assertFalse(mayClear(f,new RegionalVehicleCheckpoint.Marker(VEHICLE,INCIDENT,GENERATION,OTHER)));
        assertEquals(before,f.state());
        var changedPrimary=orphan(Cut.CARRIER);var v=changedPrimary.transport.vehicle(VEHICLE);
        changedPrimary.transport.captureVehicle(VEHICLE,v.nativeData(),v.odometer()+1,v.condition(),v.status());
        before=changedPrimary.state();assertFalse(mayClear(changedPrimary,marker(changedPrimary,INCIDENT)));assertEquals(before,changedPrimary.state());
        var paid=orphan(Cut.CARRIER);
        assertEquals(CityLifeState.FoodIntakeResult.ACCEPTED,paid.savedCity.settleFoodIntake(CitySupplyCoordinator.receipt(paid.manifest),CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        before=paid.state();assertFalse(mayClear(paid,marker(paid,INCIDENT)));assertEquals(before,paid.state());
    }

    @Test void aReplacementCarrierCanClearOnlyItsNewUnrecordedMarkerWhileRetainingTheCompletedPredecessor()throws Exception{
        var f=fixture(Cut.RECOVERY_CANCELLED);var previous=f.transport.trip(f.carrier.trip());var recovered=f.shipment().recovery().at(ORIGIN);
        f.observe(RECOVERY,HOME,recovered,f.carrier);f.city.resolveNativeIncident(INCIDENT);f.save();
        var result=FoodFreightBooking.rebookRecovered(f.food,f.savedFood,f.city,f.savedCity,f.transport,f.savedTransport,f.manifest,
                previous,VEHICLE,INCIDENT,GENERATION,ORIGIN,DESTINATION,List.of(f.transport.route("native-service/freight/checkpoint")),12,25);
        assertEquals(FoodFreightBooking.Decision.CREATED,result.decision());var replacement=result.trip();
        f.carrier=new RegionalShipment.Carrier(replacement.id(),replacement.cargo(),replacement.origin(),replacement.destination());
        f.observe(RELOADING,HOME,recovered,f.carrier);assertTrue(f.transport.materialize(replacement.id(),VEHICLE,12));
        f.observe(CARRIER,HOME,recovered,f.carrier);
        var clean=body(replacement.id());clean.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.KEY);
        clean.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.ACCIDENT);
        f.transport.captureVehicle(VEHICLE,clean.toString(),42,90,TransportState.VehicleStatus.TRAVELLING);f.save();
        var before=f.state();assertTrue(mayClear(f,marker(f,OTHER)));assertEquals(before,f.state());
        assertEquals(recovered,f.shipment().recovery(),"A new orphan marker cannot erase the original prior recovery custody");
        f.city=editCity(f.city,json->json.getAsJsonArray("incidents").remove(0));f.save();before=f.state();
        assertFalse(mayClear(f,marker(f,INCIDENT)),"The retained prior recovery identity remains protected even without its City row");assertEquals(before,f.state());
    }

    private static Fixture orphan(Cut cut)throws Exception{
        var f=fixture(cut);f.city=editCity(f.city,json->json.getAsJsonArray("incidents").remove(0));
        f.changeBody(body->{body.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.KEY);
            body.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.ACCIDENT);});f.save();return f;
    }
    private static RegionalVehicleCheckpoint.Marker marker(Fixture f,UUID incident){
        return new RegionalVehicleCheckpoint.Marker(VEHICLE,incident,GENERATION,f.carrier.trip());
    }
    private static boolean mayClear(Fixture f,RegionalVehicleCheckpoint.Marker marker){
        return RegionalRecoveryCheckpoint.mayClearUnrecordedRecoveryCheckpoint(f.food,f.city,f.transport,
                f.savedFood,f.savedCity,f.savedTransport,VEHICLE,marker);
    }

    private static void replaceVehicle(Fixture f,TransportState.Actor owner,UUID entity,UUID renter,long until,String garage){
        var v=f.transport.vehicle(VEHICLE);f.transport.registerVehicle(new TransportState.Vehicle(v.id(),owner,v.model(),garage,v.status(),entity,
                v.trip(),renter,until,v.purchasePrice(),v.locked(),v.keys(),v.odometer(),v.condition(),v.nativeData()));
    }
    private static CityLifeState editCity(CityLifeState city,Consumer<JsonObject> change){
        var json=JsonParser.parseString(CityLifeCodec.encode(city)).getAsJsonObject();change.accept(json);return CityLifeCodec.decode(json.toString());
    }
    private static CompoundTag body(UUID trip){
        var body=new CompoundTag();body.putUUID("UUID",ENTITY);body.put("Pos",doubles(150.5,70,.5));body.put("Motion",doubles(0,0,0));
        var rotation=new ListTag();rotation.add(FloatTag.valueOf(90));rotation.add(FloatTag.valueOf(0));body.put("Rotation",rotation);
        body.putFloat("horizontalSpeed",0);body.putString("frame","automobility:van");body.putString("wheels","automobility:standard");body.putString("engine","automobility:standard");
        var rear=new CompoundTag();rear.putString("type","automobility:none");body.put("rearAttachment",rear);
        var front=new CompoundTag();front.putString("type","huntersgates:city_driver");front.putInt("city_driver_schema",1);body.put("frontAttachment",front);
        var data=new CompoundTag();data.putUUID(RegionalVehicleCheckpoint.VEHICLE,VEHICLE);data.putLong(RegionalVehicleCheckpoint.GENERATION,GENERATION);
        data.putUUID(RegionalVehicleCheckpoint.TRIP,trip);data.putUUID(RegionalVehicleCheckpoint.ACCIDENT,INCIDENT);
        data.put(RegionalVehicleCheckpoint.KEY,RegionalVehicleCheckpoint.encode(new RegionalVehicleCheckpoint.Marker(VEHICLE,INCIDENT,GENERATION,trip)));
        body.put("NeoForgeData",data);return body;
    }
    private static ListTag doubles(double... numbers){var list=new ListTag();for(double number:numbers)list.add(DoubleTag.valueOf(number));return list;}
}
