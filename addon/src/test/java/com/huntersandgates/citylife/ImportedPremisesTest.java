package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Site;
import com.huntersandgates.citylife.ImportedPremises.Step;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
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
}
