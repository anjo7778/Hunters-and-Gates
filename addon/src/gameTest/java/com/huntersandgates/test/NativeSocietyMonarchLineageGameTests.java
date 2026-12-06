package com.huntersandgates.test;

import com.huntersandgates.families.destruction.DestructionBreath;
import com.huntersandgates.families.sans.MonarchJudgmentDomain;
import com.huntersandgates.families.sans.MonarchJudgmentRules;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchLineages;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.huntersandgates.test.monarch.MonarchLineageFixture;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native casts and filtered certificate evidence, independent of the matrix's synthetic completed-lineage fixtures. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchLineageGameTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    @GameTest(template = "empty", batch = "huntersgates_monarch_destruction_native", timeoutTicks = 130)
    public static void ruinLocksItsConeAndCreditsOnlyRealPostIdentityCombat(GameTestHelper helper) {
        var scene = new Scene(helper, "destruction");
        scene.guard(() -> {
            scene.setup();
            var breath = scene.ability("monarch_destruction_breath");
            helper.assertTrue(!PowerEngine.castNpc(scene.fixture.hunter, breath) && scene.fixture.fatigue() == 0,
                    "An ordinary native Master cannot invoke sovereign breath");
            helper.assertTrue(MonarchLineages.withCertificates(scene.fixture.hunter, "destruction", java.util.List.of()).isEmpty(),
                    "An ordinary family holder receives no sovereign certificate challenges");
            scene.qualify(breath);
            helper.assertTrue(MonarchLineages.deployments(scene.fixture.hunter, "destruction", 3).isEmpty(),
                    "Ascension creates no unearned dragon cohort");
            scene.cast(breath);
            float[] first = {0};
            scene.later(30, () -> {
                first[0] = scene.fixture.target.getHealth();
                var evidence = scene.progress().evidence().get(MonarchLineages.DRAGON_HEART);
                helper.assertTrue(first[0] < 1024 && evidence != null && evidence.outcomes() == 1,
                        "A real paid sovereign breath creates one filtered certificate outcome in the native portfolio");
                scene.fixture.target.clearFire();
                var behind = scene.fixture.hunter.position().add(0, 0, -4);
                scene.fixture.target.teleportTo(behind.x, behind.y, behind.z);
                scene.fixture.hunter.setYRot(180);
                scene.fixture.hunter.setTarget(scene.fixture.target);
            });
            scene.later(50, () -> {
                helper.assertTrue(scene.fixture.target.getHealth() == first[0],
                        "Turning the Hunter toward an escaped target cannot redirect the already committed breath cone");
                scene.fixture.target.teleportTo(scene.inside.x, scene.inside.y, scene.inside.z);
            });
            scene.later(72, () -> {
                var fields = helper.getLevel().getEntitiesOfClass(DestructionBreath.class, scene.fixture.hunter.getBoundingBox().inflate(30),
                        field -> field.ownedBy(scene.fixture.hunter));
                helper.assertTrue(fields.size() == 1 && fields.getFirst().volleys() == 3 && fields.getFirst().hits() == 2
                                && scene.fixture.target.getHealth() < first[0],
                        "Three finite volleys include the actual escaped miss and the returning target's real third impact");
                var evidence = scene.progress().evidence().get(MonarchLineages.DRAGON_HEART);
                helper.assertTrue(evidence != null && evidence.outcomes() == 1
                                && !scene.progress().completed().contains(MonarchLineages.DRAGON_HEART),
                        "Repeated damage to one opponent in one encounter cannot manufacture a completed dragon lineage");
                scene.assertSavedEvidence();
            });
            scene.later(90, () -> {
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(DestructionBreath.class, scene.fixture.hunter.getBoundingBox().inflate(30),
                        field -> field.ownedBy(scene.fixture.hunter)).isEmpty(), "The paid sovereign cone expires without a new scheduler or permanent controller");
                scene.finish();
            });
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_monarch_evolution_native", timeoutTicks = 100)
    public static void evolutionRequiresLearnedBeastsBeforeAnyDeployment(GameTestHelper helper) {
        var scene = new Scene(helper, "adaptation");
        scene.guard(() -> {
            scene.setup();
            var form = scene.ability("monarch_evolution_manifestation");
            scene.qualify(form);
            var pack = scene.ability("monarch_evolution_pack");
            int before = scene.fixture.fatigue();
            helper.assertTrue(!PowerEngine.castNpc(scene.fixture.hunter, pack)
                            && scene.fixture.fatigue() == before && PowerRuntime.liveOwnedSummons(scene.fixture.hunter).isEmpty(),
                    "A genuine Evolution identity with no learned lineage cannot deploy beasts or pay for an empty plan");
            scene.cast(form);
            var key = ResourceLocation.fromNamespaceAndPath("huntersgates", form.id());
            helper.assertTrue(scene.fixture.hunter.getAttribute(Attributes.ARMOR).getModifier(key).amount() == 4
                            && MonarchLineages.traits(scene.fixture.hunter, form.id()).equals(MonarchLineages.FormTraits.NONE),
                    "The initial paid form has its reviewed base attributes and no unearned specialization");
            scene.fixture.target.teleportTo(scene.fixture.hunter.getX(), scene.fixture.hunter.getY(), scene.fixture.hunter.getZ() + 2);
            scene.later(12, () -> helper.assertTrue(scene.fixture.hunter.doHurtTarget(scene.fixture.target),
                    "A genuine native melee hit lands during the paid evolving form"));
            scene.later(20, () -> {
                var evidence = scene.progress().evidence().get(MonarchLineages.PREDATOR);
                helper.assertTrue(evidence != null && evidence.outcomes() == 1
                                && !scene.progress().completed().contains(MonarchLineages.PREDATOR)
                                && MonarchLineages.deployments(scene.fixture.hunter, "evolution", 3).isEmpty(),
                        "Actual manifested combat starts the durable predator lineage without prematurely granting its beast");
                scene.assertSavedEvidence();
                int paid = scene.fixture.fatigue();
                PowerCombat.clear(scene.fixture.hunter);
                PowerRuntime.clear(scene.fixture.hunter);
                helper.assertTrue(scene.fixture.hunter.getAttribute(Attributes.ARMOR).getModifier(key) == null
                                && scene.fixture.fatigue() == paid && scene.progress().evidence().containsKey(MonarchLineages.PREDATOR),
                        "Clearing temporary form effects neither refunds payment nor deletes actual learned evidence");
                scene.finish();
            });
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_monarch_judgment_native", timeoutTicks = 240)
    public static void judgmentNeedsActualHarmLosesEscapedDebtAndExhaustsFiniteReturn(GameTestHelper helper) {
        var scene = new Scene(helper, "sans");
        scene.guard(() -> {
            scene.setup();
            var ability = scene.ability("monarch_judgment_domain");
            scene.qualify(ability);
            var ally = EntityType.WOLF.create(helper.getLevel());
            helper.assertTrue(ally != null, "A real native allied companion can be created");
            ally.setOwnerUUID(scene.fixture.hunter.getUUID());
            ally.setTame(true, false);
            ally.setNoAi(true);
            ally.setNoGravity(true);
            ally.setPos(scene.fixture.hunter.position().add(.8, 0, 2));
            ally.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            ally.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            ally.setHealth(1024);
            scene.extras.add(ally);
            helper.assertTrue(helper.getLevel().addFreshEntity(ally), "The actual allied companion enters the paid field");
            helper.assertTrue(com.huntersandgates.platform.PowerTargets.ally(scene.fixture.hunter, ally),
                    "The shared native ally predicate must recognize the real tame companion before any hostile receipt");
            scene.cast(ability);
            var source = scene.domain();
            scene.observeJudgment(source, ally);
            int[] atExhaustion = {0};
            var timeline = new java.util.TreeMap<Integer, Runnable>();
            timeline.put(21, () -> {
                helper.assertTrue(source.discharges() == 0 && source.returned() == 0,
                        "Being a native hostile inside Judgment creates no invented damage receipt" + scene.judgmentDiagnostic());
                scene.judgmentHarm(12, true,
                        "A real hostile attack against the native ally supplies the first confirmed debt");
                var outside = scene.fixture.hunter.position().add(0, 0, 12);
                scene.fixture.target.teleportTo(outside.x, outside.y, outside.z);
            });
            timeline.put(25, () -> {
                helper.assertTrue(scene.fixture.target.distanceToSqr(scene.fixture.hunter) > 49,
                        "The actual hostile remains outside the paid field for several observed controller ticks" + scene.judgmentDiagnostic());
                scene.fixture.target.teleportTo(scene.inside.x, scene.inside.y, scene.inside.z);
            });
            timeline.put(41, () -> {
                helper.assertTrue(source.discharges() == 0 && source.returned() == 0,
                        "A brief exit between observed field pulses discards its pending debt even after re-entry" + scene.judgmentDiagnostic());
                scene.judgmentHarm(12, true,
                        "Only new actual hostile harm can build another verdict");
            });
            timeline.put(61, () -> helper.assertTrue(source.discharges() == 1 && source.returned() > 0,
                    "The paid field turns the second genuine damage receipt into one real hostile discharge" + scene.judgmentDiagnostic()));
            for (int age : new int[]{62, 82, 102, 122, 142}) timeline.put(age, () ->
                    scene.judgmentHarm(80, source.returned() < 24,
                            "Each later verdict opportunity comes from a separate actual native hostile hit"));
            timeline.put(163, () -> {
                helper.assertTrue(Math.abs(source.returned() - 24) < .0001,
                        "The whole base Judgment source exhausts its actual finite twenty-four-unit return budget" + scene.judgmentDiagnostic());
                atExhaustion[0] = source.discharges();
                scene.judgmentHarm(40, false,
                        "An exhausted field may still observe genuine harm without creating new retaliation capacity");
            });
            scene.judgmentTimeline(source, timeline, () -> {
                helper.assertTrue(source.discharges() == atExhaustion[0] && Math.abs(source.returned() - 24) < .0001
                                && helper.getLevel().getEntitiesOfClass(MonarchJudgmentDomain.class, scene.fixture.hunter.getBoundingBox().inflate(8),
                                field -> field.ownedBy(scene.fixture.hunter)).isEmpty(),
                        "Later damage cannot refill the spent budget, and the actual paid field expires" + scene.judgmentDiagnostic());
                scene.assertSavedEvidence();
                scene.finish();
            });
        });
    }

    private static final class Scene implements AutoCloseable {
        final GameTestHelper helper;
        final String family;
        final PowerPolicy original;
        final Set<ChunkPos> forced = new HashSet<>();
        final java.util.List<LivingEntity> extras = new java.util.ArrayList<>();
        ManagedFamilyFixture fixture;
        Vec3 inside;
        MonarchJudgmentDomain judgmentSource;
        MonarchJudgmentRules judgmentReceipts;
        LivingEntity judgmentAlly;
        final java.util.ArrayDeque<String> judgmentTrace = new java.util.ArrayDeque<>();
        int judgmentObservedAge = -1;
        float lastJudgmentHarm;
        boolean closed;
        Scene(GameTestHelper helper, String family) { this.helper = helper; this.family = family; original = PowerPolicyServer.policy(helper.getLevel().getServer()); }
        void setup() {
            var families = new LinkedHashMap<>(original.families());
            var old = families.get(family);
            families.put(family, new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, old.rarity(), old.playerWeight(), old.npcWeight(),
                    true, false, new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
            policy(new PowerPolicy(families, original.playerPools(), original.npcPools(), original.npcMastery(), original.playerStart(),
                    new MonarchRules(MonarchRules.Mode.LEGACY, false, 0)));
            fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId(family).orElseThrow());
            fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            fixture.hunter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            fixture.hunter.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            fixture.hunter.setHealth(1024);
            fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            fixture.target.getAttribute(Attributes.ARMOR).setBaseValue(0);
            fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            fixture.target.setHealth(1024);
            inside = fixture.target.position();
            for (var position : java.util.List.of(fixture.hunter.position(), inside, fixture.hunter.position().add(0, 0, 12), fixture.hunter.position().add(0, 0, -4))) {
                var chunk = new ChunkPos(BlockPos.containing(position));
                if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) { helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk); }
            }
        }
        void qualify(PowerCatalog.Ability ability) {
            helper.assertTrue(fixture.prepareForAbility(ability), "The real native fixture qualifies its exact sovereign identity and claim");
            var current = PowerPolicyServer.policy(helper.getLevel().getServer());
            policy(current.withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
            fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            fixture.hunter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            fixture.hunter.setHealth(1024);
        }
        void cast(PowerCatalog.Ability ability) {
            int before = fixture.fatigue();
            helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() > before && fixture.cooldown(ability.id()),
                    "The exact sovereign source executes and pays native fatigue/cooldown once: " + ability.id());
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.hunter).orElseThrow().families().get(family); }
        PowerCatalog.Ability ability(String id) { return PowerCatalog.get().abilities().get(id); }
        MonarchJudgmentDomain domain() {
            return helper.getLevel().getEntitiesOfClass(MonarchJudgmentDomain.class, fixture.hunter.getBoundingBox().inflate(8),
                    field -> field.ownedBy(fixture.hunter)).stream().findFirst().orElseThrow();
        }
        void observeJudgment(MonarchJudgmentDomain source, LivingEntity ally) {
            judgmentSource = source;
            judgmentAlly = ally;
            try {
                // Diagnostics only: read the actual source-owned accounting;
                // never mutate a receipt, manufacture harm, or advance its clock.
                var field = MonarchJudgmentDomain.class.getDeclaredField("receipts");
                field.setAccessible(true);
                judgmentReceipts = (MonarchJudgmentRules) field.get(source);
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError("Cannot observe the real Judgment receipt owner", failure);
            }
            captureJudgment("initial");
        }
        void judgmentHarm(float amount, boolean expectReceipt, String message) {
            var actor = fixture.hunter;
            var target = fixture.target;
            helper.assertTrue(judgmentSource.leaseValid() && !judgmentSource.isRemoved(),
                    "The actual hostile stimulus retains its paid Judgment source" + judgmentDiagnostic());
            helper.assertTrue(actor.distanceToSqr(target) <= 49 && actor.distanceToSqr(judgmentAlly) <= 49
                            && NativeHunterAccess.isValidTarget(actor, target)
                            && com.huntersandgates.platform.PowerTargets.ally(actor, judgmentAlly)
                            && PowerCombat.hasLoadedLineOfSight(actor, target)
                            && PowerCombat.hasLoadedLineOfSight(actor, judgmentAlly),
                    "Both the actual attacker and harmed native ally remain inside visible Judgment geometry" + judgmentDiagnostic());
            lastJudgmentHarm = MonarchLineageFixture.hostileHit(judgmentAlly, target, amount);
            captureJudgment("actual harm");
            helper.assertTrue(lastJudgmentHarm > 0, message + judgmentDiagnostic());
            helper.assertTrue(!expectReceipt || judgmentReceipts.quote(target.getUUID()) > 0,
                    "The genuine in-field damage event reaches the existing source's pending receipt" + judgmentDiagnostic());
        }
        void captureJudgment(String phase) {
            if (judgmentSource == null) return;
            if (judgmentTrace.size() == 16) judgmentTrace.removeFirst();
            judgmentTrace.addLast(phase + judgmentDiagnostic());
        }
        String judgmentDiagnostic() {
            if (judgmentSource == null) return " [no source observation]";
            var actor = fixture.hunter;
            var target = fixture.target;
            return String.format(java.util.Locale.ROOT,
                    " [test=%d world=%d age=%d removed=%s lease=%s hits=%d returned=%.2f quote=%.2f harm=%.2f distance=%.2f allyDistance=%.2f los=%s allyLos=%s valid=%s invulnerability=%d speed=%.3f/%.3f owner=(%.2f,%.2f,%.2f) target=(%.2f,%.2f,%.2f) ally=(%.2f,%.2f,%.2f)]",
                    helper.getTick(), helper.getLevel().getGameTime(), judgmentSource.controllerAge(), judgmentSource.isRemoved(), judgmentSource.leaseValid(),
                    judgmentSource.discharges(), judgmentSource.returned(), judgmentReceipts.quote(target.getUUID()), lastJudgmentHarm,
                    actor.distanceTo(target), actor.distanceTo(judgmentAlly), PowerCombat.hasLoadedLineOfSight(actor, target),
                    PowerCombat.hasLoadedLineOfSight(actor, judgmentAlly), NativeHunterAccess.isValidTarget(actor, target), target.invulnerableTime,
                    actor.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue(), actor.getAttributeValue(Attributes.MOVEMENT_SPEED),
                    actor.getX(), actor.getY(), actor.getZ(), target.getX(), target.getY(), target.getZ(), judgmentAlly.getX(), judgmentAlly.getY(), judgmentAlly.getZ());
        }
        void judgmentTimeline(MonarchJudgmentDomain source, java.util.NavigableMap<Integer, Runnable> timeline, Runnable expired) {
            // Schedule one bounded observation sequence up front. Re-adding several parallel polling callbacks
            // while GameTestInfo iterates its open hash map can skip scheduled observations during rehashing.
            helper.onEachTick(() -> {
                if (closed) return;
                guard(() -> {
                    if (source.controllerAge() != judgmentObservedAge) {
                        judgmentObservedAge = source.controllerAge();
                        captureJudgment("observed");
                    }
                    var next = timeline.firstEntry();
                    String phase = "expected=" + (next == null ? "expiry" : next.getKey()) + ", age=" + source.controllerAge()
                            + ", testTick=" + helper.getTick() + ", worldTick=" + helper.getLevel().getGameTime()
                            + ", removed=" + source.isRemoved() + ", lease=" + source.leaseValid()
                            + ", discharges=" + source.discharges();
                    if (next != null) {
                        helper.assertTrue(!source.isRemoved(), "The original paid Judgment source survives its observed phase: " + phase);
                        if (source.controllerAge() >= next.getKey()) {
                            helper.assertTrue(source.controllerAge() < next.getKey() + 3,
                                    "The single native Judgment observation remains bounded: " + phase);
                            timeline.pollFirstEntry().getValue().run();
                        }
                    } else if (source.isRemoved()) {
                        helper.assertTrue(source.controllerAge() > 180, "The original finite source expires at its actual lifetime: " + phase);
                        expired.run();
                    }
                });
            });
        }
        void assertSavedEvidence() {
            var profile = (SocietyHunterProfile) fixture.profile;
            var loaded = SocietyHunterProfile.load(profile.save());
            helper.assertTrue(((NativeGrowthCarrier) (Object) loaded).hg$getPowers().portfolio()
                            .equals(((NativeGrowthCarrier) fixture.profile).hg$getPowers().portfolio()),
                    "The original native profile serializer retains the real individual certificate evidence");
        }
        void policy(PowerPolicy value) {
            var server = helper.getLevel().getServer();
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), value);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(value), "The isolated fixture policy commits through the real world owner");
        }
        void later(int ticks, Runnable work) { helper.runAfterDelay(ticks, () -> { if (!closed) guard(work); }); }
        void guard(Runnable work) { try { work.run(); } catch (RuntimeException | Error failure) {
            if (!judgmentTrace.isEmpty()) LOGGER.error("HG_JUDGMENT_CAUSAL_TRACE {}", judgmentTrace);
            close(); throw failure;
        } }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return;
            closed = true;
            try { if (fixture != null) fixture.close(); extras.forEach(LivingEntity::discard); }
            finally {
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                policy(original);
            }
        }
    }
}
