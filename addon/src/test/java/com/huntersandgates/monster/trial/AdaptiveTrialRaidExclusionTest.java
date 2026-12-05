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
import org.junit.jupiter.api.Test;

class AdaptiveTrialRaidExclusionTest {
    private static final UUID PLAYER = new UUID(Long.MIN_VALUE, -1), GATE = new UUID(2, 1), INSTANCE = new UUID(2, 2), SESSION = new UUID(2, 3);
    private static AdaptiveTrialRaidExclusion record() { return new AdaptiveTrialRaidExclusion(PLAYER, GATE, INSTANCE, SESSION, 100, 120); }
    private static CompoundTag nativeSession() {
        var tag = new CompoundTag(); tag.putUUID("hs_active_gate", GATE); tag.putUUID("hs_active_gate_party_id", SESSION);
        tag.putBoolean("hs_active_gate_entered", true); tag.putLong("hs_active_gate_started", 100);
        tag.putLong("hs_active_gate_entered_at", 120); tag.putString("slr_dungeon_instance", INSTANCE.toString()); return tag;
    }

    @Test void exactNativeSessionSurvivesBinaryReloadAndOriginalInstanceRemoval() throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(bytes)) { NbtIo.write(record().encode(), output); }
        var reopened = AdaptiveTrialRaidExclusion.decode(NbtIo.read(
                new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())), NbtAccounter.unlimitedHeap()));
        assertEquals(record(), reopened); var current = nativeSession(); assertTrue(reopened.matchesNativeSession(PLAYER, current));
        current.remove("slr_dungeon_instance"); assertTrue(reopened.matchesNativeSession(PLAYER, current));
        current.putString("slr_dungeon_instance", ""); assertTrue(reopened.matchesNativeSession(PLAYER, current));
    }
    @Test void samePlayerAndGateCannotCarryExclusionIntoAnotherNativePartySession() {
        var next = nativeSession(); next.putUUID("hs_active_gate_party_id", new UUID(2, 4));
        assertFalse(record().matchesNativeSession(PLAYER, next));
        next = nativeSession(); next.putLong("hs_active_gate_started", 121);
        assertFalse(record().matchesNativeSession(PLAYER, next));
        next = nativeSession(); next.putLong("hs_active_gate_entered_at", 121);
        assertFalse(record().matchesNativeSession(PLAYER, next));
    }
    @Test void anotherPlayerOrGateCannotBorrowThePracticeDenial() {
        assertFalse(record().matchesNativeSession(new UUID(3, 1), nativeSession()));
        var other = nativeSession(); other.putUUID("hs_active_gate", new UUID(3, 2));
        assertFalse(record().matchesNativeSession(PLAYER, other));
    }
    @Test void aLaterUnrelatedNativeInstanceCannotBorrowTheOldSession() {
        var other = nativeSession(); other.putString("slr_dungeon_instance", new UUID(3, 3).toString());
        assertFalse(record().matchesNativeSession(PLAYER, other));
        other = nativeSession(); other.putBoolean("slr_dungeon_instance", true);
        assertFalse(record().matchesNativeSession(PLAYER, other));
        assertTrue(record().matchesNativeBinding(GATE, AdaptiveTrialAdmission.DUNGEON, INSTANCE.toString()));
        assertFalse(record().matchesNativeBinding(GATE, "slrdungeons:ordinary", INSTANCE.toString()));
        assertFalse(record().matchesNativeBinding(GATE, AdaptiveTrialAdmission.DUNGEON, new UUID(3, 4).toString()));
        assertFalse(record().matchesNativeBinding(new UUID(3, 5), AdaptiveTrialAdmission.DUNGEON, INSTANCE.toString()));
    }
    @Test void nativeAbandonmentAndReconnectDoNotRetainAnAccountWideExclusion() {
        var ended = nativeSession();
        for (String key : List.of("hs_active_gate", "hs_active_gate_party_id", "hs_active_gate_started", "hs_active_gate_entered_at")) {
            var missing = ended.copy(); missing.remove(key); assertFalse(record().matchesNativeSession(PLAYER, missing));
        }
        ended.putBoolean("hs_active_gate_entered", false); assertFalse(record().matchesNativeSession(PLAYER, ended));
        assertFalse(record().matchesNativeSession(PLAYER, new CompoundTag()));
        assertFalse(record().matchesNativeSession(PLAYER, null));
    }
    @Test void nativeNumericCoercionAndUuidListsCannotManufactureAMatchingSession() {
        var malformed = nativeSession(); malformed.putInt("hs_active_gate_started", 100);
        assertFalse(record().matchesNativeSession(PLAYER, malformed));
        malformed = nativeSession(); malformed.putInt("hs_active_gate_entered_at", 120);
        assertFalse(record().matchesNativeSession(PLAYER, malformed));
        malformed = nativeSession(); malformed.putInt("hs_active_gate_entered", 1);
        assertFalse(record().matchesNativeSession(PLAYER, malformed));
        malformed = nativeSession(); malformed.put("hs_active_gate_party_id", new ListTag());
        assertFalse(record().matchesNativeSession(PLAYER, malformed));
    }
    @Test void futureOrForeignReceiptBytesRemainUntouchedAndUninterpreted() {
        for (String key : List.of("dungeon", "dimension", "profile_sha256")) {
            var value = record().encode(); value.putString(key, "other"); var before = value.copy();
            assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialRaidExclusion.decode(value)); assertEquals(before, value);
        }
        var future = record().encode(); future.putInt("version", 2);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialRaidExclusion.decode(future));
        var unknown = record().encode(); unknown.putString("replacement_gate", GATE.toString());
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialRaidExclusion.decode(unknown));
    }
    @Test void receiptRequiresExactNativeTypesAndAllFourOriginalIdentities() {
        for (String key : List.of("player", "gate", "instance", "session")) {
            var value = record().encode(); value.putIntArray(key, new int[]{1, 2, 3});
            assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialRaidExclusion.decode(value));
        }
        var start = record().encode(); start.putInt("native_started", 100);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialRaidExclusion.decode(start));
        var entered = record().encode(); entered.putInt("native_entered", 120);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialRaidExclusion.decode(entered));
    }
    @Test void impossibleOriginalTimesOrConflatedIdentitiesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialRaidExclusion(PLAYER, GATE, INSTANCE, SESSION, -1, 120));
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialRaidExclusion(PLAYER, GATE, INSTANCE, SESSION, 121, 120));
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialRaidExclusion(PLAYER, GATE, INSTANCE, GATE, 100, 120));
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialRaidExclusion(null, GATE, INSTANCE, SESSION, 100, 120));
    }
}
