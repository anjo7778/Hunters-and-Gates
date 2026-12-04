package com.huntersandgates.evolution.time;

import com.huntersandgates.endgame.SystemObjectiveState;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static com.huntersandgates.evolution.time.OfflineCalendarPlayerProtection.Code.*;
import static org.junit.jupiter.api.Assertions.*;

class OfflineCalendarPlayerProtectionTest {
    @TempDir Path world;
    private static final UUID OWNER = new UUID(1, 2);
    private static final UUID OTHER = new UUID(3, 4);
    private static final SystemObjectiveState.Key OBJECTIVE = new SystemObjectiveState.Key(
            SystemObjectiveState.Kind.HIDDEN, new UUID(5, 6), 0);

    private static SystemObjectiveState active() {
        return new SystemObjectiveState().accept(OBJECTIVE, 10).orElseThrow();
    }
    private static CompoundTag player(UUID owner, SystemObjectiveState state) {
        var root = new CompoundTag(); root.putUUID("UUID", owner);
        root.putString("Dimension", "minecraft:overworld");
        var attachments = new CompoundTag();
        attachments.put(SavedPlayerTimeProtection.OBJECTIVES, state.save(owner));
        root.put(SavedPlayerTimeProtection.ATTACHMENTS, attachments);
        return root;
    }
    private void level(String name, CompoundTag player) throws Exception {
        var root = new CompoundTag(); var data = new CompoundTag();
        data.putLong("Time", 100); data.putLong("DayTime", 100);
        if (player != null) data.put("Player", player);
        root.put("Data", data); NbtIo.writeCompressed(root, world.resolve(name));
    }
    private Path saved(UUID owner, boolean backup, CompoundTag player) throws Exception {
        var directory = world.resolve("playerdata"); Files.createDirectories(directory);
        Path path = directory.resolve(owner + (backup ? ".dat_old" : ".dat"));
        NbtIo.writeCompressed(player, path); return path;
    }

    @Test void embeddedSingleplayerObjectiveBlocksWithoutAnyPlayerdataFile() throws Exception {
        level("level.dat", player(OWNER, active()));
        byte[] original = Files.readAllBytes(world.resolve("level.dat"));
        var result = OfflineCalendarPlayerProtection.inspect(world);
        assertEquals(ACTIVE_SYSTEM_OBJECTIVE, result.check().code());
        assertNull(result.audit());
        assertArrayEquals(original, Files.readAllBytes(world.resolve("level.dat")));
    }

    @Test void everySeparatePlayerIsCheckedWithoutAnOnlineOwnerExclusion() throws Exception {
        level("level.dat", player(OWNER, new SystemObjectiveState()));
        saved(OWNER, false, player(OWNER, new SystemObjectiveState()));
        saved(OTHER, false, player(OTHER, active()));
        assertEquals(ACTIVE_SYSTEM_OBJECTIVE, OfflineCalendarPlayerProtection.inspect(world).check().code());
    }

    @Test void healthyCompletedPrimaryDoesNotReactivateItsOlderBackup() throws Exception {
        var completed = active().finish(OBJECTIVE, SystemObjectiveState.Status.COMPLETED, 20).orElseThrow();
        level("level.dat", player(OWNER, completed));
        level("level.dat_old", player(OWNER, active()));
        saved(OTHER, false, player(OTHER, completed));
        saved(OTHER, true, player(OTHER, active()));
        var result = OfflineCalendarPlayerProtection.inspect(world);
        assertEquals(SAFE, result.check().code());
        assertNotNull(result.audit()); assertTrue(result.audit().unchanged());
    }

    @Test void orphanPlayerBackupOrWorldBackupRequiresRecovery() throws Exception {
        level("level.dat", null);
        var backup = saved(OTHER, true, player(OTHER, new SystemObjectiveState()));
        assertEquals(BACKUP_RECOVERY_REQUIRED, OfflineCalendarPlayerProtection.inspect(world).check().code());
        Files.delete(backup);
        Files.move(world.resolve("level.dat"), world.resolve("level.dat_old"));
        assertEquals(BACKUP_RECOVERY_REQUIRED, OfflineCalendarPlayerProtection.inspect(world).check().code());
    }

    @Test void missingOrMalformedWorldMetadataCannotBecomeAnEmptyPlayerSet() throws Exception {
        assertEquals(LEVEL_DATA_UNAVAILABLE, OfflineCalendarPlayerProtection.inspect(world).check().code());
        NbtIo.writeCompressed(new CompoundTag(), world.resolve("level.dat"));
        assertEquals(INVALID_LEVEL_DATA, OfflineCalendarPlayerProtection.inspect(world).check().code());
        var data = new CompoundTag(); data.putString("Player", "unknown");
        var root = new CompoundTag(); root.put("Data", data);
        NbtIo.writeCompressed(root, world.resolve("level.dat"));
        assertEquals(INVALID_LEVEL_DATA, OfflineCalendarPlayerProtection.inspect(world).check().code());
    }

    @Test void identitiesAndUnsupportedObjectiveFieldsFailBeforeAdmission() throws Exception {
        level("level.dat", null);
        Path path = saved(OWNER, false, player(OTHER, new SystemObjectiveState()));
        assertEquals(INVALID_PLAYER_IDENTITY, OfflineCalendarPlayerProtection.inspect(world).check().code());
        var root = player(OWNER, new SystemObjectiveState());
        root.getCompound(SavedPlayerTimeProtection.ATTACHMENTS).getCompound(SavedPlayerTimeProtection.OBJECTIVES)
                .putInt("future_objective_policy", 1);
        NbtIo.writeCompressed(root, path);
        assertEquals(INVALID_PLAYER_DATA, OfflineCalendarPlayerProtection.inspect(world).check().code());
    }

    @Test void sameSizeModificationWithRestoredMtimeStillInvalidatesAudit() throws Exception {
        level("level.dat", player(OWNER, new SystemObjectiveState()));
        Path path = saved(OTHER, false, player(OTHER, new SystemObjectiveState()));
        var result = OfflineCalendarPlayerProtection.inspect(world);
        assertTrue(result.check().safe());
        var time = Files.getLastModifiedTime(path); byte[] bytes = Files.readAllBytes(path);
        bytes[bytes.length - 1] ^= 1; Files.write(path, bytes); Files.setLastModifiedTime(path, time);
        assertEquals(FILES_CHANGED, result.audit().recheck().code());
    }

    @Test void addingRemovingOrReplacingRecordsInvalidatesTheOriginalAudit() throws Exception {
        level("level.dat", null);
        var original = OfflineCalendarPlayerProtection.inspect(world);
        assertTrue(original.check().safe());
        Path path = saved(OTHER, false, player(OTHER, new SystemObjectiveState()));
        assertFalse(original.audit().unchanged());
        var withPlayer = OfflineCalendarPlayerProtection.inspect(world);
        assertTrue(withPlayer.check().safe()); Files.delete(path);
        assertFalse(withPlayer.audit().unchanged());
        Files.writeString(world.resolve("level.dat_new"), "unfinished native save");
        assertEquals(FILES_CHANGED, OfflineCalendarPlayerProtection.inspect(world).check().code());
    }

    @Test void corruptBackupIsNotSilentlyIgnoredBehindAHealthyPrimary() throws Exception {
        level("level.dat", null);
        saved(OTHER, false, player(OTHER, new SystemObjectiveState()));
        Path backup = saved(OTHER, true, player(OTHER, new SystemObjectiveState()));
        Files.writeString(backup, "invalid compressed backup");
        var result = OfflineCalendarPlayerProtection.inspect(world);
        assertEquals(IO_UNAVAILABLE, result.check().code()); assertNull(result.audit());
        assertEquals("invalid compressed backup", Files.readString(backup));
    }

    @Test void excessivePlayerCountBlocksTheWholeAudit() throws Exception {
        level("level.dat", null);
        for (int i = 0; i <= OfflineCalendarPlayerProtection.MAX_PLAYERS; i++) {
            var id = new UUID(7, i); saved(id, false, player(id, new SystemObjectiveState()));
        }
        assertEquals(CAPACITY_EXCEEDED, OfflineCalendarPlayerProtection.inspect(world).check().code());
    }

    @Test void compressedSizeCannotHideAnOversizedDecodedRecord() throws Exception {
        level("level.dat", null);
        var root = player(OTHER, new SystemObjectiveState());
        root.putByteArray("large_unrelated_native_data", new byte[17 * 1024 * 1024]);
        saved(OTHER, false, root);
        assertEquals(CAPACITY_EXCEEDED, OfflineCalendarPlayerProtection.inspect(world).check().code());
    }

    @Test void nativeCustodyDungeonDimensionAndVehicleNeedTheirOwnAdapters() throws Exception {
        var root = player(OWNER, new SystemObjectiveState());
        root.getCompound(SavedPlayerTimeProtection.ATTACHMENTS).put("huntersgates:sans_osteoforge_escrow", new CompoundTag());
        level("level.dat", root);
        assertEquals(ITEM_RECOVERY_CUSTODY, OfflineCalendarPlayerProtection.inspect(world).check().code());
        root.getCompound(SavedPlayerTimeProtection.ATTACHMENTS).remove("huntersgates:sans_osteoforge_escrow");
        var persistent = new CompoundTag(); persistent.putString("slr_dungeon_instance", "original-active-dungeon");
        root.put("NeoForgeData", persistent); level("level.dat", root);
        assertEquals(NATIVE_DUNGEON_DEPENDENCY, OfflineCalendarPlayerProtection.inspect(world).check().code());
        root.remove("NeoForgeData"); root.putString("Dimension", "minecraft:the_nether"); level("level.dat", root);
        assertEquals(UNSUPPORTED_DIMENSION, OfflineCalendarPlayerProtection.inspect(world).check().code());
        root.putString("Dimension", "minecraft:overworld"); root.put("RootVehicle", new CompoundTag()); level("level.dat", root);
        assertEquals(ACTIVE_VEHICLE, OfflineCalendarPlayerProtection.inspect(world).check().code());
    }

    @Test void authoritativePlayersMustHaveAnExplicitSupportedDimension() throws Exception {
        var missing = player(OWNER, new SystemObjectiveState()); missing.remove("Dimension");
        level("level.dat", missing);
        assertEquals(INVALID_PLAYER_DATA, OfflineCalendarPlayerProtection.inspect(world).check().code());
        level("level.dat", null);
        Path path = saved(OWNER, false, missing);
        assertEquals(INVALID_PLAYER_DATA, OfflineCalendarPlayerProtection.inspect(world).check().code());
        NbtIo.writeCompressed(player(OWNER, new SystemObjectiveState()), path);
        // Historical backups remain readable recovery records, not the current location.
        saved(OWNER, true, missing);
        assertTrue(OfflineCalendarPlayerProtection.inspect(world).check().safe());
        missing.putInt("Dimension", 0); saved(OWNER, true, missing);
        assertEquals(INVALID_PLAYER_DATA, OfflineCalendarPlayerProtection.inspect(world).check().code());
    }
}
