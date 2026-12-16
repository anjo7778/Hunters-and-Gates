package com.huntersandgates.citylife;

import com.google.gson.Gson;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopFreightTest {
    static final String PLAN="a".repeat(64), A="alpha", B="beta";
    static final String HASH="b".repeat(64);
    static ImportedPremises district(String name,int country,int city,String district) {
        var door = new Position(1,65,1);
        var site = new ImportedPremises.Site("works","bench",FacilityKind.WORKSHOP,"Workshop",door,
                List.of(new Position(1,65,0),door,new Position(1,65,2)));
        return new ImportedPremises(PLAN,"test:"+name,district,country,city,List.of(site));
    }
    static InstalledInstitutions.Binding binding(ImportedPremises index,String id,String proof) {
        return new InstalledInstitutions.Binding(index.sites().keySet().iterator().next(),id,FacilityKind.WORKSHOP,proof);
    }
    static CityLifeState city(int targetCountry,int targetCity) {
        var c=new CityLifeState();
        assertTrue(c.bind(PLAN));
        assertTrue(c.registerFacility(A,"WORKSHOP",2,1,"First"));
        assertTrue(c.registerFacility(B,"WORKSHOP",targetCountry,targetCity,"Second"));
        return c;
    }
    final ImportedPremises one=district(A,2,1,"harbor"),two=district(B,2,2,"center");
    WorkshopFreight leg(CityLifeState c){
        return WorkshopFreight.pair(
                WorkshopFreight.address(one,binding(one,A,HASH),c,"First",2,1),
                WorkshopFreight.address(two,binding(two,B,HASH),c,"Second",2,2)).orElseThrow();
    }
    @Test void sameCountryDistinctCitiesKeepTheirOrderedSitesAcrossReopen(){
        var c=city(2,2);
        var snapshot=CityLifeCodec.encode(c);
        var route=leg(c);
        assertEquals(snapshot,CityLifeCodec.encode(c));
        assertEquals(route.source().countryId(),route.destination().countryId());
        assertNotEquals(route.source().cityId(),route.destination().cityId());
        var reopened=CityLifeCodec.decode(snapshot);
        var gson=new Gson();
        var saved=gson.fromJson(gson.toJson(route),WorkshopFreight.class);
        assertEquals(saved,leg(reopened));
        assertNotEquals(saved,new WorkshopFreight(route.destination(),route.source()));
        assertThrows(IllegalArgumentException.class,()->new WorkshopFreight(route.source(),route.source()));
        reopened.property(B).version++;
        assertNotEquals(saved,leg(reopened));
        reopened.property(B).locked=true;
        assertTrue(WorkshopFreight.address(two,binding(two,B,HASH),reopened,"Second",2,2).isEmpty());
    }
    @Test void staleDistrictOrWrongOfficeCannotBecomeAReplacement(){
        var c=city(2,2);
        var b=binding(two,B,HASH);
        assertTrue(WorkshopFreight.address(one,b,c,"Second",2,2).isEmpty());
        assertTrue(WorkshopFreight.address(two,b,c,"Second",2,1).isEmpty());
        assertTrue(WorkshopFreight.address(two,b,c,"First",2,2).isEmpty());
        assertTrue(WorkshopFreight.address(two,b,city(1,2),"Second",2,2).isEmpty());
        assertTrue(WorkshopFreight.address(two,binding(two,A,HASH),c,"First",2,2).isEmpty());
        var before=leg(c);
        assertNotEquals(before.destination(),WorkshopFreight.address(two,binding(two,B,"c".repeat(64)),c,"Second",2,2).orElseThrow());
        assertTrue(WorkshopFreight.pair(java.util.Optional.of(before.source()),java.util.Optional.empty()).isEmpty());
        var foreign=new CityLifeState();
        foreign.bind("d".repeat(64));
        foreign.registerFacility(B,"WORKSHOP",2,2,"Second");
        assertTrue(WorkshopFreight.address(two,b,foreign,"Second",2,2).isEmpty());
    }
    @Test void mappingIsOneToOneAcrossDistrictsAndUsesBothNumericKeys(){
        assertTrue(WorkshopFreight.uniqueCities(List.of(one,two,district(A,2,1,"uptown"))));
        assertFalse(WorkshopFreight.uniqueCities(List.of(one,district(B,2,1,"harbor"))));
        assertFalse(WorkshopFreight.uniqueCities(List.of(one,district(A,3,1,"center"))));
        assertFalse(WorkshopFreight.uniqueCities(List.of()));
        var foreign=district(B,3,1,"other");
        assertTrue(WorkshopFreight.uniqueCities(List.of(one,foreign)));
        var c=city(3,1);
        assertTrue(WorkshopFreight.pair(WorkshopFreight.address(one,binding(one,A,HASH),c,"First",2,1),
                WorkshopFreight.address(foreign,binding(foreign,B,HASH),c,"Second",3,1)).isPresent());
    }

    private static ImportedPremises reopen(ImportedPremises old) throws Exception {
        var json=old.encode();
        String sha=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        return ImportedPremises.reopen(json,sha);
    }
    @Test void rebuiltIndexesMustResolveBothOrderedPhysicalIdentities() throws Exception {
        var original=city(2,2);
        var saved=leg(original);
        var loaded=CityLifeCodec.decode(CityLifeCodec.encode(original));
        var from=reopen(one);
        var to=reopen(two);
        assertNotSame(one,from);
        assertNotSame(two,to);
        var a=WorkshopFreight.address(from,binding(one,A,HASH),loaded,"First",2,1);
        var b=WorkshopFreight.address(to,binding(two,B,HASH),loaded,"Second",2,2);
        assertEquals(saved,WorkshopFreight.pair(a,b).orElseThrow());
        assertNotEquals(saved,WorkshopFreight.pair(b,a).orElseThrow());
        var moved=district(B,2,2,"suburb");
        assertTrue(WorkshopFreight.address(moved,binding(two,B,HASH),loaded,"Second",2,2).isEmpty());
        var replacement=WorkshopFreight.address(moved,binding(moved,B,HASH),loaded,"Second",2,2);
        assertNotEquals(saved,WorkshopFreight.pair(a,replacement).orElseThrow());
        var before=CityLifeCodec.encode(loaded);
        assertTrue(WorkshopFreight.pair(a,a).isEmpty());
        assertEquals(before,CityLifeCodec.encode(loaded));
        loaded.property(A).version++;
        assertNotEquals(saved.source(),WorkshopFreight.address(from,binding(one,A,HASH),loaded,"First",2,1).orElseThrow());
    }
}
