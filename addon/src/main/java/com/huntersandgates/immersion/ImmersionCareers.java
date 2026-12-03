package com.huntersandgates.immersion;

import com.huntersandgates.society.life.LifeState.Career;
import com.huntersandgates.society.life.LifeState.Specialty;

/**
 * Initial adult career choice only; caller owns native eligibility and persistence.
 * These choices do not grant a license, weapon, uniform, dispatch or mission.
 * Already enrolled people and native staff must never pass through this policy.
 */
public final class ImmersionCareers {
    private ImmersionCareers() {}

    public static Career initialChoice(Career fallback, int seed, int morality, int discipline,
                                       int reliability, int bravery, Specialty specialty) {
        // Keep much of the existing non-raiding career distribution. Only the
        // caller's original eligible new-awakening subset reaches this selector.
        int slot = Math.floorMod(seed / 5, 12);
        if (morality >= 70 && reliability >= 65 && discipline >= 60 && bravery >= 55) {
            if (slot == 0) return Career.POLICE_OFFICER;
            if (slot == 1) return Career.SOLDIER;
        }
        if (specialty == Specialty.MEDIC && morality >= 60 && slot == 2)
            return Career.MEDICAL_WORKER;
        return switch (slot) {
            case 3 -> reliability >= 55 ? Career.GATE_MINER : fallback;
            case 4 -> reliability >= 55 ? Career.MATERIAL_COLLECTOR : fallback;
            case 5 -> reliability >= 55 ? Career.PORTER : fallback;
            case 6 -> Career.REPORTER;
            default -> fallback;
        };
    }

    public static String publicLabel(Career career) {
        if (career == null) return "";
        return switch (career) {
            case POLICE_OFFICER -> "Police Officer";
            case SOLDIER -> "Soldier";
            case GATE_MINER -> "Gate Miner";
            case MATERIAL_COLLECTOR -> "Material Collector";
            case PORTER -> "Porter";
            case MEDICAL_WORKER -> "Medical Worker";
            case REPORTER -> "Reporter";
            default -> "";
        };
    }
}
