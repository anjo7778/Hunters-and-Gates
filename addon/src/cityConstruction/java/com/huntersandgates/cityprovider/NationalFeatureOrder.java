package com.huntersandgates.cityprovider;

import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import java.util.*;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;

/** The ordered view is used only to number features. The biome lookup and native RNG stay native. */
public final class NationalFeatureOrder {
    private NationalFeatureOrder() {}

    /** Implemented by the exact pinned Tellus source. No shared registry survives a world unload. */
    public interface Source {
        void hg$bindFeatureOrder();
        boolean hg$orderedFeatures();
    }

    public static void bind(ChunkGenerator city, ChunkGenerator terrain) {
        if (!(terrain instanceof EarthChunkGenerator) || city.getBiomeSource()!=terrain.getBiomeSource()
                || !(terrain.getBiomeSource() instanceof Source source))
            throw new IllegalStateException("Expected one shared native Tellus biome source");
        source.hg$bindFeatureOrder();
        // Initial pack validation can already have populated both lazy tables. Rebuild on
        // the activation thread before exposing this layout to any physical generation.
        for (var generator : List.of(terrain, city)) {
            generator.refreshFeaturesPerStep();
            generator.validate();
        }
    }

    public static Set<Holder<Biome>> ordered(Set<Holder<Biome>> members) {
        return byKey(members, holder -> holder.unwrapKey().orElseThrow(
                () -> new IllegalStateException("Unregistered native biome")).location().toString());
    }

    static <T> Set<T> byKey(Set<T> members, Function<T,String> key) {
        var indexed=new TreeMap<String,T>();
        for (var member:members) {
            if (indexed.putIfAbsent(key.apply(member),member)!=null)
                throw new IllegalArgumentException("Repeated biome key");
        }
        if (indexed.isEmpty()) throw new IllegalArgumentException("No native biomes");
        return Collections.unmodifiableSet(new LinkedHashSet<>(indexed.values()));
    }
}
