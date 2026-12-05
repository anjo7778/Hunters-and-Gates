package com.huntersandgates.society;

import com.huntersandgates.society.network.SocietyView.EvolutionInspection;
import com.huntersandgates.society.network.SocietyView.DisciplineInspection;
import java.math.BigInteger;
import java.util.Locale;

/** Bounded display values; canonical progression remains exact in the native profile. */
public final class EvolutionPresentation {
    public static EvolutionInspection inspect(NativeEvolutionState state, long nativeCombatPower, boolean active) {
        return inspect(state, nativeCombatPower, active, false);
    }

    /** Reads only an already-adopted original talent owner; inspection never enrolls one. */
    public static EvolutionInspection inspect(NativeEvolutionState state, long nativeCombatPower,
                                              boolean active, boolean talentsEnabled) {
        var progress = state.progress();
        BigInteger combat = BigInteger.valueOf(Math.max(1, nativeCombatPower))
                .multiply(state.exactAwakeningPower()).divide(BigInteger.valueOf(state.projectedAwakeningPower()));
        return new EvolutionInspection(number(progress.level()),
                number(progress.xp()) + " / " + number(EvolutionProgress.nextLevelCost(progress.level())),
                number(progress.level().subtract(BigInteger.valueOf(state.initialNativeLevel()))),
                String.format(Locale.ROOT, "%.3f", state.efficiencyPermille() / 1000D),
                number(state.exactAwakeningPower()), number(combat), active, disciplines(state, active && talentsEnabled));
    }

    private static DisciplineInspection disciplines(NativeEvolutionState state, boolean active) {
        var talents = state.talents(); if (talents == null) return null;
        int base = state.efficiencyPermille();
        return new DisciplineInspection(talents.efficiency(base, NativeDisciplineTalents.Discipline.PHYSICAL),
                talents.efficiency(base, NativeDisciplineTalents.Discipline.WEAPON_TECHNIQUE),
                talents.efficiency(base, NativeDisciplineTalents.Discipline.ARCANE),
                talents.efficiency(base, NativeDisciplineTalents.Discipline.HEALING), active);
    }

    public static String number(BigInteger value) {
        if (value == null || value.signum() < 0) throw new IllegalArgumentException("Invalid progression display value");
        String decimal = value.toString();
        if (decimal.length() <= 60) return decimal;
        return decimal.charAt(0) + "." + decimal.substring(1, 6) + "e" + (decimal.length() - 1);
    }

    private EvolutionPresentation() {}
}
