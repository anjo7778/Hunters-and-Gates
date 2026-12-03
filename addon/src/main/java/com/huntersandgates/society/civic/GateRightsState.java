package com.huntersandgates.society.civic;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Supplemental entry permissions; native gates, guild ownership, raids and money remain authoritative. */
public final class GateRightsState {
    public static final int MAX_RULES = 2_048;
    public static final int MAX_GRANTS = 8_192;
    public static final int MAX_LIFESPAN_CYCLES = 30;
    public static final int MAX_DIMENSION_LENGTH = 160;
    static final int RULE_RECORD_BYTES = 512;
    static final int GRANT_RECORD_BYTES = 1_024;
    private static final Pattern DIMENSION = Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");

    public enum Restriction { ASSOCIATION, GOVERNMENT }
    public enum Mode { SOLO, PARTY, BOTH }
    public enum Authority { GUILD, ASSOCIATION, GOVERNMENT }

    public record GateKey(UUID gateId, String dimension) {
        public GateKey {
            Objects.requireNonNull(gateId);
            if (dimension == null || dimension.length() > MAX_DIMENSION_LENGTH
                    || !DIMENSION.matcher(dimension).matches()) invalid("Invalid gate dimension identity");
        }
    }

    /** A current native ownership fingerprint, never an alternative owner record. */
    public record Ownership(UUID guildId, UUID masterId, long claimedAtTick) {
        public Ownership {
            Objects.requireNonNull(guildId); Objects.requireNonNull(masterId);
            if (claimedAtTick < 0) invalid("Invalid native gate claim time");
        }
    }

    public record Rule(GateKey key, int country, Restriction restriction, UUID mandate, long issuedCycle) {
        public Rule {
            Objects.requireNonNull(key); Objects.requireNonNull(restriction); Objects.requireNonNull(mandate);
            CivicState.validCountry(country);
            if (issuedCycle < 0) invalid("Invalid gate restriction time");
        }
    }

    public record Grant(GateKey key, UUID recipient, Mode mode, Authority authority, UUID issuerUUID,
                        Ownership ownership, int country, UUID mandate, long issuedCycle, long expiresCycle) {
        public Grant {
            Objects.requireNonNull(key); Objects.requireNonNull(recipient); Objects.requireNonNull(mode);
            Objects.requireNonNull(authority); Objects.requireNonNull(issuerUUID);
            if (issuedCycle < 0 || expiresCycle <= issuedCycle || expiresCycle - issuedCycle > MAX_LIFESPAN_CYCLES)
                invalid("Gate permissions must last from one to thirty world cycles");
            if (authority == Authority.GUILD) {
                if (ownership == null || mandate != null || country != -1
                        || !issuerUUID.equals(ownership.masterId())) invalid("Invalid guild gate permission authority");
            } else {
                CivicState.validCountry(country);
                if (ownership != null || mandate == null) invalid("Invalid civic gate permission authority");
            }
        }
    }

    record Saved(List<Rule> rules, List<Grant> grants) {}
    private record GrantKey(GateKey gate, UUID recipient, Authority authority) {}
    private final Map<GateKey, Rule> rules = new LinkedHashMap<>();
    private final Map<GrantKey, Grant> grants = new LinkedHashMap<>();
    private long changes;

    public long changes() { return changes; }
    public Rule rule(GateKey key) { return rules.get(Objects.requireNonNull(key)); }
    public List<Rule> rules() { return List.copyOf(rules.values()); }
    public List<Grant> grants() { return List.copyOf(grants.values()); }

    /** Identical settings preserve their mandate; changed authority invalidates prior civic permissions. */
    public Rule configure(GateKey key, int country, Restriction restriction, long cycle) {
        Objects.requireNonNull(key); Objects.requireNonNull(restriction); CivicState.validCountry(country);
        if (cycle < 0) invalid("Invalid gate restriction time");
        Rule previous = rules.get(key);
        if (previous != null && cycle < previous.issuedCycle()) invalid("Gate restriction predates its current mandate");
        if (previous != null && previous.country() == country && previous.restriction() == restriction) return previous;
        if (previous == null && rules.size() >= MAX_RULES) throw new IllegalStateException("Gate restriction capacity is full");
        UUID mandate;
        Set<UUID> retained = new HashSet<>();
        for (Rule value : rules.values()) retained.add(value.mandate());
        do { mandate = UUID.randomUUID(); } while (retained.contains(mandate));
        Rule next = new Rule(key, country, restriction, mandate, cycle);
        rules.put(key, next);
        removeAuthorityGrants(key);
        changes++;
        return next;
    }

    /** Removes only the civic restriction. Native guild ownership and its grants are not changed. */
    public boolean makePublic(GateKey key) {
        Objects.requireNonNull(key);
        if (rules.remove(key) == null) return false;
        removeAuthorityGrants(key);
        changes++;
        return true;
    }

    /** The caller verifies the actual issuer and native owner. Grants are reusable until expiry/revocation. */
    public boolean grant(Grant value, long now) {
        Objects.requireNonNull(value);
        if (now < 0) invalid("Invalid gate permission time");
        if (value.issuedCycle() > now || value.expiresCycle() <= now) return false;
        if (value.authority() != Authority.GUILD && !matchesAuthority(value, rules.get(value.key())))
            invalid("Gate permission does not match the current civic mandate");
        GrantKey key = grantKey(value);
        Grant previous = grants.get(key);
        if (value.equals(previous) || previous != null && value.issuedCycle() < previous.issuedCycle()) return false;
        if (previous == null && grants.size() >= MAX_GRANTS) {
            // Expiry cannot create new permission: queries are read-only and all
            // replacement issuers must still be authorized by the native service.
            grants.values().removeIf(existing -> existing.expiresCycle() <= now);
            if (grants.size() >= MAX_GRANTS) return false;
        }
        grants.put(key, value);
        changes++;
        return true;
    }

    public boolean revoke(GateKey key, UUID recipient, Authority authority) {
        Objects.requireNonNull(key); Objects.requireNonNull(recipient); Objects.requireNonNull(authority);
        if (grants.remove(new GrantKey(key, recipient, authority)) == null) return false;
        changes++;
        return true;
    }

    /** Native ownership-transition hooks remove old grants even if an owner later regains the gate. */
    public boolean invalidateGuild(GateKey key) {
        Objects.requireNonNull(key);
        boolean removed = grants.values().removeIf(value -> value.key().equals(key) && value.authority() == Authority.GUILD);
        if (removed) changes++;
        return removed;
    }

    public boolean hasGuildGrant(GateKey key, UUID recipient, Mode requestedMode, Ownership ownership, long cycle) {
        Objects.requireNonNull(key); Objects.requireNonNull(recipient);
        Grant value = grants.get(new GrantKey(key, recipient, Authority.GUILD));
        return ownership != null && active(value, requestedMode, cycle) && ownership.equals(value.ownership());
    }

    public boolean hasAuthorityGrant(GateKey key, UUID recipient, Mode requestedMode, Rule rule, long cycle) {
        Objects.requireNonNull(key); Objects.requireNonNull(recipient);
        Rule actual = rules.get(key);
        if (rule == null || !rule.equals(actual) || !key.equals(rule.key()) || cycle < rule.issuedCycle()) return false;
        Authority authority = authority(rule.restriction());
        Grant value = grants.get(new GrantKey(key, recipient, authority));
        return active(value, requestedMode, cycle) && matchesAuthority(value, actual);
    }

    public static long maximumValidJsonBytes() {
        return (long) MAX_RULES * RULE_RECORD_BYTES + (long) MAX_GRANTS * GRANT_RECORD_BYTES + 128;
    }

    Saved saved() { return new Saved(rules(), grants()); }

    static GateRightsState restore(Saved saved) {
        Objects.requireNonNull(saved); Objects.requireNonNull(saved.rules()); Objects.requireNonNull(saved.grants());
        if (saved.rules().size() > MAX_RULES || saved.grants().size() > MAX_GRANTS) invalid("Gate rights exceed saved capacity");
        GateRightsState result = new GateRightsState();
        Set<UUID> mandates = new HashSet<>();
        for (Rule rule : saved.rules()) {
            Objects.requireNonNull(rule);
            if (result.rules.putIfAbsent(rule.key(), rule) != null || !mandates.add(rule.mandate()))
                invalid("Duplicate gate restriction or civic mandate");
        }
        for (Grant grant : saved.grants()) {
            Objects.requireNonNull(grant);
            if (grant.authority() != Authority.GUILD && !matchesAuthority(grant, result.rules.get(grant.key())))
                invalid("Saved gate permission has no matching civic mandate");
            if (result.grants.putIfAbsent(grantKey(grant), grant) != null) invalid("Duplicate gate permission");
        }
        return result;
    }

    private void removeAuthorityGrants(GateKey key) {
        grants.values().removeIf(value -> value.key().equals(key) && value.authority() != Authority.GUILD);
    }

    private static boolean active(Grant value, Mode requestedMode, long cycle) {
        return value != null && cycle >= value.issuedCycle() && cycle < value.expiresCycle()
                && (requestedMode == null || value.mode() == Mode.BOTH || value.mode() == requestedMode);
    }

    private static boolean matchesAuthority(Grant value, Rule rule) {
        return rule != null && value.key().equals(rule.key()) && value.authority() == authority(rule.restriction())
                && value.country() == rule.country() && value.mandate().equals(rule.mandate())
                && value.issuedCycle() >= rule.issuedCycle();
    }

    private static Authority authority(Restriction restriction) { return Authority.valueOf(restriction.name()); }
    private static GrantKey grantKey(Grant value) { return new GrantKey(value.key(), value.recipient(), value.authority()); }
    private static void invalid(String message) { throw new IllegalArgumentException(message); }
}
