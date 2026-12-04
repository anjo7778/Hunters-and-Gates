package com.huntersandgates.society.life;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Family civil records only. An unawakened dependent has no Hunter stats, wallet, entity or power. */
public final class FamilyState {
    public static final int MAX_DEPENDENTS = 2048;
    public static final int MAX_CHILDREN_PER_HOUSEHOLD = 2;
    public static final int DEFAULT_CYCLES_PER_YEAR = 120;
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    public enum Stage { CHILD, ADULT_CIVILIAN, HUNTER }
    public enum Kinship { ADOPTIVE }
    public static final class Dependent {
        private final UUID id;
        private final String name;
        private final UUID firstParent;
        private final UUID secondParent;
        private UUID guardian;
        private final long birthCycle;
        private final int cyclesPerYear;
        private final int country;
        private final String nativeOrigin;
        private final boolean seeksAwakening;
        private boolean hunterRegistered;
        private long awakeningCycle = -1;
        private long lastCareCycle = -1;
        private int supportedDays;
        private int hardshipDays;
        private int lastObservedAge;
        private long spentGold;
        // Optional fictional medical history. No new civilian entity/identity owner.
        private long slumberOnsetCycle = -1;
        private long slumberCureCycle = -1;
        private UUID slumberIncident;

        private Dependent(UUID id, String name, UUID firstParent, UUID secondParent, long birthCycle,
                          int cyclesPerYear, int country, String nativeOrigin, boolean seeksAwakening) {
            this.id = Objects.requireNonNull(id); this.name = text(name, 80);
            this.firstParent = Objects.requireNonNull(firstParent); this.secondParent = Objects.requireNonNull(secondParent);
            this.guardian = firstParent; this.birthCycle = birthCycle; this.cyclesPerYear = cyclesPerYear;
            this.country = country; this.nativeOrigin = text(nativeOrigin, 128); this.seeksAwakening = seeksAwakening;
        }
        public UUID id() { return id; }
        public String name() { return name; }
        public UUID firstParent() { return firstParent; }
        public UUID secondParent() { return secondParent; }
        public UUID guardian() { return guardian; }
        public long birthCycle() { return birthCycle; }
        public int country() { return country; }
        public String nativeOrigin() { return nativeOrigin; }
        public boolean seeksAwakening() { return seeksAwakening; }
        public boolean hunterRegistered() { return hunterRegistered; }
        public long lastCareCycle() { return lastCareCycle; }
        public int supportedDays() { return supportedDays; }
        public int hardshipDays() { return hardshipDays; }
        public long spentGold() { return spentGold; }
        public boolean slumberActive() { return slumberOnsetCycle >= 0 && slumberCureCycle < 0; }
        public long slumberOnsetCycle() { return slumberOnsetCycle; }
        public long slumberCureCycle() { return slumberCureCycle; }
        public String medicalStatus() {
            return slumberActive() ? "Eternal Slumber" : slumberCureCycle >= 0 ? "Recovered from Eternal Slumber" : "";
        }
        public int age(long cycle) { return cycle < birthCycle ? 0 : (int) Math.min(100, (cycle - birthCycle) / cyclesPerYear); }
        public long adulthoodCycle() { return birthCycle + 18L * cyclesPerYear; }
        public Stage stage(long cycle) { return hunterRegistered ? Stage.HUNTER : age(cycle) >= 18 ? Stage.ADULT_CIVILIAN : Stage.CHILD; }
        public Kinship kinship() { return Kinship.ADOPTIVE; }
    }
    public record View(UUID id, String name, UUID firstParent, UUID secondParent, UUID guardian,
                       int age, Stage stage, Kinship kinship, int supportedDays, int hardshipDays) {}
    /** One observed age advance; skipped ages do not imply additional birthday events. */
    public record Birthday(int previousAge, int age) {
        public Birthday {
            if (previousAge < 0 || age <= previousAge || age > 100)
                throw new IllegalArgumentException("Invalid observed birthday");
        }
        public boolean cameOfAge() { return previousAge < 18 && age >= 18; }
    }
    private final LinkedHashMap<UUID, Dependent> dependents = new LinkedHashMap<>();
    private final Map<UUID, List<UUID>> childrenByParent = new LinkedHashMap<>();
    private boolean enabled = true;
    // Disabled by default. Disabling new diagnoses never erases existing illness.
    private long slumberEnabledWorldDay = -1;
    private int cyclesPerYear = DEFAULT_CYCLES_PER_YEAR;
    private long completedCycle = -1;
    private long workCycle = -1;
    private List<UUID> pending = List.of();
    private int cursor;
    private long changes;

    public FamilyState() {}
    public long changes() { return changes; }
    public boolean enabled() { return enabled; }
    public int cyclesPerYear() { return cyclesPerYear; }
    public long slumberEnabledWorldDay() { return slumberEnabledWorldDay; }
    public boolean slumberEnabled() { return slumberEnabledWorldDay >= 0; }
    public void configureSlumber(boolean enabled, long worldDay) {
        if (worldDay < 0) throw new IllegalArgumentException("Invalid world day");
        if (enabled == slumberEnabled()) return;
        slumberEnabledWorldDay = enabled ? worldDay : -1;
        changes++;
    }

    /** Only the trusted regional exposure adapter invokes this transition. */
    public boolean mayDevelopSlumber(UUID id, long cycle) {
        Dependent adult = dependents.get(id);
        return slumberEnabled() && adult != null && !adult.hunterRegistered
                // This initial slice has no physical city body. Permanent civil
                // records avoid racing a pending native Hunter recruitment.
                && !adult.seeksAwakening && adult.age(cycle) >= 18
                && adult.slumberOnsetCycle < 0
                && com.huntersandgates.immersion.SlumberPolicy.susceptible(id);
    }
    public boolean observeSlumberExposure(UUID id, UUID witnessedIncident, long cycle) {
        if (witnessedIncident == null || !mayDevelopSlumber(id,cycle)) return false;
        Dependent adult = dependents.get(id);
        adult.slumberOnsetCycle = cycle;
        adult.slumberIncident = witnessedIncident;
        changes++;
        return true;
    }

    /** Caller owns actual specialized treatment authorization and item consumption. */
    public boolean cureSlumber(UUID id, long cycle) {
        Dependent adult = dependents.get(id);
        if (adult == null || !adult.slumberActive() || cycle < adult.slumberOnsetCycle
                || adult.hunterRegistered) return false;
        adult.slumberCureCycle = cycle;
        changes++;
        return true;
    }

    public Collection<Dependent> dependents() { return List.copyOf(dependents.values()); }
    public Dependent dependent(UUID id) { return dependents.get(id); }
    public void configure(boolean enabled, int cyclesPerYear) {
        if (cyclesPerYear < 8 || cyclesPerYear > 365) throw new IllegalArgumentException("A family year must span 8–365 native cycles");
        if (this.enabled != enabled || this.cyclesPerYear != cyclesPerYear) {
            this.enabled = enabled; this.cyclesPerYear = cyclesPerYear; changes++;
        }
    }
    public List<Dependent> children(UUID parent) {
        return childrenByParent.getOrDefault(parent, List.of()).stream().map(dependents::get).toList();
    }
    public boolean mayWelcome(UUID a, UUID b, long cycle) {
        if (!enabled || a == null || b == null || a.equals(b) || cycle < 0
                || cycle > Long.MAX_VALUE - 18L * cyclesPerYear || dependents.size() >= MAX_DEPENDENTS) return false;
        List<Dependent> previous = children(a).stream().filter(c -> sameParents(c, a, b)).toList();
        return previous.size() < MAX_CHILDREN_PER_HOUSEHOLD && previous.stream().allMatch(c -> cycle - c.birthCycle >= 2L * c.cyclesPerYear);
    }
    public Dependent welcome(UUID a, UUID b, long cycle, String name, int country, String nativeOrigin, boolean seeksAwakening) {
        if (!mayWelcome(a, b, cycle) || country < 0 || country > 31) return null;
        UUID first = a.compareTo(b) < 0 ? a : b, second = first.equals(a) ? b : a;
        long ordinal = children(a).stream().filter(c -> sameParents(c, a, b)).count();
        UUID id = UUID.nameUUIDFromBytes(("huntersgates:family:" + first + ":" + second + ":" + ordinal).getBytes(StandardCharsets.UTF_8));
        if (dependents.containsKey(id) || id.equals(a) || id.equals(b)) return null;
        Dependent child = new Dependent(id, name, first, second, cycle, cyclesPerYear, country, nativeOrigin, seeksAwakening);
        dependents.put(id, child); indexChild(child); changes++; return child;
    }
    private void indexChild(Dependent child) {
        childrenByParent.computeIfAbsent(child.firstParent, ignored -> new ArrayList<>()).add(child.id);
        childrenByParent.computeIfAbsent(child.secondParent, ignored -> new ArrayList<>()).add(child.id);
    }
    public boolean needsCycle(long cycle) { return nextWork() == null && cycle > completedCycle; }
    public void beginCycle(long cycle) {
        if (!needsCycle(cycle)) return;
        pending = dependents.keySet().stream().sorted().toList(); cursor = 0; workCycle = cycle;
        if (pending.isEmpty()) completedCycle = cycle;
        changes++;
    }
    public UUID nextWork() { return cursor < pending.size() ? pending.get(cursor) : null; }
    public void finishWork(UUID id) {
        if (!Objects.equals(id, nextWork()) || id == null) throw new IllegalStateException("Family work cursor mismatch");
        cursor++;
        if (cursor == pending.size()) { completedCycle = workCycle; cursor = 0; pending = List.of(); }
        changes++;
    }
    public void assignGuardian(UUID id, UUID guardian) {
        Dependent child = dependents.get(id); if (child == null || Objects.equals(child.guardian, guardian)) return;
        if (id.equals(guardian)) throw new IllegalArgumentException("A dependent cannot be their own guardian");
        child.guardian = guardian; changes++;
    }
    public boolean recordCare(UUID id, long cycle, boolean paid) {
        Dependent child = dependents.get(id);
        if (child == null || child.hunterRegistered || child.age(cycle) >= 18 || cycle <= child.lastCareCycle) return false;
        child.lastCareCycle = cycle;
        if (paid && child.supportedDays < Integer.MAX_VALUE) { child.supportedDays++; child.spentGold++; }
        else if (child.hardshipDays < Integer.MAX_VALUE) child.hardshipDays++;
        changes++; return true;
    }
    public boolean observeBirthday(UUID id, long cycle) {
        return observeBirthdayTransition(id, cycle) != null;
    }
    /** Uses the original persisted age checkpoint, including after a restart or a skipped cycle. */
    public Birthday observeBirthdayTransition(UUID id, long cycle) {
        Dependent child = dependents.get(id); if (child == null) return null;
        int age = child.age(cycle); if (age <= child.lastObservedAge) return null;
        Birthday birthday = new Birthday(child.lastObservedAge, age);
        child.lastObservedAge = age; changes++; return birthday;
    }
    public Dependent eligibleAdult(long cycle, Set<UUID> existingNativeIds) {
        return eligibleAdult(cycle, existingNativeIds, null);
    }
    public Dependent eligibleAdult(long cycle, Set<UUID> existingNativeIds, String nativeOrigin) {
        if (!enabled) return null;
        return dependents.values().stream().filter(c -> !c.hunterRegistered && c.seeksAwakening && c.age(cycle) >= 18 && c.age(cycle) <= 55
                && !existingNativeIds.contains(c.id) && (nativeOrigin == null || nativeOrigin.equals(c.nativeOrigin)))
                .min(java.util.Comparator.comparingLong(Dependent::birthCycle).thenComparing(Dependent::id)).orElse(null);
    }
    /** Called only after the native owner has inserted the same persistent identity. */
    public boolean confirmNativeRegistration(UUID id, long cycle) {
        Dependent child = dependents.get(id);
        if (child == null || child.hunterRegistered || !child.seeksAwakening || child.age(cycle) < 18) return false;
        child.hunterRegistered = true; child.awakeningCycle = cycle; changes++; return true;
    }
    public boolean related(UUID a, UUID b) {
        if (a.equals(b)) return true;
        Set<UUID> first = ancestors(a), second = ancestors(b);
        return first.contains(b) || second.contains(a) || first.stream().anyMatch(second::contains);
    }
    private Set<UUID> ancestors(UUID id) {
        var visited = new HashSet<UUID>(); var pending = new ArrayList<UUID>(); pending.add(id);
        for (int index = 0; index < pending.size() && index < MAX_DEPENDENTS * 2; index++) {
            Dependent child = dependents.get(pending.get(index)); if (child == null) continue;
            for (UUID parent : List.of(child.firstParent, child.secondParent)) if (visited.add(parent)) pending.add(parent);
        }
        return visited;
    }
    public View view(UUID id, long cycle) {
        Dependent c = dependents.get(id); if (c == null) return null;
        return new View(c.id, c.name, c.firstParent, c.secondParent, c.guardian, c.age(cycle), c.stage(cycle), c.kinship(), c.supportedDays, c.hardshipDays);
    }
    public void validateReferences(Set<UUID> biographies) {
        for (Dependent child : dependents.values()) {
            if (!biographies.contains(child.firstParent) || !biographies.contains(child.secondParent)
                    || child.id.equals(child.firstParent) || child.id.equals(child.secondParent)
                    || child.guardian != null && (!biographies.contains(child.guardian) || child.id.equals(child.guardian))
                    || child.hunterRegistered != biographies.contains(child.id)) throw new IllegalArgumentException("Invalid saved family identity");
            for (UUID parent : List.of(child.firstParent, child.secondParent)) {
                Dependent ancestor = dependents.get(parent);
                if (ancestor != null && (ancestor.birthCycle >= child.birthCycle || ancestor.age(child.birthCycle) < 18))
                    throw new IllegalArgumentException("Invalid saved family generation");
            }
        }
    }
    private static boolean sameParents(Dependent c, UUID a, UUID b) {
        return c.firstParent.equals(a) && c.secondParent.equals(b) || c.firstParent.equals(b) && c.secondParent.equals(a);
    }
    public String toJson() {
        JsonObject root = new JsonObject(); root.addProperty("schema", 1); root.addProperty("enabled", enabled);
        root.addProperty("cyclesPerYear", cyclesPerYear); root.addProperty("workCycle", workCycle);
        root.addProperty("slumberEnabledWorldDay", slumberEnabledWorldDay);
        root.addProperty("completedCycle", completedCycle); root.addProperty("cursor", cursor);
        root.add("pending", JSON.toJsonTree(pending)); root.add("dependents", JSON.toJsonTree(dependents.values()));
        return JSON.toJson(root);
    }
    public static FamilyState fromJson(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        number(root, "schema", 1, 1); FamilyState state = new FamilyState();
        state.enabled = bool(root, "enabled"); state.cyclesPerYear = (int) number(root, "cyclesPerYear", 8, 365);
        if (root.has("slumberEnabledWorldDay"))
            state.slumberEnabledWorldDay = number(root,"slumberEnabledWorldDay",-1,Long.MAX_VALUE);
        state.workCycle = number(root, "workCycle", -1, Long.MAX_VALUE);
        state.completedCycle = number(root, "completedCycle", -1, state.workCycle);
        List<UUID> pending = new ArrayList<>(); Set<UUID> seen = new HashSet<>();
        for (JsonElement value : array(root, "pending", MAX_DEPENDENTS)) {
            UUID id = UUID.fromString(value.getAsString()); if (!seen.add(id)) throw new IllegalArgumentException("Duplicate family work"); pending.add(id);
        }
        state.pending = List.copyOf(pending); state.cursor = (int) number(root, "cursor", 0, pending.size());
        Map<String, Integer> householdCounts = new LinkedHashMap<>();
        for (JsonElement value : array(root, "dependents", MAX_DEPENDENTS)) {
            JsonObject c = value.getAsJsonObject();
            UUID id = uuid(c, "id", false), first = uuid(c, "firstParent", false), second = uuid(c, "secondParent", false);
            int year = (int) number(c, "cyclesPerYear", 8, 365);
            Dependent child = new Dependent(id, string(c, "name", 80), first, second,
                    number(c, "birthCycle", 0, Long.MAX_VALUE - 18L * year), year, (int) number(c, "country", 0, 31),
                    string(c, "nativeOrigin", 128), bool(c, "seeksAwakening"));
            if (first.compareTo(second) >= 0 || id.equals(first) || id.equals(second)) throw new IllegalArgumentException("Invalid family parents");
            child.guardian = uuid(c, "guardian", true); child.hunterRegistered = bool(c, "hunterRegistered");
            child.awakeningCycle = number(c, "awakeningCycle", -1, Long.MAX_VALUE);
            child.lastCareCycle = number(c, "lastCareCycle", -1, Long.MAX_VALUE);
            child.supportedDays = (int) number(c, "supportedDays", 0, Integer.MAX_VALUE);
            child.hardshipDays = (int) number(c, "hardshipDays", 0, Integer.MAX_VALUE);
            child.lastObservedAge = (int) number(c, "lastObservedAge", 0, 100); child.spentGold = number(c, "spentGold", 0, Long.MAX_VALUE);
            if (child.spentGold != child.supportedDays || child.hunterRegistered && (child.awakeningCycle < child.adulthoodCycle() || !child.seeksAwakening)
                    || !child.hunterRegistered && child.awakeningCycle != -1) throw new IllegalArgumentException("Invalid family lifecycle checkpoint");
            // Missing all fields is a legacy healthy record. Partial/malformed
            // medical history is not replaced with a healthy default.
            if (c.has("slumberOnsetCycle") || c.has("slumberCureCycle") || c.has("slumberIncident")) {
                child.slumberOnsetCycle = number(c,"slumberOnsetCycle",-1,Long.MAX_VALUE);
                child.slumberCureCycle = number(c,"slumberCureCycle",-1,Long.MAX_VALUE);
                child.slumberIncident = uuid(c,"slumberIncident",true);
                if (child.slumberOnsetCycle < 0) {
                    if (child.slumberCureCycle != -1 || child.slumberIncident != null)
                        throw new IllegalArgumentException("Invalid healthy family medical history");
                } else if (child.slumberIncident == null || child.slumberOnsetCycle < child.adulthoodCycle()
                        || child.seeksAwakening || child.hunterRegistered
                        || child.slumberCureCycle >= 0 && child.slumberCureCycle < child.slumberOnsetCycle
                        || !com.huntersandgates.immersion.SlumberPolicy.susceptible(id)) {
                    throw new IllegalArgumentException("Invalid Eternal Slumber history");
                }
            }
            if (state.dependents.put(id, child) != null) throw new IllegalArgumentException("Duplicate family identity");
            state.indexChild(child);
            if (householdCounts.merge(first + "/" + second, 1, Integer::sum) > MAX_CHILDREN_PER_HOUSEHOLD)
                throw new IllegalArgumentException("Household child capacity exceeded");
        }
        if (state.pending.stream().anyMatch(id -> !state.dependents.containsKey(id))) throw new IllegalArgumentException("Unknown family work identity");
        return state;
    }
    private static JsonArray array(JsonObject obj, String key, int max) {
        JsonElement value = obj.get(key); if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() > max) throw new IllegalArgumentException("Invalid family " + key);
        return value.getAsJsonArray();
    }
    private static long number(JsonObject obj, String key, long min, long max) {
        JsonElement value = obj.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Invalid family number");
        long number;
        try { number = value.getAsBigDecimal().longValueExact(); } catch (ArithmeticException invalid) { throw new IllegalArgumentException("Invalid family integer", invalid); }
        if (number < min || number > max) throw new IllegalArgumentException("Family number out of range"); return number;
    }
    private static String string(JsonObject obj, String key, int max) {
        JsonElement value = obj.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Invalid family text");
        return text(value.getAsString(), max);
    }
    private static String text(String value, int max) {
        if (value == null || value.length() > max || value.chars().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029))
            throw new IllegalArgumentException("Invalid family text"); return value;
    }
    private static boolean bool(JsonObject obj, String key) {
        JsonElement value = obj.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Invalid family flag");
        return value.getAsBoolean();
    }
    private static UUID uuid(JsonObject obj, String key, boolean optional) {
        JsonElement value = obj.get(key); if (optional && (value == null || value.isJsonNull())) return null;
        return UUID.fromString(string(obj, key, 36));
    }
}
