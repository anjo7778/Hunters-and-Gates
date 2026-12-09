package com.huntersandgates.test;

import com.huntersandgates.families.destruction.DestructionBreath;
import com.huntersandgates.families.destruction.DestructionBreathRules;
import com.huntersandgates.families.sans.MonarchJudgmentDomain;
import com.huntersandgates.families.sans.MonarchJudgmentRules;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchLineages;
import com.huntersandgates.monarch.MonarchResearch;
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
    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_destruction_native", timeoutTicks = 130)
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
            scene.prepareBreathGeometry();
            helper.assertTrue(MonarchResearch.mayEarn(scene.fixture.hunter, "destruction")
                            && MonarchLineages.withCertificates(scene.fixture.hunter, "destruction", java.util.List.of()).stream()
                            .anyMatch(challenge -> challenge.id().equals(MonarchLineages.DRAGON_HEART)),
                    "The actual claimed owner is independently admitted to future Heart research before its paid cast" + scene.breathDiagnostic());
            helper.assertTrue(!scene.progress().evidence().containsKey(MonarchLineages.DRAGON_HEART)
                            && !scene.progress().completed().contains(MonarchLineages.DRAGON_HEART),
                    "The real combat scene begins with no unearned Heart evidence" + scene.breathDiagnostic());
            float initialHealth = scene.fixture.target.getHealth();
            scene.cast(breath);
            scene.observeBreath();
            var source = scene.breathSource;
            float[] first = {0};
            var timeline = new java.util.TreeMap<Integer, Runnable>();
            timeline.put(30, () -> {
                helper.assertTrue(source.volleys() == 1,
                        "The retained paid source has fired exactly its first native age-twenty-four volley" + scene.breathDiagnostic());
                first[0] = scene.fixture.target.getHealth();
                helper.assertTrue(source.hits() == 1 && first[0] < initialHealth,
                        "The first actual sovereign volley confirms real native hostile damage" + scene.breathDiagnostic());
                helper.assertTrue(MonarchResearch.mayEarn(scene.fixture.hunter, "destruction"),
                        "Independent Heart research admission remains active at the observed combat outcome" + scene.breathDiagnostic());
                var evidence = scene.progress().evidence().get(MonarchLineages.DRAGON_HEART);
                helper.assertTrue(evidence != null && evidence.outcomes() == 1,
                        "The confirmed paid breath produces exactly one filtered Heart outcome in its native portfolio" + scene.breathDiagnostic());
                scene.fixture.target.clearFire();
                scene.moveBreathTarget(-8, "escaped behind the original direction");
                scene.fixture.hunter.setTarget(scene.fixture.target);
                var aim = scene.fixture.target.getEyePosition().subtract(scene.fixture.hunter.getEyePosition());
                scene.fixture.hunter.setYRot((float) Math.toDegrees(Math.atan2(-aim.x, aim.z)));
                scene.fixture.hunter.setXRot((float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance())));
                helper.assertTrue(PowerCombat.aim(scene.fixture.hunter).dot(scene.breathDirection) < 0 && !scene.breathCoversTarget(),
                        "The real Hunter aims behind the committed cone while the actual hostile physically escapes it" + scene.breathDiagnostic());
            });
            timeline.put(50, () -> {
                helper.assertTrue(source.volleys() == 2 && source.hits() == 1 && scene.fixture.target.getHealth() == first[0],
                        "Turning the Hunter cannot redirect the second native volley into the escaped hostile" + scene.breathDiagnostic());
                scene.moveBreathTarget(12, "returned in front of the original direction");
                helper.assertTrue(scene.breathCoversTarget(),
                        "The actual returning hostile re-enters the unchanged cone from its current owner position" + scene.breathDiagnostic());
            });
            timeline.put(72, () -> {
                helper.assertTrue(!source.isRemoved() && source.leaseValid() && source.volleys() == 3 && source.hits() == 2
                                && scene.fixture.target.getHealth() < first[0],
                        "Three finite volleys include the actual escaped miss and the returning target's real third impact" + scene.breathDiagnostic());
                var evidence = scene.progress().evidence().get(MonarchLineages.DRAGON_HEART);
                helper.assertTrue(evidence != null && evidence.outcomes() == 1
                                && !scene.progress().completed().contains(MonarchLineages.DRAGON_HEART),
                        "Repeated damage to one opponent in one encounter cannot manufacture a completed dragon lineage" + scene.breathDiagnostic());
                scene.assertSavedEvidence();
            });
            scene.breathTimeline(timeline, () -> {
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(DestructionBreath.class, scene.fixture.hunter.getBoundingBox().inflate(30),
                                field -> field.ownedBy(scene.fixture.hunter)).isEmpty(),
                        "The original paid sovereign cone expires at its own finite lifetime" + scene.breathDiagnostic());
                scene.finish();
            });
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_monarch_evolution_native", timeoutTicks = 100)
    public static void evolutionRequiresLearnedBeastsBeforeAnyDeployment(GameTestHelper helper) {
        var scene = new Scene(helper, "adaptation");
        scene.guard(() -> {
            scene.setup();
            scene.observeEvolutionMelee();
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
            scene.captureEvolutionMelee("paid_form_initial_geometry", null, null, 0, false);
            scene.later(12, () -> {
                scene.captureEvolutionMelee("before_original_native_melee", null, null, 0, false);
                boolean landed = scene.fixture.hunter.doHurtTarget(scene.fixture.target);
                scene.captureEvolutionMelee("after_original_native_melee", landed, null, 0, false);
                helper.assertTrue(landed, "A genuine native melee hit lands during the paid evolving form" + scene.evolutionDiagnostic());
            });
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
            // Bound this accounting fixture with real non-occluding terrain so
            // autonomous melee cannot keep the verdict victim in hurt immunity.
            // AI, actual damage and the original hurt window remain enabled.
            scene.inside = scene.fixture.hunter.position().add(0, 0, 5);
            scene.fixture.target.teleportTo(scene.inside.x, scene.inside.y, scene.inside.z);
            scene.judgmentTerrain();
            var ally = EntityType.WOLF.create(helper.getLevel());
            helper.assertTrue(ally != null, "A real native allied companion can be created");
            ally.setOwnerUUID(scene.fixture.hunter.getUUID());
            ally.setTame(true, false);
            ally.setNoAi(true);
            ally.setNoGravity(true);
            ally.setPos(scene.fixture.hunter.position().add(.8, 0, 4));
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
        final java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> judgmentBlocks = new java.util.LinkedHashMap<>();
        ManagedFamilyFixture fixture;
        Vec3 inside;
        MonarchJudgmentDomain judgmentSource;
        MonarchJudgmentRules judgmentReceipts;
        LivingEntity judgmentAlly;
        JudgmentDamageObservation judgmentDamageObservation;
        final java.util.ArrayDeque<String> judgmentTrace = new java.util.ArrayDeque<>();
        int judgmentObservedAge = -1;
        float lastJudgmentHarm;
        DestructionBreath breathSource;
        Vec3 breathDirection;
        double breathGroundY;
        final java.util.ArrayDeque<String> breathTrace = new java.util.ArrayDeque<>();
        int breathObservedAge = -1;
        final java.util.ArrayList<String> evolutionTrace = new java.util.ArrayList<>();
        int evolutionTraceErrors;
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> evolutionIncomingHigh, evolutionIncomingLow;
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post> evolutionDamagePost;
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
        void judgmentTerrain() {
            var feet = BlockPos.containing(fixture.hunter.position());
            for (var at : java.util.List.of(feet, feet.above())) {
                judgmentBlocks.put(at, helper.getLevel().getBlockState(at));
                helper.getLevel().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState());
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
        void observeEvolutionMelee() {
            // Observe only the original Hunter's actual damage against its original hostile.
            // Native AI, damage decisions, hurt windows and the single tick-twelve attack remain unchanged.
            evolutionIncomingHigh = event -> {
                if (!closed && event.getEntity() == fixture.target && event.getSource().getEntity() == fixture.hunter)
                    captureEvolutionMelee("incoming_high", null, event.getSource(), event.getAmount(), event.isCanceled());
            };
            evolutionIncomingLow = event -> {
                if (!closed && event.getEntity() == fixture.target && event.getSource().getEntity() == fixture.hunter)
                    captureEvolutionMelee("incoming_low", null, event.getSource(), event.getAmount(), event.isCanceled());
            };
            evolutionDamagePost = event -> {
                if (!closed && event.getEntity() == fixture.target && event.getSource().getEntity() == fixture.hunter)
                    captureEvolutionMelee("damage_post", null, event.getSource(), event.getNewDamage(), false);
            };
            var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
            bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, true,
                    net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, evolutionIncomingHigh);
            bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true,
                    net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, evolutionIncomingLow);
            bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false,
                    net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post.class, evolutionDamagePost);
            captureEvolutionMelee("before_original_qualification", null, null, 0, false);
        }
        void captureEvolutionMelee(String phase, Boolean returned, net.minecraft.world.damagesource.DamageSource source, float amount, boolean canceled) {
            try {
                var actor = fixture.hunter; var target = fixture.target; var row = new LinkedHashMap<String, Object>();
                row.put("phase", phase); row.put("game_tick", helper.getLevel().getGameTime()); row.put("actor_tick", actor.tickCount);
                row.put("actor", actor.getStringUUID()); row.put("target", target.getStringUUID());
                row.put("actor_position", java.util.List.of(actor.getX(), actor.getY(), actor.getZ()));
                row.put("target_position", java.util.List.of(target.getX(), target.getY(), target.getZ()));
                row.put("actor_target_is_original", actor.getTarget() == target); row.put("actor_no_ai", actor.isNoAi());
                row.put("attack_damage", actor.getAttributeValue(Attributes.ATTACK_DAMAGE)); row.put("native_fatigue", fixture.fatigue());
                row.put("target_health", target.getHealth()); row.put("target_max_health", target.getMaxHealth());
                row.put("target_alive", target.isAlive()); row.put("target_removed", target.isRemoved());
                row.put("target_invulnerable_time", target.invulnerableTime); row.put("target_hurt_time", target.hurtTime);
                var last = target.getLastDamageSource(); row.put("last_damage_source", last == null ? "none" : last.getMsgId());
                if (returned != null) row.put("original_melee_return", returned);
                if (source != null) {
                    row.put("damage_source", source.getMsgId()); row.put("amount", amount); row.put("canceled", canceled);
                    var direct = source.getDirectEntity(); row.put("direct_entity", direct == null ? "none" : direct.getStringUUID());
                }
                String value = new com.google.gson.Gson().toJson(row);
                if (value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 1400) { evolutionTraceErrors++; return; }
                if (evolutionTrace.size() == 8) evolutionTrace.remove(2); // First two and latest six; no unbounded event history.
                evolutionTrace.add(value);
            } catch (RuntimeException failure) { evolutionTraceErrors++; }
        }
        String evolutionDiagnostic() { return " evolution_observer_errors=" + evolutionTraceErrors + " native_melee_trace=" + evolutionTrace; }
        void closeEvolutionObservation() {
            for (Object observer : new Object[]{evolutionIncomingHigh, evolutionIncomingLow, evolutionDamagePost})
                if (observer != null) try { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(observer); }
                catch (RuntimeException failure) { evolutionTraceErrors++; }
            if (!evolutionTrace.isEmpty()) LOGGER.info("HG_MONARCH_EVOLUTION_NATIVE_MELEE {}", evolutionDiagnostic());
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.hunter).orElseThrow().families().get(family); }
        PowerCatalog.Ability ability(String id) { return PowerCatalog.get().abilities().get(id); }
        MonarchJudgmentDomain domain() {
            return helper.getLevel().getEntitiesOfClass(MonarchJudgmentDomain.class, fixture.hunter.getBoundingBox().inflate(8),
                    field -> field.ownedBy(fixture.hunter)).stream().findFirst().orElseThrow();
        }
        /** Only this ranged-breath scene uses the reserved arena's interior. Other family fixtures are unchanged. */
        void prepareBreathGeometry() {
            var actorPoint = helper.absoluteVec(new Vec3(12.5, 2, 12.5));
            breathGroundY = actorPoint.y;
            var targetPoint = actorPoint.add(new Vec3(1, 0, 1).normalize().scale(12));
            moveBreathBody(fixture.hunter, actorPoint, "initial caster");
            moveBreathBody(fixture.target, targetPoint, "initial ranged hostile");
            fixture.hunter.setDeltaMovement(Vec3.ZERO);
            fixture.target.setDeltaMovement(Vec3.ZERO);
            fixture.hunter.setTarget(fixture.target);
            var profile = (SocietyHunterProfile) fixture.profile;
            profile.presenceX = actorPoint.x;
            profile.presenceY = actorPoint.y;
            profile.presenceZ = actorPoint.z;
            var nativeFixture = (NativeSocietyCombatGameTests.Fixture) fixture.nativeFixture;
            nativeFixture.observer().player.connection.teleport(actorPoint.x, actorPoint.y, actorPoint.z - 3, 0, 0);
            helper.assertTrue(NativeHunterAccess.isValidTarget(fixture.hunter, fixture.target)
                            && PowerCombat.hasLoadedLineOfSight(fixture.hunter, fixture.target)
                            && Math.abs(fixture.hunter.distanceTo(fixture.target) - 12) < .01,
                    "The charged breath begins with its actual hostile at a controlled ranged distance inside the reserved arena" + breathDiagnostic());
            captureBreath("prepared actual ranged geometry");
        }
        void observeBreath() {
            var sources = helper.getLevel().getEntitiesOfClass(DestructionBreath.class, fixture.hunter.getBoundingBox().inflate(24),
                    field -> field.ownedBy(fixture.hunter) && field.sourceAbility().equals("monarch_destruction_breath"));
            helper.assertTrue(sources.size() == 1 && sources.getFirst().leaseValid(),
                    "The genuine paid cast admits exactly one retained breath controller" + breathDiagnostic());
            breathSource = sources.getFirst();
            try {
                // Read the committed direction; never alter the actual controller's geometry or clock.
                var field = DestructionBreath.class.getDeclaredField("direction");
                field.setAccessible(true);
                breathDirection = (Vec3) field.get(breathSource);
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError("Cannot observe the original paid breath direction", failure);
            }
            helper.assertTrue(breathCoversTarget(),
                    "The actual locked direction initially covers its genuinely admitted native hostile" + breathDiagnostic());
            captureBreath("captured original paid source");
        }
        void moveBreathBody(LivingEntity body, Vec3 point, String phase) {
            var box = body.getBoundingBox().move(point.subtract(body.position()));
            var bounds = helper.getBounds();
            helper.assertTrue(bounds.contains(box.minX + .001, box.minY + .001, box.minZ + .001)
                            && bounds.contains(box.maxX - .001, box.maxY - .001, box.maxZ - .001),
                    "The complete physical breath body remains inside its reserved arena: " + phase + " destination=" + point + " body=" + box + " arena=" + bounds);
            var feet = BlockPos.containing(point);
            helper.assertTrue(helper.getLevel().hasChunkAt(feet),
                    "The actual breath destination is already loaded: " + phase + " destination=" + point);
            helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), body, box),
                    "The actual breath destination has clear whole-body collision: " + phase + " destination=" + point
                            + " feetBlock=" + helper.getLevel().getBlockState(feet) + " below=" + helper.getLevel().getBlockState(feet.below()));
            var chunk = new ChunkPos(BlockPos.containing(point));
            if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) {
                helper.getLevel().setChunkForced(chunk.x, chunk.z, true);
                forced.add(chunk);
            }
            body.teleportTo(point.x, point.y, point.z);
        }
        void moveBreathTarget(double signedDistance, String phase) {
            // The original eye-to-eye ray has a small vertical component because
            // these native bodies have different eye heights. Moving backwards
            // along that 3D ray can bury a grounded fixture in the arena floor.
            // Walk the controlled hostile along its horizontal direction while
            // checking the actual unchanged 3D production cone separately.
            var horizontal = breathDirection.multiply(1, 0, 1).normalize();
            var point = new Vec3(fixture.hunter.getX(), breathGroundY, fixture.hunter.getZ()).add(horizontal.scale(signedDistance));
            moveBreathBody(fixture.target, point, phase);
            fixture.target.setDeltaMovement(Vec3.ZERO);
            helper.assertTrue(PowerCombat.hasLoadedLineOfSight(fixture.hunter, fixture.target),
                    "The scripted cone counterplay retains real loaded line of sight: " + phase + breathDiagnostic());
            captureBreath(phase);
        }
        boolean breathCoversTarget() {
            if (breathDirection == null) return false;
            var delta = fixture.target.getEyePosition().subtract(fixture.hunter.getEyePosition());
            return DestructionBreathRules.covered(delta.lengthSqr(), delta.dot(breathDirection))
                    && PowerCombat.hasLoadedLineOfSight(fixture.hunter, fixture.target);
        }
        String breathDiagnostic() {
            var actor = fixture.hunter;
            var target = fixture.target;
            var evidence = progress().evidence().get(MonarchLineages.DRAGON_HEART);
            var profile = (SocietyHunterProfile) fixture.profile;
            return String.format(java.util.Locale.ROOT,
                    " [test=%d world=%d age=%d removed=%s lease=%s volleys=%d hits=%d hp=%.2f evidence=%d targets=%d encounters=%d research=%s earned=%s effective=%s life=%s operation=%s injury=%d distance=%.2f covered=%s los=%s valid=%s invulnerability=%d speed=%.3f/%.3f caster=(%.2f,%.2f,%.2f) hostile=(%.2f,%.2f,%.2f)]",
                    helper.getTick(), helper.getLevel().getGameTime(), breathSource == null ? -1 : breathSource.controllerAge(),
                    breathSource == null || breathSource.isRemoved(), breathSource != null && breathSource.leaseValid(),
                    breathSource == null ? -1 : breathSource.volleys(), breathSource == null ? -1 : breathSource.hits(), target.getHealth(),
                    evidence == null ? -1 : evidence.outcomes(), evidence == null ? 0 : evidence.targets().size(), evidence == null ? 0 : evidence.encounters().size(),
                    MonarchResearch.mayEarn(actor, "destruction"), PowerProgression.earned(actor, family), PowerProgression.effective(actor, family),
                    profile.status, profile.operationalState, profile.injuryDaysRemaining, actor.distanceTo(target), breathCoversTarget(),
                    PowerCombat.hasLoadedLineOfSight(actor, target), NativeHunterAccess.isValidTarget(actor, target), target.invulnerableTime,
                    actor.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue(), actor.getAttributeValue(Attributes.MOVEMENT_SPEED),
                    actor.getX(), actor.getY(), actor.getZ(), target.getX(), target.getY(), target.getZ());
        }
        void captureBreath(String phase) {
            if (breathTrace.size() == 24) breathTrace.removeFirst();
            breathTrace.addLast(phase + breathDiagnostic());
        }
        void breathTimeline(java.util.NavigableMap<Integer, Runnable> timeline, Runnable expired) {
            helper.onEachTick(() -> {
                if (closed) return;
                guard(() -> {
                    int age = breathSource.controllerAge();
                    if (age != breathObservedAge) {
                        breathObservedAge = age;
                        if (age <= 1 || age >= 22 && age % 20 >= 2 && age % 20 <= 6 || age >= 79)
                            captureBreath("observed native phase");
                    }
                    var next = timeline.firstEntry();
                    if (next != null) {
                        helper.assertTrue(!breathSource.isRemoved() && breathSource.leaseValid(),
                                "The original paid breath survives until its bounded observed milestone" + breathDiagnostic());
                        if (age >= next.getKey()) {
                            helper.assertTrue(age < next.getKey() + 3,
                                    "The single breath observer follows actual controller age without replacing native cadence" + breathDiagnostic());
                            timeline.pollFirstEntry().getValue().run();
                        }
                    } else if (breathSource.isRemoved()) {
                        helper.assertTrue(age > DestructionBreathRules.LIFETIME,
                                "The same paid source ends at its authored finite lifetime" + breathDiagnostic());
                        expired.run();
                    }
                });
            });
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
            judgmentDamageObservation = JudgmentDamageObservation.start(helper, fixture.hunter, fixture.target,
                    judgmentSource, judgmentReceipts);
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
                        if (judgmentDamageObservation != null && source.controllerAge() > 0 && source.controllerAge() % 20 == 0)
                            judgmentDamageObservation.observePulseAge();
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
            if (judgmentDamageObservation != null) {
                LOGGER.error("HG_JUDGMENT_DAMAGE_TRACE {}", judgmentDamageObservation.failureReport());
                judgmentDamageObservation.retainFailureFields();
            }
            if (!breathTrace.isEmpty()) LOGGER.error("HG_DESTRUCTION_CAUSAL_TRACE {}", breathTrace);
            close(); throw failure;
        } }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return;
            closed = true;
            if (judgmentDamageObservation != null) judgmentDamageObservation.close();
            closeEvolutionObservation();
            try { if (fixture != null) fixture.close(); extras.forEach(LivingEntity::discard); }
            finally {
                judgmentBlocks.forEach((at, state) -> helper.getLevel().setBlockAndUpdate(at, state));
                judgmentBlocks.clear();
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                policy(original);
            }
        }
    }
}
