package com.huntersandgates.evolution.time;

import com.huntersandgates.endgame.SystemObjectiveState;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SavedPlayerTimeProtectionTest {
    @TempDir Path directory;
    private static CompoundTag player(UUID owner, SystemObjectiveState objectives) {
        var tag = new CompoundTag(); tag.putUUID("UUID", owner);
        var attachments = new CompoundTag(); attachments.put(SavedPlayerTimeProtection.OBJECTIVES, objectives.save(owner));
        tag.put(SavedPlayerTimeProtection.ATTACHMENTS, attachments); return tag;
    }
    @Test void OfflinePrivateObjectivesAndUnknownFieldsBlockWithoutLoadingAPlayerEntity() {
        UUID owner = UUID.randomUUID(); var key = new SystemObjectiveState.Key(SystemObjectiveState.Kind.EMERGENCY, UUID.randomUUID(), 1);
        var active = new SystemObjectiveState().accept(key, 10).orElseThrow();
        assertFalse(SavedPlayerTimeProtection.inspectPlayerTag(owner, player(owner, active)).safe());
        var completed = active.finish(key, SystemObjectiveState.Status.COMPLETED, 20).orElseThrow();
        var tag = player(owner, completed); assertTrue(SavedPlayerTimeProtection.inspectPlayerTag(owner, tag).safe());
        tag.getCompound(SavedPlayerTimeProtection.ATTACHMENTS).getCompound(SavedPlayerTimeProtection.OBJECTIVES).putString("future", "preserve");
        assertFalse(SavedPlayerTimeProtection.inspectPlayerTag(owner, tag).safe());
        assertFalse(SavedPlayerTimeProtection.inspectPlayerTag(UUID.randomUUID(), tag).safe());
    }
    @Test void RealCompressedFilesAreAuditedAndLaterChangesInvalidateTheAdmission() throws Exception {
        UUID online = UUID.randomUUID(), offline = UUID.randomUUID();
        Path file = directory.resolve(offline + ".dat"); var tag = player(offline, new SystemObjectiveState()); NbtIo.writeCompressed(tag, file);
        var audit = SavedPlayerTimeProtection.inspect(directory, online);
        assertTrue(audit.check().safe()); assertTrue(audit.audit().unchanged());
        var nativeDependency = new CompoundTag(); nativeDependency.putString("slr_dungeon_instance", UUID.randomUUID().toString());
        tag.put("NeoForgeData", nativeDependency); NbtIo.writeCompressed(tag, file);
        assertFalse(audit.audit().unchanged());
        assertFalse(SavedPlayerTimeProtection.inspect(directory, online).check().safe());
    }
    @Test void MissingPrimaryOrCorruptDataCannotBecomeAnEmptyObjectiveList() throws Exception {
        UUID player = UUID.randomUUID(), owner = UUID.randomUUID();
        Path backup = directory.resolve(player + ".dat_old"); NbtIo.writeCompressed(player(player, new SystemObjectiveState()), backup);
        assertFalse(SavedPlayerTimeProtection.inspect(directory, owner).check().safe());
        Files.delete(backup); Files.writeString(directory.resolve(player + ".dat"), "not compressed native player data");
        assertFalse(SavedPlayerTimeProtection.inspect(directory, owner).check().safe());
    }
    @Test void OversizedPlayerSetsRefuseTheWholeAuditInsteadOfPartiallyProtectingPlayers() throws Exception {
        for (int i = 0; i <= SavedPlayerTimeProtection.MAX_SAVED_PLAYERS; i++) {
            UUID id = UUID.randomUUID(); NbtIo.writeCompressed(player(id, new SystemObjectiveState()), directory.resolve(id + ".dat"));
        }
        assertFalse(SavedPlayerTimeProtection.inspect(directory, UUID.randomUUID()).check().safe());
    }
}
