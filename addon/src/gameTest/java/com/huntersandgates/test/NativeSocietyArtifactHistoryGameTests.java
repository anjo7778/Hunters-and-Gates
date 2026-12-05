package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.equipment.ArtifactActivation;
import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.NativeAegisHistory;
import com.huntersandgates.equipment.UniqueAegisHistory;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.equipment.UniqueAegisService;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.huntersandgates.history.ArtifactChronicleSource;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.test.equipment.AegisGameTestDiscoveryFixture;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.HunterStateManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.huntersandgates.equipment.UniqueAegisHistory.*;
import static com.huntersandgates.society.commerce.CommerceState.LotStatus;
import static com.huntersandgates.society.commerce.CommerceState.Owner;

/** Component custody proof with disclosed core/adoption/household prerequisites; never earned discovery evidence. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyArtifactHistoryGameTests {
    private static final String BATCH = "huntersgates_artifact_history_components";

    @GameTest(template="empty", batch=BATCH, timeoutTicks=200)
    public static void originalPaidCustodyAndNativeFileReopenRetainOnlyPrivateHistory(GameTestHelper helper) throws Exception {
        try (var f = new Fixture(helper, "paid-custody")) {
            var a = f.player(false); var b = f.player(true);
            f.adopt(); f.snapshot("adopted"); f.restore(a); f.snapshot("restored");
            var restored = f.ledger.current().orElseThrow(); var oldItem = a.player.getMainHandItem().copy();
            f.handoff(a, b); f.snapshot("handed-over");
            helper.assertTrue(!UniqueAegisService.authorized(f.ledger.current().orElseThrow(), a.player.getUUID(), oldItem)
                            && f.ledger.current().orElseThrow().identity().equals(restored.identity()),
                    "Actual mutual handoff revokes the former physical token without another lineage");
            var opened = CommerceService.openAegisAuction(b.player, f.data, f.commerce(), 20, 1);
            helper.assertTrue(opened.ok() && b.player.getMainHandItem().isEmpty(), "Actual unique auction removes the original from its holder");
            var lot = f.commerce().lot(opened.id()); f.snapshot("escrow");
            long beforeBuyer = PlayerGuildFunds.balance(a.player), beforeSeller = PlayerGuildFunds.balance(b.player);
            helper.assertTrue(CommerceService.bid(a.player, f.data, f.commerce(), lot.id, 20).ok()
                            && PlayerGuildFunds.balance(a.player) == beforeBuyer - 20,
                    "The actual original bid prepays exactly twenty native gold");
            f.snapshot("funded"); f.nextCycle(); f.settle(lot);
            helper.assertTrue(lot.owner.equals(Owner.player(a.player.getUUID())) && lot.uniqueLastPaid == 20
                            && f.commerce().payments().stream().anyMatch(p -> p.owner.equals(Owner.player(b.player.getUUID())) && p.amount == 20)
                            && PlayerGuildFunds.balance(b.player) == beforeSeller,
                    "Ownership settlement creates the original seller payable before any wallet claim");
            f.snapshot("settled");
            helper.assertTrue(CommerceService.claimLot(a.player, f.data, f.commerce(), lot.id).ok()
                            && lot.stack.isEmpty() && lot.status == LotStatus.CLAIMED,
                    "The original player inventory write and emptied terminal lot complete withdrawal");
            helper.assertTrue(CommerceService.claimProceeds(b.player, f.data, f.commerce()).ok()
                            && PlayerGuildFunds.balance(a.player) + PlayerGuildFunds.balance(b.player) == beforeBuyer + beforeSeller,
                    "Native seller collection conserves the two original wallets");
            f.importOriginals(); f.snapshot("claimed");
            f.expect(Kind.RESTORED, Kind.PLAYER_HANDOFF, Kind.ESCROW_DEPOSITED, Kind.AUCTION_SETTLED, Kind.ESCROW_WITHDRAWN);
            f.reopen("claimed"); f.importOriginals(); f.snapshot("reopened");
            f.expect(Kind.RESTORED, Kind.PLAYER_HANDOFF, Kind.ESCROW_DEPOSITED, Kind.AUCTION_SETTLED, Kind.ESCROW_WITHDRAWN);
            helper.assertTrue(!CommerceService.claimLot(a.player, f.data, f.commerce(), lot.id).ok()
                            && !CommerceService.claimProceeds(b.player, f.data, f.commerce()).ok()
                            && a.player.getInventory().countItem(ArtifactContent.ETERNAL_AEGIS.get()) == 1
                            && b.player.getInventory().countItem(ArtifactContent.ETERNAL_AEGIS.get()) == 0,
                    "A fresh original factory cannot replay a completed payment or mint another physical relic");
            f.assertPrivate(a); f.finish();
        }
        helper.succeed();
    }

    @GameTest(template="empty", batch=BATCH, timeoutTicks=200)
    public static void pausedAndMalformedOptionalHistoryPreserveOriginalNativeCustody(GameTestHelper helper) throws Exception {
        try (var f = new Fixture(helper, "paused-and-quarantined")) {
            var a = f.player(false); var b = f.player(true); f.restore(a);
            helper.assertTrue(f.ledger.history().status() == Status.ABSENT && !f.ledger.save(new CompoundTag(), f.server.registryAccess()).contains(KEY),
                    "Never-adopted native restoration keeps the original optional bytes absent");
            f.adopt(); f.snapshot("adopted-after-restoration");
            f.configure(false); f.handoff(a, b); f.snapshot("paused-handoff");
            helper.assertTrue(f.history().receipts().isEmpty(), "Paused custody cannot bank an event for later capture");
            f.configure(true); f.handoff(b, a); f.importOriginals(); f.snapshot("resumed-handoff");
            f.expect(Kind.PLAYER_HANDOFF);
            helper.assertTrue(f.history().receipts().getFirst().observation().from().id().equals(b.player.getUUID()),
                    "Re-enable records only the next real handoff; it does not reconstruct old restoration or the paused transfer");
            f.reopen("resumed-handoff"); f.importOriginals(); f.expect(Kind.PLAYER_HANDOFF);
            var before = f.ledger.save(new CompoundTag(), f.server.registryAccess());
            before.getCompound(KEY).putInt("schema", Integer.MAX_VALUE);
            f.ledger = UniqueAegisLedger.load(before, f.server.registryAccess());
            f.server.overworld().getDataStorage().set(UniqueAegisLedger.NAME, f.ledger);
            var raw = before.get(KEY).copy();
            helper.assertTrue(f.ledger.healthy() && f.ledger.history().status() == Status.QUARANTINED,
                    "Only the explicitly malformed optional history is quarantined");
            f.handoff(a, b); f.snapshot("quarantined-handoff");
            helper.assertTrue(raw.equals(f.ledger.save(new CompoundTag(), f.server.registryAccess()).get(KEY))
                            && UniqueAegisService.authorized(f.ledger.current().orElseThrow(), b.player.getUUID(), b.player.getMainHandItem()),
                    "The raw future history remains exact while the native original still transfers legitimately");
            f.assertPrivate(a); f.finish();
        }
        helper.succeed();
    }

    @GameTest(template="empty", batch=BATCH, timeoutTicks=200)
    public static void artifactCapacityAndObservedOwnerReplacementCannotMintCompletedHistory(GameTestHelper helper) throws Exception {
        try (var f = new Fixture(helper, "capacity-and-guards")) {
            var a = f.player(false); var b = f.player(true); f.adopt(); f.restore(a);
            f.ownerReplacementControls();
            var before = UniqueAegisHistory.write(f.ledger.history());
            // Generic adapters intentionally have no completed-history publisher.
            // This test-only scoped core is not a native God drop or another positive receipt.
            AegisGameTestDiscoveryFixture.withIsolatedNpcReceipt(a.player, UUID.randomUUID(), core -> {
                try {
                    var isolated = UniqueAegisLedger.get(f.server); adoptControlled(f.server, f.data);
                    var body = EntityType.HUSK.create(helper.getLevel()); helper.assertTrue(body != null, "Controlled nonplayer partial-slot probe");
                    body.setNoAi(true); body.setNoGravity(true); body.setPos(a.player.position());
                    helper.assertTrue(helper.getLevel().addFreshEntity(body), "Original native living body owns the generic callback probe");
                    try {
                        ItemStack[] slots = {new ItemStack(ArtifactContent.AEGIS_FRAME.get()), core.copy()};
                        var owner = isolated.discovery().orElseThrow().finder();
                        var result = UniqueAegisService.awakenNpc(body, owner, new UniqueAegisService.AwakeningAccess() {
                            public ItemStack frame() { return slots[0]; }
                            public ItemStack core() { return slots[1]; }
                            public boolean replace(ItemStack expectedFrame, ItemStack expectedCore, ItemStack restored) {
                                slots[1] = ItemStack.EMPTY; return false; // deliberately unknown partial write, no forged success
                            }
                        }, candidate -> candidate == body);
                        helper.assertTrue(result == ArtifactActivation.Result.SLOT_CHANGED && isolated.issued()
                                        && isolated.history().state().receipts().isEmpty(),
                                "A real partial generic callback retains the native reservation and cannot publish completed restoration");
                    } finally { body.discard(); }
                } catch (Exception failure) { throw new IllegalStateException(failure); }
            });
            helper.assertTrue(UniqueAegisLedger.get(f.server) == f.ledger && before.equals(UniqueAegisHistory.write(f.ledger.history())),
                    "The isolated refusal probe cannot change the current original lineage journal");
            TestHunters holder = a, other = b;
            while (f.history().receipts().size() < MAX_RECEIPTS) { f.handoff(holder, other); var swap = holder; holder = other; other = swap; }
            f.importOriginals(); f.snapshot("full");
            var old = f.ledger.current().orElseThrow(); f.handoff(holder, other);
            helper.assertTrue(f.ledger.current().orElseThrow().revision() == old.revision() + 1
                            && f.history().receipts().size() == MAX_RECEIPTS
                            && f.history().gaps().stream().filter(gap -> gap.kind() == GapKind.CAPACITY).count() == 1,
                    "The 257th real action succeeds under the original owner while the bounded history retains its first 256 receipts and one gap");
            f.snapshot("overflow"); f.reopen("overflow"); f.importOriginals(); f.snapshot("reopened");
            helper.assertTrue(f.history().receipts().size() == MAX_RECEIPTS && f.archive().archivedCount() == MAX_RECEIPTS,
                    "Reload and bounded import never prune or duplicate the retained history");
            f.finish();
        }
        helper.succeed();
    }

    @GameTest(template="empty", batch=BATCH, timeoutTicks=200)
    public static void originalSoleAdultHeirSettlementHasExactPrivateArtifactHistory(GameTestHelper helper) throws Exception {
        try (var f = new Fixture(helper, "single-heir-estate")) {
            var seller = f.player(false);
            var parent = f.hunter(UUID.randomUUID(), "Artifact estate parent", 0);
            var coParent = f.hunter(UUID.randomUUID(), "Artifact estate co-parent", 0);
            f.services().life().families().configure(true, 8);
            var child = f.services().life().families().welcome(parent.hunterId, coParent.hunterId, f.cycle(), "Artifact estate heir", 0, "controlled_existing_household", true);
            helper.assertTrue(child != null, "The actual original dependent owner creates one exact household identity");
            // Synchronous component prerequisite only: the isolated native owner, not the live world clock,
            // already contains an adult legacy household. This is not elapsed aging or earned awakening proof.
            while (f.cycle() < child.adulthoodCycle()) f.data.nextSimulationCycle();
            var heir = f.hunter(child.id(), child.name(), child.adulthoodCycle());
            helper.assertTrue(f.services().life().families().confirmNativeRegistration(heir.hunterId, f.cycle()),
                    "The same existing dependent ID is confirmed only after actual native profile insertion");
            f.report.put("controlled_legacy_household", true); f.report.put("frozen_legacy_cycles_per_year", 8);
            f.adopt(); f.restore(seller);
            var opened = CommerceService.openAegisAuction(seller.player, f.data, f.commerce(), 20, 1);
            helper.assertTrue(opened.ok() && CommerceService.bidHunter(f.server, f.data, f.commerce(), parent.hunterId, opened.id(), 20).ok(),
                    "The original parent pays for the existing unique item through its real auction");
            var lot = f.commerce().lot(opened.id()); f.nextCycle(); f.settle(lot); f.snapshot("parent-owned");
            HunterStateManager.markDead(parent, f.cycle(), 0, "fixture", "fixture", "fixture", "fixture");
            f.services().life().observe(parent.hunterId, f.cycle(), 0, 0, false, true, 0, LifeState.Routine.DECEASED);
            f.nextCycle(); f.drainCommerce();
            helper.assertTrue(lot.owner.equals(Owner.hunter(parent.hunterId)) && f.history().receipts().stream().noneMatch(r -> r.observation().kind() == Kind.ESTATE_SETTLED),
                    "A living co-parent keeps the estate unresolved; history cannot create an heir transfer");
            HunterStateManager.markDead(coParent, f.cycle(), 0, "fixture", "fixture", "fixture", "fixture");
            f.services().life().observe(coParent.hunterId, f.cycle(), 0, 0, false, true, 0, LifeState.Routine.DECEASED);
            long gold = heir.marketGold, xp = heir.xp; int level = heir.level; double ceiling = heir.powerCeiling;
            f.nextCycle(); f.drainCommerce();
            helper.assertTrue(lot.owner.equals(Owner.hunter(heir.hunterId)) && lot.status == LotStatus.STORED
                            && UniqueAegisService.authorized(f.ledger.current().orElseThrow(), heir.hunterId, ItemStack.parseOptional(f.server.registryAccess(), lot.stack))
                            && heir.marketGold == gold && heir.xp == xp && heir.level == level && heir.powerCeiling == ceiling,
                    "Original final eligibility transfers the one real item to the exact adult heir without any XP, money, level or physiology grant");
            f.importOriginals(); f.snapshot("heir-owned");
            f.expect(Kind.RESTORED, Kind.ESCROW_DEPOSITED, Kind.AUCTION_SETTLED, Kind.ESTATE_SETTLED);
            var finalClaim = f.ledger.current().orElseThrow(); f.reopen("heir-owned"); f.drainCommerce(); f.importOriginals(); f.snapshot("reopened");
            helper.assertTrue(f.ledger.current().orElseThrow().equals(finalClaim) && f.history().receipts().size() == 4,
                    "Original Society/unique factory reopen cannot replay the estate or rotate its token again");
            f.finish();
        }
        helper.succeed();
    }

    /** Explicit test prerequisite shared with the optional fresh earned route; never a receipt publisher. */
    static void adoptControlled(MinecraftServer server, HunterSocietySavedData data) throws Exception {
        var countries = CountryServer.data(server); var carrier = (ChronicleCarrier) (Object) data;
        if (carrier.hg$getChronicleSnapshot().status() == ChronicleStorage.Status.ABSENT) {
            var regions = java.util.stream.IntStream.range(0, countries.state().config().countryCount())
                    .mapToObj(id -> CivicChronicleSource.countryRegion(countries.state().seed(), id)).toList();
            carrier.hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(WorldChronicle.existingWorld(
                    countries.state().seed(), data.getSimulationCycle(), WorldChronicle.Era.ESTABLISHED, regions, countries.state().revision())));
        }
        var archive = carrier.hg$getChronicleSnapshot().chronicle(); var ledger = UniqueAegisLedger.get(server);
        if (archive == null || archive.seed() != countries.state().seed() || ledger.history().status() != Status.ABSENT)
            throw new AssertionError("Controlled history adoption requires the existing healthy original owners and no prior adoption");
        var state = State.adopt(UUID.randomUUID(), archive.seed(), archive.startCycle(), data.getSimulationCycle(), server.overworld().getGameTime(),
                Baseline.of(ledger.discovery().orElse(null), ledger.current().orElse(null)));
        var method = UniqueAegisLedger.class.getDeclaredMethod("adoptHistory", State.class); method.setAccessible(true);
        if (!(boolean) method.invoke(ledger, state)) throw new AssertionError("Explicit controlled history adoption failed");
        data.setDirty();
    }

    /** Original SavedData writer and actual player files; bounded snapshots, never reconstructed owner tags. */
    static Map<String, Object> checkpoint(MinecraftServer server, HunterSocietySavedData data, Path destination,
                                           List<ServerPlayer> players) throws Exception {
        Files.createDirectories(destination.getParent()); Files.createDirectory(destination);
        Path owners = destination.resolve("data"); Files.createDirectory(owners);
        var writer = new DimensionDataStorage(owners.toFile(), DataFixers.getDataFixer(), server.registryAccess());
        var ledger = UniqueAegisLedger.get(server); var countries = CountryServer.data(server);
        data.setDirty(); ledger.setDirty(); countries.setDirty();
        writer.set("hunter_society", data); writer.set(UniqueAegisLedger.NAME, ledger); writer.set(CountrySavedData.NAME, countries);
        writer.save(); server.getPlayerList().saveAll(); IOUtilities.waitUntilIOWorkerComplete();
        // This independent snapshot writer shares the original objects. Keep their
        // ordinary world writer eligible to persist the same latest state later.
        data.setDirty(); ledger.setDirty(); countries.setDirty();
        var hashes = new LinkedHashMap<String, String>();
        for (String name : List.of("hunter_society.dat", UniqueAegisLedger.NAME + ".dat", CountrySavedData.NAME + ".dat")) {
            var path = owners.resolve(name); if (!Files.isRegularFile(path)) throw new AssertionError("Original owner file missing: " + name);
            hashes.put("data/" + name, sha(path));
        }
        Path savedPlayers = destination.resolve("playerdata"); Files.createDirectory(savedPlayers);
        for (var player : players) {
            var path = server.getWorldPath(LevelResource.ROOT).resolve("playerdata").resolve(player.getUUID() + ".dat");
            if (!Files.isRegularFile(path)) throw new AssertionError("Actual native player save missing");
            var target = savedPlayers.resolve(path.getFileName()); Files.copy(path, target); hashes.put("playerdata/" + path.getFileName(), sha(target));
        }
        var row = new LinkedHashMap<String, Object>(); row.put("native_cycle", data.getSimulationCycle()); row.put("native_tick", server.overworld().getGameTime());
        row.put("files", hashes); row.put("players", players.stream().map(p -> p.getUUID().toString()).toList());
        return row;
    }
    private static String sha(Path file) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))); }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper; final MinecraftServer server; final HunterSocietySavedData originalData;
        final CountrySavedData originalCountries, countries; final UniqueAegisLedger originalLedger;
        final Map<MinecraftServer, CountrySavedData> countryCache;
        final List<TestHunters> players = new ArrayList<>();
        final Path directory; final Map<String, Object> report = new LinkedHashMap<>(); final Map<String, Object> phases = new LinkedHashMap<>();
        HunterSocietySavedData data; UniqueAegisLedger ledger;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper, String name) throws Exception {
            this.helper = helper; server = helper.getLevel().getServer();
            directory = server.getWorldPath(LevelResource.ROOT).resolve("artifact-history-evidence").resolve(name);
            Files.createDirectories(directory.getParent()); Files.createDirectory(directory);
            originalData = HunterSocietySavedData.get(server.overworld()); originalCountries = CountryServer.data(server); originalLedger = UniqueAegisLedger.get(server);
            var field = CountryServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true); countryCache = (Map<MinecraftServer, CountrySavedData>) field.get(null);
            countries = new CountrySavedData(new CountryState(server.overworld().getSeed(), new CountryConfig(1, 4096, 0)));
            data = new HunterSocietySavedData(); ((SocietyServicesCarrier) (Object) data).hg$setServices(new SocietyServicesState());
            ledger = new UniqueAegisLedger();
            countryCache.put(server, countries); server.overworld().getDataStorage().set(CountrySavedData.NAME, countries);
            server.overworld().getDataStorage().set("hunter_society", data); server.overworld().getDataStorage().set(UniqueAegisLedger.NAME, ledger);
            helper.assertTrue(HunterSocietySavedData.get(server.overworld()) == data, "The controlled component uses the original installed SavedData owner");
            services().life().settings(false, true);
            report.put("schema", 1); report.put("case", name); report.put("status", "running"); report.put("phases", phases);
            report.put("scope", "controlled_original_custody_component");
            report.put("prerequisites", "Explicit controlled core, fresh original Society/unique owners, country registration and owner-only history adoption baseline. Native nextSimulationCycle is used only for disclosed auction/household components, not elapsed calendar time or earned acquisition.");
            write();
        }
        long cycle() { return data.getSimulationCycle(); }
        SocietyServicesState services() { return ((SocietyServicesCarrier) (Object) data).hg$getServices(); }
        CommerceState commerce() { return services().commerce(); }
        State history() { return ledger.history().state(); }
        WorldChronicle archive() { return ((ChronicleCarrier) (Object) data).hg$getChronicleSnapshot().chronicle(); }
        TestHunters player(boolean second) {
            var actor = second ? TestHunters.opposing(helper) : TestHunters.awakened(helper); players.add(actor);
            actor.observeNativePresences(); actor.player.setGameMode(GameType.SURVIVAL);
            var at = helper.absolutePos(new BlockPos(1, 2, 1)); actor.player.connection.teleport(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0); actor.acknowledgeNativeTeleports();
            actor.state().golds = 1000; actor.state().syncPlayerVariables(actor.player);
            data.getOrCreatePlayerProfile(actor.player.getUUID());
            var capital = countries.state().country(0).cities().getFirst();
            countries.state().enroll(actor.player.getUUID(), true, "controlled_registration", capital.x(), capital.z(), true, null, cycle());
            helper.assertTrue(server.getPlayerList().getPlayer(actor.player.getUUID()) == actor.player && !actor.player.isCreative()
                            && !actor.player.isSpectator() && !actor.player.getAbilities().instabuild,
                    "The real connected survival session remains the canonical native player");
            return actor;
        }
        SocietyHunterProfile hunter(UUID id, String name, long enrolled) {
            var p = new SocietyHunterProfile(id, null, name, "E", "Fighter"); p.markIndependent();
            p.level = 1; p.potential = 50; p.awakeningPower = 100; p.powerCeiling = 500; p.marketGold = 1000;
            com.nexshey.huntersociety.reputation.HunterReputationManager.ensureNpcDossier(p); p.ambition = 1; HunterProgressionRules.recalculatePower(p); data.putHunterProfile(p);
            var capital = countries.state().country(0).cities().getFirst(); countries.state().enroll(id, false, "controlled_registration", capital.x(), capital.z(), true, null, cycle());
            services().life().enroll(id, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Existing household", false, 25, false, enrolled, 0, 0);
            services().life().observe(id, enrolled, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE); return p;
        }
        void adopt() throws Exception { adoptControlled(server, data); }
        void restore(TestHunters actor) {
            var core = AegisGameTestDiscoveryFixture.seed(actor.player);
            actor.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ArtifactContent.AEGIS_FRAME.get()));
            actor.player.setItemInHand(InteractionHand.OFF_HAND, core);
            helper.assertTrue(UniqueAegisService.awaken(actor.player, InteractionHand.MAIN_HAND) == ArtifactActivation.Result.ACTIVATED
                            && actor.player.getOffhandItem().isEmpty(), "Actual native frame/core consumption restores the sole controlled original");
        }
        void handoff(TestHunters from, TestHunters to) {
            helper.assertTrue(to.player.getMainHandItem().isEmpty() && UniqueAegisService.offer(from.player, to.player)
                            && UniqueAegisService.accept(to.player, from.player) && from.player.getMainHandItem().isEmpty()
                            && UniqueAegisService.authorized(ledger.current().orElseThrow(), to.player.getUUID(), to.player.getMainHandItem()),
                    "Actual mutually accepted local native handoff moves the same real item");
        }
        void configure(boolean enabled) {
            helper.assertTrue(history().configure(enabled, cycle(), server.overworld().getGameTime(),
                    Baseline.of(ledger.discovery().orElse(null), ledger.current().orElse(null))), "Explicit controlled policy transition"); ledger.setDirty();
        }
        void nextCycle() { data.nextSimulationCycle(); }
        void drainCommerce() { for (int i = 0; i < 64; i++) CommerceService.advance(server, data, commerce(), cycle(), 8); }
        void settle(CommerceState.Lot lot) {
            drainCommerce(); helper.assertTrue(lot.status == LotStatus.STORED && lot.bidder == null && lot.bid == 0,
                    "Original paid auction and existing regional custody finish at the current native owner cycle");
        }
        void importOriginals() throws Exception {
            var importMethod = NativeChronicleRuntime.class.getDeclaredMethod("importArtifactReceipts", MinecraftServer.class, HunterSocietySavedData.class, WorldChronicle.class);
            importMethod.setAccessible(true);
            // Synchronous component consumer control; the separate fresh acquired route waits for actual scheduled import.
            for (int i = 0; i < 65; i++) { importMethod.invoke(null, server, data, archive()); archive().drain(8); }
        }
        void expect(Kind... kinds) {
            helper.assertTrue(history().receipts().stream().map(row -> row.observation().kind()).toList().equals(List.of(kinds)),
                    "Only the exact completed original sources are retained: " + history().receipts());
            helper.assertTrue(archive().snapshot().events().stream().filter(row -> row.kind().name().startsWith("ARTIFACT_")).count() == kinds.length
                            && archive().publicPage(0, WorldChronicle.PAGE_SIZE).stream().noneMatch(row -> row.kind().name().startsWith("ARTIFACT_")),
                    "The exact private artifact records are archived and absent from public pagination; ordinary public market facts remain independent");
        }
        void assertPrivate(TestHunters actor) {
            var before = ledger.save(new CompoundTag(), server.registryAccess()); var biography = data.save(new CompoundTag(), server.registryAccess());
            helper.assertTrue(!CountryServer.canEdit(actor.player) && !NativeAegisHistory.configure(actor.player, true).ok()
                            && NativeAegisHistory.page(actor.player, 1).stream().allMatch(line -> line.contains("only to the local world owner")),
                    "Dedicated operators and real connected nonowners cannot read or configure private artifact history");
            helper.assertTrue(before.equals(ledger.save(new CompoundTag(), server.registryAccess()))
                            && biography.equals(data.save(new CompoundTag(), server.registryAccess())),
                    "Private permission denial does not enroll, reroll, reward or mutate native saved owners");
        }
        void ownerReplacementControls() throws Exception {
            var profile = hunter(UUID.randomUUID(), "Artifact context negative", cycle());
            var society = NativeAegisHistory.Society.class;
            var contextMethod = society.getDeclaredMethod("context", MinecraftServer.class); contextMethod.setAccessible(true);
            Object context = contextMethod.invoke(null, server); helper.assertTrue(context != null, "Current native context exists for negative lifetime observation");
            var witnessClass = Class.forName(society.getName() + "$ActorWitness");
            var witnessConstructor = witnessClass.getDeclaredConstructors()[0]; witnessConstructor.setAccessible(true);
            Object witness = witnessConstructor.newInstance(context, new Actor(ActorKind.HUNTER, profile.hunterId));
            var current = witnessClass.getDeclaredMethod("current"); current.setAccessible(true);
            var scopeClass = Class.forName(society.getName() + "$Scope"); var scopeConstructor = scopeClass.getDeclaredConstructors()[0]; scopeConstructor.setAccessible(true);
            BooleanSupplier original = () -> { try { return (boolean) current.invoke(witness); } catch (Exception failed) { throw new IllegalStateException(failed); } };
            Supplier<Observation> forbidden = () -> { throw new AssertionError("A retired read-only negative scope must never request a completed observation"); };
            var scope = (NativeAegisHistory.Capture) scopeConstructor.newInstance(context, original, forbidden);
            var before = history().receipts();
            data.putHunterProfile(SocietyHunterProfile.load(profile.save()));
            try { scope.observe(); } finally { data.putHunterProfile(profile); }
            scope.observe(); scope.committed(); scope.close();
            helper.assertTrue(before.equals(history().receipts()) && data.getHunterProfile(profile.hunterId) == profile,
                    "Observed canonical replacement irreversibly retires a scope even when the original same-ID profile returns");
            var fake = NativeAegisHistory.Society.deposit(players.getFirst().player, data, commerce(),
                    new CommerceState.Lot(UUID.randomUUID(), Owner.player(players.getFirst().player.getUUID()), new CompoundTag(), "uncommitted", cycle()), ItemStack.EMPTY);
            fake.committed(); fake.close(); helper.assertTrue(before.equals(history().receipts()), "A public factory called outside the actual native source cannot publish a receipt");
            report.put("lifetime_control", "Reflection stages only a private read-only context; actual UUID-map replacement is observed then restored, and completion supplier is forbidden. Positive receipts still require original source calls.");
        }
        void snapshot(String name) throws Exception {
            phases.put(name, checkpoint(server, data, directory.resolve(name), players.stream().map(p -> p.player).toList())); write();
        }
        @SuppressWarnings("unchecked") void reopen(String name) throws Exception {
            var reader = new DimensionDataStorage(directory.resolve(name).resolve("data").toFile(), DataFixers.getDataFixer(), server.registryAccess());
            var field = HunterSocietySavedData.class.getDeclaredField("FACTORY"); field.setAccessible(true);
            var factory = (SavedData.Factory<HunterSocietySavedData>) field.get(null);
            var reopened = reader.get(factory, "hunter_society");
            var unique = reader.get(new SavedData.Factory<>(UniqueAegisLedger::new, UniqueAegisLedger::load, null), UniqueAegisLedger.NAME);
            helper.assertTrue(reopened != null && unique != null && unique.healthy()
                            && ((SocietyServicesCarrier) (Object) reopened).hg$getQuarantinedServices() == null
                            && reopened.getSimulationCycle() == cycle()
                            && ((ChronicleCarrier) (Object) reopened).hg$getChronicleSnapshot().status() == ChronicleStorage.Status.CONFIGURED,
                    "Fresh original factories decode the real complete saved owner files without quarantine or rebaselining");
            helper.assertTrue(ledger.save(new CompoundTag(), server.registryAccess()).equals(unique.save(new CompoundTag(), server.registryAccess()))
                            && commerce().toTag().equals(((SocietyServicesCarrier) (Object) reopened).hg$getServices().commerce().toTag())
                            && java.util.Arrays.equals(ChronicleCodec.encode(archive()), ChronicleCodec.encode(((ChronicleCarrier) (Object) reopened).hg$getChronicleSnapshot().chronicle())),
                    "All original custody, pending/archived history and optional raw bytes survive native file reopening exactly");
            data = reopened; ledger = unique; server.overworld().getDataStorage().set("hunter_society", data); server.overworld().getDataStorage().set(UniqueAegisLedger.NAME, ledger);
        }
        void finish() throws Exception { report.put("status", "pass"); report.put("completed_cycle", cycle()); write(); }
        void write() throws Exception { Files.writeString(directory.resolve("result.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n"); }
        @Override public void close() {
            for (var player : players) player.close();
            server.overworld().getDataStorage().set("hunter_society", originalData); originalData.setDirty();
            server.overworld().getDataStorage().set(CountrySavedData.NAME, originalCountries); countryCache.put(server, originalCountries); originalCountries.setDirty();
            server.overworld().getDataStorage().set(UniqueAegisLedger.NAME, originalLedger); originalLedger.setDirty();
        }
    }
    private NativeSocietyArtifactHistoryGameTests() {}
}
