package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchIronDevelopment;
import com.huntersandgates.monarch.MonarchResearch;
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
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerPortfolioNbt;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Explicit Master/job setup, followed by actual original casts and useful outcomes; no Iron certificate is seeded here. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class IronBodyDevelopmentGameTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    @GameTest(template = "formation_arena", batch = "iron_development_player_earning", timeoutTicks = 1420)
    public static void paidNativeGuardsEarnTemperedCounterAcrossRealEncounters(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup();
            var threats = new ArrayList<Husk>();
            for (int i = 0; i < 6; i++) threats.add(scene.hostile(new Vec3(6 + i, 0, 6)));
            scene.paid(MonarchTechniques.IRON_REBUKE);
            var timeline = new TreeMap<Integer, Runnable>();
            int[] attacks = {20, 121, 350, 1020, 1121, 1350};
            for (int i = 0; i < attacks.length; i++) {
                int witness = i;
                timeline.put(attacks[i], () -> {
                    var hostile = threats.get(witness);
                    scene.place(hostile, scene.fixture.player.position().add(0, 0, 2));
                    helper.assertTrue(scene.fixture.player.invulnerableTime <= 0,
                            "Each genuine guard follows the original native damage window; no invulnerability clock is reset");
                    scene.fixture.player.hurt(scene.fixture.player.damageSources().mobAttack(hostile), 2);
                    if (witness < 5) helper.assertTrue(scene.evidence(MonarchIronDevelopment.TEMPERED_COUNTER) == witness + 1
                                    && !MonarchIronDevelopment.has(scene.fixture.player, MonarchIronDevelopment.TEMPERED_COUNTER),
                            "Only each new useful hostile witness advances the still-unearned Counter certificate" + scene.brief());
                    else helper.assertTrue(MonarchIronDevelopment.has(scene.fixture.player, MonarchIronDevelopment.TEMPERED_COUNTER),
                            "Six real paid guards across the original separate encounter windows earn Tempered Counter" + scene.brief());
                });
            }
            for (int time : new int[]{330, 1000, 1330}) timeline.put(time, () -> scene.paid(MonarchTechniques.IRON_REBUKE));
            timeline.put(1360, () -> {
                helper.assertTrue(scene.payments.size() == 4 && scene.payments.stream().allMatch(receipt -> receipt.paidAmount() > 0 && !receipt.borrowed())
                                && scene.progress().earned() == PowerMastery.MASTER
                                && !scene.progress().completed().contains(MonarchIronDevelopment.LIVING_RAMPART)
                                && !scene.progress().completed().contains(MonarchIronDevelopment.BREACH_COUNTER),
                        "A learned counter uses four original paid casts and never grants unrelated refinements or native mastery");
                scene.saved();
                scene.update(PowerPolicyServer.policy(helper.getLevel().getServer()).withMonarchs(MonarchRules.legacy()));
                helper.assertTrue(MonarchIronDevelopment.has(scene.fixture.player, MonarchIronDevelopment.TEMPERED_COUNTER)
                                && !MonarchResearch.mayEarn(scene.fixture.player, "iron_body"),
                        "Pausing future world progression retains the actual learned Counter and its saved history");
                scene.finish();
            });
            scene.timeline(timeline);
        });
    }

    @GameTest(template = "formation_arena", batch = "iron_development_player_form", timeoutTicks = 70)
    public static void manifestedNativeMeleeStartsSavedRampartWithoutInventingBreach(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup();
            var hostile = scene.hostile(new Vec3(0, 0, 2));
            scene.observeWeapon(hostile);
            scene.fixture.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            scene.paid(MonarchTechniques.IRON_MANIFESTATION);
            long began = helper.getLevel().getGameTime();
            long[] firstHit = {-1};
            helper.onEachTick(() -> { if (!scene.closed) scene.guard(() -> {
                scene.maintainNativePlayer();
                long now = helper.getLevel().getGameTime();
                long age = now - began;
                helper.assertTrue(age < 60, "The genuine native weapon scenario finishes inside the original paid form" + scene.brief());
                if (age < 10 || scene.fixture.player.getAttackStrengthScale(.5f) < .95f
                        || !scene.fixture.player.getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(Item.BASE_ATTACK_DAMAGE_ID)
                        || com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(scene.fixture.player)
                        || hostile.invulnerableTime > 0 || firstHit[0] >= 0 && now - firstHit[0] < 20) return;
                scene.place(hostile, scene.fixture.player.position().add(0, 0, 2));
                float before = hostile.getHealth();
                double received = scene.nativeWeaponDamage;
                scene.weaponTrace.add("before_native_attack " + scene.formSnapshot(hostile));
                scene.fixture.player.attack(hostile);
                scene.weaponTrace.add("after_native_attack " + scene.formSnapshot(hostile));
                helper.assertTrue(before > hostile.getHealth() && scene.nativeWeaponDamage - received >= .5,
                        "The naturally ready native sword deals a real useful hit above the unchanged research minimum" + scene.brief());
                helper.assertTrue(scene.evidence(MonarchIronDevelopment.LIVING_RAMPART) == 1,
                        "The confirmed native sword hit during the paid manifestation starts Rampart evidence" + scene.brief());
                if (firstHit[0] < 0) { firstHit[0] = now; return; }
                helper.assertTrue(scene.progress().completed().stream().noneMatch(id -> id.startsWith("monarch_iron_"))
                                && scene.fixture.player.getMainHandItem().is(Items.IRON_SWORD),
                        "Repeated hits cannot manufacture a certificate and the original native weapon remains equipped");
                scene.saved();
                scene.finish();
            }); });
        });
    }

    @GameTest(template = "formation_arena", batch = "iron_development_player_unpaid", timeoutTicks = 65)
    public static void unpaidDirectExecutionCannotEarnIronCertificates(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup();
            var hostile = scene.hostile(new Vec3(0, 0, 2));
            scene.observeWeapon(hostile);
            double mana = HunterMana.current(scene.fixture.player);
            helper.assertTrue(PowerEngine.execute(scene.fixture.player, PowerCatalog.get().abilities().get(MonarchTechniques.IRON_REBUKE)),
                    "The compatibility engine can create its baseline source without inventing an original native payment");
            helper.assertTrue(!PowerRuntime.hasPaidMonarchOutcomeSource(scene.fixture.player, MonarchTechniques.IRON_REBUKE),
                    "An unpaid compatibility source is not a paid research receipt");
            var timeline = new TreeMap<Integer, Runnable>();
            timeline.put(10, () -> {
                scene.fixture.player.hurt(scene.fixture.player.damageSources().mobAttack(hostile), 2);
                helper.assertTrue(scene.evidence(MonarchIronDevelopment.TEMPERED_COUNTER) == 0,
                        "Unpaid direct-engine mitigation cannot earn an Iron certificate");
                helper.assertTrue(PowerEngine.execute(scene.fixture.player, PowerCatalog.get().abilities().get(MonarchTechniques.IRON_MANIFESTATION)),
                        "The unchanged baseline form can be observed without a native paid receipt");
            });
            timeline.put(35, () -> {
                scene.place(hostile, scene.fixture.player.position().add(0, 0, 2));
                // Observe the unchanged scheduled opportunity before either readiness assertion or attack.
                String readiness = scene.formSnapshot(hostile) + ",elapsed=" + (helper.getLevel().getGameTime() - scene.began)
                        + ",playerTicks=" + scene.fixture.player.tickCount + ",targetTicks=" + hostile.tickCount
                        + ",targetEntityTicking=" + helper.getLevel().isPositionEntityTicking(hostile.blockPosition())
                        + ",targetEntitiesLoaded=" + helper.getLevel().areEntitiesLoaded(new ChunkPos(hostile.blockPosition()).toLong());
                LOGGER.info("HG_IRON_WEAPON_TIMELINE unpaid_readiness={}", readiness);
                helper.assertTrue(scene.fixture.player.getAttackStrengthScale(.5f) >= .95f && hostile.invulnerableTime <= 0,
                        "The unpaid negative case still waits for the original native melee opportunity; " + readiness);
                helper.assertTrue(MonarchResearch.mayEarn(scene.fixture.player, "iron_body")
                                && PowerRuntime.activeTechniques(scene.fixture.player, PowerCatalog.Operator.TRANSFORMATION).contains(MonarchTechniques.IRON_MANIFESTATION)
                                && !PowerRuntime.hasPaidMonarchOutcomeSource(scene.fixture.player, MonarchTechniques.IRON_MANIFESTATION)
                                && NativeHunterAccess.isValidTarget(scene.fixture.player, hostile)
                                && PowerCombat.hasLoadedLineOfSight(scene.fixture.player, hostile)
                                && !PowerTargets.hostiles(scene.fixture.player, 24, 1).isEmpty()
                                && !hostile.getPersistentData().contains("huntersgates_summoner")
                                && !hostile.getPersistentData().getBoolean("huntersgates_mastery_farm"),
                        "The unpaid form satisfies identity, Master mastery, active research, actual hostility and pressure while lacking native payment");
                float before = hostile.getHealth();
                double received = scene.nativeWeaponDamage;
                scene.fixture.player.attack(hostile);
                helper.assertTrue(before > hostile.getHealth() && scene.nativeWeaponDamage - received >= .5,
                        "The unpaid form's actual native hit exceeds the unchanged research floor");
                helper.assertTrue(scene.evidence(MonarchIronDevelopment.LIVING_RAMPART) == 0 && scene.payments.isEmpty()
                                && HunterMana.current(scene.fixture.player) == mana,
                        "A real hit from an unpaid form neither manufactures native payment nor earns Rampart");
                scene.finish();
            });
            scene.began = helper.getLevel().getGameTime();
            helper.onEachTick(() -> { if (!scene.closed) scene.guard(() -> {
                scene.maintainNativePlayer();
                long elapsed = helper.getLevel().getGameTime() - scene.began;
                while (!timeline.isEmpty() && elapsed >= timeline.firstKey()) {
                    if (timeline.firstKey() == 35) {
                        // Tick 35 is the original earliest opportunity, not a native recharge guarantee.
                        // Observe real ticks within the unchanged 65-tick case; never reset charge or retry a hit.
                        if (elapsed >= 65) return;
                        scene.observeUnpaidReadiness(hostile, elapsed);
                        if (!(scene.fixture.player.getAttackStrengthScale(.5f) >= .95f && hostile.invulnerableTime <= 0)) return;
                    }
                    timeline.pollFirstEntry().getValue().run();
                }
            }); });
        });
    }

    private static final class Scene implements AutoCloseable {
        final GameTestHelper helper;
        final PowerPolicy original;
        final List<LivingEntity> entities = new ArrayList<>();
        final List<NativeCastCommits.Receipt> payments = new ArrayList<>();
        final Set<ChunkPos> forced = new HashSet<>();
        final List<String> weaponTrace = new ArrayList<>();
        TestHunters fixture;
        MonarchQualificationFixture.Scope qualification;
        NativeCastCommits.Subscription paymentObserver;
        PvpBatchFixture.Registration cleanup;
        long began;
        long lastNativeTick = -1;
        double nativeWeaponDamage;
        int unpaidReadinessPolls;
        String firstUnpaidReadiness = "", lastUnpaidReadiness = "";
        boolean closed;
        LivingEntity observedTarget;
        boolean weaponListening;
        final Consumer<AttackEntityEvent> attacks = event -> {
            if (!closed && fixture != null && event.getEntity() == fixture.player && event.getTarget() == observedTarget && weaponTrace.size() < 24)
                weaponTrace.add("attack_event canceled=" + event.isCanceled() + " " + formSnapshot(observedTarget));
        };
        final Consumer<LivingIncomingDamageEvent> incoming = event -> {
            if (!closed && fixture != null && event.getEntity() == observedTarget && weaponTrace.size() < 24)
                weaponTrace.add("incoming amount=" + event.getAmount() + ",canceled=" + event.isCanceled()
                        + ",kind=" + event.getSource().getMsgId() + ",actor=" + event.getSource().getEntity()
                        + ",direct=" + event.getSource().getDirectEntity() + " " + formSnapshot(observedTarget));
        };
        final Consumer<LivingDamageEvent.Post> damage = event -> {
            if (closed || fixture == null || event.getEntity() != observedTarget) return;
            if (event.getNewDamage() > 0 && event.getSource().getEntity() == fixture.player
                    && event.getSource().getDirectEntity() == fixture.player
                    && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK))
                nativeWeaponDamage += event.getNewDamage();
            if (weaponTrace.size() < 24)
                weaponTrace.add("damage amount=" + event.getNewDamage() + ",kind=" + event.getSource().getMsgId()
                        + ",actor=" + event.getSource().getEntity() + ",direct=" + event.getSource().getDirectEntity()
                        + " " + formSnapshot(observedTarget));
        };
        Scene(GameTestHelper helper) { this.helper = helper; original = PowerPolicyServer.policy(helper.getLevel().getServer()); }
        void setup() {
            cleanup = PvpBatchFixture.observe(helper, false, this::close);
            fixture = TestHunters.awakened(helper);
            helper.getLevel().addNewPlayer(fixture.player);
            for (int i = 0; i < 61; i++) fixture.player.tick();
            fixture.player.setNoGravity(true);
            fixture.state().Intelligence = 100;
            PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("super_strength").orElseThrow());
            var portfolio = PowerProgression.get(fixture.player).orElseThrow();
            var old = portfolio.families().get("super_strength");
            helper.assertTrue(PowerProgression.updatePlayer(fixture.player, portfolio.revision(), portfolio.progress("super_strength",
                            old.preserveLegacy(PowerMastery.MASTER, old.legacyAbilities()))),
                    "The isolated fixture supplies native Master prerequisites, not completed Iron refinements");
            qualification = MonarchQualificationFixture.prepare(fixture.player, MonarchTechniques.IRON_REBUKE);
            PowerProfiles.ensureAwakening(fixture.player);
            fixture.state().Mana = HunterMana.maximum(fixture.player); fixture.state().MP = fixture.state().Mana;
            net.solocraft.util.CooldownManager.set(fixture.player, "mana_refresh", 12000);
            place(fixture.player, helper.absoluteVec(new Vec3(12.5, 2, 12.5)));
            update(PowerPolicyServer.policy(helper.getLevel().getServer()).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
            helper.assertTrue(MonarchResearch.mayEarn(fixture.player, "iron_body")
                            && progress().completed().stream().noneMatch(id -> id.startsWith("monarch_iron_")),
                    "Authenticated original selection permits real research without a synthetic Iron certificate");
            paymentObserver = NativeCastCommits.observe(fixture.player, 200, payments::add).orElseThrow();
        }
        Husk hostile(Vec3 offset) {
            var hostile = EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(hostile != null, "A real hostile body can be created");
            hostile.setNoAi(true); hostile.setNoGravity(true);
            hostile.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); hostile.setHealth(1024);
            place(hostile, fixture.player.position().add(offset));
            helper.assertTrue(helper.getLevel().addFreshEntity(hostile) && NativeHunterAccess.isValidTarget(fixture.player, hostile),
                    "The actual hostile is admitted by native target rules");
            entities.add(hostile); return hostile;
        }
        void place(LivingEntity body, Vec3 position) {
            var box = body.getBoundingBox().move(position.subtract(body.position()));
            helper.assertTrue(helper.getBounds().contains(box.minX + .001, box.minY + .001, box.minZ + .001)
                            && helper.getBounds().contains(box.maxX - .001, box.maxY - .001, box.maxZ - .001),
                    "The complete physical scene remains inside its reserved arena");
            var chunk = new ChunkPos(BlockPos.containing(position));
            if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) { helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk); }
            body.teleportTo(position.x, position.y, position.z);
            helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), body, body.getBoundingBox()),
                    "The actual body occupies clear loaded space");
        }
        void paid(String ability) {
            helper.assertTrue(!AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", ability),
                    "The original native cooldown has elapsed before the next actual cast");
            double mana = HunterMana.current(fixture.player); int count = payments.size();
            if (paymentObserver != null) paymentObserver.close();
            try (var observation = NativeCastCommits.observe(fixture.player, 1, payments::add).orElseThrow()) {
                HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(ability).name());
            }
            helper.assertTrue(payments.size() == count + 1 && payments.getLast().abilityId().equals(ability)
                            && payments.getLast().paidAmount() > 0 && !payments.getLast().borrowed()
                            && HunterMana.current(fixture.player) < mana
                            && AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", ability)
                            && PowerRuntime.hasPaidMonarchOutcomeSource(fixture.player, ability),
                    "One genuine native payment funds this exact Iron source" + brief());
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("super_strength"); }
        void observeWeapon(LivingEntity target) {
            observedTarget = target;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, AttackEntityEvent.class, attacks);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, incoming);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingDamageEvent.Post.class, damage);
            weaponListening = true;
        }
        /** The embedded transport has no network tick. Run the same player maintenance
         * normally called by ServerGamePacketListenerImpl once per real server tick. */
        void maintainNativePlayer() {
            long now = helper.getLevel().getGameTime();
            if (weaponListening && !closed && !fixture.player.isRemoved() && lastNativeTick != now) {
                lastNativeTick = now;
                fixture.player.doTick();
            }
        }
        String formSnapshot(LivingEntity target) {
            var player = fixture.player;
            return "tick=" + helper.getLevel().getGameTime() + ",targetHP=" + target.getHealth()
                    + ",targetIFrames=" + target.invulnerableTime + ",strength=" + player.getAttackStrengthScale(.5f)
                    + ",actionLocked=" + com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player)
                    + ",attackDamage=" + player.getAttributeValue(Attributes.ATTACK_DAMAGE)
                    + ",paidSource=" + PowerRuntime.hasPaidMonarchOutcomeSource(player, MonarchTechniques.IRON_MANIFESTATION)
                    + ",forms=" + PowerRuntime.activeTechniques(player, PowerCatalog.Operator.TRANSFORMATION)
                    + ",mayEarn=" + MonarchResearch.mayEarn(player, "iron_body")
                    + ",hostile=" + NativeHunterAccess.isValidTarget(player, target)
                    + ",los=" + PowerCombat.hasLoadedLineOfSight(player, target) + ",distance=" + player.distanceTo(target)
                    + ",evidence=" + evidence(MonarchIronDevelopment.LIVING_RAMPART);
        }
        void observeUnpaidReadiness(LivingEntity target, long elapsed) {
            var player = fixture.player;
            String value = formSnapshot(target) + ",elapsed=" + elapsed
                    + ",playerTicks=" + player.tickCount + ",targetTicks=" + target.tickCount
                    + ",attackDelay=" + player.getCurrentItemAttackStrengthDelay()
                    + ",attackSpeed=" + player.getAttributeValue(Attributes.ATTACK_SPEED)
                    + ",mainHand=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem())
                    + ",targetEntityTicking=" + helper.getLevel().isPositionEntityTicking(target.blockPosition())
                    + ",targetEntitiesLoaded=" + helper.getLevel().areEntitiesLoaded(new ChunkPos(target.blockPosition()).toLong());
            // First/latest scalar snapshots only; observing charge does not modify native state.
            value = value.substring(0, Math.min(2048, value.length()));
            if (unpaidReadinessPolls++ == 0) firstUnpaidReadiness = value;
            lastUnpaidReadiness = value;
        }
        int evidence(String id) { return progress().evidence().getOrDefault(id, ChallengeProgress.EMPTY).outcomes(); }
        void saved() {
            var portfolio = PowerProgression.get(fixture.player).orElseThrow();
            helper.assertTrue(PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION).copy()).equals(portfolio),
                    "The original native player attachment round-trips the real refinement evidence and learned certificates");
        }
        void timeline(TreeMap<Integer, Runnable> work) {
            began = helper.getLevel().getGameTime();
            helper.onEachTick(() -> { if (!closed) guard(() -> {
                maintainNativePlayer();
                long elapsed = helper.getLevel().getGameTime() - began;
                while (!work.isEmpty() && elapsed >= work.firstKey()) work.pollFirstEntry().getValue().run();
            }); });
        }
        String brief() { return " [tick=" + helper.getLevel().getGameTime() + ", receipts=" + payments.size() + ", HP=" + fixture.player.getHealth() + "]"; }
        void update(PowerPolicy policy) {
            PowerPolicyServer.update(helper.getLevel().getServer(), PowerPolicyServer.revision(helper.getLevel().getServer()), policy);
            helper.assertTrue(PowerPolicyServer.policy(helper.getLevel().getServer()).equals(policy), "The disposable world setting uses its original owner");
        }
        void guard(Runnable work) {
            try { work.run(); } catch (RuntimeException | Error failure) {
                LOGGER.error("HG_IRON_DEVELOPMENT_TRACE failure={} progress={} receipts={}", failure.getMessage(), fixture == null ? null : progress(), payments);
                if (!weaponTrace.isEmpty()) LOGGER.error("HG_IRON_WEAPON_TIMELINE {}", weaponTrace);
                close(); throw failure;
            }
        }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return; closed = true;
            if (unpaidReadinessPolls > 0) LOGGER.info("HG_IRON_UNPAID_READINESS polls={} first={} last={}",
                    unpaidReadinessPolls, firstUnpaidReadiness, lastUnpaidReadiness);
            if (paymentObserver != null) paymentObserver.close();
            if (weaponListening) { NeoForge.EVENT_BUS.unregister(attacks); NeoForge.EVENT_BUS.unregister(incoming); NeoForge.EVENT_BUS.unregister(damage); }
            try { PvpBatchFixture.cleanupAll(() -> { if (qualification != null) qualification.close(); },
                    () -> { if (fixture != null) fixture.close(); }, () -> entities.forEach(LivingEntity::discard)); }
            finally {
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                try { update(original); } finally { if (cleanup != null) cleanup.close(); }
            }
        }
    }
}
