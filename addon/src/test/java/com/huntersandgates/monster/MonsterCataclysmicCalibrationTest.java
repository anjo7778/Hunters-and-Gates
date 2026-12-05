package com.huntersandgates.monster;

import com.huntersandgates.test.MonsterDifficultyFixture;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.monster.MonsterDifficultyPolicy.Mode.*;
import static com.huntersandgates.monster.MonsterSocietyState.Species.*;
import static org.junit.jupiter.api.Assertions.*;

/** Paired original-kernel fixtures, not a new simulation or a claim about live encounter balance. */
final class MonsterCataclysmicCalibrationTest {
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(0, 0);

    private static MonsterSocietyState selected(MonsterSocietyState original, MonsterDifficultyPolicy.Mode mode) {
        var state = MonsterSocietyState.decode(original.encode());
        assertTrue(state.selectDifficulty(state.difficulty().revision(), mode, state.completedDay()));
        return state;
    }
    private static void day(MonsterSocietyState state, long target) { MonsterDifficultyFixture.advance(state, target, false); }

    @Test void theSecondDevelopmentOpportunityPaysAgainAndDoesNotAdvanceAnyOtherOwner() {
        var original = MonsterDifficultyFixture.historical(4, UNDEAD, HOME, 62, 16, 4, 120, 0, 0);
        var natural = selected(original, NATURAL_DYNAMIC); var cataclysmic = selected(original, CATACLYSMIC_V1);
        day(natural, 63); day(cataclysmic, 63);
        var first = natural.colony(HOME).orElseThrow(); var second = cataclysmic.colony(HOME).orElseThrow();
        assertEquals(3, first.development()); assertEquals(6, second.development());
        assertEquals(2, first.stock() - second.stock());
        assertEquals(first.id(), second.id()); assertEquals(first.population(), second.population());
        assertEquals(first.habitat(), second.habitat()); assertEquals(63, cataclysmic.completedDay());
        assertEquals(0, cataclysmic.evolution().size()); assertTrue(cataclysmic.expedition(HOME).isEmpty());
        byte[] once = cataclysmic.encode(); assertEquals(0, cataclysmic.advance(63, MonsterSocietyState.MAX_VISITS, true));
        assertArrayEquals(once, cataclysmic.encode());
        assertTrue(cataclysmic.selectDifficulty(1, NATURAL_DYNAMIC, 63)); day(cataclysmic, 64);
        assertEquals(9, cataclysmic.colony(HOME).orElseThrow().development(), "Switching profiles changes only the next ordinary paid day");
    }

    @Test void scarceSurplusAndCompletedDevelopmentCannotPayForASecondOpportunity() {
        boolean observed = false;
        for (int stock = 0; stock <= 80 && !observed; stock++) {
            var original = MonsterDifficultyFixture.historical(4, UNDEAD, HOME, 62, 16, 4, stock, 0, 0);
            var staticWorld = selected(original, STATIC); day(staticWorld, 63);
            var fed = staticWorld.colony(HOME).orElseThrow();
            if (fed.population() != original.summary().population() || fed.stock() != fed.population() + 2) continue;
            var natural = selected(original, NATURAL_DYNAMIC); var cataclysmic = selected(original, CATACLYSMIC_V1);
            day(natural, 63); day(cataclysmic, 63);
            assertEquals(natural.colony(HOME), cataclysmic.colony(HOME));
            assertEquals(3, cataclysmic.colony(HOME).orElseThrow().development()); observed = true;
        }
        assertTrue(observed, "The original daily producer must expose a real one-opportunity surplus boundary");
        var capped = MonsterDifficultyFixture.historical(4, UNDEAD, HOME, 61, 16, 4, 120, 0, 119);
        var natural = selected(capped, NATURAL_DYNAMIC); var cataclysmic = selected(capped, CATACLYSMIC_V1);
        day(natural, 62); day(cataclysmic, 62);
        assertEquals(natural.colony(HOME), cataclysmic.colony(HOME));
        assertEquals(120, cataclysmic.colony(HOME).orElseThrow().development());
    }

    @Test void eligibleEliteFrequencyChangesButEveryActualAdmissionKeepsTheOriginalAgeGuardAndCost() {
        int naturalCount = 0, cataclysmicCount = 0;
        for (int seed = 0; seed < 256; seed++) {
            var original = MonsterDifficultyFixture.historical(seed, UNDEAD, HOME, 62, 16, 5, 120, 0, 120);
            var natural = selected(original, NATURAL_DYNAMIC); var cataclysmic = selected(original, CATACLYSMIC_V1);
            var staticWorld = selected(original, STATIC);
            day(natural, 63); day(cataclysmic, 63); day(staticWorld, 63);
            boolean normalElite = natural.elite(HOME).isPresent(), dangerousElite = cataclysmic.elite(HOME).isPresent();
            naturalCount += normalElite ? 1 : 0; cataclysmicCount += dangerousElite ? 1 : 0;
            assertFalse(normalElite && !dangerousElite);
            assertEquals(original.summary().population(), cataclysmic.summary().population());
            assertEquals(dangerousElite ? MonsterSocietyState.ELITE_COST : 0,
                    staticWorld.colony(HOME).orElseThrow().stock() - cataclysmic.colony(HOME).orElseThrow().stock());
            if (dangerousElite) {
                var elite = cataclysmic.elite(HOME).orElseThrow();
                assertEquals(63, elite.emerged()); assertEquals(MonsterSocietyState.eliteTrait(UNDEAD), elite.trait());
                if (normalElite) assertEquals(natural.elite(HOME), cataclysmic.elite(HOME));
            }
            assertArrayEquals(cataclysmic.encode(), MonsterSocietyState.decode(cataclysmic.encode()).encode());
        }
        assertTrue(naturalCount > 0 && cataclysmicCount > naturalCount);
        var young = selected(MonsterDifficultyFixture.historical(4, UNDEAD, HOME, 20, 16, 5, 120, 0, 120), CATACLYSMIC_V1);
        day(young, 21); assertTrue(young.elite(HOME).isEmpty());
        System.out.println("HG_CATACLYSMIC_ELITE_CALIBRATION seeds=256 natural=" + naturalCount + " cataclysmic=" + cataclysmicCount);
    }

    @Test void profileBoundedAdvancementAndReopenedPartialCursorsProduceExactlyTheSameWorld() {
        var original = new MonsterSocietyState(107, 0); original.found(HOME, GOBLIN, 0);
        var whole = selected(original, CATACLYSMIC_V1); var partial = MonsterSocietyState.decode(whole.encode());
        day(whole, 180);
        int visits = 0;
        while (partial.completedDay() < 180) {
            assertTrue(++visits < 20_000); assertEquals(1, partial.advance(180, 1, false));
            partial = MonsterSocietyState.decode(partial.encode());
        }
        assertArrayEquals(whole.encode(), partial.encode());
        var frozen = partial.encode(); assertEquals(0, partial.advance(180, 1, true)); assertArrayEquals(frozen, partial.encode());
    }

    @Test void pairedYearCalibrationRetainsResourceAndPopulationBoundsAcrossAllOriginalSpecies() {
        System.out.println("HG_CATACLYSMIC_YEAR_CALIBRATION species,seeds,natural_stage3_count,cataclysmic_stage3_count,natural_stage3_days,cataclysmic_stage3_days,natural_pop,cataclysmic_pop,natural_colonies,cataclysmic_colonies,natural_elites,cataclysmic_elites");
        System.out.println("HG_CATACLYSMIC_YEAR_SEED species,seed,natural_stage3_day,cataclysmic_stage3_day,natural_pop,cataclysmic_pop,natural_colonies,cataclysmic_colonies,natural_elites,cataclysmic_elites;366=stage_not_reached");
        for (var species : MonsterSocietyState.Species.values()) {
            long[] totals = new long[10];
            for (int seed = 0; seed < 16; seed++) {
                var original = new MonsterSocietyState(seed, 0); original.found(HOME, species, 0);
                var worlds = new MonsterSocietyState[]{selected(original, NATURAL_DYNAMIC), selected(original, CATACLYSMIC_V1)};
                int[] stageDay = {366, 366};
                for (int day = 1; day <= 365; day++) for (int mode = 0; mode < worlds.length; mode++) {
                    day(worlds[mode], day);
                    assertTrue(worlds[mode].colonies().size() <= MonsterSocietyState.MAX_COLONIES);
                    if (stageDay[mode] == 366 && worlds[mode].colony(HOME).orElseThrow().stage() == 3) stageDay[mode] = day;
                    for (var colony : worlds[mode].colonies()) {
                        assertTrue(colony.stock() >= 0 && colony.stock() <= species.stockCapacity());
                        assertTrue(colony.habitat() >= 0 && colony.habitat() <= species.habitatCapacity());
                        assertTrue(colony.population() >= 0 && colony.population() <= species.capacity);
                    }
                    if (day % 31 == 0) worlds[mode] = MonsterSocietyState.decode(worlds[mode].encode());
                }
                for (int mode = 0; mode < worlds.length; mode++) {
                    if (stageDay[mode] <= 365) { totals[mode]++; totals[2 + mode] += stageDay[mode]; }
                    totals[4 + mode] += worlds[mode].summary().population();
                    totals[6 + mode] += worlds[mode].colonies().size();
                    totals[8 + mode] += worlds[mode].livingElites();
                }
                System.out.println("HG_CATACLYSMIC_YEAR_SEED " + species + "," + seed + ","
                        + Arrays.toString(new long[]{stageDay[0], stageDay[1], worlds[0].summary().population(), worlds[1].summary().population(),
                            worlds[0].colonies().size(), worlds[1].colonies().size(), worlds[0].livingElites(), worlds[1].livingElites()}));
            }
            System.out.println("HG_CATACLYSMIC_YEAR_CALIBRATION " + species + ",16," + Arrays.toString(totals));
        }
    }
}
