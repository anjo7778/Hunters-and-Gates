package com.huntersandgates.society.commerce;

/** Quote signal from currently listed, real auction lots and funded bids; not an inventory or wallet. */
public record RegionalPricePressure(int listedLots, int fundedLots) {
    public static final long MAX_PRICE = 1_000_000_000_000L;
    public RegionalPricePressure {
        if (listedLots < 0 || listedLots > 512 || fundedLots < 0 || fundedLots > listedLots)
            throw new IllegalArgumentException("Invalid observed auction book");
    }
    /** Conservative provisional pressure, 75–130% of the authoritative native value. */
    public int percent() {
        if (listedLots == 0) return 100;
        int demand = 30 * fundedLots / listedLots;
        int surplus = Math.min(25, 5 * Math.max(0, listedLots - fundedLots - 1));
        return 100 + demand - surplus;
    }
    public long quote(long nativeValue) {
        if (nativeValue < 1 || nativeValue > MAX_PRICE) throw new IllegalArgumentException("Invalid native value");
        return Math.clamp(nativeValue * percent() / 100, 1, MAX_PRICE);
    }
}
