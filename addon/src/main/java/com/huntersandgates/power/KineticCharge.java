package com.huntersandgates.power;

/**
 * Transient charge earned from the confirmed blocked portion of a hit. This class never reduces
 * damage or decides whether a guard succeeded. The server combat integration supplies that result.
 * Discard this state on death, logout, and dimension changes.
 */
public final class KineticCharge {
    public static final double DEFAULT_CAPACITY = 40.0;
    public static final double DEFAULT_GAIN_FRACTION = 0.5;
    public static final double DEFAULT_DECAY_PER_TICK = 0.05;

    private final double capacity;
    private final double gainFraction;
    private final double decayPerTick;
    private double charge;
    private long lastGameTick;

    public KineticCharge(double capacity, double gainFraction, double decayPerTick, long gameTick) {
        requireFiniteNonnegative(capacity, "capacity");
        requireFiniteNonnegative(gainFraction, "gainFraction");
        requireFiniteNonnegative(decayPerTick, "decayPerTick");
        requireTick(gameTick);
        if (capacity == 0.0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        if (gainFraction > 1.0) {
            throw new IllegalArgumentException("gainFraction must not exceed 1");
        }
        this.capacity = capacity;
        this.gainFraction = gainFraction;
        this.decayPerTick = decayPerTick;
        this.lastGameTick = gameTick;
    }

    public static KineticCharge standard(long gameTick) {
        return new KineticCharge(DEFAULT_CAPACITY, DEFAULT_GAIN_FRACTION,
                DEFAULT_DECAY_PER_TICK, gameTick);
    }

    public double capacity() {
        return capacity;
    }

    public synchronized double amount(long gameTick) {
        advanceTo(gameTick);
        return charge;
    }

    /** Returns the charge actually gained, after capacity and elapsed-tick decay are applied. */
    public synchronized double absorb(double blockedDamage, boolean actuallyBlocked, long gameTick) {
        requireFiniteNonnegative(blockedDamage, "blockedDamage");
        advanceTo(gameTick);
        if (!actuallyBlocked || blockedDamage == 0.0) {
            return 0.0;
        }
        double before = charge;
        double gain = Math.min(capacity - charge, blockedDamage * gainFraction);
        charge = Math.min(capacity, charge + gain);
        return charge - before;
    }

    /** A failed purchase does not consume charge. Elapsed game time still applies. */
    public synchronized boolean spend(double requested, long gameTick) {
        requireFiniteNonnegative(requested, "requested");
        if (requested == 0.0) {
            throw new IllegalArgumentException("requested must be positive");
        }
        advanceTo(gameTick);
        if (requested > charge) {
            return false;
        }
        charge = Math.max(0.0, charge - requested);
        return true;
    }

    /** Atomically consumes all remaining charge and returns its value. */
    public synchronized double discharge(long gameTick) {
        advanceTo(gameTick);
        double spent = charge;
        charge = 0.0;
        return spent;
    }

    private void advanceTo(long gameTick) {
        requireTick(gameTick);
        if (gameTick <= lastGameTick) {
            return;
        }
        long elapsed = gameTick - lastGameTick;
        charge = Math.max(0.0, charge - elapsed * decayPerTick);
        lastGameTick = gameTick;
    }

    private static void requireFiniteNonnegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(name + " must be finite and nonnegative");
        }
    }

    private static void requireTick(long gameTick) {
        if (gameTick < 0L) {
            throw new IllegalArgumentException("gameTick must be nonnegative");
        }
    }
}
