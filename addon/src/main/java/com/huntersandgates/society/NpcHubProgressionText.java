package com.huntersandgates.society;

/** Small public labels carried beside the native Hub's unchanged numerical fields. */
public final class NpcHubProgressionText {
    public static final String LABEL_KEY = "huntersgates_progression_label";
    public static final String SHORT_KEY = "huntersgates_progression_short";
    private static final String MONARCH_PREFIX = "Monarch Lv. ";

    private NpcHubProgressionText() {}

    public static String shortLabel(String label) {
        if (!validLabel(label)) return "";
        if (label.startsWith(MONARCH_PREFIX)) {
            String level = label.substring(MONARCH_PREFIX.length());
            try {
                long value = Long.parseLong(level);
                return value > 0 && level.equals(Long.toString(value)) ? "M" + level : "";
            } catch (NumberFormatException invalid) { return ""; }
        }
        String first = label.split(" ", 2)[0];
        return switch (first) {
            case "Novice" -> "Nov.";
            case "Trained" -> "Trn.";
            case "Experienced" -> "Exp.";
            case "Veteran" -> "Vet.";
            case "Hunter" -> "Hunter";
            case "Apprentice" -> "Appr.";
            case "Practiced" -> "Prac.";
            case "Skilled" -> "Skill";
            case "Expert" -> "Expert";
            case "Master" -> "Master";
            case "Professional" -> "Pro.";
            default -> "";
        };
    }

    public static String dossierSummary(String original, int nativeLevel, String label) {
        if (original == null || shortLabel(label).isEmpty()) return original;
        String prefix = "Lv." + nativeLevel + " • Power ";
        return original.startsWith(prefix)
                ? label + " • Power " + original.substring(prefix.length()) : original;
    }

    private static boolean validLabel(String label) {
        return label != null && !label.isBlank() && label.length() <= 96
                && label.chars().noneMatch(c -> Character.isISOControl(c) || c == '§');
    }
}
