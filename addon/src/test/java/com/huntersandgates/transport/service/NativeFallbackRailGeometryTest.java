package com.huntersandgates.transport.service;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeFallbackRailGeometryTest {
    private static NativeFallbackRailGeometry.Key key() {
        return new NativeFallbackRailGeometry.Key(0, 64, 0, 0, 128, 64, 0, 8, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private static NativeFallbackRailGeometry.Key changed(int index, Object value) throws Exception {
        RecordComponent[] fields = NativeFallbackRailGeometry.Key.class.getRecordComponents();
        Object[] values = new Object[fields.length];
        for (int i = 0; i < fields.length; i++) values[i] = fields[i].getAccessor().invoke(key());
        values[index] = value;
        return NativeFallbackRailGeometry.Key.class.getDeclaredConstructor(
                Arrays.stream(fields).map(RecordComponent::getType).toArray(Class<?>[]::new)).newInstance(values);
    }

    @Test void ordinaryConstructorsRemainUncachedOutsideTheExactFallbackScope() {
        assertFalse(NativeFallbackRailGeometry.active());
        assertNotSame(NativeFallbackRailGeometry.geometry(key(), Object::new),
                NativeFallbackRailGeometry.geometry(key(), Object::new));
        var cache = new NativeFallbackRailGeometry();
        Object scoped = cache.construct(() -> NativeFallbackRailGeometry.geometry(key(), Object::new));
        assertFalse(NativeFallbackRailGeometry.active());
        assertNotSame(scoped, NativeFallbackRailGeometry.geometry(key(), Object::new));
    }

    @Test void repeatedImmutableGeometryCallsTheNativeConstructorOncePerPathData() {
        var cache = new NativeFallbackRailGeometry();
        var calls = new AtomicInteger();
        Object first = cache.construct(() -> NativeFallbackRailGeometry.geometry(key(), () -> {
            calls.incrementAndGet(); return new Object();
        }));
        for (int i = 0; i < 256; i++) assertSame(first, cache.construct(() ->
                NativeFallbackRailGeometry.geometry(key(), () -> { calls.incrementAndGet(); return new Object(); })));
        assertEquals(1, calls.get());
        assertNotSame(first, new NativeFallbackRailGeometry().construct(() ->
                NativeFallbackRailGeometry.geometry(key(), Object::new)));
    }

    @Test void everyConstructorInputInvalidatesAndOnlyOneGeometryIsRetained() throws Exception {
        RecordComponent[] fields = NativeFallbackRailGeometry.Key.class.getRecordComponents();
        for (int i = 0; i < fields.length; i++) {
            Object old = fields[i].getAccessor().invoke(key());
            Object next;
            if (fields[i].getType() == long.class) next = ((Long) old) + 1;
            else if (fields[i].getType() == int.class) next = ((Integer) old) + 1;
            else next = ((Double) old) + .25;
            var distinct = changed(i, next);
            var cache = new NativeFallbackRailGeometry();
            Object before = cache.construct(() -> NativeFallbackRailGeometry.geometry(key(), Object::new));
            Object after = cache.construct(() -> NativeFallbackRailGeometry.geometry(distinct, Object::new));
            assertNotSame(before, after, fields[i].getName());
            assertSame(after, cache.construct(() -> NativeFallbackRailGeometry.geometry(distinct, Object::new)));
            assertNotSame(before, cache.construct(() -> NativeFallbackRailGeometry.geometry(key(), Object::new)),
                    "The prior entry was replaced, not accumulated");
        }
    }

    @Test void signedZeroStaysDistinctAndEveryNonfiniteInputKeepsNativeConstruction() throws Exception {
        var cache = new NativeFallbackRailGeometry();
        Object positiveZero = cache.construct(() -> NativeFallbackRailGeometry.geometry(key(), Object::new));
        var negativeZero = changed(9, -0.0);
        assertNotSame(positiveZero, cache.construct(() -> NativeFallbackRailGeometry.geometry(negativeZero, Object::new)));
        RecordComponent[] fields = NativeFallbackRailGeometry.Key.class.getRecordComponents();
        for (int i = 0; i < fields.length; i++) if (fields[i].getType() == double.class) {
            for (double value : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
                var invalid = changed(i, value);
                assertNotSame(cache.construct(() -> NativeFallbackRailGeometry.geometry(invalid, Object::new)),
                        cache.construct(() -> NativeFallbackRailGeometry.geometry(invalid, Object::new)), fields[i].getName());
            }
        }
    }

    @Test void originalExceptionsAndAbsentResultsAreNotCachedAndScopeAlwaysCloses() {
        var cache = new NativeFallbackRailGeometry();
        var failure = new IllegalStateException("native constructor failure");
        assertSame(failure, assertThrows(IllegalStateException.class, () -> cache.construct(() ->
                NativeFallbackRailGeometry.geometry(key(), () -> { throw failure; }))));
        assertFalse(NativeFallbackRailGeometry.active());
        assertNull(cache.construct(() -> NativeFallbackRailGeometry.geometry(key(), () -> null)));
        var created = new Object();
        assertSame(created, cache.construct(() -> NativeFallbackRailGeometry.geometry(key(), () -> created)));
        assertFalse(NativeFallbackRailGeometry.active());
    }

    @Test void nestedFallbackConstructionRestoresTheOriginalOwnerEvenOnFailure() {
        var outer = new NativeFallbackRailGeometry();
        var inner = new NativeFallbackRailGeometry();
        outer.construct(() -> {
            Object original = NativeFallbackRailGeometry.geometry(key(), Object::new);
            assertNotSame(original, inner.construct(() -> NativeFallbackRailGeometry.geometry(key(), Object::new)));
            assertThrows(IllegalArgumentException.class, () -> inner.construct(() -> { throw new IllegalArgumentException(); }));
            assertSame(original, NativeFallbackRailGeometry.geometry(key(), Object::new));
            return null;
        });
        assertFalse(NativeFallbackRailGeometry.active());
    }
}
