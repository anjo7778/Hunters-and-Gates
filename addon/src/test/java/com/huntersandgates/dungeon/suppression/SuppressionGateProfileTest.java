package com.huntersandgates.dungeon.suppression;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class SuppressionGateProfileTest {
    private static Map<String, byte[]> resources() throws Exception {
        var root = Path.of("src/main/resources/data/huntersgates");
        if (!Files.isDirectory(root)) root = Path.of("addon/src/main/resources/data/huntersgates");
        var result = new HashMap<String, byte[]>();
        for (var path : SuppressionGateProfile.RESOURCE_PATHS) result.put(path, Files.readAllBytes(root.resolve(path)));
        return result;
    }
    private static CompoundTag structure() throws Exception {
        return NbtIo.readCompressed(new ByteArrayInputStream(resources().get("structure/gates/ashglass_vault_v1.nbt")),
                NbtAccounter.create(16_777_216));
    }
    @Test void versionedResourcesAndTheCompleteAuthoredRoomAgreeAcrossTheIndependentGenerator() throws Exception {
        assertEquals("7c84a3f41b8fff3fdf74ed9de726a29bfd3494874633da6ac21cbfaa1585fa87", SuppressionGateProfile.fingerprint(resources()));
        assertTrue(SuppressionGateProfile.templateMatches(structure()));
    }
    @Test void alteredRewardResourceMissingFileExtraResourceAndOversizeCannotReuseTheProfile() throws Exception {
        var original = resources();
        for (var key : original.keySet()) {
            var changed = new HashMap<>(original); var bytes = original.get(key).clone(); bytes[bytes.length - 1] ^= 1;
            changed.put(key, bytes); assertNotEquals(SuppressionGateProfile.SHA256, SuppressionGateProfile.fingerprint(changed));
            changed = new HashMap<>(original); changed.remove(key); var missing = changed;
            assertThrows(IllegalArgumentException.class, () -> SuppressionGateProfile.fingerprint(missing));
        }
        var extra = new HashMap<>(original); extra.put("fabricated_reward", new byte[0]);
        assertThrows(IllegalArgumentException.class, () -> SuppressionGateProfile.fingerprint(extra));
        var large = new HashMap<>(original); large.put(original.keySet().iterator().next(), new byte[SuppressionGateProfile.MAX_RESOURCE_BYTES + 1]);
        assertThrows(IllegalArgumentException.class, () -> SuppressionGateProfile.fingerprint(large));
    }
    @Test void originalNativeTemplateOrderingDoesNotChangeTheSamePhysicalRoom() throws Exception {
        var tag = structure(); var blocks = tag.getList("blocks", Tag.TAG_COMPOUND); var reversed = new ListTag();
        for (int i = blocks.size() - 1; i >= 0; i--) reversed.add(blocks.get(i).copy()); tag.put("blocks", reversed);
        var old = tag.getList("palette", Tag.TAG_COMPOUND); var palette = new ListTag();
        palette.add(old.get(2).copy()); palette.add(old.get(1).copy()); palette.add(old.get(0).copy()); tag.put("palette", palette);
        for (var value : reversed) { var block = (CompoundTag) value; block.putInt("state", 2 - block.getInt("state")); }
        assertTrue(SuppressionGateProfile.templateMatches(tag));
    }
    @Test void cachedTemplateSubstitutionPartialRoomDuplicateCellsAndHiddenPayloadsAreDenied() throws Exception {
        var missing = structure(); missing.getList("blocks", Tag.TAG_COMPOUND).remove(100);
        assertFalse(SuppressionGateProfile.templateMatches(missing));
        var duplicate = structure(); var blocks = duplicate.getList("blocks", Tag.TAG_COMPOUND); blocks.set(1, blocks.get(0).copy());
        assertFalse(SuppressionGateProfile.templateMatches(duplicate));
        var changed = structure(); changed.getList("palette", Tag.TAG_COMPOUND).getCompound(1).putString("Name", "minecraft:air");
        assertFalse(SuppressionGateProfile.templateMatches(changed));
        var payload = structure(); payload.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).put("nbt", new CompoundTag());
        assertFalse(SuppressionGateProfile.templateMatches(payload));
        var entity = structure(); var entities = new ListTag(); entities.add(new CompoundTag()); entity.put("entities", entities);
        assertFalse(SuppressionGateProfile.templateMatches(entity));
    }
    @Test void wrongWireTypesBoundsAndLightsCannotBeDefaultedByNativeCacheValidation() throws Exception {
        var version = structure(); version.putLong("DataVersion", 3955); assertFalse(SuppressionGateProfile.templateMatches(version));
        var outside = structure(); outside.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).getList("pos", Tag.TAG_INT).set(0, IntTag.valueOf(-1));
        assertFalse(SuppressionGateProfile.templateMatches(outside));
        var position = structure(); position.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).putIntArray("pos", new int[]{0, 0, 0});
        assertFalse(SuppressionGateProfile.templateMatches(position));
        var light = structure(); light.getList("palette", Tag.TAG_COMPOUND).getCompound(2).getCompound("Properties").putString("level", "14");
        assertFalse(SuppressionGateProfile.templateMatches(light));
    }
}
