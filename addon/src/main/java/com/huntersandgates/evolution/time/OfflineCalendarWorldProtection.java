package com.huntersandgates.evolution.time;

import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.MonsterChronicleSource;
import com.huntersandgates.history.StoryObjectives;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Read-only protection for the explicitly selected Limited ecology scope.
 * Native Society, its people, guilds, private stories, resources and unrelated
 * saved owners remain frozen; only the original calendar and ecology owners
 * are transaction participants. No native world/state loader is invoked here.
 */
public final class OfflineCalendarWorldProtection {
    private static final String SOCIETY_FILE = "hunter_society.dat"; // Pinned SLHS 1.0.11 native DATA_NAME.
    private static final int PINNED_SOCIETY_VERSION = 40;
    // A normally initialized pinned native Society accounts about 27 MiB of
    // NBT allocations from an 8 MiB inflated / 0.5 MiB compressed original file.
    // This read-only audit never grants its larger budget to writable clock owners.
    private static final long SOCIETY_ALLOCATION_BUDGET = 64L * 1024 * 1024;
    private static final int MAX_FILES = 512;
    private static final int MAX_ONE_BYTES = 16 * 1024 * 1024;
    private static final long MAX_TOTAL_BYTES = 128L * 1024 * 1024;
    private static final Set<String> PARTICIPANTS = Set.of(
            LivingTimeSavedData.NAME + ".dat", MonsterSocietySavedData.NAME + ".dat",
            OfflineCalendarGameplayStore.FILE_NAME, OfflineCalendarGameplayStore.BATCH_FILE_NAME,
            OfflineCalendarAuditStore.FILE_NAME);

    public enum Code {
        SAFE, PLAYER_DEPENDENCY, WORLD_UNAVAILABLE, SOCIETY_REQUIRED, SOCIETY_UNAVAILABLE,
        SOCIETY_INITIALIZATION, HISTORY_UNAVAILABLE, ACTIVE_STORY, CAMPAIGN_AVAILABILITY,
        ECOLOGY_DEPENDENCY, CAPACITY_EXCEEDED, FILES_CHANGED, IO_UNAVAILABLE
    }
    public record Check(Code code, String reason) { public boolean safe() { return code == Code.SAFE; } }
    public record Result(Check check, Audit audit) {}
    private record Stamp(String name, long bytes, FileTime modified, String key, String sha256) {}
    private record Incident(UUID id, UUID root, String name, int rank, MonsterDisasters.BlockAnchor anchor,
            long startedDay, long detectedDay, long clearedDay, int episode, MonsterDisasters.Phase phase,
            boolean nativeResolved, List<MonsterDisasters.Member> members, List<UUID> responders, List<UUID> losses) {}
    private record Snapshot(List<Stamp> files, List<Incident> incidents) {
        Snapshot { files = List.copyOf(files); incidents = List.copyOf(incidents); }
    }
    private static final class Refusal extends IOException {
        final Code code;
        Refusal(Code code, String message) { super(message); this.code = code; }
    }

    public static final class Audit {
        private final Path root;
        private final long seed;
        private final Snapshot snapshot;
        private final OfflineCalendarPlayerProtection.Audit players;
        private Audit(Path root, long seed, Snapshot snapshot, OfflineCalendarPlayerProtection.Audit players) {
            this.root = root; this.seed = seed; this.snapshot = snapshot; this.players = players;
        }
        public Check recheck() {
            var player = players.recheck();
            if (!player.safe()) return blocked(Code.PLAYER_DEPENDENCY, player.reason());
            try {
                return snapshot.equals(capture(root, seed)) ? safe()
                        : blocked(Code.FILES_CHANGED, "A protected native owner or retained campaign source changed during offline work.");
            } catch (Refusal refusal) {
                return blocked(refusal.code, refusal.getMessage());
            } catch (IOException | RuntimeException failure) {
                return blocked(Code.IO_UNAVAILABLE, "Protected native owners cannot be reverified.");
            }
        }
        public boolean unchanged() { return recheck().safe(); }
        public String fingerprint() {
            var root = new CompoundTag(); root.putInt("schema", 1); root.putLong("seed", seed);
            root.putString("players", players.fingerprint()); var files = new ListTag();
            for (var stamp : snapshot.files()) {
                var entry = new CompoundTag(); entry.putString("name", stamp.name()); entry.putString("sha256", stamp.sha256());
                files.add(entry);
            }
            root.put("files", files); root.put("incidents", encodeIncidents(snapshot.incidents()));
            return OfflineCalendarNativeFile.digest(root);
        }
        /** Verify a detached ready after-image before any transaction participant is installed. */
        public Check ecologyCandidate(CompoundTag nativeOwner) {
            try {
                return snapshot.incidents().equals(incidentSnapshot(nativeOwner, seed)) ? safe()
                        : blocked(Code.CAMPAIGN_AVAILABILITY, "An offline ecology candidate would change a retained native completion path.");
            } catch (Refusal refused) {
                return blocked(refused.code, refused.getMessage());
            } catch (RuntimeException invalid) {
                return blocked(Code.ECOLOGY_DEPENDENCY, "The ecology candidate cannot be verified without changing protected dependencies.");
            }
        }
    }

    public static Result inspect(Path worldRoot, long seed) { return inspect(worldRoot, seed, true); }

    public static Result inspect(Path worldRoot, long seed, boolean societyRequired) {
        if (worldRoot == null) return failed(Code.WORLD_UNAVAILABLE, "The saved world is unavailable.");
        Path root = worldRoot.toAbsolutePath().normalize();
        var players = OfflineCalendarPlayerProtection.inspectForCalendar(root);
        if (!players.check().safe()) return failed(Code.PLAYER_DEPENDENCY, players.check().reason());
        try {
            Snapshot snapshot = capture(root, seed);
            Path society = root.resolve("data").resolve(SOCIETY_FILE);
            boolean exists = !Files.notExists(society, LinkOption.NOFOLLOW_LINKS);
            if (!exists && (societyRequired || !Files.notExists(society.resolveSibling(SOCIETY_FILE + "_old"), LinkOption.NOFOLLOW_LINKS)))
                throw refuse(Code.SOCIETY_REQUIRED, "An existing verified native Society save is required before offline progression.");
            if (exists) inspectSociety(OfflineCalendarNativeFile.read(society, SOCIETY_ALLOCATION_BUDGET), seed, snapshot.incidents());
            var audit = new Audit(root, seed, snapshot, players.audit());
            var verified = audit.recheck();
            return verified.safe() ? new Result(safe(), audit) : new Result(verified, null);
        } catch (Refusal refusal) {
            return failed(refusal.code, refusal.getMessage());
        } catch (IOException | RuntimeException failure) {
            return failed(Code.IO_UNAVAILABLE, "Native dependencies are unreadable or unsupported; no offline work is admitted.");
        }
    }

    private static Snapshot capture(Path root, long seed) throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)
                || !Files.isDirectory(root.resolve("data"), LinkOption.NOFOLLOW_LINKS))
            throw refuse(Code.WORLD_UNAVAILABLE, "The native world data directory is unavailable.");
        var paths = new ArrayList<Path>();
        try (var files = Files.list(root.resolve("data"))) {
            var iterator = files.iterator(); int examined = 0;
            while (iterator.hasNext()) {
                Path file = iterator.next();
                if (++examined > MAX_FILES * 4)
                    throw refuse(Code.CAPACITY_EXCEEDED, "The native data directory exceeds the protection audit capacity.");
                String name = file.getFileName().toString();
                if (PARTICIPANTS.contains(name)) continue;
                if (!name.endsWith(".dat") && !name.endsWith(".dat_old") && !name.endsWith(".nbt")) continue;
                if (paths.size() == MAX_FILES)
                    throw refuse(Code.CAPACITY_EXCEEDED, "Too many native saved owners require protection.");
                paths.add(file);
            }
        }
        paths.sort(Comparator.comparing(path -> path.getFileName().toString()));
        var stamps = new ArrayList<Stamp>(); long total = 0;
        for (Path file : paths) {
            var before = attributes(file);
            if (!before.isRegularFile() || before.size() < 1 || before.size() > MAX_ONE_BYTES
                    || (total += before.size()) > MAX_TOTAL_BYTES)
                throw refuse(Code.CAPACITY_EXCEEDED, "A protected native save is unsupported or exceeds the bounded audit capacity.");
            byte[] bytes;
            try (var stream = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) { bytes = stream.readNBytes(MAX_ONE_BYTES + 1); }
            var after = attributes(file);
            if (bytes.length != before.size() || !after.isRegularFile() || after.size() != before.size()
                    || !after.lastModifiedTime().equals(before.lastModifiedTime())
                    || !Objects.equals(before.fileKey(), after.fileKey()))
                throw refuse(Code.FILES_CHANGED, "A protected native save changed during the audit.");
            stamps.add(new Stamp(file.getFileName().toString(), bytes.length, before.lastModifiedTime(),
                    before.fileKey() == null ? "" : before.fileKey().toString(), digest(bytes)));
        }
        var ecology = MonsterSocietySavedData.readOfflineSnapshot(
                root.resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat"), seed);
        return new Snapshot(stamps, incidentSnapshot(ecology, seed));
    }

    private static List<Incident> incidentSnapshot(CompoundTag nativeOwner, long seed) throws Refusal {
        if (nativeOwner == null || !nativeOwner.getAllKeys().equals(Set.of("schema", "state"))
                || !nativeOwner.contains("schema", Tag.TAG_INT) || nativeOwner.getInt("schema") != 1
                || !nativeOwner.contains("state", Tag.TAG_BYTE_ARRAY))
            throw refuse(Code.ECOLOGY_DEPENDENCY, "The original ecology owner schema cannot be verified.");
        byte[] encoded = nativeOwner.getByteArray("state");
        var state = MonsterSocietyState.decode(encoded);
        if (state.seed() != seed || !Arrays.equals(encoded, state.encode()))
            throw refuse(Code.ECOLOGY_DEPENDENCY, "The ecology candidate is foreign or noncanonical.");
        if (state.physicalGuards() != 0 || state.summary().pending())
            throw refuse(Code.ECOLOGY_DEPENDENCY, "Native ecology still owns physical leases or incomplete work.");
        var incidents = new ArrayList<Incident>();
        for (var incident : state.disasters().incidents()) {
            if (incident.phase() != MonsterDisasters.Phase.RESOLVED || !incident.nativeResolved()
                    || !state.disasters().canResolve(state, incident.id()))
                throw refuse(Code.ECOLOGY_DEPENDENCY, "A native crisis still owns campaign availability or unresolved outcomes.");
            incidents.add(new Incident(incident.id(), MonsterChronicleSource.rootId(incident), incident.name(), incident.rank(),
                    incident.anchor(), incident.startedDay(), incident.detectedDay(), incident.clearedDay(), incident.civilEpisode(),
                    incident.phase(), incident.nativeResolved(), incident.members(), incident.responders(),
                    incident.members().stream().map(MonsterDisasters.Member::id).filter(incident::hasConfirmedLoss).toList()));
        }
        return List.copyOf(incidents);
    }

    private static ListTag encodeIncidents(List<Incident> incidents) {
        var rows = new ListTag();
        for (var incident : incidents) {
            var row = new CompoundTag(); row.putUUID("id", incident.id()); row.putUUID("root", incident.root());
            row.putString("name", incident.name()); row.putInt("rank", incident.rank());
            row.putInt("x", incident.anchor().x()); row.putInt("y", incident.anchor().y()); row.putInt("z", incident.anchor().z());
            row.putLong("started", incident.startedDay()); row.putLong("detected", incident.detectedDay());
            row.putLong("cleared", incident.clearedDay()); row.putInt("episode", incident.episode());
            row.putString("phase", incident.phase().name()); row.putBoolean("native_resolved", incident.nativeResolved());
            var members = new ListTag();
            for (var member : incident.members()) {
                var entry = new CompoundTag(); entry.putUUID("id", member.id()); entry.putString("species", member.species().name());
                entry.putLong("observed_day", member.observedDay()); entry.putString("status", member.status().name());
                if (member.home() != null) { entry.putInt("home_x", member.home().x()); entry.putInt("home_z", member.home().z()); }
                members.add(entry);
            }
            row.put("members", members); row.put("responders", uuids(incident.responders())); row.put("losses", uuids(incident.losses()));
            rows.add(row);
        }
        return rows;
    }
    private static ListTag uuids(List<UUID> values) {
        var result = new ListTag();
        for (var value : values) { var row = new CompoundTag(); row.putUUID("id", value); result.add(row); }
        return result;
    }

    private static void inspectSociety(CompoundTag envelope, long seed, List<Incident> incidents) throws Refusal {
        if (!envelope.getAllKeys().equals(Set.of("data", "DataVersion"))
                || !envelope.contains("data", Tag.TAG_COMPOUND)
                || !envelope.contains("DataVersion", Tag.TAG_INT) || envelope.getInt("DataVersion") <= 0)
            throw refuse(Code.SOCIETY_UNAVAILABLE, "The original native Society envelope is unsupported.");
        var data = envelope.getCompound("data");
        if (!data.contains("dataVersion", Tag.TAG_INT) || data.getInt("dataVersion") != PINNED_SOCIETY_VERSION
                || !data.contains("lastSimulationTick", Tag.TAG_LONG) || data.getLong("lastSimulationTick") < -1
                || !data.contains("simulationCycle", Tag.TAG_LONG) || data.getLong("simulationCycle") < 0
                || !booleanField(data, "worldAgeInitialized") || !booleanField(data, "worldAgeCatchUpPrepared")
                || !data.contains("initialWorldDay", Tag.TAG_LONG))
            throw refuse(Code.SOCIETY_UNAVAILABLE, "The native Society revision and activity checkpoints require normal recovery first.");
        if (!data.getBoolean("worldAgeInitialized") || data.getBoolean("worldAgeCatchUpPrepared")
                || data.getLong("initialWorldDay") != -1)
            throw refuse(Code.SOCIETY_INITIALIZATION, "Native Society age initialization must finish before offline calendar changes.");

        var detached = new Services();
        SocietyServicesStorage.read(detached, data);
        if (detached.quarantine != null)
            throw refuse(Code.SOCIETY_UNAVAILABLE, "Native Society service records are preserved read-only.");
        var history = ChronicleStorage.read(data);
        if (history.status() == ChronicleStorage.Status.QUARANTINED)
            throw refuse(Code.HISTORY_UNAVAILABLE, "The native world chronology is preserved read-only.");
        if (history.status() == ChronicleStorage.Status.ABSENT) return;
        var chronicle = history.chronicle();
        if (chronicle.seed() != seed || chronicle.startCycle() > data.getLong("simulationCycle"))
            throw refuse(Code.HISTORY_UNAVAILABLE, "World chronology identity or native source cycle cannot be verified.");
        var story = StoryTimeProtection.inspect(chronicle);
        if (!story.safe()) throw refuse(Code.ACTIVE_STORY, story.reason());

        Set<UUID> nativeRoots = new HashSet<>(); incidents.forEach(incident -> nativeRoots.add(incident.root()));
        Set<UUID> resolvedRoots = new HashSet<>();
        for (var event : chronicle.snapshot().events())
            if (event.kind() == WorldChronicle.Kind.MONSTER_RESOLUTION_OBSERVED
                    && event.origin() == WorldChronicle.Origin.COMMITTED && event.visibility() == WorldChronicle.Visibility.PUBLIC
                    && event.subjects().isEmpty() && event.causes().size() == 1)
                resolvedRoots.add(event.causes().getFirst());
        for (var event : chronicle.snapshot().events()) {
            if (event.kind() == WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED
                    && (!nativeRoots.contains(event.id()) && !resolvedRoots.contains(event.id())
                    || event.origin() != WorldChronicle.Origin.COMMITTED || event.visibility() != WorldChronicle.Visibility.PUBLIC
                    || !event.subjects().isEmpty() || !event.causes().isEmpty()))
                throw refuse(Code.CAMPAIGN_AVAILABILITY, "A retained incident requires its original completion path before offline ecology changes.");
            if (event.kind() != WorldChronicle.Kind.STORY_CASE_AVAILABLE) continue;
            UUID player = event.subjects().getFirst(), caseId = event.subjects().get(1);
            if (!event.id().equals(StoryObjectives.caseRoot(player, caseId)))
                throw refuse(Code.CAMPAIGN_AVAILABILITY, "A private investigation context has an unverifiable identity.");
            var status = StoryObjectives.status(chronicle, player, event.id(), StoryObjectives.Type.INVESTIGATION);
            if (status == StoryObjectives.Status.NOT_STARTED && (detached.state == null
                    || detached.state.civic().investigations().stream().noneMatch(investigation -> investigation.id().equals(caseId))))
                throw refuse(Code.CAMPAIGN_AVAILABILITY, "A retained private investigation needs its original native case owner.");
        }
    }

    private static final class Services implements SocietyServicesCarrier {
        SocietyServicesState state; Tag quarantine;
        public SocietyServicesState hg$getServices() { return state; }
        public void hg$setServices(SocietyServicesState state) { this.state = state; }
        public Tag hg$getQuarantinedServices() { return quarantine; }
        public void hg$setQuarantinedServices(Tag original) { quarantine = original; }
    }
    private static BasicFileAttributes attributes(Path file) throws IOException {
        return Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    }
    private static boolean booleanField(CompoundTag data, String key) {
        return data.contains(key, Tag.TAG_BYTE) && (data.getByte(key) == 0 || data.getByte(key) == 1);
    }
    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static Check safe() { return new Check(Code.SAFE, "Player dependencies and unselected native owners remain protected."); }
    private static Check blocked(Code code, String reason) { return new Check(code, reason); }
    private static Result failed(Code code, String reason) { return new Result(blocked(code, reason), null); }
    private static Refusal refuse(Code code, String reason) { return new Refusal(code, reason); }
    private OfflineCalendarWorldProtection() {}
}
