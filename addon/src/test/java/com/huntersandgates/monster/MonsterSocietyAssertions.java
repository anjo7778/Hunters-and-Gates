package com.huntersandgates.monster;

import java.util.Arrays;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Runnable with only Java 21; JUnit calls the same checks. */
public final class MonsterSocietyAssertions {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static void rejects(Runnable work) {
        try { work.run(); throw new AssertionError("Expected invalid input to be rejected"); }
        catch (IllegalArgumentException expected) { }
    }
    private static MonsterSocietyState run(MonsterSocietyState state, long day, int budget, boolean reload) {
        int calls = 0;
        while (state.completedDay() < day) {
            int used = state.advance(day, budget);
            check(used > 0 && used <= budget, "Work budget/progress");
            if (reload) state = MonsterSocietyState.decode(state.encode());
            check(++calls < 2_000_000, "Scheduler did not finish");
        }
        return state;
    }
    public static void ecologyAndPersistence() {
        var origin = new Region(0, 0);
        var a = new MonsterSocietyState(19, 0);
        var initial = a.found(origin, Species.INSECTOID, 0);
        check(initial.population() == 9, "Founder population");
        rejects(() -> a.found(origin, Species.ORC, 0));
        var b = MonsterSocietyState.decode(a.encode());
        var ten = run(a, 10, 32, false);
        check(ten.colony(origin).orElseThrow().population() > initial.population(), "Earned reproduction");
        check(ten.colony(origin).orElseThrow().stage() >= 1, "Earned development");
        var full = run(ten, 120, 32, false);
        var interrupted = run(b, 120, 1, true);
        check(Arrays.equals(full.encode(), interrupted.encode()), "Reload and budget partition change outcomes");
        check(full.summary().colonies() > 1, "Territory expansion");
        for (var colony : full.colonies()) check(full.strategy(colony.region()).orElseThrow().faction().equals(initial.id()), "Expansion inherits faction");
        check(full.summary().population() > 9, "Population failed to expand");
        check(full.advance(120, 32) == 0, "Replayed completed day");
        check(full.advance(119, 32) == 0, "Rewound clock");
        for (var colony : full.colonies()) {
            check(colony.population() <= colony.species().capacity, "Population bound");
            check(colony.stock() <= colony.species().stockCapacity(), "Stock bound");
            check(colony.habitat() <= colony.species().habitatCapacity(), "Habitat bound");
        }
    }
    public static void speciesAndValidation() {
        var state = new MonsterSocietyState(42, 10);
        var dragon = new Region(-1, 0); var undead = new Region(3, 4);
        check(Region.atBlock(-1, 0).equals(dragon), "Negative coordinate rounding");
        state.found(dragon, Species.DRAGON, 10); state.found(undead, Species.UNDEAD, 10);
        var advanced = run(state, 100, 7, true);
        check(advanced.summary().colonies() == 2, "Noncolonizing species expanded");
        check(advanced.colony(undead).orElseThrow().population() == 9, "Undead reproduced without supported mechanic");
        check(advanced.colony(dragon).orElseThrow().population() <= 12, "Dragon capacity");
        byte[] bytes = advanced.encode(); byte[] future = bytes.clone(); future[3] = 6;
        rejects(() -> MonsterSocietyState.decode(future));
        rejects(() -> MonsterSocietyState.decode(Arrays.copyOf(bytes, bytes.length - 1)));
        rejects(() -> MonsterSocietyState.decode(Arrays.copyOf(bytes, bytes.length + 1)));
        rejects(() -> MonsterSocietyState.decode(new byte[MAX_BYTES + 1]));
        rejects(() -> advanced.advance(101, MAX_VISITS + 1));
        rejects(() -> advanced.found(new Region(9, 9), Species.BEAST, 99));
    }
    public static void futureFounderAndCap() {
        var state = new MonsterSocietyState(0, 0);
        state.found(new Region(0,0), Species.ORC, 5);
        var before = run(state, 4, 1, true);
        check(before.colony(new Region(0,0)).orElseThrow().population() == 9, "Founder simulated before creation");
        var full = new MonsterSocietyState(2, 0);
        for (int i = 0; i < MAX_COLONIES; i++) full.found(new Region(i, 0), Species.UNDEAD, 0);
        rejects(() -> full.found(new Region(MAX_COLONIES, 0), Species.UNDEAD, 0));
        var resumed = run(full, 2, 32, true);
        check(resumed.summary().population() == MAX_COLONIES * 9, "Population at cap");
        check(resumed.encode().length <= MAX_BYTES, "Checkpoint cap");
    }
    public static void neighboringFactionsAndMigration() {
        var a = new MonsterSocietyState(77, 0);
        Region west = new Region(0, 0), east = new Region(1, 0), distant = new Region(20, 20);
        var founder = a.found(west, Species.FUNGAL, 0);
        var rival = a.found(east, Species.UNDEAD, 0);
        a.found(distant, Species.UNDEAD, 0);
        check(resource(Species.FUNGAL) == Resource.BIOMASS && resource(Species.UNDEAD) == Resource.ESSENCE
                && resource(Species.ORC) == Resource.FOOD, "Resource profile");
        var interrupted = MonsterSocietyState.decode(a.encode());
        var full = run(a, 7, 32, false);
        var resumed = run(interrupted, 7, 1, true);
        check(Arrays.equals(full.encode(), resumed.encode()), "Border replay or work partition changed state");
        var am = full.strategy(west).orElseThrow(); var bm = full.strategy(east).orElseThrow();
        check(am.contacts() == 1 && bm.contacts() == 1 && am.losses() + bm.losses() == 1, "One finite border encounter");
        check(am.lastRival().equals(rival.id()) && bm.lastRival().equals(founder.id()) && am.lastContactDay() == 7, "Saved rival identities and day");
        check(am.alert() > 0 && bm.alert() > 0, "Contact raises alert");
        check(full.strategy(distant).orElseThrow().contacts() == 0, "Distant faction cannot clash");
        var next = run(full, 8, 32, true);
        check(next.strategy(west).orElseThrow().alert() == am.alert() - 2, "Alert decays without another contact");
        var later = run(next, 28, 7, true);
        check(later.strategy(west).orElseThrow().contacts() >= 4, "Persistent conflict memory");
        byte[] v1 = legacyCheckpoint(19L);
        var migrated = MonsterSocietyState.decode(v1);
        var original = migrated.colony(west).orElseThrow();
        check(original.population() == 9 && original.stock() == 24 && migrated.strategy(west).orElseThrow().faction().equals(original.id()), "Legacy colony retained without invented lineage");
        check(MonsterSocietyState.decode(migrated.encode()).colony(west).orElseThrow().equals(original), "Migrated record round-trip");
        byte[] invalid = migrated.encode(); invalid[invalid.length - 34] = 127; // alert high byte (no rival)
        rejects(() -> MonsterSocietyState.decode(invalid));
    }
    private static byte[] legacyCheckpoint(long seed) {
        try {
            var region = new Region(0, 0);
            var state = new MonsterSocietyState(seed, 0);
            var c = state.found(region, Species.INSECTOID, 0);
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(1); out.writeLong(seed); out.writeLong(0); out.writeBoolean(false); out.writeInt(1);
                out.writeInt(0); out.writeInt(0); out.writeUTF(c.species().name());
                out.writeLong(c.id().getMostSignificantBits()); out.writeLong(c.id().getLeastSignificantBits());
                out.writeLong(c.founded()); out.writeLong(c.lastDay()); out.writeInt(c.leaders());
                out.writeInt(c.workers()); out.writeInt(c.guards()); out.writeInt(c.young());
                out.writeInt(c.stock()); out.writeInt(c.habitat()); out.writeInt(c.development());
            }
            return bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
    }
    public static void exceptionalMonstersAndCastes() {
        var region = new Region(0, 0);
        var state = new MonsterSocietyState(0, 0);
        state.found(region, Species.INSECTOID, 0);
        var clean = MonsterSocietyState.decode(state.encode());
        var full = run(state, 120, 32, false);
        var resumed = run(clean, 120, 7, true);
        check(Arrays.equals(full.encode(), resumed.encode()), "Elite draws cannot reroll on save/rejoin");
        check(full.livingElites() > 0, "Natural rare emergence in seeded ecology");
        var ids = new java.util.HashSet<java.util.UUID>();
        for (var c : full.colonies()) {
            var roles = full.castes(c.region());
            check(roles.total() == c.guards(), "Specializations partition existing guards");
            check(roles.scouts() >= 0 && roles.defenders() >= 0 && roles.strikers() >= 0, "Nonnegative castes");
            full.elite(c.region()).ifPresent(e -> {
                check(ids.add(e.id()) && e.trait() == eliteTrait(c.species()), "Unique species-specific exceptional identity");
                check(e.emerged() >= c.founded() + ELITE_MIN_AGE && c.stage() == 3, "Earned maturity");
                check(roles.exceptional() == (e.alive() ? 1 : 0), "Elite belongs to the real guard cohort");
            });
        }
        // A mature legacy colony with no births: find a seed that permits a promotion on day 63.
        MonsterSocietyState promoted = null;
        for (int seed = 0; seed < 128 && promoted == null; seed++) {
            var candidate = MonsterSocietyState.decode(eliteFixture(seed, false));
            var old = candidate.colony(region).orElseThrow();
            check(candidate.elite(region).isEmpty(), "Schema 2 must not invent an elite");
            check(old.stock() == 120 && old.population() == 22, "Legacy population and stock preserved");
            run(candidate, 63, 32, false);
            if (candidate.elite(region).isPresent()) {
                check(candidate.colony(region).orElseThrow().population() == old.population(), "Promotion cannot create another creature");
                check(candidate.colony(region).orElseThrow().stock() == old.stock() - old.population() - ELITE_COST, "Promotion pays exactly the reserved cost");
                check(candidate.castes(region).exceptional() == 1, "Promotion occupies a guard slot");
                promoted = candidate;
            }
        }
        check(promoted != null, "Eligible mature colony can promote");
        var exhausted = MonsterSocietyState.decode(eliteFixture(42, true));
        var original = exhausted.elite(region).orElseThrow();
        check(original.alive() && exhausted.castes(region).exceptional() == 1, "Fixture has one exceptional guard");
        var fallen = run(exhausted, 63, 1, true);
        check(fallen.colony(region).orElseThrow().extinct() && fallen.livingElites() == 0, "Starvation removes the last exceptional guard");
        check(fallen.elite(region).orElseThrow().id().equals(original.id()) && fallen.elite(region).orElseThrow().fallen() == 63, "Death keeps the historical identity");
        var later = run(fallen, 90, 32, true);
        check(later.elite(region).orElseThrow().equals(fallen.elite(region).orElseThrow()), "Dead exceptional monster never respawns");
        byte[] invalid = later.encode(); invalid[invalid.length - 1] = 127;
        rejects(() -> MonsterSocietyState.decode(invalid));
    }
    private static byte[] eliteFixture(long seed, boolean starving) {
        try {
            var state = new MonsterSocietyState(seed, 0);
            var c = state.found(new Region(0, 0), Species.UNDEAD, 0);
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(starving ? 3 : 2); out.writeLong(seed); out.writeLong(62); out.writeBoolean(false); out.writeInt(1);
                out.writeInt(0); out.writeInt(0); out.writeUTF(c.species().name());
                out.writeLong(c.id().getMostSignificantBits()); out.writeLong(c.id().getLeastSignificantBits());
                out.writeLong(0); out.writeLong(62); out.writeInt(1); out.writeInt(starving ? 0 : 16);
                out.writeInt(starving ? 1 : 5); out.writeInt(0); out.writeInt(starving ? 0 : 120);
                out.writeInt(0); out.writeInt(120);
                out.writeLong(c.id().getMostSignificantBits()); out.writeLong(c.id().getLeastSignificantBits());
                out.writeInt(0); out.writeLong(0); out.writeLong(0); out.writeLong(-1); out.writeBoolean(false);
                if (starving) {
                    out.writeBoolean(true);
                    var id = java.util.UUID.nameUUIDFromBytes(("hg-elite-1:" + c.id() + ":56").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
                    out.writeUTF(EliteTrait.DEATH_WARDEN.name()); out.writeLong(56); out.writeLong(-1);
                }
            }
            return bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
    }
    public static void successionAndAlliedLogistics() {
        var west = new Region(0, 0); var east = new Region(1, 0);
        var allied = MonsterSocietyState.decode(logisticsFixture(true));
        var independent = MonsterSocietyState.decode(logisticsFixture(false));
        allied = run(allied, 7, 1, true);
        independent = run(independent, 7, 32, false);
        int transfer = allied.colony(east).orElseThrow().stock() - independent.colony(east).orElseThrow().stock();
        check(transfer == 12, "Allied surplus shipment is limited to 12 units");
        check(independent.colony(west).orElseThrow().stock() - allied.colony(west).orElseThrow().stock() == transfer, "Aid debits the actual donor");
        check(allied.summary().population() == independent.summary().population(), "Aid cannot create monsters");
        check(allied.strategy(east).orElseThrow().contacts() == 0, "Friendly transfers are not combat");
        var fast = run(MonsterSocietyState.decode(logisticsFixture(true)), 7, 32, false);
        check(Arrays.equals(allied.encode(), fast.encode()), "Aid cannot replay across budget partitions");
        MonsterSocietyState successor = null;
        for (int seed = 0; seed < 128 && successor == null; seed++) {
            var candidate = MonsterSocietyState.decode(successionFixture(seed, 56));
            var prior = candidate.elite(west).orElseThrow();
            check(!prior.alive() && candidate.eliteHistory(west).size() == 1, "Schema 3 dead predecessor migrates");
            candidate = run(candidate, 76, 7, true);
            check(candidate.eliteHistory(west).equals(java.util.List.of(prior)), "No promotion before 21-day succession delay");
            candidate = run(candidate, 77, 1, true);
            if (candidate.livingElites() == 1) {
                var history = candidate.eliteHistory(west);
                check(history.size() == 2 && history.getFirst().equals(prior), "Predecessor remains in the archive");
                check(!history.getLast().id().equals(prior.id()) && history.getLast().emerged() == 77, "Successor is a new identity");
                check(candidate.castes(west).exceptional() == 1 && candidate.colony(west).orElseThrow().population() == 22, "One existing guard promoted");
                check(Arrays.equals(candidate.encode(), MonsterSocietyState.decode(candidate.encode()).encode()), "History round-trip");
                byte[] invalid = candidate.encode(); invalid[invalid.length - 13] = 70;
                byte[] corrupt = invalid; rejects(() -> MonsterSocietyState.decode(corrupt));
                successor = candidate;
            }
        }
        check(successor != null, "A surviving colony can replace its fallen champion");
        var capped = MonsterSocietyState.decode(fullHistoryFixture());
        var history = capped.eliteHistory(west);
        check(history.size() == MAX_ELITE_GENERATIONS && capped.livingElites() == 0, "Bounded historical record");
        capped = run(capped, 140, 1, true);
        check(capped.eliteHistory(west).equals(history), "At the history cap, no further promotion or discarded identity");

    }
    private static void writeFixtureColony(java.io.DataOutputStream out, Colony c, long lastDay, int workers, int guards, int stock, int habitat, java.util.UUID faction) throws java.io.IOException {
        out.writeInt(c.region().x()); out.writeInt(c.region().z()); out.writeUTF(c.species().name());
        out.writeLong(c.id().getMostSignificantBits()); out.writeLong(c.id().getLeastSignificantBits());
        out.writeLong(0); out.writeLong(lastDay); out.writeInt(1); out.writeInt(workers); out.writeInt(guards); out.writeInt(0);
        out.writeInt(stock); out.writeInt(habitat); out.writeInt(120);
        out.writeLong(faction.getMostSignificantBits()); out.writeLong(faction.getLeastSignificantBits());
        out.writeInt(0); out.writeLong(0); out.writeLong(0); out.writeLong(-1); out.writeBoolean(false);
    }
    private static byte[] logisticsFixture(boolean allied) {
        try {
            var state = new MonsterSocietyState(77, 0);
            var a = state.found(new Region(0,0), Species.UNDEAD, 0);
            var b = state.found(new Region(1,0), Species.UNDEAD, 0);
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(3); out.writeLong(77); out.writeLong(6); out.writeBoolean(false); out.writeInt(2);
                writeFixtureColony(out,a,6,16,5,120,512,a.id()); out.writeBoolean(false);
                writeFixtureColony(out,b,6,0,8,12,0,allied ? a.id() : b.id()); out.writeBoolean(false);
            }
            return bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
    }
    private static byte[] successionFixture(long seed, long fallen) {
        try {
            var state = new MonsterSocietyState(seed, 0);
            var c = state.found(new Region(0,0), Species.UNDEAD, 0);
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(3); out.writeLong(seed); out.writeLong(62); out.writeBoolean(false); out.writeInt(1);
                writeFixtureColony(out,c,62,16,5,120,512,c.id()); out.writeBoolean(true);
                var id = java.util.UUID.nameUUIDFromBytes(("hg-elite-1:" + c.id() + ":56").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
                out.writeUTF(EliteTrait.DEATH_WARDEN.name()); out.writeLong(56); out.writeLong(fallen);
            }
            return bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
    }
    private static byte[] fullHistoryFixture() {
        try {
            var state = new MonsterSocietyState(77, 0);
            var c = state.found(new Region(0,0), Species.UNDEAD, 0);
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(4); out.writeLong(77); out.writeLong(111); out.writeBoolean(false); out.writeInt(1);
                writeFixtureColony(out,c,111,16,5,120,512,c.id()); out.writeByte(MAX_ELITE_GENERATIONS);
                for (int i = 0; i < MAX_ELITE_GENERATIONS; i++) {
                    long day = 28 + 21L * i;
                    var id = java.util.UUID.nameUUIDFromBytes(("hg-elite-1:" + c.id() + ":" + day).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
                    out.writeUTF(EliteTrait.DEATH_WARDEN.name()); out.writeLong(day); out.writeLong(day);
                }
            }
            return bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
    }
    public static void factionExpeditions() {
        var home = new Region(0, 0); var target = new Region(2, 0);
        var state = MonsterSocietyState.decode(expeditionFixture(true, false));
        check(state.travelingGuards() == 0 && state.expedition(home).isEmpty(), "Schema 4 migrates without invented expedition");
        int original = state.summary().population();
        state = run(state, 31, 1, true);
        var mission = state.expedition(home).orElseThrow();
        check(mission.kind() == MonsterExpeditions.Kind.REINFORCE && mission.status() == MonsterExpeditions.Status.OUTBOUND
                && mission.target().equals(target) && mission.due() == 33, "Actual distant ally selected with two-day travel");
        check(state.travelingGuards() == 2 && state.colony(home).orElseThrow().guards() == 6
                && state.colony(target).orElseThrow().guards() == 1, "Travelers are neither home defenders nor delivered guards");
        check(state.colony(home).orElseThrow().stock() == 87 && state.summary().population() == original, "Departure pays eight supplies and conserves population");
        var fast = MonsterSocietyState.decode(state.encode());
        state = run(state, 32, 1, true);
        check(state.expedition(home).orElseThrow().equals(mission), "Travel takes world time");
        state = run(state, 33, 1, true); fast = run(fast, 33, 32, false);
        check(Arrays.equals(state.encode(), fast.encode()), "Expedition resolution independent of scheduler budget/reload");
        check(state.expedition(home).orElseThrow().status() == MonsterExpeditions.Status.REINFORCED
                && state.expedition(home).orElseThrow().id().equals(mission.id()) && state.travelingGuards() == 0
                && state.colony(target).orElseThrow().guards() == 3 && state.summary().population() == original, "Same guards arrive once");
        check(state.advance(33, 32) == 0, "Completed delivery is not replayed");

        var failed = run(MonsterSocietyState.decode(expeditionFixture(true, true)), 31, 1, true);
        check(failed.colony(target).orElseThrow().extinct(), "Destination dies while group is traveling");
        failed = run(failed, 33, 1, true);
        check(failed.expedition(home).orElseThrow().status() == MonsterExpeditions.Status.RETURNING
                && failed.expedition(home).orElseThrow().observation() == MonsterExpeditions.Observation.EXTINCT
                && failed.travelingGuards() == 2, "Unavailable destination sends the actual group home");
        int survivors = failed.summary().population();
        failed = run(failed, 35, 1, true);
        check(failed.expedition(home).orElseThrow().status() == MonsterExpeditions.Status.ABORTED
                && failed.travelingGuards() == 0 && failed.colony(home).orElseThrow().guards() == 8
                && failed.summary().population() == survivors, "Aborted reinforcement returns without resurrecting target");

        var scout = run(MonsterSocietyState.decode(expeditionFixture(false, false)), 31, 1, true);
        var scouting = scout.expedition(home).orElseThrow();
        check(scouting.kind() == MonsterExpeditions.Kind.SCOUT && scouting.observation() == MonsterExpeditions.Observation.UNKNOWN
                && scouting.due() == 32 && scout.travelingGuards() == 2, "Independent colony is not eligible for allied aid");
        scout = run(scout, 32, 1, true);
        check(scout.expedition(home).orElseThrow().status() == MonsterExpeditions.Status.RETURNING
                && scout.expedition(home).orElseThrow().observation() == MonsterExpeditions.Observation.EMPTY, "Scouting records an observation only on arrival");
        scout = run(scout, 33, 1, true);
        check(scout.expedition(home).orElseThrow().status() == MonsterExpeditions.Status.SCOUTED && scout.travelingGuards() == 0
                && scout.colony(home).orElseThrow().guards() == 8, "Scouts return to the existing roster");
        byte[] invalid = scout.encode(); invalid[invalid.length - 1] = 127;
        rejects(() -> MonsterSocietyState.decode(invalid));
    }
    private static byte[] expeditionFixture(boolean allied, boolean starving) {
        try {
            var state = new MonsterSocietyState(77, 0);
            var a = state.found(new Region(0,0), Species.UNDEAD, 0);
            var b = state.found(new Region(2,0), Species.UNDEAD, 0);
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(4); out.writeLong(77); out.writeLong(30); out.writeBoolean(false); out.writeInt(2);
                writeFixtureColony(out,a,30,16,8,120,512,a.id()); out.writeByte(0);
                writeFixtureColony(out,b,30,starving ? 0 : 8,1,starving ? 0 : 50,starving ? 0 : 512,allied ? a.id() : b.id()); out.writeByte(0);
            }
            return bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
    }
    public static void main(String[] args) {
        ecologyAndPersistence(); speciesAndValidation(); futureFounderAndCap(); neighboringFactionsAndMigration(); exceptionalMonstersAndCastes(); successionAndAlliedLogistics(); factionExpeditions();
        System.out.println("PASS: ecology, lineage, border conflict, deterministic interrupted checkpoints, species limits, migration, malformed saves, clock, region cap, exceptional emergence/death, castes, succession, allied logistics and faction expeditions");
    }
}
