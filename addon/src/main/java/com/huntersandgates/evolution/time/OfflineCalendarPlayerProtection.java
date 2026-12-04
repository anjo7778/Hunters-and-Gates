package com.huntersandgates.evolution.time;

import com.huntersandgates.endgame.SystemObjectiveState;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/**
 * Read-only player dependency audit before any stopped-world work. The integrated
 * owner's embedded level.dat player and every saved player are inspected; there
 * is no presumed online owner to exclude. This proves only the player boundary,
 * not that the world's other native domains support offline progression.
 */
public final class OfflineCalendarPlayerProtection {
    public static final int MAX_PLAYERS = 128;
    private static final int MAX_PLAYER_BYTES = 8 * 1024 * 1024;
    private static final int MAX_LEVEL_BYTES = 16 * 1024 * 1024;
    private static final long MAX_TOTAL_BYTES = 64L * 1024 * 1024;
    private static final long MAX_TOTAL_NBT_BYTES = 64L * 1024 * 1024;
    private static final long MAX_ONE_NBT_BYTES = 16L * 1024 * 1024;
    private static final Set<String> OBJECTIVE_FIELDS = Set.of("schema", "owner", "entries");
    private static final Set<String> ENTRY_FIELDS = Set.of("kind", "target", "episode", "status", "accepted_at", "finished_at");

    public enum Code {
        SAFE, WORLD_UNAVAILABLE, LEVEL_DATA_UNAVAILABLE, INVALID_LEVEL_DATA,
        BACKUP_RECOVERY_REQUIRED, INVALID_PLAYER_NAME, INVALID_PLAYER_IDENTITY,
        INVALID_PLAYER_DATA, ACTIVE_SYSTEM_OBJECTIVE, ITEM_RECOVERY_CUSTODY,
        NATIVE_DUNGEON_DEPENDENCY, UNSUPPORTED_DIMENSION, ACTIVE_VEHICLE,
        CAPACITY_EXCEEDED, FILES_CHANGED, IO_UNAVAILABLE
    }

    public record Check(Code code, String reason) {
        public boolean safe() { return code == Code.SAFE; }
    }
    public record Result(Check check, Audit audit) {}
    private record Entry(String relativeName, UUID owner, boolean level, boolean backup) {}
    private record Stamp(String relativeName, long bytes, FileTime modified, String key, String sha256, String persistentSha256) {}
    private record Snapshot(boolean playerDirectoryPresent, List<Stamp> files) {
        Snapshot { files = List.copyOf(files); }
    }
    private static final class Refusal extends IOException {
        final Code code;
        Refusal(Code code, String reason) { super(reason); this.code = code; }
    }

    /** Recheck before each prepared batch. Same-size and restored-mtime edits are detected by content hash. */
    public static final class Audit {
        private final Path worldRoot;
        private final Snapshot snapshot;
        private final boolean calendarWrites;
        private Audit(Path worldRoot, Snapshot snapshot, boolean calendarWrites) {
            this.worldRoot = worldRoot; this.snapshot = snapshot; this.calendarWrites = calendarWrites;
        }
        public Check recheck() {
            try {
                return snapshot.equals(capture(worldRoot, false, calendarWrites)) ? safe()
                        : blocked(Code.FILES_CHANGED, "Saved player or level records changed after offline admission.");
            } catch (Refusal refused) {
                return blocked(refused.code, refused.getMessage());
            } catch (IOException | RuntimeException unavailable) {
                return blocked(Code.IO_UNAVAILABLE, "Saved player records cannot be reverified.");
            }
        }
        public boolean unchanged() { return recheck().safe(); }
        /**
         * Departure-to-restart binding uses names and original contents. The
         * pinned native launcher may update LastPlayed and rotate level.dat_old;
         * those two launcher effects are still checked within each held startup
         * audit, but do not change this persistent campaign fingerprint.
         */
        public String fingerprint() {
            var root = new CompoundTag(); root.putInt("schema", 1);
            root.putBoolean("player_directory", snapshot.playerDirectoryPresent());
            var files = new ListTag();
            for (var stamp : snapshot.files()) {
                if (calendarWrites && stamp.relativeName().equals("level.dat_old")) continue;
                var entry = new CompoundTag(); entry.putString("name", stamp.relativeName());
                entry.putString("sha256", stamp.persistentSha256()); files.add(entry);
            }
            root.put("files", files); return OfflineCalendarNativeFile.digest(root);
        }
    }

    public static Result inspect(Path worldRoot) {
        return inspect(worldRoot, false);
    }

    /**
     * The exclusive calendar transaction may replace only the primary native
     * solar fields. The normalized primary fingerprint still includes elapsed
     * Time, embedded Player, world identity and every unrelated NBT field.
     * Backups and separate player files keep their exact original byte stamps.
     */
    public static Result inspectForCalendar(Path worldRoot) {
        return inspect(worldRoot, true);
    }

    private static Result inspect(Path worldRoot, boolean calendarWrites) {
        if (worldRoot == null) return failed(Code.WORLD_UNAVAILABLE, "The saved world is unavailable.");
        try {
            Path root = worldRoot.toAbsolutePath().normalize();
            Snapshot before = capture(root, true, calendarWrites);
            var audit = new Audit(root, before, calendarWrites);
            Check verified = audit.recheck();
            return verified.safe() ? new Result(safe(), audit) : new Result(verified, null);
        } catch (Refusal refused) {
            return failed(refused.code, refused.getMessage());
        } catch (IOException | RuntimeException unavailable) {
            return failed(Code.IO_UNAVAILABLE, "Saved player or level records are unreadable; no offline work is admitted.");
        }
    }

    private static Snapshot capture(Path root, boolean inspect, boolean calendarWrites) throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS))
            throw refuse(Code.WORLD_UNAVAILABLE, "The saved world directory is unavailable.");
        Path primaryLevel = root.resolve("level.dat");
        if (Files.notExists(primaryLevel, LinkOption.NOFOLLOW_LINKS)) {
            if (!Files.notExists(root.resolve("level.dat_old"), LinkOption.NOFOLLOW_LINKS))
                throw refuse(Code.BACKUP_RECOVERY_REQUIRED, "World metadata requires backup recovery before offline work.");
            throw refuse(Code.LEVEL_DATA_UNAVAILABLE, "A verified native world save is required before offline work.");
        }
        if (!Files.notExists(root.resolve("level.dat_new"), LinkOption.NOFOLLOW_LINKS))
            throw refuse(Code.FILES_CHANGED, "A native world save is still being replaced.");
        var entries = new ArrayList<Entry>();
        entries.add(new Entry("level.dat", null, true, false));
        if (!Files.notExists(root.resolve("level.dat_old"), LinkOption.NOFOLLOW_LINKS))
            entries.add(new Entry("level.dat_old", null, true, true));
        Path directory = root.resolve("playerdata");
        boolean present = !Files.notExists(directory, LinkOption.NOFOLLOW_LINKS);
        if (present) {
            if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS))
                throw refuse(Code.INVALID_PLAYER_DATA, "The saved player directory is unavailable or unsupported.");
            int examined = 0, primaries = 0, backups = 0;
            try (var paths = Files.list(directory)) {
                var iterator = paths.iterator();
                while (iterator.hasNext()) {
                    if (++examined > MAX_PLAYERS * 4 + 8)
                        throw refuse(Code.CAPACITY_EXCEEDED, "The saved player directory exceeds the bounded audit capacity.");
                    Path path = iterator.next();
                    String name = path.getFileName().toString();
                    boolean backup = name.endsWith(".dat_old");
                    if (!backup && !name.endsWith(".dat")) continue;
                    UUID owner;
                    String base = name.substring(0, name.length() - (backup ? 8 : 4));
                    try {
                        owner = UUID.fromString(base);
                        if (!owner.toString().equals(base)) throw new IllegalArgumentException();
                    } catch (IllegalArgumentException invalid) {
                        throw refuse(Code.INVALID_PLAYER_NAME, "A player save has an unsupported identity or incomplete native save name.");
                    }
                    if (backup && Files.notExists(directory.resolve(base + ".dat"), LinkOption.NOFOLLOW_LINKS))
                        throw refuse(Code.BACKUP_RECOVERY_REQUIRED, "A saved player requires backup recovery before offline work.");
                    if (backup ? ++backups > MAX_PLAYERS : ++primaries > MAX_PLAYERS)
                        throw refuse(Code.CAPACITY_EXCEEDED, "The saved player set exceeds the bounded audit capacity.");
                    entries.add(new Entry("playerdata/" + name, owner, false, backup));
                }
            }
        }
        entries.sort(Comparator.comparing(Entry::relativeName));
        var stamps = new ArrayList<Stamp>();
        long totalBytes = 0, nbtRemaining = MAX_TOTAL_NBT_BYTES;
        for (Entry entry : entries) {
            Path path = root.resolve(entry.relativeName());
            BasicFileAttributes before = attributes(path);
            int limit = entry.level() ? MAX_LEVEL_BYTES : MAX_PLAYER_BYTES;
            if (!before.isRegularFile())
                throw refuse(Code.INVALID_PLAYER_DATA, "A required save record is not a regular file.");
            if (before.size() < 1 || before.size() > limit || totalBytes + before.size() > MAX_TOTAL_BYTES)
                throw refuse(Code.CAPACITY_EXCEEDED, "Saved record bytes exceed the bounded offline audit capacity.");
            byte[] bytes;
            try (var stream = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
                bytes = stream.readNBytes(limit + 1);
            }
            if (bytes.length > limit)
                throw refuse(Code.CAPACITY_EXCEEDED, "A saved record grew beyond the bounded audit capacity.");
            BasicFileAttributes after = attributes(path);
            if (bytes.length != before.size() || !sameFile(before, after))
                throw refuse(Code.FILES_CHANGED, "A saved record changed during the offline audit.");
            totalBytes += bytes.length;
            boolean normalizedPrimary = calendarWrites && entry.level() && !entry.backup();
            String rawDigest = digest(bytes);
            Stamp stamp = new Stamp(entry.relativeName(), bytes.length, before.lastModifiedTime(), fileKey(before), rawDigest, rawDigest);
            if (inspect || normalizedPrimary) {
                if (nbtRemaining <= 0) throw refuse(Code.CAPACITY_EXCEEDED, "Decoded player records exceed the bounded audit capacity.");
                var accounter = new NbtAccounter(Math.min(MAX_ONE_NBT_BYTES, nbtRemaining), 128);
                CompoundTag tag;
                try { tag = NbtIo.readCompressed(new ByteArrayInputStream(bytes), accounter); }
                catch (net.minecraft.nbt.NbtAccounterException tooLarge) {
                    throw refuse(Code.CAPACITY_EXCEEDED, "Decoded player records exceed the bounded size or nesting capacity.");
                }
                nbtRemaining -= accounter.getUsage();
                if (inspect) {
                    if (entry.level()) inspectLevel(tag, !entry.backup());
                    else inspectPlayer(entry.owner(), tag, !entry.backup());
                }
                if (normalizedPrimary) {
                    var invariant = calendarInvariant(tag);
                    var persistentInvariant = invariant.copy(); persistentInvariant.getCompound("Data").remove("LastPlayed");
                    stamp = new Stamp(entry.relativeName(), invariant.sizeInBytes(), FileTime.fromMillis(0), "",
                            OfflineCalendarNativeFile.digest(invariant), OfflineCalendarNativeFile.digest(persistentInvariant));
                }
            }
            stamps.add(stamp);
        }
        return new Snapshot(present, stamps);
    }

    private static CompoundTag calendarInvariant(CompoundTag root) throws Refusal {
        if (root == null || !root.contains("Data", Tag.TAG_COMPOUND))
            throw refuse(Code.INVALID_LEVEL_DATA, "Native calendar metadata has no valid Data record.");
        var data = root.getCompound("Data");
        if (!data.contains("Time", Tag.TAG_LONG) || data.getLong("Time") < 0
                || !data.contains("DayTime", Tag.TAG_LONG) || data.getLong("DayTime") < 0
                || !data.contains("neoDayTimeFraction", Tag.TAG_FLOAT)
                || !Float.isFinite(data.getFloat("neoDayTimeFraction"))
                || data.getFloat("neoDayTimeFraction") < 0 || data.getFloat("neoDayTimeFraction") >= 1
                || !data.contains("neoDayTimePerTick", Tag.TAG_FLOAT)
                || !Float.isFinite(data.getFloat("neoDayTimePerTick")) || data.getFloat("neoDayTimePerTick") <= 0)
            throw refuse(Code.INVALID_LEVEL_DATA, "Native solar fields have invalid types or values.");
        if (data.contains("LastPlayed") && !data.contains("LastPlayed", Tag.TAG_LONG))
            throw refuse(Code.INVALID_LEVEL_DATA, "Native launcher metadata has an invalid LastPlayed type.");
        var invariant = root.copy(); var invariantData = invariant.getCompound("Data");
        invariantData.remove("DayTime"); invariantData.remove("neoDayTimeFraction"); invariantData.remove("neoDayTimePerTick");
        return invariant;
    }

    private static void inspectLevel(CompoundTag root, boolean authoritative) throws Refusal {
        if (root == null || !root.contains("Data", Tag.TAG_COMPOUND))
            throw refuse(Code.INVALID_LEVEL_DATA, "Native world metadata has no valid Data record.");
        var data = root.getCompound("Data");
        if (data.contains("Player")) {
            if (!data.contains("Player", Tag.TAG_COMPOUND))
                throw refuse(Code.INVALID_LEVEL_DATA, "The integrated owner's saved player record is invalid.");
            var player = data.getCompound("Player");
            if (!player.hasUUID("UUID"))
                throw refuse(Code.INVALID_PLAYER_IDENTITY, "The integrated owner's saved identity cannot be verified.");
            inspectPlayer(player.getUUID("UUID"), player, authoritative);
        }
    }

    private static void inspectPlayer(UUID owner, CompoundTag root, boolean authoritative) throws Refusal {
        if (root == null || !root.hasUUID("UUID") || !owner.equals(root.getUUID("UUID")))
            throw refuse(Code.INVALID_PLAYER_IDENTITY, "A saved player identity is inconsistent.");
        if (root.contains(SavedPlayerTimeProtection.ATTACHMENTS)
                && !root.contains(SavedPlayerTimeProtection.ATTACHMENTS, Tag.TAG_COMPOUND)
                || root.contains("NeoForgeData") && !root.contains("NeoForgeData", Tag.TAG_COMPOUND))
            throw refuse(Code.INVALID_PLAYER_DATA, "A saved player's dependency records are invalid.");
        var attachments = root.getCompound(SavedPlayerTimeProtection.ATTACHMENTS);
        if (attachments.contains(SavedPlayerTimeProtection.OBJECTIVES)) {
            if (!attachments.contains(SavedPlayerTimeProtection.OBJECTIVES, Tag.TAG_COMPOUND))
                throw refuse(Code.INVALID_PLAYER_DATA, "A saved private objective record is invalid.");
            var record = attachments.getCompound(SavedPlayerTimeProtection.OBJECTIVES);
            var state = SystemObjectiveState.load(owner, record).orElse(null);
            if (state == null || !record.getAllKeys().equals(OBJECTIVE_FIELDS))
                throw refuse(Code.INVALID_PLAYER_DATA, "A saved private objective record is unsupported or invalid.");
            for (var value : record.getList("entries", Tag.TAG_COMPOUND))
                if (!((CompoundTag) value).getAllKeys().equals(ENTRY_FIELDS))
                    throw refuse(Code.INVALID_PLAYER_DATA, "A saved private objective entry contains unsupported data.");
            if (authoritative && state.entries().stream().anyMatch(e -> e.status() == SystemObjectiveState.Status.ACTIVE))
                throw refuse(Code.ACTIVE_SYSTEM_OBJECTIVE, "A saved player has an active private System objective.");
        }
        var persistent = root.getCompound("NeoForgeData");
        if (persistent.contains("slr_dungeon_instance") && !persistent.contains("slr_dungeon_instance", Tag.TAG_STRING))
            throw refuse(Code.INVALID_PLAYER_DATA, "A saved native dungeon dependency is invalid.");
        if ((authoritative || root.contains("Dimension")) && !root.contains("Dimension", Tag.TAG_STRING))
            throw refuse(Code.INVALID_PLAYER_DATA, "A saved player's dimension is missing or invalid.");
        if (root.contains("RootVehicle") && !root.contains("RootVehicle", Tag.TAG_COMPOUND))
            throw refuse(Code.INVALID_PLAYER_DATA, "A saved player's vehicle ownership record is invalid.");
        // Backups are verified as readable recovery records, but they do not
        // reactivate an objective that the valid primary has already completed.
        if (!authoritative) return;
        if (attachments.contains("huntersgates:sans_osteoforge_escrow"))
            throw refuse(Code.ITEM_RECOVERY_CUSTODY, "A saved player still has items in native recovery custody.");
        if (!persistent.getString("slr_dungeon_instance").isBlank())
            throw refuse(Code.NATIVE_DUNGEON_DEPENDENCY, "A saved player still has a native dungeon dependency.");
        if (!root.getString("Dimension").equals("minecraft:overworld"))
            throw refuse(Code.UNSUPPORTED_DIMENSION, "A saved player's dimension needs an explicit offline time adapter.");
        if (root.contains("RootVehicle"))
            throw refuse(Code.ACTIVE_VEHICLE, "A saved player is attached to a vehicle; its travel owner must resolve the dependency.");
        var existing = SavedPlayerTimeProtection.inspectPlayerTag(owner, root);
        if (!existing.safe()) throw refuse(Code.INVALID_PLAYER_DATA, existing.reason());
    }

    private static BasicFileAttributes attributes(Path path) throws IOException {
        return Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    }
    private static String fileKey(BasicFileAttributes value) {
        return value.fileKey() == null ? "" : value.fileKey().toString();
    }
    private static boolean sameFile(BasicFileAttributes a, BasicFileAttributes b) {
        return b.isRegularFile() && a.size() == b.size() && a.lastModifiedTime().equals(b.lastModifiedTime())
                && fileKey(a).equals(fileKey(b));
    }
    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static Check safe() { return new Check(Code.SAFE, "Embedded and separate saved player dependencies were verified."); }
    private static Check blocked(Code code, String reason) { return new Check(code, reason); }
    private static Result failed(Code code, String reason) { return new Result(blocked(code, reason), null); }
    private static Refusal refuse(Code code, String reason) { return new Refusal(code, reason); }
    private OfflineCalendarPlayerProtection() {}
}
