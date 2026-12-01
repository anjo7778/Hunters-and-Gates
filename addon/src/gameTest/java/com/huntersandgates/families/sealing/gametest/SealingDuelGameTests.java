package com.huntersandgates.families.sealing.gametest;

import com.huntersandgates.families.sealing.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import com.huntersandgates.test.extensions.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SealingDuelGameTests {
    static FamilyTestFixture reader(GameTestHelper helper) {
        var fixture = FamilyTestFixture.formationArena(helper, PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("sealing").orElseThrow());
        var portfolio = PowerProgression.get(fixture.player).orElseThrow(); var prior = portfolio.families().get("sealing");
        var next = portfolio.progress("sealing", prior.preserveLegacy(PowerMastery.EXPERT, prior.legacyAbilities()));
        if (!next.equals(portfolio) && !PowerProgression.updatePlayer(fixture.player, portfolio.revision(), next)) throw new AssertionError("Cannot seed reader fixture");
        PowerProfiles.ensureAwakening(fixture.player); fixture.state().MP = HunterMana.maximum(fixture.player); return fixture;
    }
    private static final class Duel implements AutoCloseable {
        final GameTestHelper helper; final FamilyTestFixture reader; final LivingEntity victim; final SealDuelFixture source;
        Duel(GameTestHelper helper) {
            this.helper = helper; reader = reader(helper); victim = FamilyTestFixture.enemy(helper);
            try { source = new SealDuelFixture(context("sealing_counter_sigil")); }
            catch (RuntimeException | Error error) { victim.discard(); reader.close(); throw error; }
        }
        FamilyGameTestProbe.Context context(String id) { return new FamilyGameTestProbe.Context(helper, reader.player, victim, PowerCatalog.get().abilities().get(id), false); }
        void paid(String id) { FamilyPrerequisiteRunner.castPaid(context(id), context(id).ability()); }
        SealReadingController reading() {
            var reads = helper.getLevel().getEntitiesOfClass(SealReadingController.class, reader.player.getBoundingBox().inflate(12), r -> r.ownedBy(reader.player));
            helper.assertTrue(reads.size() == 1, "One real paid reading is admitted"); return reads.getFirst();
        }
        void guard(Runnable action) { try { action.run(); } catch (RuntimeException | Error error) { close(); throw error; } }
        @Override public void close() { source.close(); PowerCombat.clear(reader.player); victim.discard(); reader.close(); }
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80, batch="sealing_duels")
    public static void counterWithoutReadingCannotAffectTheOpposingSource(GameTestHelper helper) {
        try (var duel = new Duel(helper)) {
            double before = HunterMana.current(duel.reader.player);
            HunterAbilityRegistry.cast(duel.reader.player, PowerAbilities.byId("sealing_counter_sigil").name());
            helper.assertTrue(HunterMana.current(duel.reader.player) == before && !PowerOperations.suppressed(duel.source.source.player)
                    && duel.source.array.leaseValid(), "A missing observation cannot mint a counter or charge for an admitted effect");
        } helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80, batch="sealing_duels")
    public static void replacingTheObservedArrayInvalidatesTheExactCounterWindow(GameTestHelper helper) {
        try (var duel = new Duel(helper)) {
            duel.paid("sealing_seal_reading"); var read = duel.reading(); var observed = duel.source.array;
            var replacement = PowerCatalog.get().abilities().get("sealing_prepared_script");
            FamilyPrerequisiteRunner.castPaid(duel.source.sourceContext(replacement), replacement);
            helper.assertTrue(observed.isRemoved() && !read.readyFor(duel.reader.player), "Replacement ends the exact observed controller, even for the same caster");
            double before = HunterMana.current(duel.reader.player);
            HunterAbilityRegistry.cast(duel.reader.player, PowerAbilities.byId("sealing_counter_sigil").name());
            helper.assertTrue(HunterMana.current(duel.reader.player) == before && !PowerOperations.suppressed(duel.source.source.player),
                    "A stale observation cannot counter a newly paid source array");
        } helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80, batch="sealing_duels")
    public static void readingFollowsItsNativeObserverAndCannotSaveOrSurviveSourceRevocation(GameTestHelper helper) {
        try (var duel = new Duel(helper)) {
            duel.paid("sealing_seal_reading"); var read = duel.reading();
            helper.assertTrue(!read.save(new net.minecraft.nbt.CompoundTag()), "A reading cannot serialize a new counter entitlement");
            duel.reader.player.setPos(duel.reader.player.position().add(.75,0,0)); read.tick();
            helper.assertTrue(read.position().distanceToSqr(duel.reader.player.getEyePosition().add(0,-.2,0)) < .000001
                    && read.readyFor(duel.reader.player), "The actual revealed-root line follows its current observer within the valid territory");
            PowerCombat.clear(duel.reader.player);
            helper.assertTrue(read.isRemoved() && duel.source.array.leaseValid(), "Revoking the observer closes only its reading, preserving the opposing source");
            double before = HunterMana.current(duel.reader.player);
            HunterAbilityRegistry.cast(duel.reader.player,PowerAbilities.byId("sealing_counter_sigil").name());
            helper.assertTrue(HunterMana.current(duel.reader.player) == before && !PowerOperations.suppressed(duel.source.source.player),
                    "A revoked observation cannot replay a paid counter against the retained opposing source");
        } helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=100, batch="sealing_duels")
    public static void realCounterEndsDependentBindingsAndEarnsItsNativeCombination(GameTestHelper helper) {
        var duel = new Duel(helper);
        duel.guard(() -> {
            duel.paid("sealing_layered_binding");
            helper.runAfterDelay(8, () -> duel.guard(() -> {
                helper.assertTrue(PowerOperations.controlled(duel.source.source.player, "root"), "A real Layered Binding starts the owned combination");
                duel.victim.setPos(duel.source.array.nodes().get(3));
                duel.paid("sealing_seal_reading");
                helper.runAfterDelay(8, () -> duel.guard(() -> {
                    helper.assertTrue(PowerOperations.controlled(duel.victim, "root"), "The independently paid opposing array actually binds a victim");
                    var read = duel.reading(); helper.assertTrue(read.observedArray() == duel.source.array, "The observation identifies the actual hostile source");
                    duel.paid("sealing_counter_sigil");
                    helper.runAfterDelay(3, () -> duel.guard(() -> {
                        helper.assertTrue(read.isRemoved() && duel.source.array.isRemoved() && !PowerOperations.controlled(duel.victim, "root")
                                && !PowerOperations.controlled(duel.reader.player, "root") && PowerOperations.suppressed(duel.source.source.player),
                                "One native suppression consumes the reading and releases only the opposing source's dependencies");
                        var progress = PowerProgression.get(duel.reader.player).orElseThrow().families().get("sealing");
                        helper.assertTrue(progress.evidence().containsKey("sealing_master") && progress.evidence().get("sealing_master").outcomes() == 1,
                                "The actual counter earns one useful native combination outcome, without a synthetic award");
                        for (var array : helper.getLevel().getEntitiesOfClass(SealArrayController.class, duel.reader.player.getBoundingBox().inflate(12), a -> a.ownedBy(duel.reader.player))) array.discard();
                        helper.assertTrue(PowerOperations.suppressed(duel.source.source.player), "Cleaning the older Layered Binding preserves the newer Counter-Sigil lease");
                        duel.close(); helper.succeed();
                    }));
                }));
            }));
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=1200, batch="sealing_duels")
    public static void fourConcurrentDuelsRepeatPaidCadenceWithoutAccumulatingControllers(GameTestHelper helper) {
        new CrowdedTrial(helper).start();
    }
    private static final class CrowdedTrial {
        final GameTestHelper helper;
        final List<FamilyTestFixture> readers = new ArrayList<>();
        final List<LivingEntity> victims = new ArrayList<>();
        final List<SealDuelFixture> sources = new ArrayList<>();
        int cycle;
        CrowdedTrial(GameTestHelper helper) { this.helper = helper; }
        void start() { guard(() -> {
            Vec3 origin = Vec3.atLowerCornerOf(helper.absolutePos(net.minecraft.core.BlockPos.ZERO));
            for (int i = 0; i < 4; i++) {
                var actor = reader(helper); readers.add(actor);
                actor.player.setPos(origin.add(i % 2 == 0 ? 4 : 12, 2, i < 2 ? 2 : 10));
                var victim = FamilyTestFixture.enemy(helper); victims.add(victim);
                var context = new FamilyGameTestProbe.Context(helper, actor.player, victim, PowerCatalog.get().abilities().get("sealing_counter_sigil"), false);
                sources.add(new SealDuelFixture(context)); victim.setPos(actor.player.position().add(0, 8, 0));
            }
            helper.runAfterDelay(8, this::read);
        }); }
        FamilyGameTestProbe.Context context(int index, String id) {
            return new FamilyGameTestProbe.Context(helper, readers.get(index).player, victims.get(index), PowerCatalog.get().abilities().get(id), false);
        }
        void read() { guard(() -> {
            for (int i = 0; i < 4; i++) FamilyPrerequisiteRunner.castPaid(context(i, "sealing_seal_reading"), context(i, "sealing_seal_reading").ability());
            int count = readers.stream().mapToInt(f -> FamilyConstructs.count(f.player)).sum() + sources.stream().mapToInt(s -> FamilyConstructs.count(s.source.player)).sum();
            helper.assertTrue(count == 8 && sources.stream().allMatch(s -> s.array.nodes().size() == 6), "Eight native casters use eight leased controllers and four six-node arrays");
            for (int i = 0; i < 4; i++) FamilyPrerequisiteRunner.castPaid(context(i, "sealing_counter_sigil"), context(i, "sealing_counter_sigil").ability());
            helper.runAfterDelay(3, this::settled);
        }); }
        void settled() { guard(() -> {
            int count = readers.stream().mapToInt(f -> FamilyConstructs.count(f.player)).sum() + sources.stream().mapToInt(s -> FamilyConstructs.count(s.source.player)).sum();
            helper.assertTrue(count == 0 && sources.stream().allMatch(s -> s.array.isRemoved()), "Countering every observed source drains the leased workload back to zero");
            for (var reader : readers) helper.assertTrue(!PowerOperations.controlled(reader.player, "root"), "Concurrent source cleanup leaves no foreign binding on another reader");
            if (++cycle == 3) { close(); helper.succeed(); return; }
            helper.runAfterDelay(320, () -> guard(() -> {
                for (var source : sources) source.prepare();
                helper.runAfterDelay(8, this::read);
            }));
        }); }
        void guard(Runnable action) { try { action.run(); } catch (RuntimeException | Error error) { close(); throw error; } }
        void close() { sources.forEach(SealDuelFixture::close); readers.forEach(f -> { PowerCombat.clear(f.player); f.close(); }); victims.forEach(net.minecraft.world.entity.Entity::discard); }
    }
}
