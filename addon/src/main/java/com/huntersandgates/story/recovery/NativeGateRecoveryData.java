package com.huntersandgates.story.recovery;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Stores observed gate identity and removal evidence, never native progression or eligibility. */
public final class NativeGateRecoveryData extends SavedData {
    public static final String NAME = "huntersgates_cartenon_gate_recovery";
    static final int MAX_AUDIENCE = 256;
    private static final int MAX_OFFERS = 65_536;
    private static final Factory<NativeGateRecoveryData> FACTORY =
            new Factory<>(NativeGateRecoveryData::new, NativeGateRecoveryData::load);
    private final Map<Integer, Offer> offers = new HashMap<>();
    private CompoundTag quarantined;

    public enum Presence { LIVE, UNLOADED, DESTROYED, CONFLICT }

    public record Offer(int instance, UUID gate, UUID owner, Set<UUID> audience,
                        String dimension, BlockPos position, Presence presence) {
        public Offer {
            audience = Set.copyOf(audience);
            position = position.immutable();
            if (instance <= 0 || gate == null || owner == null || audience.isEmpty()
                    || audience.size() > MAX_AUDIENCE || !audience.contains(owner)
                    || dimension == null || dimension.length() > 128 || ResourceLocation.tryParse(dimension) == null
                    || presence == null) throw new IllegalArgumentException("Invalid native gate receipt");
        }
        Offer at(String dimension, BlockPos position, Presence presence) {
            return new Offer(instance, gate, owner, audience, dimension, position, presence);
        }
        Offer replacement(UUID gate, String dimension, BlockPos position) {
            return new Offer(instance, gate, owner, audience, dimension, position, Presence.LIVE);
        }
        boolean sameAudience(Offer other) {
            return instance == other.instance && owner.equals(other.owner) && audience.equals(other.audience);
        }
    }

    private NativeGateRecoveryData() {}

    public static NativeGateRecoveryData get(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Native gate receipts require the server thread");
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public boolean healthy() { return quarantined == null; }
    public Optional<Offer> offer(int instance) { return healthy() ? Optional.ofNullable(offers.get(instance)) : Optional.empty(); }

    boolean record(Offer value) {
        if (!healthy() || !offers.containsKey(value.instance()) && offers.size() >= MAX_OFFERS) return false;
        if (!value.equals(offers.put(value.instance(), value))) setDirty();
        return true;
    }

    /** Invalid/future checkpoints are retained verbatim and cannot authorize recovery. */
    public static NativeGateRecoveryData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new NativeGateRecoveryData();
        try {
            if (!tag.getAllKeys().equals(Set.of("schema", "offers")) || !tag.contains("schema", Tag.TAG_INT)
                    || tag.getInt("schema") != 1 || !(tag.get("offers") instanceof ListTag list)
                    || list.size() > MAX_OFFERS || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND)
                throw new IllegalArgumentException("Unsupported recovery checkpoint");
            for (Tag element : list) {
                CompoundTag value = (CompoundTag) element;
                if (!value.getAllKeys().equals(Set.of("instance", "gate", "owner", "audience", "dimension", "position", "presence"))
                        || !value.contains("instance", Tag.TAG_INT) || !value.hasUUID("gate") || !value.hasUUID("owner")
                        || !value.contains("dimension", Tag.TAG_STRING) || !value.contains("position", Tag.TAG_LONG)
                        || !value.contains("presence", Tag.TAG_STRING) || !(value.get("audience") instanceof ListTag audience)
                        || audience.isEmpty() || audience.size() > MAX_AUDIENCE || audience.getElementType() != Tag.TAG_COMPOUND)
                    throw new IllegalArgumentException("Malformed recovery receipt");
                Set<UUID> ids = new HashSet<>();
                for (Tag member : audience) {
                    CompoundTag entry = (CompoundTag) member;
                    if (!entry.getAllKeys().equals(Set.of("player")) || !entry.hasUUID("player")
                            || !ids.add(entry.getUUID("player"))) throw new IllegalArgumentException("Invalid native audience");
                }
                Offer offer = new Offer(value.getInt("instance"), value.getUUID("gate"), value.getUUID("owner"), ids,
                        value.getString("dimension"), BlockPos.of(value.getLong("position")), Presence.valueOf(value.getString("presence")));
                if (data.offers.putIfAbsent(offer.instance(), offer) != null)
                    throw new IllegalArgumentException("Duplicate native instance receipt");
            }
        } catch (IllegalArgumentException | ClassCastException invalid) {
            data.offers.clear(); data.quarantined = tag.copy();
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        tag.putInt("schema", 1);
        ListTag list = new ListTag();
        offers.values().stream().sorted(java.util.Comparator.comparingInt(Offer::instance)).forEach(offer -> {
            CompoundTag value = new CompoundTag();
            value.putInt("instance", offer.instance()); value.putUUID("gate", offer.gate()); value.putUUID("owner", offer.owner());
            value.putString("dimension", offer.dimension()); value.putLong("position", offer.position().asLong());
            value.putString("presence", offer.presence().name());
            ListTag audience = new ListTag();
            offer.audience().stream().sorted().forEach(id -> { CompoundTag member = new CompoundTag(); member.putUUID("player", id); audience.add(member); });
            value.put("audience", audience); list.add(value);
        });
        tag.put("offers", list); return tag;
    }
}
