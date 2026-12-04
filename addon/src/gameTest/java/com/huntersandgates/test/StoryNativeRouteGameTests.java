package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.story.NativeStoryBridge;
import com.huntersandgates.story.recovery.NativeGateRecoveryData;
import com.huntersandgates.story.recovery.NativeTempleRecovery;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.CartenonGateEntity;
import net.solocraft.entity.StatueOfGodEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.CartenonProgressSavedData;
import net.solocraft.util.CartenonTempleManager;

/**
 * Fixture setup supplies a logged-in Survival hunter, their pre-existing Sans
 * ownership, a safe floor and tracked native boss encounters. From the first
 * boss damage onward, native death listeners earn the invitation; the native gate
 * builds/enters the temple, native lethal-damage handling creates the choice, and
 * the native choice handler accepts it. No clear/offer/pending/System setter is used.
 * Controlled damage verifies this integration, not encounter balance or rendered feel.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class StoryNativeRouteGameTests {
    private StoryNativeRouteGameTests() {}

    @GameTest(template = "empty", batch = "story_native_route", timeoutTicks = 2400)
    public static void nativeBossDeathsEarnTempleEntryAndOriginalSystemChoicePreservesSans(GameTestHelper helper) {
        var fixture = TestHunters.opposing(helper);
        var cleanup = new RouteCleanup(helper, fixture);
        helper.testInfo.addListener(cleanup);
        var player = fixture.player;
        var rules = player.server.overworld().getGameRules();
        boolean scriptedIntro = rules.getBoolean(SololevelingModGameRules.SOLO_LEVELING_STORY_MODE);
        // This fixture intentionally exercises SLR's ordinary, supported dungeon route.
        rules.getRule(SololevelingModGameRules.SOLO_LEVELING_STORY_MODE).set(false, player.server);
        try { fixture.observeNativePresences(); }
        finally { rules.getRule(SololevelingModGameRules.SOLO_LEVELING_STORY_MODE).set(scriptedIntro, player.server); }
        player.setData(PowerProfiles.FAMILY, "1:sans");
        var dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("sololeveling:dungeon_dimension_d"));
        ServerLevel dungeon = player.server.getLevel(dimension);
        ServerLevel temple = player.server.getLevel(CartenonTempleManager.CARTENON_DIMENSION);
        helper.assertTrue(dungeon != null && temple != null, "The locked native dungeon and temple dimensions must exist");
        var centre = new BlockPos(helper.absolutePos(new BlockPos(0, 0, 0)).getX() + 4096, 65, 4096);
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            dungeon.setBlock(centre.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
            for (int y = 0; y <= 7; y++) dungeon.setBlock(centre.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        player.teleportTo(dungeon, centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5, 0, 0);
        fixture.acknowledgeNativeTeleports();
        var progress = CartenonProgressSavedData.get(dungeon);
        helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player) && progress.instanceFor(player.getUUID()) == 0,
                "The route starts with no System and no Cartenon invitation");
        var nativeInstances = DungeonInstanceSavedData.get(dungeon);
        int clears = 0;
        for (; clears < 3 && progress.instanceFor(player.getUUID()) == 0; clears++) {
            UUID id = UUID.randomUUID();
            var created = nativeInstances.create(id, ResourceLocation.parse("huntersgates:story_native_route_fixture"),
                    dimension, 91 + clears, 1, dungeon.getGameTime());
            helper.assertTrue(created.success() && created.value() != null, "Native fixture dungeon allocation must succeed");
            var instance = created.value(); cleanup.instances.add(id);
            instance.addParticipant(player.getUUID()); instance.setPlayerStart(centre); instance.setExit(centre.offset(-4, 0, 0));
            instance.setReturnPortalDeferred(true);
            var createdEncounter = instance.createEncounter("boss", ResourceLocation.parse("huntersgates:story_native_boss_fixture"), true, 1, 1);
            helper.assertTrue(createdEncounter.success() && createdEncounter.value() != null, "Native boss encounter allocation must succeed");
            var encounter = createdEncounter.value(); encounter.activate();
            var boss = SololevelingModEntities.ANCIENT_GOLEM.get().create(dungeon);
            helper.assertTrue(boss != null, "Actual native Ancient Golem must instantiate");
            cleanup.actors.add(boss);
            boss.setNoAi(true);
            boss.moveTo(centre.getX() + 4.5, centre.getY(), centre.getZ() + 0.5, 0, 0);
            boss.getPersistentData().putString("slr_dungeon_instance", id.toString());
            boss.getPersistentData().putString("slr_dungeon_encounter", "boss");
            boss.getPersistentData().putString("dungeon_tag", "story-native-route-" + id);
            player.getPersistentData().putString("slr_dungeon_instance", id.toString());
            player.getPersistentData().putString("dungeon_tag", "story-native-route-" + id);
            encounter.trackMob(boss.getUUID());
            helper.assertTrue(dungeon.addFreshEntity(boss), "Native boss must enter its real dimension entity manager");

            // Gameplay boundary: real attributed damage, real death event, original native completion callback.
            boss.hurt(player.damageSources().playerAttack(player), 1_000_000f);
            helper.assertTrue(!boss.isAlive() && encounter.completed() && instance.completed(),
                    "Actual boss death must complete the native tracked encounter and dungeon");
        }
        int templeInstance = progress.instanceFor(player.getUUID()); cleanup.templeInstance = templeInstance;
        helper.assertTrue(clears >= 1 && clears <= 3 && templeInstance > 0
                        && NativeGateRecoveryData.get(player.server).offer(templeInstance).isPresent(),
                "The native UUID-selected clear threshold must create a real, tracked Cartenon offer");
        UUID gateId = NativeGateRecoveryData.get(player.server).offer(templeInstance).orElseThrow().gate();
        var gate = (CartenonGateEntity) dungeon.getEntity(gateId);
        helper.assertTrue(gate != null && gate.isAllowed(player.getUUID()), "Only the native completion owner creates this gate");
        cleanup.actors.add(gate);
        player.teleportTo(dungeon, gate.getX() - 3, gate.getY(), gate.getZ(), 0, 0);
        fixture.acknowledgeNativeTeleports();
        helper.assertTrue(NativeTempleRecovery.status(player) == NativeTempleRecovery.Status.GATE_READY
                        && NativeTempleRecovery.continueTemple(player).changed(),
                "Explicit continuation must invoke the real nearby gate and native temple construction");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(NativeStoryBridge.observe(player).inTemple(),
                        "Native construction and waiting-player transfer must physically enter the matching temple"))
                .thenExecute(fixture::acknowledgeNativeTeleports)
                .thenWaitUntil(() -> helper.assertTrue(player.getPersistentData().getInt("slr_cartenon_entry_protection") == 0,
                        "Wait for the original native entry-protection timer"))
                .thenExecute(() -> {
                    helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player) && !progress.isResolved(player.getUUID()),
                            "Entry alone must never grant System or settle the native choice");
                    var statues = temple.getEntitiesOfClass(StatueOfGodEntity.class, CartenonTempleManager.instanceBounds(templeInstance));
                    helper.assertTrue(!statues.isEmpty(), "The original native generator must provide its actual temple statue");
                    var statue = statues.getFirst();
                    player.hurt(player.damageSources().mobAttack(statue), 1_000_000f);
                    helper.assertTrue(player.isAlive() && player.getPersistentData().getBoolean("slr_cartenon_awakening_pending")
                                    && NativeTempleRecovery.status(player) == NativeTempleRecovery.Status.CHOICE_PENDING,
                            "Native lethal temple damage, not a fixture setter, must open the real System choice");
                    helper.assertTrue(NativeTempleRecovery.continueTemple(player).changed()
                                    && !NativeHunterAccess.isSystemPlayer(player) && !progress.isResolved(player.getUUID()),
                            "Reopening the original prompt must not answer it");
                    CartenonTempleManager.resolveAwakeningChoice(player, true);
                    helper.assertTrue(progress.isResolved(player.getUUID()) && progress.accepted(player.getUUID())
                                    && NativeHunterAccess.isSystemPlayer(player) && player.level().dimension().equals(Level.OVERWORLD),
                            "The original native selection handler must record acceptance, grant its own System and return the player");
                    helper.assertTrue(player.getData(PowerProfiles.FAMILY).equals("1:sans")
                                    && !NativeTempleRecovery.continueTemple(player).changed(),
                            "Native System acquisition preserves pre-existing Sans ownership and cannot repeat through recovery");
                }).thenSucceed();
    }

    private static final class RouteCleanup implements GameTestListener {
        final GameTestHelper helper;
        final TestHunters fixture;
        final List<UUID> instances = new ArrayList<>();
        final List<Entity> actors = new ArrayList<>();
        int templeInstance;
        boolean closed;
        RouteCleanup(GameTestHelper helper, TestHunters fixture) { this.helper = helper; this.fixture = fixture; }
        private void close() {
            if (closed) return; closed = true;
            for (Entity actor : actors) actor.discard();
            var storage = DungeonInstanceSavedData.get(helper.getLevel());
            for (UUID instance : instances) storage.remove(instance);
            var temple = helper.getLevel().getServer().getLevel(CartenonTempleManager.CARTENON_DIMENSION);
            if (temple != null && templeInstance > 0)
                for (Entity actor : temple.getEntities((Entity) null, CartenonTempleManager.instanceBounds(templeInstance),
                        entity -> !(entity instanceof net.minecraft.world.entity.player.Player))) actor.discard();
            fixture.close();
        }
        @Override public void testStructureLoaded(GameTestInfo test) {}
        @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { close(); }
        @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { close(); }
        @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) { close(); }
    }
}
