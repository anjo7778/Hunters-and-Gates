package com.huntersandgates.society.generation;

import com.huntersandgates.country.CountryState;
import java.util.UUID;
import java.util.function.Function;

/** Only called at the first successful independent vacancy registration, never on a sweep. */
final class IndependentResidence {
    enum Resident { LIVING, DEAD, UNKNOWN }

    private IndependentResidence() {}

    static void register(CountryState state, UUID id, long cycle, Runnable reconcile,
                         Function<UUID, Resident> status) {
        if (cycle <= 0 || state.citizen(id) != null || state.citizenCount() >= CountryState.MAX_CITIZENS) return;

        // No unloaded entity, missing record, injury or retirement creates a vacancy.
        int countries = state.config().countryCount(), sites = state.config().regionalCities() + 1;
        int[][] living = new int[countries][sites], losses = new int[countries][sites];
        for (var citizen : state.citizens()) {
            if (citizen.player() || !state.country(citizen.residence()).policy().migrationAllowed()) continue;
            int country = citizen.residence(), city = citizen.city();
            switch (status.apply(citizen.id())) {
                case DEAD -> losses[country][city]++;
                case LIVING -> living[country][city]++;
                case UNKNOWN -> { }
            }
        }
        int[] selection = new int[countries];
        boolean depleted = false;
        for (var country : state.countries()) {
            int index = country.id();
            int best = -1;
            for (var site : country.cities()) {
                int city = site.id();
                // Bound recovery by confirmed local losses. Busy living residents count too.
                if (living[index][city] >= losses[index][city]) continue;
                if (best < 0 || living[index][city] < living[index][best]) best = city;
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
