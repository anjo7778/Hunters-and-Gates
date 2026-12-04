package com.huntersandgates.society.generation;

import java.nio.ByteBuffer;
import java.util.Objects;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;

/** Immutable founding configuration; mutable runtime policies remain native-owned. */
public record SocietyGenerationSettings(SocietyGenerationPlan plan, boolean dynamicProgression,
        boolean permanentNpcDeaths, boolean dynamicGuildFormation, EventIntensity eventIntensity,
        boolean exceptionalAwakenings, EraFoundingPolicy eraPolicy) {
    public enum EventIntensity { OFF, LOW, NORMAL, HIGH }
    private static final int MAGIC = 0x48475347; // HGSG
    private static final int LEGACY_SCHEMA = 1;
    private static final int POLICY_SCHEMA = 2;
    private static final int SIZE = 25;
    private static final int KNOWN_FLAGS = 0x0f;

    public SocietyGenerationSettings {
        Objects.requireNonNull(plan); Objects.requireNonNull(eventIntensity);
        if (eraPolicy != null && (plan.mode() != Mode.ORIGINAL || eraPolicy.era() != plan.era()))
            throw invalid();
    }

    /** Version-one callers and saves keep their exact original semantics and bytes. */
    public SocietyGenerationSettings(SocietyGenerationPlan plan, boolean dynamicProgression,
            boolean permanentNpcDeaths, boolean dynamicGuildFormation, EventIntensity eventIntensity,
            boolean exceptionalAwakenings) {
        this(plan, dynamicProgression, permanentNpcDeaths, dynamicGuildFormation,
                eventIntensity, exceptionalAwakenings, null);
    }

    /** Fixed-size versioned record. Explicit IDs are frozen; enum order is not persisted. */
    public byte[] encode() {
        int flags = (dynamicProgression ? 1 : 0) | (permanentNpcDeaths ? 2 : 0)
                | (dynamicGuildFormation ? 4 : 0) | (exceptionalAwakenings ? 8 : 0);
        var output = ByteBuffer.allocate(SIZE + (eraPolicy == null ? 0 : EraFoundingPolicy.ENCODED_SIZE));
        output.putInt(MAGIC).putInt(eraPolicy == null ? LEGACY_SCHEMA : POLICY_SCHEMA).putInt(plan.version())
                .putLong(plan.seed())
                .put((byte) switch (plan.mode()) { case LEGACY -> 0; case ORIGINAL -> 1; })
                .put((byte) switch (plan.era()) {
                    case FIRST_AWAKENING -> 0; case DEVELOPING -> 1; case ESTABLISHED -> 2; case VETERAN -> 3;
                }).put((byte) switch (plan.population()) {
                    case SMALL -> 0; case NORMAL -> 1; case LARGE -> 2; case MASSIVE -> 3;
                }).put((byte) flags).put((byte) switch (eventIntensity) {
                    case OFF -> 0; case LOW -> 1; case NORMAL -> 2; case HIGH -> 3;
                });
        if (eraPolicy != null) eraPolicy.write(output);
        return output.array();
    }

    /** Reject unknown, truncated and noncanonical records; the native adapter quarantines the original. */
    public static SocietyGenerationSettings decode(byte[] encoded) {
        if (encoded == null || encoded.length != SIZE && encoded.length != SIZE + EraFoundingPolicy.ENCODED_SIZE)
            throw invalid();
        ByteBuffer input = ByteBuffer.wrap(encoded);
        if (input.getInt() != MAGIC) throw invalid();
        int schema = input.getInt();
        if (schema != LEGACY_SCHEMA && schema != POLICY_SCHEMA
                || encoded.length != SIZE + (schema == POLICY_SCHEMA ? EraFoundingPolicy.ENCODED_SIZE : 0))
            throw invalid();
        int version = input.getInt();
        long seed = input.getLong();
        Mode mode = switch (input.get()) { case 0 -> Mode.LEGACY; case 1 -> Mode.ORIGINAL; default -> throw invalid(); };
        Era era = switch (input.get()) {
            case 0 -> Era.FIRST_AWAKENING; case 1 -> Era.DEVELOPING; case 2 -> Era.ESTABLISHED;
            case 3 -> Era.VETERAN; default -> throw invalid();
        };
        Population population = switch (input.get()) {
            case 0 -> Population.SMALL; case 1 -> Population.NORMAL; case 2 -> Population.LARGE;
            case 3 -> Population.MASSIVE; default -> throw invalid();
        };
        int flags = Byte.toUnsignedInt(input.get());
        if ((flags & ~KNOWN_FLAGS) != 0) throw invalid();
        EventIntensity events = switch (input.get()) {
            case 0 -> EventIntensity.OFF; case 1 -> EventIntensity.LOW; case 2 -> EventIntensity.NORMAL;
            case 3 -> EventIntensity.HIGH; default -> throw invalid();
        };
        return new SocietyGenerationSettings(new SocietyGenerationPlan(version, mode, seed, era, population),
                (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, events, (flags & 8) != 0,
                schema == POLICY_SCHEMA ? EraFoundingPolicy.read(input) : null);
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Unsupported or malformed society generation settings");
    }
}
