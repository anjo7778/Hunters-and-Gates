package com.huntersandgates.families.healing;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Family-local planning only. No HP, allocation, wound evidence or native resources are changed.
 * A future reviewed recovery adapter must supply current eligibility/HP and its remaining
 * per-activation allocation, then revalidate and admit the requested recovery itself.
 */
public final class TriageSelection {
    public static final int MAX_PATIENTS = 8;
    public static final double MAX_PULSE = 8;

    /** Eligibility comes from the shared recovery policy, never from remaining mastery credit. */
    public record Patient(UUID id, double health, double maximumHealth, boolean eligible) {}
    public record Choice(UUID patientId, double requestedHealth) {}

    private TriageSelection() {}

    /** One patient per pulse: lowest health fraction, then greatest deficit, then stable identity.
     * This is a request, not an accepted-healing receipt. The shared owner retains admission,
     * accepted-delta accounting, source attribution and useful-outcome credit.
     */
    public static Optional<Choice> next(List<Patient> patients, double pulseLimit, double remainingAllocation) {
        if (patients == null || patients.size() > MAX_PATIENTS || !Double.isFinite(pulseLimit)
                || pulseLimit <= 0 || pulseLimit > MAX_PULSE || !Double.isFinite(remainingAllocation)
                || remainingAllocation <= 0) return Optional.empty();
        var identities = new HashSet<UUID>();
        Patient selected = null;
        for (var patient : patients) {
            // Ambiguous snapshots must not choose whichever copy happens to occur first.
            if (patient == null || patient.id() == null || !identities.add(patient.id())) return Optional.empty();
            if (!patient.eligible() || !Double.isFinite(patient.health()) || !Double.isFinite(patient.maximumHealth())
                    || patient.health() <= 0 || patient.maximumHealth() <= 0 || patient.health() >= patient.maximumHealth()) continue;
            if (selected == null || compare(patient, selected) < 0) selected = patient;
        }
        if (selected == null) return Optional.empty();
        return Optional.of(new Choice(selected.id(), Math.min(Math.min(pulseLimit, remainingAllocation), deficit(selected))));
    }

    private static int compare(Patient left, Patient right) {
        int urgency = Double.compare(left.health() / left.maximumHealth(), right.health() / right.maximumHealth());
        if (urgency != 0) return urgency;
        int deficit = Double.compare(deficit(right), deficit(left));
        return deficit != 0 ? deficit : left.id().compareTo(right.id());
    }
    private static double deficit(Patient patient) { return patient.maximumHealth() - patient.health(); }
}
