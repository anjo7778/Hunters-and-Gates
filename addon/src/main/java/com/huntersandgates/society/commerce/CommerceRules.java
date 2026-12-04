package com.huntersandgates.society.commerce;

/** Integer-only pricing; public helpers also make overflow edges independently testable. */
public final class CommerceRules {
    public static final long MAX_PRICE = 1_000_000_000_000L;
    private CommerceRules() {}
    public static long nextBid(long reserve, long current) {
        if (reserve < 1 || reserve > MAX_PRICE || current < 0 || current > MAX_PRICE) throw new IllegalArgumentException("Invalid auction price");
        if (current == 0) return reserve;
        long increment = Math.max(1, current / 20);
        return current > MAX_PRICE - increment ? -1 : Math.max(reserve, current + increment);
    }
    public static long workFee(long nativeValue, int workDays) {
        if (nativeValue < 0 || workDays < 1 || workDays > 30) throw new IllegalArgumentException("Invalid work quote");
        long daily = Math.max(10, Math.min(MAX_PRICE / 30, nativeValue / 20));
        return Math.min(MAX_PRICE, daily * workDays);
    }
    public static long npcBidLimit(long available, long nativeValue, int greed) {
        if (available < 0 || nativeValue < 0) return 0;
        // MAX_PRICE * 130 fits signed long; the old /200 ceiling wrongly
        // prevented wealthy buyers bidding at an exceptional item's appraisal.
        long value = Math.min(MAX_PRICE, nativeValue);
        int premium=110+(100-Math.clamp(greed,0,100))/5;
        return Math.min(MAX_PRICE, Math.min(available / 4, value * premium / 100));
    }
    public static int workDays(int specialistExperience, int rarity) {
        return Math.clamp(2 + Math.clamp(rarity, 0, 3) - Math.max(0, specialistExperience) / 20, 1, 8);
    }
}
