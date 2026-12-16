package com.huntersandgates.society.commerce;

import java.util.Objects;
import java.util.UUID;
import java.util.function.LongPredicate;
import net.minecraft.nbt.CompoundTag;

/**
 * Owner instructions for routine raid spending only. Absence means manual raid decisions.
 * Never a native operator grant, a Gate right, a debit or proof of a committed deployment.
 */
public record GuildRaidMandate(UUID id, UUID guild, UUID owner, UUID deputy, Mode mode,
                               long issued, long expires, long perRaidLimit, long extraReserve) {
    public enum Mode { MANUAL, HYBRID, AUTONOMOUS }

    public GuildRaidMandate {
        Objects.requireNonNull(id);
        Objects.requireNonNull(guild);
        Objects.requireNonNull(owner);
        Objects.requireNonNull(deputy);
        Objects.requireNonNull(mode);
        if (owner.equals(deputy) || mode == Mode.MANUAL || issued < 0 || expires <= issued
                || perRaidLimit < 0 || extraReserve < 0)
            throw new IllegalArgumentException("Invalid guild raid mandate");
    }

    /** Additional cash to leave free after payroll and outstanding offers, never an expense. */
    boolean permits(UUID revision, UUID currentGuild, UUID currentOwner, UUID operator, long cycle, long cost) {
        return review(revision, currentGuild, currentOwner, operator, cycle, cost) == Decision.WITHIN_LIMITS;
    }

    /** Spending advice only. Owner review never permits a deputy to proceed. */
    public enum Decision { REFUSED, OWNER_REVIEW, WITHIN_LIMITS }

    Decision review(UUID revision, UUID currentGuild, UUID currentOwner, UUID operator, long cycle, long cost) {
        if (!id.equals(revision) || !guild.equals(currentGuild) || !owner.equals(currentOwner)
                || !deputy.equals(operator) || cycle < issued || cycle >= expires
                || cost < 0 || cost > Long.MAX_VALUE - extraReserve) return Decision.REFUSED;
        return cost > perRaidLimit ? Decision.OWNER_REVIEW : Decision.WITHIN_LIMITS;
    }

    /** A private explanation for the owner. No notice can authorize an operation. */
    public enum Notice {
        MANUAL_REVIEW("Manual mode requires you to decide this raid."),
        STALE("Refresh the raid instructions and quote before deciding."),
        UNAVAILABLE("The appointed deputy is unavailable. Check the assignment."),
        BUDGET_BLOCKED("The treasury cannot confirm funding after current obligations."),
        RESERVE("The quote would use your protected reserve. Review the cost or reserve."),
        ABOVE_LIMIT("The quote exceeds your per-raid limit. Your decision is required.", Decision.OWNER_REVIEW),
        ROUTINE("The quote fits your raid limit and leaves the required reserve.", Decision.WITHIN_LIMITS);

        private final String text;
        final Decision decision;

        Notice(String text) { this(text, Decision.REFUSED); }
        Notice(String text, Decision decision) {
            this.text = text;
            this.decision = decision;
        }
    }

    public record Alert(Notice reason, boolean operatorBlocked) {
        public String message() {
            return operatorBlocked && reason.decision != Decision.REFUSED
                    ? reason.text + " The deputy lacks permission to dispatch." : reason.text;
        }
    }

    /** Read the current organization on every call. Both predicates are read-only server checks. */
    static Notice notice(OrganizationsState.Organization org, UUID revision, UUID guild, UUID owner,
                         UUID deputy, long cycle, long cost, LongPredicate eligibleSinceIssue, LongPredicate funded) {
        if (org == null || !org.guildId.equals(guild) || owner == null || !owner.equals(org.observedOwner)
                || !Objects.equals(revision, org.raidPolicyRevision()) || cycle < 0 || cost < 0) return Notice.STALE;
        var mandate = org.raidMandate();
        if (mandate == null) return Notice.MANUAL_REVIEW;
        var decision = mandate.review(revision, guild, owner, deputy, cycle, cost);
        if (decision == Decision.REFUSED) return Notice.STALE;
        if (!eligibleSinceIssue.test(mandate.issued)) return Notice.UNAVAILABLE;
        // Review checked addition for overflow. Only a failed full quote needs the reserve breakdown.
        if (!funded.test(cost + mandate.extraReserve))
            return mandate.extraReserve > 0 && funded.test(cost) ? Notice.RESERVE : Notice.BUDGET_BLOCKED;
        return decision == Decision.WITHIN_LIMITS ? Notice.ROUTINE : Notice.ABOVE_LIMIT;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putUUID("id", id);
        tag.putUUID("guild", guild);
        tag.putUUID("owner", owner);
        tag.putUUID("deputy", deputy);
        tag.putString("mode", mode.name());
        tag.putLong("issued", issued);
        tag.putLong("expires", expires);
        tag.putLong("per_raid", perRaidLimit);
        tag.putLong("extra_reserve", extraReserve);
        return tag;
    }

    static GuildRaidMandate load(CompoundTag tag, UUID guild, UUID owner) {
        if (!tag.hasUUID("id") || !tag.hasUUID("guild") || !tag.hasUUID("owner") || !tag.hasUUID("deputy"))
            throw new IllegalArgumentException("Missing raid mandate identity");
        var value = new GuildRaidMandate(tag.getUUID("id"), tag.getUUID("guild"), tag.getUUID("owner"),
                tag.getUUID("deputy"), Mode.valueOf(tag.getString("mode")), tag.getLong("issued"),
                tag.getLong("expires"), tag.getLong("per_raid"), tag.getLong("extra_reserve"));
        if (!value.guild.equals(guild) || !value.owner.equals(owner) || !value.save().equals(tag))
            throw new IllegalArgumentException("Inconsistent raid mandate");
        return value;
    }
}
