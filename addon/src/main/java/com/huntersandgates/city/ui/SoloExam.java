package com.huntersandgates.city.ui;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.SoloSClearance;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Connection-scoped opt-in. Only the official server assessment owner can supply the outcome. */
final class SoloExam {
    record Request(UUID hunter, UUID evaluator, UUID body, UUID installation, String office, UUID token, long started) {
        Request {
            Objects.requireNonNull(hunter);
            Objects.requireNonNull(evaluator);
            Objects.requireNonNull(body);
            Objects.requireNonNull(installation);
            Objects.requireNonNull(token);
            if (office==null || office.isBlank() || started<0 || hunter.equals(evaluator))
                throw new IllegalArgumentException("Invalid Association request");
        }
        @Override public String toString() { return "Private Association request"; }
    }
    enum Result { DEMONSTRATED, INSUFFICIENT, WITHDRAWN }
    record Observation(Request request, UUID assessment, long finished, Result result) {
        @Override public String toString() { return "Private Association observation"; }
    }
    interface Authority {
        /** Begin a new assessment. No existing rank, estimated power or previous reading qualifies. */
        boolean start(Request request);
        /** Return the current committed server observation for exactly this request, null while pending. */
        Observation read(Request request);
    }
    enum Stage { OFFERED, STARTING, EXAMINING, COMPLETE, CLOSED }

    private final Request request;
    private final Authority authority;
    private final CivicState.Registration hunter;
    private final CivicState.Registration evaluator;
    private Observation receipt;
    private long consentTick;
    private Stage stage=Stage.OFFERED;

    SoloExam(Request request, Authority authority, CivicState.Registration hunter, CivicState.Registration evaluator) {
        this.request=Objects.requireNonNull(request);
        this.authority=Objects.requireNonNull(authority);
        this.hunter=Objects.requireNonNull(hunter);
        this.evaluator=Objects.requireNonNull(evaluator);
        if (!hunter.id().equals(request.hunter()) || !hunter.player() || evaluator.player()
                || !evaluator.id().equals(request.evaluator()) || evaluator.concealed()
                || hunter.status()!=CivicState.LicenseStatus.ACTIVE || evaluator.status()!=CivicState.LicenseStatus.ACTIVE)
            throw new IllegalArgumentException("Invalid assessment identities");
    }

    Stage stage() { return stage; }
    void close() { stage=Stage.CLOSED; receipt=null; }
    boolean begin(UUID token, boolean consent, long now, BooleanSupplier current) {
        if (stage!=Stage.OFFERED) return false;
        stage=Stage.STARTING;
        try {
            if (!consent || !CityInstitutionService.Review.fresh(request.started(),now)
                    || !request.token().equals(token) || !current.getAsBoolean() || stage!=Stage.STARTING
                    || authority.read(request)!=null || stage!=Stage.STARTING || !current.getAsBoolean()
                    || stage!=Stage.STARTING || !authority.start(request) || stage!=Stage.STARTING || !current.getAsBoolean()
                    || stage!=Stage.STARTING) return false;
            consentTick=now;
            stage=Stage.EXAMINING;
            return true;
        } finally {
            if (stage==Stage.STARTING) close();
        }
    }

    void observe(long now, BooleanSupplier current) {
        if (stage!=Stage.EXAMINING) return;
        try {
            if (now<consentTick || !CityInstitutionService.Review.fresh(request.started(),now) || !current.getAsBoolean()) {
                close();
                return;
            }
            var answer=authority.read(request);
            if (stage!=Stage.EXAMINING || !current.getAsBoolean()) { close(); return; }
            if (answer==null) return;
            if (!request.equals(answer.request()) || answer.assessment()==null
                    || answer.assessment().equals(request.token()) || answer.finished()<consentTick
                    || answer.finished()>now || answer.result()==null || answer.result()==Result.WITHDRAWN
                    || stage!=Stage.EXAMINING) {
                close();
                return;
            }
            receipt=answer;
            stage=Stage.COMPLETE;
        } catch (RuntimeException failure) {
            close();
            throw failure;
        }
    }

    SoloSClearance.Reevaluation evidence(CivicState civic, long now) {
        if (stage!=Stage.COMPLETE) return null;
        try {
            if (civic==null || civic.registration(request.hunter())!=hunter
                    || civic.registration(request.evaluator())!=evaluator || now<receipt.finished()
                    || !receipt.equals(authority.read(request)) || stage!=Stage.COMPLETE
                    || civic.registration(request.hunter())!=hunter || civic.registration(request.evaluator())!=evaluator) {
                close();
                return null;
            }
            return new SoloSClearance.Reevaluation(request.hunter(),true,true,receipt.result()==Result.DEMONSTRATED);
        } catch (RuntimeException failure) {
            close();
            throw failure;
        }
    }
}
