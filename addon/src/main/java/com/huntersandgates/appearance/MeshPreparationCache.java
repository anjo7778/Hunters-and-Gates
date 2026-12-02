package com.huntersandgates.appearance;

import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** Bounded native mesh preparation, including a cached failure/fallback result.
 * A skin which exceeds the optional wall budget must not rebuild on every frame.
 * Keys describe the skin, body settings and armor; changing a key permits a fresh
 * attempt. Weak mesh identities also allow resource-reloaded meshes to disappear.
 */
public final class MeshPreparationCache<M, K, V> {
    public enum Outcome { COMPLETE, WITHOUT_CONNECTED_WALLS, UNAVAILABLE }
    public record Result<V>(V value, Outcome outcome, Throwable failure) {}
    private record Entry<K, V>(K key, Result<V> result) {}
    private final Map<M, Entry<K, V>> entries = new WeakHashMap<>();

    public Result<V> get(M mesh, K key) {
        var entry = entries.get(mesh);
        return entry != null && Objects.equals(entry.key(), key) ? entry.result() : null;
    }

    public Result<V> resolve(M mesh, K key, Supplier<V> complete,
                             Supplier<V> withoutConnectedWalls, V unavailable) {
        var cached = get(mesh, key);
        if (cached != null) return cached;
        Result<V> result;
        try {
            result = new Result<>(complete.get(), Outcome.COMPLETE, null);
        } catch (SkinShellEdges.BudgetExceededException overBudget) {
            try {
                // Retain the selected contour and textured outer surfaces; only
                // the optional alpha-edge side walls are omitted.
                result = new Result<>(withoutConnectedWalls.get(), Outcome.WITHOUT_CONNECTED_WALLS, overBudget);
            } catch (RuntimeException | LinkageError failure) {
                result = new Result<>(unavailable, Outcome.UNAVAILABLE, failure);
            }
        } catch (RuntimeException | LinkageError failure) {
            result = new Result<>(unavailable, Outcome.UNAVAILABLE, failure);
        }
        entries.put(mesh, new Entry<>(key, result));
        return result;
    }

    public void clear() { entries.clear(); }
}
