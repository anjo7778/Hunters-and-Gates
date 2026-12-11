package com.huntersandgates.release;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.SaveCheckpointGuard;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Explicit, frozen runtime policy, checked before any world owner initializes. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class Alpha1Profile {
    public static final String FILE = "huntersgates-release.toml";
    public static final String SAVE_NAME = "huntersgates_release_profile";
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.ConfigValue<Object> PROFILE;
    private static volatile String activeProfile;
    private static volatile boolean newMonarchsWorld;
    static {
        var builder = new ModConfigSpec.Builder();
        PROFILE = builder.comment("Explicit release profile: legacy, alpha1-awakening-v1 or alpha2-age-of-monarchs-v1.",
                        "Scoped releases use new worlds and their separately pinned candidate packs.",
                        "Alpha 2 development uses guarded native Monarch admission; later Authority and God campaigns remain closed.",
                        "Existing saves are never converted. Changing this setting requires restarting Minecraft.")
                // Default only a missing setting. Preserve present invalid raw values
                // for preflight; a restrictive validator would correct them to legacy.
                .define("profile", (Object) Alpha1Policy.LEGACY, value -> value != null);
        SPEC = builder.build();
    }
    private Alpha1Profile() {}
    /** Exact Alpha 1 identity; Alpha 1 evidence must not accept an Alpha 2 run. */
    public static boolean enabled() { return Alpha1Policy.AWAKENING.equals(selected()); }
    public static boolean monarchsDevelopment() { return Alpha1Policy.MONARCHS.equals(selected()); }
    /** Frozen only after a genuinely new Alpha 2 world passes release preflight.
     * Missing policy data in an existing save never permits numerical adoption. */
    public static boolean newMonarchsWorld() { return monarchsDevelopment() && newMonarchsWorld; }
    public static boolean reducedRuntime() { return Alpha1Policy.reducedRuntime(selected()); }
    public static boolean scopedAcquisitions() { return Alpha1Policy.scopedAcquisitions(selected()); }
    public static String displayName() { return Alpha1Policy.displayName(selected()); }
    private static String selected() {
        String frozen = activeProfile;
        return frozen != null ? frozen : Alpha1Policy.configured(SPEC.isLoaded() ? PROFILE.get() : Alpha1Policy.LEGACY);
    }
    public static boolean permitsNewAdvancement(String rosterId) {
        return Alpha1Policy.permitsNewAdvancement(selected(), rosterId);
    }
    public static boolean permitsNewNpcAdvancement(String rosterId) {
        return Alpha1Policy.permitsNewNpcAdvancement(selected(), rosterId);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void starting(ServerAboutToStartEvent event) {
        String configured = Alpha1Policy.configured(PROFILE.get());
        var server = event.getServer();
        var directory = server.getWorldPath(LevelResource.ROOT).resolve("data");
        String saved = null;
        if (SaveCheckpointGuard.mayHaveCheckpoint(directory, SAVE_NAME)) {
            try {
                var root = NbtIo.readCompressed(directory.resolve(SAVE_NAME + ".dat"), NbtAccounter.create(1_048_576));
                saved = Marker.read(root.getCompound("data")).profile;
            } catch (IOException | RuntimeException invalid) {
                throw new IllegalStateException("Cannot safely read this world's release profile. The original file is preserved.", invalid);
            }
        }
        boolean olderData = false;
        if (Alpha1Policy.reducedRuntime(configured) && saved == null && Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) {
            try (var files = Files.list(directory)) {
                olderData = files.findAny().isPresent();
            } catch (IOException invalid) {
                throw new IllegalStateException("Cannot verify a fresh scoped-release world; existing data is preserved.", invalid);
            }
        }
        Alpha1Policy.requireCompatible(configured, saved, server.getWorldData().overworldData().isInitialized(), olderData);
        if (Alpha1Policy.reducedRuntime(configured)) {
            var mods = ModList.get();
            for (String id : Alpha1Policy.REQUIRED) if (!mods.isLoaded(id))
                throw new IllegalStateException(Alpha1Policy.displayName(configured) + " requires its pinned " + id + " provider.");
            for (String id : Alpha1Policy.PHYSICAL_TRANSPORT) if (mods.isLoaded(id))
                throw new IllegalStateException(Alpha1Policy.displayName(configured) + " requires the isolated pack without physical transport: " + id);
        }
        // Freeze after every refusal check. Config reloads cannot change a running
        // world's services, advancement admission or teleport restrictions.
        newMonarchsWorld = Alpha1Policy.MONARCHS.equals(configured) && saved == null
                && !server.getWorldData().overworldData().isInitialized() && !olderData;
        activeProfile = configured;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void loaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension()) || !reducedRuntime()) return;
        String profile = activeProfile;
        if (!Alpha1Policy.reducedRuntime(profile))
            throw new IllegalStateException("Scoped-release world initialization requires release preflight.");
        var storage = level.getDataStorage();
        var factory = new SavedData.Factory<Marker>(() -> new Marker(profile), Marker::load, null);
        var existing = storage.get(factory, SAVE_NAME);
        if (existing == null) {
            var marker = new Marker(profile);
            marker.setDirty();
            storage.set(SAVE_NAME, marker);
        } else if (!profile.equals(existing.profile)) {
            throw new IllegalStateException("Saved release profile differs from the frozen preflight profile.");
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        newMonarchsWorld = false;
        activeProfile = null;
    }

    static final class Marker extends SavedData {
        private final String profile;
        private Marker(String profile) {
            if (!Alpha1Policy.reducedRuntime(profile)) throw new IllegalArgumentException("Unsupported release profile marker.");
            this.profile = profile;
        }
        static Marker read(CompoundTag tag) {
            if (tag == null || !tag.getAllKeys().equals(Set.of("schema", "profile")) || !tag.contains("schema", Tag.TAG_INT)
                    || tag.getInt("schema") != Alpha1Policy.SCHEMA || !tag.contains("profile", Tag.TAG_STRING)
                    || !Alpha1Policy.reducedRuntime(tag.getString("profile")))
                throw new IllegalArgumentException("Unsupported release profile marker.");
            return new Marker(tag.getString("profile"));
        }
        private static Marker load(CompoundTag tag, HolderLookup.Provider registries) { return read(tag); }
        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putInt("schema", Alpha1Policy.SCHEMA); tag.putString("profile", profile); return tag;
        }
    }
}
