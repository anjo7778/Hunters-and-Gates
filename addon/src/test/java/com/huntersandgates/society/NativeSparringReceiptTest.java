package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic value/codec counterexamples, separate from the original paid-bout native gate. */
final class NativeSparringReceiptTest {
    static final UUID HUNTER = new UUID(1, 11), OPPONENT = new UUID(2, 22);
    static final String HASH = "0123456789abcdef".repeat(4);

    static NativeSparringReceipt receipt(long cycle, long start) { return new Sample(cycle, start).build(); }
    static final class Sample {
        UUID hunter = HUNTER, opponent = OPPONENT, body = new UUID(3, 33), opponentBody = new UUID(4, 44);
        UUID session = new UUID(5, 55), opponentSession = new UUID(6, 66), tournament, match, winner = HUNTER;
        long cycle, start, completed, revision = 2;
        String outcome = "TIMEOUT", hash = HASH;
        List<NativeSparringReceipt.Use> uses, opponents;
        Sample(long cycle, long start) {
            this.cycle = cycle; this.start = start; completed = start + 80;
            tournament = new UUID(7, cycle); match = new UUID(8, cycle);
            uses = List.of(use(new UUID(9, cycle), "fire_1", start + 5, start + 10, 100, 97),
                    use(new UUID(10, cycle), "fire_2", start + 25, start + 45, 95, 93));
            opponents = List.of(use(new UUID(11, cycle), "fire_1", start + 6, start + 11, 100, 97),
                    use(new UUID(12, cycle), "fire_2", start + 26, start + 46, 95, 93));
        }
        NativeSparringReceipt build() {
            return new NativeSparringReceipt(hunter, opponent, body, opponentBody, session, opponentSession,
                    tournament, match, cycle, start, completed, outcome, winner, revision, hash, uses, opponents);
        }
    }
    static NativeSparringReceipt.Use use(UUID cast, String ability, long paid, long hit, float before, float after) {
        return new NativeSparringReceipt.Use(cast, ability, paid, hit, 9, 7, before, after);
    }
    private static void invalid(Consumer<Sample> change) {
        var sample = new Sample(10, 100); change.accept(sample);
        assertThrows(IllegalArgumentException.class, sample::build);
    }

    @Test void strictTerminalSourceRoundTripsWithOneDeterministicIdentity() {
        var value = receipt(10, 100); var tag = NativeSparringCodec.write(value);
        assertEquals(value, NativeSparringCodec.read(tag));
        assertEquals(tag, NativeSparringCodec.write(NativeSparringCodec.read(tag)));
        assertEquals(value.event(), receipt(10, 100).event());
        assertNotEquals(value.event(), receipt(11, 200).event());
        assertEquals(NativeDisciplineTalents.Discipline.ARCANE, value.discipline());
    }

    @Test void identitiesCannotTurnSelfHarmOrOneBodyIntoReciprocalPractice() {
        invalid(s -> s.opponent = s.hunter); invalid(s -> s.opponentBody = s.body);
        invalid(s -> s.opponentSession = s.session);
    }

    @Test void bothActorsMustUseBothDifferentAuthoredTechniques() {
        invalid(s -> s.uses = s.uses.subList(0, 1)); invalid(s -> s.opponents = List.of());
        invalid(s -> s.uses = List.of(s.uses.getFirst(), use(new UUID(99, 1), "fire_1", 130, 145, 95, 93)));
        invalid(s -> s.opponents = List.of(s.opponents.get(1), s.opponents.getFirst()));
        assertThrows(IllegalArgumentException.class, () -> use(UUID.randomUUID(), "arc_lightning", 100, 100, 10, 8));
    }

    @Test void oneNativePaymentCannotBeReusedAcrossThePair() {
        invalid(s -> s.opponents = List.of(use(s.uses.getFirst().cast(), "fire_1", 106, 111, 100, 97), s.opponents.get(1)));
    }

    @Test void canceledOrUncontestedOriginalOutcomesNeverBecomeLearningRecords() {
        invalid(s -> s.outcome = "DISQUALIFICATION"); invalid(s -> s.outcome = "BYE");
        invalid(s -> { s.outcome = "KNOCKOUT"; s.winner = null; });
        invalid(s -> s.winner = new UUID(99, 99));
        var tie = new Sample(10, 100); tie.winner = null;
        assertNull(tie.build().winner());
    }

    @Test void durationIsBoundToRealChronologyAndTheExistingBoutEnvelope() {
        invalid(s -> s.completed = s.start + 39);
        invalid(s -> s.completed = s.start + NativeSparringReceipt.MAX_TICKS + 1L);
        invalid(s -> s.start = -1); invalid(s -> s.cycle = -1);
        var minimum = new Sample(10, 100); minimum.completed = 140;
        minimum.uses = List.of(use(new UUID(9, 10), "fire_1", 105, 110, 100, 97), use(new UUID(10, 10), "fire_2", 125, 135, 95, 93));
        minimum.opponents = List.of(use(new UUID(11, 10), "fire_1", 106, 111, 100, 97), use(new UUID(12, 10), "fire_2", 126, 136, 95, 93));
        assertEquals(40, minimum.build().completedTick() - minimum.start);
    }

    @Test void actualUsefulHpLossCannotBeAbsorptionOnlyLethalOrNonfinite() {
        for (float after : new float[] {10, 9.5F, 0, -1, Float.NaN, Float.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class, () -> use(new UUID(1, 2), "fire_1", 100, 101, 10, after));
        assertThrows(IllegalArgumentException.class, () -> use(new UUID(1, 2), "fire_1", 100, 101, Float.POSITIVE_INFINITY, 5));
        assertEquals(1F, use(new UUID(1, 2), "fire_1", 100, 101, 2, 1).healthAfter());
    }

    @Test void positiveManagedFatigueAndExactCastWindowAreRequired() {
        for (int cost : new int[] {-1, 0, 101}) assertThrows(IllegalArgumentException.class,
                () -> new NativeSparringReceipt.Use(new UUID(1, 2), "fire_1", 100, 101, cost, 7, 10, 8));
        assertThrows(IllegalArgumentException.class, () -> use(new UUID(1, 2), "fire_1", 101, 100, 10, 8));
        assertThrows(IllegalArgumentException.class, () -> use(new UUID(1, 2), "fire_1", 100, 1301, 10, 8));
        invalid(s -> s.uses = List.of(use(new UUID(1, 2), "fire_1", 99, 105, 10, 8), s.uses.get(1)));
        invalid(s -> s.uses = List.of(use(new UUID(1, 2), "fire_1", 105, 181, 10, 8), s.uses.get(1)));
    }

    @Test void sourceAndTechniqueListsAreBoundedImmutableCopies() {
        var sample = new Sample(10, 100); var source = new ArrayList<>(sample.uses); sample.uses = source;
        var value = sample.build(); source.clear(); assertEquals(2, value.uses().size());
        assertThrows(UnsupportedOperationException.class, () -> value.opponentUses().clear());
        invalid(s -> s.uses = List.of(s.uses.getFirst(), s.uses.get(1), s.uses.getFirst()));
    }

    @Test void strictCodecRejectsCoherentFieldSubstitutionAndUnknownSourceData() {
        var original = NativeSparringCodec.write(receipt(10, 100));
        List<Consumer<CompoundTag>> mutations = List.of(
                t -> t.putInt("cycle", 10), t -> t.putDouble("evolution_revision", 2),
                t -> t.putString("event", UUID.randomUUID().toString()), t -> t.putString("discipline", "HEALING"),
                t -> t.putString("rule", "native-fire-sparring-v2"), t -> t.putBoolean("qualified", true),
                t -> t.remove("match"), t -> t.putString("hunter", "AAAAAAAA-0000-0000-0000-000000000001"),
                t -> t.getList("uses", Tag.TAG_COMPOUND).getCompound(0).putDouble("health_before", 100),
                t -> t.getList("uses", Tag.TAG_COMPOUND).getCompound(0).putFloat("fatigue", 9),
                t -> t.getList("opponent_uses", Tag.TAG_COMPOUND).getCompound(1).putString("cast", t.getList("uses", Tag.TAG_COMPOUND).getCompound(1).getString("cast")));
        for (var mutation : mutations) {
            var changed = original.copy(); mutation.accept(changed);
            assertNotEquals(original, changed, "Every corruption control must actually change its original source");
            assertThrows(IllegalArgumentException.class, () -> NativeSparringCodec.read(changed));
        }
        var numericList = original.copy(); var list = new ListTag(); list.add(IntTag.valueOf(1)); list.add(IntTag.valueOf(2));
        numericList.put("uses", list);
        assertThrows(IllegalArgumentException.class, () -> NativeSparringCodec.read(numericList));
        var shortUuid = original.copy(); shortUuid.putString("body", "1-1-1-1-1");
        assertThrows(IllegalArgumentException.class, () -> NativeSparringCodec.read(shortUuid));
    }

    @Test void everyDurableActualHpBitParticipatesInSourceIdentity() {
        var sample = new Sample(10, 100); var before = sample.build();
        var hit = sample.uses.getFirst();
        sample.uses = List.of(use(hit.cast(), hit.ability(), hit.paidTick(), hit.hitTick(), Math.nextUp(hit.healthBefore()), hit.healthAfter()), sample.uses.get(1));
        assertNotEquals(before.event(), sample.build().event());
    }
}
