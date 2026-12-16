package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.*;
import com.huntersandgates.citylife.PremisesProof.Column;
import com.huntersandgates.citylife.PremisesProof.Counter;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.citylife.ImportedPremisesTest.*;

class PremisesProofTest {
    private record Unit(Site site,ImportedRoom room) {}
    private static Unit unit(String label,int y,int z) {
        var start = new Position(-1,y,z);
        var door = new Position(0,y,z);
        var end = new Position(1,y,z);
        var site = new Site("elm",label,FacilityKind.APARTMENT,"Elm "+label,door,List.of(start,door,end));
        var room = new ImportedRoom(end,new Position(4,y+2,z+2),door,new Position(2,y,z),new Position(3,y,z));
        return new Unit(site,room);
    }
    private static Map<Position,Column> columns(Site... sites) {
        var map = new LinkedHashMap<Position,Column>();
        for (Site site : sites) for (var p : site.route())
            map.put(p,new Column("stone",p.equals(site.entrance())?"oak_door":"air",p.x()==-1,false));
        return map;
    }
    private static PremisesProof proof(String key,Unit... units) {
        var rooms = new HashMap<Site,ImportedRoom>();
        for (var u : units) rooms.put(u.site(),u.room());
        var sites = Arrays.stream(units).map(Unit::site).toList();
        var index = new ImportedPremises(WORLD,"hg:fixture",key,0,0,sites);
        return new PremisesProof(index,columns(sites.toArray(Site[]::new)),rooms,Map.of());
    }

    @Test void associationRequiresItsOwnDistrictCounterAndContinuousPublicApproach() {
        var office = site(FacilityKind.ASSOCIATION);
        var index = district(office);
        var click = new Position(2,70,0);
        var counter = new Counter(click,"stone","lectern","air");
        var receipt = new PremisesProof(index,columns(office),Map.of(),Map.of(office,counter));
        var neighbor = new ImportedPremises(WORLD,"hg:fixture","west",0,0,List.of(office));
        var renamed = new Site("elm","1",FacilityKind.ASSOCIATION,"Elsewhere",DOOR,office.route());
        assertTrue(receipt.identifies(district(office),office,click));
        assertFalse(receipt.identifies(neighbor,office,click));
        assertFalse(receipt.identifies(index,renamed,click));
        assertFalse(receipt.identifies(index,office,END));
        assertFalse(index.institutionApproach(renamed,OPEN,FacilityKind.ASSOCIATION,0,0));
        assertFalse(index.institutionApproach(office,OPEN,FacilityKind.ASSOCIATION,1,0));
        assertFalse(index.institutionApproach(office,OPEN,FacilityKind.ASSOCIATION,0,1));
        var guild = site(FacilityKind.GUILD_HQ);
        assertFalse(district(guild).institutionApproach(guild,OPEN,FacilityKind.ASSOCIATION,0,0));

        var damage = new HashSet<Position>();
        Survey survey = new Survey() {
            public Step step(Position p) { return damage.contains(p) ? Step.BLOCKED : OPEN.step(p); }
            public boolean usable(Site site) {
                return receipt.matchesCounter(site,damage.contains(click)
                        ? new Counter(click,"stone","air","air") : counter);
            }
        };
        for (var cell : List.of(WALK,DOOR,END,click)) {
            assertTrue(index.institutionApproach(office,survey,FacilityKind.ASSOCIATION,0,0));
            damage.add(cell);
            assertFalse(index.institutionApproach(office,survey,FacilityKind.ASSOCIATION,0,0));
            damage.clear();
            assertTrue(index.institutionApproach(office,survey,FacilityKind.ASSOCIATION,0,0));
        }
    }

    @Test void dealershipRouteIsSpecificToOneDeskAndCannotRegisterAnotherBusiness() {
        var dealer = site(FacilityKind.DEALERSHIP);
        var index = district(dealer);
        var city = state();
        var desk = new Position(2,70,0);
        var receipt = new PremisesProof(index,columns(dealer),Map.of(),
                Map.of(dealer,new Counter(desk,"stone","lectern","air")));
        assertTrue(receipt.identifies(index,dealer,desk));
        assertFalse(receipt.identifies(index,dealer,END));
        assertFalse(receipt.identifies(index,site(FacilityKind.WORKSHOP),desk));
        assertTrue(index.institutionApproach(dealer,OPEN,FacilityKind.DEALERSHIP,0,0));
        assertFalse(index.institutionApproach(dealer,OPEN,FacilityKind.DEALERSHIP,0,1));
        assertFalse(index.institutionApproach(dealer,OPEN,FacilityKind.SHOP,0,0));
        var before = CityLifeCodec.encode(city);
        assertFalse(index.commission(city,ID,OPEN));
        assertEquals(before,CityLifeCodec.encode(city));
        city.registerFacility(ID,"DEALERSHIP",0,0,dealer.address());
        assertFalse(index.ready(city,ID,OPEN));
        assertFalse(index.atService(city,ID,OPEN,END,ACTOR,0));
    }

    @Test void workshopSurveyNeverCreatesOrActivatesAnotherBusiness() {
        var workshop = site(FacilityKind.WORKSHOP);
        var index = district(workshop);
        var city = state();
        var before = CityLifeCodec.encode(city);
        assertTrue(index.institutionApproach(workshop,OPEN,FacilityKind.WORKSHOP,0,0));
        assertFalse(index.institutionApproach(workshop,OPEN,FacilityKind.SHOP,0,0));
        assertFalse(index.institutionApproach(workshop,OPEN,FacilityKind.WORKSHOP,1,0));
        assertFalse(index.commission(city,ID,OPEN));
        assertNull(city.property(ID));
        assertNull(city.business(ID));
        assertEquals(before,CityLifeCodec.encode(city));
        city.registerFacility(ID,"WORKSHOP",0,0,workshop.address());
        assertFalse(index.ready(city,ID,OPEN));
        assertFalse(index.atService(city,ID,OPEN,END,ACTOR,0));
    }

    @Test void headquartersReceiptCannotBorrowAnAssociationDeskOrSkipItsDoor() {
        var hq = site(FacilityKind.GUILD_HQ);
        var index = district(hq);
        var click = new Position(2,70,0);
        var counter = new Counter(click,"stone","lectern","air");
        var proof = new PremisesProof(index,columns(hq),Map.of(),Map.of(hq,counter));
        assertTrue(proof.identifies(index,hq,click));
        assertFalse(proof.identifies(index,site(FacilityKind.ASSOCIATION),click));
        assertFalse(index.institutionApproach(hq,OPEN,FacilityKind.ASSOCIATION,0,0));
        assertFalse(index.institutionApproach(hq,OPEN,FacilityKind.GUILD_HQ,0,1));
        assertTrue(index.institutionApproach(hq,OPEN,FacilityKind.GUILD_HQ,0,0));
        var missingDoor = new Survey() {
            public Step step(Position p) { return p.equals(DOOR) ? Step.FLOOR : OPEN.step(p); }
            public boolean usable(Site site) { return true; }
        };
        assertFalse(index.institutionApproach(hq,missingDoor,FacilityKind.GUILD_HQ,0,0));
        var shop = site(FacilityKind.SHOP);
        assertFalse(district(shop).institutionApproach(shop,OPEN,FacilityKind.SHOP,0,0));
    }

    @Test void sameDistrictAndNeighboringDistrictsRejectIntersectingVolumes() {
        var a=unit("1",70,0);
        var b=unit("2",70,2);
        var c=unit("3",72,1);
        assertThrows(IllegalArgumentException.class,()->proof("a",a,b));
        var left=proof("a",a);
        for (var other : List.of(b,c,unit("4",70,0),unit("5",70,3))) {
            var right=proof("b",other);
            assertThrows(IllegalArgumentException.class,()->left.requireSeparate(right));
            assertThrows(IllegalArgumentException.class,()->right.requireSeparate(left));
        }
        // Distinct interiors can share a wall or a ceiling, including across district seams.
        assertDoesNotThrow(()->left.requireSeparate(proof("east",unit("2",70,4))));
        assertDoesNotThrow(()->left.requireSeparate(proof("above",unit("3",74,0))));
        assertThrows(IllegalArgumentException.class,()->left.requireSeparate(proof("a",unit("4",70,10))));
    }

    @Test void sharedThresholdDisallowedEvenWhenInteriorsAreSeparate() {
        var room = unit("1",70,0).room();
        var opposite = new ImportedRoom(new Position(-4,70,0),new Position(-1,72,2),DOOR,
                new Position(-2,70,0),new Position(-3,70,0));
        assertTrue(room.overlaps(opposite));
    }

    @Test void proofPinsRoomRouteMaterialElevationAndDistrictRegardlessOfMapOrder() {
        var a=unit("1",70,0);
        var original=proof("central",a);
        var reordered=columns(a.site());
        var index=district(a.site());
        var rooms=Map.of(a.site(),a.room());
        var copy = new PremisesProof(index,new LinkedHashMap<>(reordered).reversed(),rooms,Map.of());
        copy.verify(original.digest());
        assertThrows(IllegalArgumentException.class,()->proof("different",a).verify(original.digest()));
        var resized=new ImportedRoom(END,new Position(5,72,2),DOOR,a.room().foot(),a.room().head());
        assertThrows(IllegalArgumentException.class,()->proof("central",new Unit(a.site(),resized)).verify(original.digest()));
        for (var changed : List.of(new Column("dirt","air",false,false),new Column("stone","air",false,true),
                new Column("stone","torch",false,false))) {
            reordered.put(END,changed);
            assertThrows(IllegalArgumentException.class,()->new PremisesProof(index,reordered,rooms,Map.of())
                    .verify(original.digest()));
        }
        reordered.remove(END);
        assertThrows(IllegalArgumentException.class,()->new PremisesProof(index,reordered,rooms,Map.of()));
        assertThrows(IllegalArgumentException.class,()->new PremisesProof(index,columns(a.site()),Map.of(),Map.of()));
        copy.verify(original.digest());
    }

    @Test void publicPathsCanCoincideButConflictingSurfacesCannot() {
        var home=unit("1",70,0);
        var entrance=new Position(-1,70,-1);
        var shop=new Site("cafe","a",FacilityKind.SHOP,"Cafe",entrance,
                List.of(WALK,entrance,new Position(-1,70,-2)));
        var index=new ImportedPremises(WORLD,"hg:fixture","west",0,0,List.of(shop));
        var desk=Map.of(shop,new Counter(new Position(-1,70,-3),"stone","desk","air"));
        var surfaces=columns(shop);
        var first=proof("east",home);
        first.requireSeparate(new PremisesProof(index,surfaces,Map.of(),desk));
        surfaces.put(WALK,new Column("dirt","air",true,false));
        assertThrows(IllegalArgumentException.class,()->first.requireSeparate(
                new PremisesProof(index,surfaces,Map.of(),desk)));
    }

    @Test void routeThroughAnotherPrivateRoomIsRejectedEvenAwayFromItsServiceCell() {
        var home=unit("1",70,0);
        var other=new Site("elm","2",FacilityKind.SHOP,"Back office",new Position(3,70,1),
                List.of(new Position(3,70,0),new Position(3,70,1),new Position(3,70,2)));
        var desk=Map.of(other,new Counter(new Position(3,70,3),"stone","desk","air"));
        var shop=new PremisesProof(district(other),columns(other),Map.of(),desk);
        assertThrows(IllegalArgumentException.class,()->proof("east",home).requireSeparate(shop));
    }

    private static PremisesProof cafe(int y) {
        var door=new Position(0,y,-3);
        var shop=new Site("cup","1",FacilityKind.RESTAURANT,"Cup",door,
                List.of(new Position(-1,y,-3),door,new Position(1,y,-3)));
        var index=new ImportedPremises(WORLD,"hg:fixture","cafe"+y,0,0,List.of(shop));
        return new PremisesProof(index,columns(shop),Map.of(),
                Map.of(shop,new Counter(new Position(2,y,-3),"stone","desk","air")));
    }

    @Test void verticallyStackedCountersRequireSeparateFloorAndHeadroom() {
        var first=cafe(70);
        assertThrows(IllegalArgumentException.class,()->first.requireSeparate(cafe(71)));
        assertThrows(IllegalArgumentException.class,()->first.requireSeparate(cafe(72)));
        assertDoesNotThrow(()->first.requireSeparate(cafe(73)));
    }

    @Test void damagedFixturesCloseUntilExactRestorationWithoutResettingBusiness() {
        var shop=site(FacilityKind.RESTAURANT);
        var index=district(shop);
        var pos=new Position(2,70,0);
        var desk=new Counter(pos,"stone","oak","carpet");
        var proof=new PremisesProof(index,columns(shop),Map.of(),Map.of(shop,desk));
        class DeskSurvey implements Survey {
            Counter live=desk;
            public Step step(Position p){return OPEN.step(p);}
            public boolean usable(Site s){return proof.matchesCounter(s,live);}
        }
        var observed=new DeskSurvey();
        var state=state();
        assertTrue(index.commission(state,ID,observed));
        var save=CityLifeCodec.encode(state);
        for (var damage : Arrays.asList(null,new Counter(pos,"air","oak","carpet"),
                new Counter(pos,"stone","air","carpet"),new Counter(pos,"stone","oak","air"),
                new Counter(new Position(1,70,1),"stone","oak","carpet"))) {
            observed.live=damage;
            assertFalse(index.atService(state,ID,observed,END,ACTOR,1));
            assertFalse(index.commission(state,ID,observed));
            observed.live=desk;
            assertTrue(index.atService(state,ID,observed,END,ACTOR,1));
            assertEquals(save,CityLifeCodec.encode(state));
        }
        var swapped=new Counter(pos,"stone","spruce","carpet");
        assertThrows(IllegalArgumentException.class,()->new PremisesProof(index,columns(shop),Map.of(),
                Map.of(shop,swapped)).verify(proof.digest()));
    }
}
