package com.huntersandgates.society.commerce;

/** Bounded negotiation proposal anchored to the native offer; never acceptance or payment. */
public record AgentRecruitmentTerms(long signingBonus, long salaryOffer) {
    public static final long MAX_TERM = 1_000_000_000_000L;
    public AgentRecruitmentTerms {
        if (signingBonus < 1 || signingBonus > MAX_TERM || salaryOffer < 1 || salaryOffer > MAX_TERM)
            throw new IllegalArgumentException("Invalid native recruitment terms");
    }

    public long firstPayrollCommitment() { return signingBonus + salaryOffer; }

    /** A qualified agent may propose at most ten percent more signing gold and fifteen percent more salary. */
    public AgentRecruitmentTerms propose(int ambition, int greed, int salarySatisfaction, int reliability) {
        int salaryPremium = (bounded(ambition) + 100 - bounded(salarySatisfaction) + bounded(reliability)) / 20;
        int signingPremium = bounded(greed) / 10;
        return new AgentRecruitmentTerms(premium(signingBonus, signingPremium), premium(salaryOffer, salaryPremium));
    }

    private static long premium(long amount, int percent) {
        return Math.min(MAX_TERM, amount + amount * percent / 100);
    }
    private static int bounded(int value) { return Math.clamp(value, 0, 100); }
}
