package com.huntersandgates.society.generation;

import java.util.Objects;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import static com.huntersandgates.society.generation.SocietyGenerationSettings.EventIntensity;

/** Local creation draft, resolved once against the actual server's world seed. */
public record SocietyGenerationDraft(Mode mode, Long seedOverride, Era era, Population population,
        boolean dynamicProgression, boolean permanentNpcDeaths, boolean dynamicGuildFormation,
        EventIntensity eventIntensity, boolean exceptionalAwakenings) {
    /** One immutable default for the editor and confirmed worlds with no explicit society draft. */
    public static final SocietyGenerationDraft DEFAULT = new SocietyGenerationDraft(Mode.ORIGINAL, null,
            Era.FIRST_AWAKENING, Population.SMALL, true, true, true, EventIntensity.NORMAL, true);

    public SocietyGenerationDraft {
        Objects.requireNonNull(mode); Objects.requireNonNull(era); Objects.requireNonNull(population);
        Objects.requireNonNull(eventIntensity);
        if (mode == Mode.LEGACY && seedOverride != null)
            throw new IllegalArgumentException("Legacy mode cannot specify an original society seed");
    }

    public SocietyGenerationSettings resolve(long worldSeed) {
        SocietyGenerationPlan plan = mode == Mode.ORIGINAL
                ? SocietyGenerationPlan.original(worldSeed, seedOverride, era, population)
                : new SocietyGenerationPlan(VERSION, Mode.LEGACY, worldSeed, era, population);
        return new SocietyGenerationSettings(plan, dynamicProgression, permanentNpcDeaths,
                dynamicGuildFormation, eventIntensity, exceptionalAwakenings,
                mode == Mode.ORIGINAL ? EraFoundingPolicy.forEra(era) : null);
    }
}
