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
    private static final ModConfigSpec.ConfigValue<String> PROFILE;
    private static volatile String activeProfile;
    static {
        var builder = new ModConfigSpec.Builder();
        PROFILE = builder.comment("Explicit release profile: legacy or alpha1-awakening-v1.",
                        "Alpha 1 uses new worlds and the separately pinned candidate pack.",
                        "Existing saves are never converted. Changing this setting requires restarting Minecraft.")
                .define("profile", Alpha1Policy.LEGACY, Alpha1Policy::valid);
        SPEC = builder.build();
    }
    private Alpha1Profile() {}
    public static boolean enabled() { return Alpha1Policy.AWAKENING.equals(selected()); }
    private static String selected() {
        return activeProfile != null ? activeProfile : SPEC.isLoaded() ? PROFILE.get() : Alpha1Policy.LEGACY;
    }
    public static boolean permitsNewAdvancement(String rosterId) {
        return Alpha1Policy.permitsNewAdvancement(selected(), rosterId);
    }
    public static boolean permitsNewNpcAdvancement(String rosterId) { return !enabled(); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void starting(ServerAboutToStartEvent event) {
        String configured = PROFILE.get();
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
        if (Alpha1Policy.AWAKENING.equals(configured) && saved == null && Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) {
            try (var files = Files.list(directory)) {
                olderData = files.findAny().isPresent();
            } catch (IOException invalid) {
                throw new IllegalStateException("Cannot verify a fresh Alpha 1 world; existing data is preserved.", invalid);
            }
        }
        Alpha1Policy.requireCompatible(configured, saved, server.getWorldData().overworldData().isInitialized(), olderData);
        if (Alpha1Policy.AWAKENING.equals(configured)) {
            var mods = ModList.get();
            for (String id : Alpha1Policy.REQUIRED) if (!mods.isLoaded(id))
                throw new IllegalStateException("Alpha 1: Awakening requires its pinned " + id + " provider.");
            for (String id : Alpha1Policy.PHYSICAL_TRANSPORT) if (mods.isLoaded(id))
                throw new IllegalStateException("Alpha 1: Awakening requires the isolated pack without physical transport: " + id);
        }
        // Freeze after every refusal check. Config reloads cannot change a running
        // world's services, advancement admission or teleport restrictions.
        activeProfile = configured;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void loaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension()) || !enabled()) return;
        if (!Alpha1Policy.AWAKENING.equals(activeProfile))
            throw new IllegalStateException("Alpha 1 world initialization requires release preflight.");
        var storage = level.getDataStorage();
        var factory = new SavedData.Factory<Marker>(() -> new Marker(Alpha1Policy.AWAKENING), Marker::load, null);
        var existing = storage.get(factory, SAVE_NAME);
        if (existing == null) {
            var marker = new Marker(Alpha1Policy.AWAKENING);
            marker.setDirty();
            storage.set(SAVE_NAME, marker);
        } else if (!Alpha1Policy.AWAKENING.equals(existing.profile)) {
            throw new IllegalStateException("Unsupported Alpha 1 save marker.");
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { activeProfile = null; }

    static final class Marker extends SavedData {
        private final String profile;
        private Marker(String profile) { this.profile = profile; }
        static Marker read(CompoundTag tag) {
            if (!tag.getAllKeys().equals(Set.of("schema", "profile")) || !tag.contains("schema", Tag.TAG_INT)
                    || tag.getInt("schema") != Alpha1Policy.SCHEMA || !tag.contains("profile", Tag.TAG_STRING)
                    || !Alpha1Policy.AWAKENING.equals(tag.getString("profile")))
                throw new IllegalArgumentException("Unsupported release profile marker.");
            return new Marker(tag.getString("profile"));
        }
        private static Marker load(CompoundTag tag, HolderLookup.Provider registries) { return read(tag); }
        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putInt("schema", Alpha1Policy.SCHEMA); tag.putString("profile", profile); return tag;
        }
    }
}
