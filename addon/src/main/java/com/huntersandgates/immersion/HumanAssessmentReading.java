package com.huntersandgates.immersion;

import java.util.Locale;
import java.util.Set;

/**
 * Read-only review of a subject's existing native human evaluation.
 * Never maps a Gate threat ordinal into the human rank scale.
 */
public final class HumanAssessmentReading {
    private static final Set<String> STANDARD = Set.of("E","D","C","B","A","S");
    private static final Set<String> EXTENDED = Set.of("SS","SSS","EX","X","GOD");
    private HumanAssessmentReading() {}

    public static String standard(String assessedRank) {
        String rank = assessedRank == null ? "" : assessedRank.strip().toUpperCase(Locale.ROOT);
        if (rank.endsWith("-RANK") || rank.endsWith(" RANK"))
            rank = rank.substring(0,rank.length()-5);
        if (STANDARD.contains(rank)) return "Existing native assessment: " + rank + "-rank.";
        if (EXTENDED.contains(rank)) return "Existing native assessment exceeds standard human calibration (above S-rank).";
        return "No readable native rank assessment. Complete the native Hunter evaluation first.";
    }
}
