package com.huntersandgates.families.sans;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Independent durable trial certificates. Native job ownership is never stored here. */
public record JudgmentTrialProgress(UUID owner, int certificateMask, Trial activeTrial, UUID attempt, int chambers) {
    public enum Trial { JOB_CHANGE, TRANSCENDENCE, AUTHORITY, ASCENSION;
        public int bit() { return 1 << ordinal(); }
        public boolean continuous() { return this == AUTHORITY || this == ASCENSION; }
    }
    public JudgmentTrialProgress {
        if (!JudgmentTrialRules.identity(owner) || certificateMask < 0 || certificateMask > 15
                || (attempt == null) != (activeTrial == null) || chambers < 0
                || attempt == null && chambers != 0
                || attempt != null && (!JudgmentTrialRules.identity(attempt) || owner.equals(attempt)
                    || (certificateMask & activeTrial.bit()) != 0
                    || chambers >= JudgmentTrialRules.chamberCount(activeTrial)))
            throw new IllegalArgumentException("Invalid Judgment checkpoint");
    }
    /** Source compatibility for a v1 ordered-prefix fixture; new code uses the explicit mask constructor. */
    public JudgmentTrialProgress(UUID owner, int oldCertified, UUID attempt, int chambers) {
        this(owner, legacyMask(oldCertified), legacyTrial(oldCertified,attempt), attempt, chambers);
    }
    private static Trial legacyTrial(int count,UUID attempt) {
        if (attempt!=null&&count>=3) throw new IllegalArgumentException("Completed legacy progression cannot retain an attempt");
        return attempt==null?null:Trial.values()[count];
    }
    private static int legacyMask(int count) {
        if (count < 0 || count > 3) throw new IllegalArgumentException("Invalid legacy certificate count");
        return (1 << count) - 1;
    }
    public static JudgmentTrialProgress initial(UUID owner) { return new JudgmentTrialProgress(owner,0,null,null,0); }
    public int certified() { return Integer.bitCount(certificateMask); }
    public boolean certified(Trial trial) { return trial != null && (certificateMask & trial.bit()) != 0; }
    /** Display hint only. Admission always names an explicit independently authorized trial. */
    public Optional<Trial> next() {
        if (activeTrial != null) return Optional.of(activeTrial);
        for (var trial : Trial.values()) if (!certified(trial)) return Optional.of(trial);
        return Optional.empty();
    }
    Optional<JudgmentTrialProgress> begin(Trial trial, UUID newAttempt) {
        if (trial == null || attempt != null || certified(trial) || !JudgmentTrialRules.identity(newAttempt)
                // Actual finished native Soul Warden is checked by the store's admission owner.
                // Existing jobs need not manufacture a missing historical addon Job certificate.
                || owner.equals(newAttempt) || trial == Trial.AUTHORITY && !certified(Trial.TRANSCENDENCE)
                || trial == Trial.ASCENSION && !certified(Trial.AUTHORITY)) return Optional.empty();
        return Optional.of(new JudgmentTrialProgress(owner,certificateMask,trial,newAttempt,0));
    }
    Optional<JudgmentTrialRules.Attempt> resume() {
        return attempt == null ? Optional.empty()
                : Optional.of(JudgmentTrialRules.Attempt.resume(owner,attempt,activeTrial,chambers));
    }
    Optional<JudgmentTrialProgress> advance(JudgmentTrialRules.Attempt proof) {
        if (proof == null || attempt == null || !owner.equals(proof.owner()) || !attempt.equals(proof.id())
                || activeTrial != proof.trial() || !proof.advancedFrom(chambers)) return Optional.empty();
        return Optional.of(proof.complete()
                ? new JudgmentTrialProgress(owner,certificateMask | activeTrial.bit(),null,null,0)
                : new JudgmentTrialProgress(owner,certificateMask,activeTrial,attempt,proof.checkpoint()));
    }
    Optional<JudgmentTrialProgress> abandon(UUID expected) {
        return attempt != null && attempt.equals(expected)
                ? Optional.of(new JudgmentTrialProgress(owner,certificateMask,null,null,0)) : Optional.empty();
    }
    JudgmentTrialProgress afterInterruption() {
        return activeTrial != null && activeTrial.continuous()
                ? new JudgmentTrialProgress(owner,certificateMask,null,null,0) : this;
    }
    public String encode() {
        return "2:" + owner + ":" + certificateMask + ":" + (activeTrial == null ? "-" : activeTrial.name())
                + ":" + (attempt == null ? "-" : attempt) + ":" + chambers;
    }
    public static Optional<JudgmentTrialProgress> decode(UUID owner, String value) {
        if (!JudgmentTrialRules.identity(owner) || value == null || value.length() > 128) return Optional.empty();
        try {
            var f = value.split(":",-1);
            if (f.length == 5 && f[0].equals("1")) {
                if (!f[1].equals(owner.toString()) || !f[2].matches("[0-3]") || !f[4].matches("[0-5]")) return Optional.empty();
                UUID attempt = parseAttempt(f[3]);
                int count = Integer.parseInt(f[2]), rooms = Integer.parseInt(f[4]);
                if (count == 3 && attempt != null || attempt == null && rooms != 0) return Optional.empty();
                // v1 exposed only the first Job trial. Never reinterpret an old higher-trial partial room as a new challenge.
                if (count > 0 && attempt != null) { attempt = null; rooms = 0; }
                return Optional.of(new JudgmentTrialProgress(owner,count,attempt,rooms));
            }
            if (f.length != 6 || !f[0].equals("2") || !f[1].equals(owner.toString())
                    || !f[2].matches("(?:[0-9]|1[0-5])") || !f[5].matches("[0-9]")) return Optional.empty();
            Trial active = f[3].equals("-") ? null : Trial.valueOf(f[3]);
            var decoded = new JudgmentTrialProgress(owner,Integer.parseInt(f[2]),active,parseAttempt(f[4]),Integer.parseInt(f[5]));
            return Objects.equals(decoded.encode(),value) ? Optional.of(decoded) : Optional.empty();
        } catch (IllegalArgumentException invalid) { return Optional.empty(); }
    }
    private static UUID parseAttempt(String value) {
        if (value.equals("-")) return null;
        UUID id = UUID.fromString(value);
        if (!value.equals(id.toString()) || !JudgmentTrialRules.identity(id)) throw new IllegalArgumentException("Noncanonical attempt");
        return id;
    }
}
