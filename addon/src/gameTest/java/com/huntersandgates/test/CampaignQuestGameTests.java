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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModItems;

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
        approachCompanion(helper, fixture, hunter);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(fixture.player(), InteractionHand.MAIN_HAND, hunter));
        helper.assertTrue(fixture.state().run().escorted().contains(identity) && fixture.state().run().rescued().isEmpty(),
                "Talking begins an escort but does not complete a rescue");
        escortStep(helper, fixture, hunter, 0, 0);
    }
    private static void escortStep(GameTestHelper helper, Fixture fixture, HunterEntity hunter, int waypoint, int elapsed) {
        int[][] route = {{4, -6}, {-6, -6}, {-14, -14}, {-16, -16}};
        BlockPos center = center(fixture.state()); var goal = new Vec3(center.getX() + route[waypoint][0] + .5, 65, center.getZ() + route[waypoint][1] + .5);
        var lead = playerLead(helper, fixture, hunter, goal, center);
        helper.assertTrue(hunter.position().distanceToSqr(lead) < 8 * 8,
                "The controlled player stays near the actual early escort: " + navigationDetails(hunter));
        fixture.player().teleportTo(fixture.player().serverLevel(), lead.x, lead.y, lead.z, 0, 0);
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
            helper.assertTrue(elapsed < 500, "Native escort navigation must reach the actual extraction route without a teleport shortcut: at="
                    + hunter.position() + ",goal=" + goal + ",playerLead=" + lead + ",playerDistance=" + hunter.distanceTo(fixture.player())
                    + ",waypoint=" + waypoint + ",chapter=" + fixture.state().chapter() + "," + navigationDetails(hunter));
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

    // Both escort fixtures feed nearby, grounded player movement to the same
    // original actor. Native combat can change its position before following.
    private static Vec3 playerLead(GameTestHelper helper, Fixture fixture, Mob actor, Vec3 destination, BlockPos centre) {
        var player = fixture.player(); var level = player.serverLevel();
        var current = player.position();
        var currentCell = new BlockPos(player.getBlockX(), 65, player.getBlockZ());
        boolean retained = actor.position().distanceToSqr(current) < 8 * 8
                && Math.abs(currentCell.getX() - centre.getX()) <= 21
                && Math.abs(currentCell.getZ() - centre.getZ()) <= 21
                && safeLeadCell(fixture, actor, currentCell);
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
                        || previous.containsKey(next) || !safeLeadCell(fixture, actor, next)) continue;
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
            helper.assertTrue(safeLeadCell(fixture, actor, goal), "The final player lead must have real clear footing");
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
    private static boolean safeLeadCell(Fixture fixture, Mob actor, BlockPos at) {
        var player = fixture.player(); var level = player.serverLevel();
        if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null
                || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) return false;
        var position = Vec3.atBottomCenterOf(at);
        return !level.getBlockCollisions(actor, actor.getBoundingBox().move(position.subtract(actor.position()))).iterator().hasNext()
                && !level.getBlockCollisions(player, player.getBoundingBox().move(position.subtract(player.position()))).iterator().hasNext();
    }
    private static void approachCompanion(GameTestHelper helper, Fixture fixture, Mob actor) {
        var player = fixture.player(); var level = player.serverLevel(); var centre = center(fixture.state());
        var candidates = new java.util.ArrayList<Vec3>();
        // Native combat or civilian activity can leave an actor beside cover.
        // Choose only a real nearby place for the controlled player to stand;
        // a fixed offset from the moving body can put the player inside a wall.
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            var feet = new BlockPos(actor.getBlockX() + dx, 65, actor.getBlockZ() + dz);
            if (Math.abs(feet.getX() - centre.getX()) > 21 || Math.abs(feet.getZ() - centre.getZ()) > 21
                    || !safeLeadCell(fixture, actor, feet)) continue;
            var at = Vec3.atBottomCenterOf(feet); double distance = actor.position().distanceToSqr(at);
            if (distance < 1 || distance > 25) continue;
            var sight = level.clip(new ClipContext(actor.getEyePosition(), at.add(0, player.getEyeHeight(), 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, actor));
            if (sight.getType() == net.minecraft.world.phys.HitResult.Type.MISS) candidates.add(at);
        }
        candidates.sort(java.util.Comparator.comparingDouble(at -> actor.position().distanceToSqr(at)));
        helper.assertTrue(!candidates.isEmpty(), "No clear loaded player footing has native sight and interaction range to the original actor: "
                + actor.position() + ",chapter=" + fixture.state().chapter() + "," + navigationDetails(actor));
        var at = candidates.getFirst(); player.teleportTo(level, at.x, at.y, at.z, 0, 0);
        fixture.nativeFixture.acknowledgeNativeTeleports();
        helper.assertTrue(actor.distanceToSqr(player) <= 36 && actor.hasLineOfSight(player),
                "The actual companion interaction has native line of sight and range: player=" + player.position()
                        + ",actor=" + actor.position() + ",chapter=" + fixture.state().chapter() + "," + navigationDetails(actor));
    }
    private static String navigationDetails(Mob mob) {
        var path = mob.getNavigation().getPath(); var nodes = new java.util.ArrayList<String>();
        if (path != null) for (int i = Math.max(0, path.getNextNodeIndex()); i < Math.min(path.getNodeCount(), path.getNextNodeIndex() + 6); i++)
            nodes.add(path.getNodePos(i).toString());
        var target = mob.getTarget(); var feet = mob.blockPosition(); var level = mob.level();
        return "nativeTick=" + mob.tickCount + ", noAI=" + mob.isNoAi() + ", onGround=" + mob.onGround()
                + ", movement=" + mob.getDeltaMovement() + ", horizontalCollision=" + mob.horizontalCollision
                + ", clearBody=" + level.noCollision(mob, mob.getBoundingBox())
                + ", clearHorizontalMargin=" + level.noCollision(mob, mob.getBoundingBox().inflate(.05, 0, .05))
                + ", target=" + (target == null ? "none" : target.getUUID() + "/type=" + target.getType()
                + "/alive=" + target.isAlive() + "/removed=" + target.isRemoved() + "/at=" + target.position()
                + "/owner=" + target.getPersistentData().get("huntersgates_story_owner")
                + "/role=" + target.getPersistentData().getString("huntersgates_story_role"))
                + ", navigationDone=" + mob.getNavigation().isDone()
                + ", path=" + (path == null ? "none" : "reachable=" + path.canReach() + ", next=" + path.getNextNodeIndex()
                + "/" + path.getNodeCount() + ", nodes=" + nodes)
                + ", feet=" + level.getBlockState(feet) + ", below=" + level.getBlockState(feet.below())
                + ", north=" + level.getBlockState(feet.north()) + ", south=" + level.getBlockState(feet.south())
                + ", west=" + level.getBlockState(feet.west()) + ", east=" + level.getBlockState(feet.east());
    }

    /** Three equipped native journeys with finite supplies, not human balance or fresh-server reload evidence. */
    private static final class Journey implements net.minecraft.gametest.framework.GameTestListener {
        private static final int HEALING_SUPPLIES = 7;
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
        int healingSlot = -1, initialHealingStock, healingUsed;
        boolean resumedIvo;
        final java.util.Set<UUID> breachWaitingProof = new java.util.HashSet<>();

        Journey(GameTestHelper helper, QuestProgress.Route route, QuestProgress.Faction faction, QuestProgress.Ending ending) {
            this.helper = helper; this.fixture = new Fixture(helper);
            this.route = route; this.faction = faction; this.ending = ending;
            helper.testInfo.addListener(this);
        }
        void start() {
            // Explicit pre-existing family context, matching the separate native acquisition fixture.
            fixture.player().setData(com.huntersandgates.power.PowerProfiles.FAMILY, "1:sans");
            com.huntersandgates.power.PowerProfiles.ensureAwakening(fixture.player());
            // Finite preparation for seven controlled Survival encounters. The
            // service grants nothing; only actual native item use may restore HP.
            var inventory = fixture.player().getInventory();
            for (int i = 0; i < 9; i++) if (inventory.getItem(i).isEmpty()) { healingSlot = i; break; }
            helper.assertTrue(healingSlot >= 0, "The journey needs an empty hotbar slot for its finite supplied native consumables");
            // The lifecycle observer waits while real opposition can attack.
            // Supply a prepared Survival loadout through ordinary equipment use.
            // Native damage, death and armor durability remain active.
            equipSuppliedArmor(EquipmentSlot.HEAD, Items.IRON_HELMET);
            equipSuppliedArmor(EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
            equipSuppliedArmor(EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
            equipSuppliedArmor(EquipmentSlot.FEET, Items.IRON_BOOTS);
            inventory.setItem(healingSlot, new ItemStack(SololevelingModItems.MEDIUM_HEALTH_POTION.get(), HEALING_SUPPLIES));
            initialHealingStock = healingPotionCount();
            action("START"); fixture.after(5, () -> enterChapter(0));
        }
        void action(String id) { action(id, "journey_action"); }
        void action(String id, String caller) {
            var before = NativeCheckpoint.read(fixture);
            fixture.action(id, caller);
            helper.assertTrue(before.equals(NativeCheckpoint.read(fixture)),
                    "Campaign action " + id + " cannot grant native System, rank, class, level, gold, skills or family qualification");
        }
        void equipSuppliedArmor(EquipmentSlot slot, net.minecraft.world.item.Item item) {
            var player = fixture.player(); var inventory = player.getInventory();
            helper.assertTrue(player.getItemBySlot(slot).isEmpty() && inventory.getItem(healingSlot).isEmpty(),
                    "Each supplied armor piece enters empty real equipment and inventory slots exactly once");
            var nativeBefore = NativeCheckpoint.read(fixture); float health = player.getHealth(), maximum = player.getMaxHealth();
            inventory.setItem(healingSlot, new ItemStack(item)); int previousSlot = inventory.selected;
            try {
                inventory.selected = healingSlot;
                player.gameMode.useItem(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            } finally { inventory.selected = previousSlot; }
            var equipped = player.getItemBySlot(slot);
            helper.assertTrue(equipped.is(item) && equipped.getCount() == 1 && !equipped.isEnchanted()
                            && inventory.getItem(healingSlot).isEmpty(),
                    "Actual native armor use moves the single ordinary item into its equipment slot without duplication");
            helper.assertTrue(player.getHealth() == health && player.getMaxHealth() == maximum
                            && !player.getAbilities().invulnerable && nativeBefore.equals(NativeCheckpoint.read(fixture)),
                    "Native equipment preserves health capacity, vulnerability and existing power qualification");
            // These four items retain normal damage and durability afterward;
            // the fixture never repairs or replaces them during the journey.
        }
        void enterChapter(int chapter) {
            helper.assertTrue(fixture.state().chapter() == chapter && fixture.state().history().size() == chapter
                    && fixture.state().phase() == QuestProgress.Phase.READY,
                    "Every later chapter follows only the previously proved physical operations");
            if (chapter == 0) helper.assertTrue(fixture.player().getArmorValue() == 15,
                    "Real native equipment ticks apply the ordinary iron set's fifteen armor before the first expedition");
            recoverBetweenExpeditions();
            if (chapter == 1) {
                // Test-only existing-System context. This does NOT claim earned selection;
                // StoryNativeRouteGameTests independently proves the real acquisition chain.
                helper.assertTrue(!NativeHunterAccess.isSystemPlayer(fixture.player()), "The landing did not grant System access");
                fixture.nativeFixture.state().Player = true;
            }
            String choice = switch (chapter) { case 2 -> route.name(); case 5 -> faction.name(); case 6 -> ending.name(); default -> null; };
            if (choice != null) { action(choice); fixture.after(5, () -> enterChosen("chapter_entry_choice")); }
            else enterChosen("chapter_entry_no_choice");
        }
        int healingPotionCount() {
            int count = 0; var inventory = fixture.player().getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                var item = inventory.getItem(i);
                if (item.is(SololevelingModItems.MEDIUM_HEALTH_POTION.get())) count += item.getCount();
            }
            return count;
        }
        void recoverBetweenExpeditions() {
            var player = fixture.player();
            helper.assertTrue(player.isAlive() && !player.isCreative() && !player.isSpectator() && !player.getAbilities().invulnerable
                            && fixture.state().phase() == QuestProgress.Phase.READY,
                    "Native supplies prepare a living Survival player between expeditions; they cannot undo death or withdrawal");
            fixture.acknowledgeMovement(); fixture.assertSafeEntryFooting();
            int count = healingPotionCount();
            helper.assertTrue(count == initialHealingStock - healingUsed,
                    "The original finite potion inventory is never silently refilled");
            float health = player.getHealth(), maximum = player.getMaxHealth();
            if (health >= maximum) return;
            helper.assertTrue(healingUsed < HEALING_SUPPLIES && count > 0,
                    "The journey exhausted its finite native healing supplies");
            var nativeBefore = NativeCheckpoint.read(fixture); String questBefore = player.getData(CampaignQuestService.PROGRESS);
            var inventory = player.getInventory(); int previousSlot = inventory.selected;
            try {
                inventory.selected = healingSlot;
                helper.assertTrue(player.getMainHandItem().is(SololevelingModItems.MEDIUM_HEALTH_POTION.get()),
                        "The supplied native potion is in the actual selected slot");
                // Pinned SLR performs this restoration and inventory consumption
                // inside use immediately, even though its inherited result is PASS.
                player.gameMode.useItem(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            } finally { inventory.selected = previousSlot; }
            healingUsed++;
            helper.assertTrue(healingPotionCount() == count - 1 && player.getMaxHealth() == maximum
                            && Math.abs(player.getHealth() - Math.min(maximum, health + 20)) < .001,
                    "Normal native item use consumes one potion and restores only its existing twenty health, capped by unchanged capacity");
            helper.assertTrue(nativeBefore.equals(NativeCheckpoint.read(fixture))
                            && questBefore.equals(player.getData(CampaignQuestService.PROGRESS)),
                    "Native healing does not alter System, class, rank, power qualification or recorded campaign evidence");
        }
        void enterChosen(String caller) {
            action("ENTER", caller);
            if (fixture.state().chapter() == 4)
                fixture.afterEncounterReady(this::observeBreachProtection, this::entered);
            else fixture.afterEncounterReady(this::entered);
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
                observeBreachProtection();
                helper.assertTrue(breachWaitingProof.containsAll(state.run().enemies().subList(2, 6)),
                        "Each original future attacker must have been observed protected against actual attributed damage before activation");
                assertPartyTargetProtection();
                assertCompanionDamageBoundary();
                defeatRange(0, 2);
                awaitVulnerable(2, 4, 0, () -> {
                    observeBreachProtection(); defeatRange(2, 4);
                    awaitVulnerable(4, 6, 0, () -> {
                        defeatRange(4, 6); observeBreachProtection(); awaitCompanionCombatRecovery();
                    });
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
        /**
         * Observe the actual waiting bodies from entry onward, rather than
         * assuming the initial wave survives the 90-tick readiness window.
         * Only earlier-wave native death receipts permit a later wave to activate.
         * No world, AI, health, clock, or progress setters are used here.
         */
        void observeBreachProtection() {
            var state = fixture.state();
            helper.assertTrue(state.chapter() == 4 && state.phase() == QuestProgress.Phase.ACTIVE
                            && state.run().enemies().size() == 6,
                    "The original six-attacker breach remains active during its ordered wave observations");
            var enemies = state.run().enemies();
            var deaths = state.run().defeated();
            var prior = new java.util.HashSet<UUID>();
            for (UUID id : deaths) {
                int index = enemies.indexOf(id);
                helper.assertTrue(index >= 0, "Each death belongs to the original registered breach opposition");
                int waveStart = (index / 2) * 2;
                helper.assertTrue(prior.containsAll(enemies.subList(0, waveStart)),
                        "No later attacker can die before all preceding-wave native death receipts");
                helper.assertTrue(waveStart == 0 || breachWaitingProof.contains(id),
                        "A later-wave death must have its own earlier actual waiting-protection evidence");
                prior.add(id);
            }
            for (int i = 2; i < enemies.size(); i++) {
                UUID id = enemies.get(i);
                if (prior.contains(id)) continue;
                boolean waiting = !prior.containsAll(enemies.subList(0, (i / 2) * 2));
                if (!waiting) {
                    helper.assertTrue(breachWaitingProof.contains(id),
                            "The released attacker must have its own earlier actual waiting-protection evidence");
                    continue;
                }
                var entity = fixture.player().serverLevel().getEntity(id);
                if (!(entity instanceof Mob mob) || !mob.isAlive()) continue; // entry readiness still requires every unrecorded body
                helper.assertTrue(mob.isInvulnerable() && mob.isNoAi(),
                        "An actual future-wave attacker remains protected until all earlier-wave death receipts");
                if (!breachWaitingProof.contains(id)) {
                    assertWaiting(i, i + 1);
                    breachWaitingProof.add(id);
                }
            }
        }
        void assertPartyTargetProtection() {
            // The real native taunt uses Mob.setTarget, including on Villagers.
            // Exercise that boundary with surviving real opposition, without
            // changing a companion's rank, class, goals, Brain or cooldowns.
            // Prefer the original second-wave witness if it has not already
            // died; an earlier genuine kill cannot justify inventing a body.
            var run = fixture.state().run();
            int targetIndex = -1;
            if (!run.defeated().contains(run.enemies().get(2))) targetIndex = 2;
            else for (int i = 0; i < run.enemies().size(); i++) {
                if (!run.defeated().contains(run.enemies().get(i))) { targetIndex = i; break; }
            }
            helper.assertTrue(targetIndex >= 0, "The friendly-target boundary still requires a real living opponent");
            var enemy = hostile(targetIndex);
            var ivo = actualActor(actors.get(QuestProgress.Role.ARCHIVIST));
            for (UUID id : actors.values()) {
                var actor = actualActor(id);
                actor.setTarget(enemy);
                helper.assertTrue(actor.getTarget() == enemy,
                        "An actual companion can target living opposition even though it shares the expedition owner tag");
                actor.setTarget(fixture.player());
                helper.assertTrue(actor.getTarget() == enemy,
                        "Rejecting the owning player as a target preserves the actual living enemy");
                for (UUID other : actors.values()) {
                    actor.setTarget(actualActor(other));
                    helper.assertTrue(actor.getTarget() == enemy,
                            "A native taunt cannot replace a valid enemy with an original member of the same party");
                }
            }
            enemy.setTarget(ivo);
            helper.assertTrue(enemy.getTarget() == ivo,
                    "Real hostile opposition remains free to threaten Ivo; the shared owner tag grants no protection");
        }
        void assertCompanionDamageBoundary() {
            var player = fixture.player();
            var warden = actualActor(actors.get(QuestProgress.Role.WARDEN));
            var archivist = actualActor(actors.get(QuestProgress.Role.ARCHIVIST));
            var run = fixture.state().run();
            UUID enemyId = run.enemies().stream().filter(id -> !run.defeated().contains(id)).findFirst().orElseThrow();
            var enemy = hostile(run.enemies().indexOf(enemyId));
            var arrow = new Arrow(EntityType.ARROW, player.serverLevel());
            arrow.setOwner(warden);
            DamageSource ranged = player.damageSources().arrow(arrow, warden);
            DamageSource melee = player.damageSources().mobAttack(warden);
            helper.assertTrue(ranged.getEntity() == warden && ranged.getDirectEntity() == arrow,
                    "The actual native arrow damage source identifies both its projectile and original companion");
            // Observe the real incoming event and the native hurt pipeline; no
            // actor is moved, resurrected, healed or granted invulnerability.
            for (var victim : java.util.List.<net.minecraft.world.entity.LivingEntity>of(player, archivist)) {
                float health = victim.getHealth();
                float absorption = victim.getAbsorptionAmount();
                for (DamageSource source : java.util.List.of(ranged, melee)) {
                    var incoming = new LivingIncomingDamageEvent(victim, new DamageContainer(source, 100000));
                    CampaignQuestService.preventCompanionFriendlyFire(incoming);
                    helper.assertTrue(incoming.isCanceled(),
                            "Authenticated same-expedition companion damage is rejected at the native incoming boundary");
                    helper.assertTrue(!victim.hurt(source, 100000) && victim.isAlive()
                                    && victim.getHealth() == health && victim.getAbsorptionAmount() == absorption,
                            "Actual attributed allied arrow/melee damage cannot kill or consume the owner or original companion");
                }
            }
            // Negative controls call only this handler, so other native mods'
            // independent mitigation cannot falsely prove this authorization.
            var hostileToPlayer = new LivingIncomingDamageEvent(player, new DamageContainer(player.damageSources().mobAttack(enemy), 10));
            CampaignQuestService.preventCompanionFriendlyFire(hostileToPlayer);
            var companionToEnemy = new LivingIncomingDamageEvent(enemy, new DamageContainer(ranged, 10));
            CampaignQuestService.preventCompanionFriendlyFire(companionToEnemy);
            var environmental = new LivingIncomingDamageEvent(player, new DamageContainer(player.damageSources().fall(), 10));
            CampaignQuestService.preventCompanionFriendlyFire(environmental);
            helper.assertTrue(!hostileToPlayer.isCanceled() && !companionToEnemy.isCanceled() && !environmental.isCanceled(),
                    "Shared hostile ownership tags, friendly fire on opposition, and environmental damage do not confer immunity");
        }
        void awaitCompanionCombatRecovery() {
            int enteredTick = fixture.player().tickCount;
            fixture.after(20, () -> {
                helper.assertTrue(fixture.player().tickCount - enteredTick >= 20,
                        "Companion recovery is observed after actual production player ticks");
                for (UUID id : actors.values()) {
                    var actor = actualActor(id); var target = actor.getTarget();
                    helper.assertTrue(target == null || target.isAlive() && !target.isRemoved()
                                    && target != fixture.player() && !actors.containsValue(target.getUUID()),
                            "Native combat releases dead targets and never leaves a friendly party target before physical extraction: "
                                    + navigationDetails(actor));
                }
                // No fixture clears targets, changes AI or moves a companion to
                // make this pass. Every original actor must still walk out.
                inspectRelays();
            });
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
                if (fixture.state().chapter() == 4) for (UUID actor : actors.values()) {
                    var companion = actualActor(actor); companion.setTarget(mob);
                    helper.assertTrue(companion.getTarget() == mob,
                            "The original native companion holds the actual living combat target before its witnessed death");
                }
                mob.hurt(fixture.player().damageSources().playerAttack(fixture.player()), 100000);
                helper.assertTrue(fixture.state().run().defeated().contains(id), "The actual native death event supplies opposition evidence");
            }
        }
        void awaitVulnerable(int first, int last, int waited, Runnable ready) {
            fixture.after(1, () -> {
                helper.assertTrue(fixture.state().phase() == QuestProgress.Phase.ACTIVE,
                        "The physical attempt stays active between waves: phase=" + fixture.state().phase()
                                + ",chapter=" + fixture.state().chapter() + ",alive=" + fixture.player().isAlive()
                                + ",health=" + fixture.player().getHealth() + "/" + fixture.player().getMaxHealth()
                                + ",playerAt=" + fixture.player().position() + ",nativePotionsUsed=" + healingUsed);
                if (fixture.state().chapter() == 4) observeBreachProtection();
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
                    action("ENTER", "ivo_resume"); fixture.afterEncounterReady(() -> {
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
            var lead = playerLead(helper, fixture, actor, destination, centre);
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
        void talk(Mob mob) {
            approachCompanion(helper, fixture, mob);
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
                    action("ENTER", "ending_aftermath");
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
                    fixture.after(5, () -> {
                        action("LEAVE");
                        var protocol=fixture.nativeFixture.nativeProtocolObservation();
                        helper.assertTrue(player.isAlive()&&!player.isRemoved()&&protocol.connected()
                                        &&protocol.originalPlayerRegistered()&&protocol.originalListenerPlayer()
                                        &&protocol.nativePlayerTickDelta()>0,
                                "The original native journey player remains live and connected through completion: "+protocol);
                        // One bounded completion record; it cannot extend or
                        // satisfy the original aftermath or journey deadlines.
                        com.mojang.logging.LogUtils.getLogger().info("HG_CAMPAIGN_NATIVE_CONNECTION {}",
                                new com.google.gson.Gson().toJson(java.util.Map.of(
                                        "test",helper.testInfo.getTestName(),"ending",ending.name(),
                                        "player",player.getUUID().toString(),"protocol",protocol,
                                        "aftermath_observations",elapsed,
                                        "aftermath_native_player_ticks",player.tickCount-enteredPlayerTick)));
                        fixture.close(); helper.succeed();
                    });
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
        boolean entryFailureReported;
        String entryFailureJson = "";
        final java.util.Map<UUID, String> observedActorVoices = new java.util.HashMap<>();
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
        void action(String id) { action(id, "fixture_direct"); }
        void action(String id, String caller) {
            if (id.equals("ENTER")) { acknowledgeMovement(); assertSafeEntryFooting(); }
            var result = CampaignQuestService.act(player(), state().revision(), id);
            String failureDetails = id.equals("ENTER") && !result.ok() ? reportEntryFailure(caller, result.message()) : "";
            helper.assertTrue(result.ok(), "Campaign action " + id + " accepted: " + result.message()
                    + (failureDetails.isEmpty() ? "" : "; entry_observation=" + failureDetails));
            CampaignQuestService.progress(player()).ifPresent(state -> ownedSlot = state.slot());
        }
        /** One bounded failure-only observation. The original failed action and
         * assertion remain authoritative; this never revives or moves an actor. */
        String reportEntryFailure(String caller, String message) {
            if (entryFailureReported) return entryFailureJson;
            entryFailureReported = true;
            try {
                var player = player(); var progress = CampaignQuestService.progress(player).orElse(null);
                var row = new java.util.LinkedHashMap<String, Object>();
                row.put("scope", "FAILURE_ONLY_OBSERVATION_NO_ACCEPTANCE");
                row.put("test", bounded(helper.testInfo.getTestName()));
                row.put("action", "ENTER"); row.put("caller", bounded(caller)); row.put("message", bounded(message));
                row.put("chapter", progress == null ? null : progress.chapter());
                row.put("phase", progress == null ? null : progress.phase().name());
                row.put("history_chapters", progress == null ? null : progress.history().stream().map(QuestProgress.ChapterRecord::chapter).limit(8).toList());
                row.put("history_count", progress == null ? null : progress.history().size());
                row.put("ending", progress == null ? null : progress.ending().name());
                row.put("attempt", progress == null || progress.run() == null ? null : progress.run().id().toString());
                row.put("player", player.getUUID().toString());
                row.put("health", player.getHealth()); row.put("max_health", player.getMaxHealth());
                row.put("alive", player.isAlive()); row.put("dead_or_dying", player.isDeadOrDying());
                row.put("removed", player.isRemoved()); row.put("removal_reason", bounded(player.getRemovalReason()));
                row.put("game_mode", player.gameMode.getGameModeForPlayer().getName());
                row.put("spectator", player.isSpectator()); row.put("creative", player.isCreative());
                row.put("entity_invulnerable", player.isInvulnerable());
                row.put("ability_invulnerable", player.getAbilities().invulnerable);
                row.put("food", player.getFoodData().getFoodLevel()); row.put("fall_distance", player.fallDistance);
                row.put("remaining_fire_ticks", player.getRemainingFireTicks());
                row.put("native_player_tick", player.tickCount); row.put("game_test_tick", helper.getTick());
                row.put("world_tick", player.serverLevel().getGameTime());
                row.put("dimension", player.level().dimension().location().toString());
                row.put("position", List.of(player.getX(), player.getY(), player.getZ()));
                var damage = player.getLastDamageSource();
                if (damage == null) row.put("last_damage", null);
                else {
                    var detail = new java.util.LinkedHashMap<String, Object>();
                    detail.put("type", damage.typeHolder().unwrapKey().map(key -> key.location().toString()).orElse(damage.getMsgId()));
                    detail.put("message", bounded(damage.getLocalizedDeathMessage(player).getString()));
                    detail.put("direct", observedIdentity(damage.getDirectEntity()));
                    detail.put("owner", observedIdentity(damage.getEntity()));
                    row.put("last_damage", detail);
                }
                var harmful = player.getActiveEffects().stream().filter(effect -> effect.getEffect().value().getCategory()
                        == net.minecraft.world.effect.MobEffectCategory.HARMFUL).toList();
                row.put("harmful_effect_count", harmful.size());
                row.put("harmful_effects", harmful.stream().limit(16).map(effect -> java.util.Map.of(
                        "type", bounded(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value())),
                        "duration", effect.getDuration(), "amplifier", effect.getAmplifier())).toList());
                row.put("caller_stack", java.util.Arrays.stream(new Exception().getStackTrace())
                        .filter(frame -> frame.getClassName().startsWith(CampaignQuestGameTests.class.getName()))
                        .limit(8).map(frame -> bounded(frame.toString())).toList());
                String json = new com.google.gson.GsonBuilder().serializeNulls().create().toJson(row);
                int bytes = json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                if (bytes <= 8192) entryFailureJson = json;
                else entryFailureJson = new com.google.gson.GsonBuilder().create().toJson(java.util.Map.of(
                        "scope", "FAILURE_ONLY_OBSERVATION_NO_ACCEPTANCE", "unavailable", "byte_limit", "actual_bytes", bytes));
            } catch (RuntimeException failure) {
                entryFailureJson = new com.google.gson.GsonBuilder().create().toJson(java.util.Map.of(
                        "scope", "FAILURE_ONLY_OBSERVATION_NO_ACCEPTANCE", "unavailable", "reader",
                        "reader", bounded(failure.getClass().getName())));
            }
            com.mojang.logging.LogUtils.getLogger().info("HG_CAMPAIGN_ENTRY_FAILURE {}", entryFailureJson);
            return entryFailureJson;
        }
        static String bounded(Object value) {
            if (value == null) return null;
            String text = String.valueOf(value);
            return text.length() <= 256 ? text : text.substring(0, 256) + "[omitted]";
        }
        static Object observedIdentity(net.minecraft.world.entity.Entity entity) {
            return entity == null ? null : java.util.Map.of("uuid", entity.getUUID().toString(),
                    "type", bounded(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())),
                    "alive", entity.isAlive(), "removed", entity.isRemoved());
        }
        void afterEncounterReady(Runnable work) {
            afterEncounterReady(() -> {}, work);
        }
        void afterEncounterReady(Runnable observe, Runnable work) {
            var entered = state();
            var voices = new java.util.HashMap<UUID, String>();
            for (var actor : entered.actors()) {
                if (!actor.living()) continue;
                // A newly added native body may not yet be attached to entity
                // lookup. Its authored singleton profile is an expectation, not
                // an observed binding; cache it only after the actual body passes.
                String expected = observedActorVoices.getOrDefault(actor.id(), actor.role().profile());
                var entity = player().serverLevel().getEntity(actor.id());
                if (entity != null) {
                    String actual = NativeNpcVoices.profile(entity).orElse(null);
                    helper.assertTrue(expected.equals(actual),
                            "Entry retains the actual previously observed voice for " + actor.role() + ": " + actor.id());
                }
                voices.put(actor.id(), expected);
            }
            observe.run();
            awaitEncounter(entered, java.util.Map.copyOf(voices), player().tickCount, 0, observe, work);
        }
        void awaitEncounter(QuestProgress entered, java.util.Map<UUID, String> voices, int enteredPlayerTick, int waited, Runnable observe, Runnable work) {
            after(1, () -> {
                int elapsed = waited + 1;
                var observed = state();
                if (!player().level().dimension().equals(CampaignQuestService.DIMENSION)
                        || observed.chapter() != entered.chapter() || observed.slot() != entered.slot()
                        || !observed.owner().equals(entered.owner()) || observed.phase() != QuestProgress.Phase.ACTIVE
                        || observed.run() == null || !observed.run().id().equals(entered.run().id())
                        || !observed.run().enemies().equals(entered.run().enemies())
                        || !observed.run().participants().equals(entered.run().participants())
                        || !observed.history().equals(entered.history()) || !observed.actors().equals(entered.actors()))
                    helper.assertTrue(false, "The entered attempt and fixed actor ledger must survive loading without hiding a loss: "
                            + encounterDiagnostics(entered, observed, elapsed, enteredPlayerTick));
                observe.run();
                var missing = entered.run().enemies().stream().filter(id -> !observed.run().defeated().contains(id))
                        .filter(id -> !(player().serverLevel().getEntity(id) instanceof Mob mob) || !mob.isAlive()).toList();
                var missingActors = new java.util.ArrayList<UUID>();
                boolean deployed = true;
                // Keep the entry-time identities; filtering the current ledger's
                // living actors would incorrectly accept a new MISSING/LOST state.
                for (var actor : entered.actors()) {
                    if (!actor.living()) continue;
                    var entity = player().serverLevel().getEntity(actor.id());
                    if (entity == null) { missingActors.add(actor.id()); continue; }
                    var data = entity.getPersistentData();
                    boolean nativeRig = actor.role() == QuestProgress.Role.ARCHIVIST
                            ? entity instanceof net.minecraft.world.entity.npc.Villager : entity instanceof HunterEntity;
                    if (!(entity instanceof Mob) || !entity.isAlive() || entity.isRemoved() || !nativeRig
                            || !data.hasUUID("huntersgates_story_owner") || !data.getUUID("huntersgates_story_owner").equals(entered.owner())
                            || !data.getString("huntersgates_story_role").equals(actor.role().name())
                            || NativeNpcVoices.profile(entity).filter(voices.get(actor.id())::equals).isEmpty())
                        helper.assertTrue(false, "An actual loaded actor must retain its living identity, native rig and voice: "
                                + encounterDiagnostics(entered, observed, elapsed, enteredPlayerTick));
                    deployed &= data.hasUUID("huntersgates_story_deployed")
                            && data.getUUID("huntersgates_story_deployed").equals(entered.run().id());
                }
                // Actor-bearing encounters must observe the first production
                // settling pass after eight samples at ten native player ticks.
                // Actorless openings can proceed once their actual bodies exist.
                boolean settled = voices.isEmpty() || elapsed >= 90 && player().tickCount - enteredPlayerTick >= 90;
                if (missing.isEmpty() && missingActors.isEmpty() && deployed && settled) {
                    observedActorVoices.putAll(voices); work.run(); return;
                }
                if (elapsed >= 120) helper.assertTrue(false, "Actual encounter entities did not settle within 120 actual ticks: missing hostiles="
                        + missing + ", missing actors=" + missingActors + ", all deployed=" + deployed + "; "
                        + encounterDiagnostics(entered, observed, elapsed, enteredPlayerTick));
                awaitEncounter(entered, voices, enteredPlayerTick, elapsed, observe, work);
            });
        }
        String encounterDiagnostics(QuestProgress entered, QuestProgress observed, int elapsed, int enteredPlayerTick) {
            var player = player(); var level = player.serverLevel(); var centre = center(entered);
            var people = entered.actors().stream().map(person -> {
                var currentActor = observed.actors().stream().filter(actor -> actor.id().equals(person.id())).findFirst().orElse(null);
                var entity = level.getEntity(person.id());
                return person.role() + ":" + person.id() + ":expected=" + person.status() + ",observed=" + currentActor
                        + (entity == null ? ",body=not loaded" : ",body=" + entity.getType() + "[alive=" + entity.isAlive()
                        + ",removed=" + entity.getRemovalReason() + ",position=" + entity.position() + ",tick=" + entity.tickCount
                        + ",owner=" + entity.getPersistentData().get("huntersgates_story_owner")
                        + ",role=" + entity.getPersistentData().getString("huntersgates_story_role")
                        + ",deployed=" + entity.getPersistentData().get("huntersgates_story_deployed")
                        + ",voice=" + NativeNpcVoices.profile(entity).orElse("unavailable")
                        + ",entityTicking=" + level.isPositionEntityTicking(entity.blockPosition()) + "]");
            }).toList();
            var chunks = new java.util.ArrayList<String>();
            for (int x = (centre.getX() - 22) >> 4; x <= (centre.getX() + 22) >> 4; x++)
                for (int z = (centre.getZ() - 22) >> 4; z <= (centre.getZ() + 22) >> 4; z++) {
                    var at = new BlockPos(x * 16 + 8, 65, z * 16 + 8);
                    chunks.add(x + ":" + z + "[loaded=" + (level.getChunkSource().getChunkNow(x, z) != null)
                            + ",entityTicking=" + level.isPositionEntityTicking(at) + "]");
                }
            return "phase=" + observed.phase() + ",chapter=" + observed.chapter() + ",slot=" + observed.slot()
                    + ",expectedAttempt=" + entered.run().id() + ",actualAttempt=" + (observed.run() == null ? "none" : observed.run().id())
                    + ",dimension=" + level.dimension().location() + ",waited=" + elapsed
                    + ",nativePlayerTicks=" + (player.tickCount - enteredPlayerTick) + ",playerAt=" + player.position()
                    + ",actors=" + people + ",chunks=" + chunks;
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
