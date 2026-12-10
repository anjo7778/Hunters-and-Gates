package com.huntersandgates.citylife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Conserved account/identity fixtures at two original sites. Declared paid
 * construction here is a persistence component, not evidence of native travel. */
final class CityDevelopmentSitesStateTest {
    private record Site(int country,int city){
        String id(String kind){return "f/"+country+"/"+city+"/"+kind.toLowerCase()+"/0";}
    }
    private static final Site FIRST=new Site(0,0),SECOND=new Site(1,2);
    private static CityLifeState twoSites(){
        var s=new CityLifeState();s.bind("d".repeat(64));
        for(var site:List.of(FIRST,SECOND))for(String kind:List.of("APARTMENT","WORKSHOP","GOVERNMENT","SUPERMARKET","RESTAURANT","SHOP"))
            assertTrue(s.registerFacility(site.id(kind),kind,site.country,site.city,"Existing "+kind));
        return s;
    }
    private static void declaredShop(CityLifeState s,Site site){
        var p=new DevelopmentProject(site.id("SHOP"),site.id("WORKSHOP"),site.id("WORKSHOP"),128,1,393);
        p.cursor=p.steps;p.escrow=0;p.commissioned=true;
        s.publicFunds.put(site.country,s.publicBalance(site.country)-p.steps);s.business(p.supplier).cash+=p.steps;
        assertTrue(s.addDevelopment(p));
    }
    private static Household family(CityLifeState s,Site site){
        return s.households().stream().filter(h->h.home().equals(site.id("APARTMENT"))
                &&!h.members().contains(s.property(h.home()).owner.id())).findFirst().orElseThrow();
    }
    private static void savings(CityLifeState s,Site site){
        for(UUID id:family(s,site).members()){
            var c=s.civilian(id);long transfer=6200-c.gold;
            s.publicFunds.put(site.country,s.publicBalance(site.country)-transfer);c.gold+=transfer;
        }
    }
    private static DevelopmentProject houseProject(CityLifeState s,Site site){
        var p=new DevelopmentProject(site.id("HOUSE"),site.id("WORKSHOP"),site.id("WORKSHOP"),0,2,390,family(s,site).id());
        assertTrue(s.addDevelopment(p));s.publicFunds.put(site.country,s.publicBalance(site.country)-p.escrow);return p;
    }
    private static CityLifeState fundedHouses(){
        var s=twoSites();for(var site:List.of(FIRST,SECOND)){
            declaredShop(s,site);savings(s,site);
            assertTrue(s.reserveHousing(family(s,site),site.id("HOUSE"),site.country,site.city,2));
        }
        // Opening order may differ from savings reservation order when one site waits.
        houseProject(s,SECOND);houseProject(s,FIRST);return s;
    }
    private static void declaredHouse(CityLifeState s,Site site){
        var p=s.development(site.id("HOUSE"));s.business(p.supplier).cash+=p.escrow;p.escrow=0;p.cursor=p.steps;
        assertTrue(s.canCommissionHousing(p.facility,site.country,site.city));
        assertTrue(s.registerFacility(p.facility,"HOUSE",site.country,site.city,"Completed original house"));
        assertTrue(s.settleHousingDeed(p.facility));p.commissioned=true;p.worker=null;
    }
    private static JsonObject json(CityLifeState s){return JsonParser.parseString(CityLifeCodec.encode(s)).getAsJsonObject();}
    private static CityLifeState load(CityLifeState s){return CityLifeCodec.decode(CityLifeCodec.encode(s));}

    @Test void independentCitiesRetainBothEscrowsWorkersAndOriginalResidentsAcrossReload(){
        var s=fundedHouses();long gold=s.totalGold();int people=s.civilians.size(),families=s.households.size();
        assertEquals(s.initialCapital,gold);assertEquals(4,s.developments().size());assertEquals(2,s.housingReservations().size());
        assertEquals(FIRST.id("HOUSE"),s.housing().facility());assertEquals(SECOND.id("HOUSE"),s.housingDevelopment.facility());
        for(var site:List.of(FIRST,SECOND)){
            var p=s.development(site.id("HOUSE"));var worker=s.civilians().stream()
                    .filter(c->c.country==site.country&&c.city==site.city&&c.job()!=Job.STUDENT).findFirst().orElseThrow();
            assertTrue(s.employ(worker.id(),p.supplier));p.worker=worker.id();p.cargoItem="minecraft:white_concrete";p.cargoCount=2;
            p.cursor=2;p.escrow-=2;s.business(p.supplier).cash+=2;
            assertEquals(12000,s.housing(p.facility).heldGold());
            assertSame(s.housing(p.facility),s.housingFor(family(s,site).members().getFirst()));
        }
        s.developmentCursor=17;
        var loaded=load(s);assertEquals(gold,loaded.totalGold());assertEquals(17,loaded.developmentCursor);
        assertEquals(people,loaded.civilians.size());assertEquals(families,loaded.households.size());
        assertEquals(CityLifeCodec.encode(s),CityLifeCodec.encode(loaded));
        for(var site:List.of(FIRST,SECOND)){
            var p=loaded.development(site.id("HOUSE"));assertEquals(388,p.escrow);assertEquals(2,p.cursor);assertEquals(2,p.cargoCount);
            assertEquals(site.country,loaded.civilian(p.worker).country);assertEquals(site.id("APARTMENT"),loaded.households.get(p.demandHousehold).home());
        }
        var extra=s.development(FIRST.id("HOUSE"));assertFalse(s.addDevelopment(extra));assertEquals(gold,s.totalGold());
    }

    @Test void oneHeldOriginDoesNotPreventAnotherCitySettlingAndOccupyingItsOwnDeed(){
        var s=fundedHouses();long money=s.totalGold();var first=s.housing(FIRST.id("HOUSE"));var second=s.housing(SECOND.id("HOUSE"));
        var identities=second.members.stream().map(s::civilian).map(c->List.of(c.id,c.household,c.name,c.gold,c.health)).toList();
        int people=s.civilians.size();s.property(first.origin).version++;
        assertFalse(s.canCommissionHousing(first.facility,FIRST.country,FIRST.city));assertFalse(s.settleHousingDeed());
        declaredHouse(s,SECOND);assertFalse(first.purchased);assertTrue(second.purchased);assertEquals(12000,first.heldGold());
        assertFalse(s.completeHousingOccupancy(second.facility,3,Set.copyOf(second.members)),"Arrival must still be physically witnessed by the runtime");
        second.members.forEach(id->s.civilian(id).location=second.facility);
        assertTrue(s.completeHousingOccupancy(second.facility,3,Set.copyOf(second.members)));
        assertFalse(s.completeHousingOccupancy(second.facility,3,Set.copyOf(second.members)));
        assertEquals(identities,second.members.stream().map(s::civilian).map(c->List.of(c.id,c.household,c.name,c.gold,c.health)).toList());
        assertEquals(people,s.civilians.size());assertEquals(money,s.totalGold());
        var loaded=load(s);assertEquals(money,loaded.totalGold());assertFalse(loaded.housing(first.facility).purchased);
        assertTrue(loaded.housing(second.facility).occupied);assertEquals(first.origin,loaded.households.get(first.household).home());
        assertEquals(second.facility,loaded.households.get(second.household).home());
    }

    @Test void anotherCitysCommissionedShopCannotReserveThisHouseholdsSavings(){
        var s=twoSites();declaredShop(s,FIRST);savings(s,SECOND);var family=family(s,SECOND);
        long gold=s.totalGold(),wallets=family.members().stream().map(s::civilian).mapToLong(c->c.gold).sum();
        assertFalse(s.reserveHousing(family,SECOND.id("HOUSE"),SECOND.country,SECOND.city,2));
        assertNull(s.housing(SECOND.id("HOUSE")));assertEquals(gold,s.totalGold());
        assertEquals(wallets,family.members().stream().map(s::civilian).mapToLong(c->c.gold).sum());
        declaredShop(s,SECOND);assertTrue(s.reserveHousing(family,SECOND.id("HOUSE"),SECOND.country,SECOND.city,2));
        assertFalse(s.reserveHousing(family,FIRST.id("HOUSE"),FIRST.country,FIRST.city,3));
        assertEquals(1,s.housingReservations().size());assertEquals(gold,s.totalGold());
    }

    @Test void duplicateProjectsHouseholdsCrossSiteSuppliersAndUnboundedCursorAreRejected(){
        var s=fundedHouses();var original=json(s);
        var duplicate=original.deepCopy();duplicate.getAsJsonArray("additionalDevelopments").add(duplicate.getAsJsonObject("development").deepCopy());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(duplicate.toString()));
        var supplier=original.deepCopy();supplier.getAsJsonArray("additionalDevelopments").get(0).getAsJsonObject().addProperty("supplier",FIRST.id("WORKSHOP"));
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(supplier.toString()));
        var missing=original.deepCopy();missing.getAsJsonArray("additionalDevelopments").remove(0);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(missing.toString()));
        var household=original.deepCopy();household.getAsJsonArray("additionalHousing").get(0).getAsJsonObject().addProperty("household",s.housing.household.toString());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(household.toString()));
        var cursor=original.deepCopy();cursor.addProperty("developmentCursor",CityLifeState.MAX_DEVELOPMENTS+1);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(cursor.toString()));
        var oversized=original.deepCopy();var rows=oversized.getAsJsonArray("additionalDevelopments");
        while(rows.size()<=CityLifeState.MAX_DEVELOPMENTS)rows.add(rows.get(0).deepCopy());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(oversized.toString()));
        var worker=s.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        s.development(FIRST.id("HOUSE")).worker=worker.id();s.development(SECOND.id("HOUSE")).worker=worker.id();
        assertThrows(IllegalArgumentException.class,()->load(s),"One engineer cannot acquire two original construction owners");
    }

    @Test void eachCityRetainsItsOwnFiveUtilityObservationsAndRejectsDuplicateLocalKinds(){
        var s=fundedHouses();declaredHouse(s,FIRST);declaredHouse(s,SECOND);
        for(var site:List.of(FIRST,SECOND))for(String kind:List.of("GOVERNMENT","SUPERMARKET","RESTAURANT","SHOP","HOUSE")){
            s.recordPowerObservation(site.id(kind),kind.equals("GOVERNMENT")?7:1);
            s.recordWaterObservation(site.id(kind),kind.equals("GOVERNMENT")?6:1);
        }
        var loaded=load(s);assertEquals(10,loaded.powerObservations.size());assertEquals(10,loaded.waterObservations.size());
        s.recordPowerObservation(SECOND.id("GOVERNMENT"),0);
        assertEquals(7,s.municipalPowerObservation(FIRST.id("GOVERNMENT")));assertEquals(6,s.municipalWaterObservation(SECOND.id("GOVERNMENT")));
        String other="f/1/2/government/1";s.registerFacility(other,"GOVERNMENT",1,2,"Unrelated civic building");
        assertThrows(IllegalStateException.class,()->s.recordWaterObservation(other,6));
        var duplicate=json(s);var row=new JsonObject();row.addProperty("facility",other);row.addProperty("mask",7);
        duplicate.getAsJsonArray("powerObservations").add(row);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(duplicate.toString()));
        var old=twoSites();assertTrue(old.registerFacility(SECOND.id("HOUSE"),"HOUSE",1,2,"Unrelated existing house"));
        assertThrows(IllegalArgumentException.class,()->old.recordPowerObservation(SECOND.id("HOUSE"),1));
    }

    @Test void finiteOreReceiptsRemainIndependentAndNeverGrantASecondSupplierAtTheSameSite(){
        var s=twoSites();String first=FIRST.id("WORKSHOP"),second=SECOND.id("WORKSHOP"),other="f/0/0/workshop/1";
        s.registerFacility(other,"WORKSHOP",0,0,"Unrelated workshop");long money=s.totalGold();
        assertTrue(s.recordMunicipalOre(first,0));assertEquals(0,s.municipalOreMask(second));
        assertTrue(s.recordMunicipalOre(second,47));assertEquals(1,s.municipalOreMask(first));assertFalse(s.recordMunicipalOre(other,1));
        var loaded=load(s);assertEquals(1L<<47,loaded.municipalOreMask(second));assertEquals(1,loaded.municipalOreMask(first));
        assertFalse(loaded.recordMunicipalOre(second,47));assertTrue(loaded.recordMunicipalOre(first,47));
        assertEquals(1L<<47,loaded.municipalOreMask(second));assertEquals(money,loaded.totalGold());
        var duplicate=json(s);duplicate.getAsJsonArray("additionalMunicipalOre").add(duplicate.getAsJsonObject("municipalOre").deepCopy());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(duplicate.toString()));
        var zero=json(s);zero.getAsJsonArray("additionalMunicipalOre").get(0).getAsJsonObject().addProperty("mask",0);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(zero.toString()));
    }

    @Test void absentExtensionsRetainExactLegacyEncoding(){
        var s=twoSites();declaredShop(s,FIRST);String original=CityLifeCodec.encode(s);var root=json(s);
        for(String field:List.of("additionalDevelopments","additionalHousing","additionalMunicipalOre","developmentCursor"))assertFalse(root.has(field));
        assertEquals(original,CityLifeCodec.encode(CityLifeCodec.decode(original)));
    }
}
