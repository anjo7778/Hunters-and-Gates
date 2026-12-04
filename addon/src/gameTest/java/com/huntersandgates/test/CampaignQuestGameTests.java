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
    @GameTest(template = "empty", batch = "story_quest_late", timeoutTicks = 4200)
    public static void guardianJourney(GameTestHelper helper) {
        new Journey(helper, QuestProgress.Route.RESCUE, QuestProgress.Faction.WARDENS, QuestProgress.Ending.GUARDIAN).start();
    }

    @GameTest(template = "empty", batch = "story_quest_late", timeoutTicks = 4200)
    public static void seekerJourney(GameTestHelper helper) {
        new Journey(helper, QuestProgress.Route.RESEARCH, QuestProgress.Faction.SEEKERS, QuestProgress.Ending.SEEKER).start();
    }

    @GameTest(template = "empty", batch = "story_quest_late", timeoutTicks = 4200)
    public static void vanguardJourney(GameTestHelper helper) {
        new Journey(helper, QuestProgress.Route.RESEARCH, QuestProgress.Faction.WARDENS, QuestProgress.Ending.VANGUARD).start();
    }

    /** Three controlled native journeys, not human balance or fresh-server reload evidence. */
    private static final class Journey implements net.minecraft.gametest.framework.GameTestListener {
        private static final int[][] WALK = {{14, -3}, {4, -6}, {-6, -6}, {-14, -14}, {-16, -16}};
        // The breach has a two-block barricade at x=4..8,z=-5. The
        // controlled player walks north around it before leading the party west.
        private static final int[][] BREACH_WALK = {{14, -3}, {14, -10}, {0, -10}, {-14, -10}, {-16, -16}};
        final Fixture fixture;
        final GameTestHelper helper;
        final QuestProgress.Route route;
        final QuestProgress.Faction faction;
        final QuestProgress.Ending ending;
        final java.util.Map<QuestProgress.Role, UUID> actors = new java.util.EnumMap<>(QuestProgress.Role.class);
        final java.util.Map<UUID, String> voices = new java.util.HashMap<>();
        boolean resumedIvo;

        Journey(GameTestHelper helper, QuestProgress.Route route, QuestProgress.Faction faction, QuestProgress.Ending ending) {
            this.helper = helper; this.fixture = new Fixture(helper);
            this.route = route; this.faction = faction; this.ending = ending;
            helper.testInfo.addListener(this);
        }
        void start() {
            // Explicit pre-existing family context, matching the separate native acquisition fixture.
            fixture.player().setData(com.huntersandgates.power.PowerProfiles.FAMILY, "1:sans");
            com.huntersandgates.power.PowerProfiles.ensureAwakening(fixture.player());
            action("START"); fixture.after(5, () -> enterChapter(0));
        }
        void action(String id) {
            var before = NativeCheckpoint.read(fixture);
            fixture.action(id);
            helper.assertTrue(before.equals(NativeCheckpoint.read(fixture)),
                    "Campaign action " + id + " cannot grant native System, rank, class, level, gold, skills or family qualification");
        }
        void enterChapter(int chapter) {
            helper.assertTrue(fixture.state().chapter() == chapter && fixture.state().history().size() == chapter
                    && fixture.state().phase() == QuestProgress.Phase.READY,
                    "Every later chapter follows only the previously proved physical operations");
            if (chapter == 1) {
                // Test-only existing-System context. This does NOT claim earned selection;
                // StoryNativeRouteGameTests independently proves the real acquisition chain.
                helper.assertTrue(!NativeHunterAccess.isSystemPlayer(fixture.player()), "The landing did not grant System access");
                fixture.nativeFixture.state().Player = true;
            }
            String choice = switch (chapter) { case 2 -> route.name(); case 5 -> faction.name(); case 6 -> ending.name(); default -> null; };
            if (choice != null) { action(choice); fixture.after(5, this::enterChosen); }
            else enterChosen();
        }
        void enterChosen() {
            action("ENTER"); fixture.afterEncounterReady(this::entered);
        }
        void entered() {
            var state = fixture.state();
            assertActors();
            helper.assertTrue(state.run().enemies().size() == state.requiredEnemies()
                    && state.run().sites() == 0 && state.history().size() == state.chapter(),
                    "The actual new attempt starts with registered opposition and no invented relay or chapter receipts");
            if (state.chapter() >= 5)
                helper.assertTrue(state.run().participants().isEmpty(), "The late combat chapters do not require imaginary rescue participants");
            if (state.chapter() == 2) {
                helper.assertTrue(state.requiredEnemies() == (route == QuestProgress.Route.RESCUE ? 4 : 6)
                        && state.requiredSites() == (route == QuestProgress.Route.RESCUE ? 2 : 3),
                        "The committed rescue/research decision changes actual registered opposition and sites");
                var mara = actualActor(actors.get(QuestProgress.Role.SCOUT));
                helper.assertTrue(state.run().defeated().size() < state.requiredEnemies(), "The route choice is checked before combat resolves");
                talk(mara);
                helper.assertTrue(fixture.state().run().escorted().contains(mara.getUUID()) == (route == QuestProgress.Route.RESCUE)
                        && fixture.state().run().rescued().isEmpty(),
                        "Rescue permits immediate following; research waits for real combat and neither conversation completes extraction");
            }
            if (state.chapter() == 5) {
                var centre = center(state); var level = fixture.player().serverLevel();
                if (faction == QuestProgress.Faction.WARDENS) {
                    helper.assertTrue(level.getBlockState(centre.offset(-17, 1, -10)).is(Blocks.DEEPSLATE_BRICKS)
                            && state.requiredEnemies() == 6 && state.requiredSites() == 3,
                            "Wardens provide actual cover and their own bounded objective set");
                } else helper.assertTrue(level.getBlockState(centre.offset(-17, 1, -10)).isAir()
                        && level.getBlockState(centre.offset(-9, 1, -8)).is(Blocks.AMETHYST_BLOCK)
                        && level.getBlockState(centre).is(Blocks.CYAN_CONCRETE)
                        && state.requiredEnemies() == 8 && state.requiredSites() == 4,
                        "Seekers produce the exposed physical survey, extra opposition and fourth relay");
            }
            if (state.chapter() == 4) {
                helper.assertTrue(state.run().participants().size() == 3
                        && new java.util.HashSet<>(state.run().participants()).equals(new java.util.HashSet<>(actors.values())),
                        "The breach protects all three original living identities");
                assertWaiting(2, 6); defeatRange(0, 2);
                awaitVulnerable(2, 4, 0, () -> {
                    assertWaiting(4, 6); defeatRange(2, 4);
                    awaitVulnerable(4, 6, 0, () -> { defeatRange(4, 6); inspectRelays(); });
                });
            } else if (state.chapter() == 6) {
                int boss = state.run().enemies().size() - 1;
                helper.assertTrue(state.requiredEnemies() == (ending == QuestProgress.Ending.VANGUARD ? 9 : 7)
                        && state.requiredSites() == (ending == QuestProgress.Ending.SEEKER ? 4 : ending == QuestProgress.Ending.VANGUARD ? 2 : 3),
                        "Each final choice changes the real encounter requirements");
                assertWaiting(boss, boss + 1); defeatRange(0, boss);
                awaitVulnerable(boss, boss + 1, 0, () -> { defeatRange(boss, boss + 1); inspectRelays(); });
            } else { defeatRange(0, state.run().enemies().size()); inspectRelays(); }
        }
        Mob hostile(int index) {
            UUID id = fixture.state().run().enemies().get(index);
            var entity = fixture.player().serverLevel().getEntity(id);
            helper.assertTrue(entity instanceof Mob && entity.isAlive(), "Missing actual living hostile " + id + " in chapter " + fixture.state().chapter());
            return (Mob) entity;
        }
        void assertWaiting(int first, int last) {
            for (int i = first; i < last; i++) {
                var mob = hostile(i); float health = mob.getHealth();
                helper.assertTrue(mob.isInvulnerable() && mob.isNoAi(), "Future wave/Sentinel starts under native waiting protection");
                boolean damaged = mob.hurt(fixture.player().damageSources().playerAttack(fixture.player()), 100000);
                helper.assertTrue(!damaged && mob.isAlive() && mob.getHealth() == health
                        && !fixture.state().run().defeated().contains(mob.getUUID()),
                        "Ordinary attributed Survival damage cannot bypass a waiting wave or Sentinel");
            }
        }
        void defeatRange(int first, int last) {
            for (int i = first; i < last; i++) {
                UUID id = fixture.state().run().enemies().get(i);
                // A companion's genuine prior kill is valid; an absent unproved mob is not.
                if (fixture.state().run().defeated().contains(id)) continue;
                var mob = hostile(i);
                helper.assertTrue(!mob.isInvulnerable() && !mob.isNoAi(), "Only genuinely activated opposition can be defeated");
                mob.hurt(fixture.player().damageSources().playerAttack(fixture.player()), 100000);
                helper.assertTrue(fixture.state().run().defeated().contains(id), "The actual native death event supplies opposition evidence");
            }
        }
        void awaitVulnerable(int first, int last, int waited, Runnable ready) {
            fixture.after(1, () -> {
                helper.assertTrue(fixture.state().phase() == QuestProgress.Phase.ACTIVE, "The physical attempt stays active between waves");
                boolean active = true;
                for (int i = first; i < last; i++) {
                    if (fixture.state().run().defeated().contains(fixture.state().run().enemies().get(i))) continue;
                    var mob = hostile(i); active &= !mob.isInvulnerable() && !mob.isNoAi();
                }
                if (active) { ready.run(); return; }
                // The production session allows eight load-settling samples at
                // ten-player-tick intervals before its first active update.
                // Actual bodies can arrive sooner; do not race that 90-tick window.
                if (waited >= 120) {
                    var state = fixture.state(); var player = fixture.player();
                    var bodies = new java.util.ArrayList<String>();
                    for (int i = first; i < last; i++) {
                        UUID id = state.run().enemies().get(i);
                        var entity = player.serverLevel().getEntity(id);
                        bodies.add(i + ":" + id + ", defeated=" + state.run().defeated().contains(id)
                                + (entity instanceof Mob mob ? ", alive=" + mob.isAlive() + ", invulnerable=" + mob.isInvulnerable()
                                + ", noAI=" + mob.isNoAi() + ", tick=" + mob.tickCount + ", at=" + mob.position() : ", body=" + entity));
                    }
                    helper.assertTrue(false, "Native wave/Sentinel readiness did not advance after its preceding actual deaths: chapter="
                            + state.chapter() + ", indices=" + first + ".." + last + ", defeated=" + state.run().defeated()
                            + ", waited=" + waited + ", playerTick=" + player.tickCount + ", playerAt=" + player.position()
                            + ", section=" + player.getLastSectionPos() + ", dimension=" + player.level().dimension().location()
                            + ", bodies=" + bodies);
                }
                awaitVulnerable(first, last, waited + 1, ready);
            });
        }
        void inspectRelays() {
            var state = fixture.state();
            helper.assertTrue(state.run().defeated().size() == state.requiredEnemies(), "Every combat objective has an actual death receipt");
            for (int i = 0; i < state.requiredSites(); i++) {
                var relay = site(state, i); move(relay.getX() + .5, relay.getY(), relay.getZ() - 2.5);
                helper.assertTrue(fixture.player().level().getBlockState(relay).is(Blocks.LODESTONE), "The required relay exists in the generated chapter");
                inspect(fixture.player(), relay);
                helper.assertTrue((fixture.state().run().sites() & 1 << i) != 0
                        && fixture.player().level().getBlockState(relay.below()).is(Blocks.LIME_CONCRETE),
                        "Reachable physical interaction records the actual relay and changes its marker");
            }
            if (state.chapter() == 3 && !resumedIvo) { resumeIvo(); return; }
            escortNext(0);
        }
        void resumeIvo() {
            resumedIvo = true; var before = fixture.state(); UUID attempt = before.run().id();
            helper.assertTrue(before.phase() == QuestProgress.Phase.ACTIVE && before.run().rescued().isEmpty(),
                    "Discoveries and defeated guardians cannot replace Ivo's living extraction");
            // Native serializer evidence on the existing real bodies, not reconstruction
            // of a missing actor and not a claim of a fresh-server disk reload.
            for (UUID id : actors.values()) {
                var mob = actualActor(id); var saved = mob.saveWithoutId(new CompoundTag()); mob.load(saved);
                helper.assertTrue(id.equals(mob.getUUID()) && voices.get(id).equals(NativeNpcVoices.profile(mob).orElse("")),
                        "The same actual actor's UUID and voice binding survive native entity serialization");
            }
            fixture.after(5, () -> {
                action("LEAVE");
                String raw = fixture.player().getData(CampaignQuestService.PROGRESS);
                var savedPlayer = fixture.player().saveWithoutId(new CompoundTag());
                fixture.player().removeData(CampaignQuestService.PROGRESS); fixture.player().load(savedPlayer);
                helper.assertTrue(raw.equals(fixture.player().getData(CampaignQuestService.PROGRESS))
                        && fixture.state().phase() == QuestProgress.Phase.WITHDRAWN,
                        "Native player serialization preserves the withdrawn real attempt and its collected evidence");
                fixture.after(5, () -> {
                    action("ENTER"); fixture.afterEncounterReady(() -> {
                        helper.assertTrue(fixture.state().run().id().equals(attempt)
                                && fixture.state().run().defeated().equals(before.run().defeated())
                                && fixture.state().run().sites() == before.run().sites()
                                && fixture.state().history().equals(before.history()),
                                "Resume keeps the same operation, actual evidence and earlier chapter history");
                        assertActors(); escortNext(0);
                    });
                });
            });
        }
        void escortNext(int index) {
            var participants = fixture.state().run().participants();
            if (index >= participants.size()) { resolved(); return; }
            UUID id = participants.get(index); var actor = actualActor(id);
            helper.assertTrue(!fixture.state().run().rescued().contains(id), "This operation still requires this actual survivor's extraction");
            talk(actor);
            helper.assertTrue(fixture.state().run().escorted().contains(id) && !fixture.state().run().rescued().contains(id),
                    "Actual nearby conversation begins following without manufacturing a rescue");
            walk(id, index, 0, 0);
        }
        void walk(UUID id, int participant, int waypoint, int elapsed) {
            var state = fixture.state(); var centre = center(state); var actor = actualActor(id);
            int[][] waypoints = state.chapter() == 4 ? BREACH_WALK : WALK;
            var destination = new Vec3(centre.getX() + waypoints[waypoint][0] + .5, 65, centre.getZ() + waypoints[waypoint][1] + .5);
            var lead = playerLead(actor, destination, centre);
            helper.assertTrue(actor.position().distanceToSqr(lead) < 8 * 8,
                    "The controlled player cannot abandon an escort outside its native leash: " + navigationDetails(actor));
            move(lead.x, lead.y, lead.z);
            fixture.after(10, () -> {
                var actual = actualActor(id);
                helper.assertTrue(fixture.state().actors().stream().allMatch(QuestProgress.Actor::living), "A missing or dead companion is never replaced to satisfy this survivor journey");
                if (fixture.state().run().rescued().contains(id)) {
                    helper.assertTrue(actual.position().distanceToSqr(Vec3.atBottomCenterOf(centre.offset(-16, 1, -16))) < 9,
                            "The living companion itself walks onto extraction; only the player receives fixture movement");
                    escortNext(participant + 1); return;
                }
                if (elapsed >= 600) helper.assertTrue(false, "Actual " + actual.getDisplayName().getString()
                        + " navigation did not reach extraction: at=" + actual.position() + ", goal=" + destination
                        + ", playerLead=" + lead + ", playerDistance=" + actual.distanceTo(fixture.player())
                        + ", waypoint=" + waypoint + ", chapter=" + fixture.state().chapter() + ", " + navigationDetails(actual));
                int next = actual.position().distanceToSqr(destination) < 12 && waypoint + 1 < waypoints.length ? waypoint + 1 : waypoint;
                walk(id, participant, next, elapsed + 10);
            });
        }
        Vec3 playerLead(Mob actor, Vec3 destination, BlockPos centre) {
            var player = fixture.player(); var level = player.serverLevel();
            var current = player.position();
            var currentCell = new BlockPos(player.getBlockX(), 65, player.getBlockZ());
            boolean retained = actor.position().distanceToSqr(current) < 8 * 8
                    && Math.abs(currentCell.getX() - centre.getX()) <= 21
                    && Math.abs(currentCell.getZ() - centre.getZ()) <= 21
                    && safeLeadCell(actor, currentCell);
            // Native navigation stops near the player, not at the exact cell
            // centre. Keep the clear lead until the actor approaches, then
            // advance from that reached player cell so a corner is not chosen
            // forever from the actor's still-adjacent floored cell.
            if (retained && actor.position().distanceToSqr(current) >= 3 * 3) return current;
            var start = retained ? currentCell : new BlockPos(actor.getBlockX(), 65, actor.getBlockZ());
            var goal = BlockPos.containing(destination);
            var pending = new java.util.ArrayDeque<BlockPos>();
            var previous = new java.util.HashMap<BlockPos, BlockPos>();
            pending.add(start); previous.put(start, start);
            // Read only this room's 43x43 interior. Native Villager activity may
            // move Ivo before his turn; the controlled player must lead from his
            // actual body instead of jumping from the conversation to a distant
            // authored waypoint outside the unchanged 18-block escort leash.
            while (!pending.isEmpty() && previous.size() <= 43 * 43) {
                var at = pending.removeFirst();
                if (at.equals(goal)) break;
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    var next = at.relative(direction);
                    if (Math.abs(next.getX() - centre.getX()) > 21 || Math.abs(next.getZ() - centre.getZ()) > 21
                            || previous.containsKey(next) || !safeLeadCell(actor, next)) continue;
                    previous.put(next, at); pending.addLast(next);
                }
            }
            helper.assertTrue(previous.containsKey(goal), "No safe loaded player lead reaches the authored escort waypoint: actor="
                    + actor.position() + ",goal=" + destination + ",searched=" + previous.size()
                    + ",chapter=" + fixture.state().chapter() + ",dimension=" + level.dimension().location() + "," + navigationDetails(actor));
            var path = new java.util.ArrayList<BlockPos>();
            for (var at = goal; !at.equals(start); at = previous.get(at)) path.add(at);
            java.util.Collections.reverse(path);
            if (path.isEmpty()) {
                helper.assertTrue(safeLeadCell(actor, goal), "The final player lead must have real clear footing");
                return destination;
            }
            int dx = path.getFirst().getX() - start.getX(), dz = path.getFirst().getZ() - start.getZ();
            Vec3 lead = retained ? current : null; var last = start;
            // At most six adjacent, straight, clear cells: no shortcut across a
            // corner or cover. Only the player's test input changes. The actor
            // keeps its original Brain, navigation and ordinary rescue checks.
            for (int i = 0; i < Math.min(6, path.size()); i++) {
                var at = path.get(i);
                if (at.getX() - last.getX() != dx || at.getZ() - last.getZ() != dz) break;
                var candidate = Vec3.atBottomCenterOf(at);
                // A companion can lag behind a valid lead. Hold it rather than
                // abandoning the actor or failing before its real next tick.
                if (actor.position().distanceToSqr(candidate) >= 8 * 8) break;
                lead = candidate; last = at;
            }
            helper.assertTrue(lead != null, "No bounded clear player lead remains within the native escort leash: actor="
                    + actor.position() + ",goal=" + destination + "," + navigationDetails(actor));
            return lead;
        }
        boolean safeLeadCell(Mob actor, BlockPos at) {
            var player = fixture.player(); var level = player.serverLevel();
            if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null
                    || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) return false;
            var position = Vec3.atBottomCenterOf(at);
            return !level.getBlockCollisions(actor, actor.getBoundingBox().move(position.subtract(actor.position()))).iterator().hasNext()
                    && !level.getBlockCollisions(player, player.getBoundingBox().move(position.subtract(player.position()))).iterator().hasNext();
        }
        String navigationDetails(Mob mob) {
            var path = mob.getNavigation().getPath(); var nodes = new java.util.ArrayList<String>();
            if (path != null) for (int i = Math.max(0, path.getNextNodeIndex()); i < Math.min(path.getNodeCount(), path.getNextNodeIndex() + 6); i++)
                nodes.add(path.getNodePos(i).toString());
            var target = mob.getTarget(); var feet = mob.blockPosition(); var level = mob.level();
            return "nativeTick=" + mob.tickCount + ", noAI=" + mob.isNoAi() + ", onGround=" + mob.onGround()
                    + ", movement=" + mob.getDeltaMovement() + ", horizontalCollision=" + mob.horizontalCollision
                    + ", clearBody=" + level.noCollision(mob, mob.getBoundingBox())
                    + ", clearMargin=" + level.noCollision(mob, mob.getBoundingBox().inflate(.05))
                    + ", target=" + (target == null ? "none" : target.getUUID() + "/alive=" + target.isAlive() + "/at=" + target.position())
                    + ", navigationDone=" + mob.getNavigation().isDone()
                    + ", path=" + (path == null ? "none" : "reachable=" + path.canReach() + ", next=" + path.getNextNodeIndex()
                    + "/" + path.getNodeCount() + ", nodes=" + nodes)
                    + ", feet=" + level.getBlockState(feet) + ", below=" + level.getBlockState(feet.below())
                    + ", north=" + level.getBlockState(feet.north()) + ", south=" + level.getBlockState(feet.south())
                    + ", west=" + level.getBlockState(feet.west()) + ", east=" + level.getBlockState(feet.east());
        }
        void talk(Mob mob) {
            move(mob.getX() - 1.5, mob.getY(), mob.getZ());
            helper.assertTrue(mob.hasLineOfSight(fixture.player()), "The real companion interaction has line of sight");
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(fixture.player(), InteractionHand.MAIN_HAND, mob));
        }
        void move(double x, double y, double z) {
            var player = fixture.player(); player.teleportTo(player.serverLevel(), x, y, z, 0, 0);
            fixture.nativeFixture.acknowledgeNativeTeleports();
        }
        Mob actualActor(UUID id) {
            var entity = fixture.player().serverLevel().getEntity(id);
            helper.assertTrue(entity instanceof Mob && entity.isAlive(), "The original actor must exist alive: " + id);
            return (Mob) entity;
        }
        void assertActors() {
            var state = fixture.state(); int expected = state.chapter() < 2 ? 0 : Math.min(3, state.chapter() - 1);
            helper.assertTrue(state.actors().size() == expected, "Only the authored actual arrivals join this expedition");
            for (var person : state.actors()) {
                helper.assertTrue(person.living(), "An earlier companion loss cannot be hidden by a new body");
                var mob = actualActor(person.id()); UUID prior = actors.putIfAbsent(person.role(), person.id());
                helper.assertTrue(prior == null || prior.equals(person.id()), "Companion roles preserve the same native identity between chapters");
                helper.assertTrue(person.role() == QuestProgress.Role.ARCHIVIST
                        ? mob instanceof net.minecraft.world.entity.npc.Villager : mob instanceof HunterEntity,
                        "The campaign preserves each actor's real native rig");
                String voice = NativeNpcVoices.profile(mob).orElseThrow(); String priorVoice = voices.putIfAbsent(person.id(), voice);
                helper.assertTrue(voice.equals(person.role().profile()) && (priorVoice == null || priorVoice.equals(voice)), "The same native actor retains the original approved voice");
                helper.assertTrue(!mob.getPersistentData().getBoolean("hs_managed_presence"), "An expedition actor never impersonates a Society roster member");
                if (mob instanceof HunterEntity hunter) helper.assertTrue(hunter.goalSelector.getAvailableGoals().stream()
                        .noneMatch(goal -> goal.getGoal() instanceof FollowOwnerGoal), "The physical Hunter escort has no owner-teleport shortcut");
            }
        }
        void resolved() {
            var before = fixture.state();
            helper.assertTrue(before.phase() == QuestProgress.Phase.CLEARED
                    && new java.util.HashSet<>(before.run().rescued()).equals(new java.util.HashSet<>(before.run().participants()))
                    && before.actors().stream().allMatch(QuestProgress.Actor::living),
                    "Only actual combat, discoveries and all required living extractions resolve this journey");
            fixture.after(5, () -> {
                action("CONTINUE"); var state = fixture.state(); var record = state.history().get(before.chapter());
                helper.assertTrue(record.attempt().equals(before.run().id()) && record.defeated() == before.requiredEnemies()
                        && record.sites() == before.requiredSites() && record.rescued().equals(before.run().rescued())
                        && record.lost().isEmpty() && record.missing().isEmpty(), "The archived chapter describes only the operation that actually happened");
                if (before.chapter() == 1) helper.assertTrue(record.nativeProof() == QuestProgress.NativeProof.INITIAL_SYSTEM_RECORD,
                        "Existing-System setup is labeled current native context, never an invented temple victory or return trial");
                if (state.phase() == QuestProgress.Phase.ENDED) finish();
                else fixture.after(5, () -> enterChapter(before.chapter() + 1));
            });
        }
        void finish() {
            var completed = fixture.state(); assertActors(); aftermath();
            helper.assertTrue(completed.history().size() == 7 && completed.ending() == ending && completed.route() == route
                    && completed.faction() == faction && actors.size() == 3 && resumedIvo,
                    "The physical journey reaches its selected ending with all seven real outcomes and three original survivors");
            String raw = fixture.player().getData(CampaignQuestService.PROGRESS);
            fixture.after(5, () -> {
                action("LEAVE"); helper.assertTrue(raw.equals(fixture.player().getData(CampaignQuestService.PROGRESS)), "Leaving an ending changes no campaign evidence");
                fixture.after(5, () -> {
                    action("ENTER");
                    awaitAftermath(completed, raw, fixture.player().tickCount, 0);
                });
            });
        }
        void awaitAftermath(QuestProgress completed, String raw, int enteredPlayerTick, int waited) {
            fixture.after(1, () -> {
                int elapsed = waited + 1;
                var player = fixture.player(); var observed = fixture.state(); var level = player.serverLevel();
                helper.assertTrue(level.dimension().equals(CampaignQuestService.DIMENSION)
                                && observed.phase() == QuestProgress.Phase.ENDED
                                && raw.equals(player.getData(CampaignQuestService.PROGRESS))
                                && observed.slot() == completed.slot() && observed.run().id().equals(completed.run().id())
                                && observed.actors().equals(completed.actors()),
                        "Visit aftermath retains the exact ending, original attempt, actor ledger and owned room: "
                                + aftermathDiagnostics(observed, elapsed, enteredPlayerTick));
                boolean present = true;
                for (var person : observed.actors()) {
                    helper.assertTrue(person.living() && person.id().equals(actors.get(person.role())),
                            "Aftermath cannot replace a survivor or hide a recorded loss");
                    var entity = level.getEntity(person.id());
                    if (entity == null) { present = false; continue; }
                    helper.assertTrue(entity instanceof Mob && entity.isAlive(),
                            "A returned original actor must remain alive: " + aftermathDiagnostics(observed, elapsed, enteredPlayerTick));
                    helper.assertTrue(NativeNpcVoices.profile(entity).filter(profile -> profile.equals(voices.get(person.id()))).isPresent(),
                            "A returned original actor must retain the same native voice binding");
                }
                // Production allows eight 10-tick passes for asynchronous entity
                // loading. Observe its first settled pass as well; never spawn,
                // heal or move a missing companion to satisfy this assertion.
                if (present && elapsed >= 90 && player.tickCount - enteredPlayerTick >= 90) {
                    assertActors(); aftermath();
                    helper.assertTrue(player.getData(com.huntersandgates.power.PowerProfiles.FAMILY).equals("1:sans")
                            && NativeHunterAccess.isSystemPlayer(player), "The expedition preserves the pre-existing family and supplied native System context");
                    fixture.after(5, () -> { action("LEAVE"); fixture.close(); helper.succeed(); });
                    return;
                }
                helper.assertTrue(elapsed < 120, "Original aftermath entities did not settle within 120 actual ticks: "
                        + aftermathDiagnostics(observed, elapsed, enteredPlayerTick));
                awaitAftermath(completed, raw, enteredPlayerTick, elapsed);
            });
        }
        String aftermathDiagnostics(QuestProgress state, int elapsed, int enteredPlayerTick) {
            var player = fixture.player(); var level = player.serverLevel(); var centre = center(state);
            var chunks = new java.util.ArrayList<String>();
            for (int x = (centre.getX() - 22) >> 4; x <= (centre.getX() + 22) >> 4; x++)
                for (int z = (centre.getZ() - 22) >> 4; z <= (centre.getZ() + 22) >> 4; z++) {
                    var at = new BlockPos(x * 16 + 8, 65, z * 16 + 8);
                    chunks.add(x + ":" + z + "[loaded=" + (level.getChunkSource().getChunkNow(x, z) != null)
                            + ",entityTicking=" + level.isPositionEntityTicking(at) + "]");
                }
            var people = state.actors().stream().map(person -> {
                var entity = level.getEntity(person.id());
                return person.role() + ":" + person.id() + ":" + person.status() + "=" + (entity == null ? "not loaded"
                        : entity.getType() + "[alive=" + entity.isAlive() + ",removed=" + entity.getRemovalReason()
                        + ",position=" + entity.position() + ",entityTicking=" + level.isPositionEntityTicking(entity.blockPosition()) + "]");
            }).toList();
            return "phase=" + state.phase() + ",chapter=" + state.chapter() + ",slot=" + state.slot()
                    + ",dimension=" + level.dimension().location() + ",waited=" + elapsed
                    + ",nativePlayerTicks=" + (player.tickCount - enteredPlayerTick) + ",actors=" + people + ",chunks=" + chunks;
        }
        void aftermath() {
            var state = fixture.state(); var centre = center(state); var level = fixture.player().serverLevel();
            helper.assertTrue(state.phase() == QuestProgress.Phase.ENDED && level.dimension().equals(CampaignQuestService.DIMENSION), "Aftermath is an actual visited place");
            var interior = level.getBlockState(centre.offset(0, 3, 18));
            var marker = level.getBlockState(centre.offset(0, 1, -5));
            switch (ending) {
                case GUARDIAN -> helper.assertTrue(interior.is(Blocks.REINFORCED_DEEPSLATE)
                        && marker.is(Blocks.CHISELED_QUARTZ_BLOCK) && level.getBlockState(centre.offset(0, 6, 18)).is(Blocks.OBSIDIAN), "Guardian leaves a sealed sanctuary and its memorial");
                case SEEKER -> helper.assertTrue(interior.is(Blocks.CYAN_STAINED_GLASS)
                        && marker.is(Blocks.CHISELED_BOOKSHELF) && level.getBlockState(centre.offset(0, 6, 18)).is(Blocks.OBSIDIAN), "Seeker leaves the contained observation window and research station");
                case VANGUARD -> helper.assertTrue(interior.isAir() && level.getBlockState(centre.offset(0, 6, 18)).isAir()
                        && marker.is(Blocks.CHISELED_POLISHED_BLACKSTONE)
                        && level.getBlockState(centre.offset(-2, 1, 18)).is(Blocks.CRYING_OBSIDIAN)
                        && level.getBlockState(centre.offset(2, 1, 18)).is(Blocks.CRYING_OBSIDIAN), "Vanguard removes the crossing and retains its actual broken lower remnants");
                default -> throw new GameTestAssertException("No authored ending was selected");
            }
            helper.assertTrue(CampaignQuestService.view(fixture.player()).scene().id().equals("ending_" + ending.name().toLowerCase(java.util.Locale.ROOT)),
                    "The current narration agrees with the actual ending geometry");
        }
        @Override public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo test) {}
        @Override public void testPassed(net.minecraft.gametest.framework.GameTestInfo test, net.minecraft.gametest.framework.GameTestRunner runner) { fixture.close(); }
        @Override public void testFailed(net.minecraft.gametest.framework.GameTestInfo test, net.minecraft.gametest.framework.GameTestRunner runner) { fixture.close(); }
        @Override public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo oldTest, net.minecraft.gametest.framework.GameTestInfo newTest,
                net.minecraft.gametest.framework.GameTestRunner runner) { fixture.close(); }
    }

    /** Snapshot immediately around a noncombat action; ordinary native combat remains free to award its own outcomes. */
    private record NativeCheckpoint(boolean system, String rank, String hunterClass, double level, double gold,
                                    String family, boolean progressionPresent, CompoundTag progression, List<String> learned,
                                    int templeInstance, boolean templeResolved, boolean templeAccepted, boolean returnCleared) {
        static NativeCheckpoint read(Fixture fixture) {
            var player = fixture.player(); var variables = fixture.nativeFixture.state();
            var observed = com.huntersandgates.story.NativeStoryBridge.observe(player);
            boolean present = player.hasData(com.huntersandgates.power.PowerProfiles.PROGRESSION);
            return new NativeCheckpoint(variables.Player, NativeHunterAccess.rank(player), NativeHunterAccess.hunterClass(player).toString(),
                    variables.Level, variables.golds, player.hasData(com.huntersandgates.power.PowerProfiles.FAMILY)
                            ? player.getData(com.huntersandgates.power.PowerProfiles.FAMILY) : "", present,
                    present ? player.getData(com.huntersandgates.power.PowerProfiles.PROGRESSION).copy() : new CompoundTag(),
                    List.copyOf(NativeHunterAccess.learned(player)), observed.nativeTempleInstance(), observed.nativeTempleResolved(),
                    observed.nativeTempleAccepted(), observed.returnTrial().cleared());
        }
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
