package com.huntersandgates.test;

import com.huntersandgates.evolution.time.StoryTimeProtection;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.MonsterChronicleSource;
import com.huntersandgates.history.NativeStoryRuntime;
import com.huntersandgates.history.StoryDefense;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.gate.GateBreakResponseManager;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.init.SololevelingModEntities;

/**
 * A real native expiry and unattributed deaths establish the retained decision.
 * The second episode is a disclosed component prerequisite: an actual native
 * factory mob passes the original escape-tag owner after native clearance.
 * No fixture creates a history event, contribution, withdrawal or campaign win.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRetainedDefenseGameTests {
    private static final String LIFECYCLE = "huntersgates_retained_defense_lifecycle";
    private static final String DENIALS = "huntersgates_retained_defense_denials";
    private static final String WITHDRAW = "story_journal_abandon";

    @BeforeBatch(batch = LIFECYCLE)
    public static void loadOriginalRegion(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch = LIFECYCLE)
    public static void releaseOriginalRegion(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }

    @BeforeBatch(batch = DENIALS)
    public static void loadDenialRegion(ServerLevel level) { loadOriginalRegion(level); }
    @AfterBatch(batch = DENIALS)
    public static void releaseDenialRegion(ServerLevel level) { releaseOriginalRegion(level); }

    @GameTest(template = "empty", batch = LIFECYCLE, timeoutTicks = 12_000)
    public static void retainedEpisodeWithdrawalUsesOriginalJournalAndNativeFile(GameTestHelper helper) {
        run(helper, false);
    }

    @GameTest(template = "empty", batch = DENIALS, timeoutTicks = 12_000)
    public static void retainedDefenseOwnerAndUnreadableHistoryStayFailClosed(GameTestHelper helper) {
        run(helper, true);
    }

    private static void run(GameTestHelper helper, boolean controls) {
        Fixture[] current = {null}; boolean[] closed = {false};
        Runnable close = () -> {
            if (closed[0]) return;
            closed[0] = true;
            if (current[0] != null) current[0].close();
        };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                LogUtils.getLogger().error("Retained defense native test failed: " + info.getTestName(), info.getError()); close.run();
            }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                if (current[0] == null) {
                    var server = helper.getLevel().getServer(); var data = HunterSocietySavedData.get(server.overworld());
                    if (!NpcGuildBootstrap.isComplete(server) || !data.isWorldAgeInitialized() || data.getInitialWorldDay() != -1
                            || !NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper); current[0].start(); return;
                }
                if (current[0].tick(controls)) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Retained defense fixture failed", failure);
            }
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        NativeSocietyGateLifecycleGameTests.Fixture nativeCase;
        final MinecraftServer server;
        final ServerLevel level;
        final HunterSocietySavedData original;
        final ChronicleStorage.Snapshot previousHistory;
        TestHunters owner, outsider;
        final long began;
        HunterSocietySavedData data;
        UUID root;
        int originalEpisode, phase;
        List<UUID> originalBodies;
        Mob successor;
        boolean closed;

        Fixture(GameTestHelper helper) {
            this.helper = helper; server = helper.getLevel().getServer(); level = server.overworld();
            original = HunterSocietySavedData.get(level); data = original;
            previousHistory = carrier().hg$getChronicleSnapshot(); began = level.getGameTime();
        }

        void start() throws Exception {
            nativeCase = new NativeSocietyGateLifecycleGameTests.Fixture(helper);
            helper.assertTrue(nativeCase.civic.data == original, "The registered cleanup retains the same original native owner");
            nativeCase.startDeadline(); owner = nativeCase.hunter;
            outsider = nativeCase.civic.player(true); nativeCase.civic.online(outsider.player);
            // Explicit existing-world history prerequisite at the unchanged
            // native cycle; all incident facts below must come from real ticks.
            var countries = nativeCase.civic.countries;
            carrier().hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(WorldChronicle.existingWorld(
                    countries.seed(), data.getSimulationCycle(), WorldChronicle.Era.ESTABLISHED,
                    List.of(CivicChronicleSource.countryRegion(countries.seed(), 0)), countries.revision())));
            data.setDirty();
        }

        ChronicleCarrier carrier() { return (ChronicleCarrier) (Object) data; }
        WorldChronicle history() { return carrier().hg$getChronicleSnapshot().chronicle(); }
        MonsterSocietySavedData monsters() { return MonsterSocietyServer.existingData(server); }
        MonsterDisasters.Incident incident() { return monsters().state().disasters().incident(nativeCase.gate.getUUID()).orElseThrow(); }

        boolean tick(boolean controls) throws Exception {
            helper.assertTrue(level.getGameTime() - began < 400,
                    "Original expiry, archive, native clearance and retained action stay bounded; phase=" + phase);
            if (phase == 0) {
                if (!nativeCase.tickDeadline()) return false;
                root = MonsterChronicleSource.rootId(incident()); originalEpisode = incident().civilEpisode();
                originalBodies = incident().members().stream().map(MonsterDisasters.Member::id).toList();
                helper.assertTrue(originalBodies.size() == 8, "The actual saved deadline produced eight original native identities");
                phase = 1; return false;
            }
            if (phase == 1) {
                if (history().archivedEvent(root).isEmpty() || history().pendingCount() != 0) return false;
                var accepted = action(owner.player, SocietyView.Page.NEWS, "story_accept",
                        nativeCase.gate.getUUID() + "/" + originalEpisode);
                helper.assertTrue(accepted.status().equals("applied")
                                && StoryDefense.status(history(), owner.player.getUUID(), root) == StoryDefense.Status.ACCEPTED
                                && !StoryTimeProtection.inspect(history()).safe(),
                        "The real public publisher and authenticated native portal accept this exact defense and protect it from skipped time: " + accepted.message());
                for (UUID id : originalBodies) {
                    var body = level.getEntity(id);
                    helper.assertTrue(body instanceof Mob, "Every tracked original escapee remains available for the disclosed terminal prerequisite");
                    var mob = (Mob) body;
                    // Weak health is disclosed fixture setup, not a combat-power
                    // qualification. Only actual unattributed native death counts.
                    if (mob.isAlive()) { mob.setHealth(1); mob.invulnerableTime = 0; mob.hurt(level.damageSources().generic(), 100_000); }
                    helper.assertTrue(mob.isDeadOrDying(), "The original body actually receives fatal native damage without player attribution");
                }
                phase = 2; return false;
            }
            if (phase == 2) {
                if (!incident().nativeResolved() || incident().tracked() != 0) return false;
                helper.assertTrue(incident().confirmedLosses() == 8
                                && StoryDefense.status(history(), owner.player.getUUID(), root) == StoryDefense.Status.ACCEPTED,
                        "The native owner confirms real losses and clearance while the uninvolved player's private defense remains uncompleted");
                successor = SololevelingModEntities.GOBLIN_CLUB.get().create(level);
                helper.assertTrue(successor != null, "The pinned original creature factory exists for the disclosed new-episode prerequisite");
                var anchor = nativeCase.gate.blockPosition(); successor.moveTo(anchor.getX() + 2.5, anchor.getY(), anchor.getZ() + 2.5, 0, 0);
                successor.setNoAi(true);
                helper.assertTrue(level.addFreshEntity(successor), "A distinct actual native body joins the current original level");
                var method = GateBreakResponseManager.class.getDeclaredMethod("tagEscapedMob", Mob.class, UUID.class, int.class, String.class, BlockPos.class);
                method.setAccessible(true); method.invoke(null, successor, incident().id(), incident().rank(), incident().name(), anchor);
                helper.assertTrue(incident().civilEpisode() == originalEpisode + 1 && incident().tracked() == 1
                                && !MonsterChronicleSource.rootId(incident()).equals(root)
                                && incident().members().stream().anyMatch(m -> m.id().equals(successor.getUUID()) && m.status() == MonsterDisasters.MemberStatus.TRACKED),
                        "Only the original escape observer advances the cleared incident to its distinct current episode");
                phase = 3; return false;
            }
            if (history().archivedEvent(MonsterChronicleSource.rootId(incident())).isEmpty() || history().pendingCount() != 0) return false;
            helper.assertTrue(!NativeStoryRuntime.abandon(owner.player, incident().id(), originalEpisode).ok(),
                    "The earlier episode is correctly no longer actionable through the current-incident endpoint");
            if (controls) negativeControls(); else retainedFileAndPortal();
            LogUtils.getLogger().info("HG_RETAINED_DEFENSE_NATIVE controls={} originalRoot={} oldEpisode={} currentEpisode={} nativeLosses={} successor={} withdrawal={} elapsedNativeTicks={}",
                    controls, root, originalEpisode, incident().civilEpisode(), incident().confirmedLosses(), successor.getUUID(),
                    StoryDefense.status(history(), owner.player.getUUID(), root), level.getGameTime() - began);
            return true;
        }

        SocietyView.Snapshot journal(ServerPlayer viewer) {
            return SocietyPortal.handle(viewer, new SocietyNetwork.Request(1, 0, SocietyView.Page.NEWS, 0,
                    "filter", "", "Your defense journal"));
        }
        SocietyView.Snapshot action(ServerPlayer viewer, SocietyView.Page page, String verb, String target) {
            var current = SocietyPortal.handle(viewer, new SocietyNetwork.Request(2, 0, page, 0, "read", "", ""));
            return SocietyPortal.handle(viewer, new SocietyNetwork.Request(3, current.revision(), page, 0, verb, target, ""));
        }
        CompoundTag resources() {
            var tag = new CompoundTag(); var state = owner.state();
            tag.putDouble("level", state.Level); tag.putDouble("xp", state.Xp); tag.putDouble("skill_points", state.SkillPoints);
            tag.putDouble("gold", state.golds); tag.put("inventory", owner.player.getInventory().save(new ListTag())); return tag;
        }
        CompoundTag otherNativeOwners() {
            var tag = data.save(new CompoundTag(), level.registryAccess()); tag.remove(ChronicleStorage.TAG_KEY); return tag;
        }

        void retainedFileAndPortal() throws Exception {
            reopen("accepted-old-episode");
            var view = journal(owner.player);
            var row = view.rows().stream().filter(item -> item.id().equals(root.toString())).findFirst().orElseThrow();
            helper.assertTrue(row.actions().stream().anyMatch(a -> a.verb().equals(WITHDRAW))
                            && row.lines().stream().anyMatch(text -> text.contains("No current eligible target"))
                            && row.lines().size() <= 5 && journal(outsider.player).rows().isEmpty(),
                    "The real private portal exposes an owner's retained-root action and truthful unavailable-target wording after native file reopen");
            var wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            try {
                var reply = new SocietyNetwork.Reply(4, view); SocietyNetwork.Reply.CODEC.encode(wire, reply);
                helper.assertTrue(reply.equals(SocietyNetwork.Reply.CODEC.decode(wire)) && wire.readableBytes() == 0,
                        "The ordinary bounded owner reply carries the actual journal root and action without a new payload type");
            } finally { wire.release(); }
            byte[] historyBefore = ChronicleCodec.encode(history());
            helper.assertTrue(!action(outsider.player, SocietyView.Page.NEWS, WITHDRAW, root.toString()).status().equals("applied")
                            && Arrays.equals(historyBefore, ChronicleCodec.encode(history())),
                    "Another authenticated player cannot withdraw this owner's retained decision");
            verifyWithdrawal();
            byte[] terminal = ChronicleCodec.encode(history()); reopen("withdrawn-old-episode");
            helper.assertTrue(Arrays.equals(terminal, ChronicleCodec.encode(history()))
                            && StoryDefense.status(history(), owner.player.getUUID(), root) == StoryDefense.Status.ABANDONED,
                    "The original native file/factory preserves exact acceptance and terminal withdrawal bytes");
            helper.assertTrue(!action(owner.player, SocietyView.Page.NEWS, WITHDRAW, root.toString()).status().equals("applied")
                            && !NativeStoryRuntime.accept(owner.player, incident().id(), originalEpisode).ok()
                            && Arrays.equals(terminal, ChronicleCodec.encode(history())),
                    "Neither repeated withdrawal nor accepting the stale incident episode can replay after file reopen");
        }

        void verifyWithdrawal() {
            journal(owner.player); // Establish all ordinary read projections before the mutation comparison.
            var originalOwners = otherNativeOwners(); var monsterBefore = monsters().save(new CompoundTag(), level.registryAccess());
            var rewards = resources(); int records = history().archivedCount(); UUID newRoot = MonsterChronicleSource.rootId(incident());
            var result = action(owner.player, SocietyView.Page.NEWS, WITHDRAW, root.toString());
            helper.assertTrue(result.status().equals("applied") && history().archivedCount() == records + 1
                            && StoryDefense.status(history(), owner.player.getUUID(), root) == StoryDefense.Status.ABANDONED
                            && StoryDefense.status(history(), owner.player.getUUID(), newRoot) == StoryDefense.Status.NOT_STARTED
                            && StoryTimeProtection.inspect(history()).safe(),
                    "Only the owner's explicit retained-root decision adds one terminal private event and releases that completed protection obligation: " + result.message());
            helper.assertTrue(originalOwners.equals(otherNativeOwners())
                            && monsterBefore.equals(monsters().save(new CompoundTag(), level.registryAccess()))
                            && rewards.equals(resources()) && successor.isAlive() && incident().tracked() == 1,
                    "Withdrawal changes no other native owner, newer live crisis, XP, level, money, skill points or item custody");
            helper.assertTrue(history().publicPage(0, WorldChronicle.PAGE_SIZE).stream()
                            .noneMatch(e -> e.kind().name().startsWith("STORY_DEFENSE_")),
                    "Private acceptance and withdrawal are never promoted into public history");
        }

        @SuppressWarnings("unchecked") void negativeControls() throws Exception {
            byte[] originalHistory = ChronicleCodec.encode(history());
            helper.assertTrue(!action(owner.player, SocietyView.Page.SETTINGS, WITHDRAW, root.toString()).status().equals("applied")
                            && Arrays.equals(originalHistory, ChronicleCodec.encode(history())), "A forged page cannot operate the private journal action");
            Field mapField = PlayerList.class.getDeclaredField("playersByUUID"); mapField.setAccessible(true);
            var online = (Map<UUID, ServerPlayer>) mapField.get(server.getPlayerList());
            var current = online.remove(owner.player.getUUID());
            try {
                helper.assertTrue(!NativeStoryRuntime.abandonJournal(owner.player, root).ok() && NativeStoryRuntime.journal(owner.player).isEmpty()
                                && Arrays.equals(originalHistory, ChronicleCodec.encode(history())),
                        "A stale player object without its current canonical connection registry entry cannot read or withdraw a retained decision");
            } finally { online.put(owner.player.getUUID(), current); }
            var configured = carrier().hg$getChronicleSnapshot();
            try {
                carrier().hg$setChronicleSnapshot(ChronicleStorage.Snapshot.absent());
                helper.assertTrue(!NativeStoryRuntime.abandonJournal(owner.player, root).ok()
                                && NativeStoryRuntime.journal(owner.player).isEmpty()
                                && carrier().hg$getChronicleSnapshot().status() == ChronicleStorage.Status.ABSENT,
                        "Reading and withdrawal never adopt absent history");
                var raw = StringTag.valueOf("future retained defense history");
                carrier().hg$setChronicleSnapshot(new ChronicleStorage.Snapshot(null, raw));
                helper.assertTrue(!action(owner.player, SocietyView.Page.NEWS, WITHDRAW, root.toString()).status().equals("applied")
                                && NativeStoryRuntime.journal(owner.player).isEmpty()
                                && raw.equals(data.save(new CompoundTag(), level.registryAccess()).get(ChronicleStorage.TAG_KEY)),
                        "Unreadable original history remains byte-exact and cannot be replaced by a synthesized abandonment");
            } finally { carrier().hg$setChronicleSnapshot(configured); }
            var services = (SocietyServicesCarrier) (Object) data; var prior = services.hg$getQuarantinedServices();
            try {
                var raw = StringTag.valueOf("future native service owner"); services.hg$setQuarantinedServices(raw);
                helper.assertTrue(!NativeStoryRuntime.abandonJournal(owner.player, root).ok() && NativeStoryRuntime.journal(owner.player).isEmpty()
                                && raw.equals(services.hg$getQuarantinedServices()) && Arrays.equals(originalHistory, ChronicleCodec.encode(history())),
                        "A quarantined current Society owner cannot use a healthy archive to authorize a mutation");
            } finally { services.hg$setQuarantinedServices(prior); }
            helper.assertTrue(!StoryTimeProtection.inspect(history()).safe(), "Denied actions leave the original accepted objective protected");
            verifyWithdrawal();
        }

        @SuppressWarnings("unchecked") void reopen(String phase) throws Exception {
            byte[] before = ChronicleCodec.encode(history());
            Path directory = Path.of("retained-defense-evidence", phase + "-" + UUID.randomUUID()).toAbsolutePath();
            Files.createDirectories(directory); var registries = level.registryAccess();
            var writer = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            data.setDirty(); writer.set("hunter_society", data); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            var member = HunterSocietySavedData.class.getDeclaredField("FACTORY"); member.setAccessible(true);
            var factory = (SavedData.Factory<HunterSocietySavedData>) member.get(null);
            var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            var reopened = reader.get(factory, "hunter_society");
            helper.assertTrue(reopened != null && reopened.getSimulationCycle() == data.getSimulationCycle()
                            && ((SocietyServicesCarrier) (Object) reopened).hg$getQuarantinedServices() == null
                            && Arrays.equals(before, ChronicleCodec.encode(((ChronicleCarrier) (Object) reopened).hg$getChronicleSnapshot().chronicle())),
                    "The actual original native file/factory reopens the same cycle and retained private event chain without a reset");
            data = reopened; level.getDataStorage().set("hunter_society", data);
            LogUtils.getLogger().info("HG_RETAINED_DEFENSE_FILE phase={} path={} sha256={}", phase, directory,
                    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(directory.resolve("hunter_society.dat")))));
        }

        @Override public void close() {
            if (closed) return; closed = true;
            var failures = new ArrayList<Throwable>();
            clean(failures, () -> { if (successor != null) successor.discard(); });
            clean(failures, () -> level.getDataStorage().set("hunter_society", original));
            clean(failures, () -> ((ChronicleCarrier) (Object) original).hg$setChronicleSnapshot(previousHistory));
            clean(failures, () -> { if (nativeCase != null) nativeCase.close(); });
            if (!failures.isEmpty()) {
                var failure = new IllegalStateException("Retained defense fixture cleanup failed", failures.getFirst());
                failures.stream().skip(1).forEach(failure::addSuppressed); throw failure;
            }
        }
    }
    private static void clean(List<Throwable> failures, Runnable work) {
        try { work.run(); } catch (Throwable failure) { failures.add(failure); }
    }
    private NativeSocietyRetainedDefenseGameTests() {}
}
