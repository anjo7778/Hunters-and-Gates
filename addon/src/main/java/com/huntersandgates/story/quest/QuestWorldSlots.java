package com.huntersandgates.story.quest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Collision-free permanent room ownership, independent of login order and UUID hash collisions. */
final class QuestWorldSlots extends SavedData {
    private final Map<UUID, Integer> slots;
    private final CompoundTag quarantine;
    private QuestWorldSlots(Map<UUID, Integer> slots, CompoundTag quarantine) { this.slots = slots; this.quarantine = quarantine; }
    private static QuestWorldSlots empty() { return new QuestWorldSlots(new HashMap<>(), null); }
    static QuestWorldSlots get(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Quest rooms belong to the server thread");
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(QuestWorldSlots::empty,
                QuestWorldSlots::load, null), "huntersgates_story_rooms");
    }
    int allocate(UUID owner) {
        if (quarantine != null) return -1;
        var existing = slots.get(owner);
        if (existing != null) return existing;
        if (slots.size() >= QuestProgress.MAX_SLOTS) return -1;
        int slot = slots.size(); // Read validation requires a dense, unique allocation set.
        slots.put(owner, slot); setDirty(); return slot;
    }
    boolean owns(UUID owner, int slot) { return quarantine == null && slots.getOrDefault(owner, -1) == slot; }
    static QuestWorldSlots load(CompoundTag saved, HolderLookup.Provider registries) {
        try {
            if (!saved.getAllKeys().equals(java.util.Set.of("schema", "slots")) || !saved.contains("schema", Tag.TAG_INT)
                    || saved.getInt("schema") != 1 || !saved.contains("slots", Tag.TAG_LIST)) throw new IllegalArgumentException();
            var list = saved.getList("slots", Tag.TAG_COMPOUND);
            if (list.size() > QuestProgress.MAX_SLOTS || saved.get("slots") instanceof ListTag actual && actual.size() != list.size())
                throw new IllegalArgumentException();
            var slots = new HashMap<UUID, Integer>(); var seen = new HashSet<Integer>();
            for (var entry : list) {
                var value = (CompoundTag) entry;
                if (!value.getAllKeys().equals(java.util.Set.of("owner", "slot")) || !value.hasUUID("owner")
                        || !value.contains("slot", Tag.TAG_INT)) throw new IllegalArgumentException();
                int slot = value.getInt("slot");
                if (slot < 0 || slot >= list.size() || !seen.add(slot) || slots.put(value.getUUID("owner"), slot) != null)
                    throw new IllegalArgumentException();
            }
            return new QuestWorldSlots(slots, null);
        } catch (RuntimeException invalid) { return new QuestWorldSlots(new HashMap<>(), saved.copy()); }
    }
    @Override public CompoundTag save(CompoundTag out, HolderLookup.Provider registries) {
        if (quarantine != null) return quarantine.copy();
        out.putInt("schema", 1); var list = new ListTag();
        slots.entrySet().stream().sorted(Map.Entry.comparingByValue()).forEach(entry -> {
            var value = new CompoundTag(); value.putUUID("owner", entry.getKey()); value.putInt("slot", entry.getValue()); list.add(value);
        });
        out.put("slots", list); return out;
    }
}
