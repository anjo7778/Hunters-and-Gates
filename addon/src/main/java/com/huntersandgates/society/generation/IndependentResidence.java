package com.huntersandgates.society.generation;

import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import java.util.UUID;
import java.util.function.Function;

/** Only called at the first successful independent vacancy registration, never on a sweep. */
final class IndependentResidence {
    enum Resident { LIVING, DEAD, UNKNOWN, RETIRED }

    private IndependentResidence() {}

    // The population owner proposes an identity. A partial save is never permission
    // to attach a new native profile to someone else's history.
    static boolean unclaimed(UUID id, LifeState life, CivicState civic) {
        if (id == null || life.person(id) != null || civic.registration(id) != null || civic.memorial(id) != null)
            return false;
        var dependent = life.families().dependent(id);
        return dependent == null || !dependent.hunterRegistered();
    }

    static boolean recordedLoss(UUID id, long cycle, LifeState life, CivicState civic) {
        var license = civic.registration(id);
        if (license != null && license.player()) return false;
        var person = life.person(id);
        if (person != null && person.dead() && person.lastCycle() <= cycle) return true;
        if (license == null || license.status() != CivicState.LicenseStatus.DECEASED) return false;
        var memorial = civic.memorial(id);
        return license.lastObservedCycle() <= cycle || (memorial != null && memorial.cycle() <= cycle);
    }

    static void register(CountryState state, UUID id, long cycle, Runnable reconcile,
                         Function<UUID, Resident> status) {
        if (cycle <= 0 || state.citizen(id) != null || state.citizenCount() >= CountryState.MAX_CITIZENS) return;

        // No unloaded entity, missing record, injury or retirement creates a vacancy.
        int countries = state.config().countryCount(), sites = state.config().regionalCities() + 1;
        int[][] reserved = new int[countries][sites], losses = new int[countries][sites];
        for (var citizen : state.citizens()) {
            if (citizen.player() || !state.country(citizen.residence()).policy().migrationAllowed()) continue;
            int country = citizen.residence(), city = citizen.city();
            switch (status.apply(citizen.id())) {
                case DEAD -> losses[country][city]++;
                // A country sweep may mark an absent profile inactive. Keep its place
                // without asserting that the Hunter is alive, present or available.
                case LIVING, UNKNOWN -> reserved[country][city]++;
                case RETIRED -> { }
            }
        }
        int[] selection = new int[countries];
        boolean depleted = false;
        for (var country : state.countries()) {
            int index = country.id();
            int best = -1;
            for (var site : country.cities()) {
                int city = site.id();
                // Only confirmed local losses beyond the reserved places need coverage.
                if (reserved[index][city] >= losses[index][city]) continue;
                if (best < 0 || reserved[index][city] < reserved[index][best]) best = city;
            }
            selection[index] = best;
            if (best >= 0) depleted = true; // Account for capital vacancies within the same batch.
        }
        if (!depleted) return;

        // The ordinary bridge owns stable nationality, availability and placement precedence.
        reconcile.run();
        var recruit = state.citizen(id);
        if (recruit == null || recruit.player() || recruit.guild() != null || !recruit.available()
                || !recruit.active() || recruit.physicalCountry() != -1 || recruit.lastMigrationCycle() != -1
                || recruit.residence() != recruit.nationality() || recruit.city() != 0) return;

        int country = recruit.residence();
        int best = selection[country];
        // Same registration transaction, before a default capital address can be published.
        // CountryState enforces policy and records the normal residence cooldown, never a trip.
        if (best > 0) state.migrate(id, country, best, cycle);
    }
}
