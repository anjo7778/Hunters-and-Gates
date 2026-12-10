package com.huntersandgates.transport.service;

/** Saved elapsed game seconds only. Unavailable prerequisites consume time, not distance. */
record RecoveryProgress(long elapsed, long last) {
    static RecoveryProgress sample(long elapsed, long duration, long last, long now, boolean open) {
        if (duration < 1 || elapsed < 0 || elapsed > duration || last < 0)
            throw new IllegalArgumentException("Invalid recovery progress");
        if (now <= last) return new RecoveryProgress(elapsed, last);
        long credited = open ? Math.min(duration - elapsed, now - last) : 0;
        return new RecoveryProgress(elapsed + credited, now);
    }
}
