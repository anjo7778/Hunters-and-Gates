package com.huntersandgates.monster.trial;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

/** Value/quarantine controls; actual native load/save and admission remain separate runtime gates. */
class AdaptiveTrialSlotTest {
    private static final UUID INSTANCE = new UUID(2, 1), GATE = new UUID(2, 2), FIRST = new UUID(3, 1), SECOND = new UUID(3, 2);
    private static AdaptiveTrialAdmission admission() {
        return new AdaptiveTrialAdmission(INSTANCE, GATE, 37, 100, 30, AdaptiveTrialProfile.SHA256,
                List.of(new AdaptiveTrialAdmission.Member(FIRST, 10), new AdaptiveTrialAdmission.Member(SECOND, 30)));
    }
    private static AdaptiveTrialSlot.NativeIdentity identity(Set<UUID> participants) {
        return new AdaptiveTrialSlot.NativeIdentity(INSTANCE, AdaptiveTrialAdmission.DUNGEON, AdaptiveTrialAdmission.DIMENSION,
                37, 100, 30, participants);
    }
    private static CompoundTag nativeValue(AdaptiveTrialSlot.NativeIdentity identity) {
        var tag = new CompoundTag(); tag.putUUID("Id", identity.instance()); tag.putString("DungeonId", identity.dungeon());
        tag.putString("Dimension", identity.dimension()); tag.putLong("Seed", identity.seed());
        tag.putInt("EffectiveLevel", identity.effectiveLevel()); tag.putLong("CreatedGameTime", identity.createdGameTime());
        var participants = new ListTag();
        identity.participants().stream().sorted().forEach(id -> { var p = new CompoundTag(); p.putUUID("Id", id); participants.add(p); });
        tag.put("Participants", participants); tag.putBoolean("Completed", false); return tag;
    }
    private static CompoundTag value(AdaptiveTrialSlot.NativeIdentity identity) {
        var tag = nativeValue(identity); tag.put(AdaptiveTrialAdmission.KEY, admission().encode()); return tag;
    }

    @Test void validOriginalIdentityRetainsTheExactFrozenRecordAndCurrentSubset() {
        for (var participants : List.of(Set.of(FIRST, SECOND), Set.of(SECOND), Set.<UUID>of())) {
            var identity = identity(participants); var original = value(identity);
            var slot = AdaptiveTrialSlot.loaded(identity, original, nativeValue(identity));
            assertTrue(slot.present()); assertFalse(slot.quarantined()); assertEquals(admission(), slot.admission());
            assertEquals(original, slot.save(nativeValue(identity)));
        }
    }
    @Test void ordinaryAbsentInstanceKeepsNativeEncodingWithoutAnExtraField() throws Exception {
        var identity = new AdaptiveTrialSlot.NativeIdentity(INSTANCE, "slrdungeons:ordinary", "minecraft:overworld", 7, 8, 9, Set.of(FIRST));
        var original = nativeValue(identity); var slot = AdaptiveTrialSlot.loaded(identity, original, original.copy());
        assertFalse(slot.present()); assertFalse(slot.quarantined()); assertNull(slot.admission());
        assertArrayEquals(binary(original), binary(slot.save(original.copy())));
    }
    @Test void copiedOptionalFieldOnAnOrdinaryIdRemainsOpaqueAndCannotAuthorizeTrial() throws Exception {
        var identity = new AdaptiveTrialSlot.NativeIdentity(INSTANCE, "slrdungeons:ordinary", "minecraft:overworld", 7, 8, 9, Set.of(FIRST));
        var original = value(identity); var raw = binary(original.getCompound(AdaptiveTrialAdmission.KEY));
        var slot = AdaptiveTrialSlot.loaded(identity, original, nativeValue(identity));
        assertTrue(slot.quarantined()); assertNull(slot.admission());
        var later = nativeValue(identity); later.putBoolean("Completed", true); var saved = slot.save(later);
        assertTrue(saved.getBoolean("Completed")); assertArrayEquals(raw, binary(saved.getCompound(AdaptiveTrialAdmission.KEY)));
    }
    @Test void missingTrialFieldQuarantinesTheWholeOriginalWithoutInventingAReplacement() throws Exception {
        var identity = identity(Set.of(FIRST)); var original = nativeValue(identity);
        var normalized = original.copy(); normalized.putBoolean("Completed", true);
        var slot = AdaptiveTrialSlot.loaded(identity, original, normalized);
        assertTrue(slot.quarantined()); assertNull(slot.admission());
        var saved = slot.save(normalized); assertFalse(saved.contains(AdaptiveTrialAdmission.KEY));
        assertArrayEquals(binary(original), binary(saved));
        assertTrue(AdaptiveTrialSlot.loaded(identity, saved, normalized).quarantined());
    }
    @Test void nativeNormalizationCannotRehabilitateAnInvalidOriginalAfterReopen() throws Exception {
        var identity = identity(Set.of(FIRST, SECOND)); var canonical = nativeValue(identity); var original = value(identity);
        original.putLong("EffectiveLevel", 30); // The native permissive getter would silently coerce this into an INT.
        var slot = AdaptiveTrialSlot.loaded(identity, original, canonical);
        assertTrue(slot.quarantined()); assertNull(slot.admission());
        var saved = slot.save(canonical.copy()); assertArrayEquals(binary(original), binary(saved));
        assertArrayEquals(binary(original), binary(saved.copy()));
        assertTrue(AdaptiveTrialSlot.loaded(identity, saved, canonical).quarantined());
    }
    @Test void foreignCurrentIdentityAndParticipantCannotBorrowAValidFrozenReceipt() {
        for (var identity : List.of(new AdaptiveTrialSlot.NativeIdentity(new UUID(4, 1), AdaptiveTrialAdmission.DUNGEON,
                        AdaptiveTrialAdmission.DIMENSION, 37, 100, 30, Set.of(FIRST)), identity(Set.of(new UUID(4, 2))))) {
            var slot = AdaptiveTrialSlot.loaded(identity, value(identity), nativeValue(identity));
            assertTrue(slot.quarantined()); assertNull(slot.admission());
        }
    }
    @Test void futureMalformedAndWrongTypeRawFieldsKeepExactPayloadAndDoNotExposeAnAdmission() throws Exception {
        var identity = identity(Set.of(FIRST)); var future = admission().encode(); future.putInt("version", 72);
        future.putByteArray("unknown", new byte[]{-128, 0, 127});
        for (var raw : List.of(future, StringTag.valueOf("future-profile"), new ListTag())) {
            var original = nativeValue(identity); original.put(AdaptiveTrialAdmission.KEY, raw);
            var slot = AdaptiveTrialSlot.loaded(identity, original, nativeValue(identity));
            assertTrue(slot.quarantined()); assertNull(slot.admission());
            assertArrayEquals(binary(original), binary(slot.save(nativeValue(identity))));
        }
    }
    @Test void quarantinedSourceAndReturnedTagsCannotMutateTheRetainedOriginal() {
        var identity = identity(Set.of(FIRST)); var original = value(identity); original.putString("future_native_owner_field", "retain");
        var expected = original.copy(); var slot = AdaptiveTrialSlot.loaded(identity, original, nativeValue(identity));
        original.remove(AdaptiveTrialAdmission.KEY);
        var first = slot.save(nativeValue(identity)); first.remove("future_native_owner_field");
        first.getCompound(AdaptiveTrialAdmission.KEY).putInt("version", 90);
        assertEquals(expected, slot.save(nativeValue(identity))); assertNull(slot.admission());
    }
    @Test void anotherSyntacticallyValidFingerprintIsNotTheImmutableAdoptedProfile() {
        var identity = identity(Set.of(FIRST)); var original = value(identity);
        original.getCompound(AdaptiveTrialAdmission.KEY).putString("profile_sha256", "a".repeat(64));
        var slot = AdaptiveTrialSlot.loaded(identity, original, nativeValue(identity));
        assertTrue(slot.quarantined()); assertNull(slot.admission());
    }
    private static byte[] binary(CompoundTag tag) throws Exception {
        var bytes = new ByteArrayOutputStream(); try (var output = new DataOutputStream(bytes)) { NbtIo.write(tag, output); }
        return bytes.toByteArray();
    }
}
