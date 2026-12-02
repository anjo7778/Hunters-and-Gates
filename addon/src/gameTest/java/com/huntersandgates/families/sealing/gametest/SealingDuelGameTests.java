package com.huntersandgates.families.sealing.gametest;

import com.huntersandgates.families.sealing.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import com.huntersandgates.test.PvpBatchFixture;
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
        var fixture = FamilyTestFixture.opposing(helper);
        fixture.observeNativePresences();
        fixture.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        fixture.player.getAbilities().instabuild=false;fixture.player.getAbilities().invulnerable=false;
        fixture.player.setNoGravity(true);
        var at=helper.absolutePos(new net.minecraft.core.BlockPos(8,2,8));fixture.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
        fixture.player.setYRot(0);fixture.player.setXRot(0);
        PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("sealing").orElseThrow());
        var portfolio = PowerProgression.get(fixture.player).orElseThrow(); var prior = portfolio.families().get("sealing");
        var next = portfolio.progress("sealing", prior.preserveLegacy(PowerMastery.EXPERT, prior.legacyAbilities()));
        if (!next.equals(portfolio) && !PowerProgression.updatePlayer(fixture.player, portfolio.revision(), next)) throw new AssertionError("Cannot seed reader fixture");
        PowerProfiles.ensureAwakening(fixture.player); fixture.state().MP = HunterMana.maximum(fixture.player); return fixture;
    }
    private static final class Duel implements AutoCloseable {
        final GameTestHelper helper; final FamilyTestFixture reader; final LivingEntity victim; final SealDuelFixture source;
        PvpBatchFixture.Registration registration; boolean closed;
        Duel(GameTestHelper helper) {
            this.helper = helper; reader = reader(helper); victim = FamilyTestFixture.enemy(helper);
            try { source = new SealDuelFixture(context("sealing_counter_sigil"),true); }
            catch (RuntimeException | Error error) { victim.discard(); reader.close(); throw error; }
            registration=PvpBatchFixture.observe(helper,true,this::close);
        }
        void start(Runnable action) { helper.runAfterDelay(65,()->guard(()->{
            reader.state().Intelligence=100;reader.state().MP=HunterMana.maximum(reader.player);
            source.prepare();action.run();
        })); }
        FamilyGameTestProbe.Context context(String id) { return new FamilyGameTestProbe.Context(helper, reader.player, victim, PowerCatalog.get().abilities().get(id), false); }
        void paid(String id) { FamilyPrerequisiteRunner.castPaid(context(id), context(id).ability()); }
        SealReadingController reading() {
            var reads = helper.getLevel().getEntitiesOfClass(SealReadingController.class, reader.player.getBoundingBox().inflate(12), r -> r.ownedBy(reader.player));
            helper.assertTrue(reads.size() == 1, "One real paid reading is admitted"); return reads.getFirst();
        }
        void guard(Runnable action) { if(closed)return;try { action.run(); } catch (RuntimeException | Error error) { close(); throw error; } }
        @Override public void close() { if(closed)return;closed=true;SealDuelFixture.cleanupAll(source::close,()->PowerCombat.clear(reader.player),victim::discard,reader::close,()->{if(registration!=null)registration.close();}); }
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=100, batch=PvpBatchFixture.ENABLED_BATCH)
    public static void counterWithoutReadingCannotAffectTheOpposingSource(GameTestHelper helper) {
        var duel=new Duel(helper);duel.start(()->{
            double before = HunterMana.current(duel.reader.player);
            HunterAbilityRegistry.cast(duel.reader.player, PowerAbilities.byId("sealing_counter_sigil").name());
            helper.assertTrue(HunterMana.current(duel.reader.player) == before && !PowerOperations.suppressed(duel.source.caster)
                    && duel.source.array.leaseValid(), "A missing observation cannot mint a counter or charge for an admitted effect");
            duel.close();helper.succeed();
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=100, batch=PvpBatchFixture.ENABLED_BATCH)
    public static void replacingTheObservedArrayInvalidatesTheExactCounterWindow(GameTestHelper helper) {
        var duel=new Duel(helper);duel.start(()->{
            duel.paid("sealing_seal_reading"); var read = duel.reading(); var observed = duel.source.array;
            var replacement = PowerCatalog.get().abilities().get("sealing_prepared_script");
            FamilyPrerequisiteRunner.castPaid(duel.source.sourceContext(replacement), replacement);
            helper.assertTrue(observed.isRemoved() && !read.readyFor(duel.reader.player), "Replacement ends the exact observed controller, even for the same caster");
            double before = HunterMana.current(duel.reader.player);
            HunterAbilityRegistry.cast(duel.reader.player, PowerAbilities.byId("sealing_counter_sigil").name());
            helper.assertTrue(HunterMana.current(duel.reader.player) == before && !PowerOperations.suppressed(duel.source.caster),
                    "A stale observation cannot counter a newly paid source array");
            duel.close();helper.succeed();
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=100, batch=PvpBatchFixture.ENABLED_BATCH)
    public static void readingFollowsItsNativeObserverAndCannotSaveOrSurviveSourceRevocation(GameTestHelper helper) {
        var duel=new Duel(helper);duel.start(()->{
            duel.paid("sealing_seal_reading"); var read = duel.reading();
            helper.assertTrue(!read.save(new net.minecraft.nbt.CompoundTag()), "A reading cannot serialize a new counter entitlement");
            duel.reader.player.setPos(duel.reader.player.position().add(.75,0,0)); read.tick();
            helper.assertTrue(read.position().distanceToSqr(duel.reader.player.getEyePosition().add(0,-.2,0)) < .000001
                    && read.readyFor(duel.reader.player), "The actual revealed-root line follows its current observer within the valid territory");
            PowerCombat.clear(duel.reader.player);
            helper.assertTrue(read.isRemoved() && duel.source.array.leaseValid(), "Revoking the observer closes only its reading, preserving the opposing source");
            double before = HunterMana.current(duel.reader.player);
            HunterAbilityRegistry.cast(duel.reader.player,PowerAbilities.byId("sealing_counter_sigil").name());
            helper.assertTrue(HunterMana.current(duel.reader.player) == before && !PowerOperations.suppressed(duel.source.caster),
                    "A revoked observation cannot replay a paid counter against the retained opposing source");
            duel.close();helper.succeed();
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=120, batch=PvpBatchFixture.ENABLED_BATCH)
    public static void failedNativeReadingSpendCannotRevealOrRetainACounterObservation(GameTestHelper helper) {
        var duel = new Duel(helper); duel.start(() -> {
            var pending = new SealReadingController[1]; boolean[] drained = {false};
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> drain = event -> {
                if (event.getEntity() instanceof SealReadingController read && read.ownedBy(duel.reader.player)) {
                    pending[0] = read;
                    helper.assertTrue(read.pendingFunding() && !read.fundedActive() && !read.renderAdmitted()
                                    && !read.hasRoot() && !read.readyFor(duel.reader.player),
                            "A newly admitted unpaid observation reveals no root or usable counter permission");
                    for (int tick = 0; tick < 12; tick++) read.tick();
                    helper.assertTrue(read.controllerAge() == 0 && !read.hasRoot() && !read.readyFor(duel.reader.player),
                            "Join-time ticks cannot advance or use a still-unpaid reading");
                    drained[0] = HunterMana.spend(duel.reader.player, (int) HunterMana.current(duel.reader.player));
                }
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, drain);
            try { HunterAbilityRegistry.cast(duel.reader.player, PowerAbilities.byId("sealing_seal_reading").name()); }
            finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(drain); }
            helper.assertTrue(drained[0] && pending[0] != null && pending[0].isRemoved()
                            && !pending[0].fundedActive() && !pending[0].renderAdmitted() && !pending[0].hasRoot()
                            && !pending[0].readyFor(duel.reader.player) && FamilyConstructs.count(duel.reader.player) == 0
                            && !net.solocraft.api.AbilityCooldowns.isOnCooldown(duel.reader.player, "huntersgates", "sealing_seal_reading")
                            && duel.source.array.leaseValid(),
                    "Actual failed native payment retires only its observation, keeps no capacity/cooldown, and preserves the independently paid opposing array");
            duel.close(); helper.succeed();
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=120, batch=PvpBatchFixture.ENABLED_BATCH)
    public static void paidReadingActivatesItsExactRootOnlyAfterNativeCommit(GameTestHelper helper) {
        var duel = new Duel(helper); duel.start(() -> {
            boolean[] inspected = {false};
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> inspect = event -> {
                if (event.getEntity() instanceof SealReadingController read && read.ownedBy(duel.reader.player)) {
                    for (int tick = 0; tick < 12; tick++) read.tick();
                    helper.assertTrue(read.pendingFunding() && !read.renderAdmitted() && !read.hasRoot()
                                    && read.controllerAge() == 0 && !read.readyFor(duel.reader.player),
                            "A genuine admission callback cannot expose or age a pending reading");
                    inspected[0] = true;
                }
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, inspect);
            try { duel.paid("sealing_seal_reading"); }
            finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(inspect); }
            var read = duel.reading();
            helper.assertTrue(inspected[0] && read.fundedActive() && read.renderAdmitted() && read.hasRoot()
                            && read.readyFor(duel.reader.player) && read.controllerAge() == 0
                            && read.observedArray() == duel.source.array && read.root().equals(duel.source.array.nodes().getFirst()),
                    "Actual native commit activates only the paid exact array/root, without granting a pending tick or an extra observation");
            read.tick(); helper.assertTrue(read.controllerAge() == 1, "The first actual active tick starts the finite observation lifetime");
            duel.close(); helper.succeed();
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=120, batch=PvpBatchFixture.ENABLED_BATCH)
    public static void joinTimeLossOfTheObservedArrayRejectsTheUnpaidReadingPlan(GameTestHelper helper) {
        var duel = new Duel(helper); duel.start(() -> {
            double mana = HunterMana.current(duel.reader.player); var pending = new SealReadingController[1];
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> retire = event -> {
                if (event.getEntity() instanceof SealReadingController read && read.ownedBy(duel.reader.player)) {
                    pending[0] = read; duel.source.array.discard();
                }
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, retire);
            try { HunterAbilityRegistry.cast(duel.reader.player, PowerAbilities.byId("sealing_seal_reading").name()); }
            finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(retire); }
            helper.assertTrue(pending[0] != null && pending[0].isRemoved() && !pending[0].hasRoot()
                            && !pending[0].readyFor(duel.reader.player) && HunterMana.current(duel.reader.player) == mana
                            && FamilyConstructs.count(duel.reader.player) == 0
                            && !net.solocraft.api.AbilityCooldowns.isOnCooldown(duel.reader.player, "huntersgates", "sealing_seal_reading"),
                    "Pure fresh revalidation rejects the lost native dependency before any payment, cooldown or lasting observation");
            duel.close(); helper.succeed();
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=120, batch=PvpBatchFixture.ENABLED_BATCH)
    public static void failedNativeSpendCannotSacrificeThePreviouslyPaidArray(GameTestHelper helper) {
        var duel=new Duel(helper);duel.start(()->{
            var previous=duel.source.array;boolean[] drained={false};
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> drain=event->{
                if(event.getEntity() instanceof SealArrayController next&&next!=previous&&next.ownedBy(duel.source.caster)){
                    drained[0]=HunterMana.spend(duel.source.caster,(int)HunterMana.current(duel.source.caster));
                }
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,drain);
            try{HunterAbilityRegistry.cast(duel.source.caster,PowerAbilities.byId("sealing_prepared_script").name());}
            finally{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(drain);}
            helper.assertTrue(drained[0]&&HunterMana.current(duel.source.caster)==0,"A real competing native spend occurs inside actual admission after the precheck");
            helper.assertTrue(!previous.isRemoved()&&previous.leaseValid()&&FamilyConstructs.count(duel.source.caster)==1,
                    "An unpaid replacement cannot destroy the preceding paid allocation or retain a new free source");
            duel.close();helper.succeed();
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=130, batch=PvpBatchFixture.ENABLED_BATCH)
    public static void realCounterEndsDependentBindingsAndEarnsItsNativeCombination(GameTestHelper helper) {
        var duel = new Duel(helper);
        duel.start(() -> {
            duel.paid("sealing_layered_binding");
            helper.runAfterDelay(8, () -> duel.guard(() -> {
                helper.assertTrue(PowerOperations.controlled(duel.source.caster, "root"), "A real Layered Binding starts the owned combination");
                duel.victim.setPos(duel.source.array.nodes().get(3));
                duel.paid("sealing_seal_reading");
                helper.runAfterDelay(8, () -> duel.guard(() -> {
                    helper.assertTrue(PowerOperations.controlled(duel.victim, "root"), "The independently paid opposing array actually binds a victim");
                    var read = duel.reading(); helper.assertTrue(read.observedArray() == duel.source.array, "The observation identifies the actual hostile source");
                    duel.paid("sealing_counter_sigil");
                    helper.runAfterDelay(3, () -> duel.guard(() -> {
                        helper.assertTrue(read.isRemoved() && duel.source.array.isRemoved() && !PowerOperations.controlled(duel.victim, "root")
                                && !PowerOperations.controlled(duel.reader.player, "root") && PowerOperations.suppressed(duel.source.caster),
                                "One native suppression consumes the reading and releases only the opposing source's dependencies");
                        var progress = PowerProgression.get(duel.reader.player).orElseThrow().families().get("sealing");
                        helper.assertTrue(progress.evidence().containsKey("sealing_master") && progress.evidence().get("sealing_master").outcomes() == 1,
                                "The actual counter earns one useful native combination outcome, without a synthetic award");
                        for (var array : helper.getLevel().getEntitiesOfClass(SealArrayController.class, duel.reader.player.getBoundingBox().inflate(12), a -> a.ownedBy(duel.reader.player))) array.discard();
                        helper.assertTrue(PowerOperations.suppressed(duel.source.caster), "Cleaning the older Layered Binding preserves the newer Counter-Sigil lease");
                        duel.close(); helper.succeed();
                    }));
                }));
            }));
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=1200, batch=PvpBatchFixture.ENABLED_BATCH)
    public static void fourConcurrentDuelsRepeatPaidCadenceWithoutAccumulatingControllers(GameTestHelper helper) {
        new CrowdedTrial(helper).start();
    }
    private static final class CrowdedTrial {
        final GameTestHelper helper;
        final List<FamilyTestFixture> readers = new ArrayList<>();
        final List<LivingEntity> victims = new ArrayList<>();
        final List<SealDuelFixture> sources = new ArrayList<>();
        int cycle;
        boolean closed;PvpBatchFixture.Registration registration;
        CrowdedTrial(GameTestHelper helper) { this.helper = helper; }
        void start() { guard(() -> {
            registration=PvpBatchFixture.observe(helper,true,this::close);
            Vec3 origin = Vec3.atLowerCornerOf(helper.absolutePos(net.minecraft.core.BlockPos.ZERO));
            for (int i = 0; i < 4; i++) {
                var actor = reader(helper); readers.add(actor);
                actor.player.setPos(origin.add(i % 2 == 0 ? 4 : 12, 2, i < 2 ? 2 : 10));
                var victim = FamilyTestFixture.enemy(helper); victims.add(victim);
                var context = new FamilyGameTestProbe.Context(helper, actor.player, victim, PowerCatalog.get().abilities().get("sealing_counter_sigil"), false);
                sources.add(new SealDuelFixture(context,true)); victim.setPos(actor.player.position().add(0, 8, 0));
            }
            helper.runAfterDelay(65,()->guard(()->{
                for(var reader:readers){reader.state().Intelligence=100;reader.state().MP=HunterMana.maximum(reader.player);}
                for(var source:sources)source.prepare();
                helper.runAfterDelay(8,this::read);
            }));
        }); }
        FamilyGameTestProbe.Context context(int index, String id) {
            return new FamilyGameTestProbe.Context(helper, readers.get(index).player, victims.get(index), PowerCatalog.get().abilities().get(id), false);
        }
        void read() { guard(() -> {
            for (int i = 0; i < 4; i++) FamilyPrerequisiteRunner.castPaid(context(i, "sealing_seal_reading"), context(i, "sealing_seal_reading").ability());
            int count = readers.stream().mapToInt(f -> FamilyConstructs.count(f.player)).sum() + sources.stream().mapToInt(s -> FamilyConstructs.count(s.caster)).sum();
            helper.assertTrue(count == 8 && sources.stream().allMatch(s -> s.array.nodes().size() == 6), "Eight native casters use eight leased controllers and four six-node arrays");
            for (int i = 0; i < 4; i++) FamilyPrerequisiteRunner.castPaid(context(i, "sealing_counter_sigil"), context(i, "sealing_counter_sigil").ability());
            helper.runAfterDelay(3, this::settled);
        }); }
        void settled() { guard(() -> {
            int count = readers.stream().mapToInt(f -> FamilyConstructs.count(f.player)).sum() + sources.stream().mapToInt(s -> FamilyConstructs.count(s.caster)).sum();
            helper.assertTrue(count == 0 && sources.stream().allMatch(s -> s.array.isRemoved()), "Countering every observed source drains the leased workload back to zero");
            for (var reader : readers) helper.assertTrue(!PowerOperations.controlled(reader.player, "root"), "Concurrent source cleanup leaves no foreign binding on another reader");
            if (++cycle == 3) { close(); helper.succeed(); return; }
            helper.runAfterDelay(320, () -> guard(() -> {
                for (var source : sources) source.prepare();
                helper.runAfterDelay(8, this::read);
            }));
        }); }
        void guard(Runnable action) { if(closed)return;try { action.run(); } catch (RuntimeException | Error error) { close(); throw error; } }
        void close() { if(closed)return;closed=true;var actions=new ArrayList<Runnable>();sources.forEach(s->actions.add(s::close));readers.forEach(f->{actions.add(()->PowerCombat.clear(f.player));actions.add(f::close);});victims.forEach(v->actions.add(v::discard));actions.add(()->{if(registration!=null)registration.close();});SealDuelFixture.cleanupAll(actions.toArray(Runnable[]::new)); }
    }
}
