package com.huntersandgates.policy;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Durable instance custody and earned claims inside the existing world-power owner. */
public final class AuthorityLedger {
    public static final int MAX_RECORDS = 8192;
    public static final int MAX_QUEST_LENGTH = 16384;
    public record Fragment(UUID instance, PowerHolder origin, UUID achievement, PowerHolder holder,
                           boolean delivered, UUID attunement, UUID authority, UUID ascension) {
        public Fragment {
            valid(instance); valid(achievement); Objects.requireNonNull(origin); Objects.requireNonNull(holder);
            if (attunement != null) valid(attunement);
            if (authority != null) valid(authority);
            if (ascension != null) valid(ascension);
            if (!delivered && attunement != null || authority != null && attunement == null
                    || ascension != null && authority == null) throw new IllegalArgumentException("Unordered Authority receipt");
            var identities = new HashSet<UUID>();
            for (UUID value : new UUID[]{instance, achievement, attunement, authority, ascension})
                if (value != null && !identities.add(value)) throw new IllegalArgumentException("Reused Authority receipt identity");
        }
        public boolean available() { return attunement == null; }
        String encode() {
            return "1|" + instance + "|" + origin.key() + "|" + achievement + "|" + holder.key() + "|"
                    + (delivered ? "1" : "0") + "|" + nullable(attunement) + "|" + nullable(authority) + "|" + nullable(ascension);
        }
    }
    private final Map<UUID, Fragment> fragments = new LinkedHashMap<>();
    private final Map<PowerHolder, UUID> rewards = new HashMap<>(), attuned = new HashMap<>();
    private final Map<PowerHolder, String> quests = new LinkedHashMap<>();
    private final Set<UUID> achievements = new HashSet<>();

    public Optional<Fragment> fragment(UUID id) { return Optional.ofNullable(fragments.get(id)); }
    public Optional<Fragment> reward(PowerHolder holder) { return fragment(rewards.get(holder)); }
    public Optional<Fragment> attuned(PowerHolder holder) { return fragment(attuned.get(holder)); }
    public List<Fragment> held(PowerHolder holder) {
        return fragments.values().stream().filter(f -> f.holder().equals(holder) && f.available()).toList();
    }
    public String quest(PowerHolder holder) { return quests.getOrDefault(holder, ""); }

    /** A finite exceptional-achievement source can mint once per typed holder, never once per visit. */
    public boolean issue(PowerHolder holder, UUID achievement, UUID instance) {
        Objects.requireNonNull(holder); valid(achievement); valid(instance);
        if (fragments.size() >= MAX_RECORDS || rewards.containsKey(holder) || achievements.contains(achievement)
                || fragments.containsKey(instance)) return false;
        var value = new Fragment(instance, holder, achievement, holder, false, null, null, null);
        fragments.put(instance, value); rewards.put(holder, instance); achievements.add(achievement); return true;
    }
    public boolean delivered(PowerHolder holder, UUID instance) {
        var f = fragments.get(instance);
        if (f == null || !f.holder().equals(holder) || !f.available() || f.delivered()) return false;
        fragments.put(instance, new Fragment(instance, f.origin(), f.achievement(), holder, true, null, null, null)); return true;
    }
    /** Recovery rotates custody identity. Every older dropped/copied stack becomes inert. */
    public boolean recoverItem(PowerHolder holder, UUID instance, UUID replacement) {
        valid(replacement); var f = fragments.get(instance);
        if (f == null || !f.holder().equals(holder) || !f.available() || fragments.containsKey(replacement)
                || replacement.equals(f.achievement())) return false;
        var next = new Fragment(replacement, f.origin(), f.achievement(), holder, false, null, null, null);
        fragments.remove(instance); fragments.put(replacement, next); rewards.put(f.origin(), replacement); return true;
    }
    /** The caller must move the real item between the two native inventories in this server transaction. */
    public boolean transfer(PowerHolder from, PowerHolder to, UUID instance) {
        Objects.requireNonNull(to); var f = fragments.get(instance);
        if (f == null || !f.holder().equals(from) || from.equals(to) || !f.available() || !f.delivered()) return false;
        fragments.put(instance, new Fragment(instance, f.origin(), f.achievement(), to, true, null, null, null)); return true;
    }
    public boolean attune(PowerHolder holder, UUID instance, UUID receipt) {
        valid(receipt); var f = fragments.get(instance);
        if (f == null || !f.holder().equals(holder) || !f.delivered() || !f.available() || attuned.containsKey(holder)) return false;
        fragments.put(instance, new Fragment(instance, f.origin(), f.achievement(), holder, true, receipt, null, null));
        attuned.put(holder, instance); return true;
    }
    /** Claims contain the actual completed continuous attempt identity, not a client-set eligibility flag. */
    public boolean claim(PowerHolder holder, UUID attempt, boolean ascension) {
        valid(attempt); var f = attuned(holder).orElse(null);
        if (f == null || ascension && (f.authority() == null || f.ascension() != null)
                || !ascension && f.authority() != null) return false;
        if (attempt.equals(f.achievement()) || attempt.equals(f.attunement()) || attempt.equals(f.authority())) return false;
        fragments.put(f.instance(), new Fragment(f.instance(), f.origin(), f.achievement(), holder, true,
                f.attunement(), ascension ? f.authority() : attempt, ascension ? attempt : null)); return true;
    }
    public boolean compareQuest(PowerHolder holder, String expected, String next) {
        Objects.requireNonNull(holder); Objects.requireNonNull(expected); Objects.requireNonNull(next);
        if (next.isEmpty() || next.length() > MAX_QUEST_LENGTH || !quest(holder).equals(expected)
                || expected.equals(next) || !quests.containsKey(holder) && quests.size() >= MAX_RECORDS
                || attuned(holder).filter(f -> f.authority() != null).isEmpty()) return false;
        quests.put(holder, next); return true;
    }

    public List<String> fragmentRows() {
        return fragments.values().stream().sorted(Comparator.comparing(f -> f.instance().toString())).map(Fragment::encode).toList();
    }
    public List<String> questRows() {
        return quests.entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator.comparing(PowerHolder::key)))
                .map(e -> e.getKey().key() + "|" + Base64.getUrlEncoder().withoutPadding()
                        .encodeToString(e.getValue().getBytes(StandardCharsets.UTF_8))).toList();
    }
    public static AuthorityLedger decode(List<String> fragments, List<String> quests) {
        if (fragments == null || quests == null || fragments.size() > MAX_RECORDS || quests.size() > MAX_RECORDS)
            throw new IllegalArgumentException("Unbounded Authority journal");
        var ledger = new AuthorityLedger();
        for (String row : fragments) {
            if (row == null || row.length() > 512) throw new IllegalArgumentException("Invalid fragment receipt");
            String[] p = row.split("\\|", -1);
            if (p.length != 9 || !p[0].equals("1") || !Set.of("0", "1").contains(p[5]))
                throw new IllegalArgumentException("Invalid fragment receipt schema");
            var f = new Fragment(uuid(p[1]), PowerHolder.parse(p[2]), uuid(p[3]), PowerHolder.parse(p[4]),
                    p[5].equals("1"), optional(p[6]), optional(p[7]), optional(p[8]));
            if (!row.equals(f.encode()) || ledger.fragments.putIfAbsent(f.instance(), f) != null
                    || ledger.rewards.putIfAbsent(f.origin(), f.instance()) != null || !ledger.achievements.add(f.achievement())
                    || f.attunement() != null && ledger.attuned.putIfAbsent(f.holder(), f.instance()) != null)
                throw new IllegalArgumentException("Duplicate or noncanonical fragment receipt");
        }
        for (String row : quests) {
            if (row == null || row.length() > MAX_QUEST_LENGTH * 2) throw new IllegalArgumentException("Invalid qualification journal");
            String[] p = row.split("\\|", -1);
            if (p.length != 2) throw new IllegalArgumentException("Invalid qualification journal");
            var holder = PowerHolder.parse(p[0]);
            String value = new String(Base64.getUrlDecoder().decode(p[1]), StandardCharsets.UTF_8);
            if (value.isEmpty() || value.length() > MAX_QUEST_LENGTH || ledger.quests.containsKey(holder)
                    || ledger.attuned(holder).filter(f -> f.authority() != null).isEmpty()
                    || !Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8)).equals(p[1]))
                throw new IllegalArgumentException("Invalid qualification owner or encoding");
            ledger.quests.put(holder, value);
        }
        return ledger;
    }
    private static String nullable(UUID id) { return id == null ? "-" : id.toString(); }
    private static UUID optional(String value) { return value.equals("-") ? null : uuid(value); }
    private static UUID uuid(String value) {
        UUID id = UUID.fromString(value); valid(id);
        if (!id.toString().equals(value)) throw new IllegalArgumentException("Noncanonical receipt identity"); return id;
    }
    private static void valid(UUID id) {
        if (id == null || id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() == 0)
            throw new IllegalArgumentException("Missing receipt identity");
    }
}
