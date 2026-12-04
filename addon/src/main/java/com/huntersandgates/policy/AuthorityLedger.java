package com.huntersandgates.policy;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Fragment provenance and earned grants belonging to the existing world-power
 * owner. Physical items stay in native inventories/escrow; this is their
 * non-replayable authority, not another inventory or character progression.
 */
public final class AuthorityLedger {
    public static final int MAX_FRAGMENTS = 65_536;
    public static final int MAX_GRANTS = 32_768;
    public enum Custody { GROUND, STORED, CONSUMED }
    public enum Stage { NONE, PARTIAL, COMPLETE }

    public record Source(UUID instance, String encounter, String marker, long tick) {
        public Source {
            Objects.requireNonNull(instance);
            if (!sourceId(encounter) || !sourceId(marker) || tick < 0)
                throw new IllegalArgumentException("Invalid native Authority fragment source");
        }
        private static boolean sourceId(String value) {
            return value != null && value.matches("[a-zA-Z0-9_.:/-]{1,160}");
        }
    }

    public record Key(PowerHolder holder, String family) {
        public Key {
            Objects.requireNonNull(holder);
            PowerPolicy.requireId(family);
            if (holder.kind() != PowerHolder.Kind.NATIVE_HUNTER)
                throw new IllegalArgumentException("This Authority route requires a native Hunter owner");
        }
    }

    public record Fragment(UUID identity, UUID token, UUID originalDrop, Key owner, Source source, Custody custody) {
        public Fragment {
            Objects.requireNonNull(identity); Objects.requireNonNull(token); Objects.requireNonNull(originalDrop);
            Objects.requireNonNull(owner); Objects.requireNonNull(source); Objects.requireNonNull(custody);
            if (identity.equals(token) || identity.equals(originalDrop) || token.equals(originalDrop))
                throw new IllegalArgumentException("Fragment identity, bearer token and drop must differ");
        }
        Fragment withCustody(Custody value) {
            return new Fragment(identity, token, originalDrop, owner, source, value);
        }
    }

    /** A consumed original fragment permits later trials; attunement itself grants no technique. */
    public record Attunement(UUID fragment, long attunedAt, long certifiedAt) {
        public Attunement {
            Objects.requireNonNull(fragment);
            if (attunedAt < 0 || certifiedAt < -1 || certifiedAt >= 0 && certifiedAt <= attunedAt)
                throw new IllegalArgumentException("Authority certification must follow its attunement");
        }
        public boolean certified() { return certifiedAt >= 0; }
        Attunement certify(long tick) { return new Attunement(fragment, attunedAt, tick); }
    }

    public record Grant(Key owner, Attunement partial, Attunement complete) {
        public Grant {
            Objects.requireNonNull(owner); Objects.requireNonNull(partial);
            if (complete != null && (!partial.certified() || complete.fragment().equals(partial.fragment())
                    || complete.attunedAt() <= partial.certifiedAt()))
                throw new IllegalArgumentException("Complete Authority requires a later distinct attunement");
        }
        public Stage stage() {
            return complete != null && complete.certified() ? Stage.COMPLETE
                    : partial.certified() ? Stage.PARTIAL : Stage.NONE;
        }
        public Attunement pending() {
            return !partial.certified() ? partial : complete != null && !complete.certified() ? complete : null;
        }
    }

    private final Map<UUID, Fragment> fragments = new LinkedHashMap<>();
    private final Map<Key, Grant> grants = new LinkedHashMap<>();
    private final Map<UUID, UUID> instances = new HashMap<>();
    private final Map<UUID, UUID> drops = new HashMap<>();

    public AuthorityLedger() {}

    /** Restore validates cross-record provenance before exposing any saved grant. */
    public AuthorityLedger(Collection<Fragment> savedFragments, Collection<Grant> savedGrants) {
        if (savedFragments == null || savedGrants == null || savedFragments.size() > MAX_FRAGMENTS
                || savedGrants.size() > MAX_GRANTS) throw new IllegalArgumentException("Authority archive exceeds its capacity");
        for (var fragment : savedFragments) {
            if (fragment == null || fragments.putIfAbsent(fragment.identity(), fragment) != null
                    || instances.putIfAbsent(fragment.source().instance(), fragment.identity()) != null
                    || drops.putIfAbsent(fragment.originalDrop(), fragment.identity()) != null)
                throw new IllegalArgumentException("Duplicate native Authority provenance");
        }
        var consumed = new HashSet<UUID>();
        for (var grant : savedGrants) {
            if (grant == null || grants.putIfAbsent(grant.owner(), grant) != null)
                throw new IllegalArgumentException("Duplicate Authority grant owner");
            verifyAttunement(grant.owner(), grant.partial(), consumed);
            if (grant.complete() != null) verifyAttunement(grant.owner(), grant.complete(), consumed);
        }
        if (fragments.values().stream().anyMatch(f -> f.custody() == Custody.CONSUMED && !consumed.contains(f.identity())))
            throw new IllegalArgumentException("Consumed fragment has no matching attunement");
    }

    private void verifyAttunement(Key owner, Attunement attunement, HashSet<UUID> consumed) {
        var fragment = fragments.get(attunement.fragment());
        if (fragment == null || fragment.custody() != Custody.CONSUMED || !fragment.owner().equals(owner)
                || attunement.attunedAt() < fragment.source().tick() || !consumed.add(fragment.identity()))
            throw new IllegalArgumentException("Authority attunement disagrees with its authentic fragment");
    }

    public boolean empty() { return fragments.isEmpty() && grants.isEmpty(); }
    public Map<UUID, Fragment> fragments() { return Map.copyOf(fragments); }
    public Map<Key, Grant> grants() { return Map.copyOf(grants); }
    public Optional<Fragment> fragment(UUID identity) { return Optional.ofNullable(fragments.get(identity)); }
    public Optional<Grant> grant(Key owner) { return Optional.ofNullable(grants.get(owner)); }
    public boolean sourceAvailable(UUID instance) { return instance != null && !instances.containsKey(instance) && fragments.size() < MAX_FRAGMENTS; }

    /** Called only after the original native death/drop observer authenticates the source. */
    public Optional<Fragment> discover(Key owner, Source source, UUID originalDrop) {
        Objects.requireNonNull(owner); Objects.requireNonNull(source); Objects.requireNonNull(originalDrop);
        if (!sourceAvailable(source.instance()) || drops.containsKey(originalDrop)) return Optional.empty();
        UUID identity;
        do { identity = UUID.randomUUID(); } while (fragments.containsKey(identity) || identity.equals(originalDrop));
        UUID token;
        do { token = UUID.randomUUID(); } while (token.equals(identity) || token.equals(originalDrop));
        var fragment = new Fragment(identity, token, originalDrop, owner, source, Custody.GROUND);
        fragments.put(identity, fragment); instances.put(source.instance(), identity); drops.put(originalDrop, identity);
        return Optional.of(fragment);
    }

    /** Exact expected receipts stop duplicate or stale physical-custody callbacks. */
    public Optional<Fragment> store(Fragment expected) {
        if (!current(expected) || expected.custody() != Custody.GROUND) return Optional.empty();
        var stored = expected.withCustody(Custody.STORED); fragments.put(stored.identity(), stored);
        return Optional.of(stored);
    }

    public Optional<Grant> attune(Fragment expected, long tick, boolean allowComplete) {
        if (!current(expected) || expected.custody() != Custody.STORED || tick < expected.source().tick()) return Optional.empty();
        var previous = grants.get(expected.owner());
        if (previous == null && grants.size() >= MAX_GRANTS) return Optional.empty();
        final Grant next;
        if (previous == null) next = new Grant(expected.owner(), new Attunement(expected.identity(), tick, -1), null);
        else {
            if (!allowComplete || previous.stage() != Stage.PARTIAL || previous.complete() != null
                    || tick <= previous.partial().certifiedAt()) return Optional.empty();
            next = new Grant(expected.owner(), previous.partial(), new Attunement(expected.identity(), tick, -1));
        }
        fragments.put(expected.identity(), expected.withCustody(Custody.CONSUMED));
        grants.put(expected.owner(), next);
        return Optional.of(next);
    }

    /** Caller supplies the actual authored family-trial certification, never a level or inventory preview. */
    public Optional<Grant> certify(Grant expected, Stage stage, long tick) {
        if (expected == null || !expected.equals(grants.get(expected.owner())) || stage == null || stage == Stage.NONE)
            return Optional.empty();
        final Grant next;
        if (stage == Stage.PARTIAL) {
            if (expected.partial().certified() || tick <= expected.partial().attunedAt()) return Optional.empty();
            next = new Grant(expected.owner(), expected.partial().certify(tick), null);
        } else {
            if (expected.complete() == null || expected.complete().certified() || tick <= expected.complete().attunedAt())
                return Optional.empty();
            next = new Grant(expected.owner(), expected.partial(), expected.complete().certify(tick));
        }
        grants.put(expected.owner(), next); return Optional.of(next);
    }

    private boolean current(Fragment value) { return value != null && value.equals(fragments.get(value.identity())); }
}
