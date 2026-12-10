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
    private static int indexOf(byte[] bytes,byte[] pattern) {
        outer: for (int i=0;i<=bytes.length-pattern.length;i++) {
            for (int j=0;j<pattern.length;j++) if (bytes[i+j]!=pattern[j]) continue outer;
            return i;
        }
        throw new AssertionError("Expected encoded field not found");
    }
    private static byte[] uuidBytes(java.util.UUID id) { return java.nio.ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array(); }
    private static void corruptUuid(byte[] bytes,java.util.UUID id) { bytes[indexOf(bytes,uuidBytes(id))] ^= 1; }
    private static void corruptEliteDay(byte[] bytes,Elite elite,boolean fallen,long value) {
        int index = indexOf(bytes,uuidBytes(elite.id()))+16;
        try (var in = new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes,index,bytes.length-index))) {
            in.readUTF(); int dayOffset = bytes.length-in.available()+(fallen ? Long.BYTES : 0);
            java.nio.ByteBuffer.wrap(bytes).putLong(dayOffset,value);
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
    }
    private static int firstAlertOffset(byte[] bytes) {
        try (var in = new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes))) {
            in.readInt(); in.readLong(); in.readLong(); if (in.readBoolean()) { in.readInt(); in.readInt(); }
            if (in.readInt()<1) throw new AssertionError("No colony to corrupt");
            in.readInt(); in.readInt(); in.readUTF();
            in.skipNBytes(16+8+8+7*4+16); return bytes.length-in.available();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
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
        byte[] bytes = advanced.encode(); byte[] future = bytes.clone(); future[3] = 13;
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
        byte[] invalid = migrated.encode(); invalid[firstAlertOffset(invalid)] = 127; // explicit alert field, independent of appended ledgers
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
        byte[] invalid = later.encode(); corruptEliteDay(invalid,original,true,9999);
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
                byte[] invalid = candidate.encode(); corruptEliteDay(invalid,history.getLast(),false,70);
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
        out.writeLong(0); out.writeLong(lastDay); out.writeInt(c.leaders()); out.writeInt(workers); out.writeInt(guards); out.writeInt(0);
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
        byte[] invalid = scout.encode(); corruptUuid(invalid,scouting.id());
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
    public static void organizedRaids() {
        var home = new Region(0, 0); var east = new Region(1, 0); var west = new Region(-1, 0);
        var state = MonsterSocietyState.decode(raidFixture(1, 1, 4, false, false));
        state = run(state, 33, 1, true);
        var scout = state.expedition(home).orElseThrow();
        check(scout.kind() == MonsterExpeditions.Kind.SCOUT && scout.status() == MonsterExpeditions.Status.SCOUTED
                && scout.target().equals(east) && scout.observation() == MonsterExpeditions.Observation.RIVAL, "Actual rival scouting precedes a raid");
        state = run(state, 44, 7, true);
        int before = state.summary().population(), guardBefore = state.colony(home).orElseThrow().guards();
        state = run(state, 45, 1, true);
        var departure = state.expedition(home).orElseThrow();
        check(departure.kind() == MonsterExpeditions.Kind.RAID && departure.status() == MonsterExpeditions.Status.OUTBOUND
                && departure.intelDay() == scout.observedDay() && departure.due() == 46, "Raid consumes fresh scout intelligence");
        check(state.colony(home).orElseThrow().guards() == guardBefore - 4 && state.travelingGuards() == 4
                && state.summary().population() == before, "Four existing guards depart; home defense decreases without duplicate population");
        var fast = MonsterSocietyState.decode(state.encode());
        state.advance(46, 1);
        check(state.expedition(home).orElseThrow().status() == MonsterExpeditions.Status.ENGAGING
                && state.travelingGuards() == 4, "East target must commit its own daily roster before combat");
        state = MonsterSocietyState.decode(state.encode());
        state.advance(46, 1);
        var outcome = state.expedition(home).orElseThrow();
        check(outcome.raidOutcome() == MonsterExpeditions.RaidOutcome.DISRUPTED && outcome.attackerLosses() == 1
                && outcome.defenderLosses() == 2 && outcome.stockDisrupted() == 6 && state.travelingGuards() == 3,
                "Weak defenders can be defeated at actual bounded cost");
        state = run(state, 47, 1, true); fast = run(fast, 47, 32, false);
        check(Arrays.equals(state.encode(), fast.encode()), "Interrupted engagement and return cannot replay damage");
        check(state.summary().population() == before - outcome.attackerLosses() - outcome.defenderLosses()
                && state.travelingGuards() == 0 && state.colony(home).orElseThrow().guards() == guardBefore - outcome.attackerLosses(), "Only survivors return");
        var completed = state.lastRaid(home).orElseThrow();
        check(completed.equals(state.expedition(home).orElseThrow()) && completed.status() == MonsterExpeditions.Status.RAIDED, "Completed operation archived");
        var retained = run(state, 50, 1, true);
        check(retained.lastRaid(home).orElseThrow().equals(completed), "Archive survives later days and reloads");
        byte[] invalid = retained.encode(); corruptUuid(invalid,completed.id());
        rejects(() -> MonsterSocietyState.decode(invalid));

        var strong = run(MonsterSocietyState.decode(raidFixture(1, 1, 16, false, false)), 45, 32, false);
        int strongBefore = strong.summary().population();
        strong = run(strong, 47, 1, true);
        var repelled = strong.lastRaid(home).orElseThrow();
        check(repelled.raidOutcome() == MonsterExpeditions.RaidOutcome.REPELLED && repelled.attackerLosses() == 2
                && repelled.stockDisrupted() == 0 && strong.summary().population() == strongBefore - 2, "Strong defenders force retreat without destroyed stock");

        var reverse = run(MonsterSocietyState.decode(raidFixture(4, -1, 4, false, false)), 45, 32, false);
        reverse.advance(46, 1); // western target commits first
        var priorTarget = reverse.colony(west).orElseThrow();
        reverse.advance(46, 1); // home resolves the raid immediately against the updated target
        var western = reverse.expedition(home).orElseThrow();
        check((western.status() == MonsterExpeditions.Status.RETURNING && western.raidOutcome() == MonsterExpeditions.RaidOutcome.DISRUPTED)
                        || (western.status() == MonsterExpeditions.Status.OCCUPYING && western.raidOutcome() == MonsterExpeditions.RaidOutcome.CONQUERED),
                "Earlier-coordinate target can also be attacked or occupied after losing every defender");
        var damaged = reverse.colony(west).orElseThrow();
        check(priorTarget.stock() - damaged.stock() == western.stockDisrupted()
                && priorTarget.guards() - damaged.guards() == western.defenderLosses(), "Exact defender stock and guard debit");

        var stale = MonsterSocietyState.decode(raidFixture(1, 1, 0, true, false));
        check(stale.expedition(home).orElseThrow().observation() == MonsterExpeditions.Observation.RIVAL && stale.lastRaid(home).isEmpty(), "Legacy schema-5 scouting survives without invented raid history");
        stale = run(stale, 47, 1, true);
        var cancelled = stale.lastRaid(home).orElseThrow();
        check(cancelled.status() == MonsterExpeditions.Status.ABORTED && cancelled.raidOutcome() == MonsterExpeditions.RaidOutcome.CANCELLED
                && cancelled.observation() == MonsterExpeditions.Observation.EXTINCT && cancelled.attackerLosses() == 0 && stale.travelingGuards() == 0,
                "Stale intelligence causes an aborted mission and safe return, not fictitious victory");

        boolean eliteFell = false;
        for (int seed = 0; seed < 32 && !eliteFell; seed++) {
            var guard = run(MonsterSocietyState.decode(raidFixture(seed, 1, 1, true, true)), 47, 1, true);
            var report = guard.lastRaid(home).orElseGet(() -> guard.expedition(home).orElseThrow());
            if (report.defenderLosses() == 1) {
                var champion = guard.elite(east).orElseThrow();
                check(!champion.alive() && champion.fallen() == 46 && guard.castes(east).exceptional() == 0, "Raid casualty preserves actual exceptional death identity");
                eliteFell = true;
            }
        }
        check(eliteFell, "An exceptional defender may fall during a real abstract raid");
    }
    private static byte[] raidFixture(long seed, int targetX, int guards, boolean priorScout, boolean elite) {
        try {
            var state = new MonsterSocietyState(seed, 0);
            var a = state.found(new Region(0,0), Species.UNDEAD, 0);
            var b = state.found(new Region(targetX,0), Species.DEMON, 0);
            long day = priorScout ? 44 : 30;
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(5); out.writeLong(seed); out.writeLong(day); out.writeBoolean(false); out.writeInt(2);
                if (targetX < 0) writeRaidTarget(out, b, day, guards, elite);
                writeFixtureColony(out,a,day,24,16,240,512,a.id()); out.writeByte(0);
                if (targetX > 0) writeRaidTarget(out, b, day, guards, elite);
                out.writeInt(priorScout ? 1 : 0);
                if (priorScout) {
                    out.writeInt(0); out.writeInt(0); out.writeInt(targetX); out.writeInt(0);
                    var id = java.util.UUID.nameUUIDFromBytes(("hg-expedition-1:" + a.id() + ":" + targetX + ":0:SCOUT:31").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
                    out.writeUTF("SCOUT"); out.writeUTF("SCOUTED"); out.writeLong(31); out.writeLong(33); out.writeUTF("RIVAL"); out.writeLong(32);
                }
            }
            return bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
    }
    private static void writeRaidTarget(java.io.DataOutputStream out, Colony c, long day, int guards, boolean elite) throws java.io.IOException {
        if (guards == 0) c = new Colony(c.id(),c.region(),c.species(),c.founded(),c.lastDay(),0,0,0,0,0,0,0);
        writeFixtureColony(out,c,day,guards == 0 ? 0 : 12,guards,guards == 0 ? 0 : 240,guards == 0 ? 0 : 384,c.id());
        out.writeByte(elite ? 1 : 0);
        if (elite) {
            var id = java.util.UUID.nameUUIDFromBytes(("hg-elite-1:" + c.id() + ":28").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
            out.writeUTF(EliteTrait.ABYSSAL_VANGUARD.name()); out.writeLong(28); out.writeLong(-1);
        }
    }
    public static void autonomousDiplomacy() {
        Region west = new Region(0,0), east = new Region(1,0);
        var state = new MonsterSocietyState(0, 0);
        var a = state.found(west, Species.GOBLIN, 0);
        var b = state.found(east, Species.ORC, 0);
        var distant = state.found(new Region(100,100), Species.ORC, 0);
        var copy = MonsterSocietyState.decode(state.encode());
        state = run(state, 35, 32, false);
        var treaty = state.relation(a.id(), b.id()).orElseThrow();
        check(treaty.stance() == MonsterDiplomacy.Stance.COOPERATIVE && treaty.meetings() == 5, "Peaceful meetings rebuild trust after the slower maturing tribe's initial shortage");
        check(state.relation(b.id(),a.id()).orElseThrow().equals(treaty) && state.relation(a.id(),distant.id()).isEmpty(), "Symmetric local relations, not global alliances");
        check(!state.strategy(west).orElseThrow().faction().equals(state.strategy(east).orElseThrow().faction()), "Cooperation does not merge independent factions");
        state = run(state, 70, 32, false); copy = run(copy, 70, 1, true);
        check(Arrays.equals(state.encode(),copy.encode()), "Diplomacy is deterministic across interrupted work");
        // The new species maturation costs delay early surplus; a real subsequent shortage requests conserved aid.
        var needingAid = state.colony(west).orElseThrow();
        state.adjustExpeditionRoster(west,0,-Math.max(0,needingAid.stock()-needingAid.population()));
        state = run(state,77,32,false);
        check(state.relation(a.id(), b.id()).orElseThrow().suppliesShared() > 0, "Cooperative cross-faction aid transfers actual resources");
        check(state.strategy(west).orElseThrow().contacts() == 0 && state.lastRaid(west).isEmpty(), "Cooperating factions do not fight each other");
        var scarce = MonsterSocietyState.decode(diplomacyFixture(false));
        var scarceA = scarce.colony(west).orElseThrow(); var scarceB = scarce.colony(east).orElseThrow();
        check(scarce.factionRelations() == 0, "Old schema migrates without invented treaty");
        scarce = run(scarce, 14, 1, true);
        check(scarce.relation(scarceA.id(),scarceB.id()).orElseThrow().stance() == MonsterDiplomacy.Stance.WARY, "Repeated scarcity causes tension");
        check(scarce.strategy(west).orElseThrow().contacts() == 0, "Tension is not immediate combat");
        scarce = run(scarce, 21, 1, true);
        check(scarce.relation(scarceA.id(),scarceB.id()).orElseThrow().stance() == MonsterDiplomacy.Stance.HOSTILE, "Sustained scarcity creates hostility");
        check(scarce.strategy(west).orElseThrow().losses() + scarce.strategy(east).orElseThrow().losses() == 1, "Hostile armed border encounter consumes actual guard");
        var four = MonsterSocietyState.decode(diplomacyFixture(true));
        var f1 = four.colony(west).orElseThrow(); var f2 = four.colony(east).orElseThrow();
        four = run(four, 7, 1, true);
        check(four.factionRelations() == 1 && four.relation(f1.id(),f2.id()).orElseThrow().meetings() == 1, "Multiple shared borders cannot multiply diplomatic meetings");
        var supply = MonsterSocietyState.decode(diplomacyFixture(false));
        var donor = supply.colony(west).orElseThrow(); var recipient = supply.colony(east).orElseThrow();
        supply.adjustExpeditionRoster(west,0,100);
        donor = supply.colony(west).orElseThrow();
        int moved = supply.shareSupplies(donor,recipient);
        check(moved == 12 && supply.colony(west).orElseThrow().stock() == donor.stock()-moved
                && supply.colony(east).orElseThrow().stock() == recipient.stock()+moved, "Cross-species compatible food transfer is conserved");
        byte[] invalid = state.encode();
        var relationKey = java.nio.ByteBuffer.allocate(32).putLong(treaty.first().getMostSignificantBits()).putLong(treaty.first().getLeastSignificantBits())
                .putLong(treaty.second().getMostSignificantBits()).putLong(treaty.second().getLeastSignificantBits()).array();
        java.nio.ByteBuffer.wrap(invalid).putInt(indexOf(invalid,relationKey)+32,127);
        rejects(() -> MonsterSocietyState.decode(invalid));
    }
    private static byte[] diplomacyFixture(boolean four) {
        try {
            var state = new MonsterSocietyState(0,0);
            var a = state.found(new Region(0,0),Species.GOBLIN,0);
            var b = state.found(new Region(1,0),Species.ORC,0);
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(6); out.writeLong(0); out.writeLong(0); out.writeBoolean(false); out.writeInt(four ? 4 : 2);
                writeFixtureColony(out,a,0,8,15,24,512,a.id()); out.writeByte(0);
                if (four) {
                    var child = state.found(new Region(0,1),Species.GOBLIN,0);
                    writeFixtureColony(out,child,0,8,15,24,512,a.id()); out.writeByte(0);
                }
                writeFixtureColony(out,b,0,6,17,24,512,b.id()); out.writeByte(0);
                if (four) {
                    var child = state.found(new Region(1,1),Species.ORC,0);
                    writeFixtureColony(out,child,0,6,17,24,512,b.id()); out.writeByte(0);
                }
                out.writeInt(0); out.writeInt(0);
            }
            return bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
    }
    public static void physicalGuardLeases() {
        Region home = new Region(0,0);
        var state = new MonsterSocietyState(17,0);
        state.found(home, Species.ORC,0);
        int population = state.summary().population();
        var lease = state.reservePresence(home).orElseThrow();
        check(state.physicalGuards() == 1 && state.colony(home).orElseThrow().guards() == 1, "Projection reserves one real guard");
        check(state.summary().population() == population && state.reservePresence(home).isEmpty(), "No extra population or duplicate lease");
        check(state.observePresence(home,lease.id(),12,12) && !state.observePresence(home,lease.id(),12,12), "A verified guard is reported once");
        var restored = MonsterSocietyState.decode(state.encode());
        check(restored.knownSightings().size() == 1 && restored.knownSightings().getFirst().outcome() == MonsterPresences.SeenOutcome.ACTIVE, "Only actual observed guards are reported");
        check(restored.presence(home).orElseThrow().equals(lease), "Active lease survives checkpoint");
        check(!restored.settlePresence(home,java.util.UUID.randomUUID(),true), "Wrong identity cannot release a guard");
        check(restored.recoverPresences() == 1 && restored.recoverPresences() == 0, "Restart returns unsaved representatives exactly once");
        check(restored.colony(home).orElseThrow().guards() == 2 && restored.summary().population() == population, "Return restores only the reserved slot");
        check(restored.knownSightings().getFirst().outcome() == MonsterPresences.SeenOutcome.RETURNED, "Restart closes the observed projection, not the colony");
        var next = restored.reservePresence(home).orElseThrow();
        check(next.serial() > lease.serial() && !next.id().equals(lease.id()), "Stale projection identity cannot be reused");
        check(!restored.settlePresence(home,lease.id(),false), "Old death cannot remove a new guard");
        check(restored.observePresence(home,next.id(),12,13), "A distinct physical guard can be observed");
        check(restored.settlePresence(home,next.id(),false) && !restored.settlePresence(home,next.id(),false), "One observed death settles once");
        check(restored.physicalGuards() == 0 && restored.summary().population() == population - 1
                && restored.strategy(home).orElseThrow().alert() == 12, "Death debits the population and raises alert");
        var again = MonsterSocietyState.decode(restored.encode());
        check(again.summary().population() == population - 1 && again.recoverPresences() == 0, "Saved death is not resurrected");
        var report = again.knownSightings().getFirst();
        check(report.sightings() == 2 && report.defeats() == 1 && report.outcome() == MonsterPresences.SeenOutcome.DEFEATED, "Observed defeat history is independent from unseen colony strength");
        // All projected guards remain excluded from the ecological roster while time advances.
        var grown = new MonsterSocietyState(0,0);
        grown.found(home,Species.INSECTOID,0);
        var held = grown.reservePresence(home).orElseThrow();
        var copy = MonsterSocietyState.decode(grown.encode());
        grown = run(grown,120,32,false); copy = run(copy,120,1,true);
        check(Arrays.equals(grown.encode(),copy.encode()), "Active projections conserve deterministic ecology and reserved capacity");
        check(grown.presence(home).orElseThrow().equals(held), "Abstract battles cannot kill or replace an active physical guard");
        for (var c : grown.colonies()) check(c.population() + grown.reservedGuardSlots(c.region()) <= c.species().capacity, "Returning guards retain capacity");
        int before = grown.summary().population();
        check(grown.settlePresence(home,held.id(),true) && grown.summary().population() == before, "Surviving guard returns without duplication");
        var cap = new MonsterSocietyState(2,0);
        for (int i=0;i<MonsterPresences.MAX_ACTIVE+1;i++) cap.found(new Region(i,0),Species.UNDEAD,0);
        for (int i=0;i<MonsterPresences.MAX_ACTIVE;i++) check(cap.reservePresence(new Region(i,0)).isPresent(), "Projection capacity");
        check(cap.reservePresence(new Region(MonsterPresences.MAX_ACTIVE,0)).isEmpty(), "World-wide projection cap");
        check(MonsterSocietyState.decode(cap.encode()).physicalGuards() == MonsterPresences.MAX_ACTIVE, "Maximum active leases round-trip");
        byte[] invalid = cap.encode(); corruptUuid(invalid,cap.presence(home).orElseThrow().id());
        rejects(() -> MonsterSocietyState.decode(invalid));
        check(MonsterPresences.profile(Species.ORC,MonsterPresences.Role.DEFENDER).health() > MonsterPresences.profile(Species.GOBLIN,MonsterPresences.Role.SCOUT).health(), "Species and roles affect provisional physical capabilities");
    }
    public static void longRunBoundedEcology() {
        var state = new MonsterSocietyState(123,0);
        for (int i=0;i<MAX_COLONIES;i++) state.found(new Region(i%32,i/32),Species.values()[i%Species.values().length],0);
        for (int i=0;i<MonsterPresences.MAX_ACTIVE;i++) state.reservePresence(new Region(i,0)).orElseThrow();
        var other = MonsterSocietyState.decode(state.encode());
        for (long day=30;day<=360;day+=30) {
            state = run(state,day,32,false);
            other = run(other,day,17,false);
            other = MonsterSocietyState.decode(other.encode());
            check(Arrays.equals(state.encode(),other.encode()), "Bounded long-run resume changed outcomes");
        }
        check(state.summary().colonies() == MAX_COLONIES && state.physicalGuards() == MonsterPresences.MAX_ACTIVE, "Long-run caps and reservations");
        for (var c : state.colonies()) check(c.population()+state.reservedGuardSlots(c.region()) <= c.species().capacity, "Long-run capacity");
        check(state.encode().length < MAX_BYTES, "Long-run checkpoint bound");
        System.out.println("360-day stress: " + state.summary().colonies() + " region records, " + state.summary().population() + " population, " + state.encode().length + " checkpoint bytes");
    }
    public static void main(String[] args) {
        ecologyAndPersistence(); speciesAndValidation(); futureFounderAndCap(); neighboringFactionsAndMigration(); exceptionalMonstersAndCastes(); successionAndAlliedLogistics(); factionExpeditions(); organizedRaids(); autonomousDiplomacy(); physicalGuardLeases(); longRunBoundedEcology();
        System.out.println("PASS: ecology, lineage, border conflict, deterministic interrupted checkpoints, species limits, migration, malformed saves, clock, region cap, exceptional emergence/death, castes, succession, allied logistics faction expeditions organized raids autonomous diplomacy and physical guard leases");
    }
}
