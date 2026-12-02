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
        byte[] bytes = advanced.encode(); byte[] future = bytes.clone(); future[3] = 2;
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
    public static void main(String[] args) {
        ecologyAndPersistence(); speciesAndValidation(); futureFounderAndCap();
        System.out.println("PASS: ecology, deterministic interrupted checkpoints, species limits, malformed saves, clock and region cap");
    }
}
