package com.huntersandgates.test;

import com.huntersandgates.progression.NativePlayerLevelRuntime;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.init.SololevelingModGameRules;

/** Controlled existing balances, actual canonical player ticks, and the unchanged native admin grammar. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativePlayerLevelArithmeticGameTests {
    private enum Kind { FRONTIER, LIMITS, LARGE, CAP, ADMIN }

    @GameTest(template = "empty", batch = "huntersgates_native_player_level_frontier", timeoutTicks = 1_000)
    public static void nativeEarnedXpCrossesTheOverflowFrontierOnce(GameTestHelper helper) { run(helper, Kind.FRONTIER); }

    @GameTest(template = "empty", batch = "huntersgates_native_player_level_limits", timeoutTicks = 1_000)
    public static void nativeUnsupportedBalancesPreserveXpAndReportOnce(GameTestHelper helper) { run(helper, Kind.LIMITS); }

    @GameTest(template = "empty", batch = "huntersgates_native_player_level_large", timeoutTicks = 1_000)
    public static void nativeLargeEarnedDeltaKeepsWideRewardsAndFiniteCeiling(GameTestHelper helper) { run(helper, Kind.LARGE); }

    @GameTest(template = "empty", batch = "huntersgates_native_player_level_cap", timeoutTicks = 1_000)
    public static void nativeWorldCapKeepsExcessXpAndExistingHigherLevels(GameTestHelper helper) { run(helper, Kind.CAP); }

    @GameTest(template = "empty", batch = "huntersgates_native_player_level_admin", timeoutTicks = 1_000)
    public static void nativeAdminGrammarPermissionsAndDecreaseRemainOriginal(GameTestHelper helper) { run(helper, Kind.ADMIN); }

    private static void run(GameTestHelper helper, Kind kind) {
        var fixture = new Fixture(helper, kind);
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.close(); }
        });
        try { fixture.open(); }
        catch (Throwable failure) {
            try { fixture.close(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
            throw new IllegalStateException("Native level arithmetic setup failed", failure);
        }
        helper.onEachTick(() -> {
            if (fixture.closed) return;
            try {
                helper.assertTrue(System.nanoTime() - fixture.wallStart < TimeUnit.SECONDS.toNanos(90),
                        "Bounded real native player arithmetic: " + kind);
                fixture.receivePackets();
                if (kind != Kind.ADMIN && fixture.actors.stream().anyMatch(actor -> actor.posts.size() < 3)) return;
                fixture.saveProof();
                fixture.verify();
                fixture.saveProof();
                fixture.close(); helper.succeed();
            } catch (Throwable failure) {
                try { fixture.close(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native level arithmetic verification failed: " + kind, failure);
            }
        });
    }

    private static final class Actor {
        final TestHunters hunter;
        final CompoundTag before;
        final List<CompoundTag> posts = new ArrayList<>();
        final List<String> notices = new ArrayList<>();
        Actor(TestHunters hunter) { this.hunter = hunter; before = balances(hunter); }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final Kind kind;
        final ServerLevel level;
        final List<Actor> actors = new ArrayList<>();
        final Map<ServerPlayer, Actor> sessions = new IdentityHashMap<>();
        final Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        final List<Runnable> restore = new ArrayList<>();
        final Observation observation;
        final long wallStart = System.nanoTime();
        final CompoundTag commandEvidence = new CompoundTag();
        Path proof;
        boolean registered, closed;

        Fixture(GameTestHelper helper, Kind kind) {
            this.helper = helper; this.kind = kind; level = helper.getLevel(); observation = new Observation(this);
        }
        void open() throws Exception {
            var cap = level.getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP);
            int previousCap = cap.get(); restore.add(() -> cap.set(previousCap, level.getServer()));
            cap.set(kind == Kind.CAP ? 300 : 0, level.getServer());
            booleanRule(SololevelingModGameRules.SOLO_LEVELING_STORY_MODE, false);
            booleanRule(GameRules.RULE_DOMOBSPAWNING, false);
            NeoForge.EVENT_BUS.register(observation); registered = true;
            switch (kind) {
                case FRONTIER -> {
                    add(134_217_727, 2_147_483_640.0, 12.5, 7, true);
                    add(134_217_728, 0, 12.5, 0, true);
                    add(6, 367.25, 12.5, 7, true);
                }
                case LIMITS -> {
                    add(1, Double.MAX_VALUE, 12.5, 0, true);
                    add(6, 104, Double.POSITIVE_INFINITY, 0, true);
                }
                case LARGE -> {
                    // These are disclosed already-earned balance prerequisites,
                    // not a fabricated quest, kill, award callback, or new XP claim.
                    add(1, Double.valueOf("0x1.c71c71e38e38fp+61"), 12.5, 7, true);
                    add(2_147_483_645, 34_359_738_328.0, 12.5, 7, true);
                }
                case CAP -> {
                    add(299, 4_809.25, 12.5, 7, true);
                    add(500, 123_456.75, 12.5, 0, true);
                }
                case ADMIN -> add(10.25, 37.25, 12.5, 0, false);
            }
            proof = Path.of("native-player-level-proof", kind.name().toLowerCase(java.util.Locale.ROOT)
                    + "-" + actors.getFirst().hunter.player.getUUID() + ".nbt");
            Files.createDirectories(proof.getParent());
        }
        void add(double existingLevel, double existingXp, double existingSkillPoints, double fatigue, boolean actualTicks) {
            var hunter = TestHunters.opposing(helper);
            try {
                hunter.observeNativePresences(); hunter.player.setGameMode(GameType.SURVIVAL);
                hunter.player.getAbilities().invulnerable = true;
                hunter.player.connection.getConnection().setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                        RegistryFriendlyByteBuf.decorator(level.registryAccess(), hunter.player.connection.getConnectionType())), hunter.player.connection);
                var point = helper.absolutePos(new BlockPos(2 + actors.size() * 4, 2, 2));
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 2; y++) {
                    var pos = point.offset(x, y, z); floor.putIfAbsent(pos, level.getBlockState(pos));
                    level.setBlock(pos, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
                }
                hunter.player.connection.teleport(point.getX() + .5, point.getY(), point.getZ() + .5, 0, 0);
                var state = hunter.state(); state.Player = true; state.systemReleased = false;
                state.Level = existingLevel; state.prevLevel = existingLevel; state.Xp = existingXp;
                state.SkillPoints = existingSkillPoints; state.HunterRank = 6; state.ranking = "S";
                state.Vitality = 20; state.Strength = 30; state.Intelligence = 40;
                state.Speed = 50; state.perception = 60; state.Durability = 70; state.Fatigue = fatigue;
                var actor = new Actor(hunter); actors.add(actor); sessions.put(hunter.player, actor);
                receive(actor);
                if (actualTicks) hunter.observeNativePlayerTicks();
            } catch (Throwable failure) {
                if (actors.stream().noneMatch(actor -> actor.hunter == hunter))
                    try { hunter.close(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                if (failure instanceof Error error) throw error;
                throw new IllegalStateException("Native player arithmetic actor setup failed", failure);
            }
        }
        void receivePackets() { for (var actor : actors) receive(actor); }
        void receive(Actor actor) {
            for (var packet : actor.hunter.drainOutboundPackets()) {
                if (packet instanceof ClientboundPlayerPositionPacket move)
                    actor.hunter.player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(move.getId()));
                if (packet instanceof ClientboundSystemChatPacket chat) {
                    String text = chat.content().getString();
                    if (text.startsWith("Level progression ") || text.startsWith("The requested level increase ")) {
                        helper.assertTrue(actor.notices.size() < 8, "Unsupported numeric feedback must stay bounded");
                        actor.notices.add(text);
                    }
                }
            }
        }
        void verify() throws Exception {
            switch (kind) {
                case FRONTIER -> {
                    advanced(actors.get(0), 134_217_728, 0, 1);
                    unchanged(actors.get(1));
                    advanced(actors.get(2), 9, 7.25, 3);
                    helper.assertTrue(actors.get(0).hunter.state().MaxXP == 2_147_483_656.0,
                            "The unchanged original MaxXP producer already calculates the wide next threshold");
                }
                case LIMITS -> {
                    for (var actor : actors) {
                        unchanged(actor);
                        helper.assertTrue(actor.notices.size() == 1 && !NativePlayerLevelRuntime.status(actor.hunter.player).isEmpty(),
                                "Actual original player ticks report the real unsupported owner once without spending its balance: " + actor.notices);
                    }
                    helper.assertTrue(actors.getFirst().notices.getFirst().contains("cannot be debited exactly"),
                            "The actual maximum-balance status names the exact residual limit");
                }
                case LARGE -> {
                    advanced(actors.get(0), 715_827_884, 392, 715_827_883);
                    helper.assertTrue(actors.get(0).hunter.state().SkillPoints == 2_147_483_661.5,
                            "The real native settlement retains the positive wide reward and existing fractional skill balance");
                    advanced(actors.get(1), 2_147_483_646, 0, 1);
                    helper.assertTrue(NativePlayerLevelRuntime.status(actors.get(1).hunter.player).contains("supported level limit"),
                            "The unchanged native finite envelope is observable after the exact final affordable level");
                }
                case CAP -> {
                    advanced(actors.get(0), 300, 17.25, 1); unchanged(actors.get(1));
                    helper.assertTrue(actors.get(0).hunter.player.getPersistentData().getBoolean("slr_level_peak_announced"),
                            "The original later real-cap check and peak producer still run after a legitimate advance");
                }
                case ADMIN -> verifyAdmin();
            }
        }
        void advanced(Actor actor, int expectedLevel, double expectedXp, int gained) {
            var after = balances(actor.hunter); var state = actor.hunter.state();
            helper.assertTrue(state.Level == expectedLevel && state.Xp == expectedXp,
                    "Original owner consumes exactly its affordable native costs: before=" + actor.before + "; after=" + after);
            for (String key : List.of("vitality", "strength", "intelligence", "speed", "perception", "durability"))
                helper.assertTrue(after.getDouble(key) == actor.before.getDouble(key) + gained,
                        "Original aggregate stat reward is exact for " + key + ": " + after);
            helper.assertTrue(state.SkillPoints == actor.before.getDouble("skill_points") + 3.0 * gained && state.Fatigue == 0,
                    "Original SkillPoints and Fatigue settlement remains owned by the original native procedure");
            helper.assertTrue(actor.posts.get(0).equals(actor.posts.get(1)) && actor.posts.get(1).equals(actor.posts.get(2)),
                    "Later actual native player ticks cannot pay the same consumed level delta again");
            helper.assertTrue(actor.hunter.player.getEffect(MobEffects.REGENERATION) != null
                            && actor.hunter.player.getEffect(MobEffects.REGENERATION).getAmplifier() == 255
                            && actor.hunter.player.getEffect(MobEffects.SATURATION) != null
                            && actor.hunter.player.getEffect(MobEffects.ABSORPTION) != null,
                    "Original level-up effect producers still execute after the arithmetic seam");
        }
        void unchanged(Actor actor) {
            helper.assertTrue(actor.before.equals(balances(actor.hunter))
                            && actor.posts.stream().allMatch(actor.before::equals),
                    "Unsupported or capped native progression preserves the complete measured original balances: before="
                            + actor.before + "; after=" + balances(actor.hunter));
        }
        void verifyAdmin() throws Exception {
            var actor = actors.getFirst(); var player = actor.hunter.player;
            var commands = level.getServer().getCommands();
            String prefix = "slr " + player.getGameProfile().getName() + " level ";
            var rootNode = commands.getDispatcher().getRoot().getChild("slr");
            var originalNode = rootNode == null ? null : rootNode.getChild("name");
            var levelNode = originalNode == null ? null : originalNode.getChild("level");
            var amountNode = levelNode == null ? null : levelNode.getChild("amount");
            helper.assertTrue(amountNode != null, "The real registered native level command path must exist");
            var unprivileged = player.createCommandSourceStack().withPermission(0);
            var console = level.getServer().createCommandSourceStack();
            var permissionPath = List.of(rootNode, originalNode, levelNode, amountNode);
            var permissions = new CompoundTag();
            for (var node : permissionPath) {
                var observation = new CompoundTag();
                observation.putBoolean("permits_unprivileged", node.canUse(unprivileged));
                observation.putBoolean("permits_native_console", node.canUse(console));
                permissions.put(node.getName(), observation);
            }
            commandEvidence.put("original_permission_path", permissions);
            // Original SLR builders share this path: SlrCommand requires level3
            // on name, while SlrProceduralDungeonCommand requires it on slr. The
            // original Brigadier merge retains whichever node was registered
            // first, so admission belongs to the complete actual command path.
            helper.assertTrue(permissionPath.stream().anyMatch(node -> !node.canUse(unprivileged))
                            && permissionPath.stream().allMatch(node -> node.canUse(console)),
                    "The original registered administrative path must deny permission 0 and admit its native console: " + permissions);
            commands.performPrefixedCommand(player.createCommandSourceStack().withPermission(0), prefix + "500");
            helper.assertTrue(actor.before.equals(balances(actor.hunter)), "An unprivileged original command cannot alter native balances");
            commands.performPrefixedCommand(level.getServer().createCommandSourceStack(), prefix + "501");
            helper.assertTrue(actor.before.equals(balances(actor.hunter)), "The original parser still refuses level 501 beyond its 0..500 grammar");
            commands.performPrefixedCommand(level.getServer().createCommandSourceStack(), prefix + "500");
            var raised = balances(actor.hunter); commandEvidence.put("original_authorized_increase", raised.copy());
            helper.assertTrue(raised.getDouble("level") == 500 && raised.getDouble("xp") == 37.25
                            && raised.getDouble("skill_points") == 1_482.5 && raised.getDouble("durability") == 70,
                    "The genuine original permitted command retains its native integer-floor skill reward and unrelated XP/durability");
            for (String key : List.of("vitality", "strength", "intelligence", "speed", "perception"))
                helper.assertTrue(raised.getDouble(key) == actor.before.getDouble(key) + 489.75,
                        "The original administrative fractional stat delta stays unchanged: " + key);
            commands.performPrefixedCommand(level.getServer().createCommandSourceStack(), prefix + "5");
            var lowered = balances(actor.hunter); commandEvidence.put("original_authorized_decrease", lowered.copy());
            helper.assertTrue(lowered.getDouble("level") == 5 && lowered.getDouble("xp") == 37.25
                            && lowered.getDouble("skill_points") == raised.getDouble("skill_points") && lowered.getDouble("durability") == 70,
                    "The original explicit decrease keeps native XP, SkillPoints and unrelated durability");
            for (String key : List.of("vitality", "strength", "intelligence", "speed", "perception"))
                helper.assertTrue(lowered.getDouble(key) == 5, "Original administrative decrease owns its existing stat replacement: " + key);

            // Separate malformed existing balance control, before its own measured
            // original command. No player ticks or private command bypass is used.
            var state = actor.hunter.state(); state.Level = -Double.MAX_VALUE; state.prevLevel = state.Level;
            state.Vitality = Double.MAX_VALUE;
            var invalid = balances(actor.hunter); commandEvidence.put("nonfinite_sum_precondition", invalid.copy());
            commands.performPrefixedCommand(level.getServer().createCommandSourceStack(), prefix + "10");
            helper.assertTrue(invalid.equals(balances(actor.hunter)),
                    "A native increasing command that would create nonfinite stats is rejected before any original field write");
            receivePackets();
            helper.assertTrue(actor.notices.stream().anyMatch(value -> value.startsWith("The requested level increase ")),
                    "The real affected player receives the bounded native-balance refusal");
            helper.assertTrue(actor.posts.isEmpty(), "The command component case does not claim elapsed native player-tick evidence");
        }
        void saveProof() throws Exception {
            if (proof == null) return;
            var root = new CompoundTag(); root.putString("kind", kind.name());
            root.putString("starting_balances", "Controlled existing native state; no new XP award is claimed");
            root.putInt("actual_world_cap", level.getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP));
            var rows = new ListTag();
            for (var actor : actors) {
                var row = new CompoundTag(); row.putUUID("player", actor.hunter.player.getUUID()); row.put("before", actor.before.copy());
                row.put("observed", balances(actor.hunter)); var posts = new ListTag(); actor.posts.forEach(value -> posts.add(value.copy()));
                row.put("actual_native_player_posts", posts); var notices = new ListTag(); actor.notices.forEach(value -> notices.add(StringTag.valueOf(value)));
                row.put("actual_private_notices", notices); rows.add(row);
            }
            root.put("players", rows); root.put("native_command_evidence", commandEvidence.copy()); NbtIo.writeCompressed(root, proof);
        }
        void booleanRule(GameRules.Key<GameRules.BooleanValue> key, boolean value) {
            var rule = level.getGameRules().getRule(key); boolean old = rule.get();
            restore.add(() -> rule.set(old, level.getServer())); rule.set(value, level.getServer());
        }
        @Override public void close() {
            if (closed) return; closed = true; var failures = new ArrayList<Throwable>();
            try { saveProof(); } catch (Throwable failure) { failures.add(failure); }
            if (registered) {
                try { NeoForge.EVENT_BUS.unregister(observation); } catch (Throwable failure) { failures.add(failure); }
                registered = false;
            }
            for (var actor : actors) try { actor.hunter.close(); } catch (Throwable failure) { failures.add(failure); }
            floor.forEach((pos, state) -> {
                try { level.setBlock(pos, state, 3); } catch (Throwable failure) { failures.add(failure); }
            });
            for (int i = restore.size() - 1; i >= 0; i--) try { restore.get(i).run(); } catch (Throwable failure) { failures.add(failure); }
            if (!failures.isEmpty()) {
                var failure = new IllegalStateException("Native player arithmetic cleanup failed", failures.getFirst());
                failures.stream().skip(1).forEach(failure::addSuppressed); throw failure;
            }
        }
    }

    public static final class Observation {
        final Fixture fixture;
        Observation(Fixture fixture) { this.fixture = fixture; }
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void actualNativePost(PlayerTickEvent.Post event) {
            if (!(event.getEntity() instanceof ServerPlayer player)) return;
            var actor = fixture.sessions.get(player); if (actor == null || fixture.closed) return;
            fixture.helper.assertTrue(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames -> frames.limit(40)
                            .anyMatch(frame -> frame.getDeclaringClass() == ServerPlayer.class && frame.getMethodName().equals("doTick"))),
                    "Only the original server-owned player tick may provide native elapsed observations");
            fixture.helper.assertTrue(actor.posts.size() < 8, "Bounded original player-tick observations");
            actor.posts.add(balances(actor.hunter));
        }
    }

    private static CompoundTag balances(TestHunters hunter) {
        var state = hunter.state(); var tag = new CompoundTag();
        tag.putDouble("level", state.Level); tag.putDouble("xp", state.Xp); tag.putDouble("skill_points", state.SkillPoints);
        tag.putDouble("vitality", state.Vitality); tag.putDouble("strength", state.Strength); tag.putDouble("intelligence", state.Intelligence);
        tag.putDouble("speed", state.Speed); tag.putDouble("perception", state.perception); tag.putDouble("durability", state.Durability);
        tag.putDouble("fatigue", state.Fatigue); tag.putDouble("rank", state.HunterRank); return tag;
    }
    private NativePlayerLevelArithmeticGameTests() {}
}
