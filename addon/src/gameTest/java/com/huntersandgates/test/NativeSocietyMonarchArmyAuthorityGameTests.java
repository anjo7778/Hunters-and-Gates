package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchArmyAuthority;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.monarch.MonarchFormationRules;
import com.huntersandgates.monarch.MonarchLineages;
import com.huntersandgates.monarch.MonarchRetainers;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.AuthoritySettings;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.SocietyPowerAccess;
import com.huntersandgates.test.equipment.MonarchAuthorityRuntimeFixture;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.huntersandgates.policy.AuthorityLedger.Stage;

/** Real paid cohort effects after explicitly synthetic Authority/lineage prerequisite histories. No natural-trial claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchArmyAuthorityGameTests {
    @GameTest(template="formation_arena",batch="monarch_authority_shadow_exchange",timeoutTicks=120)
    public static void partialShadowInterchangesOnlyItsOriginalPaidOwnerAndBody(GameTestHelper helper) {
        var scene = new Scene(helper, "shadow");
        scene.start(false, () -> {
            var source = scene.cast(); var actor = scene.fixture.hunter; var bodies = scene.bodies();
            helper.assertTrue(bodies.size() == 3 && !source.completeAtAdmission(), "Explicit Partial prerequisites preserve the three actually earned native retainers");
            var ownerStart = actor.position(); var retreat = bodies.getFirst(); var retreatStart = ownerStart.add(-4, 0, 0);
            scene.place(scene.fixture.target, ownerStart.add(3, 0, 0)); scene.place(retreat, retreatStart);
            for (int i = 1; i < bodies.size(); i++) scene.place(bodies.get(i), ownerStart.add(0, 0, i));
            actor.setHealth(actor.getMaxHealth() * .4f); actor.setTarget(scene.fixture.target);
            float ownerHealth = actor.getHealth(), bodyHealth = retreat.getHealth(); int fatigue = scene.fixture.fatigue();
            source.tick(List.of(scene.fixture.target));
            helper.assertTrue(actor.position().distanceToSqr(retreatStart) < .00001 && retreat.position().distanceToSqr(ownerStart) < .00001
                            && !source.ownerExchangeRemaining() && !source.memberExchangeRemaining()
                            && actor.getHealth() == ownerHealth && retreat.getHealth() == bodyHealth && scene.fixture.fatigue() == fatigue,
                    "The one paid deployment interchanges the actual endangered owner and original retainer without healing, replacing a body or creating another resource pool");
            source.tick(List.of(scene.fixture.target));
            helper.assertTrue(scene.bodies().equals(bodies) && actor.position().distanceToSqr(retreatStart) < .00001,
                    "The same deployment cannot repeat its single defensive interchange");
            var lease = scene.lease(); var copy = MonarchArmyAuthority.create(actor, lease, bodies);
            helper.assertTrue(copy != null && !PowerRuntime.ownsArmyAuthority(actor, lease, copy)
                            && !copy.attackDue(retreat, true),
                    "Reconstructing a helper around the observed lease cannot duplicate its paid allowance or attack cadence");
            scene.finish();
        });
    }

    @GameTest(template="formation_arena",batch="monarch_authority_shadow_rescue",timeoutTicks=160)
    public static void completeShadowRescueHonorsBothNativeTeleportVetoes(GameTestHelper helper) {
        var scene = new Scene(helper, "shadow");
        scene.start(true, () -> {
            var source = scene.cast(); var actor = scene.fixture.hunter; var bodies = scene.bodies();
            var wounded = bodies.getFirst(); var reserve = bodies.get(1); var origin = actor.position();
            scene.place(scene.fixture.target, origin.add(3, 0, 0)); actor.setTarget(scene.fixture.target);
            scene.place(wounded, origin.add(.2, 0, 0)); scene.place(reserve, origin.add(-5.5, 0, 0));
            scene.place(bodies.get(2), origin.add(0, 0, 2)); wounded.setHealth(wounded.getMaxHealth() * .25f);
            var beforeWounded = wounded.position(); var beforeReserve = reserve.position(); int[] proposals = {0};
            Consumer<EntityTeleportEvent> veto = event -> {
                if (event.getEntity() == wounded || event.getEntity() == reserve) proposals[0]++;
                if (event.getEntity() == reserve) event.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityTeleportEvent.class, veto);
            try {
                source.tick(List.of(scene.fixture.target));
                helper.assertTrue(proposals[0] == 2 && wounded.position().equals(beforeWounded) && reserve.position().equals(beforeReserve)
                                && source.memberExchangeRemaining() && source.ownerExchangeRemaining(),
                        "A native veto on the second traveler prevents both transformations and preserves the untouched allowance");
            } finally { NeoForge.EVENT_BUS.unregister(veto); }
            float health = wounded.getHealth();
            scene.later(23, () -> {
                helper.assertTrue(!source.memberExchangeRemaining() && source.ownerExchangeRemaining()
                                && wounded.getX() < reserve.getX() && wounded.getHealth() == health
                                && scene.bodies().size() == 3,
                        "The normal paid controller later rescues the same wounded member once, leaves health unchanged and retains only its original three bodies");
                scene.finish();
            });
        });
    }

    @GameTest(template="formation_arena",batch="monarch_authority_dragon_lane",timeoutTicks=140)
    public static void completeDragonLaneSplitsOneOriginalNativeStrike(GameTestHelper helper) {
        var scene = new Scene(helper, "destruction");
        scene.start(true, () -> {
            var source = scene.cast(); var actor = scene.fixture.hunter; var dragons = scene.bodies();
            helper.assertTrue(dragons.size() == 3 && source.completeAtAdmission(), "Three explicitly learned original cohorts share one paid Complete source");
            var target = scene.fixture.target; scene.place(target, actor.position().add(6, 0, 0)); actor.setTarget(target);
            var goals = dragons.stream().map(dragon -> source.goal(dragon, target, target.position())).toList();
            helper.assertTrue(goals.stream().distinct().count() > 1 && goals.stream().anyMatch(goal -> !goal.equals(target.position())),
                    "Partial crossfire positions original dragons on different real approach lanes");
            int delay = (int) ((20 - actor.level().getGameTime() % 20) % 20); if (delay == 0) delay = 20;
            scene.later(delay, () -> {
                // Earlier staggered members can legitimately leave the first target
                // inside its unchanged native immunity interval. Admit two fresh
                // actual hostiles before this original paid pulse; never reset it.
                scene.place(target, actor.position().add(15, 0, 0));
                var primary = scene.opponent(actor.position().add(6, 0, 0)); actor.setTarget(primary);
                var dragon = dragons.getFirst(); var direction = primary.position().subtract(dragon.position()).multiply(1, 0, 1).normalize();
                var second = scene.opponent(primary.position().add(direction.scale(2)));
                float beforeFirst = primary.getHealth() + primary.getAbsorptionAmount(), beforeSecond = second.getHealth() + second.getAbsorptionAmount();
                float budget = PowerEngine.damage(actor, MonarchFormationRules.damage(MonarchRetainers.role(dragon), scene.ability.steps().get(1).number("damage", 3)));
                int beforePulses = source.pulses(0);
                scene.later(1, () -> {
                    float firstLoss = beforeFirst - primary.getHealth() - primary.getAbsorptionAmount();
                    float secondLoss = beforeSecond - second.getHealth() - second.getAbsorptionAmount();
                    helper.assertTrue(firstLoss > 0 && secondLoss > 0 && firstLoss + secondLoss <= budget + .01
                                    && source.pulses(0) == beforePulses + 1 && !source.cleaveRemaining(0),
                            "The original native strike damages two actual collinear hostiles by splitting its one finite damage quote; observed losses="
                                    + firstLoss + "," + secondLoss + " quote=" + budget + " pulses=" + beforePulses + "→" + source.pulses(0));
                    helper.assertTrue(!source.attackDue(dragon, true), "A repeated callback after the consumed pulse cannot generate another strike");
                    scene.finish();
                });
            });
        });
    }

    @GameTest(template="formation_arena",batch="monarch_authority_beast_interposition",timeoutTicks=160)
    public static void completeEvolutionInterpositionSpendsOnlyActualOriginalBearHealth(GameTestHelper helper) {
        var scene = new Scene(helper, "evolution");
        scene.start(true, () -> {
            var source = scene.cast(); var actor = scene.fixture.hunter;
            var bear = scene.bodies().stream().filter(body -> body.getType() == EntityType.POLAR_BEAR).findFirst().orElseThrow();
            scene.place(scene.fixture.target, actor.position().add(4, 0, 0)); actor.setTarget(scene.fixture.target);
            scene.place(bear, actor.position().add(0, 0, 3));
            var copied = EntityType.POLAR_BEAR.create(helper.getLevel()); helper.assertTrue(copied != null, "A negative-control bear can be instantiated");
            copied.getPersistentData().merge(bear.getPersistentData().copy()); copied.setNoAi(true);
            scene.place(copied, actor.position().add(1.5, 0, 0));
            helper.assertTrue(helper.getLevel().addFreshEntity(copied), "The copied-tag negative control is a real attackable native entity"); scene.extras.add(copied);
            float originalHealth = bear.getHealth();
            helper.assertTrue(scene.hostileHit(20),
                    "The negative case uses a real hostile native incoming hit");
            helper.assertTrue(source.interpositionRemaining() && bear.getHealth() == originalHealth
                            && MonarchRetainers.boundDeployment(actor, copied, scene.lease()).isEmpty(),
                    "A tagged stranger on the incoming line cannot stand in for the actual original bound bear");
            copied.discard();
            scene.later(21, () -> {
                scene.place(scene.fixture.target, actor.position().add(4, 0, 0)); scene.place(bear, actor.position().add(1.5, 0, 0));
                float before = bear.getHealth() + bear.getAbsorptionAmount(); float ownerBefore = actor.getHealth();
                helper.assertTrue(scene.hostileHit(20),
                        "The later incoming hit uses normal elapsed native immunity timing");
                float spent = before - bear.getHealth() - bear.getAbsorptionAmount();
                helper.assertTrue(spent > 0 && spent <= 4.01 && !source.interpositionRemaining() && actor.getHealth() < ownerBefore,
                        "One actual attack spends the original bear's native health and protects only the same measured amount; observed body debit=" + spent);
                float retained = bear.getHealth();
                helper.assertTrue(source.intercept(scene.fixture.target.damageSources().mobAttack(scene.fixture.target), 80) == 0
                                && bear.getHealth() == retained,
                        "The exhausted same-source allowance cannot hurt the bear again or fabricate additional protection");
                scene.finish();
            });
        });
    }

    @GameTest(template="formation_arena",batch="monarch_authority_cohort_stage",timeoutTicks=120)
    public static void authorityStageIsSnapshottedAndCurrentPolicyStillRevalidates(GameTestHelper helper) {
        var scene = new Scene(helper, "destruction");
        scene.start(false, () -> {
            var source = scene.cast(); var actor = scene.fixture.hunter; var bodies = scene.bodies();
            helper.assertTrue(!source.completeAtAdmission() && !source.cleaveRemaining(0), "The paid cohort snapshots only the stage already earned at admission");
            var pending = MonarchAuthorityRuntimeFixture.beginSyntheticStage(helper, actor, Stage.COMPLETE);
            scene.later(2, () -> {
                pending.finish(helper);
                helper.assertTrue(MonarchAuthorityTrials.completeQualified(actor) && !source.completeAtAdmission() && !source.cleaveRemaining(0),
                        "Even a later completed prerequisite journal cannot retrofit the original Partial deployment with Complete charges");
                var previous = PowerPolicyServer.authorityLedger(actor.getServer()).settings();
                scene.authoritySettings(new AuthoritySettings(previous.npcFragmentOwnership(), previous.npcTrading(), false,
                        previous.npcComplete(), previous.discoveryChancePerMillion(), previous.npcAccess()));
                var ordinary = scene.fixture.target.position();
                helper.assertTrue(source.goal(bodies.getFirst(), scene.fixture.target, ordinary).equals(ordinary)
                                && scene.bodies().size() == 3,
                        "Current Authority policy immediately suspends additive tactics while the already paid ordinary bodies remain owned by their source");
                PowerRuntime.clear(actor);
                helper.assertTrue(scene.bodies().isEmpty() && !source.attackDue(bodies.getFirst(), true),
                        "Source cleanup retires its bodies and every remaining Authority allowance");
                scene.finish();
            });
        });
    }

    private static final class Scene implements AutoCloseable {
        final GameTestHelper helper; final String monarch, family;
        final PowerPolicy originalPolicy; final AuthoritySettings originalAuthority;
        final List<LivingEntity> extras = new ArrayList<>(); final HashSet<ChunkPos> forced = new HashSet<>();
        ManagedFamilyFixture fixture; PowerCatalog.Ability ability; PvpBatchFixture.Registration registration; boolean closed;
        Scene(GameTestHelper helper, String monarch) {
            this.helper = helper; this.monarch = monarch; family = MonarchRoster.byId(monarch).orElseThrow().npcFamilyId();
            originalPolicy = PowerPolicyServer.policy(helper.getLevel().getServer());
            originalAuthority = PowerPolicyServer.authorityLedger(helper.getLevel().getServer()).settings();
        }
        void start(boolean complete, Runnable ready) {
            registration = PvpBatchFixture.observe(helper, false, this::close);
            guarded(() -> {
                var families = new LinkedHashMap<>(originalPolicy.families()); var previous = families.get(family);
                families.put(family, new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, previous.rarity(), previous.playerWeight(), previous.npcWeight(),
                        true, false, new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
                policy(new PowerPolicy(families, originalPolicy.playerPools(), originalPolicy.npcPools(), originalPolicy.npcMastery(), originalPolicy.playerStart(),
                        new MonarchRules(MonarchRules.Mode.LEGACY, false, 0)));
                fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId(family).orElseThrow());
                ability = PowerCatalog.get().abilities().get(switch (monarch) {
                    case "shadow" -> MonarchTechniques.SHADOW_RETINUE;
                    case "destruction" -> MonarchTechniques.DESTRUCTION_MANIFESTATION;
                    default -> MonarchTechniques.EVOLUTION_PACK;
                });
                helper.assertTrue(fixture.prepareForAbility(ability), "The test uses the actual native Monarch qualification and original claim");
                var current = PowerPolicyServer.policy(fixture.hunter.getServer());
                policy(current.withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
                authoritySettings(new AuthoritySettings(originalAuthority.npcFragmentOwnership(), originalAuthority.npcTrading(), true, true,
                        originalAuthority.discoveryChancePerMillion(), originalAuthority.npcAccess()));
                for (int x = 2; x <= 23; x++) for (int z = 2; z <= 23; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                var origin = helper.absoluteVec(new Vec3(12.5, 2, 12.5));
                for (var position : List.of(origin.add(-8, 0, -8), origin.add(8, 0, -8), origin.add(-8, 0, 8), origin.add(8, 0, 8))) {
                    var chunk = new ChunkPos(BlockPos.containing(position));
                    if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) { helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk); }
                }
                place(fixture.hunter, origin); fixture.hunter.setYRot(-90);
                fixture.hunter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); fixture.hunter.setHealth(1024);
                fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                fixture.hunter.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                prepareOpponent(fixture.target); place(fixture.target, origin.add(6, 0, 0)); fixture.hunter.setTarget(fixture.target);
                var profile = (SocietyHunterProfile) fixture.profile; profile.presenceX = origin.x; profile.presenceY = origin.y; profile.presenceZ = origin.z;
                ((NativeSocietyCombatGameTests.Fixture) fixture.nativeFixture).observer().player.connection.teleport(origin.x, origin.y, origin.z - 8, 0, 0);
                if (monarch.equals("shadow")) {
                    for (int n = 0; n < 2; n++) {
                        var victim = opponent(origin.add(5, 0, n + 2)); victim.setHealth(4);
                        helper.assertTrue(NativeHunterAccess.hurt(fixture.hunter, victim, 64), "Additional Shadow records require actual hostile native defeats");
                    }
                } else {
                    var portfolio = PowerProgression.get(fixture.hunter).orElseThrow(); var progress = portfolio.families().get(family);
                    var certificates = new HashSet<>(progress.completed());
                    MonarchLineages.certificates().stream().filter(certificate -> certificate.monarch().equals(monarch))
                            .forEach(certificate -> certificates.add(certificate.challenge().id()));
                    helper.assertTrue(SocietyPowerAccess.updatePortfolio(fixture.hunter, portfolio.revision(), portfolio.progress(family,
                                    new FamilyProgress(progress.earned(), certificates, progress.evidence(), progress.legacyAbilities(), progress.lastOutcomeTick()))),
                            "Explicit synthetic lineage prerequisites retain the original native family portfolio; actual deployed bodies must still be paid");
                }
                MonarchAuthorityRuntimeFixture.attuned(helper, fixture.hunter);
                var partial = MonarchAuthorityRuntimeFixture.beginSyntheticStage(helper, fixture.hunter, Stage.PARTIAL);
                later(2, () -> {
                    partial.finish(helper);
                    if (!complete) { ready.run(); return; }
                    var full = MonarchAuthorityRuntimeFixture.beginSyntheticStage(helper, fixture.hunter, Stage.COMPLETE);
                    later(2, () -> { full.finish(helper); ready.run(); });
                });
            });
        }
        MonarchArmyAuthority cast() {
            fixture.hunter.setTarget(fixture.target); int fatigue = fixture.fatigue();
            helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() > fatigue && fixture.cooldown(ability.id()),
                    "Every Authority cohort still requires its real original native fatigue payment and normal cooldown: " + fixture.diagnostic(ability.id()));
            var source = field("armyAuthority", MonarchArmyAuthority.class);
            helper.assertTrue(source != null && PowerRuntime.ownsArmyAuthority(fixture.hunter, lease(), source),
                    "Only the exact original runtime Active owns the additional tactic allowance");
            return source;
        }
        PowerEngine.StepLease lease() { return field("lease", PowerEngine.StepLease.class); }
        <T> T field(String name, Class<T> type) {
            try {
                var active = PowerRuntime.class.getDeclaredField("ACTIVE"); active.setAccessible(true);
                var values = ((Map<?, ?>) active.get(null)).get(fixture.hunter);
                if (!(values instanceof List<?> list)) return null;
                for (var value : list) {
                    var lease = value.getClass().getDeclaredField("lease"); lease.setAccessible(true);
                    if (((PowerEngine.StepLease) lease.get(value)).step().type() != PowerCatalog.Operator.SUMMON) continue;
                    var field = value.getClass().getDeclaredField(name); field.setAccessible(true); return type.cast(field.get(value));
                }
                return null;
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Inspect original runtime source", failure); }
        }
        List<LivingEntity> bodies() { return PowerRuntime.liveOwnedSummons(fixture.hunter); }
        boolean hostileHit(float amount) {
            var actor = fixture.hunter; var attacker = fixture.target;
            LivingIncomingDamageEvent[] observed = {null}; float before = actor.getHealth() + actor.getAbsorptionAmount();
            Consumer<LivingIncomingDamageEvent> reaction = event -> {
                if (event.getEntity() != actor || event.getSource().getEntity() != attacker) return;
                observed[0] = event;
                // Explicit native reaction setup, matching NativeSocietyKineticGameTests:
                // the actual Fighter handler takes its nonblocking/nondodging roll.
                // No event, damage, health, immunity or native deadline is replaced.
                actor.level().random.setSeed(2048L);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, reaction);
            try {
                boolean accepted = actor.hurt(attacker.damageSources().mobAttack(attacker), amount);
                return accepted && observed[0] != null && !observed[0].isCanceled()
                        && actor.getHealth() + actor.getAbsorptionAmount() < before;
            } finally { NeoForge.EVENT_BUS.unregister(reaction); }
        }
        void place(LivingEntity entity, Vec3 position) { entity.setPos(position); entity.setDeltaMovement(Vec3.ZERO); entity.fallDistance = 0; }
        LivingEntity opponent(Vec3 position) {
            var enemy = EntityType.HUSK.create(helper.getLevel()); helper.assertTrue(enemy != null, "Native hostile exists");
            prepareOpponent(enemy); place(enemy, position); enemy.setNoAi(true); enemy.setNoGravity(true);
            helper.assertTrue(helper.getLevel().addFreshEntity(enemy), "The native hostile enters the actual level"); extras.add(enemy); return enemy;
        }
        void prepareOpponent(LivingEntity enemy) {
            enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); enemy.setHealth(1024);
            enemy.getAttribute(Attributes.ARMOR).setBaseValue(0); enemy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        }
        void later(long ticks, Runnable work) { helper.runAfterDelay(ticks, () -> guarded(work)); }
        void guarded(Runnable work) { try { work.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        void authoritySettings(AuthoritySettings settings) {
            var server = helper.getLevel().getServer(); var previous = PowerPolicyServer.authorityLedger(server);
            if (previous.settings().equals(settings)) return;
            helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server, PowerPolicyServer.revision(server), previous, previous.withSettings(settings)),
                    "The explicit native effect fixture changes its own settings through the durable original policy owner");
        }
        void policy(PowerPolicy next) {
            var server = helper.getLevel().getServer();
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), next);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(next), "The serialized fixture owns its test policy transition");
        }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return; closed = true;
            try {
                if (fixture != null) fixture.close(); extras.forEach(LivingEntity::discard);
            } finally {
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                authoritySettings(originalAuthority); policy(originalPolicy);
                if (registration != null) registration.close();
            }
        }
    }
}
