package com.huntersandgates.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyCodec;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Actual compressed NBT and filesystem transactions; not native earned progression. */
class SharedProgressionAdoptionTest {
    @TempDir Path directory;
    private Path world,backup,policy;
    private CompoundTag original;

    private void seed() throws Exception {
        world=directory.resolve("world"); backup=directory.resolve("backup");
        Files.createDirectories(world.resolve("data")); Files.createDirectory(world.resolve("playerdata"));
        Files.write(world.resolve("session.lock"),new byte[]{1,2,3});
        Files.writeString(world.resolve("level.dat"),"opaque actual backup owner");
        Files.writeString(world.resolve("playerdata/earned-player.dat"),"native points, XP, custody, job and claims must remain byte-identical");
        var rules=new PowerPolicy(Map.of(),PowerPolicy.pools(1,0,0,0,0),PowerPolicy.pools(1,0,0,0,0),
                new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.BALANCED,PowerMastery.MASTER),
                new PowerPolicy.PlayerStart(PowerPolicy.StartMode.RANDOM,PowerPolicy.Rarity.COMMON,""));
        var data=new CompoundTag(); data.putInt("schema",1); data.putLong("revision",7);
        data.putBoolean("legacy_unique_blocked",false); data.putString("policy_json",PowerPolicyCodec.write(rules));
        data.put("holdings",new ListTag()); data.putString("opaque_earned_history","never rewrite unrelated fields");
        original=new CompoundTag(); original.putInt("DataVersion",3955); original.put("data",data);
        policy=world.resolve("data/huntersgates_world_powers.dat"); NbtIo.writeCompressed(original,policy);
    }

    private static JsonObject bytes(Path path) throws Exception {
        byte[] value=Files.readAllBytes(path); var result=new JsonObject(); result.addProperty("size",value.length);
        result.addProperty("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value))); return result;
    }

    private void backup() throws Exception {
        Files.createDirectories(backup.resolve("world/data")); Files.createDirectory(backup.resolve("world/playerdata"));
        var files=new JsonObject();
        for(String name:new String[]{"data/huntersgates_world_powers.dat","level.dat","playerdata/earned-player.dat"}) {
            Files.copy(world.resolve(name),backup.resolve("world").resolve(name)); files.add(name,bytes(world.resolve(name)));
        }
        var manifest=new JsonObject(); manifest.addProperty("schema",1);
        var directories=new JsonArray(); directories.add("data"); directories.add("playerdata");
        manifest.add("directories",directories); manifest.add("files",files);
        Files.writeString(backup.resolve("manifest.json"),manifest.toString());
    }

    private void rejectWithoutWrite() throws Exception {
        NbtIo.writeCompressed(original,policy);
        backup();
        byte[] before=Files.readAllBytes(policy);
        assertAll(
            ()->assertThrows(IllegalArgumentException.class,()->SharedProgressionAdoption.migrate(world,null,false)),
            ()->assertThrows(IllegalArgumentException.class,()->SharedProgressionAdoption.migrate(world,backup,true)),
            ()->assertArrayEquals(before,Files.readAllBytes(policy)),
            ()->assertArrayEquals(before,Files.readAllBytes(backup.resolve("world/data/huntersgates_world_powers.dat"))));
    }

    @Test void corruptAuthorityCannotPassEitherPhaseEvenWithMatchingBackup() throws Exception {
        seed();
        var ledger=new CompoundTag();
        ledger.putInt("schema",5);ledger.putLong("revision",1);
        original.getCompound("data").put("authority_v1",ledger);
        rejectWithoutWrite();
    }

    @Test void orphanedRangedVersionCannotPassEitherPhase() throws Exception {
        seed();
        original.getCompound("data").putInt("sans_ranged_version",1);
        rejectWithoutWrite();
    }

    @Test void futureLedgerRevisionCannotBecomeValidByIncrementingPolicy() throws Exception {
        seed();
        var ledger=com.huntersandgates.policy.AuthorityLedgerCodec.write(
                com.huntersandgates.policy.AuthorityLedger.empty());
        ledger.putLong("revision",8);
        original.getCompound("data").put("authority_v1",ledger);
        rejectWithoutWrite();
    }

    @Test void currentLedgerIsPreservedOnMetadataAdoption() throws Exception {
        seed();
        var ledger=com.huntersandgates.policy.AuthorityLedgerCodec.write(
                com.huntersandgates.policy.AuthorityLedger.empty());
        original.getCompound("data").put("authority_v1",ledger);
        NbtIo.writeCompressed(original,policy);
        backup();
        assertEquals("PREFLIGHT_ONLY",SharedProgressionAdoption.migrate(world,null,false).get("status").getAsString());
        assertEquals("ADOPTED_FOR_NEXT_START",SharedProgressionAdoption.migrate(world,backup,true).get("status").getAsString());
        var after=NbtIo.readCompressed(policy,NbtAccounter.create(16*1024*1024)).getCompound("data");
        assertEquals(ledger,after.getCompound("authority_v1"));
        assertTrue(com.huntersandgates.policy.PowerPolicySavedData.load(after,null).healthy());
    }

    @Test void rangedTransitionPreservesPreviouslyQualifiedLedgerAndUnknownData() throws Exception {
        seed();
        var saved=original.getCompound("data");
        saved.putInt("shared_progression_version",1);
        saved.put("authority_v1",com.huntersandgates.policy.AuthorityLedgerCodec.write(
                com.huntersandgates.policy.AuthorityLedger.empty()));
        NbtIo.writeCompressed(original,policy);
        backup();
        assertEquals("PREFLIGHT_ONLY",SharedProgressionAdoption.migrateRanged(world,null,false).get("status").getAsString());
        SharedProgressionAdoption.migrateRanged(world,backup,true);
        var actual=NbtIo.readCompressed(policy,NbtAccounter.create(16*1024*1024));
        var expected=original.copy();
        var changed=expected.getCompound("data");
        changed.putInt("schema",2);changed.putInt("sans_ranged_version",1);changed.putLong("revision",8);
        assertEquals(expected,actual);
        assertTrue(com.huntersandgates.policy.PowerPolicySavedData.load(actual.getCompound("data"),null).healthy());
        assertEquals(original,NbtIo.readCompressed(backup.resolve("world/data/huntersgates_world_powers.dat"),
                NbtAccounter.create(16*1024*1024)));
    }

    @Test void preflightAndMissingBackupNeverWrite() throws Exception {
        seed(); byte[] before=Files.readAllBytes(policy);
        assertEquals("PREFLIGHT_ONLY",SharedProgressionAdoption.migrate(world,null,false).get("status").getAsString());
        assertThrows(IllegalArgumentException.class,()->SharedProgressionAdoption.migrate(world,null,true));
        assertArrayEquals(before,Files.readAllBytes(policy));
    }

    @Test void metadataOnlyAdoptionRetainsOpaqueNativeOwnersAndIsIdempotent() throws Exception {
        seed(); backup(); byte[] player=Files.readAllBytes(world.resolve("playerdata/earned-player.dat"));
        assertEquals("ADOPTED_FOR_NEXT_START",SharedProgressionAdoption.migrate(world,backup,true).get("status").getAsString());
        var adopted=NbtIo.readCompressed(policy,NbtAccounter.create(16*1024*1024));
        assertEquals(1,adopted.getCompound("data").getInt("shared_progression_version"));
        assertEquals(8,adopted.getCompound("data").getLong("revision"));
        var expected=original.copy(); expected.getCompound("data").putInt("shared_progression_version",1);
        expected.getCompound("data").putLong("revision",8); assertEquals(expected,adopted);
        assertArrayEquals(player,Files.readAllBytes(world.resolve("playerdata/earned-player.dat")));
        assertEquals(original,NbtIo.readCompressed(backup.resolve("world/data/huntersgates_world_powers.dat"),NbtAccounter.create(16*1024*1024)));
        byte[] after=Files.readAllBytes(policy);
        assertEquals("ALREADY_ADOPTED",SharedProgressionAdoption.migrate(world,backup,true).get("status").getAsString());
        assertArrayEquals(after,Files.readAllBytes(policy));
    }

    @Test void changedNativePlayerFileOrTamperedBackupCannotAuthorizeMigration() throws Exception {
        seed(); backup(); byte[] before=Files.readAllBytes(policy);
        Files.writeString(world.resolve("playerdata/earned-player.dat"),"new legitimate native progress since backup");
        assertThrows(IllegalStateException.class,()->SharedProgressionAdoption.migrate(world,backup,true));
        assertArrayEquals(before,Files.readAllBytes(policy));
        Files.copy(backup.resolve("world/playerdata/earned-player.dat"),world.resolve("playerdata/earned-player.dat"),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(backup.resolve("world/playerdata/earned-player.dat"),"tampered backup");
        assertThrows(IllegalStateException.class,()->SharedProgressionAdoption.migrate(world,backup,true));
        assertArrayEquals(before,Files.readAllBytes(policy));
    }

    @Test void activeWorldLockCannotBeBypassed() throws Exception {
        seed(); backup(); byte[] before=Files.readAllBytes(policy);
        try(var channel=FileChannel.open(world.resolve("session.lock"),StandardOpenOption.READ,StandardOpenOption.WRITE);
            var held=channel.lock()) {
            assertThrows(java.nio.channels.OverlappingFileLockException.class,()->SharedProgressionAdoption.migrate(world,backup,true));
        }
        assertArrayEquals(before,Files.readAllBytes(policy));
    }

    @Test void futureVersionAndExhaustedRevisionPreserveOriginal() throws Exception {
        seed();
        for(boolean future:new boolean[]{true,false}) {
            var invalid=original.copy();
            if(future) invalid.getCompound("data").putInt("shared_progression_version",2);
            else invalid.getCompound("data").putLong("revision",Long.MAX_VALUE);
            NbtIo.writeCompressed(invalid,policy); byte[] before=Files.readAllBytes(policy);
            assertThrows(IllegalArgumentException.class,()->SharedProgressionAdoption.migrate(world,null,true));
            assertArrayEquals(before,Files.readAllBytes(policy));
        }
    }
}
