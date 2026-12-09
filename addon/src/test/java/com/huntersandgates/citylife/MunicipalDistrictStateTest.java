package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Declared finite owner components; no native building/travel claim. */
final class MunicipalDistrictStateTest {
    private static CityLifeState existing(boolean completed){
        var s=new CityLifeState();s.bind("d".repeat(64));
        for(int country=0;country<2;country++){
            String prefix="f/"+country+"/0/";
            for(String kind:List.of("APARTMENT","WORKSHOP","GOVERNMENT","SUPERMARKET","RESTAURANT"))
                assertTrue(s.registerFacility(prefix+kind.toLowerCase()+"/0",kind,country,0,kind));
            var d=new MunicipalDistrict(prefix+"workshop/0");s.municipalDistricts.put(d.supplier,d);
            var p=new DevelopmentProject(prefix+"shop/0",d.supplier,prefix+"government/0",128,1,393);d.development=p;
            if(completed){
                assertTrue(s.registerFacility(p.facility,"SHOP",country,0,"Declared completed fixture shop"));
                p.cursor=p.steps;p.escrow=0;p.commissioned=true;
                s.publicFunds.put(country,s.publicBalance(country)-p.steps);s.business(d.supplier).cash+=p.steps;
            }else s.publicFunds.put(country,s.publicBalance(country)-p.escrow);
        }
        return s;
    }
    @Test void twoFundedProjectsKeepSeparateCursorsAndOneConservedSharedOwner(){
        var s=existing(false);long total=s.totalGold();String saved=CityLifeCodec.encode(s);
        assertEquals(2,JsonParser.parseString(saved).getAsJsonObject().get("schema").getAsInt());
        var loaded=CityLifeCodec.decode(saved);assertEquals(saved,CityLifeCodec.encode(loaded));assertEquals(total,loaded.totalGold());
        var a=loaded.development("f/0/0/shop/0");var b=loaded.development("f/1/0/shop/0");
        b.cursor++;b.escrow--;loaded.business(b.supplier).cash++;
        assertEquals(0,a.cursor);assertEquals(1,b.cursor);assertEquals(total,loaded.totalGold());
        var reopened=CityLifeCodec.decode(CityLifeCodec.encode(loaded));
        assertEquals(0,reopened.development(a.facility).cursor);assertEquals(1,reopened.development(b.facility).cursor);
        assertTrue(reopened.properties().stream().noneMatch(p->p.id().equals(a.facility)||p.id().equals(b.facility)));
    }
    @Test void householdEscrowAndUtilityObservationsRemainLocalToEachRealCity(){
        var s=existing(true);long total=s.totalGold();int people=s.civilians.size();
        for(int country=0;country<2;country++){
            String prefix="f/"+country+"/0/";var home=s.property(prefix+"apartment/0");
            var family=s.households.values().stream().filter(h->h.home().equals(home.id)&&!h.members().contains(home.owner.id())).findFirst().orElseThrow();
            for(UUID id:family.members()){
                var c=s.civilian(id);long amount=6200-c.gold;s.publicFunds.put(country,s.publicBalance(country)-amount);c.gold+=amount;
            }
            assertFalse(s.reserveHousing(family,"f/"+(1-country)+"/0/house/0",1-country,0,2));
            assertTrue(s.reserveHousing(family,prefix+"house/0",country,0,2));
            for(String kind:List.of("government","supermarket","restaurant","shop")){
                s.recordPowerObservation(prefix+kind+"/0",kind.equals("government")?(country==0?7:0):1);
                s.recordWaterObservation(prefix+kind+"/0",kind.equals("government")?(country==0?6:0):1);
            }
        }
        assertEquals(total,s.totalGold());assertEquals(people,s.civilians.size());assertEquals(2,s.housingReservations().size());
        assertTrue(s.housingReservations().stream().allMatch(h->h.heldGold()==12000));
        var loaded=CityLifeCodec.decode(CityLifeCodec.encode(s));assertEquals(total,loaded.totalGold());
        assertEquals(7,loaded.municipalPowerObservation("f/0/0/government/0"));assertEquals(0,loaded.municipalPowerObservation("f/1/0/government/0"));
        assertEquals(2,loaded.housingReservations().size());assertNull(loaded.property("f/0/0/house/0"));assertNull(loaded.property("f/1/0/house/0"));
    }
    @Test void mixedLegacyForeignSourceDuplicateCrewAndUnknownDistrictDataFailClosed(){
        var s=existing(false);String saved=CityLifeCodec.encode(s);
        var mixed=JsonParser.parseString(saved).getAsJsonObject();mixed.add("development",mixed.getAsJsonArray("districts").get(0).getAsJsonObject().get("development").deepCopy());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(mixed.toString()));
        var foreign=JsonParser.parseString(saved).getAsJsonObject();foreign.getAsJsonArray("districts").get(1).getAsJsonObject().getAsJsonObject("development").addProperty("supplier","f/0/0/workshop/0");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(foreign.toString()));
        var unknown=JsonParser.parseString(saved).getAsJsonObject();unknown.getAsJsonArray("districts").get(0).getAsJsonObject().addProperty("future_authority",true);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(unknown.toString()));
        var downgrade=JsonParser.parseString(saved).getAsJsonObject();downgrade.addProperty("schema",1);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(downgrade.toString()));
        var worker=s.civilians.values().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        s.developments().forEach(p->p.worker=worker.id());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(s)));
        var legacy=new CityLifeState();String old=CityLifeCodec.encode(legacy);
        assertEquals(1,JsonParser.parseString(old).getAsJsonObject().get("schema").getAsInt());assertEquals(old,CityLifeCodec.encode(CityLifeCodec.decode(old)));
    }
}
