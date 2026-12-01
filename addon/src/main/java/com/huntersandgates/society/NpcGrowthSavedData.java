package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthLedger.Curve;
import com.huntersandgates.society.NpcGrowthLedger.Entry;
import com.huntersandgates.society.NpcGrowthLedger.Event;
import com.huntersandgates.society.NpcGrowthLedger.Result;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/**
 * World-global, server-only storage. Lazy until a trusted native society
 * adapter uses it. No entity join hook or gameplay mutation is installed yet.
 */
public final class NpcGrowthSavedData extends SavedData {
    public static final String FILE_ID = "huntersgates_npc_growth";
    public static final Factory<NpcGrowthSavedData> FACTORY =
            new Factory<>(NpcGrowthSavedData::new, NpcGrowthSavedData::load);
    private static final int SCHEMA = 1;
    private final NpcGrowthLedger ledger;

    public NpcGrowthSavedData() {
        this(new NpcGrowthLedger());
    }

    private NpcGrowthSavedData(NpcGrowthLedger ledger) {
        this.ledger = ledger;
    }

    /** All dimensions use the same overworld data storage. */
    public static NpcGrowthSavedData get(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Access NPC growth on the server thread");
        var storage = server.overworld().getDataStorage();
        var loaded = storage.get(FACTORY, FILE_ID);
        if (loaded != null) return loaded;

        // Vanilla storage may log a load error and return null. Never silently
        // create a replacement over an unreadable, corrupt or unknown-version file.
        var path = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(FILE_ID + ".dat");
        if (!Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalStateException("Existing NPC growth data could not be loaded; restore or migrate it");
        }
        var created = new NpcGrowthSavedData();
        created.setDirty();
        storage.set(FILE_ID, created);
        return created;
    }

    public boolean register(UUID id, HumanRank start, HumanRank unlocked, HumanRank potential, Curve curve) {
        boolean created = ledger.register(id, start, unlocked, potential, curve);
        if (created) setDirty();
        return created;
    }

    public Result apply(UUID id, Event event) {
        var result = ledger.apply(id, event);
        if (result == Result.APPLIED) setDirty();
        return result;
    }

    public Optional<Entry> privateEntry(UUID id) {
        return ledger.privateEntry(id);
    }

    public Optional<NpcGrowthProfile.PublicStatus> publicStatus(UUID id) {
        return ledger.publicStatus(id);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("schema", SCHEMA);
        var hunters = new ListTag();
        for (Entry entry : ledger.snapshot()) {
            var p = entry.growth();
            var hunter = new CompoundTag();
            hunter.putString("id", entry.hunterId().toString());
            hunter.putString("awakening", p.awakeningRank().name());
            hunter.putString("current", p.currentRank().name());
            hunter.putString("unlocked", p.unlockedCeiling().name());
            hunter.putString("potential", p.potentialCeiling().name());
            hunter.putString("registered", p.registeredRank().name());
            hunter.putLong("training", p.trainingProgress());
            hunter.putLong("last_sequence", entry.lastSequence());
            var curve = new CompoundTag();
            curve.putString("id", entry.curve().id());
            curve.putLong("max_award", entry.curve().maxTrainingAward());
            var thresholds = new CompoundTag();
            for (HumanRank rank : HumanRank.values()) {
                if (rank != HumanRank.X) thresholds.putLong(rank.name(), entry.curve().threshold(rank));
            }
            curve.put("thresholds", thresholds);
            hunter.put("curve", curve);
            hunters.add(hunter);
        }
        tag.put("hunters", hunters);
        return tag;
    }

    public static NpcGrowthSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        require(tag, "schema", Tag.TAG_INT);
        if (tag.getInt("schema") != SCHEMA) throw new IllegalArgumentException("Unknown NPC growth schema");
        if (!(tag.get("hunters") instanceof ListTag hunters)) {
            throw new IllegalArgumentException("Missing saved hunter list");
        }
        var entries = new ArrayList<Entry>();
        for (Tag item : hunters) {
            if (!(item instanceof CompoundTag h)) throw new IllegalArgumentException("Invalid saved hunter");
            require(h, "id", Tag.TAG_STRING);
            String idText = h.getString("id");
            UUID id = UUID.fromString(idText);
            if (!id.toString().equals(idText)) throw new IllegalArgumentException("Noncanonical hunter identity");
            require(h, "training", Tag.TAG_LONG);
            require(h, "last_sequence", Tag.TAG_LONG);
            var profile = new NpcGrowthProfile(rank(h, "awakening"), rank(h, "current"),
                    rank(h, "unlocked"), rank(h, "potential"), rank(h, "registered"), h.getLong("training"));
            require(h, "curve", Tag.TAG_COMPOUND);
            CompoundTag c = h.getCompound("curve");
            require(c, "id", Tag.TAG_STRING);
            require(c, "max_award", Tag.TAG_LONG);
            require(c, "thresholds", Tag.TAG_COMPOUND);
            var table = c.getCompound("thresholds");
            var thresholds = new EnumMap<HumanRank, Long>(HumanRank.class);
            for (String key : table.getAllKeys()) {
                require(table, key, Tag.TAG_LONG);
                thresholds.put(HumanRank.valueOf(key), table.getLong(key));
            }
            var curve = new Curve(c.getString("id"), thresholds, c.getLong("max_award"));
            entries.add(new Entry(id, profile, curve, h.getLong("last_sequence")));
        }
        return new NpcGrowthSavedData(NpcGrowthLedger.restore(entries));
    }

    private static HumanRank rank(CompoundTag tag, String field) {
        require(tag, field, Tag.TAG_STRING);
        return HumanRank.valueOf(tag.getString(field));
    }

    private static void require(CompoundTag tag, String field, int type) {
        if (!tag.contains(field, type)) throw new IllegalArgumentException("Missing or invalid NPC growth field: " + field);
    }
}
