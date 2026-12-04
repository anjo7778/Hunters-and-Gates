package com.huntersandgates.equipment;

import java.util.Objects;
import java.util.UUID;

/** Deterministic, one-roll-per-native-instance exceptional discovery; no player-rank scaling. */
public final class ExceptionalCrystalRules {
    public static final int BASIS=10_000;
    public static final int GOD_CHANCE=100; // 1%
    public static final int OMEGA_CHANCE=500; // 5%, exclusive of God
    public enum Outcome { NONE, OMEGA, GOD }
    public static Outcome outcome(int roll){
        if(roll<0||roll>=BASIS)throw new IllegalArgumentException("Invalid exceptional discovery roll");
        return roll<GOD_CHANCE?Outcome.GOD:roll<GOD_CHANCE+OMEGA_CHANCE?Outcome.OMEGA:Outcome.NONE;
    }
    private static long mix(long n){
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    public static int roll(long seed,UUID instance){
        Objects.requireNonNull(instance);
        long hash=mix(seed^0x3f182aee9d5c6a4bL)^mix(instance.getMostSignificantBits())^mix(instance.getLeastSignificantBits());
        return (int)Long.remainderUnsigned(mix(hash),BASIS);
    }
    private ExceptionalCrystalRules(){}
}
