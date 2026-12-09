package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeMonarchCodec;
import com.huntersandgates.society.NativeMonarchState;
import com.huntersandgates.society.NativeSocietyMonarchAccess;
import com.huntersandgates.society.NativeSocietyShadowRetainers;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.util.VesselClaimSavedData;

/** Actual optional-native ownership, finalized deaths and paid deployment; supplied Master/career history is explicit fixture setup. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyShadowRetinueGameTests {
    @GameTest(template = "empty", batch = "monarch_shadow_retinue_movement_native", timeoutTicks = 80)
    public static void paidShadowGuardWalksFromOrdinaryNoAiSpawnAndDamagesItsHostile(GameTestHelper helper) {
        observePaidGuard(helper,false);
    }

    @GameTest(template = "empty", batch = "monarch_shadow_retinue_contact_native", timeoutTicks = 80)
    public static void nativeHorizontalContactCannotStrandPaidNoAiShadowGuard(GameTestHelper helper) {
        observePaidGuard(helper,true);
    }

    private static void observePaidGuard(GameTestHelper helper,boolean contact) {
        var fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("necromancy").orElseThrow());
        var collider=new java.util.concurrent.atomic.AtomicReference<Mob>();
        PvpBatchFixture.observe(helper, false, ()->{var body=collider.get();if(body!=null&&!body.isRemoved())body.discard();fixture.close();});
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++)
            helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        fixture.hunter.setYRot(0); fixture.hunter.setYHeadRot(0); fixture.hunter.setXRot(0);
        fixture.target.setPos(fixture.hunter.getX(), fixture.hunter.getY(), fixture.hunter.getZ() + 5);
        fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        fixture.target.setHealth(500);
        var ability = PowerCatalog.get().abilities().get(MonarchTechniques.SHADOW_RETINUE);
        helper.assertTrue(fixture.prepareForAbility(ability), "The real native Shadow earns its hostile retainer and unique claim");
        int fatigue = fixture.fatigue();
        var profile = (SocietyHunterProfile) fixture.profile;
        long skills = profile.combatSkillsUsed;
        float health = fixture.target.getHealth();
        helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() > fatigue
                        && profile.combatSkillsUsed == skills + 1 && fixture.cooldown(ability.id()),
                "One original NPC cast pays native fatigue and cooldown before the movement observation");
        var bodies = PowerRuntime.liveOwnedSummons(fixture.hunter);
        helper.assertTrue(bodies.size() == 1, "The one confirmed Husk defeat deploys exactly one earned guard");
        var guard = bodies.getFirst();
        var start = guard.position();
        helper.assertTrue(guard instanceof Mob mob && mob.isNoAi() && !guard.isNoGravity() && !guard.onGround()
                        && guard.distanceToSqr(fixture.target) > 6 && PowerCombat.hasLoadedBlockSupport(helper.getLevel(), guard),
                "The ordinary paid NoAI body starts on its real floor, without a manufactured ground flag or melee reach");
        if(contact){
            var pig=EntityType.PIG.create(helper.getLevel());
            helper.assertTrue(pig!=null,"The native contact control can be constructed");
            pig.setPos(guard.position().add(.25,0,.25));pig.setPersistenceRequired();
            helper.assertTrue(helper.getLevel().addFreshEntity(pig),"A real independently ticking body supplies ordinary contact");
            collider.set(pig);
            helper.runAfterDelay(5,()->{
                helper.assertTrue(guard.getDeltaMovement().horizontalDistanceSqr()>1.0e-8,
                        "Actual native body contact must supply the horizontal impulse; no motion is injected");
                pig.discard();
            });
        }
        helper.runAfterDelay(20, () -> org.slf4j.LoggerFactory.getLogger(NativeSocietyShadowRetinueGameTests.class).info(
                "HG_SHADOW_GUARD_FIXTURE guard={} motion={} ground={} target={} target_motion={} hp={} mind={}",
                guard.position(),guard.getDeltaMovement(),guard.onGround(),fixture.target.position(),
                fixture.target.getDeltaMovement(),fixture.target.getHealth(),
                PowerRuntime.summonIntelligence(fixture.hunter,guard.getUUID())));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(PowerRuntime.liveOwnedSummons(fixture.hunter).contains(guard)
                            && guard.position().distanceToSqr(start) > .25 && fixture.target.getHealth() < health,
                    "The same finite paid retainer must actually walk into range and damage its native-valid hostile"
                            + "; live=" + !guard.isRemoved() + "; moved2=" + guard.position().distanceToSqr(start)
                            + "; hp=" + fixture.target.getHealth() + "; guard=" + guard.position()
                            + "; target=" + fixture.target.position() + "; grounded=" + guard.onGround()
                            + "; motion=" + guard.getDeltaMovement() + "; gravity=" + !guard.isNoGravity()
                            + "; mind=" + PowerRuntime.summonIntelligence(fixture.hunter, guard.getUUID())
                                    .map(s -> s.lastAction() + ":" + s.reason()).orElse("none"));
            helper.assertTrue(((Mob) guard).isNoAi() && !guard.isNoGravity()
                            && profile.combatSkillsUsed == skills + 1 && fixture.cooldown(ability.id()),
                    "Scripted movement preserves the original AI, gravity, paid cast count and cooldown owners");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "monarch_shadow_retinue_native", timeoutTicks = 100)
    public static void shadowRetainersRequireConfirmedHostileDefeatsAndPaidOwnedDeployment(GameTestHelper helper) {
        new ShadowTrial(helper).start();
    }

    private static final class ShadowTrial implements AutoCloseable {
        final GameTestHelper helper;
        final com.huntersandgates.policy.PowerPolicy before;
        ManagedFamilyFixture fixture;
        SocietyHunterProfile profile;
        List<LivingEntity> deployed = List.of();
        PvpBatchFixture.Registration registration;
        boolean closed;
        ShadowTrial(GameTestHelper helper) { this.helper = helper; before = PowerPolicyServer.policy(helper.getLevel().getServer()); }
        NativeMonarchState state() { return ((NativeGrowthCarrier) (Object) profile).hg$getMonarch(); }
        void start() {
            registration = PvpBatchFixture.observe(helper, false, this::close);
            try {
                fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("necromancy").orElseThrow());
                profile = (SocietyHunterProfile) fixture.profile;
                fixture.target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1024);
                fixture.target.setHealth(1024);
                var ability = PowerCatalog.get().abilities().get(MonarchTechniques.SHADOW_RETINUE);
                helper.assertTrue(fixture.prepareForAbility(ability), "An actual Master Necromancer completes the native career and hostile trial");
                helper.assertTrue(state().stage() == NativeMonarchState.Stage.SOVEREIGN && state().retainers().size() == 1
                                && NativeSocietyMonarchAccess.identity(fixture.hunter).filter("shadow"::equals).isPresent(),
                        "One real hostile defeat, career and native Ashborn claim establish a distinct NPC Shadow owner");
                PowerPolicyServer.update(fixture.hunter.getServer(), PowerPolicyServer.revision(fixture.hunter.getServer()),
                        before.withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 1_000_000)));
                int earned = state().retainers().size();
                defeat(true, false);
                helper.assertTrue(state().retainers().size() == earned, "Spawner/command-farm marked victims cannot become persistent retainers");
                defeat(false, true);
                helper.assertTrue(state().retainers().size() == earned, "A late canceled/rescued native death cannot grant a retainer");
                var live = PowerPolicyServer.policy(fixture.hunter.getServer());
                PowerPolicyServer.update(fixture.hunter.getServer(), PowerPolicyServer.revision(fixture.hunter.getServer()),
                        live.withMonarchs(MonarchRules.legacy()));
                defeat(false, false);
                PowerPolicyServer.update(fixture.hunter.getServer(), PowerPolicyServer.revision(fixture.hunter.getServer()), live);
                NativeSocietyShadowRetainers.tick(fixture.hunter.getServer());
                helper.assertTrue(state().retainers().size() == earned, "Paused-world kills are discarded and cannot be replayed after reenable");
                defeat(false, false);
                helper.assertTrue(state().retainers().size() == earned + 1, "A second independent final hostile defeat earns one new bounded record");
                var restored = SocietyHunterProfile.load(profile.save());
                helper.assertTrue(state().equals(((NativeGrowthCarrier) (Object) restored).hg$getMonarch())
                                && NativeSocietyMonarchAccess.identity(fixture.hunter.getServer(), restored).isEmpty(),
                        "Real native serialization retains provenance; an unpublished duplicate never authenticates as the owner");
                PowerCombat.clear(fixture.hunter);
                int fatigue = fixture.fatigue();
                helper.assertTrue(!PowerEngine.execute(fixture.hunter, ability) && PowerRuntime.liveOwnedSummons(fixture.hunter).isEmpty()
                                && fixture.fatigue() == fatigue,
                        "An admitted-looking direct engine invocation without the native paid commit creates no retainer bodies");
                helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() > fatigue
                                && fixture.cooldown(ability.id()), "The actual native managed cast pays fatigue and commits its cooldown");
                deployed = PowerRuntime.liveOwnedSummons(fixture.hunter);
                helper.assertTrue(deployed.size() == 2 && deployed.stream().allMatch(body -> body.getPersistentData()
                                .getBoolean("huntersgates_temporary_summon") && body.hasCustomName()
                                && state().retainers().stream().anyMatch(r -> r.name().equals(body.getCustomName().getString()))),
                        "Only actually earned records are deployed as bounded attackable bodies under the existing summon owner");
                helper.assertTrue(!PowerEngine.castNpc(fixture.hunter, ability) && PowerRuntime.liveOwnedSummons(fixture.hunter).size() == 2,
                        "The same native cooldown cannot duplicate a deployed record");
                var savedRecords = state().retainers();
                PowerPolicyServer.update(fixture.hunter.getServer(), PowerPolicyServer.revision(fixture.hunter.getServer()),
                        live.withMonarchs(MonarchRules.legacy()));
                VesselClaimSavedData.get(fixture.hunter.getServer().overworld()).release(profile.hunterId);
                helper.runAfterDelay(2, () -> {
                    try {
                        helper.assertTrue(NativeSocietyMonarchAccess.identity(fixture.hunter).isEmpty()
                                        && deployed.stream().allMatch(LivingEntity::isRemoved)
                                        && PowerRuntime.liveOwnedSummons(fixture.hunter).isEmpty()
                                        && state().retainers().equals(savedRecords),
                                "Claim loss retires every live lease and body while preserving the earned roster for safe recovery");
                        close(); helper.succeed();
                    } catch (Throwable failure) { close(); throw failure; }
                });
            } catch (Throwable failure) { close(); throw failure; }
        }
        void defeat(boolean farm, boolean rescue) {
            var target = EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(target != null, "Hostile defeat fixture can be created");
            var previous = fixture.hunter.getTarget();
            Consumer<LivingDeathEvent> cancel = event -> { if (event.getEntity() == target) { event.setCanceled(true); target.setHealth(1); } };
            try {
                target.setPos(fixture.hunter.getX() + 2, fixture.hunter.getY(), fixture.hunter.getZ());
                target.setNoAi(true); target.setNoGravity(true);
                target.getPersistentData().putBoolean("huntersgates_mastery_farm", farm);
                helper.assertTrue(helper.getLevel().addFreshEntity(target), "The real hostile joins the native level");
                fixture.hunter.setTarget(target);
                if (rescue) NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingDeathEvent.class, cancel);
                helper.assertTrue(NativeHunterAccess.hurt(fixture.hunter, target, 2048), "The Hunter causes actual attributed native damage");
                NativeSocietyShadowRetainers.tick(fixture.hunter.getServer());
                if (rescue) helper.assertTrue(target.isAlive(), "The later native death subscriber actually rescues its victim");
                else helper.assertTrue(target.isDeadOrDying(), "The eligible test hit really defeats its hostile");
            } finally {
                if (rescue) NeoForge.EVENT_BUS.unregister(cancel);
                target.discard(); fixture.hunter.setTarget(previous);
            }
        }
        @Override public void close() {
            if (closed) return; closed = true;
            try {
                if (fixture != null) fixture.close();
            } finally {
                var server = helper.getLevel().getServer();
                PowerPolicyServer.update(server, PowerPolicyServer.revision(server), before);
                if (registration != null) registration.close();
            }
        }
    }

    @GameTest(template = "empty", batch = "monarch_void_storage_native", timeoutTicks = 80)
    public static void voidRoutesUseExactSavedSnapshotsAndQuarantineMalformedSchemaTwo(GameTestHelper helper) {
        try (var fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("dimensional_manipulation").orElseThrow())) {
            var ability = PowerCatalog.get().abilities().get(MonarchTechniques.VOID_DOMAIN);
            helper.assertTrue(fixture.prepareForAbility(ability), "The real Void fixture earns its native unique claim");
            var profile = (SocietyHunterProfile) fixture.profile;
            var snapshot = NativeSocietyMonarchAccess.voidRoutes(fixture.hunter).orElseThrow();
            var marker = new NativeMonarchState.Waypoint(0, helper.getLevel().dimension().location().toString(),
                    fixture.hunter.getX(), fixture.hunter.getY(), fixture.hunter.getZ(), helper.getLevel().getGameTime());
            helper.assertTrue(NativeSocietyMonarchAccess.updateVoidRoutes(fixture.hunter, snapshot, List.of(marker)),
                    "The storage helper commits an inert owned waypoint to exactly its snapshotted native record");
            helper.assertTrue(!NativeSocietyMonarchAccess.updateVoidRoutes(fixture.hunter, snapshot, List.of()),
                    "A stale snapshot cannot erase a newer route revision");
            var saved = profile.save();
            var restored = SocietyHunterProfile.load(saved);
            helper.assertTrue(((NativeGrowthCarrier) (Object) restored).hg$getMonarch().waypoints().equals(List.of(marker)),
                    "The actual native profile roundtrip retains finite route data without any live destination/entity object");
            var corrupted = saved.copy(); var encoded = corrupted.getCompound(NativeMonarchCodec.TAG_KEY);
            var entries = encoded.getList("waypoints", net.minecraft.nbt.Tag.TAG_COMPOUND);
            entries.getCompound(0).putDouble("x", Double.NaN);
            var rejected = SocietyHunterProfile.load(corrupted);
            helper.assertTrue(((NativeGrowthCarrier) (Object) rejected).hg$getMonarch() == null
                            && encoded.equals(rejected.save().get(NativeMonarchCodec.TAG_KEY)),
                    "Malformed route values quarantine the original inline state intact");
            var old = NativeMonarchCodec.write(NativeMonarchState.candidate(profile.hunterId, "void", 12, 6, 5));
            old.putInt("schema", 1); old.remove("retainers"); old.remove("waypoints");
            var migrated = NativeMonarchCodec.read(old);
            helper.assertTrue(migrated.retainers().isEmpty() && migrated.waypoints().isEmpty()
                            && migrated.stage() == NativeMonarchState.Stage.CANDIDATE,
                    "Schema one migrates empty owned collections without creating sovereignty or route access");
        }
        helper.succeed();
    }
}
