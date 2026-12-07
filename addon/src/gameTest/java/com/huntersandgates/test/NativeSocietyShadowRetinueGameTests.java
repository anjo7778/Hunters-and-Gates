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
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.util.VesselClaimSavedData;

/** Actual optional-native ownership, finalized deaths and paid deployment; supplied Master/career history is explicit fixture setup. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyShadowRetinueGameTests {
    @GameTest(template = "formation_arena", batch = "monarch_shadow_retinue_native", timeoutTicks = 100)
    public static void shadowRetainersRequireConfirmedHostileDefeatsAndPaidOwnedDeployment(GameTestHelper helper) {
        new ShadowTrial(helper).start();
    }

    @GameTest(template = "formation_arena", batch = "monarch_shadow_native_friendship", timeoutTicks = 100)
    public static void nativeOwnerCannotAttackItsPaidShadowButHostilesAndCopiedTagsRemainVulnerable(GameTestHelper helper) {
        try (var fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("necromancy").orElseThrow())) {
            var profile = (SocietyHunterProfile) fixture.profile;
            var origin = helper.absoluteVec(new Vec3(12.5, 2, 12.5));
            fixture.hunter.setPos(origin); fixture.target.setPos(origin.add(0, 0, 5));
            profile.presenceX = origin.x; profile.presenceY = origin.y; profile.presenceZ = origin.z;
            var ability = PowerCatalog.get().abilities().get(MonarchTechniques.SHADOW_RETINUE);
            helper.assertTrue(fixture.prepareForAbility(ability) && PowerEngine.castNpc(fixture.hunter, ability),
                    "An actual earned Shadow record is deployed through its original paid native cast");
            var bodies = PowerRuntime.liveOwnedSummons(fixture.hunter);
            helper.assertTrue(bodies.size() == 1, "The controlled case owns exactly one real live retainer");
            var body = bodies.getFirst(); float health = body.getHealth();
            fixture.hunter.setTarget(body);
            helper.assertTrue(fixture.hunter.getTarget() != body,
                    "Native target assignment rejects the owner's exact paid Shadow body");
            helper.assertTrue(!body.hurt(fixture.hunter.damageSources().mobAttack(fixture.hunter), 1)
                            && body.getHealth() == health,
                    "The original damage event rejects native owner melee before health or recovery changes");
            helper.assertTrue(body.hurt(fixture.target.damageSources().mobAttack(fixture.target), 1)
                            && body.getHealth() < health,
                    "A real hostile still damages the same attackable paid body through the native pipeline");
            var copied = EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(copied != null, "The unbound comparison body can be created");
            try {
                copied.setPos(origin.add(5, 0, 5)); copied.setNoAi(true); copied.setNoGravity(true);
                copied.getPersistentData().merge(body.getPersistentData());
                helper.assertTrue(helper.getLevel().addFreshEntity(copied), "The tag-only comparison enters the real level");
                float before = copied.getHealth();
                helper.assertTrue(copied.hurt(fixture.hunter.damageSources().mobAttack(fixture.hunter), 1)
                                && copied.getHealth() < before,
                        "Copying temporary-summon metadata cannot manufacture the exact binding's protection");
            } finally { copied.discard(); }
        }
        helper.succeed();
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
                // The earned bodies now deploy around the owner. Keep that actual
                // ring inside the loaded arena, clear of its structure boundary.
                var origin = helper.absoluteVec(new Vec3(12.5, 2, 12.5));
                fixture.hunter.setPos(origin);
                fixture.target.setPos(origin.add(0, 0, 4));
                profile.presenceX = origin.x; profile.presenceY = origin.y; profile.presenceZ = origin.z;
                ((NativeSocietyCombatGameTests.Fixture) fixture.nativeFixture).observer().player.connection
                        .teleport(origin.x, origin.y, origin.z - 3, 0, 0);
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
                        "Only actually earned records are deployed as bounded attackable bodies under the existing summon owner: "
                                + deployed.stream().map(body -> body.getName().getString() + " at " + body.position()).toList()
                                + " from " + state().retainers());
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
