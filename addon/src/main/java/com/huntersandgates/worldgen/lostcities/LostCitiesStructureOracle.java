package com.huntersandgates.worldgen.lostcities;

import com.huntersandgates.worldgen.CityStructureReferenceFacts;
import com.huntersandgates.worldgen.lostcities.mixin.LostCitiesConfigAccessor;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mcjty.lostcities.setup.Config;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;

/** Optional native facade, reached only after the exact supported runtime is ready. */
public final class LostCitiesStructureOracle {
    private LostCitiesStructureOracle() {}

    public static CityStructureReferenceFacts.Configuration configuration(ServerLevel level) {
        // In the pinned 8.4.8 bytecode the native cache starts as an empty non-null
        // set, but its loader only populates null. Read the configured list for our
        // schema-3 oracle; never repair that global cache or change legacy worlds.
        var values = LostCitiesConfigAccessor.huntersgates$avoidStructures().get();
        if (values == null || values.size() > CityStructureReferenceFacts.MAX_STRUCTURE_TYPES)
            throw new IllegalStateException("Configured structures exceed the reviewed city oracle bound");
        Set<ResourceLocation> configured = new HashSet<>();
        for (String value : List.copyOf(values)) {
            if (value.length() > 256)
                throw new IllegalStateException("Configured structure identity exceeds the reviewed city oracle bound");
            configured.add(ResourceLocation.parse(value));
        }
        var rules = new CityStructureReferenceFacts.Rules(Config.AVOID_VILLAGES.get(),
                Config.AVOID_VILLAGES_ADJACENT.get(), Config.AVOID_STRUCTURES_ADJACENT.get(),
                Config.AVOID_FLATTENING.get(), !configured.isEmpty());
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        if (registry.size() > CityStructureReferenceFacts.MAX_STRUCTURE_TYPES)
            throw new IllegalStateException("Structure registry exceeds the reviewed city oracle bound");
        Map<String, Integer> structures = new HashMap<>();
        for (var entry : registry.entrySet()) {
            int flags = registry.getHolderOrThrow(entry.getKey()).is(StructureTags.VILLAGE)
                    ? CityStructureReferenceFacts.VILLAGE : 0;
            if (configured.contains(entry.getKey().location())) flags |= CityStructureReferenceFacts.CONFIGURED_STRUCTURE;
            structures.put(entry.getKey().location().toString(), flags);
        }
        // An unregistered configured ID still affects native hasAvoidedStructures
        // and must remain in the saved configuration fingerprint. Order and
        // duplicate entries do not change the meaning of the native set.
        for (var id : configured)
            structures.putIfAbsent(id.toString(), CityStructureReferenceFacts.CONFIGURED_STRUCTURE);
        return CityStructureReferenceFacts.Configuration.of(rules, structures);
    }
}
