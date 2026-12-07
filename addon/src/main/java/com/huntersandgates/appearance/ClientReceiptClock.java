package com.huntersandgates.appearance;

/**
 * Age of transient presentation messages in the current client session.
 * Advance once per unpaused client tick, independently of synchronized world
 * time. This clock never drives entity animation, gameplay, or saved schedules.
 */
public final class ClientReceiptClock {
    private Object session = new Object();
    private long tick;

    public static final class Receipt {
        private final Object session;
        private final long tick;
        private Receipt(Object session, long tick) {
            this.session = session;
            this.tick = tick;
        }
    }

    public Receipt received() {
        return new Receipt(session, tick);
    }

    public void advance() {
        // A rollover must expire old messages, never make their ages negative.
        if (tick == Long.MAX_VALUE) reset();
        else tick++;
    }

    public void reset() {
        session = new Object();
        tick = 0;
    }

    public boolean fresh(Receipt receipt, int maximumAge) {
        if (maximumAge < 0) throw new IllegalArgumentException("Negative receipt lifetime");
        return receipt != null && receipt.session == session
                && tick >= receipt.tick && tick - receipt.tick <= maximumAge;
    }
}
