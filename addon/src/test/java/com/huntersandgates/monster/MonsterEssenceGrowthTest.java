package com.huntersandgates.monster;

import com.huntersandgates.society.EvolutionProgress;
import com.huntersandgates.test.ExceptionalObjectiveFixture;
import com.huntersandgates.test.MonsterDifficultyFixture;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.monster.MonsterSocietyState.*;
import static org.junit.jupiter.api.Assertions.*;

/** Original per-day ecology transactions; historical fixtures are disclosed component prerequisites. */
final class MonsterEssenceGrowthTest {
    private static final Region HOME = new Region(0, 0);
    private record Actor(MonsterSocietyState state, UUID id, MonsterPresences.Lease lease) {}

    private static MonsterSocietyState founded(long seed, Species species) {
        var state = new MonsterSocietyState(seed, 0); state.found(HOME, species, 0); return state;
    }
    private static Actor observe(MonsterSocietyState state, boolean release) {
        var lease = state.reservePresence(HOME).orElseThrow();
        var id = state.presenceVitals(HOME).orElseThrow().individualId();
        assertTrue(state.evolution().observe(state, lease, id, true));
        if (release) assertTrue(state.settlePresence(HOME, lease.id(), true));
        return new Actor(state, id, lease);
    }
    private static Actor mature() { return observe(ExceptionalObjectiveFixture.mature(4, HOME), true); }
    private static void enabled(MonsterSocietyState state, boolean value) {
        assertTrue(state.selectEssenceGrowth(state.essenceGrowth().policy().revision(), value, state.completedDay()));
    }
    private static void advance(MonsterSocietyState state, long day, boolean growth) {
        MonsterDifficultyFixture.advance(state, day, growth);
    }
    private static BigInteger earned(MonsterSocietyState state, UUID id) {
        var progress = state.evolution().individual(id).orElseThrow().progress();
        return EvolutionProgress.cumulativeCost(progress.level()).add(progress.xp());
    }
    private static CompoundTag owner(byte[] bytes) {
        var tag = new CompoundTag(); tag.putInt("schema", 1); tag.putByteArray("state", bytes); return tag;
    }

    @Test void absenceAndNoOpSelectionKeepOriginalNativeBytesAndRequireACompleteDay() {
        var state = founded(4, Species.UNDEAD); byte[] untouched = state.encode();
        assertFalse(state.selectEssenceGrowth(0, false, 0)); assertArrayEquals(untouched, state.encode());
        assertEquals(10, ByteBuffer.wrap(untouched).getInt());
        assertThrows(IllegalArgumentException.class, () -> state.selectEssenceGrowth(1, true, 0));
        assertThrows(IllegalArgumentException.class, () -> state.selectEssenceGrowth(0, true, 1));
        assertArrayEquals(untouched, state.encode()); enabled(state, true);
        byte[] adopted = state.encode(); assertEquals(14, ByteBuffer.wrap(adopted).getInt());
        assertEquals(new MonsterEssenceGrowth.Policy(1, true, 0, 0), state.essenceGrowth().policy());
        assertFalse(state.selectEssenceGrowth(1, true, 0)); assertArrayEquals(adopted, state.encode());
        assertEquals(1, state.advance(1, 1, true)); assertTrue(state.summary().pending());
        byte[] partial = state.encode();
        assertThrows(IllegalArgumentException.class, () -> state.selectEssenceGrowth(1, false, 1));
        assertArrayEquals(partial, state.encode()); advance(state, 1, true); enabled(state, false);
        assertEquals(new MonsterEssenceGrowth.Policy(2, false, 0, 1), state.essenceGrowth().policy());
        assertArrayEquals(state.encode(), MonsterSocietyState.decode(state.encode()).encode());
        var exhausted = new MonsterEssenceGrowth.Policy(Long.MAX_VALUE, true, 0, 0);
        assertSame(exhausted, exhausted.select(true, 0));
        assertThrows(IllegalArgumentException.class, () -> exhausted.select(false, 0));
        assertThrows(IllegalArgumentException.class, () -> new MonsterEssenceGrowth.Policy(1, false, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new MonsterEssenceGrowth.Policy(2, true, 0, 0));
    }

    @Test void anActualFoundedIndividualsNextDayPaysTwoExtraEssenceIntoItsOneCanonicalProgress() {
        var actor = observe(founded(4, Species.UNDEAD), true); var state = actor.state();
        assertEquals(Habitat.BLIGHTED, state.habitat(HOME)); var control = MonsterSocietyState.decode(state.encode());
        var original = state.colony(HOME).orElseThrow(); enabled(state, true);
        advance(state, 1, true); advance(control, 1, true);
        var paid = state.evolution().individual(actor.id()).orElseThrow();
        var ordinary = control.evolution().individual(actor.id()).orElseThrow();
        assertEquals(ordinary.practices(), paid.practices()); assertEquals(1, paid.practices());
        assertEquals(BigInteger.valueOf(45), earned(state, actor.id()));
        assertEquals(BigInteger.valueOf(15), earned(state, actor.id()).subtract(earned(control, actor.id())));
        assertEquals(2, control.colony(HOME).orElseThrow().stock() - state.colony(HOME).orElseThrow().stock());
        assertEquals(original.id(), state.colony(HOME).orElseThrow().id());
        assertEquals(control.summary().population(), state.summary().population());
        assertEquals(control.colony(HOME).orElseThrow().habitat(), state.colony(HOME).orElseThrow().habitat());
        assertEquals(control.colony(HOME).orElseThrow().development(), state.colony(HOME).orElseThrow().development());
        assertEquals(new MonsterEssenceGrowth.Receipt(actor.id(), HOME, 1, 1, 1, 2), state.essenceGrowth().receipt(actor.id()).orElseThrow());
        byte[] once = state.encode(); assertEquals(0, state.advance(1, MAX_VISITS, true)); assertArrayEquals(once, state.encode());
        assertArrayEquals(once, MonsterSocietyState.decode(once).encode());
    }

    @Test void disabledDaysAndAReopenConsumeObservationWithoutBankingLaterWork() {
        var actor = mature(); var state = actor.state(); enabled(state, true); advance(state, 64, true);
        enabled(state, false); advance(state, 66, true);
        var paused = state.essenceGrowth().receipt(actor.id()).orElseThrow();
        assertEquals(1, paused.sessions()); assertEquals(64, paused.firstPaidDay()); assertEquals(66, paused.observedDay());
        assertEquals(2, paused.essenceSpent()); assertEquals(BigInteger.valueOf(105), earned(state, actor.id()));
        state = MonsterSocietyState.decode(state.encode()); enabled(state, true); advance(state, 67, true);
        var later = state.essenceGrowth().receipt(actor.id()).orElseThrow();
        assertEquals(2, later.sessions()); assertEquals(4, later.essenceSpent()); assertEquals(67, later.observedDay());
        assertEquals(BigInteger.valueOf(150), earned(state, actor.id()));
        byte[] completed = state.encode(); assertEquals(0, state.advance(67, MAX_VISITS, true));
        assertArrayEquals(completed, state.encode()); assertArrayEquals(completed, MonsterSocietyState.decode(completed).encode());
    }

    @Test void firstGrowthObservationAndDisabledOptionCreateNoRetrospectiveReceipt() {
        var state = ExceptionalObjectiveFixture.mature(4, HOME); var lease = state.reservePresence(HOME).orElseThrow();
        var id = state.presenceVitals(HOME).orElseThrow().individualId();
        assertTrue(state.settlePresence(HOME, lease.id(), true)); enabled(state, true);
        advance(state, 70, false); assertEquals(0, state.evolution().size()); assertEquals(0, state.essenceGrowth().size());
        advance(state, 71, true); assertEquals(BigInteger.ZERO, earned(state, id)); assertEquals(0, state.essenceGrowth().size());
        advance(state, 72, true); assertEquals(BigInteger.valueOf(45), earned(state, id));
        assertEquals(72, state.essenceGrowth().receipt(id).orElseThrow().firstPaidDay());

        var paused = mature(); enabled(paused.state(), true); enabled(paused.state(), false);
        advance(paused.state(), 64, true); assertEquals(0, paused.state().essenceGrowth().size());
        assertEquals(BigInteger.valueOf(30), earned(paused.state(), paused.id()));
    }

    @Test void physicalBodiesAndPartialHealingCannotAssimilateButOriginalPracticeStillApplies() {
        var physical = observe(ExceptionalObjectiveFixture.mature(4, HOME), false); enabled(physical.state(), true);
        advance(physical.state(), 64, true); assertEquals(0, physical.state().essenceGrowth().size());
        assertEquals(BigInteger.ZERO, earned(physical.state(), physical.id()));

        var wounded = observe(ExceptionalObjectiveFixture.mature(4, HOME), false);
        assertTrue(wounded.state().updatePresenceHealth(HOME, wounded.lease().id(), .84F));
        assertTrue(wounded.state().settlePresence(HOME, wounded.lease().id(), true)); enabled(wounded.state(), true);
        advance(wounded.state(), 64, true);
        assertTrue(wounded.state().presenceHealth(HOME) > .85F && wounded.state().presenceHealth(HOME) < 1F);
        assertEquals(1, wounded.state().evolution().individual(wounded.id()).orElseThrow().practices());
        assertEquals(BigInteger.valueOf(30), earned(wounded.state(), wounded.id())); assertEquals(0, wounded.state().essenceGrowth().size());
        advance(wounded.state(), 65, true); assertEquals(1F, wounded.state().presenceHealth(HOME));
        assertEquals(65, wounded.state().essenceGrowth().receipt(wounded.id()).orElseThrow().firstPaidDay());
    }

    @Test void unsupportedHabitatSpeciesScarcityAndIndependentGrowthGatesPreserveAbsence() {
        for (var state : new MonsterSocietyState[]{founded(3, Species.UNDEAD), founded(4, Species.FUNGAL),
                MonsterDifficultyFixture.historical(4, Species.UNDEAD, HOME, 63, 0, 1, 6, 0, 0)}) {
            var actor = observe(state, true); enabled(state, true); advance(state, state.completedDay() + 1, true);
            assertEquals(0, state.essenceGrowth().size()); assertTrue(state.evolution().individual(actor.id()).isPresent());
        }
        for (var mode : new MonsterDifficultyPolicy.Mode[]{MonsterDifficultyPolicy.Mode.STATIC, MonsterDifficultyPolicy.Mode.DYNAMIC}) {
            var actor = mature(); var state = actor.state(); enabled(state, true);
            assertTrue(state.selectDifficulty(0, mode, 63)); advance(state, 64, true);
            assertEquals(0, state.essenceGrowth().size()); assertEquals(BigInteger.ZERO, earned(state, actor.id()));
        }
        var growthOff = mature(); enabled(growthOff.state(), true); advance(growthOff.state(), 64, false);
        assertEquals(0, growthOff.state().essenceGrowth().size()); assertEquals(BigInteger.ZERO, earned(growthOff.state(), growthOff.id()));
    }

    @Test void bothSupportedSpeciesUseTheirOwnOriginalEssenceStock() {
        for (var species : new Species[]{Species.UNDEAD, Species.DEMON}) {
            var actor = observe(founded(4, species), true); enabled(actor.state(), true); advance(actor.state(), 1, true);
            assertEquals(Resource.ESSENCE, resource(species));
            assertEquals(1, actor.state().essenceGrowth().receipt(actor.id()).orElseThrow().sessions());
            assertEquals(BigInteger.valueOf(45), earned(actor.state(), actor.id()));
        }
    }

    @Test void aLaterOriginalHabitatSurveyStopsFutureWorkWithoutQuarantiningPaidHistory() {
        var actor = mature(); var state = actor.state(); enabled(state, true); advance(state, 64, true);
        var paid = state.essenceGrowth().receipt(actor.id()).orElseThrow();
        assertTrue(state.surveyHabitat(HOME, Habitat.OPEN, 100, 64));
        state = MonsterSocietyState.decode(state.encode()); assertEquals(paid, state.essenceGrowth().receipt(actor.id()).orElseThrow());
        advance(state, 65, true); var stopped = state.essenceGrowth().receipt(actor.id()).orElseThrow();
        assertEquals(paid.sessions(), stopped.sessions()); assertEquals(paid.essenceSpent(), stopped.essenceSpent());
        assertEquals(65, stopped.observedDay()); assertEquals(BigInteger.valueOf(75), earned(state, actor.id()));
        assertArrayEquals(state.encode(), MonsterSocietyState.decode(state.encode()).encode());
    }

    @Test void anOrdinarySuccessorNeverInheritsTheDeadIndividualsConsumptionOrXp() {
        var actor = observe(founded(4, Species.UNDEAD), true); var state = actor.state();
        enabled(state, true); advance(state, 1, true); assertEquals(1, state.essenceGrowth().size());
        var later = state.reservePresence(HOME).orElseThrow(); assertTrue(state.settlePresence(HOME, later.id(), false));
        assertTrue(state.evolution().individual(actor.id()).isEmpty()); assertTrue(state.essenceGrowth().receipt(actor.id()).isEmpty());
        var successor = state.reservePresence(HOME).orElseThrow(); var nextId = state.presenceVitals(HOME).orElseThrow().individualId();
        assertNotEquals(actor.id(), nextId); assertTrue(state.evolution().observe(state, successor, nextId, true));
        assertEquals(BigInteger.ZERO, earned(state, nextId)); assertTrue(state.essenceGrowth().receipt(nextId).isEmpty());
        assertArrayEquals(state.encode(), MonsterSocietyState.decode(state.encode()).encode());
    }

    @Test void malformedFutureForeignAndDuplicateReceiptsPreserveTheOriginalRawOwner() throws IOException {
        var actor = mature(); var state = actor.state(); enabled(state, true); advance(state, 64, true);
        byte[] valid = state.encode(), section = section(state); int at = valid.length - section.length;
        // Version-one fixed prefix: UTF profile, revision, boolean, adoption day,
        // selection day, count. Each exact-identity receipt occupies 56 bytes.
        int prefix = 2 + MonsterEssenceGrowth.PROFILE.length(); int count = at + prefix + 25, row = count + 4;
        var corruptions = new java.util.ArrayList<byte[]>();
        byte[] bad = valid.clone(); bad[at + 2] ^= 1; corruptions.add(bad);
        bad = valid.clone(); bad[at + prefix + 8] = 2; corruptions.add(bad);
        bad = valid.clone(); ByteBuffer.wrap(bad).putLong(at + prefix, 0); corruptions.add(bad);
        bad = valid.clone(); ByteBuffer.wrap(bad).putLong(at + prefix + 17, 65); corruptions.add(bad);
        bad = valid.clone(); ByteBuffer.wrap(bad).putInt(count, Integer.MAX_VALUE); corruptions.add(bad);
        bad = valid.clone(); bad[row] ^= 1; corruptions.add(bad);
        bad = valid.clone(); ByteBuffer.wrap(bad).putInt(row + 16, 1); corruptions.add(bad);
        bad = valid.clone(); ByteBuffer.wrap(bad).putLong(row + 24, 63); corruptions.add(bad);
        bad = valid.clone(); ByteBuffer.wrap(bad).putLong(row + 32, 65); corruptions.add(bad);
        bad = valid.clone(); ByteBuffer.wrap(bad).putLong(row + 40, 0); corruptions.add(bad);
        bad = valid.clone(); ByteBuffer.wrap(bad).putLong(row + 48, 3); corruptions.add(bad);
        bad = Arrays.copyOf(valid, valid.length + 56); System.arraycopy(valid, row, bad, valid.length, 56);
        ByteBuffer.wrap(bad).putInt(count, 2); corruptions.add(bad);
        corruptions.add(Arrays.copyOf(valid, valid.length - 1)); corruptions.add(Arrays.copyOf(valid, valid.length + 1));
        for (byte[] corrupt : corruptions) {
            var original = owner(corrupt); var loaded = MonsterSocietySavedData.load(original, null);
            assertFalse(loaded.healthy(4)); assertEquals(original, loaded.save(new CompoundTag(), null));
        }
        assertArrayEquals(valid, state.encode());
    }

    @Test void aReceiptCannotClaimMoreCanonicalExperienceThanTheOriginalIndividualOwns() throws IOException {
        var paid = mature(); enabled(paid.state(), true); advance(paid.state(), 64, true);
        var unpaid = mature(); enabled(unpaid.state(), true); advance(unpaid.state(), 64, false);
        assertEquals(paid.id(), unpaid.id()); assertEquals(BigInteger.ZERO, earned(unpaid.state(), unpaid.id()));
        byte[] original = unpaid.state().encode(), claimed = section(paid.state());
        int prefixLength = original.length - section(unpaid.state()).length;
        byte[] forged = Arrays.copyOf(original, prefixLength + claimed.length);
        System.arraycopy(claimed, 0, forged, prefixLength, claimed.length);
        assertThrows(IllegalArgumentException.class, () -> MonsterSocietyState.decode(forged));
    }

    @Test void originalPracticeExperienceCannotBeReusedToSubstantiateSeparateEssencePayments() throws IOException {
        var paid = mature(); enabled(paid.state(), true); advance(paid.state(), 65, true);
        assertEquals(2, paid.state().essenceGrowth().receipt(paid.id()).orElseThrow().sessions());
        var unpaid = mature(); enabled(unpaid.state(), true); enabled(unpaid.state(), false);
        advance(unpaid.state(), 64, false); advance(unpaid.state(), 65, true);
        var originalIndividual = unpaid.state().evolution().individual(unpaid.id()).orElseThrow();
        assertEquals(1, originalIndividual.practices()); assertEquals(BigInteger.valueOf(30), earned(unpaid.state(), unpaid.id()));
        assertEquals(0, unpaid.state().essenceGrowth().size());
        byte[] original = unpaid.state().encode(), claimed = section(paid.state());
        int prefixLength = original.length - section(unpaid.state()).length;
        byte[] forged = Arrays.copyOf(original, prefixLength + claimed.length);
        System.arraycopy(claimed, 0, forged, prefixLength, claimed.length);
        var raw = owner(forged); var loaded = MonsterSocietySavedData.load(raw, null);
        assertFalse(loaded.healthy(4)); assertEquals(raw, loaded.save(new CompoundTag(), null));
        assertArrayEquals(original, unpaid.state().encode());
    }

    @Test void unknownNativePayloadFieldsRemainRawAndReadOnlyInsteadOfBeingDroppedOnOptIn() {
        var original = owner(founded(4, Species.UNDEAD).encode()); original.putString("future_owner_field", "retained");
        var loaded = MonsterSocietySavedData.load(original, null);
        assertFalse(loaded.healthy(4)); assertThrows(IllegalStateException.class, loaded::state);
        assertEquals(original, loaded.save(new CompoundTag(), null));
    }

    private static byte[] section(MonsterSocietyState state) throws IOException {
        var bytes = new ByteArrayOutputStream(); try (var out = new DataOutputStream(bytes)) { state.essenceGrowth().write(out); }
        byte[] section = bytes.toByteArray(), full = state.encode();
        assertArrayEquals(section, Arrays.copyOfRange(full, full.length - section.length, full.length)); return section;
    }
}
