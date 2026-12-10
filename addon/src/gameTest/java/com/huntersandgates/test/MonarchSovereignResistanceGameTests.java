package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchResearch;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchSovereignResistance;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerPortfolioNbt;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real native player payment, control expiry and melee evidence. Prerequisite and learned-benefit setup are labelled separately. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchSovereignResistanceGameTests {
    private static final String FORM = MonarchTechniques.EVOLUTION_MANIFESTATION;
    private static final String ROOT = "sealing_1";

    @GameTest(template = "formation_arena", batch = PvpBatchFixture.SOVEREIGN_RESISTANCE_BATCH, setupTicks = 4, timeoutTicks = 530)
    public static void learnedResistanceUsesOnlyTheExactPaidFormAndCommittedHostileControl(GameTestHelper helper) {
        var scene = new PlayerScene(helper, true);
        scene.guard(() -> {
            scene.setup();
            scene.attacker = FamilyTestFixture.opposing(helper);
            scene.attacker.observeNativePresences();
            PowerProfiles.assignForTest(scene.attacker.player, PowerFamily.fromId("sealing").orElseThrow());
            PowerProfiles.ensureAwakening(scene.attacker.player);
            scene.attacker.player.setNoGravity(true);
            scene.line();
            helper.runAfterDelay(65, () -> scene.guard(() -> {
                scene.qualified(true);
                scene.attacker.state().Intelligence = 100;
                // Initialize both original native fields once, before any payment. Player maintenance clamps MP to Mana.
                scene.attacker.state().Mana = HunterMana.maximum(scene.attacker.player);
                scene.attacker.state().MP = scene.attacker.state().Mana;
                net.solocraft.util.CooldownManager.set(scene.attacker.player, "mana_refresh", 12000);
                scene.line();
                helper.assertTrue(NativeHunterAccess.isValidTarget(scene.attacker.player, scene.player())
                                && NativeHunterAccess.isValidTarget(scene.player(), scene.attacker.player),
                        "Actual awakened Survival opponents pass native PvP admission after their real login grace");
                helper.assertTrue(PowerEngine.execute(scene.player(), ability(FORM)),
                        "An explicitly unpaid compatibility form is observable without manufacturing a native receipt");
                scene.paid(scene.attacker, ROOT);
                helper.assertTrue(remainingControl(scene.player()) == 80 && PowerRuntime.sovereignResponsesRemaining(scene.player()) == 0,
                        "A learned certificate cannot turn an unpaid manifestation into resistance");
                PowerRuntime.clear(scene.player());
                var timeline = new TreeMap<Integer, Runnable>();
                timeline.put(85, () -> {
                    scene.line(); scene.paid(scene.defender, FORM);
                    helper.assertTrue(PowerRuntime.sovereignResponsesRemaining(scene.player()) == 3,
                            "One original positive native form payment admits exactly three responses");
                    var lease = formLease(scene.player());
                    var duplicate = MonarchSovereignResistance.create(scene.player(), lease);
                    helper.assertTrue(duplicate != null && !PowerRuntime.ownsSovereignResistance(scene.player(), lease, duplicate)
                                    && MonarchSovereignResistance.create(scene.attacker.player, lease) == null
                                    && !NativeCastCommits.paidLease(scene.attacker.player, lease),
                            "Neither a reconstructed helper nor a different owner can reuse the observed paid form lease");
                    helper.assertTrue(PowerEngine.execute(scene.attacker.player, ability(ROOT)),
                            "An explicitly unpaid hostile compatibility control is admitted for the negative comparison");
                    helper.assertTrue(remainingControl(scene.player()) == 80 && PowerRuntime.sovereignResponsesRemaining(scene.player()) == 3,
                            "An unpaid incoming source cannot consume the learned form's finite allowance");
                });
                timeline.put(105, () -> {
                    scene.line();
                    int receipts = scene.payments.size(); double mana = HunterMana.current(scene.attacker.player);
                    try (var observation = NativeCastCommits.observe(scene.attacker.player, 1, scene.payments::add).orElseThrow();
                         var cancel = NativeCastCommits.observe(scene.attacker.player, 1,
                            receipt -> PowerCombat.clear(scene.attacker.player)).orElseThrow()) {
                        HunterAbilityRegistry.cast(scene.attacker.player, PowerAbilities.byId(ROOT).name());
                    }
                    helper.assertTrue(scene.payments.size() == receipts + 1 && HunterMana.current(scene.attacker.player) < mana
                                    && AbilityCooldowns.isOnCooldown(scene.attacker.player, "huntersgates", ROOT)
                                    && !PowerOperations.controlled(scene.player(), "root")
                                    && PowerRuntime.sovereignResponsesRemaining(scene.player()) == 3,
                            "Cancellation by a real commit observer retires the incoming source before deferred resistance can spend: receipts="
                                    + (scene.payments.size() - receipts) + ", mana=" + mana + "->" + HunterMana.current(scene.attacker.player)
                                    + ", cooldown=" + AbilityCooldowns.remainingTicks(scene.attacker.player, "huntersgates", ROOT)
                                    + ", controlled=" + PowerOperations.controlled(scene.player(), "root")
                                    + ", responses=" + PowerRuntime.sovereignResponsesRemaining(scene.player()));
                });
                timeline.put(210, () -> {
                    scene.line(); scene.paid(scene.attacker, ROOT);
                    helper.assertTrue(PowerOperations.controlled(scene.player(), "root") && remainingControl(scene.player()) == 60
                                    && PowerRuntime.sovereignResponsesRemaining(scene.player()) == 2,
                            "A committed eighty-tick native root is actually shortened to sixty ticks by one paid learned response");
                });
                timeline.put(272, () -> {
                    helper.assertTrue(!PowerOperations.controlled(scene.player(), "root")
                                    && scene.player().getAttribute(Attributes.MOVEMENT_SPEED).getModifier(
                                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates", "binding_control")) == null,
                            "Actual server time releases the shortened root and its original native movement modifier");
                    scene.line(); scene.paid(scene.attacker, "sealing_2");
                    helper.assertTrue(PowerOperations.suppressed(scene.player()) && PowerRuntime.sovereignResponsesRemaining(scene.player()) == 2,
                            "Named suppression counterplay remains full duration and consumes no unrelated resistance response");
                });
                timeline.put(290, () -> {
                    helper.assertTrue(!PowerRuntime.hasPaidMonarchManifestationSource(scene.player(), FORM)
                                    && PowerRuntime.sovereignResponsesRemaining(scene.player()) == 0 && MonarchSovereignResistance.has(scene.player()),
                            "The original form expires naturally; only its earned certificate survives");
                    scene.saved();
                });
                timeline.put(315, () -> {
                    scene.line(); scene.paid(scene.attacker, ROOT);
                    helper.assertTrue(remainingControl(scene.player()) == 80 && PowerRuntime.sovereignResponsesRemaining(scene.player()) == 0,
                            "The saved certificate supplies no protection after the exact paid manifestation has expired");
                });
                timeline.put(377, () -> helper.assertTrue(PowerOperations.controlled(scene.player(), "root"),
                        "The unprotected later root is still active after the learned shortened duration would have ended"));
                timeline.put(397, () -> {
                    helper.assertTrue(!PowerOperations.controlled(scene.player(), "root"), "The ordinary root still obeys its original eighty-tick expiry");
                    scene.finish();
                });
                scene.timeline(timeline);
            }));
        });
    }

    @GameTest(template = "formation_arena", batch = "monarch_sovereign_resistance_earning", timeoutTicks = 1830)
    public static void twelveRealNativeMeleeWitnessesEarnResistanceAcrossThreePaidManifestations(GameTestHelper helper) {
        var scene = new PlayerScene(helper, false);
        scene.guard(() -> {
            scene.setup(); scene.qualified(false);
            var enemies = new ArrayList<Husk>();
            for (int i = 0; i < 4; i++) enemies.add(scene.hostile(i));
            scene.player().setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            scene.listen();
            helper.assertTrue(!MonarchSovereignResistance.has(scene.player()) && MonarchResearch.mayEarn(scene.player(), "evolution"),
                    "The native Master/job prerequisites are explicit setup; no resistance or lineage certificate is supplied");
            scene.paid(scene.defender, FORM);
            var timeline = new TreeMap<Integer, Runnable>();
            for (int encounter = 0; encounter < 3; encounter++) {
                int start = encounter * 805;
                if (encounter > 0) timeline.put(start, () -> scene.paid(scene.defender, FORM));
                for (int target = 0; target < 4; target++) {
                    int witness = encounter * 4 + target;
                    var hostile = enemies.get(target);
                    timeline.put(start + 20 + target * 45, () -> {
                        scene.place(hostile, scene.player().position().add(0, 0, 2));
                        helper.assertTrue(hostile.invulnerableTime <= 0 && scene.player().getAttackStrengthScale(.5f) >= .95f
                                        && scene.player().getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(Item.BASE_ATTACK_DAMAGE_ID)
                                        && !com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(scene.player()),
                                "Each actual sword hit waits for the original native damage and attack windows");
                        float health = hostile.getHealth(); double before = scene.nativeMelee;
                        scene.player().attack(hostile);
                        helper.assertTrue(hostile.getHealth() < health && scene.nativeMelee - before >= 1,
                                "The original native melee moveset produces a confirmed useful hit above the existing research minimum");
                        if (witness < 11) helper.assertTrue(scene.evidence() == witness + 1 && !MonarchSovereignResistance.has(scene.player()),
                                "Only a new opponent/encounter pair advances the still-unearned certificate: witness " + (witness + 1));
                        else helper.assertTrue(MonarchSovereignResistance.has(scene.player())
                                        && PowerRuntime.sovereignResponsesRemaining(scene.player()) == 0,
                                "Twelve real witnesses earn the certificate; the already-admitted unlearned form cannot gain a retroactive allowance");
                        scene.place(hostile, scene.player().position().add(5 + witness % 4, 0, 5));
                    });
                }
            }
            timeline.put(1780, () -> {
                helper.assertTrue(scene.payments.stream().filter(r -> r.abilityId().equals(FORM)).count() == 3
                                && scene.progress().earned() == PowerMastery.MASTER,
                        "Three finite original native payments earned an optional specialization without awarding Transcendence");
                scene.saved(); PowerCombat.clear(scene.player());
                helper.assertTrue(MonarchSovereignResistance.has(scene.player()) && PowerRuntime.sovereignResponsesRemaining(scene.player()) == 0,
                        "Source cleanup retains the serialized earned record and cannot retain a live resistance allowance");
                scene.finish();
            });
            scene.timeline(timeline);
        });
    }

    static PowerCatalog.Ability ability(String id) { return PowerCatalog.get().abilities().get(id); }
    static Object read(Object owner, String name) {
        try { Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot inspect the original source", failure); }
    }
    @SuppressWarnings("unchecked") static PowerEngine.StepLease formLease(LivingEntity actor) {
        try {
            Field field = PowerRuntime.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            var states = ((Map<LivingEntity, List<?>>) field.get(null)).getOrDefault(actor, List.of());
            for (var state : states) {
                var lease = (PowerEngine.StepLease) read(state, "lease");
                if (lease.step().type() == PowerCatalog.Operator.TRANSFORMATION) return lease;
            }
            throw new AssertionError("No original manifestation source");
        } catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot inspect the original manifestation", failure); }
    }
    @SuppressWarnings("unchecked") static int remainingControl(LivingEntity actor) {
        try {
            Field field = PowerOperations.class.getDeclaredField("CONTROLS"); field.setAccessible(true);
            var control = ((Map<LivingEntity, ?>) field.get(null)).get(actor);
            return control == null ? 0 : (int) ((long) read(control, "until") - actor.level().getGameTime());
        } catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot inspect the accepted control's actual deadline", failure); }
    }

    private static final class PlayerScene implements AutoCloseable {
        final GameTestHelper helper;
        final boolean opposing;
        final PowerPolicy original;
        final Set<ChunkPos> forced = new HashSet<>();
        final List<LivingEntity> extras = new ArrayList<>();
        final List<NativeCastCommits.Receipt> payments = new ArrayList<>();
        FamilyTestFixture defender, attacker;
        MonarchQualificationFixture.Scope qualification;
        PvpBatchFixture.Registration registration;
        boolean closed, listening;
        long lastPlayerTick = -1;
        long timelineStarted = -1;
        TreeMap<Integer, Runnable> timelineWork;
        double nativeMelee;
        final Consumer<LivingDamageEvent.Post> damage = event -> {
            if (!closed && defender != null && event.getNewDamage() > 0 && extras.contains(event.getEntity())
                    && event.getSource().getEntity() == player() && event.getSource().getDirectEntity() == player()
                    && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) nativeMelee += event.getNewDamage();
        };
        PlayerScene(GameTestHelper helper, boolean opposing) {
            this.helper = helper; this.opposing = opposing; original = PowerPolicyServer.policy(helper.getLevel().getServer());
        }
        ServerPlayer player() { return defender.player; }
        void setup() {
            registration = PvpBatchFixture.observe(helper, opposing, this::close);
            defender = opposing ? FamilyTestFixture.opposing(helper) : FamilyTestFixture.awakened(helper);
            if (opposing) defender.observeNativePresences();
            else { helper.getLevel().addNewPlayer(player()); for (int i = 0; i < 61; i++) player().tick(); }
            player().setNoGravity(true);
            PowerProfiles.assignForTest(player(), PowerFamily.fromId("adaptation").orElseThrow());
            var before = PowerProgression.get(player()).orElseThrow(); var progress = before.families().get("adaptation");
            helper.assertTrue(PowerProgression.updatePlayer(player(), before.revision(), before.progress("adaptation",
                            progress.preserveLegacy(PowerMastery.MASTER, progress.legacyAbilities()))),
                    "The isolated scenario explicitly supplies ordinary Master prerequisites through the existing portfolio");
            place(player(), helper.absoluteVec(new Vec3(12.5, 2, 12.5)));
            // Install while the initial GameTest body runs, before its scheduler starts iterating.
            // Registering onEachTick inside a delayed callback rehashes that same native task map.
            helper.onEachTick(() -> { if (!closed && timelineWork != null) guard(this::tickTimeline); });
        }
        void qualified(boolean learned) {
            helper.assertTrue(qualification == null, "This scenario retains exactly one original native qualification scope");
            qualification = MonarchQualificationFixture.prepare(player(), FORM);
            PowerProfiles.ensureAwakening(player()); defender.state().Intelligence = 100;
            defender.state().Mana = HunterMana.maximum(player()); defender.state().MP = defender.state().Mana;
            net.solocraft.util.CooldownManager.set(player(), "mana_refresh", 12000);
            var server = helper.getLevel().getServer();
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server),
                    PowerPolicyServer.policy(server).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
            if (learned) {
                var before = PowerProgression.get(player()).orElseThrow(); var progress = progress();
                var completed = new HashSet<>(progress.completed()); completed.add(MonarchSovereignResistance.certificate("evolution"));
                helper.assertTrue(PowerProgression.updatePlayer(player(), before.revision(), before.progress("adaptation",
                                new FamilyProgress(progress.earned(), completed, progress.evidence(), progress.legacyAbilities(), progress.lastOutcomeTick()))),
                        "This benefit fixture explicitly seeds the learned certificate; the separate twelve-hit scenario earns it");
            }
            helper.assertTrue(MonarchSovereignResistance.has(player()) == learned, "The authenticated native owner has exactly the declared resistance qualification");
        }
        void line() {
            place(player(), helper.absoluteVec(new Vec3(12.5, 2, 12.5)));
            if (attacker != null) {
                place(attacker.player, player().position().add(0, 0, -3));
                attacker.player.setYRot(0); attacker.player.setXRot(0);
            }
        }
        void place(LivingEntity entity, Vec3 at) {
            var box = entity.getBoundingBox().move(at.subtract(entity.position()));
            helper.assertTrue(helper.getBounds().contains(box.minX + .001, box.minY + .001, box.minZ + .001)
                            && helper.getBounds().contains(box.maxX - .001, box.maxY - .001, box.maxZ - .001),
                    "The complete physical control/combat scene stays inside its reserved arena");
            var chunk = new ChunkPos(BlockPos.containing(at));
            if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) { helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk); }
            entity.teleportTo(at.x, at.y, at.z); entity.setDeltaMovement(Vec3.ZERO);
            helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), entity, entity.getBoundingBox()), "Each original body occupies loaded clear space");
        }
        Husk hostile(int index) {
            var target = EntityType.HUSK.create(helper.getLevel()); helper.assertTrue(target != null, "A real native hostile is available");
            target.setNoAi(true); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); target.setHealth(1024);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            place(target, player().position().add(5 + index, 0, 5));
            helper.assertTrue(helper.getLevel().addFreshEntity(target) && NativeHunterAccess.isValidTarget(player(), target),
                    "A distinct finite-health native hostile passes the existing target owner");
            extras.add(target); return target;
        }
        void paid(FamilyTestFixture fixture, String id) {
            helper.assertTrue(!AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", id), "The original native cooldown is naturally ready: " + id);
            double mana = HunterMana.current(fixture.player); int count = payments.size();
            try (var observed = NativeCastCommits.observe(fixture.player, 1, payments::add).orElseThrow()) {
                HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(id).name());
            }
            helper.assertTrue(payments.size() == count + 1 && payments.getLast().abilityId().equals(id)
                            && payments.getLast().paidAmount() > 0 && !payments.getLast().borrowed()
                            && HunterMana.current(fixture.player) < mana && AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", id),
                    "One actual native payment and cooldown commit the original cast: " + id);
        }
        FamilyProgress progress() { return PowerProgression.get(player()).orElseThrow().families().get("adaptation"); }
        int evidence() { return progress().evidence().getOrDefault(MonarchSovereignResistance.certificate("evolution"), ChallengeProgress.EMPTY).outcomes(); }
        void saved() {
            helper.assertTrue(PowerPortfolioNbt.read(player().getData(PowerProfiles.PROGRESSION).copy()).equals(PowerProgression.get(player()).orElseThrow()),
                    "The original player attachment round-trips the actual certificate/evidence without saving a live allowance");
        }
        void listen() { NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, damage); listening = true; }
        void timeline(TreeMap<Integer, Runnable> work) {
            helper.assertTrue(timelineWork == null, "The original native scenario timeline starts exactly once");
            timelineStarted = helper.getLevel().getGameTime();
            timelineWork = new TreeMap<>(work);
        }
        void tickTimeline() {
            long now = helper.getLevel().getGameTime();
            if (lastPlayerTick == now) return;
            lastPlayerTick = now;
            // Embedded test transports need the normal native network-owned player maintenance once per real server tick.
            player().doTick(); if (attacker != null) attacker.player.doTick();
            while (!timelineWork.isEmpty() && now - timelineStarted >= timelineWork.firstKey())
                timelineWork.pollFirstEntry().getValue().run();
        }
        void guard(Runnable work) { if (closed) return; try { work.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return; closed = true;
            if (listening) NeoForge.EVENT_BUS.unregister(damage);
            try {
                PvpBatchFixture.cleanupAll(() -> { if (qualification != null) qualification.close(); },
                        () -> { if (attacker != null) attacker.close(); }, () -> { if (defender != null) defender.close(); },
                        () -> extras.forEach(LivingEntity::discard));
            } finally {
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                try {
                    var server = helper.getLevel().getServer();
                    PowerPolicyServer.update(server, PowerPolicyServer.revision(server), original);
                } finally { if (registration != null) registration.close(); }
            }
        }
    }
}
