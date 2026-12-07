package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchRetainers;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeMonarchCodec;
import com.huntersandgates.society.NativeMonarchState;
import com.huntersandgates.society.NativeShadowArmy;
import com.huntersandgates.society.NativeSocietyShadowRetainers;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual paid retainer outcomes earn every army tier. Only native Master/job prerequisites are supplied. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyShadowArmyGameTests {
    @GameTest(template = "formation_arena", batch = "monarch_shadow_earned_army", timeoutTicks = 6500)
    public static void sixRealEncountersEarnCommandGeneralLegionAndPaidRecovery(GameTestHelper helper) {
        new Journey(helper).start();
    }

    private static final class Journey implements AutoCloseable {
        final GameTestHelper helper;
        final PowerPolicy original;
        final List<LivingEntity> waves = new ArrayList<>();
        final Set<ChunkPos> forced = new HashSet<>();
        ManagedFamilyFixture fixture;
        SocietyHunterProfile profile;
        PowerCatalog.Ability ability;
        PvpBatchFixture.Registration registration;
        List<LivingEntity> current = List.of();
        Vec3 origin;
        long castTick = -1;
        int casts, round;
        boolean fighting, closed, finalDeployment;
        Journey(GameTestHelper helper) { this.helper = helper; original = PowerPolicyServer.policy(helper.getLevel().getServer()); }
        NativeMonarchState state() { return ((NativeGrowthCarrier) (Object) profile).hg$getMonarch(); }
        void start() {
            registration = PvpBatchFixture.observe(helper, false, this::close);
            guard(() -> {
                fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("necromancy").orElseThrow());
                profile = (SocietyHunterProfile) fixture.profile;
                ability = PowerCatalog.get().abilities().get(MonarchTechniques.SHADOW_RETINUE);
                helper.assertTrue(fixture.prepareForAbility(ability), "Explicit Master/career prerequisites establish a real native Shadow identity");
                helper.assertTrue(state().retainers().size() == 1 && state().army().equals(NativeShadowArmy.EMPTY),
                        "The actual initial hostile extraction supplies one retainer and no fabricated army progress");
                var live = PowerPolicyServer.policy(fixture.hunter.getServer());
                PowerPolicyServer.update(fixture.hunter.getServer(), PowerPolicyServer.revision(fixture.hunter.getServer()),
                        live.withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
                fixture.hunter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
                fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                fixture.hunter.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                fixture.hunter.setHealth(1024);
                origin = helper.absoluteVec(new Vec3(12.5, 2, 12.5));
                fixture.hunter.setPos(origin); fixture.hunter.setDeltaMovement(Vec3.ZERO);
                fixture.target.setPos(origin.add(0, 0, 20)); fixture.target.setDeltaMovement(Vec3.ZERO);
                profile.presenceX = origin.x; profile.presenceY = origin.y; profile.presenceZ = origin.z;
                ((NativeSocietyCombatGameTests.Fixture) fixture.nativeFixture).observer().player.connection
                        .teleport(origin.x, origin.y, origin.z - 3, 0, 0);
                for (var position : List.of(origin, origin.add(0, 0, 20), origin.add(8, 0, 8))) {
                    var chunk = new ChunkPos(BlockPos.containing(position));
                    if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) {
                        helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk);
                    }
                }
                helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), fixture.hunter, fixture.hunter.getBoundingBox()),
                        "The native owner starts in real loaded collision-free arena space");
                PowerCombat.clear(fixture.hunter);
                beginWave();
                helper.onEachTick(() -> { if (!closed) guard(this::tick); });
            });
        }
        void tick() {
            long now = helper.getLevel().getServer().overworld().getGameTime();
            helper.assertTrue(fixture.hunter.isAlive() && !fixture.hunter.isRemoved(), "The original native sovereign remains present throughout its real encounters");
            if (fighting) {
                var target = current.stream().filter(LivingEntity::isAlive).findFirst().orElse(null);
                if (target != null) {
                    fixture.reacquireTrialTarget(target);
                    helper.assertTrue(now - castTick < 235, "The original finite retinue must make actual useful hits within its paid lifetime: " + diagnostics());
                    return;
                }
                fighting = false; fixture.hunter.setTarget(null); round++;
                helper.assertTrue(state().army().battles().size() == round * 4,
                        "Four independently defeated opponents award exactly four actual summon witnesses in encounter " + round + ": " + diagnostics());
                if (round == 3) helper.assertTrue(state().army().commandLearned() && state().army().general() != null
                                && !state().army().legionLearned() && NativeSocietyShadowRetainers.activeLimit(fixture.hunter) == 4,
                        "Three genuine paid encounters promote the serving general and unlock Command without granting Legion");
            }
            if (finalDeployment) { verifyFinalDeployment(); return; }
            if (PowerRuntime.activeCount(fixture.hunter) > 0 || now - state().army().lastActivity() <= 610 || fixture.cooldown(ability.id())) return;
            if (round < 6) { beginWave(); return; }
            helper.assertTrue(state().army().legionLearned() && state().army().encounters() == 6
                            && state().army().targets() == 24 && state().retainers().size() > 6,
                    "Twenty-four real paid outcomes across six separated encounters earn the larger retained army");
            var restored = SocietyHunterProfile.load(profile.save());
            helper.assertTrue(state().equals(((NativeGrowthCarrier) (Object) restored).hg$getMonarch()),
                    "The real Society serializer preserves earned Command, general, Legion, provenance and service receipts");
            fixture.target.setPos(origin.add(0, 0, 5));
            fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); fixture.target.setHealth(1024);
            helper.assertTrue(fixture.prepareForAbility(ability), "A seventh cast uses an actual reacquired native target");
            cast(); finalDeployment = true;
        }
        void beginWave() {
            var created = new ArrayList<LivingEntity>();
            for (int i = 0; i < 4; i++) {
                var target = EntityType.HUSK.create(helper.getLevel());
                helper.assertTrue(target != null, "Real hostile encounter bodies can be created");
                target.setPos(origin.add((i - 1.5) * 1.2, 0, 3.4));
                target.setNoAi(true); target.setNoGravity(true);
                target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                target.setHealth(1); // Authored fragile hostile setup, never an award, health reset or paid-source substitute.
                helper.assertTrue(helper.getLevel().addFreshEntity(target), "Every eligible opponent enters the real level before combat");
                created.add(target); waves.add(target);
            }
            current = List.copyOf(created);
            helper.assertTrue(fixture.prepareForAbility(ability, current.getFirst()), "Each new encounter reacquires an eligible native target without resource resets");
            cast(); fighting = true;
        }
        void cast() {
            int before = fixture.fatigue();
            helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() > before && fixture.cooldown(ability.id()),
                    "Each army deployment pays original native fatigue and commits its real cooldown: " + diagnostics());
            castTick = helper.getLevel().getServer().overworld().getGameTime(); casts++;
            helper.assertTrue(!PowerRuntime.liveOwnedSummons(fixture.hunter).isEmpty(), "Only the completed native payment admits actual earned bodies");
        }
        void verifyFinalDeployment() {
            var bodies = PowerRuntime.liveOwnedSummons(fixture.hunter);
            helper.assertTrue(casts == 7 && bodies.size() == 6 && bodies.stream().map(LivingEntity::getUUID).distinct().count() == 6,
                    "A new genuine paid Legion cast deploys six distinct live bodies, rather than only enlarging an archive");
            var general = bodies.stream().filter(b -> b.getName().getString().startsWith("General ")).findFirst().orElseThrow();
            var record = state().army().general(); var provenance = state().retainers();
            helper.assertTrue(NativeHunterAccess.hurt(fixture.target, general, 2048), "Actual attributed native damage defeats the deployed general");
            long now = helper.getLevel().getServer().overworld().getGameTime();
            helper.assertTrue(general.isRemoved() && state().army().recovering(record, now)
                            && state().army().recovery().stream().anyMatch(r -> r.retainer().equals(record) && r.until() == now + 300)
                            && state().retainers().equals(provenance),
                    "The original summon owner retires the killed body and preserves its earned identity in bounded general recovery");
            helper.assertTrue(NativeSocietyShadowRetainers.deployments(fixture.hunter, 128).stream().noneMatch(d -> d.id().equals(record))
                            && PowerRuntime.liveOwnedSummons(fixture.hunter).size() == 5,
                    "Recovery excludes the defeated record from later plans and never replaces it inside the already paid cast");
            var saved = profile.save(); var restored = SocietyHunterProfile.load(saved);
            helper.assertTrue(state().equals(((NativeGrowthCarrier) (Object) restored).hg$getMonarch()),
                    "The native save roundtrip retains the exact recovery deadline, learned tiers and saved general");
            var future = saved.copy(); future.getCompound(NativeMonarchCodec.TAG_KEY).putInt("schema", 4);
            var rejected = SocietyHunterProfile.load(future);
            helper.assertTrue(((NativeGrowthCarrier) (Object) rejected).hg$getMonarch() == null
                            && future.get(NativeMonarchCodec.TAG_KEY).equals(rejected.save().get(NativeMonarchCodec.TAG_KEY)),
                    "An unfamiliar future Shadow schema is quarantined unchanged by the real native profile serializer");
            close(); helper.succeed();
        }
        String diagnostics() {
            return "round=" + round + " casts=" + casts + " fatigue=" + fixture.fatigue()
                    + " army=" + state().army() + " live=" + PowerRuntime.liveOwnedSummons(fixture.hunter).size()
                    + " " + fixture.diagnostic(ability.id());
        }
        void guard(Runnable action) {
            try { action.run(); } catch (Throwable failure) { close(); throw failure; }
        }
        @Override public void close() {
            if (closed) return; closed = true;
            try {
                waves.forEach(LivingEntity::discard);
                if (fixture != null) fixture.close();
            } finally {
                forced.forEach(chunk -> helper.getLevel().setChunkForced(chunk.x, chunk.z, false));
                var server = helper.getLevel().getServer();
                PowerPolicyServer.update(server, PowerPolicyServer.revision(server), original);
                if (registration != null) registration.close();
            }
        }
    }
}
