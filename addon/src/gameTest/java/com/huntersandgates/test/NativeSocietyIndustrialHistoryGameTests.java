package com.huntersandgates.test;

import com.huntersandgates.equipment.EquipmentPriceRules;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.history.AwakeningHistorySource;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.IndustrialKnowledge;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the production era bridge against the transformed native SavedData owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyIndustrialHistoryGameTests {
    private static final long SEED = 6317L;
    private static final UUID HUNTER = new UUID(6317, 1);
    private static final UUID REGION = CivicChronicleSource.countryRegion(SEED, 0);
    private static final UUID OTHER_REGION = CivicChronicleSource.countryRegion(SEED, 1);
    private static final IndustrialKnowledge.Key KEY = new IndustrialKnowledge.Key(
            SEED, 0, "huntersgates:industrial_history_fixture", "minecraft:iron_sword");

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void industrialEraUsesConfiguredNativeChronicleAfterSave(GameTestHelper helper) throws Exception {
        for (var baseline : WorldChronicle.Era.values()) {
            var data = fixture();
            var history = WorldChronicle.existingWorld(SEED, 10, baseline, List.of(REGION));
            carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
            var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
            var loaded = load(saved, helper.getLevel().registryAccess());
            var expected = IndustrialKnowledge.Era.valueOf(baseline.name());
            helper.assertTrue(era(loaded, KEY) == expected,
                    "Industrial context reads the actual saved " + baseline + " baseline");
            var terms = IndustrialKnowledge.terms(era(loaded, KEY), EquipmentPriceRules.Grade.C, null);
            helper.assertTrue(terms.status() == (baseline == WorldChronicle.Era.FIRST_AWAKENING
                            ? IndustrialKnowledge.Status.EXPERIMENTAL : IndustrialKnowledge.Status.HISTORICAL_CONTEXT),
                    "Native history supplies provisional regional quotation context");
            helper.assertTrue(services(loaded).commerce().productionEvidence(KEY).isEmpty(),
                    "Historical context never grants a manufactured item or completed production evidence");
            helper.assertTrue(loaded.getHunterProfile(HUNTER).marketGold == 2468,
                    "Reading industrial context cannot change the native wallet");
            helper.assertTrue(saved.get(ChronicleStorage.TAG_KEY).equals(
                            loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).get(ChronicleStorage.TAG_KEY)),
                    "Read-only industrial lookup preserves the exact chronology bytes");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void industrialEraOmitsAbsentAndQuarantinedNativeHistory(GameTestHelper helper) throws Exception {
        var absent = fixture().save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = load(absent, helper.getLevel().registryAccess());
        helper.assertTrue(era(loaded, KEY) == IndustrialKnowledge.Era.UNKNOWN &&
                        era(loaded, null) == IndustrialKnowledge.Era.UNKNOWN &&
                        carrier(loaded).hg$getChronicleSnapshot().status() == ChronicleStorage.Status.ABSENT &&
                        !loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).contains(ChronicleStorage.TAG_KEY),
                "Omitted native history stays omitted after industrial lookup and save");
        var invalid = absent.copy();
        invalid.put(ChronicleStorage.TAG_KEY, StringTag.valueOf("future history payload retained verbatim"));
        assertQuarantinedOmission(helper, invalid);
        var future = absent.copy();
        var bytes = ChronicleCodec.encode(WorldChronicle.existingWorld(SEED, 10,
                WorldChronicle.Era.VETERAN, List.of(REGION)));
        bytes[7] = (byte) (ChronicleCodec.SCHEMA + 1);
        future.putByteArray(ChronicleStorage.TAG_KEY, bytes);
        assertQuarantinedOmission(helper, future);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void industrialEraRejectsForeignSeedAndUnrecordedRegion(GameTestHelper helper) throws Exception {
        var data = fixture();
        // Retain the requested region UUID so this specifically exercises the seed guard.
        var foreign = WorldChronicle.existingWorld(SEED + 1, 10, WorldChronicle.Era.VETERAN, List.of(REGION));
        carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(foreign));
        var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(era(loaded, KEY) == IndustrialKnowledge.Era.UNKNOWN,
                "A matching region UUID cannot authorize a history belonging to another world seed");
        helper.assertTrue(saved.get(ChronicleStorage.TAG_KEY).equals(
                        loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).get(ChronicleStorage.TAG_KEY)),
                "Foreign chronology is preserved without migration or rewriting");
        carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(
                WorldChronicle.existingWorld(SEED, 10, WorldChronicle.Era.ESTABLISHED, List.of(OTHER_REGION))));
        loaded = load(data.save(new CompoundTag(), helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        helper.assertTrue(era(loaded, KEY) == IndustrialKnowledge.Era.UNKNOWN &&
                        era(loaded, new IndustrialKnowledge.Key(SEED, 1, KEY.recipe(), KEY.item()))
                                == IndustrialKnowledge.Era.ESTABLISHED,
                "An unrecorded region cannot borrow the known region's industrial era");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void industrialEraRequiresRegionalFactsBeyondLateCivicReports(GameTestHelper helper) throws Exception {
        var data = fixture();
        var history = WorldChronicle.newWorld(SEED, 10, WorldChronicle.Era.FIRST_AWAKENING,
                List.of(REGION, OTHER_REGION));
        carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
        var civic = services(data).civic();
        civic.observe(HUNTER, false, "Industrial witness", 0, "C", CivicState.LicenseStatus.ACTIVE, 10);
        civic.bindHistoryPublisher(report -> CivicChronicleSource.project(report, SEED)
                .ifPresent(event -> NativeChronicleRuntime.capture(data, history, event)));
        UUID report = new UUID(6317, 2);
        helper.assertTrue(civic.achievement(report, HUNTER, 0, CivicState.Topic.RAID_SUCCESS, 1_000_000, true),
                "The existing civic owner commits a real late-cycle public achievement");
        helper.assertTrue(history.pendingCount() == 1 && history.drain(1).recorded() == 1 &&
                        era(data, KEY) == IndustrialKnowledge.Era.FIRST_AWAKENING &&
                        history.milestone(REGION, WorldChronicle.Kind.RAID_CLEARED).isEmpty() &&
                        history.milestone(REGION, WorldChronicle.Kind.AWAKENING).isEmpty(),
                "A distant cycle and published operation report cannot manufacture native historical milestones");

        // Populate the existing authoritative owner with a causal witness and explicit committed
        // institution fixtures; the adapter itself neither creates nor recognizes these records.
        var witnessed = AwakeningHistorySource.witnessed(HUNTER, REGION, 1_000_001);
        helper.assertTrue(history.observe(witnessed) == WorldChronicle.Result.ADDED &&
                        history.observe(AwakeningHistorySource.disclose(history, HUNTER, 1_000_002, true).orElseThrow())
                                == WorldChronicle.Result.ADDED,
                "Public awakening has the owner's retained private witness as its cause");
        helper.assertTrue(history.observe(institution(3, WorldChronicle.Kind.GUILD_FUNCTIONAL_OBSERVED))
                        == WorldChronicle.Result.ADDED && era(data, KEY) == IndustrialKnowledge.Era.FIRST_AWAKENING,
                "Incomplete committed institutions do not advance the industrial era");
        helper.assertTrue(history.observe(institution(4, WorldChronicle.Kind.ASSOCIATION_STAFFED_OBSERVED))
                        == WorldChronicle.Result.ADDED && era(data, KEY) == IndustrialKnowledge.Era.DEVELOPING,
                "Industrial context follows the existing owner's evidence-based regional recognition");
        var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(era(loaded, KEY) == IndustrialKnowledge.Era.DEVELOPING &&
                        era(loaded, new IndustrialKnowledge.Key(SEED, 1, KEY.recipe(), KEY.item()))
                                == IndustrialKnowledge.Era.FIRST_AWAKENING &&
                        services(loaded).civic().registration(HUNTER).raids() == 1 &&
                        services(loaded).commerce().productionEvidence(KEY).isEmpty() &&
                        loaded.getHunterProfile(HUNTER).marketGold == 2468,
                "Native reload preserves independent regional eras and the single existing achievement without production rewards");
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void committedNativeSalesSupplyHistoryWithoutCreditingUnpaidOffers(GameTestHelper helper) throws Exception {
        var server = helper.getLevel().getServer();
        var active = CountryServer.class.getDeclaredField("ACTIVE");
        active.setAccessible(true);
        var cache = (java.util.Map<MinecraftServer, CountrySavedData>) active.get(null);
        var previous = CountryServer.data(server);
        try (var seller = TestHunters.unawakened(helper); var buyer = TestHunters.unawakened(helper)) {
            for (boolean fixed : new boolean[]{true, false}) {
                var countries = new CountryState(SEED, new CountryConfig(2, 8192, 1));
                cache.put(server, new CountrySavedData(countries));
                var capital = countries.country(0).cities().getFirst();
                var data = fixture();
                long cycle = data.getSimulationCycle();
                countries.enroll(seller.player.getUUID(), true, "", capital.x(), capital.z(), true, null, cycle);
                countries.enroll(buyer.player.getUUID(), true, "", capital.x(), capital.z(), true, null, cycle);
                var history = WorldChronicle.newWorld(SEED, cycle, WorldChronicle.Era.FIRST_AWAKENING, List.of(REGION));
                carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
                var market = services(data).commerce();
                seller.state().golds = 500;
                buyer.state().golds = 1000;
                var original = new ItemStack(Items.IRON_SWORD);
                original.setDamageValue(7);
                seller.player.setItemInHand(InteractionHand.MAIN_HAND, original.copy());
                var listing = fixed ? CommerceService.openFixedPrice(seller.player, data, market, 20, 1)
                        : CommerceService.openAuction(seller.player, data, market, 20, 1);
                helper.assertTrue(listing.ok() && history.pendingCount() == 0 &&
                                history.milestone(REGION, WorldChronicle.Kind.MARKET_TRADE_OBSERVED).isEmpty(),
                        "A real listed stack supplies no historical sale before committed payment");
                var rejected = fixed ? CommerceService.buyFixedPrice(buyer.player, data, market, listing.id(), 19)
                        : CommerceService.bid(buyer.player, data, market, listing.id(), 19);
                helper.assertTrue(!rejected.ok() && PlayerGuildFunds.balance(buyer.player) == 1000 && history.pendingCount() == 0,
                        "A rejected quote neither pays nor creates historical trade evidence");
                var paid = fixed ? CommerceService.buyFixedPrice(buyer.player, data, market, listing.id(), 20)
                        : CommerceService.bid(buyer.player, data, market, listing.id(), 20);
                helper.assertTrue(paid.ok() && PlayerGuildFunds.balance(buyer.player) == 980,
                        "An actual native buyer funds the original item");
                var lot = market.lot(listing.id());
                if (!fixed) {
                    helper.assertTrue(history.pendingCount() == 0,
                            "A funded auction bid remains escrow, not a completed historical sale");
                    for (int attempt = 0; attempt < 64 && lot.status == CommerceState.LotStatus.AUCTION; attempt++)
                        CommerceService.advance(server, data, market, cycle + 1, 8);
                }
                helper.assertTrue(lot.owner.equals(CommerceState.Owner.player(buyer.player.getUUID())) &&
                                lot.status == CommerceState.LotStatus.STORED && history.pendingCount() == 1 &&
                                history.drain(1).recorded() == 1 &&
                                history.milestone(REGION, WorldChronicle.Kind.MARKET_TRADE_OBSERVED).isPresent(),
                        "Only the committed original-item transfer supplies one authoritative market observation");
                helper.assertTrue(CommerceService.claimProceeds(seller.player, data, market).ok() &&
                                PlayerGuildFunds.balance(seller.player) + PlayerGuildFunds.balance(buyer.player) == 1500,
                        "History cannot alter the native transfer's exact conservation of money");
                var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
                var loaded = load(saved, helper.getLevel().registryAccess());
                helper.assertTrue(carrier(loaded).hg$getChronicleSnapshot().chronicle()
                                .milestone(REGION, WorldChronicle.Kind.MARKET_TRADE_OBSERVED).isPresent() &&
                                services(loaded).commerce().lot(listing.id()).owner.equals(lot.owner) &&
                                ItemStack.matches(original, ItemStack.parseOptional(server.registryAccess(),
                                        services(loaded).commerce().lot(listing.id()).stack)) &&
                                era(loaded, KEY) == IndustrialKnowledge.Era.FIRST_AWAKENING,
                        "The native checkpoint retains the sale, exact damaged stack and unpromoted regional era together");
            }
        } finally {
            cache.put(server, previous);
        }
        helper.succeed();
    }

    private static WorldChronicle.Event institution(int id, WorldChronicle.Kind kind) {
        return new WorldChronicle.Event(new UUID(6317, id), 1_000_000 + id, REGION, kind,
                WorldChronicle.Origin.COMMITTED, WorldChronicle.Visibility.PUBLIC, List.of(), List.of());
    }

    private static void assertQuarantinedOmission(GameTestHelper helper, CompoundTag saved) throws Exception {
        var loaded = load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(carrier(loaded).hg$getChronicleSnapshot().status() == ChronicleStorage.Status.QUARANTINED &&
                        era(loaded, KEY) == IndustrialKnowledge.Era.UNKNOWN &&
                        loaded.getHunterProfile(HUNTER).marketGold == 2468 &&
                        services(loaded).commerce().productionEvidence(KEY).isEmpty(),
                "Unreadable history supplies no industrial era and cannot disable native ownership or manufacture evidence");
        helper.assertTrue(saved.get(ChronicleStorage.TAG_KEY).equals(
                        loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).get(ChronicleStorage.TAG_KEY)),
                "Quarantined native history survives the production adapter and native resave byte for byte");
    }

    private static HunterSocietySavedData fixture() {
        var data = new HunterSocietySavedData();
        var hunter = new SocietyHunterProfile(HUNTER, null, "Industrial witness", "C", "Tank");
        hunter.marketGold = 2468;
        data.putHunterProfile(hunter);
        ((SocietyServicesCarrier) (Object) data).hg$setServices(new SocietyServicesState());
        return data;
    }

    private static SocietyServicesState services(HunterSocietySavedData data) {
        return ((SocietyServicesCarrier) (Object) data).hg$getServices();
    }

    private static ChronicleCarrier carrier(HunterSocietySavedData data) {
        return (ChronicleCarrier) (Object) data;
    }

    private static IndustrialKnowledge.Era era(HunterSocietySavedData data, IndustrialKnowledge.Key key) throws Exception {
        var context = Class.forName("com.huntersandgates.society.commerce.NativeIndustrialContext");
        var method = context.getDeclaredMethod("era", HunterSocietySavedData.class, IndustrialKnowledge.Key.class);
        method.setAccessible(true);
        return (IndustrialKnowledge.Era) method.invoke(null, data, key);
    }

    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }
}
