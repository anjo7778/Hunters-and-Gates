package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Explicit opt-in of the administrative overlay on an already existing world.
 * No automatic writes, city resizing, terrain sampling or physical admission.
 */
public final class LivingNationsMetadataService {
    private LivingNationsMetadataService() {}

    public record View(List<Country> countries, Optional<LivingNationsCheckpoint> checkpoint) {
        public View {
            countries = List.copyOf(countries);
        }
    }

    private static List<Country> canonicalCountries(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        if (!Level.OVERWORLD.equals(level.dimension()))
            throw new IllegalStateException("Living Nations metadata belongs to the overworld");
        // Read an existing authority only. Do not invoke the normal creation
        // supplier or call the country server's lazy initialization path.
        var factory = new SavedData.Factory<CountrySavedData>(
                CountrySavedData::unreadableFile, CountrySavedData::load, null);
        var saved = level.getDataStorage().get(factory, CountrySavedData.NAME);
        if (saved == null || !saved.healthy())
            throw new IllegalStateException("Existing country records unavailable");
        var state = saved.state();
        if (state.seed() != level.getSeed()) throw new IllegalStateException("Country seed mismatch");
        var countries = state.countries();
        var geometry = CitySitePlan.of(state.seed(), countries);
        if (WorldCityServer.planFor(level).filter(p -> !p.fingerprint().equals(geometry.fingerprint())).isPresent())
            throw new IllegalStateException("Active city geography disagrees with country records");
        return countries;
    }

    private static LivingNationsSavedData readExisting(ServerLevel level) {
        var factory = new SavedData.Factory<LivingNationsSavedData>(
                LivingNationsSavedData::unreadableFile, LivingNationsSavedData::load, null);
        var saved = level.getDataStorage().get(factory, LivingNationsSavedData.NAME);
        if (saved == null) {
            var path = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data")
                    .resolve(LivingNationsSavedData.NAME + ".dat");
            // An unreadable file, broken link, or indeterminate existence is
            // not evidence of an unused slot. Never replace it with defaults.
            if (!Files.notExists(path, LinkOption.NOFOLLOW_LINKS))
                throw new IllegalStateException("Living Nations checkpoint exists or cannot be inspected");
        }
        return saved;
    }

    public static View view(ServerLevel level) {
        var countries = canonicalCountries(level);
        var saved = readExisting(level);
        return new View(countries, saved == null ? Optional.empty()
                : Optional.of(saved.restore(level.getSeed(), countries)));
    }

    /** One-shot owner authorization; same-count replay is idempotent. */
    public static LivingNationsCheckpoint enable(ServerPlayer actor, int provinces) {
        if (!CountryServer.canEdit(actor))
            throw new IllegalStateException("Only the single-player world owner can enable the overlay");
        return enableMetadata(actor.getServer().overworld(), provinces);
    }

    // Kept private: no public server-side bypass of the world-owner check.
    private static LivingNationsCheckpoint enableMetadata(ServerLevel level, int provinces) {
        var view = view(level);
        if (view.checkpoint().isPresent()) {
            var current = view.checkpoint().orElseThrow();
            if (current.provinceCount() != provinces)
                throw new IllegalStateException("Saved province count is frozen; no automatic repartition");
            return current;
        }
        // Preflight all provinces, geometry and bytes before publishing any
        // dirty data. An impossible partition changes absolutely nothing.
        var checkpoint = LivingNationsCheckpoint.capture(level.getSeed(), view.countries(), provinces, List.of());
        var saved = LivingNationsSavedData.create(checkpoint);
        level.getDataStorage().set(LivingNationsSavedData.NAME, saved);
        return checkpoint;
    }
}
