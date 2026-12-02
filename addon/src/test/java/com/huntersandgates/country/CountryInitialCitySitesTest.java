package com.huntersandgates.country;

import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountryModel.Policy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class CountryInitialCitySitesTest {
    private static final long SEED = 72623;
    private static final CountryConfig CONFIG = new CountryConfig(3, 4096, 2);

    @Test
    void validationCanonicalizesACompleteCoordinateOnlyProposalWithoutMutationOrConsumption() {
        var state = pristine(); var before = state.save();
        var proposed = new ArrayList<>(shifted(state.countries())); Collections.reverse(proposed);
        var checked = state.validateInitialCitySites(proposed);
        assertEquals(shifted(state.countries()), checked);
        assertEquals(checked, state.validateInitialCitySites(proposed), "Repeated validation is read-only");
        assertEquals(before, state.save()); assertEquals(0, state.changes()); assertEquals(0, state.revision());
        assertThrows(UnsupportedOperationException.class, checked::clear);
        proposed.clear();
        assertEquals(CONFIG.countryCount(), checked.size(), "Validation returns an immutable snapshot of the proposal");
        assertTrue(state.applyInitialCitySites(checked), "Validation itself must not consume initial placement eligibility");
    }

    @Test
    void validBatchMovesEverySiteAtomicallyWithOneRevisionAndPreservedMetadata() {
        var state = pristine(); var before = state.countries();
        var proposed = shifted(before);
        assertTrue(state.applyInitialCitySites(proposed));
        assertEquals(proposed, state.countries()); assertEquals(1, state.revision()); assertEquals(1, state.changes());
        assertEquals(SEED, state.seed()); assertEquals(CONFIG, state.config()); assertEquals(0, state.citizenCount());
        assertTrue(state.guildCountries().isEmpty()); assertEquals(-1, state.completedCycle());
        for (int id = 0; id < before.size(); id++) {
            Country original = before.get(id), selected = state.country(id);
            assertEquals(original.id(), selected.id()); assertEquals(original.name(), selected.name());
            assertEquals(original.government(), selected.government()); assertEquals(original.association(), selected.association());
            assertEquals(original.bounds(), selected.bounds()); assertEquals(original.policy(), selected.policy());
            for (int cityId = 0; cityId < original.cities().size(); cityId++) {
                City old = original.cities().get(cityId), moved = selected.cities().get(cityId);
                assertEquals(new City(old.id(), old.name(), old.x() + 16, old.z() - 16, old.radius(), old.capital()), moved);
            }
        }
        assertRejectedWithoutMutation(state, proposed, IllegalStateException.class);
    }

    @Test
    void unchangedApplyConsumesOneShotEligibilityWithoutInventingARevision() {
        var state = pristine(); var before = state.save();
        var reverse = new ArrayList<>(state.countries()); Collections.reverse(reverse);
        assertFalse(state.applyInitialCitySites(reverse));
        assertEquals(before, state.save()); assertEquals(0, state.revision()); assertEquals(0, state.changes());
        assertRejectedWithoutMutation(state, state.countries(), IllegalStateException.class);
        assertRejectedWithoutMutation(state, shifted(state.countries()), IllegalStateException.class);
    }

    @Test
    void countryIdentityNamesGovernmentAssociationBoundsAndPolicyCannotChange() {
        List<UnaryOperator<Country>> invalidEdits = List.of(
                country -> new Country(31, country.name(), country.government(), country.association(), country.bounds(), country.cities(), country.policy()),
                country -> new Country(country.id(), country.name() + " Changed", country.government(), country.association(), country.bounds(), country.cities(), country.policy()),
                country -> new Country(country.id(), country.name(), "Different Council", country.association(), country.bounds(), country.cities(), country.policy()),
                country -> new Country(country.id(), country.name(), country.government(), "Different Association", country.bounds(), country.cities(), country.policy()),
                country -> new Country(country.id(), country.name(), country.government(), country.association(),
                        new Bounds(country.bounds().minX() + 1, country.bounds().minZ(), country.bounds().maxX() + 1, country.bounds().maxZ()),
                        country.cities(), country.policy()),
                country -> new Country(country.id(), country.name(), country.government(), country.association(), country.bounds(), country.cities(),
                        new Policy(CountryModel.BorderPolicy.RESIDENTS, false, false))
        );
        for (var edit : invalidEdits) {
            var state = pristine(); var proposed = new ArrayList<>(shifted(state.countries()));
            proposed.set(0, edit.apply(proposed.getFirst()));
            assertRejectedWithoutMutation(state, proposed, IllegalArgumentException.class);
            assertTrue(state.applyInitialCitySites(shifted(state.countries())), "Rejected metadata must not consume eligibility");
        }
    }

    @Test
    void countryAndCityCountsMustRemainCompleteWithNoDuplicateOrMissingCountryIds() {
        var state = pristine();
        var missingCountry = new ArrayList<>(state.countries()); missingCountry.removeLast();
        assertRejectedWithoutMutation(state, missingCountry, IllegalArgumentException.class);
        var duplicate = new ArrayList<>(state.countries()); duplicate.set(1, duplicate.getFirst());
        assertRejectedWithoutMutation(state, duplicate, IllegalArgumentException.class);
        var missingCity = new ArrayList<>(state.countries()); Country first = missingCity.getFirst();
        missingCity.set(0, new Country(first.id(), first.name(), first.government(), first.association(), first.bounds(),
                first.cities().subList(0, first.cities().size() - 1), first.policy()));
        assertRejectedWithoutMutation(state, missingCity, IllegalArgumentException.class);
        assertTrue(state.applyInitialCitySites(shifted(state.countries())));
    }

    @Test
    void cityNamesRadiusIdentityAndCapitalClassificationArePreserved() {
        for (boolean rename : new boolean[]{true, false}) {
            var state = pristine(); var proposed = new ArrayList<>(shifted(state.countries()));
            Country first = proposed.getFirst(); City city = first.cities().getFirst();
            proposed.set(0, first.withSite(new City(city.id(), rename ? city.name() + " Changed" : city.name(),
                    city.x(), city.z(), rename ? city.radius() : city.radius() + 16, city.capital())));
            assertRejectedWithoutMutation(state, proposed, IllegalArgumentException.class);
        }
        var state = pristine(); var before = state.save(); Country country = state.country(0); City capital = country.cities().getFirst();
        assertThrows(IllegalArgumentException.class, () -> new City(0, capital.name(), capital.x(), capital.z(), capital.radius(), false));
        assertThrows(IllegalArgumentException.class, () -> new City(1, capital.name(), capital.x(), capital.z(), capital.radius(), true));
        var wrongId = new ArrayList<>(country.cities()); City regional = wrongId.get(1);
        wrongId.set(1, new City(2, regional.name(), regional.x(), regional.z(), regional.radius(), false));
        assertThrows(IllegalArgumentException.class, () -> new Country(country.id(), country.name(), country.government(),
                country.association(), country.bounds(), wrongId, country.policy()), "The model rejects an invalid city ID before a batch can be supplied");
        assertEquals(before, state.save()); assertEquals(0, state.changes());
    }

    @Test
    void invalidLaterCountryCannotPartiallyCommitEarlierValidMoves() {
        var state = pristine(); var before = state.save(); var proposed = new ArrayList<>(shifted(state.countries()));
        Country last = proposed.getLast();
        proposed.set(proposed.size() - 1, new Country(last.id(), last.name() + " Changed", last.government(),
                last.association(), last.bounds(), last.cities(), last.policy()));
        assertRejectedWithoutMutation(state, proposed, IllegalArgumentException.class);
        assertEquals(before, state.save());
        assertNotEquals(proposed.getFirst(), state.country(0), "The valid prefix must not be applied before the invalid final country is checked");
        assertTrue(state.applyInitialCitySites(shifted(state.countries())));
        assertEquals(1, state.revision()); assertEquals(1, state.changes());
    }

    @Test
    void anyPriorRegionalActivityRejectsInitialPlacementEvenWhenPolicyRevisionIsZero() {
        List<Consumer<CountryState>> activities = List.of(
                state -> {
                    City city = state.country(0).cities().getFirst();
                    state.enroll(new UUID(1, 1), true, "existing", city.x(), city.z(), true, null, 0);
                },
                state -> state.registerGuild(new UUID(2, 2), 0),
                state -> state.advance(0, 1, Long.MAX_VALUE),
                state -> state.recordResponse(new UUID(3, 3), 0, 1, 0, true),
                state -> {
                    Country country = state.country(0);
                    state.edit(0, country.name(), country.cities().getFirst().name(), new Policy(CountryModel.BorderPolicy.ALLIES, true, true));
                },
                state -> {
                    City city = state.country(0).cities().getFirst();
                    state.relocateSite(0, new City(city.id(), city.name(), city.x() + 16, city.z(), city.radius(), city.capital()));
                }
        );
        for (var activity : activities) {
            var state = pristine(); activity.accept(state);
            assertTrue(state.changes() > 0);
            assertRejectedWithoutMutation(state, shifted(state.countries()), IllegalStateException.class);
        }
    }

    @Test
    void restoreNeverRecreatesInitialPlacementEligibilityForEmptyOrActiveCheckpoints() {
        var empty = CountryState.restore(pristine().save());
        assertEquals(0, empty.revision()); assertEquals(0, empty.changes()); assertEquals(0, empty.citizenCount());
        assertRejectedWithoutMutation(empty, shifted(empty.countries()), IllegalStateException.class);

        var used = pristine(); City city = used.country(0).cities().getFirst();
        used.enroll(new UUID(9, 1), true, "saved citizen", city.x(), city.z(), true, null, 0);
        used.registerGuild(new UUID(9, 2), 0); used.advance(0, 1, Long.MAX_VALUE);
        used.recordResponse(new UUID(9, 3), 0, 1, 0, true);
        var restored = CountryState.restore(used.save());
        assertEquals(0, restored.revision()); assertEquals(0, restored.changes(), "Dirty tracking legitimately resets after loading");
        assertEquals(used.save(), restored.save()); assertEquals(1, restored.citizenCount());
        assertEquals(CountryModel.generate(SEED, CONFIG), restored.countries(), "Unmoved geometry alone does not make a checkpoint fresh");
        assertRejectedWithoutMutation(restored, shifted(restored.countries()), IllegalStateException.class);
    }

    private static CountryState pristine() { return new CountryState(SEED, CONFIG); }

    private static List<Country> shifted(List<Country> countries) {
        return countries.stream().map(country -> {
            var cities = country.cities().stream().map(city -> new City(city.id(), city.name(), city.x() + 16,
                    city.z() - 16, city.radius(), city.capital())).toList();
            return new Country(country.id(), country.name(), country.government(), country.association(), country.bounds(), cities, country.policy());
        }).toList();
    }

    private static void assertRejectedWithoutMutation(CountryState state, List<Country> proposal, Class<? extends RuntimeException> expected) {
        var before = state.save(); long changes = state.changes();
        assertThrows(expected, () -> state.validateInitialCitySites(proposal));
        assertEquals(before, state.save()); assertEquals(changes, state.changes());
        assertThrows(expected, () -> state.applyInitialCitySites(proposal));
        assertEquals(before, state.save()); assertEquals(changes, state.changes());
    }
}
