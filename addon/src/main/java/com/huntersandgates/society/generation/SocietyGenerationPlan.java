package com.huntersandgates.society.generation;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/** Versioned, immutable generation inputs; native profiles remain the identity authority. */
public record SocietyGenerationPlan(int version, Mode mode, long seed, Era era, Population population) {
    public static final int VERSION = 1;
    public enum Mode { LEGACY, ORIGINAL }
    public enum Era { FIRST_AWAKENING, DEVELOPING, ESTABLISHED, VETERAN }
    public enum Population {
        SMALL(1000), NORMAL(3000), LARGE(10000), MASSIVE(50000);
        private final int target;
        Population(int target) { this.target = target; }
        /** Planning target only; native capacity and performance must be validated separately. */
        public int target() { return target; }
    }
    public enum Domain { HUNTER, CIVILIAN, GUILD, INSTITUTION, PRE_WORLD_HISTORY }

    public SocietyGenerationPlan {
        if (version != VERSION) throw new IllegalArgumentException("Unsupported generation version");
        Objects.requireNonNull(mode); Objects.requireNonNull(era); Objects.requireNonNull(population);
    }

    /** Only an explicitly identified new-world initialization may call this factory. */
    public static SocietyGenerationPlan original(long worldSeed, Long override, Era era, Population population) {
        long seed = override == null ? digest(worldSeed, "world-society-seed-v1", 0, 0, "seed") : override;
        return new SocietyGenerationPlan(VERSION, Mode.ORIGINAL, seed, era, population);
    }

    /** Existing worlds are not automatically converted or regenerated. */
    public static SocietyGenerationPlan legacy(long worldSeed) {
        return new SocietyGenerationPlan(VERSION, Mode.LEGACY, worldSeed, Era.ESTABLISHED, Population.NORMAL);
    }

    /** Stateless, order-independent field draw. Keys must be stable native founding slots, not list positions. */
    public int draw(Domain domain, int country, long slot, String field, int bound) {
        if (mode != Mode.ORIGINAL) throw new IllegalStateException("Legacy society is not generated");
        Objects.requireNonNull(domain);
        if (country < 0 || slot < 0 || field == null || field.isBlank() || field.length() > 128 || bound <= 0)
            throw new IllegalArgumentException("Invalid society generation key or bound");
        return (int) Long.remainderUnsigned(digest(seed, "v1/" + domain.name(), country, slot, field), bound);
    }

    private static long digest(long seed, String scope, int country, long slot, String field) {
        try {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            hash.update(ByteBuffer.allocate(20).putLong(seed).putInt(country).putLong(slot).array());
            byte[] namespace = scope.getBytes(StandardCharsets.UTF_8);
            byte[] key = field.getBytes(StandardCharsets.UTF_8);
            hash.update(ByteBuffer.allocate(4).putInt(namespace.length).array());
            hash.update(namespace);
            hash.update(ByteBuffer.allocate(4).putInt(key.length).array());
            hash.update(key);
            return ByteBuffer.wrap(hash.digest()).getLong();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
    }
}
