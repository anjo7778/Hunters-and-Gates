package com.huntersandgates.integration.auras;

import com.mojang.logging.LogUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;

/** Read-only presentation adapter. Native selection, claims, resources and Aura state keep their owners. */
public final class MonarchAuraBridge {
    public static final String PALETTE_CLASS = "net.slraura.client.aura.AuraPalette";
    private static final List<String> NATIVE_PALETTES = List.of("BLUE", "PURPLE", "RED", "WHITE", "YELLOW", "BLOOD", "CRIMSON");
    private static volatile Map<String, Object> nativePalettes;
    private static volatile boolean unavailable;

    private MonarchAuraBridge() {}

    /** Reads the actual registered native object; a family, tag or unregistered id cannot supply identity. */
    public static Optional<String> mappedIdentity(Entity actor) {
        if (actor == null) return Optional.empty();
        try {
            return VesselRegistry.of(actor)
                    .filter(vessel -> vessel.kind() == Vessel.Kind.MONARCH && !vessel.hasLegacyJobId()
                            && VesselRegistry.byId(vessel.id()).orElse(null) == vessel)
                    .map(vessel -> vessel.id().toString())
                    .filter(id -> MonarchAuraStyles.palette(id).isPresent());
        } catch (RuntimeException | LinkageError missingNativeState) {
            return Optional.empty();
        }
    }

    public static Optional<String> paletteName(Entity actor) {
        return mappedIdentity(actor).flatMap(MonarchAuraStyles::palette);
    }

    /** The original palette is retained unless both archives and the installed injection are witnessed. */
    public static Object overridePalette(Entity actor, Object original) {
        if (!SlrAuraPins.supported() || unavailable || !(original instanceof Enum<?> originalPalette)
                || !PALETTE_CLASS.equals(originalPalette.getDeclaringClass().getName())) return original;
        var selected = paletteName(actor);
        if (selected.isEmpty()) return original;
        try {
            var values = nativePalettes;
            if (values == null) values = resolvePalettes(originalPalette.getDeclaringClass());
            Object result = values.get(selected.orElseThrow());
            return result != null && result.getClass() == original.getClass() ? result : original;
        } catch (RuntimeException | LinkageError error) {
            unavailable = true;
            LogUtils.getLogger().warn("Hunters & Gates: reviewed Monarch Aura palettes unavailable; retaining native presentation", error);
            return original;
        }
    }

    private static synchronized Map<String, Object> resolvePalettes(Class<?> type) {
        if (nativePalettes != null) return nativePalettes;
        Object[] constants = type.getEnumConstants();
        if (constants == null || constants.length != NATIVE_PALETTES.size())
            throw new IllegalStateException("Unexpected native Aura palette set");
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < constants.length; i++) {
            if (!(constants[i] instanceof Enum<?> value) || value.ordinal() != i
                    || !NATIVE_PALETTES.get(i).equals(value.name()))
                throw new IllegalStateException("Unexpected native Aura palette identity");
            result.put(value.name(), value);
        }
        nativePalettes = Map.copyOf(result);
        return nativePalettes;
    }
}
