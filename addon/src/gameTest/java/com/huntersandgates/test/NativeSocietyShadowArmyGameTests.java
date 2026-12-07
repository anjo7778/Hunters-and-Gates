package com.huntersandgates.test;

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
import net.minecraft.world.level.block.Blocks;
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
        LivingEntity recoveryOpponent;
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
                // A physical pen separates the summoner's ordinary melee from
                // these deliberately fragile opponents. Native AI and collision
                // remain active; nobody is held in place by per-tick teleports.
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    helper.setBlock(new BlockPos(12 + x, 1, 12 + z), Blocks.STONE);
                    if (x != 0 || z != 0) helper.setBlock(new BlockPos(12 + x, 2, 12 + z), Blocks.OAK_FENCE);
                }
                fixture.hunter.setPos(origin); fixture.hunter.setDeltaMovement(Vec3.ZERO);
                // Qualification has finished. Leaving this unrelated hostile
                // nearby creates a second native fight during encounter breaks.
                fixture.target.discard(); fixture.hunter.setTarget(null);
                profile.presenceX = origin.x; profile.presenceY = origin.y; profile.presenceZ = origin.z;
                ((NativeSocietyCombatGameTests.Fixture) fixture.nativeFixture).observer().player.connection
                        .teleport(origin.x, origin.y, origin.z - 6, 0, 0);
                for (var position : List.of(origin, origin.add(6, 0, 3), origin.add(8, 0, 8))) {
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
            recoveryOpponent = hostile(origin.add(5.4, 0, 0), 1024);
            helper.assertTrue(fixture.prepareForAbility(ability, recoveryOpponent),
                    "A seventh cast uses a new real native hostile instead of a target lost in an earlier encounter");
            cast(); finalDeployment = true;
        }
        void beginWave() {
            var created = new ArrayList<LivingEntity>();
            for (int i = 0; i < 4; i++) {
                // All four are outside the summoner's melee reach and on the
                // open side of the pen for the real retainer movement owner.
                created.add(hostile(origin.add(5.4, 0, (i - 1.5) * 1.2), 1));
            }
            current = List.copyOf(created);
            helper.assertTrue(fixture.prepareForAbility(ability, current.getFirst()), "Each new encounter reacquires an eligible native target without resource resets");
            cast(); fighting = true;
        }
        LivingEntity hostile(Vec3 position, float health) {
            var target = EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(target != null, "Real hostile encounter bodies can be created");
            target.setPos(position); target.setNoAi(true); target.setNoGravity(true);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            if (health > target.getMaxHealth()) target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            target.setHealth(health); // Authored setup only; no later health reset or fabricated paid outcome.
            helper.assertTrue(helper.getLevel().addFreshEntity(target), "Every eligible opponent enters the real level before combat");
            waves.add(target); return target;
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
            helper.assertTrue(general.hurt(recoveryOpponent.damageSources().mobAttack(recoveryOpponent), 2048),
                    "Actual hostile mob damage defeats the deployed general without treating the Husk as a Hunter caster");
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
                    + " opponents=" + current.stream().map(target -> target.getUUID() + ":alive=" + target.isAlive()
                            + ",removed=" + target.isRemoved() + ",distance=" + fixture.hunter.distanceTo(target)
                            + ",lastAttacker=" + (target.getLastHurtByMob() == null ? "none" : target.getLastHurtByMob().getType())).toList()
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
