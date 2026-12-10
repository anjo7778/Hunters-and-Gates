package com.huntersandgates.test;

import com.huntersandgates.entity.FrostConstructEntity;
import com.huntersandgates.monarch.MonarchFrostDevelopment;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Positive native-payment effect fixtures; supplied completed certificates are explicit, not a progression playthrough. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchFrostConstructGameTests {
    @GameTest(template = "formation_arena", batch = "monarch_frost_real_guardian_earning", timeoutTicks = 2100)
    public static void threePaidWinterEncountersEarnTheFirstGuardianThroughTheActualSavedPortfolio(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup();
            var player = scene.fixture.player;
            var hostiles = List.of(scene.hostile(player.position().add(-2.5, 0, 5)),
                    scene.hostile(player.position().add(0, 0, 5)), scene.hostile(player.position().add(2.5, 0, 5)));
            helper.assertTrue(!scene.progress().completed().contains(MonarchFrostDevelopment.GUARDIANS)
                            && scene.progress().evidence().isEmpty(),
                    "After explicit Master/native-identity prerequisites, the real earning journey starts with no research evidence or certificates");
            long[] lastHarm = {-1};
            Consumer<LivingDamageEvent.Post> harm = event -> {
                if (event.getNewDamage() > 0 && event.getSource().getEntity() == player && hostiles.contains(event.getEntity()))
                    lastHarm[0] = helper.getLevel().getGameTime();
            };
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, harm);
            scene.extraCleanup.add(() -> NeoForge.EVENT_BUS.unregister(harm));
            int[] casts = {1}; boolean[] deployed = {false}; long[] lastCast = {helper.getLevel().getGameTime()};
            scene.paid(MonarchTechniques.FROST_DOMAIN);
            helper.onEachTick(() -> {
                if (scene.closed) return;
                scene.guard(() -> {
                    long now = helper.getLevel().getGameTime();
                    helper.assertTrue(hostiles.stream().allMatch(LivingEntity::isAlive),
                            "All three original eligible opponents remain alive without any health reset during natural research");
                    if (deployed[0]) {
                        helper.assertTrue(scene.payments.size() == 4 && scene.bodies().size() == 1 && !scene.bodies().getFirst().pillar()
                                        && scene.bodies().getFirst().paidLive(),
                                "The fourth real native payment deploys the first guardian from the genuinely completed record");
                        var portfolio = PowerProgression.get(player).orElseThrow();
                        var restored = com.huntersandgates.progression.PowerPortfolioNbt.read(
                                com.huntersandgates.progression.PowerPortfolioNbt.write(portfolio));
                        helper.assertTrue(restored.equals(portfolio) && restored.families().get("ice").completed().contains(MonarchFrostDevelopment.GUARDIANS),
                                "The naturally earned unlock survives the original exact portfolio codec before the next paid body");
                        scene.finish(); return;
                    }
                    if (PowerRuntime.activeCount(player) > 0) return;
                    if (casts[0] == 3) {
                        helper.assertTrue(MonarchFrostDevelopment.has(player, MonarchFrostDevelopment.GUARDIANS)
                                        && !scene.progress().completed().contains(MonarchFrostDevelopment.BASTION),
                                "Nine distinct opponent/encounter outcomes naturally complete only Winter Guardians");
                        scene.paid(MonarchTechniques.FROST_MANIFESTATION); deployed[0] = true; return;
                    }
                    var evidence = scene.progress().evidence().get(MonarchFrostDevelopment.GUARDIANS);
                    helper.assertTrue(evidence != null && evidence.outcomes() == casts[0] * 3
                                    && evidence.targets().size() == 3 && evidence.encounters().size() == casts[0],
                            "Each real winter contributes exactly three distinct opponent witnesses in its own encounter");
                    if (lastHarm[0] < 0 || now - lastHarm[0] <= 610 || now - lastCast[0] <= 610) return;
                    helper.assertTrue(!AbilityCooldowns.isOnCooldown(player, "huntersgates", MonarchTechniques.FROST_DOMAIN),
                            "The original native cooldown expires through real server ticks during the observed quiet encounter gap");
                    scene.paid(MonarchTechniques.FROST_DOMAIN); casts[0]++; lastCast[0] = now;
                });
            });
        });
    }

    @GameTest(template = "formation_arena", batch = "monarch_frost_unpaid_research", timeoutTicks = 100)
    public static void unpaidWinterCannotEarnConstructionFromAnUnfundedEngineSource(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup();
            var player = scene.fixture.player;
            var hostile = scene.hostile(player.position().add(0, 0, 5));
            var ability = PowerCatalog.get().abilities().get(MonarchTechniques.FROST_DOMAIN);
            double before = HunterMana.current(player);
            try (var observer = NativeCastCommits.observe(player, 1, scene.payments::add).orElseThrow()) {
                PowerEngine.execute(player, ability);
            }
            helper.assertTrue(scene.payments.isEmpty() && HunterMana.current(player) == before,
                    "The isolated engine invocation has no positive native payment proof");
            scene.later(45, () -> {
                helper.assertTrue(!scene.progress().evidence().containsKey(MonarchFrostDevelopment.GUARDIANS)
                                && !scene.progress().completed().contains(MonarchFrostDevelopment.GUARDIANS)
                                && scene.bodies().isEmpty(),
                        "Real runtime ticks cannot convert an unfunded source into Frost construction evidence or a body");
                scene.finish();
            });
        });
    }

    @GameTest(template = "formation_arena", batch = "monarch_frost_paid_guardian", timeoutTicks = 160)
    public static void frostGuardianNeedsLearnedOwnershipAndOneNativePaymentThenRetiresOnIdentityLoss(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup();
            var player = scene.fixture.player;
            var form = PowerCatalog.get().abilities().get(MonarchTechniques.FROST_MANIFESTATION);
            helper.assertTrue(!MonarchFrostDevelopment.has(player, MonarchFrostDevelopment.GUARDIANS),
                    "Authentic Frost selection alone creates no unearned construction certificate");
            scene.certificates(false);
            double mana = HunterMana.current(player);
            PowerEngine.execute(player, form);
            helper.assertTrue(scene.bodies().isEmpty() && HunterMana.current(player) == mana,
                    "An engine call without a native payment cannot turn a learned record into a body");
            PowerRuntime.clear(player);
            var hostile = scene.hostile(player.position().add(1.5, 0, 4.8));
            scene.paid(form.id());
            var guardian = scene.bodies().stream().filter(body -> !body.pillar()).findFirst().orElseThrow();
            helper.assertTrue(scene.bodies().size() == 1 && guardian.paidLive() && guardian.getMaxHealth() == 32
                            && PowerCombat.activeConstructs(player) >= 1,
                    "One real native form creates one attackable paid guardian in the shared construct budget");
            scene.later(45, () -> {
                var evidence = scene.progress().evidence().get(MonarchFrostDevelopment.BASTION);
                helper.assertTrue(hostile.getHealth() < hostile.getMaxHealth() && evidence != null && evidence.outcomes() == 1
                                && !scene.progress().completed().contains(MonarchFrostDevelopment.BASTION),
                        "The actual guardian confirms native hostile damage and one filtered summon outcome; repeat hits cannot grant a bastion");
                float before = guardian.getHealth();
                helper.assertTrue(guardian.hurt(guardian.damageSources().mobAttack(hostile), 4) && guardian.getHealth() < before,
                        "The visible guardian uses real native health and can be damaged by a hostile");
            });
            scene.later(70, () -> {
                var saved = player.getData(PowerProfiles.CLASS_ADVANCEMENTS).copy();
                player.setData(PowerProfiles.CLASS_ADVANCEMENTS, saved.copy());
                helper.assertTrue(MonarchFrostDevelopment.has(player, MonarchFrostDevelopment.GUARDIANS)
                                && scene.progress().evidence().containsKey(MonarchFrostDevelopment.BASTION),
                        "Original progression attachment bytes retain learned construction and observed guardian evidence");
                scene.fixture.state().JOB = 0; scene.fixture.state().vesselIdentity = ""; scene.fixture.state().vesselType = "";
            });
            scene.later(74, () -> {
                helper.assertTrue(guardian.isRemoved() && scene.bodies().isEmpty() && scene.payments.size() == 1
                                &&com.huntersandgates.classes.HunterAdvancements.definition(player).isEmpty()
                                &&com.huntersandgates.progression.PowerPortfolioNbt.read(player.getData(PowerProfiles.CLASS_ADVANCEMENTS)
                                    .getCompound("jobs").getCompound("sololeveling:sillad")).families().get("ice")
                                    .completed().contains(MonarchFrostDevelopment.GUARDIANS),
                        "Lost native identity retires the paid body without another debit; its preserved class research grants no live job permission");
                scene.finish();
            });
        });
    }

    @GameTest(template = "formation_arena", batch = "monarch_frost_paid_bastion", timeoutTicks = 250)
    public static void frostBastionSpendsActualPillarHealthOnlyOnCrossingHostilityAndExpiresWithoutTerrain(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup(); scene.certificates(true);
            var player = scene.fixture.player;
            var origin = player.position();
            var hostile = scene.hostile(origin.add(0, 0, 6));
            var floor = helper.getLevel().getBlockState(BlockPos.containing(origin).below());
            scene.paid(MonarchTechniques.FROST_DOMAIN);
            var pillars = scene.bodies();
            helper.assertTrue(pillars.size() == 3 && pillars.stream().allMatch(body -> body.pillar() && body.paidLive() && body.getMaxHealth() == 16),
                    "A learned paid domain raises exactly three finite, grounded, attackable pillars in the reserved arena");
            var center = pillars.stream().min(java.util.Comparator.comparingDouble(body -> Math.abs(body.getX() - origin.x))).orElseThrow();
            var floorAfterCast = helper.getLevel().getBlockState(BlockPos.containing(origin).below());
            helper.assertTrue(floorAfterCast.equals(floor), "Raising actual ice bodies does not replace terrain");
            scene.later(5, () -> {
                float before = center.getHealth();
                float incoming = scene.hit(hostile, 8);
                helper.assertTrue(before - center.getHealth() == 6 && incoming == 2,
                        "The actual crossing hostile hit spends six native pillar health and leaves two incoming damage");
            });
            scene.later(30, () -> {
                hostile.setPos(origin.add(6, 0, 0));
                float before = center.getHealth();
                float incoming = scene.hit(hostile, 8);
                helper.assertTrue(center.getHealth() == before && incoming == 8,
                        "A real flanking attack misses the visible fortification and receives no invisible protection");
            });
            scene.later(55, () -> {
                hostile.setPos(origin.add(0, 0, 6)); center.setRemainingFireTicks(60);
                float incoming = scene.hit(hostile, 8);
                helper.assertTrue(center.isOnFire() && incoming == 8,
                        "Actual heat interrupts the crossing pillar instead of granting protection while it burns");
            });
            scene.later(95, () -> {
                helper.assertTrue(center.getHealth() < 10,
                        "Native fire damages the real pillar health; its heat counter is not merely a visual label");
                if (!center.isRemoved()) center.hurt(center.damageSources().mobAttack(hostile), 40);
                helper.assertTrue(center.isRemoved(), "A defeated ice pillar retires through the temporary native-body lifecycle");
            });
            scene.later(190, () -> {
                helper.assertTrue(pillars.stream().allMatch(LivingEntity::isRemoved) && scene.bodies().isEmpty()
                                && scene.payments.size() == 1 && PowerRuntime.activeCount(player) == 0,
                        "The exact original domain lifetime retires every remaining pillar after one native debit");
                helper.assertTrue(helper.getLevel().getBlockState(BlockPos.containing(origin).below()).equals(floor),
                        "Finite fortification cleanup leaves the original terrain unchanged");
                scene.finish();
            });
        });
    }

    private static final class Scene implements AutoCloseable {
        final GameTestHelper helper;
        final PowerPolicy original;
        final List<LivingEntity> extras = new ArrayList<>();
        final List<NativeCastCommits.Receipt> payments = new ArrayList<>();
        final List<Runnable> extraCleanup = new ArrayList<>();
        final Set<ChunkPos> forced = new HashSet<>();
        TestHunters fixture;
        MonarchQualificationFixture.Scope qualification;
        PvpBatchFixture.Registration registration;
        boolean closed;
        Scene(GameTestHelper helper) { this.helper = helper; original = PowerPolicyServer.policy(helper.getLevel().getServer()); }
        void setup() {
            registration = PvpBatchFixture.observe(helper, false, this::close);
            fixture = TestHunters.awakened(helper);
            var player = fixture.player; helper.getLevel().addNewPlayer(player);
            for (int i = 0; i < 61; i++) player.tick();
            player.setNoGravity(true); fixture.state().Intelligence = 100;
            qualification = MonarchQualificationFixture.prepare(player, MonarchTechniques.FROST_MANIFESTATION);
            helper.assertTrue(PowerProgression.earned(player,"ice")==PowerMastery.MASTER
                            &&!player.hasData(PowerProfiles.FAMILY),
                    "The actual earned native job supplies its advanced class baseline without a family draw");
            PowerPolicyServer.update(player.server, PowerPolicyServer.revision(player.server),
                    PowerPolicyServer.policy(player.server).withMonarchs(new MonarchRules(MonarchRules.Mode.UNIQUE, false, 0)));
            PowerProfiles.ensureAwakening(player);
            fixture.state().Mana = HunterMana.maximum(player); fixture.state().MP = fixture.state().Mana;
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); player.setHealth(200);
            var point = helper.absoluteVec(new Vec3(16.5, 2, 12.5));
            for (int x = 5; x < 28; x++) for (int z = 5; z < 28; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            for (int x : new int[]{5, 16, 27}) for (int z : new int[]{5, 16, 27}) {
                var chunk = new ChunkPos(helper.absolutePos(new BlockPos(x, 2, z)));
                if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) { helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk); }
            }
            player.setPos(point); player.setDeltaMovement(Vec3.ZERO); player.setYRot(0); player.setXRot(0);
        }
        void certificates(boolean bastion) {
            var player = fixture.player; var before = PowerProgression.get(player).orElseThrow(); var progress = before.families().get("ice");
            var completed = new HashSet<>(progress.completed()); completed.add(MonarchFrostDevelopment.GUARDIANS);
            if (bastion) completed.add(MonarchFrostDevelopment.BASTION);
            helper.assertTrue(PowerProgression.updatePlayer(player, before.revision(), before.progress("ice", new FamilyProgress(
                            progress.earned(), completed, progress.evidence(), progress.legacyAbilities(), progress.lastOutcomeTick()))),
                    "Explicit synthetic completed certificates isolate effect behavior; this fixture is not a research playthrough");
        }
        Mob hostile(Vec3 position) {
            var hostile = EntityType.HUSK.create(helper.getLevel()); hostile.setPos(position); hostile.setNoAi(true);
            hostile.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); hostile.setHealth(1024);
            hostile.getAttribute(Attributes.ARMOR).setBaseValue(0); hostile.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            helper.assertTrue(helper.getLevel().addFreshEntity(hostile), "The actual disposable hostile is admitted to the reserved arena");
            extras.add(hostile); return hostile;
        }
        void paid(String id) {
            double before = HunterMana.current(fixture.player);
            int previous = payments.size();
            try (var subscription = NativeCastCommits.observe(fixture.player, 1, payments::add).orElseThrow()) {
                HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(id).name());
            }
            helper.assertTrue(HunterMana.current(fixture.player) < before && payments.size() == previous + 1
                            && payments.getLast().abilityId().equals(id) && payments.getLast().paidAmount() > 0
                            && !payments.getLast().borrowed() && AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", id),
                    "The original native registry produces exactly one positive payment and original cooldown");
        }
        float hit(LivingEntity hostile, float amount) {
            float[] observed = {-1};
            Consumer<LivingIncomingDamageEvent> observer = event -> {
                if (event.getEntity() == fixture.player && event.getSource().getEntity() == hostile) observed[0] = event.getAmount();
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingIncomingDamageEvent.class, observer);
            try { fixture.player.hurt(fixture.player.damageSources().mobAttack(hostile), amount); }
            finally { NeoForge.EVENT_BUS.unregister(observer); }
            return observed[0];
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("ice"); }
        List<FrostConstructEntity> bodies() {
            return PowerRuntime.liveOwnedSummons(fixture.player).stream().filter(FrostConstructEntity.class::isInstance)
                    .map(FrostConstructEntity.class::cast).toList();
        }
        void later(int ticks, Runnable work) { helper.runAfterDelay(ticks, () -> { if (!closed) guard(work); }); }
        void guard(Runnable work) { try { work.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return; closed = true;
            try {
                extraCleanup.forEach(Runnable::run);
                if (fixture != null) PowerRuntime.clear(fixture.player);
                extras.forEach(LivingEntity::discard);
                PvpBatchFixture.cleanupAll(() -> { if (qualification != null) qualification.close(); },
                        () -> { if (fixture != null) fixture.close(); });
            } finally {
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                var server = helper.getLevel().getServer();
                PowerPolicyServer.update(server, PowerPolicyServer.revision(server), original);
                if (registration != null) registration.close();
            }
        }
    }
}
