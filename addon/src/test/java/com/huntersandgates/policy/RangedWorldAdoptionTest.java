package com.huntersandgates.policy;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.families.sans.ranged.RangedWorldVersion;
import com.huntersandgates.progression.SharedProgressionAdoption;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Actual compressed native policy NBT and file/lock/backup transactions.
 * Player payloads are opaque fixtures; no native server, real actor migration,
 * earned trial or playable ranged acceptance is claimed. Staged/unpublished. */
class RangedWorldAdoptionTest {
    @TempDir Path directory;
    private Path world,backup,policy;
    private CompoundTag original;
    private void seed()throws Exception{
        world=directory.resolve("world");backup=directory.resolve("backup");
        for(String name:new String[]{"data","empty-owned","playerdata"})Files.createDirectories(world.resolve(name));
        Files.write(world.resolve("session.lock"),new byte[]{1,2,3});Files.writeString(world.resolve("level.dat"),"opaque native level fixture");
        Files.writeString(world.resolve("playerdata/earned-player.dat"),"opaque original raw XP, SP, custody and claims must remain byte-identical");
        var owner=new PowerPolicySavedData(PowerPolicy.defaults(),true);
        assertTrue(owner.observe(PowerHolder.player(UUID.fromString("ac4d21d7-0354-4be1-a74e-90f98fc6995c")),"sans"));
        var data=owner.save(new CompoundTag(),null);data.putInt("shared_progression_version",1);data.putLong("revision",7);
        data.putString("opaque_earned_history","retain original complete content");
        data.getList("holdings",10).getCompound(0).putLong("opaque_native_owner_field",5_000_000_001L);
        original=new CompoundTag();original.putInt("DataVersion",3955);original.put("data",data);
        policy=world.resolve("data/huntersgates_world_powers.dat");NbtIo.writeCompressed(original,policy);
    }
    private static JsonObject bytes(Path file)throws Exception{
        var raw=Files.readAllBytes(file);var value=new JsonObject();value.addProperty("size",raw.length);
        value.addProperty("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw)));return value;
    }
    private void backup()throws Exception{
        var directories=new JsonArray();
        for(String name:new String[]{"data","empty-owned","playerdata"}){
            Files.createDirectories(backup.resolve("world").resolve(name));directories.add(name);
        }
        var files=new JsonObject();
        for(String name:new String[]{"data/huntersgates_world_powers.dat","level.dat","playerdata/earned-player.dat"}){
            Files.copy(world.resolve(name),backup.resolve("world").resolve(name));files.add(name,bytes(world.resolve(name)));
        }
        var manifest=new JsonObject();manifest.addProperty("schema",1);manifest.add("directories",directories);manifest.add("files",files);
        Files.writeString(backup.resolve("manifest.json"),manifest.toString());
    }
    @Test void preflightAndMissingCompleteBackupNeverWrite()throws Exception{
        seed();byte[] before=Files.readAllBytes(policy);
        assertEquals("PREFLIGHT_ONLY",SharedProgressionAdoption.migrateRanged(world,null,false).get("status").getAsString());
        assertThrows(IllegalArgumentException.class,()->SharedProgressionAdoption.migrateRanged(world,null,true));
        assertArrayEquals(before,Files.readAllBytes(policy));
    }
    @Test void rangedAdoptionChangesOnlySchemaVersionAndRevisionAndCannotGrantActorProgression()throws Exception{
        seed();backup();byte[] player=Files.readAllBytes(world.resolve("playerdata/earned-player.dat"));
        var result=SharedProgressionAdoption.migrateRanged(world,backup,true);
        assertEquals("ADOPTED_FOR_NEXT_START",result.get("status").getAsString());
        assertFalse(result.get("actor_custody_or_authority_granted").getAsBoolean());
        assertFalse(result.get("raw_player_or_npc_files_modified").getAsBoolean());
        var expected=original.copy();expected.getCompound("data").putInt("schema",2);
        expected.getCompound("data").putInt(RangedWorldVersion.KEY,1);expected.getCompound("data").putLong("revision",8);
        assertEquals(expected,NbtIo.readCompressed(policy,NbtAccounter.create(16*1024*1024)));
        assertArrayEquals(player,Files.readAllBytes(world.resolve("playerdata/earned-player.dat")));
        assertEquals(original,NbtIo.readCompressed(backup.resolve("world/data/huntersgates_world_powers.dat"),NbtAccounter.create(16*1024*1024)));
        assertTrue(Files.isDirectory(backup.resolve("world/empty-owned")));
        byte[] adopted=Files.readAllBytes(policy);
        assertEquals("ALREADY_ADOPTED",SharedProgressionAdoption.migrateRanged(world,null,true).get("status").getAsString());
        assertArrayEquals(adopted,Files.readAllBytes(policy));
        assertThrows(IllegalArgumentException.class,()->SharedProgressionAdoption.migrate(world,null,false));
    }
    @Test void changedOriginalOrTamperedBackupCannotAuthorizeRangedAdoption()throws Exception{
        seed();backup();byte[] before=Files.readAllBytes(policy);
        Files.writeString(world.resolve("playerdata/earned-player.dat"),"legitimate newer native progress");
        assertThrows(IllegalStateException.class,()->SharedProgressionAdoption.migrateRanged(world,backup,true));
        assertArrayEquals(before,Files.readAllBytes(policy));
        Files.copy(backup.resolve("world/playerdata/earned-player.dat"),world.resolve("playerdata/earned-player.dat"),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(backup.resolve("world/playerdata/earned-player.dat"),"tampered backup");
        assertThrows(IllegalStateException.class,()->SharedProgressionAdoption.migrateRanged(world,backup,true));
        assertArrayEquals(before,Files.readAllBytes(policy));
    }
    @Test void missingEmptyDirectoryIsNotACompleteBackup()throws Exception{
        seed();backup();byte[] before=Files.readAllBytes(policy);
        Files.delete(backup.resolve("world/empty-owned"));
        assertThrows(IllegalStateException.class,()->SharedProgressionAdoption.migrateRanged(world,backup,true));
        assertArrayEquals(before,Files.readAllBytes(policy));
    }
    @Test void anActuallyHeldNativeWorldLockPreventsAnyRangedWrite()throws Exception{
        seed();backup();byte[] before=Files.readAllBytes(policy);
        try(var channel=FileChannel.open(world.resolve("session.lock"),StandardOpenOption.READ,StandardOpenOption.WRITE);var held=channel.lock()){
            assertThrows(java.nio.channels.OverlappingFileLockException.class,()->SharedProgressionAdoption.migrateRanged(world,backup,true));
        }
        assertArrayEquals(before,Files.readAllBytes(policy));
    }
    @Test void missingSharedFoundationFutureOrMalformedMetadataIsRetainedExactly()throws Exception{
        seed();
        for(int variant=0;variant<6;variant++){
            var invalid=original.copy();var data=invalid.getCompound("data");
            switch(variant){
                case 0->data.putInt("shared_progression_version",0);
                case 1->data.putInt("schema",3);
                case 2->{data.putInt("schema",2);data.putInt(RangedWorldVersion.KEY,2);}
                case 3->data.putString(RangedWorldVersion.KEY,"1");
                case 4->data.putLong("revision",Long.MAX_VALUE);
                case 5->data.getList("holdings",10).getCompound(0).putString("holder","unknown-native-owner");
            }
            NbtIo.writeCompressed(invalid,policy);byte[] before=Files.readAllBytes(policy);
            assertThrows(IllegalArgumentException.class,()->SharedProgressionAdoption.migrateRanged(world,null,true));
            assertArrayEquals(before,Files.readAllBytes(policy));
        }
    }
}
