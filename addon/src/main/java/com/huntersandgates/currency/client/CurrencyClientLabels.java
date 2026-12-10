package com.huntersandgates.currency.client;

import java.util.regex.Pattern;

/** Connection-scoped presentation only. Payment code never reads this client cache. */
public final class CurrencyClientLabels {
    private static final Pattern CREDITS = Pattern.compile("\\bCredits\\b");
    private static volatile boolean credits;
    private CurrencyClientLabels() {}
    public static void acceptServerUnit(boolean value) { credits = value; }
    public static void reset() { credits = false; }
    public static boolean isCredits() { return credits; }
    public static String unit() { return credits ? "Credits" : "Gold"; }
    public static String shortUnit() { return credits ? "Cr" : "Gold"; }
    /** Format our own public UI templates written in Credits; do not apply to arbitrary item names or private System text. */
    public static String text(String publicTemplate) {
        if (publicTemplate == null) return "";
        return credits ? publicTemplate : CREDITS.matcher(publicTemplate).replaceAll("Gold");
    }
}
