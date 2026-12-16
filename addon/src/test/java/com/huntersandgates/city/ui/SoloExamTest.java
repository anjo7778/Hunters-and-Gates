package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.SoloExam.*;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.CivicState.LicenseStatus;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.SoloSClearance.Action;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SoloExamTest {
    final CivicState civic=new CivicState();
    final UUID hunter=UUID.randomUUID(),staff=UUID.randomUUID(),token=UUID.randomUUID();
    final GateKey gate=new GateKey(UUID.randomUUID(),"minecraft:overworld");
    final Request request=new Request(hunter,staff,UUID.randomUUID(),UUID.randomUUID(),"north",token,30);
    int starts;
    Observation observed;
    boolean desk=true;
    Runnable onStart=()->{},onRead=()->{};
    final Authority server=new Authority() {
        public boolean start(Request r) { ++starts; onStart.run(); return true; }
        public Observation read(Request r) { onRead.run(); return observed; }
    };
    final SoloExam exam;

    SoloExamTest() {
        civic.observe(hunter,true,"Hero",0,"E",LicenseStatus.ACTIVE,1);
        civic.observe(staff,false,"Officer",0,"B",LicenseStatus.ACTIVE,1);
        civic.conceal(hunter,true);
        exam=new SoloExam(request,server,civic.registration(hunter),civic.registration(staff));
    }

    void begin() { assertTrue(exam.begin(token,true,31,()->desk)); }
    void finish(Result r) {
        begin();
        observed=new Observation(request,UUID.randomUUID(),35,r);
        exam.observe(36,()->desk);
    }
    Action check() {
        var evidence=exam.evidence(civic,40);
        return civic.reviewSoloS(hunter,gate,6,evidence==null?List.of():List.of(evidence)).action();
    }
    @Test void completedPrivateAssessmentCanQualifyWithoutChangingRegistrationOrHistory() {
        var before=civic.registration(hunter);
        finish(Result.DEMONSTRATED);
        assertEquals(Action.ELIGIBLE_ONCE,check());
        assertEquals(Action.ELIGIBLE_ONCE,check());
        assertSame(before,civic.registration(hunter));
        assertTrue(before.concealed());
        assertFalse(exam.begin(token,true,31,()->true));
        assertEquals(1,starts);
        exam.close();
        assertEquals(Action.DENY,check());
    }
    @Test void pendingOrSuccessfulStartAloneCannotQualify() {
        begin();
        exam.observe(31,()->true);
        assertEquals(Action.DENY,check());
        exam.observe(1230,()->true);
        assertEquals(Stage.CLOSED,exam.stage());
    }
    @Test void insufficientOutcomeNotProof() {
        finish(Result.INSUFFICIENT);
        assertEquals(Action.DENY,check());
    }
    @Test void demonstrationBeforeConsentDoesNotCountEvenIfItArrivesLater() {
        assertTrue(exam.begin(token,true,34,()->true));
        observed=new Observation(request,UUID.randomUUID(),33,Result.DEMONSTRATED);
        exam.observe(35,()->true);
        assertEquals(Stage.CLOSED,exam.stage());
        assertEquals(Action.DENY,check());
    }
    @Test void lateConsentNeverStarts() {
        assertFalse(exam.begin(token,true,1230,()->true));
        assertEquals(0,starts);
    }
    @Test void suspendedHunterCannotReuseResult() {
        finish(Result.DEMONSTRATED);
        civic.observe(hunter,true,"Hero",0,"E",LicenseStatus.SUSPENDED,2);
        assertEquals(Action.DENY,check());
    }
    @Test void declinedCannotBeReplayed() {
        assertFalse(exam.begin(token,false,31,()->true));
        assertFalse(exam.begin(token,true,31,()->true));
        assertEquals(0,starts);
    }
    @Test void staleTokenDoesNotStart() {
        assertFalse(exam.begin(UUID.randomUUID(),true,31,()->true));
        assertEquals(0,starts);
    }
    @Test void preexistingResultCannotBeReused() {
        observed=new Observation(request,UUID.randomUUID(),30,Result.DEMONSTRATED);
        assertFalse(exam.begin(token,true,31,()->true));
        assertEquals(0,starts);
    }
    @Test void reentrantCancelInvalidatesStart() {
        onStart=() -> { assertFalse(exam.begin(token,true,31,()->true)); exam.close(); };
        assertFalse(exam.begin(token,true,31,()->true));
        assertEquals(1,starts);
        assertEquals(Stage.CLOSED,exam.stage());
    }
    @Test void lossOfStaffOrDeskDuringReadClosesOffer() {
        begin();
        onRead=()->desk=false;
        observed=new Observation(request,UUID.randomUUID(),35,Result.DEMONSTRATED);
        exam.observe(36,()->desk);
        assertEquals(Stage.CLOSED,exam.stage());
    }
    @Test void switchingVisibilityBackDoesNotRestoreConsent() {
        finish(Result.DEMONSTRATED);
        onRead=() -> { civic.conceal(hunter,false); civic.conceal(hunter,true); };
        assertEquals(Action.DENY,check());
        assertEquals(Stage.CLOSED,exam.stage());
    }
    @Test void concealedOfficerDuringApplicationRevokesResult() {
        finish(Result.DEMONSTRATED);
        civic.conceal(staff,true);
        assertEquals(Action.DENY,check());
    }
    @Test void wrongInstallationOrTokenCannotSupplyOutcome() {
        begin();
        observed=new Observation(new Request(hunter,staff,request.body(),UUID.randomUUID(),
                request.office(),token,30),UUID.randomUUID(),35,Result.DEMONSTRATED);
        exam.observe(36,()->true);
        assertEquals(Action.DENY,check());
    }
    @Test void futureResultCannotBeRetriedLater() {
        begin();
        observed=new Observation(request,UUID.randomUUID(),38,Result.DEMONSTRATED);
        exam.observe(36,()->true);
        exam.observe(39,()->true);
        assertEquals(Action.DENY,check());
    }
    @Test void withdrawalAfterPreviewRevokesApplication() {
        finish(Result.DEMONSTRATED);
        assertEquals(Action.ELIGIBLE_ONCE,check());
        observed=new Observation(request,observed.assessment(),35,Result.WITHDRAWN);
        assertEquals(Action.DENY,check());
        observed=new Observation(request,observed.assessment(),35,Result.DEMONSTRATED);
        assertEquals(Action.DENY,check());
    }
}
