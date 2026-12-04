package com.huntersandgates.worldgen;

import com.huntersandgates.country.LivingNationsPlan;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Explicit, bounded read-only adapter to the existing native base-height
 * authority. No lifecycle hooks, chunk requests or storage writes. The source
 * is raw noise-generation height, not the later original-CARVERS snapshot.
 */
public final class LivingDistrictNativeSurvey {
    private LivingDistrictNativeSurvey() {}

    public record Observation(LivingDistrictTerrain.Evidence evidence,
                              CityTerrainSampler.Diagnostics diagnostics) {}

    /**
     * Inspect one district in the current saved country geography. A saved
     * legacy city remains its original size and never gains native admission.
     */
    public static Observation savedDistrict(ServerLevel level, LivingDistrictPlan.Key key) {
        requireOverworld(level);
        // Do not initialize CountryServer data from a read-only survey call.
        // The active plan is already validated against the saved country record.
        var plan = WorldCityServer.planFor(level)
                .orElseThrow(() -> new IllegalStateException("No active saved city geometry"));
        return observe(level, plan, key);
    }

    /**
     * Inspect hypothetical fresh-world geometry using this world's current
     * generator and seed. The result cannot be restored against a different
     * saved geometry. This method does not create or activate that geography.
     */
    public static Observation expandedPreview(ServerLevel level, LivingNationsPlan.Settings settings,
                                               LivingDistrictPlan.Key key) {
        requireOverworld(level);
        long seed = level.getSeed();
        var plan = CitySitePlan.of(seed, LivingNationsPlan.preview(seed, settings));
        return observe(level, plan, key);
    }

    private static Observation observe(ServerLevel level, CitySitePlan plan, LivingDistrictPlan.Key key) {
        Objects.requireNonNull(key);
        var districtPlan = LivingDistrictPlan.of(plan, key.countryId(), key.cityId());
        var sampler = CityTerrainSampler.create(level);
        if (!sampler.supported())
            throw new IllegalStateException("District preview unsupported for " + sampler.generatorClassName());
        var evidence = LivingDistrictTerrain.survey(districtPlan, key, sampler);
        var diagnostics = sampler.diagnostics();
        if (diagnostics.sampledCoordinates() != LivingDistrictTerrain.SAMPLES_PER_DISTRICT
                || diagnostics.baseHeightCalls() != 2L * LivingDistrictTerrain.SAMPLES_PER_DISTRICT)
            throw new IllegalStateException("Unexpected native district sample accounting");
        return new Observation(evidence, diagnostics);
    }

    private static void requireOverworld(ServerLevel level) {
        Objects.requireNonNull(level);
        if (!level.dimension().equals(Level.OVERWORLD) || !level.getServer().isSameThread())
            throw new IllegalStateException("District terrain preview requires the overworld server thread");
    }
}
