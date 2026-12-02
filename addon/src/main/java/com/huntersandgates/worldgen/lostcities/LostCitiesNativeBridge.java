package com.huntersandgates.worldgen.lostcities;

import java.util.function.Function;
import mcjty.lostcities.api.ILostCities;
import mcjty.lostcities.config.HighwayGenerationMode;
import mcjty.lostcities.config.LostCityProfile;
import mcjty.lostcities.config.ProfileSetup;
import mcjty.lostcities.config.StreetGenerationMode;
import mcjty.lostcities.data.LostData;
import mcjty.lostcities.setup.Config;
import mcjty.lostcities.worldgen.LostCityFeature;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.InterModComms;

/** Loaded exclusively through the version-checked common facade. */
final class LostCitiesNativeBridge {
    private static volatile boolean profileRegistered;
    private static volatile ILostCities api;

    private LostCitiesNativeBridge() {}

    static void registerProfile() {
        // Private profile: native profile cycling must not bypass the country
        // creation handoff. Fresh defaults avoid inheriting edited nodamage.json.
        LostCityProfile profile = new LostCityProfile(LostCitiesCompatibility.PROFILE, false);
        profile.setDescription("Hunters & Gates country cities");
        profile.setExtraDescription("New-world country sites with undamaged native buildings and local streets");
        profile.setWorldStyle("standard");

        // Native nodamage settings, plus removal of its remaining decay dressing.
        profile.EXPLOSION_CHANCE = 0;
        profile.MINI_EXPLOSION_CHANCE = 0;
        profile.RUIN_CHANCE = 0;
        profile.RUBBLELAYER = false;
        profile.VINE_CHANCE = 0;
        profile.CHANCE_OF_RANDOM_LEAFBLOCKS = 0;
        profile.AVOID_FOLIAGE = true;
        profile.GENERATE_LIGHTING = true;
        profile.GENERATE_SPAWNERS = false;
        profile.GENERATE_LOOT = false;
        profile.GENERATE_NETHER = false;

        // Only the immutable country-site plan authorizes city occupancy. Do not
        // add random Lost Cities structures or routes outside those sites.
        profile.CITY_CHANCE = 0;
        profile.CITY_THRESHOLD = .5f;
        profile.SCATTERED_CHANCE_MULTIPLIER = 0;
        profile.HIGHWAY_GENERATION_MODE = HighwayGenerationMode.LEGACY;
        profile.HIGHWAY_DISTANCE_MASK = 0;
        profile.RAILWAYS_ENABLED = false;
        profile.RAILWAY_STATIONS_ENABLED = false;
        profile.RAILWAY_SURFACE_STATIONS_ENABLED = false;
        profile.RAILWAY_DUNGEON_CHANCE = 0;
        profile.BRIDGE_CHANCE = 0;
        profile.PLANNED_PRIMARY_BRIDGE_CHANCE = 0;
        profile.CORRIDOR_CHANCE = 0;
        profile.STREET_GENERATION_MODE = StreetGenerationMode.HIERARCHICAL_GRID_V1;

        ProfileSetup.STANDARD_PROFILES.put(profile.getName(), profile);
        profileRegistered = true;
    }

    static void requestApi() {
        InterModComms.sendTo(ILostCities.LOSTCITIES, ILostCities.GET_LOST_CITIES,
                () -> (Function<ILostCities, Void>) received -> {
                    api = received;
                    return null;
                });
    }

    static boolean ready() {
        return profileRegistered && api != null;
    }

    static void bindNewWorldProfile(ServerLevel level) {
        // Binding happens on Level.Load, after the exact-world handoff has been
        // authorized and before spawn generation. Never leave an unbound global
        // client selection that native Config could persist into another world.
        LostData.getData(level).setProfile(LostCitiesCompatibility.PROFILE, "");
        Config.profileFromClient = null;
        Config.jsonFromClient = null;
        Config.resetProfileCache();
        LostCityFeature.globalDimensionInfoDirtyCounter++;
    }

    static String selectedProfile(ServerLevel level) {
        String selected = Config.getProfileForDimension(level, level.dimension());
        return selected == null ? "" : selected;
    }
}
