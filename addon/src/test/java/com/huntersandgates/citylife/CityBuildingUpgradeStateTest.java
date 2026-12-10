package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Declared paid annex and material custody exercise the original ledger.
 * Native placement is independently required. */
final class CityBuildingUpgradeStateTest {
    private static final String SOURCE="f/0/0/workshop/0",TARGET="f/0/0/shop/1";
    private record Fixture(CityLifeState state,RepairJob job,Civilian worker){}
    private static Fixture fixture(){
        var s=new CityLifeState();s.bind("a".repeat(64));
        assertTrue(s.registerFacility("f/0/0/apartment/0","APARTMENT",0,0,"Original residents"));
        assertTrue(s.registerFacility(SOURCE,"WORKSHOP",0,0,"Original workshop"));
        var p=new DevelopmentProject(TARGET,SOURCE,SOURCE,256,2,651,null,"b".repeat(64));
        assertTrue(s.addDevelopment(p));s.publicFunds.put(0,s.publicBalance(0)-p.escrow);
        s.business(SOURCE).cash+=p.escrow;p.cursor=p.steps;p.escrow=0;
        assertTrue(s.registerFacility(TARGET,"SHOP",0,0,"Original annex"));p.commissioned=true;
        int purchases=0;
        for(int cycle=3;cycle<=4;cycle++)for(var c:s.civilians())
            if(purchases<32&&s.purchaseNecessities(c.id,TARGET,cycle))purchases++;
        assertEquals(32,purchases);assertEquals(256,s.business(TARGET).totalSales);
        var worker=s.civilians().stream().filter(c->c.job!=Job.STUDENT&&c.job!=Job.RETIRED&&c.workplace.isEmpty()).findFirst().orElseThrow();
        assertTrue(s.employ(worker.id,SOURCE));worker.routine=Routine.WORKING;worker.location=SOURCE;
        var property=s.property(TARGET);
        var job=new RepairJob(UUID.randomUUID(),TARGET,List.of(new RepairBlock(new Position(16,84,16),"minecraft:sea_lantern",Map.of())),4);
        job.upgradePolicy=CityBuildingUpgrade.POLICY;job.funding=new RepairFunding(property.owner,property.version);
        s.repairs.put(job.id,job);
        assertDoesNotThrow(()->CityLifeCodec.decode(CityLifeCodec.encode(s)));
        return new Fixture(s,job,worker);
    }
    private static CityLifeState reload(CityLifeState s){return CityLifeCodec.decode(CityLifeCodec.encode(s));}
    @Test void plannedLightingKeepsRetailOpenAndSettlesExistingInvoiceOnlyOnce(){
        var f=fixture();var s=f.state;var job=f.job;var company=s.business(SOURCE);
        long total=s.totalGold(),treasury=s.publicBalance(0),cash=company.cash,version=s.property(TARGET).version;
        assertFalse(s.ordinaryRetailRepairPending(TARGET));
        assertTrue(CityBuildingUpgrade.authorized(s,job));
        job.repairWorker=f.worker.id;job.repairCargo=new RepairCargo(SOURCE,f.worker.id,"minecraft:sea_lantern",0);
        assertTrue(CityPropertyRepairFunding.reserve(s,job,company));assertEquals(treasury-25,s.publicBalance(0));
        var loaded=reload(s);var copy=loaded.repairs.get(job.id);
        assertEquals(CityBuildingUpgrade.POLICY,copy.upgradePolicy);
        assertTrue(CityPropertyRepairFunding.settle(loaded,copy,true));copy.completedRecord(0);
        CityBuildingUpgrade.recordPaidInstallation(loaded,copy);copy.repairWorker=null;
        assertEquals(1,loaded.buildingUpgradeReceipt(TARGET));
        assertEquals(cash+25,loaded.business(SOURCE).cash);assertEquals(total,loaded.totalGold());
        assertEquals(version,loaded.property(TARGET).version);assertEquals(s.property(TARGET).owner,loaded.property(TARGET).owner);
        assertFalse(CityPropertyRepairFunding.settle(loaded,copy,true));
        assertDoesNotThrow(()->reload(loaded));
    }

    @Test void paidUpgradeReceiptsSurviveJobCleanupWithoutInventingExternalCredit(){
        var f=fixture();var s=f.state;var job=f.job;long total=s.totalGold();
        var legacy=JsonParser.parseString(CityLifeCodec.encode(s)).getAsJsonObject();
        assertFalse(legacy.has("buildingUpgradeReceipts"));
        CityBuildingUpgrade.recordPaidInstallation(s,job);
        assertEquals(0,s.buildingUpgradeReceipt(TARGET));
        job.cursor=1; // externally installed matching block: no paid native write
        CityBuildingUpgrade.recordPaidInstallation(s,job);
        assertEquals(0,s.buildingUpgradeReceipt(TARGET));
        s.repairs.remove(job.id);

        // Declared paid completion of the second, independently priced policy.
        var storage=new RepairJob(UUID.randomUUID(),TARGET,
                List.of(new RepairBlock(new Position(13,81,20),"minecraft:barrel",
                        Map.of("facing","east","open","false"))),5);
        storage.upgradePolicy=BuildingUpgradePolicy.STORAGE.id;
        storage.funding=new RepairFunding(s.property(TARGET).owner,s.property(TARGET).version);
        s.repairs.put(storage.id,storage);
        assertTrue(CityBuildingUpgrade.validSaved(s,storage));
        assertFalse(CityBuildingUpgrade.authorized(s,storage));
        int purchases=0;
        for(int cycle=5;cycle<=7;cycle++)for(var c:s.civilians())
            if(purchases<32&&s.purchaseNecessities(c.id,TARGET,cycle))purchases++;
        assertEquals(32,purchases);assertTrue(CityBuildingUpgrade.authorized(s,storage));
        storage.repairWorker=f.worker.id;storage.repairCargo=new RepairCargo(SOURCE,f.worker.id,"minecraft:barrel",0);
        long treasury=s.publicBalance(0);
        assertTrue(CityPropertyRepairFunding.reserve(s,storage,s.business(SOURCE)));
        assertEquals(treasury-9,s.publicBalance(0));
        assertTrue(CityPropertyRepairFunding.settle(s,storage,true));storage.completedRecord(0);
        CityBuildingUpgrade.recordPaidInstallation(s,storage);storage.repairWorker=null;
        CityBuildingUpgrade.recordPaidInstallation(s,storage);
        assertEquals(2,s.buildingUpgradeReceipt(TARGET));assertEquals(total,s.totalGold());
        s.repairs.remove(storage.id);
        var loaded=reload(s);assertTrue(loaded.repairs().isEmpty());assertEquals(2,loaded.buildingUpgradeReceipt(TARGET));
        assertEquals(total,loaded.totalGold());

        var root=JsonParser.parseString(CityLifeCodec.encode(loaded)).getAsJsonObject();
        var wrong=root.deepCopy();wrong.getAsJsonArray("buildingUpgradeReceipts").get(0).getAsJsonObject().addProperty("mask",4);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(wrong.toString()));
        var foreign=root.deepCopy();foreign.getAsJsonArray("buildingUpgradeReceipts").get(0).getAsJsonObject().addProperty("facility",SOURCE);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(foreign.toString()));
        var duplicate=root.deepCopy();duplicate.getAsJsonArray("buildingUpgradeReceipts")
                .add(duplicate.getAsJsonArray("buildingUpgradeReceipts").get(0).deepCopy());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(duplicate.toString()));
        assertFalse(BuildingUpgradePolicy.validMask(0));assertTrue(BuildingUpgradePolicy.validMask(3));
    }

    @Test void changedDeedAndMalformedOrDuplicateUpgradeNeverAuthorizeNewSpend(){
        var f=fixture();var s=f.state;var job=f.job;long money=s.totalGold();
        var root=JsonParser.parseString(CityLifeCodec.encode(s)).getAsJsonObject();
        var malformed=root.deepCopy();malformed.getAsJsonArray("repairs").get(0).getAsJsonObject().addProperty("upgradePolicy","arbitrary_upgrade");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(malformed.toString()));
        var wrong=root.deepCopy();wrong.getAsJsonArray("repairs").get(0).getAsJsonObject()
                .getAsJsonArray("blocks").get(0).getAsJsonObject().addProperty("block","minecraft:diamond_block");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(wrong.toString()));
        var duplicate=root.deepCopy();var row=duplicate.getAsJsonArray("repairs").get(0).getAsJsonObject().deepCopy();
        row.addProperty("id",UUID.randomUUID().toString());duplicate.getAsJsonArray("repairs").add(row);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(duplicate.toString()));
        s.property(TARGET).version++;assertFalse(CityBuildingUpgrade.authorized(s,job));
        CityBuildingUpgrade.retireIfEmpty(s,job);assertTrue(job.complete());assertEquals(0,job.restored);
        assertEquals(money,s.totalGold());assertDoesNotThrow(()->reload(s));
    }
}
