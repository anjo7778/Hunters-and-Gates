package com.huntersandgates.country;

import com.huntersandgates.country.CountryModel.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Server-independent regional ledger. No entity creation, rewards, chunk access, or second native daily clock. */
public final class CountryState {
    public static final int MAX_CITIZENS = 100_000;
    public static final int MAX_RESPONSES = 8192;
    public static final int MAX_DIPLOMATIC_HISTORY = 2048;
    public record Citizen(UUID id, boolean player, String origin, int nationality, int residence, int city,
                          UUID guild, boolean active, boolean available, int ambition, int physicalCountry,
                          long lastCycle, long lastMigrationCycle) {
        public Citizen {
            Objects.requireNonNull(id);
            if (origin == null || origin.length() > 128 || nationality < 0 || residence < 0 || city < 0
                    || ambition < 0 || ambition > 100 || physicalCountry < -1 || lastCycle < -1 || lastMigrationCycle < -1)
                throw new IllegalArgumentException("Invalid citizen record");
        }
        Citizen observed(UUID guild, boolean active, boolean available, int ambition, int location) {
            return new Citizen(id, player, origin, nationality, residence, city, guild, active, available,
                    Math.clamp(ambition, 0, 100), location, lastCycle, lastMigrationCycle);
        }
        Citizen moved(int country, int site, long cycle) {
            return new Citizen(id, player, origin, nationality, country, site, guild, active, available, ambition,
                    physicalCountry, lastCycle, cycle);
        }
        Citizen completed(long cycle) {
            return new Citizen(id, player, origin, nationality, residence, city, guild, active, available, ambition,
                    physicalCountry, cycle, lastMigrationCycle);
        }
    }
    public record RelationEntry(int first, int second, Relation relation) {
        public RelationEntry {
            if (first < 0 || second <= first || second > 31 || relation == null)
                throw new IllegalArgumentException("Invalid diplomatic relationship");
        }
    }
    /** Retained committed policy transition. Closure is not an armed conflict. */
    public record DiplomaticTransition(long revision, long cycle, int first, int second, Relation relation) {
        public DiplomaticTransition {
            if (revision < 1 || cycle < 0 || first < 0 || first >= second || second > 31 || relation == null)
                throw new IllegalArgumentException("Invalid diplomatic transition");
        }
    }
    public record Response(UUID id, int from, int to, long cycle, boolean success) {
        public Response {
            if (id == null || from < 0 || to < 0 || cycle < 0) throw new IllegalArgumentException("Invalid emergency response");
        }
    }
    public record Totals(int country, long sent, long received) {
        public Totals {
            if (country < 0 || sent < 0 || received < 0) throw new IllegalArgumentException("Invalid regional totals");
        }
    }
    public record Saved(long seed, CountryConfig config, long revision, List<Country> countries,
                        List<Citizen> citizens, List<RelationEntry> relations, long completedCycle,
                        long workCycle, int cursor, List<UUID> pending, List<Response> responses,
                        long responseFloor, List<Totals> totals, Map<UUID, Integer> guildCountries,
                        List<DiplomaticTransition> diplomaticHistory, long diplomaticHistoryOverflow) {
        public Saved(long seed, CountryConfig config, long revision, List<Country> countries,
                     List<Citizen> citizens, List<RelationEntry> relations, long completedCycle,
                     long workCycle, int cursor, List<UUID> pending, List<Response> responses,
                     long responseFloor, List<Totals> totals, Map<UUID, Integer> guildCountries) {
            this(seed, config, revision, countries, citizens, relations, completedCycle, workCycle, cursor,
                    pending, responses, responseFloor, totals, guildCountries, List.of(), 0);
        }
    }

    private final long seed;
    private final CountryConfig config;
    private final List<Country> countries;
    private final List<Country> initialCountries;
    private final LinkedHashMap<UUID, Citizen> citizens = new LinkedHashMap<>();
    private final LinkedHashMap<UUID, Integer> guildCountries = new LinkedHashMap<>();
    private final Map<Long, Relation> relations = new LinkedHashMap<>();
    private final List<DiplomaticTransition> diplomaticHistory = new ArrayList<>();
    private long diplomaticHistoryOverflow;
    private final LinkedHashMap<UUID, Response> responses = new LinkedHashMap<>();
    private final long[] aidSent, aidReceived;
    private long revision, completedCycle = -1, workCycle = -1, responseFloor = -1, changes;
    private List<UUID> pending = List.of();
    private int cursor;
    private boolean initialCitySitesEligible = true;

    public CountryState(long seed, CountryConfig config) {
        this(seed,config,CountryModel.generate(seed,config));
    }
    public CountryState(long seed,CountryConfig config,List<Country> initial){
        this.seed=seed;this.config=Objects.requireNonNull(config);
        if(initial.size()!=config.countryCount())throw new IllegalArgumentException("Initial geography count differs from its saved configuration");
        for(int i=0;i<initial.size();i++)if(initial.get(i).id()!=i)throw new IllegalArgumentException("Initial country identities must be contiguous");
        long geographic=initial.stream().filter(c->c.geography()!=null).count();
        if(geographic!=0&&(geographic!=initial.size()||initial.stream().map(c->c.geography().code()).distinct().count()!=initial.size()))throw new IllegalArgumentException("Mixed or duplicate geographic ownership");
        initialCountries=List.copyOf(initial);countries=new ArrayList<>(initialCountries);
        aidSent = new long[config.countryCount()]; aidReceived = new long[config.countryCount()];
    }
    public CountryConfig config() { return config; }
    public long seed() { return seed; }
    public long revision() { return revision; }
    public long changes() { return changes; }
    public long completedCycle() { return completedCycle; }
    public long workCycle() { return workCycle; }
    public int pendingCount() { return pending.size() - cursor; }
    public List<Country> countries() { return List.copyOf(countries); }
    public Country country(int id) { validCountry(id); return countries.get(id); }
    public Citizen citizen(UUID id) { return citizens.get(id); }
    public List<Citizen> citizens() { return List.copyOf(citizens.values()); }
    public int citizenCount() { return citizens.size(); }
    public Map<UUID, Integer> guildCountries() { return Map.copyOf(guildCountries); }
    public long aidSent(int country) { validCountry(country); return aidSent[country]; }
    public long aidReceived(int country) { validCountry(country); return aidReceived[country]; }
    /** Bounded native-operation evidence without copying the citizen ledger. */
    public List<Response> recentResponses() { return List.copyOf(responses.values()); }
    public int countryAt(double x, double z) {
        for (Country country : countries) if (country.contains(x, z)) return country.id();
        return -1;
    }
    public int closestCity(int country, double x, double z) {
        return country(country).cities().stream().min(Comparator.comparingDouble(city ->
                square(city.x() - x) + square(city.z() - z))).orElseThrow().id();
    }
    private static double square(double value) { return value * value; }
    private int stableCountry(UUID id) {
        return Math.floorMod(CountryModel.mixed(seed ^ id.getMostSignificantBits(), id.getLeastSignificantBits()), countries.size());
    }
    public Citizen enroll(UUID id, boolean player, String origin, double x, double z, boolean positioned, UUID guild, long cycle) {
        Citizen existing = citizens.get(Objects.requireNonNull(id));
        if (existing != null) {
            if (existing.player() != player) throw new IllegalArgumentException("Citizen identity kind cannot change");
            return existing;
        }
        if (citizens.size() >= MAX_CITIZENS) throw new IllegalStateException("Country population capacity reached");
        int location = positioned ? countryAt(x, z) : -1;
        int nationality = location >= 0 ? location : stableCountry(id);
        int city = location >= 0 ? closestCity(nationality, x, z) : 0;
        Citizen citizen = new Citizen(id, player, origin == null ? "" : origin, nationality, nationality, city,
                guild, true, true, 50, location, Math.max(-1, cycle), -1);
        citizens.put(id, citizen); changes++; return citizen;
    }
    public void observe(UUID id, UUID guild, boolean active, boolean available, int ambition, int physicalCountry) {
        if (physicalCountry != -1) validCountry(physicalCountry);
        Citizen existing = citizens.get(id);
        if (existing == null) return;
        Citizen next = existing.observed(guild, active, available, ambition, physicalCountry);
        if (!existing.equals(next)) { citizens.put(id, next); changes++; }
    }
    public int registerGuild(UUID id, int suggestedCountry) {
        Objects.requireNonNull(id);
        Integer existing = guildCountries.get(id);
        if (existing != null) return existing;
        if (guildCountries.size() >= MAX_CITIZENS) throw new IllegalStateException("Country guild capacity reached");
        int selected = suggestedCountry < 0 ? stableCountry(id) : suggestedCountry;
        validCountry(selected); guildCountries.put(id, selected); changes++; return selected;
    }
    public Integer guildCountry(UUID id) { return id == null ? null : guildCountries.get(id); }
    public boolean edit(int id, String name, String capital, Policy policy) {
        writablePolicy(); Country next = country(id).edited(name, capital, policy);
        for (Country other : countries) if (other.id() != id && other.name().equalsIgnoreCase(next.name()))
            throw new IllegalArgumentException("Country names must be distinct");
        if (next.equals(country(id))) return false;
        countries.set(id, next); revision++; changes++; return true;
    }
    public boolean relocateSite(int countryId, City site) {
        writablePolicy(); Country next = country(countryId).withSite(site);
        if (next.equals(country(countryId))) return false;
        countries.set(countryId, next); revision++; changes++; return true;
    }
    /** Validates the complete initial terrain proposal before any live country is changed. */
    public List<Country> validateInitialCitySites(List<Country> proposed) {
        if (!initialCitySitesEligible || changes != 0 || revision != 0 || !countries.equals(initialCountries))
            throw new IllegalStateException("Initial city placement requires untouched new geography");
        Objects.requireNonNull(proposed);
        var checked = proposed.stream().sorted(Comparator.comparingInt(Country::id)).toList();
        if (checked.size() != countries.size()) throw new IllegalArgumentException("Country count cannot change during city placement");
        for (int id = 0; id < countries.size(); id++) {
            Country before = countries.get(id), after = checked.get(id);
            if (after.id() != id || !before.name().equals(after.name()) || !before.government().equals(after.government())
                    || !before.association().equals(after.association()) || !before.bounds().equals(after.bounds())
                    || !before.policy().equals(after.policy()) || !Objects.equals(before.geography(),after.geography()) || before.cities().size() != after.cities().size())
                throw new IllegalArgumentException("Terrain placement may change only initial city coordinates");
            for (int cityId = 0; cityId < before.cities().size(); cityId++) {
                City original = before.cities().get(cityId), selected = after.cities().get(cityId);
                if (original.id() != selected.id() || !original.name().equals(selected.name())
                        || original.radius() != selected.radius() || original.capital() != selected.capital())
                    throw new IllegalArgumentException("Terrain placement must preserve city identity and footprint size");
            }
        }
        return checked;
    }
    /** The lifecycle caller must additionally prove fresh file provenance and an exact-world opt-in. */
    public boolean applyInitialCitySites(List<Country> proposed) {
        List<Country> checked = validateInitialCitySites(proposed);
        initialCitySitesEligible = false;
        if (countries.equals(checked)) return false;
        countries.clear(); countries.addAll(checked); revision++; changes++;
        return true;
    }
    private void writablePolicy() {
        if (revision == Long.MAX_VALUE) throw new IllegalStateException("Country policy revision exhausted");
    }
    public Relation relation(int first, int second) {
        validCountry(first); validCountry(second);
        return first == second ? Relation.COOPERATIVE : relations.getOrDefault(pair(first, second), Relation.NEUTRAL);
    }
    public int diplomaticHistorySize() { return diplomaticHistory.size(); }
    public DiplomaticTransition diplomaticHistoryAt(int index) { return diplomaticHistory.get(index); }
    public long diplomaticHistoryOverflow() { return diplomaticHistoryOverflow; }

    public boolean diplomacy(int first, int second, Relation next) {
        return diplomacy(first, second, next, -1);
    }

    /** Native callers supply an observed committed cycle; fixture/legacy undated changes do not invent dates. */
    public boolean diplomacy(int first, int second, Relation next, long cycle) {
        writablePolicy(); validCountry(first); validCountry(second); Objects.requireNonNull(next);
        if (first == second) throw new IllegalArgumentException("Select two different countries");
        if (relation(first, second) == next) return false;
        if (next == Relation.NEUTRAL) relations.remove(pair(first, second)); else relations.put(pair(first, second), next);
        revision++; changes++;
        if (cycle >= 0) {
            if (diplomaticHistory.size() < MAX_DIPLOMATIC_HISTORY) {
                diplomaticHistory.add(new DiplomaticTransition(revision, cycle,
                        Math.min(first, second), Math.max(first, second), next));
            } else if (diplomaticHistoryOverflow < Long.MAX_VALUE) {
                diplomaticHistoryOverflow++;
            }
        }
        return true;
    }
    public boolean canEnter(Citizen citizen, int target, boolean emergency) {
        validCountry(target);
        if (citizen == null || !citizen.active()) return false;
        if (citizen.nationality() == target || citizen.residence() == target) return true;
        return allowsCrossing(citizen.residence(), target, emergency);
    }
    public boolean allowsCrossing(int from, int to, boolean emergency) {
        validCountry(from); validCountry(to);
        if (from == to) return true;
        Relation relation = relation(from, to);
        if (relation == Relation.CLOSED) return false;
        Policy origin = country(from).policy(), destination = country(to).policy();
        if (emergency) return origin.internationalAid() && destination.internationalAid();
        return destination.border() == BorderPolicy.OPEN
                || destination.border() == BorderPolicy.ALLIES && relation == Relation.COOPERATIVE;
    }
    public String migrate(UUID id, int destination, int city, long cycle) {
        validCountry(destination); validateCity(destination, city);
        Citizen citizen = citizens.get(id);
        if (citizen == null || !citizen.active()) return "This character has no active country registration.";
        if (citizen.residence() == destination && citizen.city() == city) return "Already registered at this city site.";
        if (!country(destination).policy().migrationAllowed() || !canEnter(citizen, destination, false))
            return "This country's migration or border policy does not permit this registration.";
        if (!citizen.player() && !citizen.available()) return "This hunter is busy with a native activity.";
        citizens.put(id, citizen.moved(destination, city, Math.max(0, cycle))); changes++;
        return "Residence registered. Nationality and guild membership are preserved; travel is separate.";
    }
    /** Advance only to Hunter Society's committed day; each character is handled once per day. */
    public int advance(long observedCycle, int budget, long deadlineNanos) {
        if (observedCycle < 0 || budget < 1) return 0;
        if (completedCycle < 0 && workCycle < 0) { completedCycle = observedCycle; changes++; return 0; }
        if (workCycle < 0) {
            if (observedCycle <= completedCycle || completedCycle == Long.MAX_VALUE) return 0;
            workCycle = completedCycle + 1;
            pending = citizens.keySet().stream().sorted().toList(); cursor = 0; changes++;
        }
        int processed = 0;
        while (cursor < pending.size() && processed < budget && (processed == 0 || System.nanoTime() < deadlineNanos)) {
            UUID id = pending.get(cursor);
            Citizen citizen = citizens.get(id);
            if (citizen != null && citizen.lastCycle() < workCycle) {
                if (citizen.active() && citizen.available() && !citizen.player() && citizen.guild() == null
                        && citizen.ambition() >= 65 && workCycle - Math.max(0, citizen.lastMigrationCycle()) >= 7) {
                    long random = CountryModel.mixed(seed ^ id.getMostSignificantBits(), id.getLeastSignificantBits() ^ workCycle);
                    if (Math.floorMod(random, 100) < 5) {
                        int destination = Math.floorMod(CountryModel.mixed(random, 17), countries.size());
                        int city = Math.floorMod(CountryModel.mixed(random, 31), country(destination).cities().size());
                        migrate(id, destination, city, workCycle);
                        citizen = citizens.get(id);
                    }
                }
                citizens.put(id, citizen.completed(workCycle));
            }
            cursor++; processed++; changes++;
        }
        if (cursor >= pending.size()) { completedCycle = workCycle; workCycle = -1; cursor = 0; pending = List.of(); changes++; }
        return processed;
    }
    /** Observe a completed native emergency operation, never award native progress a second time. */
    public boolean recordResponse(UUID operation, int from, int to, long cycle, boolean success) {
        validCountry(from); validCountry(to);
        if (cycle <= responseFloor || responses.containsKey(operation)) return false;
        // Preflight totals before compaction or insertion, so overflow cannot leave a partial observation.
        long nextSent = from == to ? aidSent[from] : Math.addExact(aidSent[from], 1);
        long nextReceived = from == to ? aidReceived[to] : Math.addExact(aidReceived[to], 1);
        if (responses.size() >= MAX_RESPONSES) {
            long oldest = responses.values().stream().mapToLong(Response::cycle).min().orElseThrow();
            if (oldest >= cycle) throw new IllegalStateException("Too many regional responses in one native cycle");
            responseFloor = Math.max(responseFloor, oldest);
            responses.values().removeIf(response -> response.cycle() <= responseFloor);
        }
        Response response = new Response(operation, from, to, cycle, success);
        responses.put(operation, response);
        if (from != to) {
            aidSent[from] = nextSent; aidReceived[to] = nextReceived;
            // Successful cooperation changes diplomatic state, never adds hostility or rewrites an explicit closure.
            if (success && relation(from, to) == Relation.NEUTRAL && revision < Long.MAX_VALUE) {
                long together = responses.values().stream().filter(r -> r.success()
                        && (r.from() == from && r.to() == to || r.from() == to && r.to() == from)).limit(3).count();
                if (together >= 3) diplomacy(from, to, Relation.COOPERATIVE, cycle);
            }
        }
        changes++; return true;
    }
    public Saved save() {
        List<RelationEntry> relationships = new ArrayList<>();
        for (int a = 0; a < countries.size(); a++) for (int b = a + 1; b < countries.size(); b++)
            if (relation(a, b) != Relation.NEUTRAL) relationships.add(new RelationEntry(a, b, relation(a, b)));
        List<Totals> totals = new ArrayList<>();
        for (int i = 0; i < countries.size(); i++) totals.add(new Totals(i, aidSent[i], aidReceived[i]));
        return new Saved(seed, config, revision, countries(), citizens(), List.copyOf(relationships), completedCycle,
                workCycle, cursor, List.copyOf(pending), List.copyOf(responses.values()), responseFloor,
                List.copyOf(totals), Map.copyOf(guildCountries), List.copyOf(diplomaticHistory), diplomaticHistoryOverflow);
    }
    public static CountryState restore(Saved saved) {
        Objects.requireNonNull(saved);
        boolean geographic=saved.countries()!=null&&!saved.countries().isEmpty()&&saved.countries().getFirst().geography()!=null;
        CountryState state=geographic?new CountryState(saved.seed(),saved.config(),saved.countries()):new CountryState(saved.seed(),saved.config());
        state.initialCitySitesEligible = false;
        if (saved.revision() < 0 || saved.completedCycle() < -1 || saved.workCycle() < -1 || saved.responseFloor() < -1
                || saved.countries().size() != saved.config().countryCount() || saved.citizens().size() > MAX_CITIZENS
                || saved.pending().size() > MAX_CITIZENS || saved.responses().size() > MAX_RESPONSES
                || saved.guildCountries().size() > MAX_CITIZENS || saved.relations().size() > 496
                || saved.totals().size() != saved.config().countryCount()) throw new IllegalArgumentException("Invalid regional checkpoint");
        state.countries.clear();
        for (Country country : saved.countries()) {
            int id = state.countries.size();
            if (country.id() != id || country.cities().size() != saved.config().regionalCities() + 1)
                throw new IllegalArgumentException("Invalid country order");
            Country generated = CountryModel.generate(saved.seed(), saved.config()).get(id);
            if (country.geography()==null&&!country.bounds().equals(generated.bounds())) throw new IllegalArgumentException("National bounds changed");
            if((country.geography()!=null)!=geographic)throw new IllegalArgumentException("Mixed saved geographic ownership");
            if(geographic&&!country.geography().projection().equals(saved.countries().getFirst().geography().projection()))throw new IllegalArgumentException("Saved country projections disagree");
            if (state.countries.stream().anyMatch(other -> other.name().equalsIgnoreCase(country.name())))
                throw new IllegalArgumentException("Duplicate country name");
            state.countries.add(country);
        }
        for (Citizen citizen : saved.citizens()) {
            state.validCountry(citizen.nationality()); state.validCountry(citizen.residence());
            state.validateCity(citizen.residence(), citizen.city());
            if (citizen.physicalCountry() != -1) state.validCountry(citizen.physicalCountry());
            if (state.citizens.put(citizen.id(), citizen) != null) throw new IllegalArgumentException("Duplicate citizen identity");
        }
        for (RelationEntry entry : saved.relations()) {
            state.validCountry(entry.first()); state.validCountry(entry.second());
            if (state.relations.put(pair(entry.first(), entry.second()), entry.relation()) != null)
                throw new IllegalArgumentException("Duplicate diplomatic relationship");
        }
        for (Response response : saved.responses()) {
            state.validCountry(response.from()); state.validCountry(response.to());
            if (response.cycle() <= saved.responseFloor() || state.responses.put(response.id(), response) != null)
                throw new IllegalArgumentException("Duplicate or expired regional response");
        }
        boolean[] totalsSeen = new boolean[state.countries.size()];
        for (Totals total : saved.totals()) {
            state.validCountry(total.country());
            if (totalsSeen[total.country()]) throw new IllegalArgumentException("Duplicate regional totals");
            totalsSeen[total.country()] = true; state.aidSent[total.country()] = total.sent(); state.aidReceived[total.country()] = total.received();
        }
        saved.guildCountries().forEach((id, country) -> { state.validCountry(country); state.guildCountries.put(Objects.requireNonNull(id), country); });
        if (saved.diplomaticHistory() == null || saved.diplomaticHistory().size() > MAX_DIPLOMATIC_HISTORY ||
                saved.diplomaticHistoryOverflow() < 0 ||
                (saved.diplomaticHistoryOverflow() > 0 && saved.diplomaticHistory().size() != MAX_DIPLOMATIC_HISTORY))
            throw new IllegalArgumentException("Invalid diplomatic history");
        long previousRevision = 0;
        for (DiplomaticTransition transition : saved.diplomaticHistory()) {
            state.validCountry(transition.first()); state.validCountry(transition.second());
            if (transition.revision() <= previousRevision || transition.revision() > saved.revision())
                throw new IllegalArgumentException("Invalid diplomatic history revision");
            state.diplomaticHistory.add(transition);
            previousRevision = transition.revision();
        }
        state.diplomaticHistoryOverflow = saved.diplomaticHistoryOverflow();
        state.revision = saved.revision(); state.completedCycle = saved.completedCycle(); state.workCycle = saved.workCycle();
        state.pending = List.copyOf(saved.pending()); state.cursor = saved.cursor(); state.responseFloor = saved.responseFloor();
        if (state.cursor < 0 || state.cursor > state.pending.size()
                || state.pending.stream().distinct().count() != state.pending.size()
                || !state.citizens.keySet().containsAll(state.pending)
                || (state.workCycle < 0 && (!state.pending.isEmpty() || state.cursor != 0))
                || (state.workCycle >= 0 && (state.completedCycle < 0 || state.completedCycle == Long.MAX_VALUE
                    || state.workCycle != state.completedCycle + 1))) throw new IllegalArgumentException("Invalid regional work cursor");
        if (state.workCycle >= 0) for (int i = 0; i < state.cursor; i++) {
            if (state.citizens.get(state.pending.get(i)).lastCycle() < state.workCycle)
                throw new IllegalArgumentException("Processed citizen is missing its committed cycle");
        }
        return state;
    }
    private void validCountry(int country) {
        if (country < 0 || country >= countries.size()) throw new IllegalArgumentException("Unknown country");
    }
    private void validateCity(int country, int city) {
        if (city < 0 || city >= country(country).cities().size()) throw new IllegalArgumentException("Unknown city site");
    }
    private static long pair(int a, int b) { return ((long) Math.min(a, b) << 32) | Math.max(a, b); }
}
