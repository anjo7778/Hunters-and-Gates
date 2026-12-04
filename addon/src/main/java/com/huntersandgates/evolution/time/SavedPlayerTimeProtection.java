package com.huntersandgates.evolution.time;

import com.huntersandgates.endgame.SystemObjectiveState;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/** Bounded, read-only admission audit. Offline player data is never loaded as an entity or rewritten. */
public final class SavedPlayerTimeProtection {
    static final String ATTACHMENTS = "neoforge:attachments"; // Pinned AttachmentHolder.ATTACHMENTS_NBT_KEY.
    static final String OBJECTIVES = "huntersgates:private_system_objectives";
    public static final int MAX_SAVED_PLAYERS = 128;
    private static final long MAX_FILE_BYTES = 8L * 1024 * 1024, MAX_TOTAL_BYTES = 64L * 1024 * 1024;
    public record Check(boolean safe, String reason) {}
    private record FileStamp(String name, long size, FileTime modified) {}
    public static final class Audit {
        private final Path directory;
        private final UUID onlineOwner;
        private final List<FileStamp> files;
        private Audit(Path directory, UUID onlineOwner, List<FileStamp> files) {
            this.directory = directory; this.onlineOwner = onlineOwner; this.files = List.copyOf(files);
        }
        /** Rechecked between bounded native bursts; any join is separately rejected every tick. */
        public boolean unchanged() {
            try { return files.equals(stamps(directory, onlineOwner)); }
            catch (IOException | IllegalArgumentException invalid) { return false; }
        }
    }
    public record Result(Check check, Audit audit) {}
    private SavedPlayerTimeProtection() {}

    public static Result inspect(Path directory, UUID onlineOwner) {
        try {
            List<FileStamp> files = stamps(directory, onlineOwner);
            for (var file : files) {
                UUID owner = UUID.fromString(file.name().substring(0, file.name().length() - 4));
                var tag = NbtIo.readCompressed(directory.resolve(file.name()), NbtAccounter.create(16L * 1024 * 1024));
                Check check = inspectPlayerTag(owner, tag);
                if (!check.safe()) return new Result(check, null);
            }
            var audit = new Audit(directory, onlineOwner, files);
            if (!audit.unchanged()) return failed("Saved player records changed during the protection audit.");
            return new Result(new Check(true, "All saved player objectives were checked."), audit);
        } catch (IOException | RuntimeException invalid) {
            return failed("Saved player records are unreadable, unsupported, or exceed the bounded audit capacity.");
        }
    }
    private static Result failed(String reason) { return new Result(new Check(false, reason), null); }

    public static Check inspectPlayerTag(UUID owner, CompoundTag root) {
        if (!root.hasUUID("UUID") || !owner.equals(root.getUUID("UUID"))) return blocked("A saved player identity is inconsistent.");
        if (root.contains(ATTACHMENTS) && !root.contains(ATTACHMENTS, Tag.TAG_COMPOUND)) return blocked("A saved player attachment record is unreadable.");
        var attachments = root.getCompound(ATTACHMENTS);
        if (attachments.contains("huntersgates:sans_osteoforge_escrow"))
            return blocked("A saved player still has native equipment in recovery custody.");
        if (attachments.contains(OBJECTIVES)) {
            if (!attachments.contains(OBJECTIVES, Tag.TAG_COMPOUND)) return blocked("A saved player's private objective record is unreadable.");
            Check check = inspectObjectives(owner, attachments.getCompound(OBJECTIVES));
            if (!check.safe()) return check;
        }
        if (root.contains("NeoForgeData") && !root.contains("NeoForgeData", Tag.TAG_COMPOUND))
            return blocked("Saved player world dependencies are unreadable.");
        var persistent = root.getCompound("NeoForgeData");
        if (persistent.contains("slr_dungeon_instance") && (!persistent.contains("slr_dungeon_instance", Tag.TAG_STRING)
                || !persistent.getString("slr_dungeon_instance").isBlank()))
            return blocked("A saved player still has a native dungeon dependency.");
        return new Check(true, "No active private System objective.");
    }

    public static Check inspectObjectives(UUID owner, CompoundTag record) {
        if (!record.getAllKeys().equals(Set.of("schema", "owner", "entries")))
            return blocked("A private System objective uses unknown data.");
        var state = SystemObjectiveState.load(owner, record).orElse(null);
        if (state == null) return blocked("A private System objective cannot be verified.");
        for (var value : record.getList("entries", Tag.TAG_COMPOUND)) {
            if (!((CompoundTag) value).getAllKeys().equals(Set.of("kind", "target", "episode", "status", "accepted_at", "finished_at")))
                return blocked("A private System objective entry uses unknown data.");
        }
        if (state.entries().stream().anyMatch(entry -> entry.status() == SystemObjectiveState.Status.ACTIVE))
            return blocked("A saved player has an active private System objective.");
        return new Check(true, "No active private System objective.");
    }
    private static Check blocked(String reason) { return new Check(false, reason); }

    private static List<FileStamp> stamps(Path directory, UUID onlineOwner) throws IOException {
        if (Files.notExists(directory)) return List.of();
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid player directory");
        var result = new ArrayList<FileStamp>(); long total = 0;
        try (var paths = Files.list(directory)) {
            var iterator = paths.iterator(); int examined = 0;
            while (iterator.hasNext()) {
                if (++examined > MAX_SAVED_PLAYERS * 4 + 8) throw new IOException("Player directory audit capacity exceeded");
                Path path = iterator.next();
                String name = path.getFileName().toString();
                if (name.endsWith(".dat_old")) {
                    String base = name.substring(0, name.length() - 8);
                    if (!base.equals(onlineOwner.toString()) && Files.notExists(directory.resolve(base + ".dat")))
                        throw new IOException("Player record requires uncertain backup recovery");
                    continue;
                }
                if (!name.endsWith(".dat")) continue;
                String base = name.substring(0, name.length() - 4);
                UUID id = UUID.fromString(base);
                if (!id.toString().equals(base)) throw new IOException("Noncanonical player file");
                if (id.equals(onlineOwner)) continue; // The live owner is checked from authoritative attachments each tick.
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid player file");
                long size = Files.size(path); total = Math.addExact(total, size);
                if (size < 1 || size > MAX_FILE_BYTES || total > MAX_TOTAL_BYTES || result.size() == MAX_SAVED_PLAYERS)
                    throw new IOException("Player protection audit capacity exceeded");
                result.add(new FileStamp(name, size, Files.getLastModifiedTime(path, LinkOption.NOFOLLOW_LINKS)));
            }
        }
        result.sort(java.util.Comparator.comparing(FileStamp::name)); return List.copyOf(result);
    }
}
