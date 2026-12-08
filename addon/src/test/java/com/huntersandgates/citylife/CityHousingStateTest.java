package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Saved-account/identity components. Completed prior shop and household
 * savings are explicit conserved fixture inputs, not native-build proof. */
final class CityHousingStateTest {
    private static final String HOME="f/0/0/apartment/0",SOURCE="f/0/0/workshop/0",SHOP="f/0/0/shop/0",HOUSE="f/0/0/house/0";
    private static CityLifeState existing(){
        var state=new CityLifeState();state.bind("c".repeat(64));
        for(var row:Map.of(HOME,"APARTMENT",SOURCE,"WORKSHOP",SHOP,"SHOP","f/0/0/government/0","GOVERNMENT",
                "f/0/0/supermarket/0","SUPERMARKET","f/0/0/restaurant/0","RESTAURANT").entrySet())
            state.registerFacility(row.getKey(),row.getValue(),0,0,row.getValue());
        var shop=new DevelopmentProject(SHOP,SOURCE,SOURCE,128,1,393);
        shop.cursor=393;shop.escrow=0;shop.commissioned=true;state.development=shop;
        state.publicFunds.put(0,state.publicBalance(0)-393);state.business(SOURCE).cash+=393;
        return state;
    }
    private static Household family(CityLifeState state){return state.households().stream()
            .filter(h->!h.members().contains(state.property(HOME).owner.id())).findFirst().orElseThrow();}
    private static void savings(CityLifeState state,Household family){
        for(UUID id:family.members()){long amount=6200-state.civilian(id).gold;state.publicFunds.put(0,state.publicBalance(0)-amount);state.civilian(id).gold+=amount;}
    }
    private static DevelopmentProject fundedHouse(CityLifeState state,Household family){
        assertTrue(state.reserveHousing(family,HOUSE,0,0,2));
        var project=new DevelopmentProject(HOUSE,SOURCE,SOURCE,0,2,390,family.id());
        state.publicFunds.put(0,state.publicBalance(0)-project.escrow);state.housingDevelopment=project;return project;
    }
    private static void declaredCompletedHouse(CityLifeState state,DevelopmentProject project){
        state.business(SOURCE).cash+=project.steps-project.cursor;project.cursor=project.steps;project.escrow=0;
        assertTrue(state.canCommissionHousing(HOUSE,0,0));assertTrue(state.registerFacility(HOUSE,"HOUSE",0,0,"Completed house"));
        assertTrue(state.settleHousingDeed());project.commissioned=true;project.worker=null;project.cargoItem="";project.cargoCount=0;
    }
    @Test void actualHouseholdSavingsReserveOneHomeWithoutMintingResidentsOrDroppingShop(){
        var state=existing();var family=family(state);savings(state,family);
        long total=state.totalGold();int people=state.civilians.size(),homes=state.households.size();var shop=state.development();
        var project=fundedHouse(state,family);
        assertEquals(total,state.totalGold());assertEquals(12000,state.housing().heldGold());
        assertEquals(390,project.escrow());assertSame(shop,state.development());assertEquals(List.of(shop,project),state.developments());
        assertEquals(people,state.civilians.size());assertEquals(homes,state.households.size());assertNull(state.property(HOUSE));
        assertEquals(HOME,state.households.get(family.id()).home());
        for(UUID id:family.members()){assertEquals(HOME,state.civilian(id).home());assertEquals(HOME,state.civilian(id).location());assertTrue(state.civilian(id).gold()>=100);}
        assertFalse(state.reserveHousing(family,HOUSE,0,0,3));assertEquals(total,state.totalGold());
        var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(total,loaded.totalGold());assertEquals(2,loaded.developments().size());assertTrue(loaded.development().commissioned());
        assertEquals(family.id(),loaded.housingDevelopment.demandHousehold());assertEquals(family.members(),loaded.housing.members());
    }
    @Test void unfundedOwnedOrChangedHouseholdsCannotCreateDemand(){
        var state=existing();var family=family(state);long total=state.totalGold();
        for(int cycle=1;cycle<=32;cycle++)assertFalse(state.reserveHousing(family,HOUSE,0,0,cycle));
        assertNull(state.housing);assertEquals(total,state.totalGold());
        var owner=state.households().stream().filter(h->h.members().contains(state.property(HOME).owner.id())).findFirst().orElseThrow();savings(state,owner);
        assertFalse(state.reserveHousing(owner,HOUSE,0,0,33));
        savings(state,family);state.property(HOME).guests.remove(family.members().getFirst());
        assertFalse(state.reserveHousing(family,HOUSE,0,0,33));assertNull(state.housing);
    }
    @Test void deedSettlementAndActualArrivalWitnessAreSeparateIdentityPreservingCommits(){
        var state=existing();var family=family(state);savings(state,family);var p=fundedHouse(state,family);
        long total=state.totalGold();var members=family.members().stream().map(state::civilian).toList();
        var before=members.stream().map(c->List.of(c.id(),c.household(),c.name(),c.gold(),c.job(),c.workplace(),c.health())).toList();
        int people=state.civilians.size();declaredCompletedHouse(state,p);
        assertEquals(total,state.totalGold());assertEquals(0,state.housing.heldGold());assertEquals(people,state.civilians.size());
        assertTrue(state.housing.purchased());assertFalse(state.housing.occupied());assertEquals(HOME,state.households.get(family.id()).home());
        assertFalse(state.completeHousingOccupancy(3,Set.copyOf(family.members())),"A witness cannot override original location/trip custody");
        members.getFirst().location=HOUSE;
        assertFalse(state.completeHousingOccupancy(3,Set.of(members.getFirst().id())));
        members.getLast().location=HOUSE;
        assertTrue(state.completeHousingOccupancy(3,Set.copyOf(family.members())));
        assertFalse(state.completeHousingOccupancy(3,Set.copyOf(family.members())));
        assertEquals(before,members.stream().map(c->List.of(c.id(),c.household(),c.name(),c.gold(),c.job(),c.workplace(),c.health())).toList());
        assertEquals(HOUSE,state.households.get(family.id()).home());assertTrue(members.stream().allMatch(c->c.home.equals(HOUSE)));
        assertTrue(state.property(HOUSE).guests.containsAll(family.members()));assertTrue(family.members().stream().noneMatch(state.property(HOME).guests::contains));
        var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state));assertEquals(total,loaded.totalGold());assertTrue(loaded.housing.occupied());
        assertEquals(family.members(),loaded.households.get(family.id()).members());
    }
    @Test void changedPropertyHoldsExistingEscrowAndCannotOverwritePermissions(){
        var state=existing();var family=family(state);savings(state,family);var p=fundedHouse(state,family);
        long total=state.totalGold(),held=state.housing.heldGold();
        state.property(HOME).version++;
        assertFalse(state.canCommissionHousing(HOUSE,0,0));assertFalse(state.completeHousingOccupancy(3,Set.copyOf(family.members())));
        assertNull(state.property(HOUSE));assertEquals(total,state.totalGold());assertEquals(held,state.housing.heldGold());assertEquals(0,p.cursor());
        assertEquals(total,CityLifeCodec.decode(CityLifeCodec.encode(state)).totalGold(),"A genuine inspection hold remains a valid saved state");
    }
    @Test void malformedHouseholdEscrowIdentityAndPrematureCommissioningAreRejected(){
        var state=existing();var family=family(state);savings(state,family);fundedHouse(state,family);
        String saved=CityLifeCodec.encode(state);
        var json=JsonParser.parseString(saved).getAsJsonObject();json.getAsJsonObject("housing").getAsJsonArray("contributions").get(0).getAsJsonObject().addProperty("amount",true);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(json.toString()));
        var wrong=JsonParser.parseString(saved).getAsJsonObject();wrong.getAsJsonObject("housingDevelopment").addProperty("demandHousehold",UUID.randomUUID().toString());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(wrong.toString()));
        var unpaid=JsonParser.parseString(saved).getAsJsonObject();unpaid.getAsJsonObject("housingDevelopment").addProperty("commissioned",true);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(unpaid.toString()));
        var lost=JsonParser.parseString(saved).getAsJsonObject();lost.remove("development");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(lost.toString()));
    }
    @Test void residentialUtilityObservationRequiresTheNewCommissionedReceipt(){
        var state=existing();var family=family(state);savings(state,family);var p=fundedHouse(state,family);declaredCompletedHouse(state,p);
        for(String id:List.of("f/0/0/government/0","f/0/0/supermarket/0","f/0/0/restaurant/0",SHOP,HOUSE)){
            state.recordPowerObservation(id,id.contains("government")?7:1);state.recordWaterObservation(id,id.contains("government")?6:1);
        }
        assertEquals(1,CityLifeCodec.decode(CityLifeCodec.encode(state)).municipalPowerObservation(HOUSE));
        var requests=List.of(new MunicipalUtilityAllocation.Request("supermarket",2),new MunicipalUtilityAllocation.Request("restaurant",2),new MunicipalUtilityAllocation.Request("shop",1),new MunicipalUtilityAllocation.Request("house",1));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocate(6,requests),"Original three-consumer policy remains bounded");
        assertTrue(MunicipalUtilityAllocation.allocate(6,requests,true).served().contains("house"));
        assertFalse(MunicipalUtilityAllocation.allocate(5,requests,true).served().contains("house"));
        var old=existing();old.registerFacility(HOUSE,"HOUSE",0,0,"Unrelated legacy house");
        assertThrows(IllegalArgumentException.class,()->old.recordPowerObservation(HOUSE,1));
    }
}
