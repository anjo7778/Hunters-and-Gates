package com.huntersandgates.story.voice;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Voice identity saved by the actual native entity, including ordinary save/reload. */
public final class NativeNpcVoices {
    public static final String KEY = "huntersgates_story_voice";
    public static final int SCHEMA = 1;
    private NativeNpcVoices() {}

    /** Explicit server-side binding; never scans, spawns, renames, or changes an NPC. */
    public static Optional<String> bind(Entity npc, Collection<String> roleProfiles) {
        if (!(npc instanceof LivingEntity) || npc instanceof Player || !(npc.level() instanceof ServerLevel level))
            return Optional.empty();
        CompoundTag persistent = npc.getPersistentData();
        if (persistent.contains(KEY)) return profile(npc); // Retain future/corrupt records without rerolling.
        List<String> candidates = List.copyOf(roleProfiles);
        var catalog = VoiceCatalog.storyDefaults();
        if (candidates.isEmpty() || candidates.size() > 256 || candidates.stream().anyMatch(id -> catalog.find(id).isEmpty()))
            throw new IllegalArgumentException("Unknown NPC voice profile");
        String selected = new VoiceAssignments().assign(npc.getUUID(), level.getSeed(), candidates);
        var saved = new CompoundTag();
        saved.putInt("schema", SCHEMA);
        saved.putUUID("speaker", npc.getUUID());
        saved.putString("profile", selected);
        persistent.put(KEY, saved);
        return Optional.of(selected);
    }

    public static Optional<String> profile(Entity npc) {
        if (!(npc instanceof LivingEntity) || npc instanceof Player || !(npc.level() instanceof ServerLevel))
            return Optional.empty();
        CompoundTag persistent = npc.getPersistentData();
        if (!persistent.contains(KEY, Tag.TAG_COMPOUND)) return Optional.empty();
        CompoundTag saved = persistent.getCompound(KEY);
        if (!saved.contains("schema", Tag.TAG_INT) || saved.getInt("schema") != SCHEMA
                || !saved.hasUUID("speaker") || !saved.getUUID("speaker").equals(npc.getUUID())
                || !saved.contains("profile", Tag.TAG_STRING)) return Optional.empty();
        try { return Optional.of(VoiceProfile.identifier(saved.getString("profile"))); }
        catch (IllegalArgumentException invalid) { return Optional.empty(); }
    }
}
