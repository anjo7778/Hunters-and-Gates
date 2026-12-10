package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Conserved saved-account fixtures. Declared completed prefixes and arrival
 * witnesses exercise state transactions; they are not native build evidence. */
final class CityGrowthStateTest {
    private static final String HOME="f/0/0/apartment/0",SOURCE="f/0/0/workshop/0",SHOP="f/0/0/shop/0";
    private static final String FIRST="f/0/0/house/2",SECOND="f/0/0/house/3",A="a".repeat(64),B="b".repeat(64);
    private static CityLifeState existing(){
        var s=new CityLifeState();s.bind("c".repeat(64));
        for(var kind:List.of("APARTMENT","WORKSHOP","SHOP","GOVERNMENT","SUPERMARKET","RESTAURANT"))
            assertTrue(s.registerFacility("f/0/0/"+kind.toLowerCase()+"/0",kind,0,0,"Original "+kind));
        var original=new DevelopmentProject(SHOP,SOURCE,SOURCE,128,1,393);
        original.cursor=original.steps;original.escrow=0;original.commissioned=true;
        s.publicFunds.put(0,s.publicBalance(0)-original.steps);s.business(SOURCE).cash+=original.steps;
        assertTrue(s.addDevelopment(original));return s;
    }
    private static List<Household> tenants(CityLifeState s){return s.households().stream()
            .filter(h->h.home().equals(HOME)&&!h.members().contains(s.property(HOME).owner.id())).sorted(java.util.Comparator.comparing(Household::id)).toList();}
    private static void savings(CityLifeState s,Household family){
        for(UUID id:family.members()){var c=s.civilian(id);long transfer=6200-c.gold;s.publicFunds.put(0,s.publicBalance(0)-transfer);c.gold+=transfer;}
    }
    private static DevelopmentProject fundedHouse(CityLifeState s,Household family,String facility,String proof){
        savings(s,family);assertTrue(s.reserveHousing(family,facility,0,0,2,proof));
        var p=new DevelopmentProject(facility,SOURCE,SOURCE,0,2,646,family.id(),proof);
        assertTrue(s.addDevelopment(p));s.publicFunds.put(0,s.publicBalance(0)-p.escrow);return p;
    }
    private static DevelopmentProject fundedShop(CityLifeState s,int ordinal){
        var p=new DevelopmentProject("f/0/0/shop/"+ordinal,SOURCE,SOURCE,128L*(ordinal+1),2,651,null,Integer.toHexString(ordinal).repeat(64));
        assertTrue(s.addDevelopment(p));s.publicFunds.put(0,s.publicBalance(0)-p.escrow);return p;
    }
    private static void declaredComplete(CityLifeState s,DevelopmentProject p){
        s.business(SOURCE).cash+=p.escrow;p.cursor=p.steps;p.escrow=0;
        assertTrue(s.canCommissionHousing(p.facility,0,0));assertTrue(s.registerFacility(p.facility,"HOUSE",0,0,"Paid growth home"));
        assertTrue(s.settleHousingDeed(p.facility));p.commissioned=true;
    }
    private static void witnessedLocation(CityLifeState s,String facility){
        for(var id:s.housing(facility).members)s.civilian(id).location=facility;
    }
    private static CityLifeState reload(CityLifeState s){return CityLifeCodec.decode(CityLifeCodec.encode(s));}

    @Test void canonicalOrdinalsPreserveTheOriginalPopulatedHouseAndRejectForeignSources(){
        assertTrue(DevelopmentSiteIdentity.matches("f/31/8/shop/8",false,31,8));
        assertTrue(DevelopmentSiteIdentity.matches("f/31/8/house/9",true,31,8));
        for(String id:List.of("f/0/0/house/1","f/0/0/house/10","f/00/0/house/2","f/0/00/house/2","f/0/0/house/02","f/0/0/house/+2","f/32/0/house/2"))
            assertFalse(DevelopmentSiteIdentity.matches(id,true,0,0),id);
        var s=existing();long money=s.totalGold();
        for(String id:List.of("f/0/0/shop/9","f/0/0/shop/01","f/00/0/shop/1","f/0/00/shop/1","f/0/1/shop/1","f/1/0/shop/1"))
            assertFalse(s.addDevelopment(new DevelopmentProject(id,SOURCE,SOURCE,256,2,651,null,A)),id);
        for(String source:List.of("f/0/1/workshop/0","f/0/0/workshop/1")){
            int city=source.contains("/0/1/")?1:0;s.registerFacility(source,"WORKSHOP",0,city,"Unrelated original workshop");
            assertFalse(s.addDevelopment(new DevelopmentProject("f/0/0/shop/1",source,source,256,2,651,null,A)),source);
        }
        assertEquals(money,s.totalGold());assertEquals(1,s.developments().size());
    }

    @Test void growthProofsBindProjectAndDeedWhileLegacyEncodingStaysOptional(){
        var s=existing();String legacy=CityLifeCodec.encode(s);
        assertFalse(JsonParser.parseString(legacy).getAsJsonObject().getAsJsonObject("development").has("reservationFingerprint"));
        assertEquals(legacy,CityLifeCodec.encode(reload(s)));
        assertFalse(s.addDevelopment(new DevelopmentProject("f/0/0/shop/1",SOURCE,SOURCE,256,2,651)));
        var family=tenants(s).getFirst();savings(s,family);long money=s.totalGold();
        assertFalse(s.reserveHousing(family,FIRST,0,0,2,null));assertTrue(s.reserveHousing(family,FIRST,0,0,2,A));
        assertFalse(s.addDevelopment(new DevelopmentProject(FIRST,SOURCE,SOURCE,0,2,646,family.id(),B)));
        var p=new DevelopmentProject(FIRST,SOURCE,SOURCE,0,2,646,family.id(),A);assertTrue(s.addDevelopment(p));
        s.publicFunds.put(0,s.publicBalance(0)-p.escrow);s.cityGrowthCursor=17;
        var loaded=reload(s);assertEquals(A,loaded.development(FIRST).reservationFingerprint());
        assertEquals(A,loaded.housing(FIRST).reservationFingerprint);assertEquals(17,loaded.cityGrowthCursor);assertEquals(money,loaded.totalGold());
        var original=JsonParser.parseString(CityLifeCodec.encode(s)).getAsJsonObject();
        var missing=original.deepCopy();missing.getAsJsonObject("housingDevelopment").remove("reservationFingerprint");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(missing.toString()));
        var changed=original.deepCopy();changed.getAsJsonObject("housing").addProperty("reservationFingerprint",B);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(changed.toString()));
        var noncanonical=original.deepCopy();noncanonical.getAsJsonObject("housingDevelopment").addProperty("facility","f/0/0/house/02");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(noncanonical.toString()));
    }

    @Test void eightCombinedShopAndHouseExtensionsAreOnePerSiteBudgetAcrossReload(){
        var s=existing();for(int ordinal=1;ordinal<=7;ordinal++)fundedShop(s,ordinal);
        fundedHouse(s,tenants(s).getFirst(),FIRST,A);long money=s.totalGold();
        assertEquals(9,s.developments().size());assertEquals(s.initialCapital,money);
        assertEquals(9,reload(s).developments().size());
        var ninth=new DevelopmentProject("f/0/0/shop/8",SOURCE,SOURCE,1280,3,651,null,B);
        assertFalse(s.addDevelopment(ninth),"The ninth valid canonical lot exceeds the shared eight-lot budget");
        assertEquals(money,s.totalGold());
        // Corrupt component input retains the full corresponding account
        // commitment, so decoding must reject the site cap independently of money.
        s.additionalDevelopments.put(ninth.facility,ninth);s.publicFunds.put(0,s.publicBalance(0)-ninth.escrow);
        assertEquals(money,s.totalGold());assertThrows(IllegalArgumentException.class,()->reload(s));
    }

    @Test void twoTenantMovesRebaseOnlyTheKnownGuestDepartureAcrossSave(){
        var s=existing();var families=tenants(s).subList(0,2);
        var first=fundedHouse(s,families.get(0),FIRST,A);var second=fundedHouse(s,families.get(1),SECOND,B);
        declaredComplete(s,first);declaredComplete(s,second);
        long money=s.totalGold();int people=s.civilians.size(),households=s.households.size();
        var identities=s.civilians().stream().map(c->List.of(c.id(),c.household(),c.name(),c.gold(),c.job(),c.workplace(),c.health())).toList();
        long originalVersion=s.property(HOME).version;
        assertFalse(s.completeHousingOccupancy(FIRST,3,Set.copyOf(families.get(0).members())));
        witnessedLocation(s,FIRST);assertTrue(s.completeHousingOccupancy(FIRST,3,Set.copyOf(families.get(0).members())));
        assertEquals(originalVersion+1,s.property(HOME).version);assertEquals(originalVersion+1,s.housing(SECOND).originVersion);
        assertTrue(s.housingApplicantIntact(s.housing(SECOND)));
        assertFalse(s.completeHousingOccupancy(FIRST,3,Set.copyOf(families.get(0).members())));
        var loaded=reload(s);witnessedLocation(loaded,SECOND);
        assertTrue(loaded.completeHousingOccupancy(SECOND,4,Set.copyOf(families.get(1).members())));
        assertEquals(originalVersion+2,loaded.property(HOME).version);assertEquals(money,loaded.totalGold());
        assertEquals(people,loaded.civilians.size());assertEquals(households,loaded.households.size());
        assertEquals(identities,loaded.civilians().stream().map(c->List.of(c.id(),c.household(),c.name(),c.gold(),c.job(),c.workplace(),c.health())).toList());
        assertEquals(FIRST,loaded.households.get(families.get(0).id()).home());assertEquals(SECOND,loaded.households.get(families.get(1).id()).home());
        for(var family:families)assertTrue(family.members().stream().noneMatch(loaded.property(HOME).guests::contains));
        assertEquals(money,reload(loaded).totalGold());
    }

    @Test void anExternalOriginVersionChangeStillHoldsTheRemainingOriginalFamily(){
        var s=existing();var families=tenants(s).subList(0,2);
        var first=fundedHouse(s,families.get(0),FIRST,A);var second=fundedHouse(s,families.get(1),SECOND,B);
        declaredComplete(s,first);declaredComplete(s,second);witnessedLocation(s,FIRST);
        assertTrue(s.completeHousingOccupancy(FIRST,3,Set.copyOf(families.get(0).members())));
        long bound=s.housing(SECOND).originVersion,money=s.totalGold();
        s.property(HOME).version++;witnessedLocation(s,SECOND);
        assertFalse(s.housingApplicantIntact(s.housing(SECOND)));
        assertFalse(s.completeHousingOccupancy(SECOND,4,Set.copyOf(families.get(1).members())));
        assertEquals(bound,s.housing(SECOND).originVersion);assertEquals(HOME,s.households.get(families.get(1).id()).home());
        assertTrue(s.property(HOME).guests.containsAll(families.get(1).members()));assertEquals(money,s.totalGold());
        var loaded=reload(s);assertEquals(bound,loaded.housing(SECOND).originVersion);
        assertFalse(loaded.completeHousingOccupancy(SECOND,4,Set.copyOf(families.get(1).members())));
        assertEquals(money,loaded.totalGold());
    }
}
