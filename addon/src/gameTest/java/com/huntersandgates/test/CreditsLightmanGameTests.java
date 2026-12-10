package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.huntersandgates.currency.CreditsLedger;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.currency.WorldCurrencyConfig;
import com.huntersandgates.currency.compat.LightmanCredits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The absent profile remains safe; only the explicit LC profile can emit an LC authority witness. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CreditsLightmanGameTests {
    private CreditsLightmanGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void optionalCurrencyProfileAttestsActualBankAuthority(GameTestHelper helper) {
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().golds = 7319.25;
            if (profile(helper)) Native.attest(helper, fixture);
            else {
                helper.assertTrue(!LightmanCredits.available(fixture.player)
                        && LightmanCredits.balance(fixture.player) == 0
                        && !LightmanCredits.add(fixture.player, 0)
                        && !LightmanCredits.spend(fixture.player, 0),
                        "An absent optional bank must fail closed without linking or granting funds");
            }
            helper.assertTrue(fixture.state().golds == 7319.25, "Currency discovery must preserve private System Gold");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void physicalCoinsDoNotBecomeASpendableBankMirror(GameTestHelper helper) {
        if (profile(helper)) {
            try (var fixture = TestHunters.unawakened(helper)) {
                fixture.state().golds = 7319.25;
                Native.bankOnly(helper, fixture);
                helper.assertTrue(fixture.state().golds == 7319.25, "Physical and bank Credits cannot consume System Gold");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeRepresentabilityAndWholePriceAreRequiredBeforeMutation(GameTestHelper helper) {
        if (profile(helper)) {
            try (var fixture = TestHunters.unawakened(helper)) {
                fixture.state().golds = 7319.25;
                Native.bounds(helper, fixture.player);
                helper.assertTrue(fixture.state().golds == 7319.25, "Rejected Credits amounts cannot touch System Gold");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeBankSaveRoundTripAndDirtyCallbacksPreserveFunds(GameTestHelper helper) {
        if (profile(helper)) Native.persistence(helper);
        helper.succeed();
    }

    private static boolean profile(GameTestHelper helper) {
        boolean requested = Boolean.getBoolean("huntersgates.currencyRuntime");
        boolean loaded = ModList.get().isLoaded(LightmanCredits.MOD_ID);
        helper.assertTrue(requested == loaded, "The explicit currencyRuntime profile must match the actual optional mod presence");
        if (requested) {
            helper.assertTrue(ModList.get().getModContainerById(LightmanCredits.MOD_ID).orElseThrow()
                            .getModInfo().getVersion().toString().equals(LightmanCredits.VERSION),
                    "Currency runtime must load the exact pinned version");
            helper.assertTrue(WorldCurrencyConfig.selected() == CreditsLedger.Backend.LIGHTMANS_CURRENCY
                            && WorldCredits.data(helper.getLevel().getServer()).ledger().backend() == CreditsLedger.Backend.LIGHTMANS_CURRENCY,
                    "The configured and persisted world must both select the native LC personal bank");
        }
        return requested;
    }

    /** Keeping optional types here also exercises the real absent-mod linkage boundary. */
    private static final class Native {
        private static io.github.lightman314.lightmanscurrency.api.money.value.MoneyValue value(long amount) {
            return io.github.lightman314.lightmanscurrency.api.money.value.builtin.CoinValue.fromNumber(LightmanCredits.CHAIN, amount);
        }

        private static io.github.lightman314.lightmanscurrency.api.money.bank.IBankAccount account(ServerPlayer player) {
            return io.github.lightman314.lightmanscurrency.api.money.bank.reference.builtin.PlayerBankReference.of(player.getUUID()).get();
        }

        private static long balance(io.github.lightman314.lightmanscurrency.api.money.bank.IBankAccount bank) {
            return bank.getMoneyStorage().valueOf(value(1).getUniqueName()).getCoreValue();
        }

        private static void checkFixture(GameTestHelper helper) {
            var common = io.github.lightman314.lightmanscurrency.LCConfig.COMMON;
            var server = io.github.lightman314.lightmanscurrency.LCConfig.SERVER;
            helper.assertTrue(!common.canCraftCoinMint.get() && !common.coinMintCanMint.get() && !common.coinMintCanMelt.get()
                            && !common.enableEntityDrops.get() && !common.allowSpawnerEntityDrops.get()
                            && !common.allowFakePlayerCoinDrops.get() && !common.enableChestLoot.get()
                            && !common.chocolateEventCoins.get() && !common.eventStartingRewards.get()
                            && !common.eventLootReplacements.get() && !common.piglinsBarterCoins.get()
                            && !common.addCustomWanderingTrades.get() && !common.addBankerVillager.get()
                            && !common.addCashierVillager.get() && !common.changeVanillaTrades.get()
                            && !common.changeModdedTrades.get() && !common.changeWanderingTrades.get()
                            && !common.compatImpactor.get() && server.bankAccountInterestRate.get() == 0.0
                            && !server.bankAccountForceInterest.get(),
                    "The disposable native configuration must disable minting, drops, event gifts, external trades and interest");
            helper.assertTrue(value(37).getString().equals("37 Credits"),
                    "The actual native coin chain must display numeric Credits with one copper base unit per Credit");
        }

        private static void attest(GameTestHelper helper, TestHunters fixture) {
            checkFixture(helper);
            var player = fixture.player;
            helper.assertTrue(WorldCredits.available(player) && WorldCredits.balance(player) == 0,
                    "A newly resolved native personal bank must start at zero");
            var treasury = new io.github.lightman314.lightmanscurrency.common.bank.BankAccount();
            // Explicit finite test setup; production payments debit their real business/service counterparty.
            treasury.depositMoney(value(200));
            long totalBefore = balance(treasury) + WorldCredits.balance(player);
            var funding = treasury.withdrawMoney(value(100));
            helper.assertTrue(funding.getCoreValue() == 100 && WorldCredits.add(player, funding.getCoreValue()),
                    "An actual native treasury withdrawal must fund the player deposit");
            long before = WorldCredits.balance(player);
            long counterpartyBefore = balance(treasury);
            helper.assertTrue(WorldCredits.canSpend(player, 37) && WorldCredits.spend(player, 37),
                    "The whole price must debit the player's actual native bank");
            treasury.depositMoney(value(37));
            long after = WorldCredits.balance(player);
            long counterpartyAfter = balance(treasury);
            helper.assertTrue(before == 100 && after == 63 && balance(account(player)) == after
                            && counterpartyBefore == 100 && counterpartyAfter == 137
                            && after + counterpartyAfter == totalBefore && totalBefore == 200,
                    "Native bank authority and the finite counterparty must conserve every Credit");
            helper.assertTrue(WorldCredits.data(player.getServer()).ledger().accounts().isEmpty(),
                    "The selected LC backend must have no spendable built-in balance mirror");
            helper.assertTrue(fixture.state().golds == 7319.25, "Real currency payments must leave private System Gold untouched");
            try {
                var artifact = ModList.get().getModFileById(LightmanCredits.MOD_ID).getFile().getFilePath();
                var digest = MessageDigest.getInstance("SHA-256");
                try (var stream = Files.newInputStream(artifact)) {
                    byte[] buffer = new byte[64 * 1024]; int count;
                    while ((count = stream.read(buffer)) != -1) digest.update(buffer, 0, count);
                }
                var report = new JsonObject();
                report.addProperty("schema", 1);
                report.addProperty("currency_runtime", true);
                report.addProperty("currency_tests_only", Boolean.getBoolean("huntersgates.currencyTestsOnly"));
                report.addProperty("phase4_currency_tests", Boolean.getBoolean("huntersgates.phase4CurrencyTests"));
                report.addProperty("phase4_city_loaded", ModList.get().isLoaded("lostcities"));
                report.addProperty("phase4_society_loaded", ModList.get().isLoaded("hunter_society"));
                var transport = new com.google.gson.JsonArray();
                for (String id : java.util.List.of("automobility", "mtr", "simpleplanes"))
                    if (ModList.get().isLoaded(id)) transport.add(id);
                report.add("phase4_transport_loaded", transport);
                report.addProperty("source_commit", System.getProperty("huntersgates.sourceCommit",
                        Optional.ofNullable(System.getenv("GITHUB_SHA")).orElse("local")));
                report.addProperty("backend", "lightmanscurrency");
                report.addProperty("modId", LightmanCredits.MOD_ID);
                report.addProperty("modVersion", LightmanCredits.VERSION);
                report.addProperty("filename", artifact.getFileName().toString());
                report.addProperty("sha256", HexFormat.of().formatHex(digest.digest()));
                report.addProperty("accountAuthority", "personal_bank");
                report.addProperty("unit", "Credits");
                report.addProperty("chain", LightmanCredits.CHAIN);
                report.addProperty("creditsPerBaseUnit", value(1).getCoreValue());
                report.addProperty("systemGoldBefore", 7319.25);
                report.addProperty("systemGoldAfter", fixture.state().golds);
                report.addProperty("systemGoldUnchanged", fixture.state().golds == 7319.25);
                report.addProperty("automaticIssuanceDisabled", true);
                report.addProperty("builtInMirrorAccounts", WorldCredits.data(player.getServer()).ledger().accounts().size());
                report.addProperty("before", before);
                report.addProperty("spent", before - after);
                report.addProperty("after", after);
                report.addProperty("nativeBankAfter", balance(account(player)));
                report.addProperty("counterpartyBefore", counterpartyBefore);
                report.addProperty("counterpartyAfter", counterpartyAfter);
                report.addProperty("totalBefore", totalBefore);
                report.addProperty("totalAfter", after + counterpartyAfter);
                report.addProperty("total", after + counterpartyAfter);
                Files.writeString(Path.of("currency-runtime.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report));
            } catch (java.io.IOException | java.security.NoSuchAlgorithmException failure) {
                helper.assertTrue(false, "The native currency runtime attestation must be written: " + failure.getMessage());
            }
        }

        private static void bankOnly(GameTestHelper helper, TestHunters fixture) {
            var player = fixture.player;
            var coin = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(LightmanCredits.MOD_ID, "coin_gold"));
            player.getInventory().setItem(0, new ItemStack(coin, 1));
            helper.assertTrue(WorldCredits.balance(player) == 0 && !WorldCredits.spend(player, 1),
                    "A physical coin is not deposited bank money");
            account(player).depositMoney(value(50)); // Finite test setup through the external native authority.
            helper.assertTrue(WorldCredits.balance(player) == 50 && !WorldCredits.spend(player, 51)
                            && balance(account(player)) == 50 && WorldCredits.canSpend(player, 17)
                            && balance(account(player)) == 50 && WorldCredits.spend(player, 17)
                            && balance(account(player)) == 33 && WorldCredits.balance(player) == 33,
                    "Native edits must be visible immediately and failed/simulated payments must not partially debit");
            helper.assertTrue(player.getInventory().getItem(0).is(coin) && player.getInventory().getItem(0).getCount() == 1,
                    "Bank payment must leave physical coins under their original custody");
        }

        private static void bounds(GameTestHelper helper, ServerPlayer player) {
            helper.assertTrue(WorldCredits.available(player) && WorldCredits.add(player, 0) && WorldCredits.spend(player, 0)
                            && !WorldCredits.add(player, -1) && !WorldCredits.spend(player, -1)
                            && !WorldCredits.add(player, WorldCredits.MAX_BALANCE + 1)
                            && !WorldCredits.spend(player, 1) && WorldCredits.balance(player) == 0,
                    "Negative, excessive and unaffordable amounts must fail without creating funds");
            long maximum = LightmanCredits.NATIVE_EXACT_MAXIMUM;
            helper.assertTrue(value(maximum).getCoreValue() == maximum, "The tested native maximum must round-trip exactly");
            account(player).depositMoney(value(maximum)); // Explicit large-balance fixture, not production issuance.
            helper.assertTrue(WorldCredits.balance(player) == maximum && !WorldCredits.canAdd(player, 1)
                            && !WorldCredits.add(player, 1) && !WorldCredits.canAdd(player, WorldCredits.MAX_BALANCE)
                            && balance(account(player)) == maximum && WorldCredits.spend(player, 1)
                            && WorldCredits.canAdd(player, 1) && WorldCredits.add(player, 1)
                            && balance(account(player)) == maximum,
                    "The native integer denomination limit must reject truncation while retaining exact supported payments");
        }

        private static void persistence(GameTestHelper helper) {
            var changes = new java.util.concurrent.atomic.AtomicInteger();
            var bank = new io.github.lightman314.lightmanscurrency.common.bank.BankAccount(changes::incrementAndGet);
            helper.assertTrue(bank.insertMoney(value(500), true).isEmpty() && balance(bank) == 0 && changes.get() == 0,
                    "The actual native insertion simulation must not mutate or mark dirty");
            helper.assertTrue(bank.insertMoney(value(500), false).isEmpty() && balance(bank) == 500 && changes.get() > 0,
                    "Actual native insertion must persist through the dirty callback");
            int dirtyBefore = changes.get();
            helper.assertTrue(bank.withdrawMoney(value(73)).getCoreValue() == 73 && balance(bank) == 427
                            && changes.get() > dirtyBefore,
                    "The exact native withdrawal must update both storage and dirty state");
            var saved = bank.save(helper.getLevel().registryAccess());
            var restored = new io.github.lightman314.lightmanscurrency.common.bank.BankAccount(saved, helper.getLevel().registryAccess());
            helper.assertTrue(balance(restored) == 427 && restored.save(helper.getLevel().registryAccess()).equals(saved),
                    "The real native account NBT format must preserve its Credits and other account data");
        }
    }
}
