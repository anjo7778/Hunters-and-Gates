package com.huntersandgates.families.sans;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Durable, owner-bound certificates and chamber checkpoints, not a native job or an encounter witness. */
public record JudgmentTrialProgress(UUID owner, int certified, UUID attempt, int chambers) {
    public enum Trial { JOB_CHANGE, TRANSCENDENCE, AUTHORITY }
    public JudgmentTrialProgress {
        if (!JudgmentTrialRules.identity(owner) || certified < 0 || certified > Trial.values().length
                || chambers < 0 || chambers >= JudgmentTrialRules.Chamber.values().length
                || attempt == null && chambers != 0
                || attempt != null && (!JudgmentTrialRules.identity(attempt) || owner.equals(attempt)
                    || certified == Trial.values().length)) throw new IllegalArgumentException("Invalid Judgment checkpoint");
    }
    public static JudgmentTrialProgress initial(UUID owner) { return new JudgmentTrialProgress(owner,0,null,0); }
    public boolean certified(Trial trial) { return trial != null && certified > trial.ordinal(); }
    public Optional<Trial> next() { return certified == Trial.values().length ? Optional.empty() : Optional.of(Trial.values()[certified]); }
    /** A server-side admission owner must independently verify native eligibility before invoking. */
    Optional<JudgmentTrialProgress> begin(Trial trial, UUID newAttempt) {
        if (attempt != null || !JudgmentTrialRules.identity(newAttempt) || owner.equals(newAttempt)
                || next().filter(t -> t == trial).isEmpty()) return Optional.empty();
        return Optional.of(new JudgmentTrialProgress(owner,certified,newAttempt,0));
    }
    Optional<JudgmentTrialRules.Attempt> resume() {
        return attempt == null ? Optional.empty() : Optional.of(JudgmentTrialRules.Attempt.resume(owner,attempt,chambers));
    }
    /** Persist exactly one completed chamber, immediately; partial evidence and multi-chamber jumps never save. */
    Optional<JudgmentTrialProgress> advance(JudgmentTrialRules.Attempt proof) {
        if (proof == null || attempt == null || !owner.equals(proof.owner()) || !attempt.equals(proof.id())
                || !proof.advancedFrom(chambers)) return Optional.empty();
        return Optional.of(proof.complete() ? new JudgmentTrialProgress(owner,certified+1,null,0)
                : new JudgmentTrialProgress(owner,certified,attempt,proof.checkpoint()));
    }
    Optional<JudgmentTrialProgress> abandon(UUID expected) {
        return attempt != null && attempt.equals(expected) ? Optional.of(new JudgmentTrialProgress(owner,certified,null,0)) : Optional.empty();
    }
    /** Rejoin may resume lower trials; an interrupted Authority attempt must end. */
    JudgmentTrialProgress afterInterruption() {
        return attempt != null && next().orElse(null) == Trial.AUTHORITY
                ? new JudgmentTrialProgress(owner,certified,null,0) : this;
    }
    public String encode() { return "1:"+owner+":"+certified+":"+(attempt==null?"-":attempt)+":"+chambers; }
    /** Unknown versions, malformed/cross-owner data and noncanonical identities fail closed without rewriting. */
    public static Optional<JudgmentTrialProgress> decode(UUID owner, String value) {
        if (!JudgmentTrialRules.identity(owner) || value == null || value.length()>96) return Optional.empty();
        try {
            var fields=value.split(":",-1);
            if(fields.length!=5 || !fields[0].equals("1") || !fields[1].equals(owner.toString())
                    || !fields[2].matches("[0-3]") || !fields[4].matches("[0-5]")) return Optional.empty();
            UUID attempt=fields[3].equals("-") ? null : UUID.fromString(fields[3]);
            if(attempt!=null&&!fields[3].equals(attempt.toString()))return Optional.empty();
            var progress=new JudgmentTrialProgress(owner,Integer.parseInt(fields[2]),attempt,Integer.parseInt(fields[4]));
            return Objects.equals(progress.encode(),value)?Optional.of(progress):Optional.empty();
        }catch(IllegalArgumentException invalid){return Optional.empty();}
    }
}
