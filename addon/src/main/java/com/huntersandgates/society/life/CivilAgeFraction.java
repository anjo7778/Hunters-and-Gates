package com.huntersandgates.society.life;

import java.math.BigInteger;
import java.util.Objects;

/** Exact nonnegative civil-age arithmetic; an exhausted range never rounds or wraps. */
public record CivilAgeFraction(BigInteger numerator, BigInteger denominator) implements Comparable<CivilAgeFraction> {
    public static final int NUMERATOR_BITS = 512;
    // The calendar's 256-bit phase fraction also needs exact solar-day/year divisors.
    public static final int DENOMINATOR_BITS = 320;
    public static final CivilAgeFraction ZERO = of(0);

    public CivilAgeFraction {
        Objects.requireNonNull(numerator); Objects.requireNonNull(denominator);
        if (numerator.signum() < 0 || denominator.signum() <= 0
                || numerator.bitLength() > 2 * NUMERATOR_BITS || denominator.bitLength() > 2 * DENOMINATOR_BITS + 64)
            throw new IllegalArgumentException("Civil age arithmetic outside its supported range");
        BigInteger gcd = numerator.gcd(denominator);
        numerator = numerator.divide(gcd); denominator = denominator.divide(gcd);
        if (numerator.bitLength() > NUMERATOR_BITS || denominator.bitLength() > DENOMINATOR_BITS)
            throw new IllegalArgumentException("Civil age fraction range exhausted");
    }

    public static CivilAgeFraction of(long value) { return new CivilAgeFraction(BigInteger.valueOf(value), BigInteger.ONE); }
    public static CivilAgeFraction of(long numerator, long denominator) {
        return new CivilAgeFraction(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator));
    }
    public CivilAgeFraction add(CivilAgeFraction other) {
        return new CivilAgeFraction(numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)), denominator.multiply(other.denominator));
    }
    public CivilAgeFraction subtract(CivilAgeFraction other) {
        return new CivilAgeFraction(numerator.multiply(other.denominator).subtract(other.numerator.multiply(denominator)), denominator.multiply(other.denominator));
    }
    public CivilAgeFraction multiply(long value) { return new CivilAgeFraction(numerator.multiply(BigInteger.valueOf(value)), denominator); }
    public CivilAgeFraction divide(long value) { return new CivilAgeFraction(numerator, denominator.multiply(BigInteger.valueOf(value))); }
    public long floor() { return numerator.divide(denominator).longValueExact(); }
    @Override public int compareTo(CivilAgeFraction other) {
        return numerator.multiply(other.denominator).compareTo(other.numerator.multiply(denominator));
    }
    @Override public String toString() { return denominator.equals(BigInteger.ONE) ? numerator.toString() : numerator + "/" + denominator; }
}
