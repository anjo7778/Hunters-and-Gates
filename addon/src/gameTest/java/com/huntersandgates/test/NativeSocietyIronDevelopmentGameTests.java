package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.IronDefense;
import com.huntersandgates.monarch.IronDefenseRules;
import com.huntersandgates.monarch.MonarchIronDevelopment;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.test.monarch.MonarchLineageFixture;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Genuine Society owners and paid casts; advanced benefit fixtures are explicitly separate from real earning evidence. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyIronDevelopmentGameTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    @GameTest(template = "formation_arena", batch = "iron_development_native_rampart", timeoutTicks = 175)
    public static void paidInterpositionSharesTheOriginalReserveAndRejectsFlanksAndIndirectArrows(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup(true);
            scene.ally = scene.wolf(new Vec3(0, 0, -2));
            scene.line();
            int initialFatigue = scene.fixture.fatigue();
            helper.assertTrue(PowerEngine.execute(scene.fixture.hunter, scene.ability(MonarchTechniques.IRON_REBUKE)),
                    "An explicitly observed unpaid compatibility source can be compared to the genuine native cast");
            float before = scene.ally.getHealth();
            scene.ally.hurt(scene.ally.damageSources().mobAttack(scene.fixture.target), 4);
            helper.assertTrue(scene.ally.getHealth() < before && scene.reserve() == 36 && scene.payments.isEmpty(),
                    "An unpaid source cannot intercede for an ally or spend a manufactured defense receipt");
            PowerRuntime.clear(scene.fixture.hunter);
            helper.assertTrue(scene.fixture.fatigue() == initialFatigue, "Clearing an unpaid comparison invents no native fatigue refund");
            scene.paid(MonarchTechniques.IRON_REBUKE);
            double[] protectedTotal = {0};
            int[] arrowBefore = {0};
            var timeline = new TreeMap<Integer, Runnable>();
            timeline.put(25, () -> {
                scene.line();
                double reserve = scene.reserve();
                scene.ally.hurt(scene.ally.damageSources().mobAttack(scene.fixture.target), 8);
                protectedTotal[0] += reserve - scene.reserve();
                helper.assertTrue(protectedTotal[0] > 0 && scene.last().after() < scene.last().before()
                                && Math.abs(scene.last().before() - scene.last().after() - protectedTotal[0]) < .001,
                        "Actual direct hostile harm is reduced by exactly the original paid source's reserve debit" + scene.brief());
            });
            timeline.put(50, () -> {
                scene.line(); scene.move(scene.fixture.target, scene.fixture.hunter.position().add(3, 0, 0));
                double reserve = scene.reserve();
                scene.ally.hurt(scene.ally.damageSources().mobAttack(scene.fixture.target), 8);
                helper.assertTrue(scene.reserve() == reserve && scene.last().after() == scene.last().before(),
                        "A genuine attack around the defender's flank bypasses positional ally protection");
            });
            timeline.put(75, () -> {
                scene.line(); arrowBefore[0] = scene.incoming.size();
                var arrow = new Arrow(EntityType.ARROW, helper.getLevel());
                arrow.setOwner(scene.fixture.target); arrow.setNoGravity(true); arrow.setBaseDamage(2);
                arrow.setPos(scene.ally.getEyePosition().add(3, 0, 0)); arrow.setDeltaMovement(-.8, 0, 0);
                helper.assertTrue(helper.getLevel().addFreshEntity(arrow), "A real hostile arrow enters from the ally's flank while its shooter stands in front");
                scene.extras.add(arrow);
            });
            timeline.put(95, () -> helper.assertTrue(scene.incoming.subList(arrowBefore[0], scene.incoming.size()).stream()
                            .anyMatch(hit -> hit.indirect() && hit.after() > 0 && hit.before() == hit.after()),
                    "The actual indirect arrow is not blocked using its remote shooter's misleading position" + scene.brief()));
            timeline.put(115, () -> {
                scene.line(); double reserve = scene.reserve();
                scene.ally.hurt(scene.ally.damageSources().mobAttack(scene.fixture.target), 400);
                protectedTotal[0] += reserve - scene.reserve();
                helper.assertTrue(Math.abs(protectedTotal[0] - 36) < .001 && scene.reserve() == 0 && scene.ally.isAlive(),
                        "Repeated real ally protection exhausts the same whole-cast thirty-six-point reserve" + scene.brief());
            });
            timeline.put(140, () -> {
                scene.line(); scene.ally.hurt(scene.ally.damageSources().mobAttack(scene.fixture.target), 8);
                helper.assertTrue(scene.last().after() == scene.last().before()
                                && !PowerRuntime.activeTechniques(scene.fixture.hunter, PowerCatalog.Operator.BARRIER).contains(MonarchTechniques.IRON_REBUKE)
                                && scene.payments.size() == 1,
                        "Exhaustion retires the source and further harm cannot refill its guard or counter");
                scene.saved(); scene.finish();
            });
            scene.timeline(timeline);
        });
    }

    @GameTest(template = "formation_arena", batch = "iron_development_native_counter", timeoutTicks = 175)
    public static void realNativeMeleeSpendsOneAggressorsImpactOnABoundedBreach(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup(true);
            scene.ally = scene.wolf(new Vec3(0, 0, -2));
            var second = scene.husk(new Vec3(8, 0, 5));
            var third = scene.husk(new Vec3(9, 0, 5));
            var extra = scene.husk(new Vec3(10, 0, 5));
            // This counter scenario needs ordinary ground friction and gravity.
            // The baseline hovering fixture otherwise carries a genuine knockback
            // beyond the reviewed five-block receipt range before native melee.
            // GameTest helper coordinates start at the structure block, one
            // below the template. Its y=0 stone layer occupies bounds.minY.
            double ground = helper.getBounds().minY + 1;
            for (var body : List.of(scene.fixture.hunter, scene.fixture.target, scene.ally, second, third, extra)) {
                body.setNoGravity(false);
                scene.move(body, new Vec3(body.getX(), ground, body.getZ()));
                var support = body.blockPosition().below();
                helper.assertTrue(helper.getLevel().hasChunkAt(support)
                                && helper.getLevel().getBlockState(support).isFaceSturdy(helper.getLevel(), support, net.minecraft.core.Direction.UP),
                        "The complete grounded counter scene stands above its actual native template support surface");
            }
            var profile = (SocietyHunterProfile) scene.fixture.profile;
            profile.presenceY = scene.fixture.hunter.getY();
            scene.paid(MonarchTechniques.IRON_REBUKE);
            long began = scene.now(); long[] funded = {-1}, discharged = {-1};
            double[] impact = {0}; int[] nativeHitsAfterCounter = {0};
            float[] allyAfterProtection = {-1};
            helper.onEachTick(() -> { if (!scene.closed) scene.guard(() -> {
                long elapsed = scene.now() - began;
                scene.traceCounter("before_tick");
                if (funded[0] >= 0 && discharged[0] < 0 && scene.breachDamage.isEmpty())
                    helper.assertTrue(scene.fixture.hunter.distanceToSqr(scene.fixture.target) <= 25
                                    && PowerCombat.hasLoadedLineOfSight(scene.fixture.hunter, scene.fixture.target),
                            "The grounded counter opportunity must retain real sight and range until native melee" + scene.brief());
                if (funded[0] < 0 && elapsed >= 8) {
                    // Observe the intended ally-protection -> native counter path.
                    // A Hunter's own native defenses may legitimately prevent an
                    // incoming self-hit from ever reaching the Rebuke reserve.
                    scene.line();
                    var hunter = scene.fixture.hunter; var hostile = scene.fixture.target;
                    helper.assertTrue(PowerTargets.ally(hunter, scene.ally) && NativeHunterAccess.isValidTarget(hunter, hostile)
                                    && hunter.distanceToSqr(scene.ally) <= 16 && hostile.distanceToSqr(hunter) < hostile.distanceToSqr(scene.ally)
                                    && hunter.getBoundingBox().inflate(.7, .4, .7).clip(hostile.getEyePosition(), scene.ally.getEyePosition()).isPresent()
                                    && PowerCombat.hasLoadedLineOfSight(hunter, scene.ally) && PowerCombat.hasLoadedLineOfSight(hunter, hostile)
                                    && PowerRuntime.hasPaidMonarchOutcomeSource(hunter, MonarchTechniques.IRON_REBUKE),
                            "The paid native defender physically interposes on a genuine direct attack against its recognized ally");
                    double reserve = scene.reserve();
                    int incoming = scene.incoming.size(), actual = scene.allyDamage.size();
                    float health = scene.ally.getHealth();
                    scene.ally.hurt(scene.ally.damageSources().mobAttack(hostile), 8);
                    double prevented = reserve - scene.reserve();
                    scene.traceCounter("after_ally_protection_prevented=" + prevented);
                    helper.assertTrue(prevented > 0 && scene.incoming.size() == incoming + 1 && scene.allyDamage.size() == actual + 1
                                    && !scene.last().indirect() && scene.last().after() > 0
                                    && Math.abs(scene.last().before() - scene.last().after() - prevented) < .001
                                    && scene.allyDamage.getLast() > 0 && scene.ally.getHealth() < health,
                            "The actual ally Incoming and Post damage receipts prove positive mitigation purchased from this same paid reserve" + scene.brief());
                    funded[0] = scene.now(); impact[0] = prevented * .25;
                    allyAfterProtection[0] = scene.ally.getHealth();
                    scene.move(scene.fixture.target, scene.fixture.hunter.position().add(0, 0, 2));
                    scene.move(second, scene.fixture.hunter.position().add(1.7, 0, 2));
                    scene.move(third, scene.fixture.hunter.position().add(-1.7, 0, 2));
                    scene.move(extra, scene.fixture.hunter.position().add(0, 0, 4.8));
                    scene.move(scene.ally, scene.fixture.hunter.position().add(0, 0, 3.2));
                    scene.traceCounter("after_protection_geometry");
                }
                if (funded[0] >= 0 && discharged[0] < 0 && scene.now() - funded[0] >= 22 && scene.fixture.target.invulnerableTime <= 0) {
                    scene.move(scene.fixture.target, scene.fixture.hunter.position().add(0, 0, 2));
                    scene.traceCounter("before_native_melee");
                    scene.fixture.hunter.doHurtTarget(scene.fixture.target);
                    scene.traceCounter("after_native_melee");
                }
                if (discharged[0] < 0 && !scene.breachDamage.isEmpty()) {
                    discharged[0] = scene.now(); nativeHitsAfterCounter[0] = scene.nativeMelee;
                    helper.assertTrue(scene.nativeMelee > 0 && scene.breachDamage.size() == 2
                                    && !scene.breachDamage.containsKey(scene.fixture.target.getUUID())
                                    && !scene.breachDamage.containsKey(scene.ally.getUUID())
                                    && scene.breachDamage.values().stream().mapToDouble(Double::doubleValue).sum() <= impact[0] + .001
                                    && scene.counterForces.stream().anyMatch(force -> Math.abs(force - Math.min(.8, .2 + impact[0] * .1)) < .0001),
                            "One confirmed native melee counter spends its finite aggressor receipt, shoves through native knockback, and hits at most two other hostiles" + scene.brief());
                }
                if (discharged[0] >= 0 && scene.now() - discharged[0] >= 25 && scene.fixture.target.invulnerableTime <= 0) {
                    scene.move(scene.fixture.target, scene.fixture.hunter.position().add(0, 0, 2));
                    scene.fixture.hunter.doHurtTarget(scene.fixture.target);
                    if (scene.nativeMelee > nativeHitsAfterCounter[0]) {
                        helper.assertTrue(scene.breachEvents == 2 && scene.ally.getHealth() == allyAfterProtection[0],
                                "Further real weapon hits cannot replay the spent protection receipt or add harm to the native ally");
                        int paid = scene.fixture.fatigue();
                        PowerCombat.clear(scene.fixture.hunter);
                        helper.assertTrue(PowerRuntime.activeCount(scene.fixture.hunter) == 0 && scene.fixture.fatigue() == paid,
                                "Lifecycle cleanup retires all remaining pressure without refunding native fatigue");
                        scene.finish();
                    }
                }
                helper.assertTrue(elapsed < 155 || scene.closed, "The original paid counter scene completes within its own finite source lifetime" + scene.brief());
            }); });
        });
    }

    @GameTest(template = "formation_arena", batch = "iron_development_native_earning", timeoutTicks = 90)
    public static void nativeManifestedWeaponOutcomeStartsTheOriginalSavedRampartRecord(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup(false);
            scene.paid(MonarchTechniques.IRON_MANIFESTATION);
            var timeline = new TreeMap<Integer, Runnable>();
            timeline.put(12, () -> {
                scene.move(scene.fixture.target, scene.fixture.hunter.position().add(0, 0, 2));
                scene.fixture.hunter.doHurtTarget(scene.fixture.target);
            });
            timeline.put(35, () -> {
                var progress = PowerProgression.get(scene.fixture.hunter).orElseThrow().families().get("super_strength");
                helper.assertTrue(scene.nativeMelee > 0
                                && progress.evidence().getOrDefault(MonarchIronDevelopment.LIVING_RAMPART, ChallengeProgress.EMPTY).outcomes() == 1
                                && progress.completed().stream().noneMatch(id -> id.startsWith("monarch_iron_"))
                                && !MonarchIronDevelopment.has(scene.fixture.hunter, MonarchIronDevelopment.BREACH_COUNTER),
                        "A real native weapon outcome starts Rampart without a synthetic certificate or premature Breach");
                scene.saved(); scene.finish();
            });
            scene.timeline(timeline);
        });
    }

    private static final class Scene implements AutoCloseable {
        record Incoming(float before, float after, boolean indirect) {}
        final GameTestHelper helper;
        final PowerPolicy original;
        final List<Entity> extras = new ArrayList<>();
        final List<NativeCastCommits.Receipt> payments = new ArrayList<>();
        final List<Incoming> incoming = new ArrayList<>();
        final List<Float> allyDamage = new ArrayList<>();
        final Map<LivingIncomingDamageEvent, Float> before = new IdentityHashMap<>();
        final Map<UUID, Double> breachDamage = new LinkedHashMap<>();
        final List<Double> counterForces = new ArrayList<>();
        final List<String> counterTrace = new ArrayList<>();
        final Set<ChunkPos> forced = new HashSet<>();
        ManagedFamilyFixture fixture;
        Wolf ally;
        MonarchLineageFixture.Scope advanced;
        NativeCastCommits.Subscription paymentObserver;
        PvpBatchFixture.Registration cleanup;
        int nativeMelee, breachEvents;
        boolean listening, closed;
        final Consumer<LivingIncomingDamageEvent> incomingBefore = event -> {
            if (!closed && event.getEntity() == ally && event.getSource().getEntity() == fixture.target) before.put(event, event.getAmount());
        };
        final Consumer<LivingIncomingDamageEvent> incomingAfter = event -> {
            var originalAmount = before.remove(event);
            if (!closed && originalAmount != null && !event.isCanceled()) incoming.add(new Incoming(originalAmount, event.getAmount(),
                    event.getSource().getDirectEntity() != event.getSource().getEntity()));
        };
        final Consumer<LivingDamageEvent.Post> damage = event -> {
            if (closed || fixture == null || event.getNewDamage() <= 0) return;
            if (event.getEntity() == ally && event.getSource().getEntity() == fixture.target
                    && event.getSource().getDirectEntity() == fixture.target && allyDamage.size() < 16)
                allyDamage.add(event.getNewDamage());
            if (event.getSource().getEntity() != fixture.hunter) return;
            if (event.getSource().getDirectEntity() == fixture.hunter && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)) {
                nativeMelee++;
                if (!counterTrace.isEmpty()) traceCounter("native_damage=" + event.getNewDamage());
            }
            if (IronDefense.countering()) { breachEvents++; breachDamage.merge(event.getEntity().getUUID(), (double) event.getNewDamage(), Double::sum); }
        };
        final Consumer<LivingKnockBackEvent> knocked = event -> {
            if (!closed && fixture != null && event.getEntity() == fixture.target && !event.isCanceled()) counterForces.add((double) event.getStrength());
        };
        Scene(GameTestHelper helper) { this.helper = helper; original = PowerPolicyServer.policy(helper.getLevel().getServer()); }
        void setup(boolean refinements) {
            cleanup = PvpBatchFixture.observe(helper, false, this::close);
            var families = new LinkedHashMap<>(original.families()); var family = families.get("super_strength");
            families.put("super_strength", new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, family.rarity(), family.playerWeight(), family.npcWeight(),
                    true, false, new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
            update(new PowerPolicy(families, original.playerPools(), original.npcPools(), original.npcMastery(), original.playerStart(), MonarchRules.legacy()));
            fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("super_strength").orElseThrow());
            helper.assertTrue(fixture.prepareForAbility(ability(MonarchTechniques.IRON_REBUKE)), "The actual saved native character completes original Monarch qualification");
            move(fixture.hunter, helper.absoluteVec(new Vec3(14.5, 2, 12.5)));
            var profile = (SocietyHunterProfile) fixture.profile;
            profile.presenceX = fixture.hunter.getX(); profile.presenceY = fixture.hunter.getY(); profile.presenceZ = fixture.hunter.getZ();
            fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); fixture.target.setHealth(1024);
            move(fixture.target, fixture.hunter.position().add(0, 0, 4));
            update(PowerPolicyServer.policy(helper.getLevel().getServer()).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
            if (refinements) {
                advanced = MonarchLineageFixture.prepareAdvanced(fixture.hunter, MonarchTechniques.IRON_REBUKE);
                helper.assertTrue(Boolean.FALSE.equals(advanced.evidence().get("progression_playthrough")),
                        "This effect test explicitly supplies earned certificates; the separate earning test supplies none");
            }
            paymentObserver = NativeCastCommits.observe(fixture.hunter, 200, payments::add).orElseThrow();
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, incomingBefore);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, incomingAfter);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, damage);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingKnockBackEvent.class, knocked);
            listening = true;
        }
        PowerCatalog.Ability ability(String id) { return PowerCatalog.get().abilities().get(id); }
        void paid(String id) {
            fixture.reacquireTrialTarget(fixture.target);
            int fatigue = fixture.fatigue(), receipts = payments.size();
            helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability(id)) && fixture.fatigue() > fatigue
                            && payments.size() == receipts + 1 && payments.getLast().paidAmount() > 0 && !payments.getLast().borrowed()
                            && fixture.cooldown(id) && PowerRuntime.hasPaidMonarchOutcomeSource(fixture.hunter, id),
                    "The exact native source commits original fatigue and cooldown once" + brief());
        }
        Wolf wolf(Vec3 offset) {
            var wolf = EntityType.WOLF.create(helper.getLevel());
            helper.assertTrue(wolf != null, "A native allied body can be created");
            wolf.setTame(true, false); wolf.setOwnerUUID(fixture.hunter.getUUID()); wolf.setNoAi(true); wolf.setNoGravity(true);
            wolf.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); wolf.setHealth(1024);
            wolf.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            move(wolf, fixture.hunter.position().add(offset));
            helper.assertTrue(helper.getLevel().addFreshEntity(wolf) && PowerTargets.ally(fixture.hunter, wolf),
                    "The original native ally predicate recognizes the real companion");
            extras.add(wolf); return wolf;
        }
        Husk husk(Vec3 offset) {
            var husk = EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(husk != null, "A real hostile body can be created");
            husk.setNoAi(true); husk.setNoGravity(true); husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); husk.setHealth(1024);
            move(husk, fixture.hunter.position().add(offset));
            helper.assertTrue(helper.getLevel().addFreshEntity(husk) && NativeHunterAccess.isValidTarget(fixture.hunter, husk), "The native owner recognizes the actual hostile");
            extras.add(husk); return husk;
        }
        void line() {
            move(fixture.target, fixture.hunter.position().add(0, 0, 2));
            move(ally, fixture.hunter.position().add(0, 0, -2));
            fixture.reacquireTrialTarget(fixture.target);
        }
        void move(LivingEntity body, Vec3 position) {
            var box = body.getBoundingBox().move(position.subtract(body.position())); var bounds = helper.getBounds();
            helper.assertTrue(bounds.contains(box.minX + .001, box.minY + .001, box.minZ + .001)
                            && bounds.contains(box.maxX - .001, box.maxY - .001, box.maxZ - .001),
                    "The complete actual Iron encounter stays inside its reserved arena");
            var chunk = new ChunkPos(BlockPos.containing(position));
            if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) { helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk); }
            body.teleportTo(position.x, position.y, position.z);
            helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), body, body.getBoundingBox()), "Controlled bodies occupy real loaded collision-free space");
        }
        /** Read-only original runtime reserve, never a replacement ledger or a mutated controller field. */
        double reserve() {
            try {
                Field active = PowerRuntime.class.getDeclaredField("ACTIVE"); active.setAccessible(true);
                var states = ((Map<?, ?>) active.get(null)).get(fixture.hunter);
                if (!(states instanceof List<?> list)) return 0;
                for (var state : list) {
                    Field source = state.getClass().getDeclaredField("lease"); source.setAccessible(true);
                    if (MonarchTechniques.IRON_REBUKE.equals(((PowerEngine.StepLease) source.get(state)).abilityId())) {
                        Field reserve = state.getClass().getDeclaredField("ironReserve"); reserve.setAccessible(true); return reserve.getDouble(state);
                    }
                }
                return 0;
            } catch (ReflectiveOperationException error) { throw new AssertionError("Cannot observe the original paid reserve", error); }
        }
        /** Read-only causal trace of the actual retained source and its private finite receipt owner. */
        void traceCounter(String phase) {
            if (counterTrace.size() >= 256 || fixture == null) return;
            try {
                var nativeState = com.huntersandgates.society.NativePowerStorage.state(fixture.hunter).orElseThrow();
                String source = "absent";
                Field active = PowerRuntime.class.getDeclaredField("ACTIVE"); active.setAccessible(true);
                var states = ((Map<?, ?>) active.get(null)).get(fixture.hunter);
                if (states instanceof List<?> list) for (var state : list) {
                    var lease = (PowerEngine.StepLease) read(state, "lease");
                    if (!MonarchTechniques.IRON_REBUKE.equals(lease.abilityId())) continue;
                    var defense = (IronDefense) read(state, "ironDefense");
                    var receipts = defense == null ? null : (IronDefenseRules) read(defense, "impacts");
                    source = "until=" + read(state, "until") + ",paid=" + read(state, "nativePaid")
                            + ",reserve=" + read(state, "ironReserve") + ",lease=" + lease.valid(fixture.hunter)
                            + ",owned=" + PowerRuntime.ownsIronDefense(fixture.hunter, lease, defense)
                            + ",credited=" + (receipts == null ? "none" : receipts.credited())
                            + ",bank=" + (receipts == null ? "none" : read(receipts, "impacts"));
                    break;
                }
                counterTrace.add(phase + " tick=" + now() + ",globalReady=" + nativeState.globalReadyAt()
                        + ",temp=" + MonarchIronDevelopment.has(fixture.hunter, MonarchIronDevelopment.TEMPERED_COUNTER)
                        + ",breach=" + MonarchIronDevelopment.has(fixture.hunter, MonarchIronDevelopment.BREACH_COUNTER)
                        + ",distance=" + fixture.hunter.distanceTo(fixture.target)
                        + ",los=" + PowerCombat.hasLoadedLineOfSight(fixture.hunter, fixture.target)
                        + ",hostile=" + NativeHunterAccess.isValidTarget(fixture.hunter, fixture.target)
                        + ",targetIFrames=" + fixture.target.invulnerableTime + ",nativeHits=" + nativeMelee
                        + ",owner=" + fixture.hunter.position() + ",target=" + fixture.target.position() + ",source={" + source + "}");
            } catch (ReflectiveOperationException error) { throw new AssertionError("Cannot inspect the original counter source", error); }
        }
        private static Object read(Object owner, String name) throws ReflectiveOperationException {
            Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner);
        }
        Incoming last() { return incoming.getLast(); }
        long now() { return helper.getLevel().getGameTime(); }
        void saved() {
            var original = (NativeGrowthCarrier) fixture.profile;
            var restored = (NativeGrowthCarrier) (Object) SocietyHunterProfile.load(((SocietyHunterProfile) fixture.profile).save());
            helper.assertTrue(original.hg$getPowers().portfolio().equals(restored.hg$getPowers().portfolio()),
                    "The original Society profile serializer retains earned refinement records exactly");
        }
        void timeline(TreeMap<Integer, Runnable> work) {
            long began = now();
            helper.onEachTick(() -> { if (!closed) guard(() -> {
                long elapsed = now() - began;
                while (!work.isEmpty() && elapsed >= work.firstKey()) work.pollFirstEntry().getValue().run();
            }); });
        }
        void update(PowerPolicy policy) {
            var server = helper.getLevel().getServer(); PowerPolicyServer.update(server, PowerPolicyServer.revision(server), policy);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(policy), "The disposable native policy uses its authoritative owner");
        }
        String brief() { return " [tick=" + now() + ", fatigue=" + (fixture == null ? -1 : fixture.fatigue()) + ", nativeHits=" + nativeMelee + ", breachHits=" + breachEvents + "]"; }
        void guard(Runnable work) {
            try { work.run(); } catch (RuntimeException | Error failure) {
                LOGGER.error("HG_NATIVE_IRON_TRACE failure={} incoming={} allyPost={} breach={} forces={} native={}", failure.getMessage(), incoming, allyDamage, breachDamage, counterForces,
                        fixture == null ? "none" : fixture.diagnostic(MonarchTechniques.IRON_REBUKE));
                if (!counterTrace.isEmpty()) LOGGER.error("HG_NATIVE_IRON_COUNTER_TIMELINE {}", counterTrace);
                close(); throw failure;
            }
        }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return; closed = true;
            if (paymentObserver != null) paymentObserver.close();
            if (listening) { NeoForge.EVENT_BUS.unregister(incomingBefore); NeoForge.EVENT_BUS.unregister(incomingAfter); NeoForge.EVENT_BUS.unregister(damage); NeoForge.EVENT_BUS.unregister(knocked); }
            try { PvpBatchFixture.cleanupAll(() -> { if (advanced != null) advanced.close(); },
                    () -> { if (fixture != null) fixture.close(); }, () -> extras.forEach(Entity::discard)); }
            finally {
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                try { update(original); } finally { if (cleanup != null) cleanup.close(); }
            }
        }
    }
}
