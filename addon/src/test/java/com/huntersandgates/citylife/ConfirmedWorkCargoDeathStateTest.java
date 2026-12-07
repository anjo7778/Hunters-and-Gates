package com.huntersandgates.citylife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Pure saved-owner controls. A declared confirmation here is not evidence of
 * native death, native publication or a real process restart. */
final class ConfirmedWorkCargoDeathStateTest {
    private static final String HOME="f/0/0/apartment/0",SOURCE="f/0/0/workshop/0",SITE="f/0/0/government/0",SHOP="f/0/0/shop/0",HOUSE="f/0/0/house/0";
    private static CityLifeState state(){
        var s=new CityLifeState();assertTrue(s.bind("a".repeat(64)));
        s.registerFacility(HOME,"APARTMENT",0,0,"Original populated home");
        s.registerFacility(SOURCE,"WORKSHOP",0,0,"Original supplier");
        s.registerFacility(SITE,"GOVERNMENT",0,0,"Original worksite");return s;
    }
    private static Civilian worker(CityLifeState s){
        var c=s.civilians().stream().filter(p->p.job()!=Job.STUDENT&&p.job()!=Job.RETIRED&&p.workplace().isEmpty()).findFirst().orElseThrow();
        assertTrue(s.employ(c.id(),SOURCE));return c;
    }
    private static void deceased(Civilian c){c.health=0;c.routine=Routine.DECEASED;c.trip=null;}
    private static RepairJob repair(CityLifeState s,Civilian c){
        var blocks=List.of(new RepairBlock(new Position(8,81,8),"minecraft:iron_door",Map.of("half","lower")),
                new RepairBlock(new Position(8,82,8),"minecraft:iron_door",Map.of("half","upper")),
                new RepairBlock(new Position(8,80,8),"minecraft:white_concrete",Map.of()));
        var j=new RepairJob(UUID.randomUUID(),SITE,blocks,7);j.supportIndex=2;j.repairWorker=c.id();
        j.repairCargo=new RepairCargo(SOURCE,c.id(),"minecraft:white_concrete",2);s.repairs.put(j.id,j);return j;
    }
    private static ConfirmedWorkCargoDeath proof(RepairJob j){return new ConfirmedWorkCargoDeath(WorkCargoKind.REPAIR,j.id.toString(),SOURCE,j.repairCargo.item(),1,j.repairCargo.cursor(),"minecraft:overworld",8.125,81.75,-12.5);}
    private static DevelopmentProject project(CityLifeState s,Civilian c,int steps){
        var p=new DevelopmentProject(SHOP,SOURCE,SITE,128,7,steps);s.development=p;s.publicFunds.put(0,s.publicBalance(0)-p.escrow);
        p.worker=c.id();p.cargoItem="minecraft:white_concrete";p.cargoCount=1;return p;
    }
    private static ConfirmedWorkCargoDeath proof(DevelopmentProject p){return new ConfirmedWorkCargoDeath(WorkCargoKind.DEVELOPMENT,p.facility,p.supplier,p.cargoItem,p.cargoCount,p.cursor,"minecraft:overworld",12.25,82.5,14.875);}
    private static CityLifeState load(CityLifeState s){return CityLifeCodec.decode(CityLifeCodec.encode(s));}
    private static JsonObject person(JsonObject root,UUID id){
        for(var row:root.getAsJsonArray("civilians"))if(row.getAsJsonObject().get("id").getAsString().equals(id.toString()))return row.getAsJsonObject();
        throw new AssertionError("Original worker absent");
    }
    private static JsonObject json(CityLifeState s){return JsonParser.parseString(CityLifeCodec.encode(s)).getAsJsonObject();}

    @Test void oldCargoRowsNeverAcquireADeathWitnessFromHealthOrMissingMetadata(){
        var s=state();var c=worker(s);var j=repair(s,c);long money=s.totalGold();
        assertFalse(person(json(s),c.id()).has("workCargoDeath"));
        var old=load(s);assertNull(old.civilian(c.id()).workCargoDeath());assertEquals(j.repairCargo,old.repairs.get(j.id).repairCargo);
        deceased(c);old=load(s);
        assertNull(old.civilian(c.id()).workCargoDeath());assertEquals(j.repairCargo,old.repairs.get(j.id).repairCargo);
        assertEquals(money,old.totalGold());assertEquals(0,old.repairs.get(j.id).cursor);
    }
    @Test void futureSupportCargoKeepsExactOriginalOwnerMaterialAndNativePose(){
        var s=state();var c=worker(s);var j=repair(s,c);deceased(c);c.workCargoDeath=proof(j);
        long money=s.totalGold(),publicGold=s.publicBalance(0);s.reconstructionCommit=true;
        var saved=load(s);var person=saved.civilian(c.id());
        assertEquals(c.workCargoDeath,person.workCargoDeath());assertTrue(saved.matchesWorkCargo(person,person.workCargoDeath()));
        assertEquals(j.repairCargo,saved.repairs.get(j.id).repairCargo);assertEquals(2,saved.repairs.get(j.id).supportIndex);
        assertEquals(0,saved.repairs.get(j.id).cursor);assertEquals(j.blocks,saved.repairs.get(j.id).blocks);
        assertFalse(saved.reconstructionCommit);assertEquals(money,saved.totalGold());assertEquals(publicGold,saved.publicBalance(0));
    }
    @Test void completedRefillRetainsExactlyItsOriginalEmptyContainerUntilAcceptedHandoff(){
        var s=state();var c=worker(s);var j=new RepairJob(UUID.randomUUID(),SITE,List.of(new RepairBlock(new Position(8,81,8),"minecraft:water_cauldron",Map.of("level","3"))),7,RepairWork.WATER_REFILL);
        j.cursor=1;j.restored=1;j.bucketReturn=true;j.repairWorker=c.id();j.repairCargo=new RepairCargo(SOURCE,c.id(),"minecraft:bucket",0);s.repairs.put(j.id,j);
        deceased(c);c.workCargoDeath=proof(j);var saved=load(s);
        assertTrue(saved.repairs.get(j.id).complete());assertTrue(saved.repairs.get(j.id).bucketReturn);
        assertEquals("minecraft:bucket",saved.civilian(c.id()).workCargoDeath().item());assertEquals(1,saved.civilian(c.id()).workCargoDeath().count());
        j.repairCargo=null;assertThrows(IllegalArgumentException.class,()->load(s),"A confirmation cannot replace actual missing cargo");
        c.workCargoDeath=null;j.bucketReturn=false;j.repairWorker=null;
        assertNull(load(s).civilian(c.id()).workCargoDeath());assertEquals(1,load(s).repairs.get(j.id).restored);
    }
    @Test void developmentDamageInspectionCanChangeWithoutLosingItsActualRemainingLot(){
        var s=state();var c=worker(s);var p=project(s,c,400);p.cursor=3;p.escrow-=3;s.business(SOURCE).cash+=3;p.repairIndex=0;
        deceased(c);c.workCargoDeath=proof(p);long money=s.totalGold();
        p.repairIndex=2;p.cargoReturn=true;
        var saved=load(s);assertEquals(c.workCargoDeath,saved.civilian(c.id()).workCargoDeath());
        assertEquals(3,saved.civilian(c.id()).workCargoDeath().cursor());assertEquals(2,saved.development.repairIndex);
        assertTrue(saved.development.cargoReturn);assertEquals(1,saved.development.cargoCount);assertEquals(money,saved.totalGold());
    }
    @Test void finalBoundedPaidCursorCanRetainOneOriginalReplacementInput(){
        var s=state();var c=worker(s);var p=project(s,c,DevelopmentPolicy.MAX_STEPS);
        p.cursor=p.steps;p.escrow-=p.steps;s.business(SOURCE).cash+=p.steps;p.repairIndex=0;p.cargoReturn=true;
        deceased(c);c.workCargoDeath=proof(p);long money=s.totalGold();var saved=load(s);
        assertEquals(DevelopmentPolicy.MAX_STEPS,saved.civilian(c.id()).workCargoDeath().cursor());
        assertEquals(1,saved.development.cargoCount);assertEquals(p.escrow,saved.development.escrow);assertEquals(money,saved.totalGold());
        p.cargoCount=2;assertThrows(IllegalArgumentException.class,()->load(s),"A saved death cannot broaden the final replacement lot");
    }
    @Test void housingUsesItsOwnOriginalProjectWithoutChangingDeedEscrowOrLegacyShop(){
        var s=state();s.registerFacility(SHOP,"SHOP",0,0,"Already commissioned original shop");
        var shop=new DevelopmentProject(SHOP,SOURCE,SOURCE,128,1,393);shop.cursor=393;shop.escrow=0;shop.commissioned=true;s.development=shop;
        s.publicFunds.put(0,s.publicBalance(0)-393);s.business(SOURCE).cash+=393;
        var family=s.households().stream().filter(h->!h.members().contains(s.property(HOME).owner.id())).findFirst().orElseThrow();
        for(var id:family.members()){var member=s.civilian(id);long added=6200-member.gold;s.publicFunds.put(0,s.publicBalance(0)-added);member.gold+=added;}
        assertTrue(s.reserveHousing(family,HOUSE,0,0,2));
        var p=new DevelopmentProject(HOUSE,SOURCE,SOURCE,0,2,390,family.id());s.housingDevelopment=p;s.publicFunds.put(0,s.publicBalance(0)-p.escrow);
        var c=worker(s);p.worker=c.id();p.cargoItem="minecraft:light_blue_bed";p.cargoCount=1;deceased(c);c.workCargoDeath=proof(p);
        long money=s.totalGold();var saved=load(s);
        assertEquals(2,saved.developments().size());assertTrue(saved.development().commissioned());assertEquals(12000,saved.housing.heldGold());
        assertEquals(family.members(),saved.housing.members());assertEquals(HOUSE,saved.civilian(c.id()).workCargoDeath().owner());
        assertEquals("minecraft:light_blue_bed",saved.housingDevelopment.cargoItem);assertEquals(390,saved.housingDevelopment.escrow);assertEquals(money,saved.totalGold());
    }
    @Test void confirmationNeedsTheSameOriginalCargoAndCannotChooseAmongCompetingOwners(){
        var s=state();var c=worker(s);var j=repair(s,c);deceased(c);c.workCargoDeath=proof(j);
        var copy=load(s);assertFalse(s.matchesWorkCargo(copy.civilian(c.id()),c.workCargoDeath),"A same-UUID replacement Civilian is not the original in-memory owner");
        var another=new RepairJob(UUID.randomUUID(),SITE,j.blocks,7);another.supportIndex=2;another.repairCargo=j.repairCargo;s.repairs.put(another.id,another);
        assertFalse(s.matchesWorkCargo(c,c.workCargoDeath));assertThrows(IllegalArgumentException.class,()->load(s));s.repairs.remove(another.id);
        var original=j.repairCargo;j.repairCargo=null;assertFalse(s.matchesWorkCargo(c,c.workCargoDeath));assertThrows(IllegalArgumentException.class,()->load(s));
        j.repairCargo=original;s.repairs.remove(j.id);another.repairCargo=original;s.repairs.put(another.id,another);
        assertFalse(s.matchesWorkCargo(c,c.workCargoDeath));assertThrows(IllegalArgumentException.class,()->load(s),"A new repair identity cannot inherit death authority");
    }
    @Test void liveOrTravellingPeopleCannotAcquireConfirmedDeathAuthority(){
        var s=state();var c=worker(s);var j=repair(s,c);c.workCargoDeath=proof(j);
        assertThrows(IllegalArgumentException.class,()->load(s));deceased(c);c.trip=UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,()->load(s));c.trip=null;assertEquals(c.workCargoDeath,load(s).civilian(c.id()).workCargoDeath());
    }
    @Test void everyProofFieldIsExactAndUnknownOrWrongTypedMetadataIsRejected(){
        var s=state();var c=worker(s);var j=repair(s,c);deceased(c);c.workCargoDeath=proof(j);var base=json(s);
        for(String field:List.of("kind","owner","supplier","item","count","cursor","dimension","x","y","z")){
            var changed=base.deepCopy();person(changed,c.id()).getAsJsonObject("workCargoDeath").remove(field);
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(changed.toString()),"Missing "+field);
        }
        var extra=base.deepCopy();person(extra,c.id()).getAsJsonObject("workCargoDeath").addProperty("itemCopy",1);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(extra.toString()));
        for(String field:List.of("count","cursor","x","y","z")){
            var changed=base.deepCopy();person(changed,c.id()).getAsJsonObject("workCargoDeath").addProperty(field,"1");
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(changed.toString()),"Wrong primitive "+field);
        }
        var fraction=base.deepCopy();person(fraction,c.id()).getAsJsonObject("workCargoDeath").addProperty("count",1.5);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(fraction.toString()));
    }
    @Test void savedOwnerMaterialCountAndCursorCannotBeRebound(){
        var s=state();var c=worker(s);var j=repair(s,c);deceased(c);c.workCargoDeath=proof(j);var base=json(s);
        for(var entry:Map.of("kind","DEVELOPMENT","owner",UUID.randomUUID().toString(),"supplier","f/0/0/workshop/1","item","minecraft:iron_door").entrySet()){
            var changed=base.deepCopy();person(changed,c.id()).getAsJsonObject("workCargoDeath").addProperty(entry.getKey(),entry.getValue());
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(changed.toString()),"Rebound "+entry.getKey());
        }
        for(String field:List.of("count","cursor")){
            var changed=base.deepCopy();person(changed,c.id()).getAsJsonObject("workCargoDeath").addProperty(field,field.equals("count")?2:0);
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(changed.toString()),"Rebound "+field);
        }
    }
    @Test void nativePoseIsFiniteBoundedAndKeepsItsExactDimensionIdentity(){
        var s=state();var c=worker(s);var j=repair(s,c);deceased(c);
        c.workCargoDeath=new ConfirmedWorkCargoDeath(WorkCargoKind.REPAIR,j.id.toString(),SOURCE,j.repairCargo.item(),1,2,"minecraft:overworld",-2_000_000,-64,2_000_000.75);
        assertEquals(c.workCargoDeath,load(s).civilian(c.id()).workCargoDeath());
        for(double bad:List.of(Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,-2_000_000.01,2_000_001.0))
            assertThrows(IllegalArgumentException.class,()->new ConfirmedWorkCargoDeath(WorkCargoKind.REPAIR,j.id.toString(),SOURCE,j.repairCargo.item(),1,2,"minecraft:overworld",bad,81,0));
        for(String bad:List.of("", "overworld", "Minecraft:overworld", "minecraft:over world"))
            assertThrows(IllegalArgumentException.class,()->new ConfirmedWorkCargoDeath(WorkCargoKind.REPAIR,j.id.toString(),SOURCE,j.repairCargo.item(),1,2,bad,0,81,0));
        assertThrows(IllegalArgumentException.class,()->new ConfirmedWorkCargoDeath(WorkCargoKind.REPAIR,j.id.toString(),SOURCE,j.repairCargo.item(),1,2,"minecraft:overworld",0,4096,0));
    }
}
