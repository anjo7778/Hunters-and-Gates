package com.huntersandgates.client.settings;

import java.util.concurrent.atomic.AtomicLong;

/** One revision sequence for explicit replay, conversations and cinematic lines. */
final class StoryPlayback {
    private static final AtomicLong NEXT = new AtomicLong(1);
    private StoryPlayback() {}
    static long next() { return NEXT.getAndIncrement(); }
}
