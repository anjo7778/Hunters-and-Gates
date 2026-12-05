package com.huntersandgates.society;

/** Pure finite arithmetic for one paid ward. Values are not actor, payment or damage capabilities. */
public record DivineWardBudget(double remaining) {
    public static final double CAPACITY = 8;
    public DivineWardBudget {
        if (!Double.isFinite(remaining) || remaining < 0 || remaining > CAPACITY)
            throw new IllegalArgumentException("Invalid finite Divine ward capacity");
    }
    public record Debit(float before, float after, double blocked, DivineWardBudget next) {}

    /** Existing native absorption keeps its whole original share. Roundoff cannot spend more than the ward owns. */
    public Debit debit(float incoming, float absorption) {
        if (!Float.isFinite(incoming) || incoming < 0 || !Float.isFinite(absorption) || absorption < 0)
            throw new IllegalArgumentException("Invalid native damage or absorption");
        double exposed = Math.max(0, (double) incoming - absorption);
        double offered = Math.min(remaining, exposed);
        float after = Math.max(Math.min(incoming, absorption), (float) ((double) incoming - offered));
        double actual = (double) incoming - after;
        if (actual > offered) { after = Math.min(incoming, Math.nextUp(after)); actual = (double) incoming - after; }
        if (actual <= 0) return new Debit(incoming, incoming, 0, this);
        if (actual > remaining || actual > exposed) throw new IllegalStateException("Native ward debit is not conserved");
        return new Debit(incoming, after, actual, new DivineWardBudget(remaining - actual));
    }
}
