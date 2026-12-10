package com.huntersandgates.citylife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Ledger/callback persistence controls. The completed building and carried
 * item are declared component fixtures, not evidence of native construction. */
final class CityPropertyRepairFundingTest {
    private static final String SOURCE="f/0/0/workshop/0",TARGET="f/0/0/shop/0";
    private record Fixture(CityLifeState state,RepairJob job,Civilian owner,Civilian worker,Business company){}
    private static Fixture fixture(){
        var state=new CityLifeState();state.bind("a".repeat(64));
        for(String kind:List.of("APARTMENT","WORKSHOP","SHOP"))assertTrue(state.registerFacility("f/0/0/"+kind.toLowerCase()+"/0",kind,0,0,"Original "+kind));
        var people=state.civilians().stream().toList();var owner=people.getFirst();var worker=people.get(1);
        assertTrue(state.employ(worker.id,SOURCE));worker.routine=Routine.WORKING;worker.location=SOURCE;
        var property=state.property(TARGET);property.owner=new Owner(OwnerKind.CIVILIAN,owner.id);property.version=1;property.locked=false;property.listed=false;
        var project=new DevelopmentProject(TARGET,SOURCE,SOURCE,128,1,393);project.cursor=project.steps;project.escrow=0;project.commissioned=true;
        assertTrue(state.addDevelopment(project));
        var job=new RepairJob(UUID.randomUUID(),TARGET,List.of(new RepairBlock(new Position(12,72,8),"minecraft:smooth_stone",Map.of())),2);
        job.funding=new RepairFunding(property.owner,property.version);job.repairWorker=worker.id;
        job.repairCargo=new RepairCargo(SOURCE,worker.id,"minecraft:smooth_stone",0);state.repairs.put(job.id,job);
        assertDoesNotThrow(()->reload(state),"Every negative control must begin with a valid original registered business and repair receipt");
        return new Fixture(state,job,owner,worker,state.business(SOURCE));
    }
    private static CityLifeState reload(CityLifeState state){return CityLifeCodec.decode(CityLifeCodec.encode(state));}
    private static JsonObject repair(JsonObject root){return root.getAsJsonArray("repairs").get(0).getAsJsonObject();}

    @Test void actualOwnerInvoiceIsHeldAcrossCallbackSaveAndPaidToOriginalSupplierOnlyOnce(){
        var f=fixture();long total=f.state.totalGold(),owner=f.owner.gold,treasury=f.state.publicBalance(0),seller=f.company.cash;
        assertEquals(7,CityPropertyRepairFunding.invoice("minecraft:smooth_stone"));
        assertTrue(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));
        assertEquals(owner-7,f.owner.gold);assertEquals(treasury,f.state.publicBalance(0));assertEquals(seller,f.company.cash);
        assertNull(f.job.repairCargo);assertNotNull(f.job.repairPayment);assertEquals(7,f.job.repairEscrow);assertEquals(total,f.state.totalGold());
        var loaded=reload(f.state);var job=loaded.repairs.get(f.job.id);
        assertEquals(total,loaded.totalGold());assertEquals(f.job.repairPayment,job.repairPayment);
        assertTrue(CityPropertyRepairFunding.settle(loaded,job,true));
        assertEquals(seller+7,loaded.business(SOURCE).cash);assertEquals(6,loaded.business(SOURCE).totalSales);
        assertEquals(owner-7,loaded.civilian(f.owner.id).gold);assertEquals(treasury,loaded.publicBalance(0));
        assertEquals(0,job.repairEscrow);assertNull(job.repairPayment);assertNull(job.repairCargo);
        assertFalse(CityPropertyRepairFunding.settle(loaded,job,true));assertEquals(total,loaded.totalGold());
    }
    @Test void deedChangeRefundsOriginalPayerAndRestoresTheSameActualCargo(){
        var f=fixture();long total=f.state.totalGold(),owner=f.owner.gold,other=f.worker.gold;
        var cargo=f.job.repairCargo;assertTrue(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));
        var property=f.state.property(TARGET);property.owner=new Owner(OwnerKind.CIVILIAN,f.worker.id);property.version++;
        assertFalse(CityPropertyRepairFunding.authorized(f.state,f.job));
        assertTrue(CityPropertyRepairFunding.rollback(f.state,f.job));
        assertSame(cargo,f.job.repairCargo);assertNull(f.job.repairPayment);assertEquals(0,f.job.repairEscrow);
        assertEquals(owner,f.owner.gold);assertEquals(other,f.worker.gold);assertEquals(total,f.state.totalGold());
        assertFalse(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));assertEquals(total,reload(f.state).totalGold());
    }
    @Test void interruptedWriteConsumesOneRealMaterialWithoutInventingLaborOrRefundingAnItem(){
        var f=fixture();long total=f.state.totalGold(),owner=f.owner.gold,seller=f.company.cash;
        assertTrue(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));var state=reload(f.state);var job=state.repairs.get(f.job.id);
        assertTrue(CityPropertyRepairFunding.settle(state,job,false));
        assertEquals(owner-6,state.civilian(f.owner.id).gold);assertEquals(seller+6,state.business(SOURCE).cash);
        assertEquals(6,state.business(SOURCE).totalSales);assertEquals(0,job.restored);assertEquals(0,job.cursor);
        assertNull(job.repairCargo);assertNull(job.repairPayment);assertEquals(0,job.repairEscrow);
        assertFalse(CityPropertyRepairFunding.settle(state,job,false));assertEquals(total,state.totalGold());
    }
    @Test void playerOwnershipDeathRentalAndMissingFundsNeverDebitAConvenientTreasury(){
        var f=fixture();long total=f.state.totalGold(),treasury=f.state.publicBalance(0);
        var property=f.state.property(TARGET);property.owner=Owner.player(UUID.randomUUID());property.version++;
        f.job.funding=new RepairFunding(property.owner,property.version);
        assertFalse(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));assertNotNull(f.job.repairCargo);
        property.owner=new Owner(OwnerKind.CIVILIAN,f.owner.id);property.version++;f.job.funding=new RepairFunding(property.owner,property.version);
        f.owner.health=0;assertFalse(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));f.owner.health=20;
        property.renter=f.worker.id;assertFalse(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));property.renter=null;
        long moved=f.owner.gold;f.owner.gold=0;f.state.publicFunds.put(0,treasury+moved);
        assertFalse(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));assertEquals(treasury+moved,f.state.publicBalance(0));
        assertEquals(total,f.state.totalGold());assertEquals(0,CityPropertyRepairFunding.invoice("roads:asphalt"));
    }
    @Test void callbackOverflowRetainsReservedMoneyAndActualRollbackCargoUntilOriginalRefundFits(){
        var f=fixture();assertTrue(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));
        assertTrue(f.state.creditCivilian(f.owner.id,CityLifeState.MAX_MONEY-f.owner.gold));long total=f.state.totalGold();
        assertFalse(CityPropertyRepairFunding.rollback(f.state,f.job));
        assertEquals(7,f.job.repairEscrow);assertNotNull(f.job.repairCargo);assertNull(f.job.repairPayment);assertEquals(total,f.state.totalGold());
        var state=reload(f.state);var job=state.repairs.get(f.job.id);assertEquals(total,state.totalGold());
        assertTrue(state.spendCivilian(f.owner.id,7));assertTrue(CityPropertyRepairFunding.refundHeld(state,job));
        assertEquals(CityLifeState.MAX_MONEY,state.civilian(f.owner.id).gold);assertEquals(0,job.repairEscrow);
        assertNotNull(job.repairCargo);assertEquals(total-7,state.totalGold());
    }
    @Test void malformedInvoiceDuplicateCustodyAndWrongSupplierAreRejectedByTheOriginalCodec(){
        var f=fixture();assertTrue(CityPropertyRepairFunding.reserve(f.state,f.job,f.company));
        assertDoesNotThrow(()->reload(f.state));
        var root=JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();
        repair(root).addProperty("repairEscrow",8);assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()));
        var duplicated=JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();
        repair(duplicated).add("repairCargo",repair(duplicated).get("repairPayment").deepCopy());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(duplicated.toString()));
        var foreign=JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();
        repair(foreign).getAsJsonObject("repairPayment").addProperty("supplier",TARGET);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(foreign.toString()));
        var both=JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();var road=new JsonObject();
        road.addProperty("fingerprint","d".repeat(64));road.addProperty("palette","legacy_concrete_half_steps_v2");road.addProperty("country",0);road.addProperty("city",0);
        repair(both).add("roadTarget",road);assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(both.toString()));
        var player=JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();
        repair(player).getAsJsonObject("funding").getAsJsonObject("owner").addProperty("kind","PLAYER");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(player.toString()));
    }
    @Test void roadInvoiceUsesItsOriginalCountryAndCannotBecomePrivateMoney(){
        var f=fixture();var source=f.state.property(SOURCE);
        f.state.repairs.remove(f.job.id);
        var job=new RepairJob(UUID.randomUUID(),SOURCE,List.of(new RepairBlock(new Position(25,71,10),"minecraft:gray_concrete",Map.of())),2);
        job.roadTarget=new RoadRepairTarget("d".repeat(64),"legacy_concrete_half_steps_v2",0,0);job.repairWorker=f.worker.id;
        job.repairCargo=new RepairCargo(SOURCE,f.worker.id,"minecraft:gray_concrete",0);f.state.repairs.put(job.id,job);
        long treasury=f.state.publicBalance(0),owner=f.owner.gold,total=f.state.totalGold();
        assertDoesNotThrow(()->reload(f.state));
        var malformed=JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();
        repair(malformed).getAsJsonObject("roadTarget").addProperty("palette","arbitrary_layers");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(malformed.toString()));
        assertTrue(CityPropertyRepairFunding.reserve(f.state,job,f.company));assertEquals(treasury-9,f.state.publicBalance(0));assertEquals(owner,f.owner.gold);
        source.owner=new Owner(OwnerKind.CIVILIAN,f.owner.id);source.version++;
        assertFalse(CityPropertyRepairFunding.authorized(f.state,job));assertTrue(CityPropertyRepairFunding.rollback(f.state,job));
        assertEquals(treasury,f.state.publicBalance(0));assertEquals(owner,f.owner.gold);assertEquals(total,f.state.totalGold());
    }
}
