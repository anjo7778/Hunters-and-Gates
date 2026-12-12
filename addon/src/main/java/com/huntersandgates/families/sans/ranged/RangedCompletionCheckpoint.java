package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.JudgmentCompletion;
import com.huntersandgates.policy.PowerPolicyServer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;

/** Checkpoints the original native dungeon and player owners. Neither path
 * restores an actor snapshot, refills resources or recreates a missing item. */
final class RangedCompletionCheckpoint {
    private static final String PERSISTED = "PlayerPersisted", KEY = "huntersgates:judgment_completion";
    private static final System.Logger LOG = System.getLogger(RangedCompletionCheckpoint.class.getName());
    private RangedCompletionCheckpoint() {}

    static final class NativeVictory {
        final RangedCompletionEncounter original;
        final UUID receipt = UUID.randomUUID();
        final int tick;
        private final CompoundTag expected;
        private NativeVictory(RangedCompletionEncounter original, CompoundTag expected) {
            this.original = original; this.expected = expected.copy(); tick = original.owner.server.getTickCount();
        }
        boolean current() {
            return original.owner.server.isSameThread() && original.owner.server.getTickCount() == tick
                    && original.completedOriginal() && expected.equals(original.saved.save(new CompoundTag(), original.owner.server.registryAccess()));
        }
    }
    static NativeVictory nativeVictory(RangedCompletionEncounter original) {
        if (original == null || !original.completedOriginal()) return null;
        var server = original.owner.server;
        try {
            var expected = original.saved.save(new CompoundTag(), server.registryAccess());
            original.saved.setDirty(); server.overworld().getDataStorage().save(); IOUtilities.waitUntilIOWorkerComplete();
            // Pinned SLR1.3.3 DungeonInstanceSavedData.get(server) owns this exact overworld file.
            var path = server.getWorldPath(LevelResource.ROOT).resolve("data/sololeveling_dungeon_instances.dat");
            var disk = readForced(path, 64L * 1024 * 1024);
            if (!disk.contains("data", Tag.TAG_COMPOUND) || !expected.equals(disk.getCompound("data"))) return null;
            var proof = new NativeVictory(original, expected); return proof.current() ? proof : null;
        } catch (Exception | LinkageError unavailable) {
            LOG.log(System.Logger.Level.WARNING, "Original dungeon completion checkpoint did not settle: " + unavailable); return null;
        }
    }
    static final class PlayerCompletion {
        final ServerPlayer owner;
        final JudgmentCompletion original;
        final UUID receipt;
        private final CompoundTag marker;
        private final int tick;
        private PlayerCompletion(ServerPlayer owner, JudgmentCompletion original, CompoundTag marker) {
            this.owner = owner; this.original = original; this.marker = marker.copy();
            receipt = marker.getUUID("receipt"); tick = owner.server.getTickCount();
        }
        boolean current() {
            return owner.server.isSameThread() && owner.server.getTickCount() == tick && owner.isAlive() && !owner.isRemoved()
                    && owner.server.getPlayerList().getPlayer(owner.getUUID()) == owner && owner.serverLevel().getEntity(owner.getUUID()) == owner
                    && PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID()).orElse(null) == original
                    && marker.equals(owner.getPersistentData().getCompound(PERSISTED).get(KEY));
        }
    }
    static PlayerCompletion player(ServerPlayer owner, JudgmentCompletion original) {
        if (owner == null || original == null || !owner.server.isSameThread() || original.completed()
                || original.victory().isEmpty() || !original.owner().equals(owner.getUUID())
                || !PowerPolicyServer.authorityHealthy(owner.server)
                || PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID()).orElse(null) != original) return null;
        var root = owner.getPersistentData();
        if (root.contains(PERSISTED) && !root.contains(PERSISTED, Tag.TAG_COMPOUND)) return null;
        var data = root.getCompound(PERSISTED); CompoundTag marker;
        if (data.contains(KEY)) {
            if (!data.contains(KEY, Tag.TAG_COMPOUND) || !matches(data.getCompound(KEY), original)) return null;
            marker = data.getCompound(KEY).copy();
        } else {
            marker = new CompoundTag(); marker.putInt("schema", 1); marker.putUUID("owner", owner.getUUID());
            marker.putUUID("portfolio", original.identity()); marker.putUUID("parent", original.parentAttempt());
            marker.putUUID("parent_return", original.parentReturn()); marker.putUUID("receipt", UUID.randomUUID());
            data.put(KEY, marker); root.put(PERSISTED, data);
        }
        if (!LastJudgmentNativeCheckpoint.player(owner)) return null;
        var proof = new PlayerCompletion(owner, original, marker); return proof.current() ? proof : null;
    }
    static boolean owns(ServerPlayer owner, JudgmentCompletion original) {
        if (owner == null || original == null || !original.completed() || !owner.getUUID().equals(original.owner())) return false;
        var root = owner.getPersistentData();
        if (!root.contains(PERSISTED, Tag.TAG_COMPOUND) || !root.getCompound(PERSISTED).contains(KEY, Tag.TAG_COMPOUND)) return false;
        var marker = root.getCompound(PERSISTED).getCompound(KEY);
        return matches(marker, original) && original.completion().orElseThrow().receipt().equals(marker.getUUID("receipt"));
    }
    private static boolean matches(CompoundTag marker, JudgmentCompletion original) {
        return marker.getAllKeys().equals(Set.of("schema", "owner", "portfolio", "parent", "parent_return", "receipt"))
                && marker.contains("schema", Tag.TAG_INT) && marker.getInt("schema") == 1
                && marker.hasUUID("owner") && original.owner().equals(marker.getUUID("owner"))
                && marker.hasUUID("portfolio") && original.identity().equals(marker.getUUID("portfolio"))
                && marker.hasUUID("parent") && original.parentAttempt().equals(marker.getUUID("parent"))
                && marker.hasUUID("parent_return") && original.parentReturn().equals(marker.getUUID("parent_return"))
                && marker.hasUUID("receipt") && !marker.getUUID("receipt").equals(new UUID(0, 0));
    }
    private static CompoundTag readForced(Path path, long maximum) throws java.io.IOException {
        var normalized = path.toAbsolutePath().normalize();
        if (!path.toRealPath().equals(normalized)) throw new java.io.IOException("Linked native checkpoint refused");
        var before = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!before.isRegularFile() || before.isSymbolicLink() || before.size() < 1 || before.size() > maximum)
            throw new java.io.IOException("Invalid bounded native checkpoint");
        try (var channel = FileChannel.open(path, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) { channel.force(true); }
        CompoundTag result;
        try (var channel = FileChannel.open(path, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS); var input = Channels.newInputStream(channel)) {
            result = NbtIo.readCompressed(input, NbtAccounter.create(maximum));
        }
        var after = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!Objects.equals(before.fileKey(), after.fileKey()) || before.size() != after.size()
                || !before.lastModifiedTime().equals(after.lastModifiedTime())) throw new java.io.IOException("Native checkpoint changed during verification");
        return result;
    }
}
