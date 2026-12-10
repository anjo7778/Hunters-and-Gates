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
        assertTrue(CityPropertyRepairFunding.settle(loaded,copy,true));copy.completedRecord(0);copy.repairWorker=null;
        assertEquals(cash+25,loaded.business(SOURCE).cash);assertEquals(total,loaded.totalGold());
        assertEquals(version,loaded.property(TARGET).version);assertEquals(s.property(TARGET).owner,loaded.property(TARGET).owner);
        assertFalse(CityPropertyRepairFunding.settle(loaded,copy,true));
        assertDoesNotThrow(()->reload(loaded));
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
