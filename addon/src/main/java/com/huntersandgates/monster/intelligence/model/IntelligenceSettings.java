package com.huntersandgates.monster.intelligence.model;

import java.util.Objects;

/** Behavioral settings, independent of native damage, rank and magical Intelligence. */
public record IntelligenceSettings(Sophistication sophistication, Retention retention,
        int maxOpponents, int maxCuesPerOpponent, int maxReceipts,
        int decisionsPerTick, int decisionIntervalTicks, int maxMinds, int maxReports) {
    public enum Sophistication { BASIC, ADVANCED, REALISTIC, EXTREME }
    public enum Retention {
        ENCOUNTER(1_200L), SHORT_TERM(12_000L), LONG_TERM(168_000L), LIFETIME(Long.MAX_VALUE);
        private final long ticks;
        Retention(long ticks) { this.ticks = ticks; }
        public long ticks() { return ticks; }
        public boolean expired(long observedAt, long now) { return now >= observedAt && now - observedAt > ticks; }
    }
    public static final int HARD_OPPONENTS = 32, HARD_CUES = 16, HARD_RECEIPTS = 256;
    public IntelligenceSettings {
        Objects.requireNonNull(sophistication); Objects.requireNonNull(retention);
        bounded(maxOpponents, 1, HARD_OPPONENTS); bounded(maxCuesPerOpponent, 1, HARD_CUES);
        bounded(maxReceipts, 16, HARD_RECEIPTS); bounded(decisionsPerTick, 1, 128);
        bounded(decisionIntervalTicks, 1, 100); bounded(maxMinds, 16, 8192); bounded(maxReports, 1, 64);
    }
    public IntelligenceSettings(Sophistication sophistication, Retention retention) {
        this(sophistication, retention, 8, 8, 128, 16, 10, 2048, 16);
    }
    public static IntelligenceSettings defaults() { return new IntelligenceSettings(Sophistication.ADVANCED, Retention.LONG_TERM); }
    public IntelligenceSettings withSophistication(Sophistication value) {
        return new IntelligenceSettings(value,retention,maxOpponents,maxCuesPerOpponent,maxReceipts,
                decisionsPerTick,decisionIntervalTicks,maxMinds,maxReports);
    }
    public IntelligenceSettings withRetention(Retention value) {
        return new IntelligenceSettings(sophistication,value,maxOpponents,maxCuesPerOpponent,maxReceipts,
                decisionsPerTick,decisionIntervalTicks,maxMinds,maxReports);
    }
    private static void bounded(int value,int min,int max) {
        if (value<min || value>max) throw new IllegalArgumentException("Intelligence setting outside supported bounds");
    }
}
