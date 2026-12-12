package com.huntersandgates.monarch;

import com.huntersandgates.mixin.AuthorityLevelStorageAccess;
import com.huntersandgates.mixin.RangedPlayerSaveAccess;
import com.huntersandgates.policy.MonarchAuthorityJourney;
import com.huntersandgates.policy.PowerPolicyServer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.IOUtilities;

/** Original player/world checkpoints. No snapshot is ever restored into a
 * character, and a caller-created tag cannot become the opaque return proof. */
final class MonarchAuthorityNativeCheckpoint {
    private static final String KEY = "huntersgates:monarch_returns_v1";
    private static final String PERSISTED = "PlayerPersisted";
    private static final System.Logger LOG = System.getLogger(MonarchAuthorityNativeCheckpoint.class.getName());
    private MonarchAuthorityNativeCheckpoint() {}

    static final class ReturnProof {
        final ServerPlayer owner;
        final MonarchAuthorityJourney original;
        final UUID receipt;
        final long tick;
        private final Vec3 position;
        private final CompoundTag marker;
        private ReturnProof(ServerPlayer owner, MonarchAuthorityJourney original, UUID receipt, CompoundTag marker) {
            this.owner = owner; this.original = original; this.receipt = receipt; this.marker = marker.copy();
            tick = owner.server.overworld().getGameTime(); position = owner.position();
        }
        boolean current() {
            return owner.server.isSameThread() && owner.server.getPlayerList().getPlayer(owner.getUUID()) == owner
                    && owner.serverLevel() == owner.server.overworld() && owner.serverLevel().getEntity(owner.getUUID()) == owner
                    && owner.isAlive() && !owner.isRemoved() && owner.position().equals(position)
                    && owner.server.overworld().getGameTime() == tick
                    && marker.equals(owner.getPersistentData().getCompound(PERSISTED).getCompound(KEY).get(key(original)));
        }
    }

    static Optional<ReturnProof> returned(ServerPlayer player, MonarchAuthorityJourney original) {
        if (player == null || original == null || !player.server.isSameThread() || !original.returnPending()
                || !original.owner().equals(player.getUUID()) || player.serverLevel() != player.server.overworld()
                || !MonarchAuthorityArena.safe(player.serverLevel(), player, player.position())
                || !PowerPolicyServer.authorityHealthy(player.server)
                || PowerPolicyServer.authorityLedger(player.server).monarchJourneys().get(original.attempt()) != original)
            return Optional.empty();
        var root = player.getPersistentData();
        if (root.contains(PERSISTED) && !root.contains(PERSISTED, Tag.TAG_COMPOUND)) return Optional.empty();
        var data = root.getCompound(PERSISTED);
        if (data.contains(KEY) && !data.contains(KEY, Tag.TAG_COMPOUND)) return Optional.empty();
        var returns=data.getCompound(KEY);if(!validReturns(returns,player.getUUID()))return Optional.empty();
        UUID receipt = UUID.randomUUID(); var marker = new CompoundTag(); marker.putInt("schema", 1);
        marker.putUUID("owner", player.getUUID()); marker.putUUID("attempt", original.attempt()); marker.putUUID("receipt", receipt);
        returns.put(key(original),marker);data.put(KEY,returns);root.put(PERSISTED,data);
        if (!player(player)) return Optional.empty();
        var proof = new ReturnProof(player, original, receipt, marker);
        return proof.current() ? Optional.of(proof) : Optional.empty();
    }

    static boolean player(ServerPlayer player) {
        if (player == null || player.server == null || !player.server.isSameThread() || player.connection == null
                || player.server.getPlayerList().getPlayer(player.getUUID()) != player) return false;
        try {
            var expected = player.saveWithoutId(new CompoundTag());
            ((RangedPlayerSaveAccess) player.server.getPlayerList()).huntersgates$saveRangedActor(player);
            IOUtilities.waitUntilIOWorkerComplete();
            var path = player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getStringUUID() + ".dat");
            if (!matches(readForced(path, 32L * 1024 * 1024), expected)) return false;
            if (player.server.isSingleplayerOwner(player.getGameProfile())) {
                var integrated = player.server.getPlayerList().getSingleplayerData();
                if (!matches(integrated, expected)) return false;
                ((AuthorityLevelStorageAccess) player.server).huntersgates$authorityLevelStorage()
                        .saveDataTag(player.server.registryAccess(), player.server.getWorldData(), integrated);
                IOUtilities.waitUntilIOWorkerComplete();
                var root = readForced(player.server.getWorldPath(LevelResource.ROOT).resolve("level.dat"), 128L * 1024 * 1024);
                if (!root.contains("Data", Tag.TAG_COMPOUND) || !matches(root.getCompound("Data").getCompound("Player"), expected)) return false;
            }
            return matches(player.saveWithoutId(new CompoundTag()), expected);
        } catch (Exception | LinkageError unavailable) {
            LOG.log(System.Logger.Level.WARNING, "Original Monarch player checkpoint did not settle: " + unavailable);
            return false;
        }
    }

    /** Vanilla may add DataVersion. Every original actor field, including native
     * resource attachments, inventory and the real destination, must be retained. */
    static boolean matches(CompoundTag actual, CompoundTag expected) {
        return actual != null && expected != null && expected.hasUUID("UUID") && actual.hasUUID("UUID")
                && expected.getUUID("UUID").equals(actual.getUUID("UUID")) && expected.contains("Pos", Tag.TAG_LIST)
                && expected.contains("Dimension", Tag.TAG_STRING) && expected.contains("Inventory", Tag.TAG_LIST)
                && expected.getAllKeys().stream().allMatch(key -> Objects.equals(expected.get(key), actual.get(key)));
    }

    /** The original world certificate and the separately saved native player
     * return receipt must still agree. A decoded world tag alone cannot award. */
    static boolean ownsCertificate(ServerPlayer player, MonarchAuthorityJourney original) {
        if (player == null || original == null || !original.returnedVictory() || !original.owner().equals(player.getUUID())
                || original.returned().isEmpty()) return false;
        var root = player.getPersistentData();
        if (!root.contains(PERSISTED, Tag.TAG_COMPOUND)) return false;
        var saved = root.getCompound(PERSISTED);
        if (!saved.contains(KEY, Tag.TAG_COMPOUND)) return false;
        var returns=saved.getCompound(KEY);if(!validReturns(returns,player.getUUID()))return false;
        var marker=returns.getCompound(key(original));var receipt=original.returned().orElseThrow();
        return validMarker(marker, player.getUUID()) && original.attempt().equals(marker.getUUID("attempt"))
                && receipt.receipt().equals(marker.getUUID("receipt"));
    }

    private static String key(MonarchAuthorityJourney original){return original.monarch()+"/"+original.kind().name().toLowerCase(java.util.Locale.ROOT);}
    private static boolean validReturns(CompoundTag tag,UUID owner){
        if(tag.getAllKeys().size()>35)return false;
        for(var name:tag.getAllKeys()){
            var split=name.split("/",-1);
            if(split.length!=2||!MonarchAuthorityRules.IDENTITIES.contains(split[0])||!tag.contains(name,Tag.TAG_COMPOUND)
                    ||!validMarker(tag.getCompound(name),owner))return false;
            try{MonarchAuthorityJourney.Kind.valueOf(split[1].toUpperCase(java.util.Locale.ROOT));}catch(IllegalArgumentException invalid){return false;}
        }
        return true;
    }

    private static boolean validMarker(CompoundTag tag, UUID owner) {
        return tag.getAllKeys().equals(Set.of("schema", "owner", "attempt", "receipt"))
                && tag.contains("schema", Tag.TAG_INT) && tag.getInt("schema") == 1 && tag.hasUUID("owner")
                && owner.equals(tag.getUUID("owner")) && tag.hasUUID("attempt") && tag.hasUUID("receipt")
                && !tag.getUUID("attempt").equals(new UUID(0, 0)) && !tag.getUUID("receipt").equals(new UUID(0, 0));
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
