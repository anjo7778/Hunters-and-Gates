package com.huntersandgates.monster.trial;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

class AdaptiveTrialMobExclusionTest {
    private static final UUID BODY = new UUID(Long.MIN_VALUE, -1), INSTANCE = new UUID(2, 3);

    @Test void nativeBodyExclusionSurvivesBinaryReloadWithoutALiveTrackedMobSet() throws Exception {
        var original = new AdaptiveTrialMobExclusion(BODY, INSTANCE); var bytes = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(bytes)) { NbtIo.write(original.encode(), output); }
        var reopened = NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())), NbtAccounter.unlimitedHeap());
        assertEquals(original, AdaptiveTrialMobExclusion.decode(reopened));
        assertTrue(AdaptiveTrialMobExclusion.identifies(reopened, BODY));
    }
    @Test void copiedBodyFieldCannotExcludeADifferentNativeBody() {
        var value = new AdaptiveTrialMobExclusion(BODY, INSTANCE).encode();
        assertFalse(AdaptiveTrialMobExclusion.identifies(value, INSTANCE));
        assertFalse(AdaptiveTrialMobExclusion.identifies(value, UUID.randomUUID()));
        assertFalse(AdaptiveTrialMobExclusion.identifies(value, null));
    }
    @Test void unknownRulesOrAnotherDungeonAreNotSilentlyInterpretedAsThisPractice() {
        for (String key : List.of("dungeon", "dimension", "profile_sha256")) {
            var value = new AdaptiveTrialMobExclusion(BODY, INSTANCE).encode(); value.putString(key, "other");
            var before = value.copy(); assertFalse(AdaptiveTrialMobExclusion.identifies(value, BODY)); assertEquals(before, value);
        }
        var future = new AdaptiveTrialMobExclusion(BODY, INSTANCE).encode(); future.putInt("version", 2);
        assertFalse(AdaptiveTrialMobExclusion.identifies(future, BODY));
        var extra = new AdaptiveTrialMobExclusion(BODY, INSTANCE).encode(); extra.putBoolean("grants_xp", true);
        assertFalse(AdaptiveTrialMobExclusion.identifies(extra, BODY));
    }
    @Test void wrongNativeUuidEncodingAndCoercedVersionDoNotCountAsProof() {
        for (var raw : List.of(StringTag.valueOf(BODY.toString()), new ListTag())) {
            var value = new AdaptiveTrialMobExclusion(BODY, INSTANCE).encode(); value.put("body", raw);
            assertFalse(AdaptiveTrialMobExclusion.identifies(value, BODY));
        }
        var value = new AdaptiveTrialMobExclusion(BODY, INSTANCE).encode(); value.putIntArray("body", new int[]{1, 2, 3});
        assertFalse(AdaptiveTrialMobExclusion.identifies(value, BODY));
        value = new AdaptiveTrialMobExclusion(BODY, INSTANCE).encode(); value.putLong("version", 1);
        assertFalse(AdaptiveTrialMobExclusion.identifies(value, BODY));
        assertFalse(AdaptiveTrialMobExclusion.identifies(null, BODY));
    }
    @Test void missingOrConflatedOriginalIdentitiesCannotConstructADenial() {
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialMobExclusion(null, INSTANCE));
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialMobExclusion(BODY, null));
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialMobExclusion(BODY, BODY));
    }
}
