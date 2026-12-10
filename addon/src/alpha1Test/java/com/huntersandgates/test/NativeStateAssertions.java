package com.huntersandgates.test;

import java.util.Objects;
import java.util.TreeSet;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;

/** Exact native-state comparisons with bounded field-level failure evidence.
 * No field is omitted, normalized or allowed to change by this helper. */
final class NativeStateAssertions {
    private NativeStateAssertions() {}

    static void exactCompound(GameTestHelper helper, CompoundTag expected, CompoundTag actual, String operation) {
        if (expected.equals(actual)) return;
        var keys = new TreeSet<>(expected.getAllKeys());
        keys.addAll(actual.getAllKeys());
        var changes = keys.stream().filter(key -> !Objects.equals(expected.get(key), actual.get(key))).toList();
        String first = changes.isEmpty() ? "<unknown>" : changes.getFirst();
        helper.fail(operation + " changed fields " + changes + "; first " + first
                + ": " + bounded(expected.get(first)) + " -> " + bounded(actual.get(first)));
    }

    private static String bounded(Object value) {
        String text = String.valueOf(value);
        return text.length() <= 512 ? text : text.substring(0, 512) + "...";
    }
}
