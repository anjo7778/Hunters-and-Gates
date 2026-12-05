package com.huntersandgates.society.generation;

import java.nio.ByteBuffer;
import java.util.Objects;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.Era;

/**
 * Frozen starting conditions for a newly created original society. These values
 * are saved with the founding transaction; loading never derives them again from
 * the current era defaults. They do not grant player experience or past clears.
 */
public record EraFoundingPolicy(int version, Era era, int guildPresencePercent,
        int guildRosterPercent, int guildExperiencePercent, int guildTreasuryPercent,
        int guildReputationPercent, int hunterExperiencePercent, int hunterReputationPercent,
        int founderMinimumAge, int founderMaximumAge, boolean licensingAvailable,
        boolean academyAvailable, boolean advancedServicesAvailable, int backstoryYears) {
    public static final int VERSION = 1;
    static final int ENCODED_SIZE = 17;

    public EraFoundingPolicy {
        Objects.requireNonNull(era);
        if (version != VERSION || !percent(guildPresencePercent) || !percent(guildRosterPercent)
                || !percent(guildExperiencePercent) || !percent(guildTreasuryPercent)
                || !percent(guildReputationPercent) || !percent(hunterExperiencePercent)
                || !percent(hunterReputationPercent) || founderMinimumAge < 18
                || founderMaximumAge < founderMinimumAge || founderMaximumAge > 100
                || backstoryYears < 0 || backstoryYears > 120
                || (academyAvailable || advancedServicesAvailable) && !licensingAvailable
                || era == Era.FIRST_AWAKENING && backstoryYears != 0)
            throw new IllegalArgumentException("Unsupported or malformed era founding policy");
    }

    /** Only new-world creation calls this factory. Existing saves never do. */
    public static EraFoundingPolicy forEra(Era era) {
        return switch (Objects.requireNonNull(era)) {
            case FIRST_AWAKENING -> new EraFoundingPolicy(VERSION, era,
                    0, 0, 0, 0, 0, 0, 0, 18, 35, false, false, false, 0);
            case DEVELOPING -> new EraFoundingPolicy(VERSION, era,
                    40, 40, 20, 25, 25, 20, 20, 18, 45, true, true, false, 1);
            case ESTABLISHED -> new EraFoundingPolicy(VERSION, era,
                    100, 100, 65, 65, 65, 65, 65, 18, 65, true, true, true, 8);
            case VETERAN -> new EraFoundingPolicy(VERSION, era,
                    100, 100, 100, 100, 100, 100, 100, 18, 85, true, true, true, 30);
        };
    }

    /** A neutral answer is absence, never a retrofit of new defaults into an old save. */
    public static java.util.Optional<EraFoundingPolicy> configured(net.minecraft.server.MinecraftServer server) {
        return NativeEraFoundingPolicy.configured(server);
    }

    void write(ByteBuffer out) {
        out.putInt(version).put((byte) switch (era) {
            case FIRST_AWAKENING -> 0; case DEVELOPING -> 1; case ESTABLISHED -> 2; case VETERAN -> 3;
        }).put((byte) guildPresencePercent).put((byte) guildRosterPercent)
                .put((byte) guildExperiencePercent).put((byte) guildTreasuryPercent)
                .put((byte) guildReputationPercent).put((byte) hunterExperiencePercent)
                .put((byte) hunterReputationPercent).put((byte) founderMinimumAge)
                .put((byte) founderMaximumAge).put((byte) ((licensingAvailable ? 1 : 0)
                        | (academyAvailable ? 2 : 0) | (advancedServicesAvailable ? 4 : 0)))
                .putShort((short) backstoryYears);
    }

    static EraFoundingPolicy read(ByteBuffer in) {
        int version = in.getInt();
        Era era = switch (in.get()) {
            case 0 -> Era.FIRST_AWAKENING; case 1 -> Era.DEVELOPING;
            case 2 -> Era.ESTABLISHED; case 3 -> Era.VETERAN;
            default -> throw new IllegalArgumentException("Unknown founding era");
        };
        int presence = Byte.toUnsignedInt(in.get()), roster = Byte.toUnsignedInt(in.get());
        int experience = Byte.toUnsignedInt(in.get()), treasury = Byte.toUnsignedInt(in.get());
        int reputation = Byte.toUnsignedInt(in.get()), hunterExperience = Byte.toUnsignedInt(in.get());
        int hunterReputation = Byte.toUnsignedInt(in.get()), minAge = Byte.toUnsignedInt(in.get());
        int maxAge = Byte.toUnsignedInt(in.get()), flags = Byte.toUnsignedInt(in.get());
        if ((flags & ~7) != 0) throw new IllegalArgumentException("Unknown founding availability");
        return new EraFoundingPolicy(version, era, presence, roster, experience, treasury, reputation,
                hunterExperience, hunterReputation, minAge, maxAge, (flags & 1) != 0,
                (flags & 2) != 0, (flags & 4) != 0, Short.toUnsignedInt(in.getShort()));
    }

    private static boolean percent(int value) { return value >= 0 && value <= 100; }
}
