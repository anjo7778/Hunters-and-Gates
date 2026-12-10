package com.huntersandgates.currency;

import com.huntersandgates.integration.SaveCheckpointGuard;
import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

/** Typed, bounded NBT; corrupt/future records remain preserved and cannot create replacement money. */
public final class WorldCreditsSavedData extends SavedData {
    public static final String NAME = "huntersgates_world_credits";
    public static final int SCHEMA = 1;
    public static final String UNIT = "huntersgates:credits";
    public static final String LEGACY_POLICY = "no_system_gold_import";
    private final CreditsLedger ledger;
    private CompoundTag quarantined;
    private boolean unreadableFile;
    public WorldCreditsSavedData(CreditsLedger.Backend backend) { ledger = new CreditsLedger(backend); setDirty(); }
    private WorldCreditsSavedData(CreditsLedger ledger) { this.ledger = ledger; }
    public boolean healthy() { return ledger != null && quarantined == null && !unreadableFile; }
    public CreditsLedger ledger() {
        if (!healthy()) throw new IllegalStateException("World Credits are preserved read-only");
        return ledger;
    }
    public boolean usable(CreditsLedger.Backend configured) { return healthy() && ledger.matches(configured); }
    /** Existing or indeterminate checkpoints retain their owner; only established absence permits currency selection. */
    public static WorldCreditsSavedData readExisting(DimensionDataStorage storage, Path dataDirectory) {
        Objects.requireNonNull(storage); Objects.requireNonNull(dataDirectory);
        var factory = new SavedData.Factory<WorldCreditsSavedData>(WorldCreditsSavedData::unreadableFile, WorldCreditsSavedData::load, null);
        var saved = storage.get(factory, NAME);
        if (saved == null && SaveCheckpointGuard.mayHaveCheckpoint(dataDirectory, NAME)) {
            saved = unreadableFile();
            storage.set(NAME, saved);
        }
        return saved;
    }
    public static WorldCreditsSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            if (!tag.getAllKeys().equals(Set.of("schema", "unit", "legacy_policy", "backend", "revision", "accounts", "receipts"))
                    || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != SCHEMA
                    || !tag.contains("unit", Tag.TAG_STRING) || !UNIT.equals(tag.getString("unit"))
                    || !tag.contains("legacy_policy", Tag.TAG_STRING) || !LEGACY_POLICY.equals(tag.getString("legacy_policy"))
                    || !tag.contains("backend", Tag.TAG_STRING) || !tag.contains("revision", Tag.TAG_LONG)
                    || !(tag.get("accounts") instanceof ListTag accounts) || accounts.size() > CreditsLedger.MAX_ACCOUNTS
                    || !(tag.get("receipts") instanceof ListTag receipts) || receipts.size() > CreditsLedger.MAX_RECEIPTS)
                throw new IllegalArgumentException("Unknown or malformed Credits checkpoint");
            var balances = new LinkedHashMap<UUID, Long>();
            for (Tag value : accounts) {
                if (!(value instanceof CompoundTag row) || !row.getAllKeys().equals(Set.of("owner", "balance"))
                        || !row.hasUUID("owner") || !row.contains("balance", Tag.TAG_LONG))
                    throw new IllegalArgumentException("Malformed Credits account");
                if (balances.put(row.getUUID("owner"), row.getLong("balance")) != null)
                    throw new IllegalArgumentException("Duplicate Credits owner");
            }
            var claims = new ArrayList<CreditsLedger.Receipt>();
            for (Tag value : receipts) {
                if (!(value instanceof CompoundTag row) || !row.getAllKeys().equals(Set.of("id", "owner", "amount", "reason", "paid"))
                        || !row.hasUUID("owner") || !row.contains("id", Tag.TAG_STRING) || !row.contains("amount", Tag.TAG_LONG)
                        || !row.contains("reason", Tag.TAG_STRING) || !row.contains("paid", Tag.TAG_BYTE)
                        || row.getByte("paid") < 0 || row.getByte("paid") > 1)
                    throw new IllegalArgumentException("Malformed Credits receipt");
                claims.add(new CreditsLedger.Receipt(row.getString("id"), row.getUUID("owner"), row.getLong("amount"),
                        row.getString("reason"), row.getBoolean("paid")));
            }
            var data = new WorldCreditsSavedData(CreditsLedger.restore(CreditsLedger.Backend.parse(tag.getString("backend")),
                    tag.getLong("revision"), balances, claims));
            data.setDirty(false); return data;
        } catch (RuntimeException invalid) {
            var data = new WorldCreditsSavedData((CreditsLedger) null); data.quarantined = tag.copy(); data.setDirty(false);
            LogUtils.getLogger().error("Hunters & Gates preserved unreadable world Credits: {}", invalid.getMessage()); return data;
        }
    }
    public static WorldCreditsSavedData unreadableFile() {
        var data = new WorldCreditsSavedData((CreditsLedger) null); data.unreadableFile = true; data.setDirty(false); return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        if (!healthy()) throw new IllegalStateException("Cannot overwrite unreadable world Credits");
        tag.putInt("schema", SCHEMA); tag.putString("unit", UNIT); tag.putString("legacy_policy", LEGACY_POLICY);
        tag.putString("backend", ledger.backend().id()); tag.putLong("revision", ledger.revision());
        var accounts = new ListTag();
        ledger.accounts().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(entry -> {
            var row = new CompoundTag(); row.putUUID("owner", entry.getKey()); row.putLong("balance", entry.getValue()); accounts.add(row);
        });
        var receipts = new ListTag();
        for (var receipt : ledger.receipts()) {
            var row = new CompoundTag(); row.putString("id", receipt.id()); row.putUUID("owner", receipt.owner());
            row.putLong("amount", receipt.amount()); row.putString("reason", receipt.reason()); row.putBoolean("paid", receipt.paid()); receipts.add(row);
        }
        tag.put("accounts", accounts); tag.put("receipts", receipts); return tag;
    }
}
