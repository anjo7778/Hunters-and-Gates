package com.huntersandgates.monster.trial;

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

class AdaptiveTrialProfileTest {
    private static Map<String, byte[]> resources() throws Exception {
        var root = Path.of("src/main/resources/data/huntersgates");
        if (!Files.isDirectory(root)) root = Path.of("addon/src/main/resources/data/huntersgates");
        var result = new HashMap<String, byte[]>();
        for (var path : AdaptiveTrialProfile.RESOURCE_PATHS) result.put(path, Files.readAllBytes(root.resolve(path)));
        return result;
    }
    private static CompoundTag structure() throws Exception {
        return NbtIo.readCompressed(new ByteArrayInputStream(resources().get("structure/gates/adaptive_practice_v1.nbt")),
                NbtAccounter.create(1_000_000));
    }
    @Test void actualAuthoredResourcesMatchTheImmutableCrossLanguageFingerprint() throws Exception {
        assertEquals(AdaptiveTrialProfile.SHA256, AdaptiveTrialProfile.fingerprint(resources()));
        assertTrue(AdaptiveTrialProfile.templateMatches(structure()));
    }
    @Test void anyResourceChangeOrMissingExtraOrOversizedResourceFailsItsFixedContract() throws Exception {
        var original = resources();
        for (var key : original.keySet()) {
            var changed = new HashMap<>(original); var bytes = original.get(key).clone(); bytes[bytes.length - 1] ^= 1;
            changed.put(key, bytes); assertNotEquals(AdaptiveTrialProfile.SHA256, AdaptiveTrialProfile.fingerprint(changed));
            changed = new HashMap<>(original); changed.remove(key); var missing = changed;
            assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialProfile.fingerprint(missing));
        }
        var extra = new HashMap<>(original); extra.put("hidden_rewards.json", new byte[0]);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialProfile.fingerprint(extra));
        var oversized = new HashMap<>(original); oversized.put(original.keySet().iterator().next(), new byte[AdaptiveTrialProfile.MAX_RESOURCE_BYTES + 1]);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialProfile.fingerprint(oversized));
    }
    @Test void originalNativePaletteAndBlockOrderingDoNotChangeTheSameAuthoredLayout() throws Exception {
        var tag = structure(); var blocks = tag.getList("blocks", Tag.TAG_COMPOUND); var reversed = new ListTag();
        for (int i = blocks.size() - 1; i >= 0; i--) reversed.add(blocks.get(i).copy()); tag.put("blocks", reversed);
        var palette = tag.getList("palette", Tag.TAG_COMPOUND); var swapped = new ListTag();
        swapped.add(palette.get(2).copy()); swapped.add(palette.get(1).copy()); swapped.add(palette.get(0).copy()); tag.put("palette", swapped);
        for (var value : reversed) { var block = (CompoundTag) value; block.putInt("state", 2 - block.getInt("state")); }
        assertTrue(AdaptiveTrialProfile.templateMatches(tag));
    }
    @Test void cachedMissingAirDuplicateCellUnknownStateAndOutOfBoundsCannotPassAResourceHash() throws Exception {
        var missing = structure(); missing.getList("blocks", Tag.TAG_COMPOUND).remove(100);
        assertFalse(AdaptiveTrialProfile.templateMatches(missing));
        var duplicate = structure(); var blocks = duplicate.getList("blocks", Tag.TAG_COMPOUND); blocks.set(1, blocks.get(0).copy());
        assertFalse(AdaptiveTrialProfile.templateMatches(duplicate));
        var unknown = structure(); unknown.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).putInt("state", 3);
        assertFalse(AdaptiveTrialProfile.templateMatches(unknown));
        var outside = structure(); outside.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).getList("pos", Tag.TAG_INT).set(0, IntTag.valueOf(-1));
        assertFalse(AdaptiveTrialProfile.templateMatches(outside));
    }
    @Test void substitutedBlocksBlockEntitiesEntityPayloadsOrAdditionalPalettesFailClosed() throws Exception {
        var changed = structure(); changed.getList("palette", Tag.TAG_COMPOUND).getCompound(1).putString("Name", "minecraft:diamond_block");
        assertFalse(AdaptiveTrialProfile.templateMatches(changed));
        var blockEntity = structure(); blockEntity.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).put("nbt", new CompoundTag());
        assertFalse(AdaptiveTrialProfile.templateMatches(blockEntity));
        var entity = structure(); var entities = new ListTag(); entities.add(new CompoundTag()); entity.put("entities", entities);
        assertFalse(AdaptiveTrialProfile.templateMatches(entity));
        var alternatives = structure(); alternatives.put("palettes", new ListTag());
        assertFalse(AdaptiveTrialProfile.templateMatches(alternatives));
    }
    @Test void malformedNativeTypesAndChangedLightPropertiesAreNotDefaultedAway() throws Exception {
        var version = structure(); version.putLong("DataVersion", 3955); assertFalse(AdaptiveTrialProfile.templateMatches(version));
        var light = structure(); light.getList("palette", Tag.TAG_COMPOUND).getCompound(2).getCompound("Properties").putString("level", "14");
        assertFalse(AdaptiveTrialProfile.templateMatches(light));
        var position = structure(); position.getList("blocks", Tag.TAG_COMPOUND).getCompound(0).putIntArray("pos", new int[]{0, 0, 0});
        assertFalse(AdaptiveTrialProfile.templateMatches(position));
    }
}
