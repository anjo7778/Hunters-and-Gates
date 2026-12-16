package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Site;
import com.huntersandgates.citylife.ImportedPremises.Step;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportCodec;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ImportedPremisesTest {
    static final String WORLD = "a".repeat(64);
    static final UUID ACTOR = new UUID(1, 2);
    static final Position WALK = new Position(-1, 70, 0);
    static final Position DOOR = new Position(0, 70, 0);
    static final Position END = new Position(1, 70, 0);
    static final String ID = "hg:fixture/central/elm/u-1";
    static final Survey OPEN = new Survey() {
        public Step step(Position p) {
            if (p.equals(WALK)) return Step.LOWER_SIDEWALK;
            return p.equals(DOOR) ? Step.DOOR : Step.FLOOR;
        }
        public boolean usable(Site site) { return true; }
    };
    static Site site(FacilityKind kind) {
        return new Site("elm", "1", kind, "Elm 1", DOOR, List.of(WALK, DOOR, END));
    }
    static ImportedPremises district(Site... sites) {
        return new ImportedPremises(WORLD, "hg:fixture", "central", 0, 0, List.of(sites));
    }
    static CityLifeState state() {
        var state = new CityLifeState();
        assertTrue(state.bind(WORLD));
        return state;
    }
    @Test void publicSegmentKeepsTheForecourtAndStopsBeforeTheDesk() {
        var landing = new Position(-2,70,0);
        for (var kind : List.of(FacilityKind.ASSOCIATION,FacilityKind.WORKSHOP)) {
            var site = new Site("elm","1",kind,"Elm 1",DOOR,List.of(landing,WALK,DOOR,END));
            assertEquals(List.of(landing,WALK,DOOR),site.entranceRoute());
            assertEquals(END,site.destination());
            assertThrows(UnsupportedOperationException.class,() -> site.entranceRoute().add(END));
        }
    }
    @Test void servicesSurviveReloadWithoutRefillingBusinessesOrChangingExistingCapital() throws Exception {
        for (var kind : List.of(FacilityKind.SHOP, FacilityKind.RESTAURANT, FacilityKind.HOSPITAL,
                FacilityKind.ASSOCIATION, FacilityKind.GUILD_HQ, FacilityKind.HOUSE, FacilityKind.HOTEL)) {
            var index = district(site(kind));
            var state = state();
            assertTrue(index.commission(state, ID, OPEN));
            assertEquals(0, state.households().size());
            assertEquals(CityLifeState.BUSINESS.contains(kind.name()), state.business(ID) != null);
            assertEquals(!kind.residential(), index.atService(state, ID, OPEN, END, ACTOR, 0));
            assertFalse(index.atService(state, ID, OPEN, DOOR, ACTOR, 0));
            String json = index.encode();
            String receipt = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(json.getBytes(StandardCharsets.UTF_8)));
            assertThrows(IllegalArgumentException.class, () -> ImportedPremises.reopen(json.replace("Elm", "Oak"), receipt));
            var restored = ImportedPremises.reopen(json, receipt);
            String save = CityLifeCodec.encode(state);
            var reopened = CityLifeCodec.decode(save);
            assertTrue(restored.commission(reopened, ID, OPEN));
            assertEquals(save, CityLifeCodec.encode(reopened));
            assertEquals(reopened.initialCapital(), reopened.totalGold());
        }
    }
    @Test void incompleteRoutesAndClosedDesksDoNotAdvertiseOrEraseTheDeed() {
        var index = district(site(FacilityKind.SHOP));
        for (Position bad : List.of(WALK, DOOR, END, new Position(22, 70, 0))) {
            Survey blocked = new Survey() {
                public Step step(Position p) { return bad.equals(p) ? Step.BLOCKED : OPEN.step(p); }
                public boolean usable(Site site) { return site.route().contains(bad); }
            };
            var state = state();
            long before = state.changes();
            assertFalse(index.commission(state, ID, blocked));
            assertEquals(before, state.changes());
            assertTrue(index.commission(state, ID, OPEN));
            var property = state.property(ID);
            assertFalse(index.ready(state, ID, blocked));
            assertFalse(index.atService(state, ID, blocked, END, ACTOR, 1));
            assertSame(property, state.property(ID));
            assertTrue(index.ready(state, ID, OPEN));
        }
    }
    @Test void rejectsGapsReusedDoorsAsDestinationsAndDifferentWorlds() {
        var shop = site(FacilityKind.SHOP);
        assertThrows(IllegalArgumentException.class, () -> district(shop, shop));
        assertThrows(IllegalArgumentException.class, () -> new Site("elm", "2", FacilityKind.SHOP,
                "Elm 2", DOOR, List.of(WALK, DOOR, new Position(2, 70, 0))));
        var other = new Site("elm", "2", FacilityKind.HOUSE, "Elm 2", DOOR,
                List.of(WALK, DOOR, END, new Position(2, 70, 0)));
        assertThrows(IllegalArgumentException.class, () -> district(shop, other));
        var state = new CityLifeState();
        assertFalse(district(shop).commission(state, ID, OPEN));
        state.bind("b".repeat(64));
        assertFalse(district(shop).commission(state, ID, OPEN));
        assertTrue(state.properties().isEmpty());
        var steep = new Site("elm", "1", FacilityKind.SHOP, "Elm 1", DOOR,
                List.of(WALK, DOOR, new Position(1, 71, 0)));
        assertFalse(district(steep).commission(state(), ID, OPEN));
    }

    @Test void tenancyIsExclusiveUntilTheSavedExpiryAndDoesNotCoverTheNextUnit() {
        var one = site(FacilityKind.APARTMENT);
        var two = new Site("elm", "2", FacilityKind.APARTMENT, "Elm 2", DOOR,
                List.of(WALK, DOOR, new Position(0, 70, 1)));
        var index = district(one, two);
        var state = state();
        state.registerFacility("public", "ASSOCIATION", 0, 0, "Civic");
        for (var id : index.sites().keySet()) assertTrue(index.commission(state, id, OPEN));
        // Existing tenancy in the save. Settlement is owned by CityLifeService.
        var deed = state.property(ID);
        deed.renter = ACTOR;
        deed.rentalUntil = 12;
        var loaded = CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(index.atService(loaded, ID, OPEN, END, ACTOR, 11));
        assertFalse(index.atService(loaded, ID, OPEN, END, new UUID(3, 4), 11));
        assertFalse(index.atService(loaded, ID, OPEN, END, ACTOR, 12));
        assertFalse(index.atService(loaded, "hg:fixture/central/elm/u-2", OPEN, two.destination(), ACTOR, 11));
        assertFalse(index.atService(loaded, ID, OPEN, DOOR, ACTOR, 11));
    }

    @Test void aChangedIdentityOrUnloadedColumnCannotAdvertiseAnExistingCounter() {
        var state = state();
        var index = district(site(FacilityKind.SHOP));
        assertTrue(index.commission(state, ID, OPEN));
        var moved = district(new Site("elm", "1", FacilityKind.SHOP, "Renamed", DOOR, List.of(WALK, DOOR, END)));
        assertFalse(moved.commission(state, ID, OPEN));
        assertFalse(moved.ready(state, ID, OPEN));
        assertFalse(index.ready(state, ID, null));
        assertFalse(index.ready(state, ID, new Survey() {
            public Step step(Position cell) { return null; }
            public boolean usable(Site site) { fail("Do not inspect an unloaded room"); return false; }
        }));
        assertEquals("Elm 1", state.property(ID).address());
    }

    @Test void apartmentsShareALobbyWithoutCreatingAnEntireHouseholdBlockPerUnit() {
        var one = site(FacilityKind.APARTMENT);
        var two = new Site("elm", "2", FacilityKind.APARTMENT, "Elm 2", DOOR,
                List.of(WALK, DOOR, new Position(0, 70, 1)));
        var index = district(one, two);
        var state = state();
        assertFalse(index.commission(state, ID, OPEN));
        state.registerFacility("public", "ASSOCIATION", 0, 0, "Civic");
        for (var id : index.sites().keySet()) {
            assertTrue(index.commission(state, id, OPEN));
            assertTrue(state.property(id).listed());
            assertFalse(state.property(id).mayEnter(ACTOR, 0));
        }
        assertEquals(3, state.properties().size());
        assertTrue(state.civilians().isEmpty());
        assertTrue(state.households().isEmpty());
        assertTrue(district(two, one).ready(CityLifeCodec.decode(CityLifeCodec.encode(state)), ID, OPEN));
        assertFalse(district(site(FacilityKind.HOUSE)).commission(state, ID, OPEN));
    }

    private static final Position COUNTER = new Position(2,70,0);
    private static final Survey SHOP_OPEN = new Survey() {
        public Step step(Position p) { return OPEN.step(p); }
        public Position counter(Site site) { return COUNTER; }
        public boolean usable(Site site) { return true; }
    };
    private static UUID staff(CityLifeState state) {
        assertTrue(state.registerFacility("housing/elm/1","APARTMENT",0,0,"Elm apartments"));
        var clerk = state.civilians().stream().filter(c -> c.job() == CityLifeState.Job.CLERK).findFirst().orElseThrow();
        assertTrue(state.employ(clerk.id(),ID));
        clerk.location = ID;
        clerk.routine = CityLifeState.Routine.WORKING;
        return clerk.id();
    }
    @Test void marketAdviceNeedsAWorkingClerkAndLiveBodyAgainAfterReload() {
        var district = district(site(FacilityKind.SHOP));
        var state = state();
        assertTrue(district.commission(state,ID,SHOP_OPEN));
        assertFalse(district.staffedShop(state,ID,SHOP_OPEN,COUNTER,END,ACTOR,1,c -> true));
        var clerk = staff(state);
        String before = CityLifeCodec.encode(state);
        assertTrue(district.staffedShop(state,ID,SHOP_OPEN,COUNTER,END,ACTOR,1,c -> clerk.equals(c.id())));
        assertEquals(before,CityLifeCodec.encode(state));
        var reopened = CityLifeCodec.decode(before);
        assertFalse(district.staffedShop(reopened,ID,SHOP_OPEN,COUNTER,END,ACTOR,2,c -> false));
        assertTrue(district.staffedShop(reopened,ID,SHOP_OPEN,COUNTER,END,ACTOR,2,c -> clerk.equals(c.id())));
        assertEquals(before,CityLifeCodec.encode(reopened));
        reopened.civilian(clerk).routine = CityLifeState.Routine.COMMUTING;
        assertFalse(district.staffedShop(reopened,ID,SHOP_OPEN,COUNTER,END,ACTOR,2,c -> true));
    }
    @Test void wrongVisitorUnreachableCounterAndClosureHaveNoMarketAdvice() {
        var district = district(site(FacilityKind.SHOP));
        var state = state();
        assertTrue(district.commission(state,ID,SHOP_OPEN));
        var clerk = staff(state);
        var unavailable = new Survey() {
            public Step step(Position p) { return OPEN.step(p); }
            public Position counter(Site site) { return COUNTER; }
            public boolean usable(Site site) { return false; }
        };
        String before = CityLifeCodec.encode(state);
        assertFalse(district.staffedShop(state,ID,SHOP_OPEN,COUNTER,END,clerk,1,c -> true));
        assertFalse(district.staffedShop(state,ID,SHOP_OPEN,COUNTER,DOOR,ACTOR,1,c -> true));
        assertFalse(district.staffedShop(state,ID,SHOP_OPEN,END,END,ACTOR,1,c -> true));
        assertFalse(district.staffedShop(state,ID,OPEN,COUNTER,END,ACTOR,1,c -> true));
        assertFalse(district.staffedShop(state,ID,unavailable,COUNTER,END,ACTOR,1,c -> true));
        assertEquals(before,CityLifeCodec.encode(state));
        state.property(ID).locked = true;
        assertFalse(district.staffedShop(state,ID,SHOP_OPEN,COUNTER,END,ACTOR,1,c -> true));
        state.property(ID).guests.add(ACTOR);
        assertTrue(state.property(ID).mayEnter(ACTOR,1));
        assertFalse(district.staffedShop(state,ID,SHOP_OPEN,COUNTER,END,ACTOR,1,c -> true));
    }

    @Test void importedShiftRetainsOnlyAnObservedAssignedClerkOnTheDeskFloor() {
        var shop = district(site(FacilityKind.SHOP));
        var state = state();
        assertTrue(shop.commission(state,ID,SHOP_OPEN));
        UUID id = staff(state);
        var clerk = state.civilian(id);
        var here = new ImportedPremises.ClerkView(id,clerk.health(),3.5,70,0.5);
        var before = CityLifeCodec.encode(state);
        assertTrue(shop.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,here));
        assertFalse(shop.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,null));
        for (var wrong : List.of(
                new ImportedPremises.ClerkView(ACTOR,clerk.health(),3.5,70,0.5),
                new ImportedPremises.ClerkView(id,clerk.health()-1,3.5,70,0.5),
                new ImportedPremises.ClerkView(id,clerk.health(),3.5,71,0.5),
                new ImportedPremises.ClerkView(id,clerk.health(),5.01,70,0.5),
                new ImportedPremises.ClerkView(id,clerk.health(),Double.NaN,70,0.5)))
            assertFalse(shop.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,wrong));
        assertEquals(before,CityLifeCodec.encode(state));
        clerk.destination = clerk.home();
        assertFalse(shop.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,here));
        clerk.destination = "";
        clerk.trip = new UUID(9,1);
        assertFalse(shop.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,here));
        clerk.trip = null;
        clerk.location = clerk.home();
        assertFalse(shop.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,here));
        clerk.location = ID;
        assertTrue(state.business(ID).employees.remove(id));
        assertFalse(shop.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,here));
    }

    @Test void reopenNeedsCurrentEmployeeAndMatchingOpenCounter() {
        var shop = district(site(FacilityKind.SHOP));
        var state = state();
        assertTrue(shop.commission(state,ID,SHOP_OPEN));
        UUID id = staff(state);
        var original = state.civilian(id);
        original.position = new Position(3,70,0);
        var save = CityLifeCodec.encode(state);
        var reopened = CityLifeCodec.decode(save);
        var clerk = reopened.civilian(id);
        assertNotSame(original,clerk);
        assertFalse(shop.retainsShopClerk(reopened,ID,SHOP_OPEN,COUNTER,clerk,null));
        var now = new ImportedPremises.ClerkView(id,clerk.health(),3.5,70,0.5);
        assertFalse(shop.retainsShopClerk(reopened,ID,SHOP_OPEN,COUNTER,original,now));
        assertFalse(shop.retainsShopClerk(reopened,ID,OPEN,COUNTER,clerk,now));
        assertFalse(shop.retainsShopClerk(reopened,ID,SHOP_OPEN,END,clerk,now));
        assertTrue(shop.retainsShopClerk(reopened,ID,SHOP_OPEN,COUNTER,clerk,now));
        assertEquals(save, CityLifeCodec.encode(reopened));
        reopened.property(ID).locked = true;
        assertFalse(shop.retainsShopClerk(reopened,ID,SHOP_OPEN,COUNTER,clerk,now));
        reopened.property(ID).locked = false;
        reopened.recordRepair(new CityLifeState.RepairJob(new UUID(9,2),ID,
                List.of(new CityLifeState.RepairBlock(COUNTER,"minecraft:stone",java.util.Map.of())),1));
        assertFalse(shop.retainsShopClerk(reopened,ID,SHOP_OPEN,COUNTER,clerk,now));
        assertFalse(shop.staffedShop(reopened,ID,SHOP_OPEN,COUNTER,END,ACTOR,1,c -> true));
    }

    @Test void publicShopCannotShareACounterOrUseAnotherDistrictReview() {
        var state = state();
        var site = site(FacilityKind.SHOP);
        var shop = district(site);
        assertTrue(shop.commission(state,ID,SHOP_OPEN));
        var clerk = state.civilian(staff(state));
        var here = new ImportedPremises.ClerkView(clerk.id(),clerk.health(),3.5,70,0.5);
        var other = new Site("oak","2",FacilityKind.SHOP,"Oak 2",new Position(10,70,0),
                List.of(new Position(9,70,0),new Position(10,70,0),new Position(11,70,0)));
        var both = district(site,other);
        assertFalse(both.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,here));
        var stale = new Survey() {
            public boolean accepts(ImportedPremises candidate) { return candidate == both; }
            public Step step(Position p) { return OPEN.step(p); }
            public Position counter(Site s) { return COUNTER; }
            public boolean usable(Site s) { return true; }
        };
        assertFalse(shop.retainsShopClerk(state,ID,stale,COUNTER,clerk,here));
        assertTrue(shop.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,here));
    }

    private static CivilianShifts basicShift(long solar) {
        return CivilianShifts.basic(com.huntersandgates.evolution.time.CalendarPosition.fromNativeDayTime(solar));
    }

    @Test void onlyAnArrivedAndSettledAssignmentCanServeTheReviewedCounterAcrossReload() throws Exception {
        var shop = district(site(FacilityKind.SHOP));
        var state = state();
        assertTrue(shop.commission(state,ID,SHOP_OPEN));
        assertTrue(state.registerFacility("home/1","APARTMENT",0,0,"Home"));
        var clerk = state.civilians().stream().filter(c -> c.job() == CityLifeState.Job.CLERK).findFirst().orElseThrow();
        assertTrue(state.employ(clerk.id(),ID));
        var day = basicShift(6*24_000L);
        long slot = com.huntersandgates.integration.WorldClockDomains.routines(12000,6*24_000L).pollSlot();
        assertTrue(day.working(clerk,0));
        assertFalse(day.attending(clerk,slot));
        assertNull(shop.shopWorkplace(state,ID,SHOP_OPEN,clerk));

        // A controlled ticket exercises existing arrival reconciliation. No production service is registered.
        var trips = new TransportState();
        var actor = new TransportState.Actor(TransportState.ActorKind.CIVILIAN,clerk.id());
        var leg = new TransportState.Route("fixture",clerk.home(),ID,TransportState.Mode.BUS,
                0,125,6,3,1,TransportState.ServiceStatus.READY,"fixture",List.of("edge/0"));
        trips.register(leg);
        clerk.lastRoutineSlot = slot;
        day.beginCommute(clerk);
        clerk.destination = ID;
        var ticket = trips.book(new UUID(91,17),actor,TransportState.Purpose.COMMUTE,List.of(leg),2,"");
        assertTrue(state.spendCivilian(clerk.id(),ticket.paid()));
        clerk.trip = ticket.id();
        trips.advanceOffscreen(ticket.id(),3);
        CivilianEmployment.reconcile(state,clerk,trips.trip(ticket.id()));
        assertEquals(clerk.home(),clerk.location());
        assertFalse(day.settle(state,clerk,3,false));
        assertFalse(day.attending(clerk,slot));
        assertNull(shop.shopWorkplace(state,ID,SHOP_OPEN,clerk));
        var bytes = new java.io.ByteArrayOutputStream();
        net.minecraft.nbt.NbtIo.write(TransportCodec.encode(trips),new java.io.DataOutputStream(bytes));
        trips = TransportCodec.decode(net.minecraft.nbt.NbtIo.read(
                new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray()))));
        state = CityLifeCodec.decode(CityLifeCodec.encode(state));
        clerk = state.civilian(actor.id());
        trips.advanceOffscreen(ticket.id(),5);
        assertEquals(TransportState.Status.ARRIVED,trips.trip(ticket.id()).status());
        assertFalse(day.attending(clerk,slot));
        CivilianEmployment.reconcile(state,clerk,trips.trip(ticket.id()));
        assertEquals(ID,clerk.location());
        assertNull(clerk.position());
        assertFalse(day.attending(clerk,slot));
        assertTrue(day.settle(state,clerk,5,false));
        assertTrue(day.attending(clerk,slot));
        assertEquals(COUNTER,shop.shopWorkplace(state,ID,SHOP_OPEN,clerk));
        assertFalse(shop.retainsShopClerk(state,ID,SHOP_OPEN,COUNTER,clerk,null));
        var saved = CityLifeCodec.encode(state);
        var previous = clerk;
        state = CityLifeCodec.decode(saved);
        clerk = state.civilian(actor.id());
        CivilianEmployment.reconcile(state,clerk,trips.trip(ticket.id()));
        assertFalse(day.settle(state,clerk,6,false));
        assertTrue(day.attending(clerk,slot));
        assertFalse(day.attending(clerk,slot+1));
        assertFalse(basicShift(6*24_000L+12000).attending(clerk,slot));
        assertFalse(basicShift(7*24_000L).attending(clerk,slot));
        assertFalse(CivilianShifts.SUSPENDED.attending(clerk,slot));
        assertFalse(CivilianShifts.LEGACY.attending(clerk,slot));
        assertNull(shop.shopWorkplace(state,ID,SHOP_OPEN,previous));
        assertNull(shop.shopWorkplace(state,ID,OPEN,clerk));
        assertEquals(COUNTER,shop.shopWorkplace(state,ID,SHOP_OPEN,clerk));
        assertEquals(saved,CityLifeCodec.encode(state));
        assertEquals(state.initialCapital(),state.totalGold()+trips.revenue(0));
        state.property(ID).locked = true;
        assertNull(shop.shopWorkplace(state,ID,SHOP_OPEN,clerk));
        state.property(ID).locked = false;
        assertEquals(COUNTER,shop.shopWorkplace(state,ID,SHOP_OPEN,clerk));
        assertTrue(state.registerFacility("other/shop","SHOP",0,0,"Other"));
        assertTrue(state.business(ID).employees.remove(clerk.id()));
        clerk.workplace = "";
        assertTrue(state.employ(clerk.id(),"other/shop"));
        assertFalse(day.attending(clerk,slot));
        assertNull(shop.shopWorkplace(state,ID,SHOP_OPEN,clerk));
        var moved = CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertNull(shop.shopWorkplace(moved,ID,SHOP_OPEN,moved.civilian(actor.id())));
    }

    @Test void shiftEvidenceRequiresAnOpenWatchAndNoOutstandingRecoveryOrJourney() {
        var shop = district(site(FacilityKind.SHOP));
        var state = state();
        assertTrue(shop.commission(state,ID,SHOP_OPEN));
        var clerk = state.civilian(staff(state));
        var day = basicShift(6*24_000L);
        clerk.lastRoutineSlot = 7;
        assertFalse(day.attending(clerk,7));
        var business = state.business(ID);
        state.publicFunds.merge(0,business.cash,Long::sum);
        business.cash = 0;
        assertFalse(day.settle(state,clerk,5,false));
        assertEquals(0,business.totalWages);
        assertTrue(day.attending(clerk,7));
        clerk.recoveryUntil = 9;
        assertFalse(day.attending(clerk,7));
        clerk.recoveryUntil = -1;
        clerk.destination = clerk.home();
        assertFalse(day.attending(clerk,7));
        clerk.destination = "";
        clerk.trip = new UUID(3,4);
        assertFalse(day.attending(clerk,7));
        clerk.trip = null;
        clerk.commuteShiftDay = 6L;
        assertFalse(day.attending(clerk,7));
    }
}
