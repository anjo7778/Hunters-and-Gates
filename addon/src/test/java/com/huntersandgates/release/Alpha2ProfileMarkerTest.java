package com.huntersandgates.release;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class Alpha2ProfileMarkerTest {
    /** Literal schema-1 payload: compatibility must not depend on today's writer. */
    private static CompoundTag checkpoint(String profile) {
        var tag = new CompoundTag();
        tag.putInt("schema", 1);
        tag.putString("profile", profile);
        return tag;
    }

    private static void refusesWithoutMutation(CompoundTag tag) {
        var original = tag.copy();
        assertThrows(IllegalArgumentException.class, () -> Alpha1Profile.Marker.read(tag));
        assertEquals(original, tag);
    }

    @Test void originalAlpha1MarkerAndNewAlpha2MarkerRoundTripWithoutConversion() {
        for (String profile : new String[]{"alpha1-awakening-v1", "alpha2-age-of-monarchs-v1"}) {
            var tag = checkpoint(profile);
            var original = tag.copy();
            var marker = Alpha1Profile.Marker.read(tag);
            assertFalse(marker.isDirty());
            assertEquals(original, tag);
            assertEquals(original, marker.save(new CompoundTag(), null));
        }
    }

    @Test void decodedMarkerDoesNotFollowMutationsToTheInputPayload() {
        var tag = checkpoint("alpha2-age-of-monarchs-v1");
        var marker = Alpha1Profile.Marker.read(tag);
        tag.putString("profile", "alpha1-awakening-v1");
        assertEquals(checkpoint("alpha2-age-of-monarchs-v1"), marker.save(new CompoundTag(), null));
    }

    @Test void unknownLegacyAndNoncanonicalProfileMarkersAreNeverNormalized() {
        for (String profile : new String[]{"legacy", "unknown", "", "alpha2-age-of-monarchs-v2",
                "ALPHA2-AGE-OF-MONARCHS-V1", " alpha2-age-of-monarchs-v1", "alpha2-age-of-monarchs-v1\n",
                "alpha1-awakening-v1 "}) refusesWithoutMutation(checkpoint(profile));
    }

    @Test void nullEmptyMissingAndExtraFieldsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> Alpha1Profile.Marker.read(null));
        refusesWithoutMutation(new CompoundTag());
        for (String field : new String[]{"schema", "profile"}) {
            var tag = checkpoint("alpha2-age-of-monarchs-v1");
            tag.remove(field);
            refusesWithoutMutation(tag);
        }
        var extra = checkpoint("alpha2-age-of-monarchs-v1");
        extra.putString("future_field", "preserve me");
        refusesWithoutMutation(extra);
    }

    @Test void schemaRequiresTheExactIntegerTypeAndVersion() {
        for (Consumer<CompoundTag> corrupt : List.<Consumer<CompoundTag>>of(
                tag -> tag.putInt("schema", 0), tag -> tag.putInt("schema", 2),
                tag -> tag.putBoolean("schema", true), tag -> tag.putShort("schema", (short) 1),
                tag -> tag.putLong("schema", 1), tag -> tag.putFloat("schema", 1),
                tag -> tag.putDouble("schema", 1), tag -> tag.putString("schema", "1"))) {
            var tag = checkpoint("alpha2-age-of-monarchs-v1");
            corrupt.accept(tag);
            refusesWithoutMutation(tag);
        }
    }

    @Test void profileMustBeAnNbtStringRatherThanACoercedValue() {
        for (Consumer<CompoundTag> corrupt : List.<Consumer<CompoundTag>>of(
                tag -> tag.putBoolean("profile", true), tag -> tag.putInt("profile", 2),
                tag -> tag.put("profile", checkpoint("alpha2-age-of-monarchs-v1")))) {
            var tag = checkpoint("alpha2-age-of-monarchs-v1");
            corrupt.accept(tag);
            refusesWithoutMutation(tag);
        }
    }
}
