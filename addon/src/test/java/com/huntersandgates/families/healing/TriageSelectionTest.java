package com.huntersandgates.families.healing;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.huntersandgates.families.healing.TriageSelection.Patient;

final class TriageSelectionTest {
    private static Patient patient(int id, double health, double maximum, boolean eligible) {
        return new Patient(new UUID(0, id), health, maximum, eligible);
    }
    @Test void fourPointPulseChoosesTheThreeOfTwentyPatient() {
        var urgent = patient(1, 3, 20, true);
        var choice = TriageSelection.next(List.of(patient(2, 12, 20, true), urgent), 4, 8).orElseThrow();
        assertEquals(urgent.id(), choice.patientId()); assertEquals(4, choice.requestedHealth());
    }
    @Test void urgencyComparesNativeHealthFractionsAcrossDifferentHealthPools() {
        var lowerFraction = patient(2, 15, 100, true);
        assertEquals(lowerFraction.id(), TriageSelection.next(List.of(patient(1, 4, 20, true), lowerFraction), 4, 8).orElseThrow().patientId());
    }
    @Test void requestCannotOverhealOrExceedTheApprovedRemainingAllocation() {
        var patient = patient(1, 18.75, 20, true);
        assertEquals(1.25, TriageSelection.next(List.of(patient), 4, 8).orElseThrow().requestedHealth());
        assertEquals(.5, TriageSelection.next(List.of(patient), 4, .5).orElseThrow().requestedHealth());
    }
    @Test void equalUrgencyUsesDeficitThenStableIdentityRegardlessOfInputOrder() {
        var lowPool = patient(1, 2, 20, true); var largerDeficit = patient(2, 10, 100, true);
        assertEquals(largerDeficit.id(), TriageSelection.next(List.of(lowPool, largerDeficit), 4, 8).orElseThrow().patientId());
        var tied = patient(3, 10, 100, true);
        assertEquals(largerDeficit.id(), TriageSelection.next(List.of(tied, largerDeficit), 4, 8).orElseThrow().patientId());
        assertEquals(largerDeficit.id(), TriageSelection.next(List.of(largerDeficit, tied), 4, 8).orElseThrow().patientId());
    }
    @Test void ineligibleDeadAndFullHealthPatientsDoNotDisplaceAnEligiblePatient() {
        var eligible = patient(4, 12, 20, true);
        var patients = List.of(patient(1, 1, 20, false), patient(2, 0, 20, true), patient(3, 20, 20, true), eligible);
        assertEquals(eligible.id(), TriageSelection.next(patients, 4, 8).orElseThrow().patientId());
        assertTrue(TriageSelection.next(patients.subList(0, 3), 4, 8).isEmpty());
    }
    @Test void invalidNativeHealthValuesCannotProduceARecoveryRequest() {
        var patients = List.of(patient(1, Double.NaN, 20, true), patient(2, 1, Double.POSITIVE_INFINITY, true),
                patient(3, -1, 20, true), patient(4, 2, 0, true), patient(5, 21, 20, true));
        assertTrue(TriageSelection.next(patients, 4, 8).isEmpty());
    }
    @Test void ambiguousOrMalformedSnapshotsFailClosed() {
        var valid = patient(1, 3, 20, true);
        assertTrue(TriageSelection.next(List.of(valid, patient(1, 10, 20, true)), 4, 8).isEmpty());
        assertTrue(TriageSelection.next(List.of(new Patient(null, 3, 20, true)), 4, 8).isEmpty());
        assertTrue(TriageSelection.next(Collections.singletonList(null), 4, 8).isEmpty());
        assertTrue(TriageSelection.next(null, 4, 8).isEmpty());
    }
    @Test void invalidPulseAndAllocationInputsCannotRequestFreeOrUnboundedRecovery() {
        var patients = List.of(patient(1, 3, 20, true));
        for (double pulse : new double[]{0, -1, 8.5, Double.NaN, Double.POSITIVE_INFINITY})
            assertTrue(TriageSelection.next(patients, pulse, 8).isEmpty());
        for (double remaining : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY})
            assertTrue(TriageSelection.next(patients, 4, remaining).isEmpty());
    }
    @Test void boundedQueueIncludesItsLastPatientAndRejectsAnOversizedSnapshot() {
        var patients = new ArrayList<Patient>();
        for (int i = 1; i <= TriageSelection.MAX_PATIENTS; i++) patients.add(patient(i, 20 - i, 20, true));
        assertEquals(patients.getLast().id(), TriageSelection.next(patients, 4, 8).orElseThrow().patientId());
        patients.add(patient(9, 1, 20, true));
        assertTrue(TriageSelection.next(patients, 4, 8).isEmpty());
    }
    @Test void planningNeitherMutatesTheSnapshotNorSpendsAnyRecoveryAllocation() {
        var patients = new ArrayList<>(List.of(patient(1, 12, 20, true), patient(2, 3, 20, true)));
        var original = List.copyOf(patients);
        var first = TriageSelection.next(patients, 4, 8);
        assertEquals(first, TriageSelection.next(patients, 4, 8));
        assertEquals(original, patients);
        assertEquals(3, patients.getLast().health());
        // No accepted-delta or mastery-credit balance is accepted/stored by this planner.
        assertEquals(2, TriageSelection.next(patients, 4, 2).orElseThrow().requestedHealth());
    }
}
