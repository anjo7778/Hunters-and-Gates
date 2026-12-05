package com.huntersandgates.society;

import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.NativeLocalLogisticsReceiptTest.*;
import static org.junit.jupiter.api.Assertions.*;

final class NativeLocalLogisticsCodecTest {
    @Test void untouchedSchemasKeepAbsentReceiptAndCanonicalBytes() {
        var old = adopted();
        for (var state : new NativeGrowthState[]{legacy(), old,
                old.medicalSupport(new NativeMedicalSupportReceipt(id(1), id(9), id(10), id(11), 1, 2000), true),
                old.medicalSupport(new NativeMedicalSupportReceipt(id(1), id(9), id(10), id(11), 1, 2000), true, true)}) {
            var tag = NativeGrowthCodec.write(state);
            assertFalse(tag.getCompound("evolution").contains("local_logistics"));
            assertEquals(tag, NativeGrowthCodec.write(NativeGrowthCodec.read(tag)));
        }
    }

    @Test void actualReceiptAdoptsOnlySchemaFourAndKeepsOldOptionalOwnersAbsent() {
        var state = adopted().localLogistics(receipt(5, -1, 6100, 1), true);
        var tag = NativeGrowthCodec.write(state); var evolution = tag.getCompound("evolution");
        assertEquals(4, evolution.getInt("schema"));
        assertFalse(evolution.contains("medical_support")); assertFalse(evolution.contains("talents"));
        assertEquals(state, NativeGrowthCodec.read(tag));
        assertEquals(tag, NativeGrowthCodec.write(NativeGrowthCodec.read(tag)));
    }

    @Test void pausedReceiptReopensWithoutBanking() {
        var proof = receipt(5, -1, 6100, 1);
        var loaded = NativeGrowthCodec.read(NativeGrowthCodec.write(adopted().localLogistics(proof, false)));
        assertEquals(adopted().evolution().progress(), loaded.evolution().progress());
        assertSame(loaded, loaded.localLogistics(proof, true));
        assertNotEquals(loaded.evolution().progress(), loaded.localLogistics(receipt(6, 5, 12100, 1), true).evolution().progress());
    }

    @Test void missingUnknownAndWrongTypedFieldsAreNeverDropped() {
        var valid = valid().getCompound("evolution").getCompound("local_logistics");
        for (String key : valid.getAllKeys()) {
            malformed(t -> t.getCompound("local_logistics").remove(key));
            malformed(t -> t.getCompound("local_logistics").putString(key, "wrong primitive"));
        }
        malformed(t -> t.getCompound("local_logistics").putInt("future_counter", 1));
        malformed(t -> t.putString("future_owner", "unknown"));
        malformed(t -> t.remove("local_logistics"));
    }

    @Test void mislabeledOldAndFutureSchemasFailClosed() {
        for (int schema : new int[]{0, 1, 2, 3, 5, Integer.MAX_VALUE})
            malformed(t -> t.putInt("schema", schema));
        malformed(t -> t.putString("local_logistics", "not a compound"));
        malformed(t -> t.getCompound("local_logistics").putString("rule", "unreviewed"));
    }

    @Test void ForeignHunterCoherentEventAndChangedConservationAreRejected() {
        malformed(t -> t.getCompound("local_logistics").putString("event", id(900).toString()));
        malformed(t -> t.getCompound("local_logistics").putInt("stored_after", 1));
        malformed(t -> t.getCompound("local_logistics").putInt("storage_after", 22));
        var valid = receipt(5, -1, 6100, 1);
        var foreign = new NativeLocalLogisticsReceipt(id(99), valid.body(), valid.guild(), valid.gate(),
                valid.claimTick(), valid.sessionCycle(), valid.lastMineTick(), valid.collectedTick(), valid.cycle(),
                valid.previousWorkCycle(), valid.policyRevision(), valid.rank(), valid.crystal(), valid.offered(), valid.delivered(),
                valid.storedBefore(), valid.storedAfter(), valid.storageBefore(), valid.storageAfter(), valid.reserve(), valid.sessionCrystals(), valid.treasury());
        malformed(t -> { var r = t.getCompound("local_logistics");r.putString("hunter", foreign.hunter().toString());r.putString("event", foreign.event().toString()); });
    }

    @Test void SignedNativeSessionEndIsPreservedButOtherNegativeTimesAreRejected() {
        malformed(t -> t.getCompound("local_logistics").putLong("session_cycle", -2));
        malformed(t -> t.getCompound("local_logistics").putLong("previous_work_cycle", -2));
        malformed(t -> t.getCompound("local_logistics").putLong("claim_tick", -1));
        malformed(t -> t.getCompound("local_logistics").putLong("collected_tick", 6000));
        malformed(t -> t.getCompound("local_logistics").putLong("session_cycle", 6));
    }

    private static CompoundTag valid() { return NativeGrowthCodec.write(adopted().localLogistics(receipt(5, -1, 6100, 1), true)); }
    private static void malformed(Consumer<CompoundTag> edit) {
        var tag = valid(); edit.accept(tag.getCompound("evolution")); var raw = tag.copy();
        assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
        assertEquals(raw, tag, "The reader must not rewrite unrecognized original data");
    }
}
