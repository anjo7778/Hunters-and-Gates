package com.huntersandgates.test;

import com.huntersandgates.currency.CreditsLedger;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.currency.WorldCreditsSavedData;
import com.huntersandgates.currency.WorldCurrencyConfig;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real server identities and native compatibility boundaries; fresh-world Credits never import System Gold. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CreditsGameTests {
    private static final String BATCH = "huntersgates_credits";
    private static final double PRIVATE_GOLD = 7319.25;

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void ordinaryCreditsWorkWithoutPrivateSystemAndSurvivePlayerRecreation(GameTestHelper helper) {
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().Player = false; fixture.state().golds = PRIVATE_GOLD;
            var player = fixture.player;
            helper.assertTrue(WorldCredits.available(player) && WorldCredits.balance(player) == 0,
                    "A new non-System identity gets an available zero Credits account without importing private Gold");
            helper.assertTrue(WorldCredits.add(player, 100) && WorldCredits.spend(player, 33)
                    && WorldCredits.balance(player) == 67 && fixture.state().golds == PRIVATE_GOLD,
                    "Ordinary Credits use one integer account and never alter private System Gold");
            var replacement = new ServerPlayer(player.server, helper.getLevel(), player.getGameProfile(), ClientInformation.createDefault());
            try {
                helper.assertTrue(WorldCredits.balance(replacement) == 67 && WorldCredits.spend(replacement, 7)
                        && WorldCredits.balance(player) == 60, "Recreated player objects share the same world/UUID Credits account");
            } finally { replacement.discard(); }
            fixture.state().golds += 15;
            helper.assertTrue(WorldCredits.balance(player) == 60, "A private Gold update cannot create world Credits");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void negativeOverflowAndOffThreadRequestsCannotChangeEitherWallet(GameTestHelper helper) throws Exception {
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().golds = PRIVATE_GOLD; var player = fixture.player;
            helper.assertTrue(WorldCredits.add(player, 20), "Fixture funds only Credits");
            for (long amount : new long[]{-1, Long.MIN_VALUE, Long.MAX_VALUE, WorldCredits.MAX_BALANCE + 1})
                helper.assertTrue(!WorldCredits.add(player, amount) && !WorldCredits.spend(player, amount), "Invalid whole Credits amounts fail before mutation");
            helper.assertTrue(!WorldCredits.add(player, WorldCredits.MAX_BALANCE) && !WorldCredits.spend(player, 21),
                    "Overflow and insufficient funds leave both wallets unchanged");
            var changed = new AtomicBoolean(true);
            Thread worker = new Thread(() -> changed.set(WorldCredits.add(player, 1) || WorldCredits.spend(player, 1)), "credits-thread-rejection-test");
            worker.start(); worker.join(1000);
            helper.assertTrue(!worker.isAlive() && !changed.get() && WorldCredits.balance(player) == 20
                    && fixture.state().golds == PRIVATE_GOLD, "Only the owning server thread may move Credits");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void typedNativeSaveKeepsBackendAccountsAndPendingReceiptWithoutCurrencyConversion(GameTestHelper helper) throws Exception {
        var owner = UUID.randomUUID(); var saved = new WorldCreditsSavedData(CreditsLedger.Backend.BUILTIN);
        saved.ledger().add(owner, 123); saved.ledger().record(new CreditsLedger.Receipt("guild_disband:" + UUID.randomUUID(), owner, 9, "Retained treasury", false));
        var bytes = new ByteArrayOutputStream(); NbtIo.writeCompressed(saved.save(new CompoundTag(), helper.getLevel().registryAccess()), bytes);
        var tag = NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
        var restored = WorldCreditsSavedData.load(tag, helper.getLevel().registryAccess());
        helper.assertTrue(restored.healthy() && restored.ledger().balance(owner) == 123 && restored.ledger().pending(owner).size() == 1,
                "Actual compressed NBT preserves Credits and its separately owned unpaid claim");
        helper.assertTrue(restored.usable(CreditsLedger.Backend.BUILTIN) && !restored.usable(CreditsLedger.Backend.LIGHTMANS_CURRENCY)
                && WorldCreditsSavedData.LEGACY_POLICY.equals(tag.getString("legacy_policy")),
                "Persisted backend mismatch blocks switching; no Gold-import migration is inferred");
        var external = new WorldCreditsSavedData(CreditsLedger.Backend.LIGHTMANS_CURRENCY);
        var externalLoaded = WorldCreditsSavedData.load(external.save(new CompoundTag(), helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        helper.assertTrue(externalLoaded.usable(CreditsLedger.Backend.LIGHTMANS_CURRENCY)
                && !externalLoaded.usable(CreditsLedger.Backend.BUILTIN) && externalLoaded.ledger().accounts().isEmpty(),
                "The optional backend persists only its ownership marker, never a duplicate spendable bank balance");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void conflictingConfigurationPausesPaymentsWithoutRelabelingTheSavedCurrency(GameTestHelper helper) throws Exception {
        var server = helper.getLevel().getServer();
        var storage = server.overworld().getDataStorage();
        var original = WorldCredits.data(server);
        String configured = WorldCurrencyConfig.BACKEND.get();
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().golds = PRIVATE_GOLD;
            for (var authority : new CreditsLedger.Backend[]{CreditsLedger.Backend.LEGACY, CreditsLedger.Backend.BUILTIN}) {
                var saved = new WorldCreditsSavedData(authority);
                if (authority == CreditsLedger.Backend.BUILTIN) saved.ledger().add(fixture.player.getUUID(), 40);
                storage.set(WorldCreditsSavedData.NAME, saved);
                WorldCurrencyConfig.BACKEND.set(authority == CreditsLedger.Backend.LEGACY ? "builtin" : "legacy");
                helper.assertTrue(WorldCredits.usesCredits(fixture.player) && !WorldCredits.available(fixture.player)
                                && WorldCredits.balance(fixture.player) == 0 && !WorldCredits.add(fixture.player, 1)
                                && !WorldCredits.spend(fixture.player, 1),
                        "A conflicting setting intercepts every public payment without exposing a replacement wallet");
                boolean credits = authority == CreditsLedger.Backend.BUILTIN;
                helper.assertTrue(WorldCredits.displaysCredits(fixture.player) == credits
                                && WorldCredits.unitLabel(server).equals(credits ? "Credits" : "Gold")
                                && WorldCredits.unitShort(fixture.player).equals(credits ? "Cr" : "Gold"),
                        "A paused account retains its persisted display unit rather than advertising a currency switch");
                if (ModList.get().isLoaded("hunter_society")) {
                    var api = Class.forName("com.nexshey.huntersociety.market.PlayerGuildFunds");
                    helper.assertTrue((long) api.getMethod("balance", ServerPlayer.class).invoke(null, fixture.player) == 0
                                    && !(boolean) api.getMethod("spend", ServerPlayer.class, long.class).invoke(null, fixture.player, 1L)
                                    && !(boolean) api.getMethod("add", ServerPlayer.class, long.class).invoke(null, fixture.player, 1L),
                            "Even a saved native Gold account cannot bypass a mismatch through the transformed Society API");
                }
                helper.assertTrue(fixture.state().golds == PRIVATE_GOLD && saved.ledger().backend() == authority
                                && saved.ledger().balance(fixture.player.getUUID()) == (credits ? 40 : 0),
                        "Denied payments and presentation leave both balances and the saved authority unchanged");
            }
        } finally {
            WorldCurrencyConfig.BACKEND.set(configured);
            storage.set(WorldCreditsSavedData.NAME, original);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void corruptFutureOrDuplicateCreditsAccountsStayPreservedAndUnavailable(GameTestHelper helper) {
        var base = new WorldCreditsSavedData(CreditsLedger.Backend.BUILTIN); base.ledger().add(UUID.randomUUID(), 5);
        var original = base.save(new CompoundTag(), helper.getLevel().registryAccess());
        for (int mode = 0; mode < 4; mode++) {
            var bad = original.copy();
            if (mode == 0) bad.putInt("schema", WorldCreditsSavedData.SCHEMA + 1);
            if (mode == 1) bad.getList("accounts", Tag.TAG_COMPOUND).getCompound(0).putLong("balance", -1);
            if (mode == 2) bad.getList("accounts", Tag.TAG_COMPOUND).add(bad.getList("accounts", Tag.TAG_COMPOUND).getCompound(0).copy());
            if (mode == 3) bad.putString("backend", "automatic");
            var loaded = WorldCreditsSavedData.load(bad, helper.getLevel().registryAccess());
            helper.assertTrue(!loaded.healthy() && !loaded.usable(CreditsLedger.Backend.BUILTIN)
                    && bad.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())),
                    "Invalid currency data is quarantined exactly rather than resetting or minting a fresh account");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void nativeWorldFundsBridgeUsesCreditsOrRemainsOptionalWhenSocietyIsAbsent(GameTestHelper helper) throws Exception {
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().golds = PRIVATE_GOLD;
            if (ModList.get().isLoaded("hunter_society")) {
                var api = Class.forName("com.nexshey.huntersociety.market.PlayerGuildFunds");
                helper.assertTrue((long) api.getMethod("balance", ServerPlayer.class).invoke(null, fixture.player) == 0,
                        "Native world-funds reads cannot expose private System Gold");
                helper.assertTrue((boolean) api.getMethod("add", ServerPlayer.class, long.class).invoke(null, fixture.player, 50L)
                        && (boolean) api.getMethod("spend", ServerPlayer.class, long.class).invoke(null, fixture.player, 12L)
                        && WorldCredits.balance(fixture.player) == 38, "All three transformed native funds methods use the same Credits account");
            } else {
                helper.assertTrue(WorldCredits.add(fixture.player, 50) && WorldCredits.spend(fixture.player, 12)
                        && WorldCredits.balance(fixture.player) == 38, "Removing Society leaves standalone world Credits usable");
            }
            helper.assertTrue(fixture.state().golds == PRIVATE_GOLD, "The native optional bridge never falls back to private Gold");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void privateSystemBackendDebitsGoldWithoutTouchingWorldCredits(GameTestHelper helper) throws Exception {
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().golds = PRIVATE_GOLD;
            helper.assertTrue(WorldCredits.add(fixture.player, 40), "The two independent balances are funded explicitly by the fixture");
            boolean installed = ModList.get().isLoaded("slrdungeons");
            helper.assertTrue(!Boolean.getBoolean("huntersgates.fullPackRuntime") || installed,
                    "The required full-pack fixture must include the actual private System-shop backend");
            if (installed) {
                var backend = Class.forName("fr.saruki.slrdungeons.economy.HunterGold");
                var debit = backend.getMethod("debit", ServerPlayer.class, long.class);
                helper.assertTrue((boolean) debit.invoke(null, fixture.player, 19L)
                        && fixture.state().golds == PRIVATE_GOLD - 19 && WorldCredits.balance(fixture.player) == 40,
                        "The actual native private System-shop debit consumes only System Gold");
                helper.assertTrue(!(boolean) debit.invoke(null, fixture.player, 1_000_000L)
                        && fixture.state().golds == PRIVATE_GOLD - 19 && WorldCredits.balance(fixture.player) == 40,
                        "An unaffordable private purchase cannot substitute world Credits");
            } else helper.assertTrue(fixture.state().golds == PRIVATE_GOLD && WorldCredits.balance(fixture.player) == 40,
                    "The explicitly minimal runtime keeps separate balances without inventing an optional System shop");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void nativePayoutFailureKeepsClaimAndSuccessfulReceiptCannotReplay(GameTestHelper helper) {
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().golds = PRIVATE_GOLD; var player = fixture.player;
            helper.assertTrue(WorldCredits.add(player, 1), "Fixture has one Credit");
            var failed = new CreditsLedger.Receipt("guild_disband:" + UUID.randomUUID(), player.getUUID(), WorldCredits.MAX_BALANCE, "Test native liability", false);
            helper.assertTrue(!WorldCredits.receiveNativePayout(player, failed) && WorldCredits.balance(player) == 1,
                    "An unexpectedly rejected committed payout remains a claim rather than disappearing");
            var checkpoint = WorldCredits.data(player.server).save(new CompoundTag(), helper.getLevel().registryAccess());
            var restored = WorldCreditsSavedData.load(checkpoint, helper.getLevel().registryAccess());
            helper.assertTrue(restored.ledger().receipt(failed.id()).equals(failed), "The rejected payout retains its exact owner, amount and pending state");
            var accepted = new CreditsLedger.Receipt("ranker_bonus:" + UUID.randomUUID(), player.getUUID(), 7, "Test signing payout", false);
            helper.assertTrue(WorldCredits.canReceiveNativePayout(player, accepted) && WorldCredits.receiveNativePayout(player, accepted)
                    && WorldCredits.receiveNativePayout(player, accepted) && WorldCredits.balance(player) == 8,
                    "A native payout receipt applies once and remains replay-protected");
            helper.assertTrue(fixture.state().golds == PRIVATE_GOLD, "Neither pending nor settled Credits consume System Gold");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void ambiguousLegacyPermitRefundIsPreservedAndTaggedCreditsRefundSettlesOnce(GameTestHelper helper) throws Exception {
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().golds = PRIVATE_GOLD;
            if (ModList.get().isLoaded("hunter_society")) {
                var nativeType = Class.forName("com.nexshey.huntersociety.gate.GateEntryManager");
                var settle = nativeType.getDeclaredMethod("settlePendingSoloPermit", ServerPlayer.class, CompoundTag.class, boolean.class); settle.setAccessible(true);
                var legacy = new CompoundTag(); legacy.putBoolean("hs_active_gate_permit_refund_pending", true); legacy.putLong("hs_active_gate_permit_cost", 7);
                var original = legacy.copy();
                helper.assertTrue(!(boolean) settle.invoke(null, fixture.player, legacy, false) && legacy.equals(original)
                        && WorldCredits.balance(fixture.player) == 0, "An untagged old Gold-funded refund stays intact for explicit migration");
                legacy.putString(WorldCredits.PERMIT_UNIT_TAG, WorldCredits.UNIT);
                helper.assertTrue((boolean) settle.invoke(null, fixture.player, legacy, false)
                        && (boolean) settle.invoke(null, fixture.player, legacy, false) && WorldCredits.balance(fixture.player) == 7
                        && !legacy.contains(WorldCredits.PERMIT_UNIT_TAG),
                        "A known Credits liability refunds once through the native settlement boundary");
            } else helper.assertTrue(WorldCredits.available(fixture.player) && WorldCredits.balance(fixture.player) == 0,
                    "No Society permit liability is invented when the optional owner is absent");
            helper.assertTrue(fixture.state().golds == PRIVATE_GOLD, "Pending world refunds never infer a conversion from private Gold");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void nativeDisbandRetainsTreasuryUntilItsCreditsPayoutCanFit(GameTestHelper helper) {
        if (ModList.get().isLoaded("hunter_society")) SocietyCases.disband(helper);
        else assertStandalone(helper);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void nativeSigningOfferRemainsOpenWhenItsCreditsBonusCannotFit(GameTestHelper helper) {
        if (ModList.get().isLoaded("hunter_society")) SocietyCases.signingBonus(helper);
        else assertStandalone(helper);
        helper.succeed();
    }
    private static void assertStandalone(GameTestHelper helper) {
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().golds = PRIVATE_GOLD;
            helper.assertTrue(WorldCredits.add(fixture.player, 9) && WorldCredits.spend(fixture.player, 2)
                    && WorldCredits.balance(fixture.player) == 7 && fixture.state().golds == PRIVATE_GOLD,
                    "Missing native guild/offer classes cannot disable or substitute the standalone Credits wallet");
        }
    }
    /** Optional classes are resolved only after the actual runtime-presence check. */
    private static final class SocietyCases {
        static void disband(GameTestHelper helper) {
            try (var fixture = TestHunters.unawakened(helper)) {
                fixture.state().golds = PRIVATE_GOLD; var player = fixture.player;
                var data = com.nexshey.huntersociety.data.HunterSocietySavedData.get(player.server.overworld());
                var guilds = net.solocraft.guild.GuildSavedData.get(player.server.overworld());
                var guild = guilds.createGuild("Credits treasury " + UUID.randomUUID().toString().substring(0, 6), player.getUUID(), "Credits fixture owner");
                var profile = data.getOrCreatePlayerProfile(player.getUUID()); profile.guildId = guild.id;
                profile.role = com.nexshey.huntersociety.data.PlayerGuildRole.OWNER;
                var account = data.getOrCreateGuildEconomyAccount(guild.id); account.treasury = WorldCredits.MAX_BALANCE;
                try {
                    helper.assertTrue(WorldCredits.add(player, 1), "The owner's Credits fixture is explicit");
                    var denied = com.nexshey.huntersociety.guild.PlayerGuildMembership.disbandGuild(player, player.server);
                    helper.assertTrue(!denied.success() && denied.message().contains("Credits account") && guilds.getGuild(guild.id) == guild
                            && account.treasury == WorldCredits.MAX_BALANCE, "The transformed preflight preserves guild and treasury before an overflowing refund");
                    account.treasury = 50;
                    var success = com.nexshey.huntersociety.guild.PlayerGuildMembership.disbandGuild(player, player.server);
                    helper.assertTrue(success.success() && guilds.getGuild(guild.id) == null && WorldCredits.balance(player) == 51,
                            "A receivable treasury is returned through the original disband action exactly once");
                    com.nexshey.huntersociety.guild.PlayerGuildMembership.disbandGuild(player, player.server);
                    helper.assertTrue(WorldCredits.balance(player) == 51 && fixture.state().golds == PRIVATE_GOLD,
                            "Repeating native disband cannot duplicate Credits or consume private Gold");
                } finally { data.removeGuildEconomyAccount(guild.id); guilds.deleteGuild(guild.id); data.allPlayerProfiles().remove(profile); data.setDirty(); guilds.markDirty(); }
            }
        }
        static void signingBonus(GameTestHelper helper) {
            try (var fixture = TestHunters.unawakened(helper)) {
                fixture.state().golds = PRIVATE_GOLD; var player = fixture.player;
                var data = com.nexshey.huntersociety.data.HunterSocietySavedData.get(player.server.overworld());
                var guilds = net.solocraft.guild.GuildSavedData.get(player.server.overworld());
                var guild = guilds.createGuild("Credits offer " + UUID.randomUUID().toString().substring(0, 6), UUID.randomUUID(), "Credits employer");
                var profile = data.getOrCreatePlayerProfile(player.getUUID());
                var offer = new com.nexshey.huntersociety.data.RankerGuildOffer(); offer.guildId = guild.id; offer.guildName = guild.name;
                offer.createdCycle = Math.max(0, data.getSimulationCycle()); offer.expiresCycle = offer.createdCycle + 10;
                offer.signingBonus = WorldCredits.MAX_BALANCE; profile.addRankerOffer(offer);
                try {
                    helper.assertTrue(WorldCredits.add(player, 1), "The applicant's Credits fixture is explicit");
                    String result = com.nexshey.huntersociety.ranker.RankerCareerManager.acceptOffer(player, offer.id.toString());
                    helper.assertTrue(result.contains("Credits account") && offer.open(offer.createdCycle) && profile.guildId == null
                            && WorldCredits.balance(player) == 1 && fixture.state().golds == PRIVATE_GOLD,
                            "The native signing-bonus preflight keeps an unpayable offer open before joining or consuming the claim");
                } finally { guilds.deleteGuild(guild.id); data.allPlayerProfiles().remove(profile); data.setDirty(); guilds.markDirty(); }
            }
        }
    }
}
