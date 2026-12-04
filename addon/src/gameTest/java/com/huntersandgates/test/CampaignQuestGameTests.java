package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.story.quest.CampaignQuestService;
import com.huntersandgates.story.quest.QuestProgress;
import com.huntersandgates.story.voice.NativeNpcVoices;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/** Actual world/event/serialization fixtures. Direct damage and movement are test inputs, not a human balance playthrough. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CampaignQuestGameTests {
    private CampaignQuestGameTests() {}

    @GameTest(template = "empty", batch = "story_quest_physical", timeoutTicks = 160)
    public static void actualHostileDeathsPhysicalRelayAndSafeReturnAreRequired(GameTestHelper helper) {
        var fixture = new Fixture(helper); var player = fixture.player();
        fixture.action("START");
        fixture.after(5, () -> {
            fixture.action("ENTER"); fixture.nativeFixture.acknowledgeNativeTeleports();
            var initial = fixture.state();
            helper.assertTrue(player.level().dimension().equals(CampaignQuestService.DIMENSION)
                    && initial.phase() == QuestProgress.Phase.ACTIVE && initial.run().enemies().size() == 3,
                    "Entry creates three actual registered hostiles in the dedicated dimension");
            helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player) && fixture.nativeFixture.state().Level == 7,
                    "Entering the original expedition neither grants the System nor changes native level");
            var relay = site(initial, 0);
            helper.assertTrue(player.level().getBlockState(relay).is(Blocks.LODESTONE), "Objective exists as a physical block");
            // A remote event cannot claim the relay, even if it cites its exact position.
            inspect(player, relay);
            helper.assertTrue(fixture.state().run().sites() == 0, "Remote physical interaction is rejected");
            fixture.after(5, () -> {
                var denied = CampaignQuestService.act(player, fixture.state().revision(), "CONTINUE");
                helper.assertTrue(!denied.ok() && fixture.state().history().isEmpty(), "No action can complete missing objectives");
                for (UUID id : List.copyOf(fixture.state().run().enemies())) {
                    var mob = (Mob) player.serverLevel().getEntity(id);
                    helper.assertTrue(mob != null && mob.isAlive(), "A registered actual hostile must exist before damage");
                    mob.hurt(player.damageSources().playerAttack(player), 100000);
                }
                helper.assertTrue(fixture.state().run().defeated().size() == 3 && fixture.state().phase() == QuestProgress.Phase.ACTIVE,
                        "The native death pipeline records actual deaths, but missing discovery still blocks completion");
                player.teleportTo(player.serverLevel(), relay.getX() + .5, relay.getY(), relay.getZ() - 2.5, 0, 0);
                inspect(player, relay);
                helper.assertTrue(fixture.state().phase() == QuestProgress.Phase.CLEARED, "A nearby actual relay interaction supplies the final objective");
                String raw = player.getData(CampaignQuestService.PROGRESS); var saved = player.saveWithoutId(new CompoundTag());
                player.removeData(CampaignQuestService.PROGRESS); player.load(saved);
                helper.assertTrue(raw.equals(player.getData(CampaignQuestService.PROGRESS)), "Native player serialization restores the exact versioned quest ledger");
                fixture.after(5, () -> {
                    fixture.action("CONTINUE");
                    helper.assertTrue(fixture.state().chapter() == 1 && fixture.state().history().size() == 1
                            && player.level() == helper.getLevel(), "Archiving the proved operation unlocks the next chapter and returns safely");
                    helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player), "Completing the landing cannot grant native System ownership");
                    String progressBeforeReplay = player.getData(CampaignQuestService.PROGRESS);
                    fixture.after(5, () -> {
                        fixture.action("REPLAY_PREVIOUS");
                        helper.assertTrue(CampaignQuestService.view(player).scene().id().equals("quest_first_gates")
                                && CampaignQuestService.sceneActors(player).isEmpty()
                                && progressBeforeReplay.equals(player.getData(CampaignQuestService.PROGRESS)),
                                "Archive replay selects only completed narration, with no present actors or progress rewrite");
                        fixture.after(5, () -> {
                            fixture.action("REPLAY_CURRENT");
                            helper.assertTrue(CampaignQuestService.view(player).scene().id().equals("quest_architect")
                                    && progressBeforeReplay.equals(player.getData(CampaignQuestService.PROGRESS)), "Current scene restores without changing history or revision");
                            fixture.close(); helper.succeed();
                        });
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "story_quest_recovery", timeoutTicks = 100)
    public static void unreadableQuestStillAllowsEscapeAndPreservesRawAttachment(GameTestHelper helper) {
        var fixture = new Fixture(helper); var player = fixture.player(); fixture.action("START");
        fixture.after(5, () -> {
            fixture.action("ENTER");
            String future = "{\"schema\":999,\"future\":\"preserve exactly\"}";
            player.setData(CampaignQuestService.PROGRESS, future);
            helper.assertTrue(!CampaignQuestService.view(player).healthy(), "A future record is unavailable, not replaced with a new quest");
            fixture.after(5, () -> {
                // A normal server tick may already have performed the same safety return.
                boolean escaped = player.level() == helper.getLevel()
                        || CampaignQuestService.act(player, 0, "LEAVE").ok();
                helper.assertTrue(escaped && player.level() == helper.getLevel()
                                && future.equals(player.getData(CampaignQuestService.PROGRESS)),
                        "Safety return is independent of the corrupt quest and retains its exact raw bytes");
                helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player), "Corrupt-data recovery cannot grant native power");
                fixture.close(); helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "story_quest_death", timeoutTicks = 180)
    public static void nativeDeathRespawnAndResumePreservePartialEvidence(GameTestHelper helper) {
        var fixture = new Fixture(helper); fixture.action("START");
        fixture.after(5, () -> {
            fixture.action("ENTER"); fixture.nativeFixture.acknowledgeNativeTeleports();
            var player = fixture.player(); var initial = fixture.state(); UUID attempt = initial.run().id();
            var enemy = (Mob) player.serverLevel().getEntity(initial.run().enemies().getFirst());
            helper.assertTrue(enemy != null, "An actual hostile exists for partial evidence");
            enemy.hurt(player.damageSources().playerAttack(player), 100000);
            helper.assertTrue(fixture.state().run().defeated().size() == 1, "Partial native death evidence is recorded before player death");
            player.hurt(player.damageSources().genericKill(), 100000);
            helper.assertTrue(!player.isAlive() && fixture.state().phase() == QuestProgress.Phase.WITHDRAWN,
                    "Actual player death pauses the original encounter without manufacturing completion");
            // The real respawn request also replaces the listener's current player.
            // Calling PlayerList.respawn directly leaves it bound to the dead body.
            player.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            var replacement = player.server.getPlayerList().getPlayer(player.getUUID());
            helper.assertTrue(replacement != null && replacement != player && replacement.connection.player == replacement,
                    "The native respawn request binds the existing transport to its actual replacement player");
            fixture.current = replacement;
            helper.assertTrue(replacement != player && replacement.isAlive() && !replacement.level().dimension().equals(CampaignQuestService.DIMENSION)
                            && fixture.state().run().id().equals(attempt) && fixture.state().run().defeated().size() == 1,
                    "Native respawn copies durable quest evidence and retains its legitimate external respawn location");
            // Native respawn is already proved above. Supply the ordinary movement
            // input needed to begin another expedition from safe, loaded footing.
            fixture.placeOnReturnPad();
            fixture.after(5, () -> {
                fixture.action("ENTER");
                helper.assertTrue(fixture.state().run().id().equals(attempt) && fixture.state().run().defeated().size() == 1
                                && fixture.state().history().isEmpty(), "Resuming continues the same unfinished physical attempt");
                fixture.after(5, () -> { fixture.action("LEAVE"); fixture.close(); helper.succeed(); });
            });
        });
    }

    @GameTest(template = "empty", batch = "story_quest_escort", timeoutTicks = 700)
    public static void nativeHunterIdentityVoiceAndWalkingEscortSurviveThePhysicalCampaign(GameTestHelper helper) {
        var fixture = new Fixture(helper); fixture.action("START");
        fixture.after(5, () -> firstTwo(helper, fixture, 0));
    }
    private static void firstTwo(GameTestHelper helper, Fixture fixture, int chapter) {
        if (chapter == 1) {
            // Explicit native snapshot fixture: the service must accept existing System ownership without fabricating an initial victory.
            fixture.nativeFixture.state().Player = true;
        }
        helper.assertTrue(fixture.state().chapter() == chapter, "The next physical encounter uses its own current chapter");
        fixture.action("ENTER");
        fixture.afterEncounterReady(() -> {
            clearCombatAndRelays(fixture);
            fixture.after(5, () -> {
                fixture.action("CONTINUE");
                if (chapter == 0) fixture.after(5, () -> firstTwo(helper, fixture, 1));
                else {
                    helper.assertTrue(fixture.state().history().get(1).nativeProof() == QuestProgress.NativeProof.INITIAL_SYSTEM_RECORD,
                            "Existing native System access opens the early campaign without waiting for the later return trial");
                    fixture.after(5, () -> {
                        fixture.action("RESCUE"); fixture.after(5, () -> prepareEscort(helper, fixture));
                    });
                }
            });
        });
    }
    private static void prepareEscort(GameTestHelper helper, Fixture fixture) {
        fixture.action("ENTER");
        fixture.afterEncounterReady(() -> beginEscort(helper, fixture));
    }
    private static void beginEscort(GameTestHelper helper, Fixture fixture) {
        clearCombatAndRelays(fixture);
        var actor = fixture.state().actors().getFirst(); var entity = fixture.player().serverLevel().getEntity(actor.id());
        helper.assertTrue(entity instanceof HunterEntity && entity.isAlive(), "Mara uses an actual living required-SLR Hunter rig");
        var hunter = (HunterEntity) entity;
        helper.assertTrue(hunter.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof FollowOwnerGoal),
                "The native follow-owner teleport shortcut is removed from this physical escort");
        String profile = NativeNpcVoices.profile(hunter).orElseThrow(); UUID identity = hunter.getUUID();
        CompoundTag saved = hunter.saveWithoutId(new CompoundTag()); hunter.load(saved);
        helper.assertTrue(identity.equals(hunter.getUUID()) && NativeNpcVoices.profile(hunter).orElseThrow().equals(profile),
                "Actual NPC UUID and voice survive native entity serialization");
        helper.assertTrue(!hunter.getPersistentData().getBoolean("hs_managed_presence"), "The original actor does not impersonate a native society roster identity");
        fixture.player().teleportTo(fixture.player().serverLevel(), hunter.getX() - 1.5, hunter.getY(), hunter.getZ(), 0, 0);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(fixture.player(), InteractionHand.MAIN_HAND, hunter));
        helper.assertTrue(fixture.state().run().escorted().contains(identity) && fixture.state().run().rescued().isEmpty(),
                "Talking begins an escort but does not complete a rescue");
        escortStep(helper, fixture, hunter, 0, 0);
    }
    private static void escortStep(GameTestHelper helper, Fixture fixture, HunterEntity hunter, int waypoint, int elapsed) {
        int[][] route = {{4, -6}, {-6, -6}, {-14, -14}, {-16, -16}};
        BlockPos center = center(fixture.state()); var goal = new Vec3(center.getX() + route[waypoint][0] + .5, 65, center.getZ() + route[waypoint][1] + .5);
        fixture.player().teleportTo(fixture.player().serverLevel(), goal.x, goal.y, goal.z, 0, 0);
        fixture.nativeFixture.acknowledgeNativeTeleports();
        fixture.after(10, () -> {
            helper.assertTrue(hunter.isAlive(), "The actual escort survives the cleared operation");
            if (fixture.state().run().rescued().contains(hunter.getUUID())) {
                helper.assertTrue(fixture.state().phase() == QuestProgress.Phase.CLEARED
                        && hunter.position().distanceToSqr(new Vec3(center.getX() - 15.5, 65, center.getZ() - 15.5)) < 9,
                        "Only the real living actor's arrival at the extraction pad supplies rescue evidence");
                fixture.after(5, () -> {
                    fixture.action("CONTINUE");
                    helper.assertTrue(fixture.state().history().get(2).rescued().equals(List.of(hunter.getUUID()))
                            && fixture.state().actors().getFirst().trust() == 2, "Completed rescue archives its real identity and awards narrative trust exactly once");
                    fixture.close(); helper.succeed();
                });
                return;
            }
            helper.assertTrue(elapsed < 500, "Native escort navigation must reach the actual extraction route without a teleport shortcut");
            int next = hunter.position().distanceToSqr(goal) < 12 && waypoint < route.length - 1 ? waypoint + 1 : waypoint;
            escortStep(helper, fixture, hunter, next, elapsed + 10);
        });
    }
    private static void clearCombatAndRelays(Fixture fixture) {
        var player = fixture.player(); var state = fixture.state();
        for (UUID id : List.copyOf(state.run().enemies())) {
            // A native companion may already have supplied an observed death while
            // the real entity manager settled. An absent, unproved hostile still fails.
            if (fixture.state().run().defeated().contains(id)) continue;
            var entity = player.serverLevel().getEntity(id);
            fixture.helper.assertTrue(entity instanceof Mob && entity.isAlive(),
                    "Actual live hostile exists for chapter " + state.chapter() + ", attempt " + state.run().id()
                            + ", entity " + id + ", phase " + fixture.state().phase());
            var mob = (Mob) entity;
            mob.hurt(player.damageSources().playerAttack(player), 100000);
            fixture.helper.assertTrue(fixture.state().run().defeated().contains(id), "The native death event records the damaged hostile " + id);
        }
        for (int i = 0; i < state.requiredSites(); i++) {
            var site = site(state, i); player.teleportTo(player.serverLevel(), site.getX() + .5, site.getY(), site.getZ() - 2.5, 0, 0); inspect(player, site);
        }
    }
    private static void inspect(ServerPlayer player, BlockPos site) {
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, site,
                new BlockHitResult(Vec3.atCenterOf(site), Direction.NORTH, site, false)));
    }
    private static BlockPos center(QuestProgress state) { return new BlockPos(64 + state.slot() % 64 * 128, 64, 64 + state.slot() / 64 * 128); }
    private static BlockPos site(QuestProgress state, int i) {
        int[][] positions = {{-16, 12}, {16, 12}, {16, -10}, {-16, -5}};
        return center(state).offset(positions[i][0], 1, positions[i][1]);
    }
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper; final TestHunters nativeFixture; ServerPlayer current; boolean closed; int ownedSlot = -1;
        final BlockPos returnFeet;
        Fixture(GameTestHelper helper) {
            StoryTestDimensions.prepare(helper);
            this.helper = helper; nativeFixture = TestHunters.opposing(helper); current = nativeFixture.player; nativeFixture.observeNativePresences();
            player().setGameMode(GameType.SURVIVAL); nativeFixture.state().Level = 7;
            returnFeet = helper.absolutePos(new BlockPos(3, 1, 3));
            // Stay wholly inside the empty template. Real login now enrolls the
            // player in native ticking, so establish actual loaded terrain rather
            // than relying on its pre-login position or an unacknowledged teleport.
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                var feet = returnFeet.offset(dx, 0, dz);
                helper.getLevel().getChunkAt(feet);
                helper.getLevel().setBlockAndUpdate(feet.below(), Blocks.STONE.defaultBlockState());
                for (int dy = 0; dy < 3; dy++) helper.getLevel().setBlockAndUpdate(feet.above(dy), Blocks.AIR.defaultBlockState());
            }
            placeOnReturnPad();
        }
        void placeOnReturnPad() {
            player().teleportTo(helper.getLevel(), returnFeet.getX() + .5, returnFeet.getY(), returnFeet.getZ() + .5, 0, 0);
            player().setDeltaMovement(Vec3.ZERO); player().fallDistance = 0;
            nativeFixture.acknowledgeNativeTeleports();
            // The next delayed step reports movement after the listener's native
            // tick rebases its movement origin to this acknowledged destination.
        }
        void acknowledgeMovement() {
            nativeFixture.acknowledgeNativeTeleports();
            // Server players receive gravity/grounding from client movement. Feed
            // the genuine listener a stationary report with terrain-derived ground
            // state, including after native respawn replaces the ServerPlayer.
            var at = player().position(); var feet = BlockPos.containing(at);
            boolean grounded = Math.abs(at.y - feet.getY()) < 1.0e-6
                    && player().level().getBlockState(feet.below()).isFaceSturdy(player().level(), feet.below(), Direction.UP);
            player().connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(at.x, at.y, at.z, grounded));
        }
        void assertSafeEntryFooting() {
            var player = player(); var level = player.serverLevel(); var feet = player.blockPosition();
            helper.assertTrue(level == helper.getLevel() && player.position().distanceToSqr(Vec3.atBottomCenterOf(returnFeet)) < .01,
                    "Entry fixture remains on its acknowledged return pad: " + player.position() + " in " + level.dimension().location());
            helper.assertTrue(level.getWorldBorder().isWithinBounds(feet)
                            && player.getY() >= level.getMinBuildHeight() + 1 && player.getY() <= level.getMaxBuildHeight() - 3,
                    "The fixture return pad is inside native border and build bounds");
            helper.assertTrue(level.noCollision(player, player.getBoundingBox()) && !level.containsAnyLiquid(player.getBoundingBox())
                            && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP),
                    "Entry fixture has clear, dry, solid footing: feet=" + feet + ", below=" + level.getBlockState(feet.below())
                            + ", box=" + player.getBoundingBox() + ", collisionFree=" + level.noCollision(player, player.getBoundingBox()));
        }
        ServerPlayer player() { return current; }
        QuestProgress state() { return CampaignQuestService.progress(player()).orElseThrow(); }
        void action(String id) {
            if (id.equals("ENTER")) { acknowledgeMovement(); assertSafeEntryFooting(); }
            var result = CampaignQuestService.act(player(), state().revision(), id);
            helper.assertTrue(result.ok(), "Campaign action " + id + " accepted: " + result.message());
            CampaignQuestService.progress(player()).ifPresent(state -> ownedSlot = state.slot());
        }
        void afterEncounterReady(Runnable work) {
            var entered = state();
            awaitEncounter(entered.chapter(), entered.run().id(), 0, work);
        }
        void awaitEncounter(int chapter, UUID attempt, int waited, Runnable work) {
            after(1, () -> {
                var observed = state();
                helper.assertTrue(player().level().dimension().equals(CampaignQuestService.DIMENSION)
                                && observed.chapter() == chapter && observed.phase() == QuestProgress.Phase.ACTIVE
                                && observed.run().id().equals(attempt),
                        "The entered attempt remains active while its actual entity data becomes available");
                var missing = observed.run().enemies().stream().filter(id -> !observed.run().defeated().contains(id))
                        .filter(id -> !(player().serverLevel().getEntity(id) instanceof Mob mob) || !mob.isAlive()).toList();
                var missingActors = observed.actors().stream().filter(QuestProgress.Actor::living)
                        .filter(actor -> !(player().serverLevel().getEntity(actor.id()) instanceof Mob mob) || !mob.isAlive())
                        .map(QuestProgress.Actor::id).toList();
                if (missing.isEmpty() && missingActors.isEmpty()) { work.run(); return; }
                helper.assertTrue(waited < 40, "Actual encounter entities did not settle after entry: chapter=" + chapter
                        + ", attempt=" + attempt + ", missing hostiles=" + missing + ", missing actors=" + missingActors);
                awaitEncounter(chapter, attempt, waited + 1, work);
            });
        }
        void after(long ticks, Runnable work) {
            helper.runAfterDelay(ticks, () -> {
                try { acknowledgeMovement(); work.run(); }
                catch (RuntimeException | AssertionError failure) {
                    try { close(); } catch (RuntimeException | AssertionError cleanup) { failure.addSuppressed(cleanup); }
                    // GameTestInfo catches Exception, not Error. Preserve the
                    // original assertion as the cause of a native test failure.
                    if (failure instanceof RuntimeException runtime) throw runtime;
                    var reported = new GameTestAssertException("Campaign callback failed: " + failure.getMessage());
                    reported.initCause(failure); throw reported;
                }
            });
        }
        @Override public void close() {
            if (closed) return; closed = true;
            var level = player().server.getLevel(CampaignQuestService.DIMENSION);
            if (level != null && ownedSlot >= 0) {
                int x = 64 + ownedSlot % 64 * 128, z = 64 + ownedSlot / 64 * 128;
                for (var mob : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(x - 24, 63, z - 24, x + 24, 78, z + 24)))
                    if (mob.getPersistentData().hasUUID("huntersgates_story_owner")
                            && mob.getPersistentData().getUUID("huntersgates_story_owner").equals(player().getUUID())) mob.discard();
            }
            if (current != nativeFixture.player) { current.server.getPlayerList().remove(current); current.discard(); }
            nativeFixture.close();
        }
    }
}
