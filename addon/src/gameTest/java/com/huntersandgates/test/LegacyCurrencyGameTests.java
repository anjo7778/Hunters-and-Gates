package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.huntersandgates.currency.CreditsLedger;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.currency.WorldCreditsSavedData;
import com.huntersandgates.currency.WorldCurrencyConfig;
import com.huntersandgates.currency.compat.LightmanCredits;
import com.huntersandgates.food.compat.NativeFoodCatalog;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual installed-mod witness for the unchanged Phase 4 legacy acceptance profile. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LegacyCurrencyGameTests {
    private LegacyCurrencyGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_legacy_currency", timeoutTicks = 100)
    public static void installingLightmanPreservesTheExistingNativeWalletAndItsFractionalMoney(GameTestHelper helper) throws Exception {
        helper.assertTrue(Boolean.getBoolean("huntersgates.currencyRuntime") && ModList.get().isLoaded(LightmanCredits.MOD_ID)
                        && ModList.get().isLoaded("hunter_society"),
                "This witness requires actual Lightman and Society in the full legacy profile");
        helper.assertTrue(ModList.get().getModContainerById(LightmanCredits.MOD_ID).orElseThrow().getModInfo().getVersion().toString().equals(LightmanCredits.VERSION),
                "The actual installed bank version must match the pinned candidate");
        try (var fixture = TestHunters.unawakened(helper)) {
            fixture.state().golds = 1_000.25;
            NativeBank.fund(fixture.player, 50);
            helper.assertTrue(!WorldCredits.usesCredits(fixture.player) && WorldCredits.legacyActive(fixture.player.server)
                            && WorldCredits.data(fixture.player.server).ledger().backend() == CreditsLedger.Backend.LEGACY,
                    "Installing the external bank cannot automatically replace an unmarked world's native wallet");
            helper.assertTrue(PlayerGuildFunds.balance(fixture.player) == 1_000 && WorldCredits.balance(fixture.player) == 1_000
                            && PlayerGuildFunds.spend(fixture.player, 37) && fixture.state().golds == 963.25
                            && PlayerGuildFunds.add(fixture.player, 11) && fixture.state().golds == 974.25
                            && PlayerGuildFunds.balance(fixture.player) == 974 && WorldCredits.balance(fixture.player) == 974,
                    "Existing Phase 4 payments retain the original native debit, credit and fractional balance");
            helper.assertTrue(LightmanCredits.balance(fixture.player) == 50
                            && WorldCredits.data(fixture.player.server).ledger().accounts().isEmpty(),
                    "The pre-existing optional bank stays separate and no second legacy balance is minted");
            var restored = WorldCreditsSavedData.load(WorldCredits.data(fixture.player.server).save(new CompoundTag(), helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
            helper.assertTrue(restored.healthy() && restored.ledger().backend() == CreditsLedger.Backend.LEGACY && restored.ledger().accounts().isEmpty(),
                    "Native NBT preserves the explicit original-wallet authority without importing Gold");
            var artifact = ModList.get().getModFileById(LightmanCredits.MOD_ID).getFile().getFilePath();
            var digest = MessageDigest.getInstance("SHA-256");
            try (var stream = Files.newInputStream(artifact)) {
                byte[] buffer = new byte[64 * 1024]; int count;
                while ((count = stream.read(buffer)) != -1) digest.update(buffer, 0, count);
            }
            var report = new JsonObject();
            report.addProperty("schema", 1);
            report.addProperty("source_commit", System.getProperty("huntersgates.sourceCommit", Optional.ofNullable(System.getenv("GITHUB_SHA")).orElse("local")));
            report.addProperty("currency_runtime", true);
            report.addProperty("food_runtime", Boolean.getBoolean("huntersgates.foodRuntime"));
            report.add("food_mods", foodArtifacts());
            report.addProperty("backend", "legacy");
            report.addProperty("configuration", WorldCurrencyConfig.BACKEND.get());
            report.addProperty("modId", LightmanCredits.MOD_ID);
            report.addProperty("modVersion", LightmanCredits.VERSION);
            report.addProperty("filename", artifact.getFileName().toString());
            report.addProperty("sha256", HexFormat.of().formatHex(digest.digest()));
            report.addProperty("nativeGoldBefore", 1_000.25);
            report.addProperty("nativeGoldAfterDebit", 963.25);
            report.addProperty("nativeGoldAfterCredit", fixture.state().golds);
            report.addProperty("spent", 37);
            report.addProperty("credited", 11);
            report.addProperty("publicBalance", WorldCredits.balance(fixture.player));
            report.addProperty("nativeBankBefore", 50);
            report.addProperty("nativeBankAfter", LightmanCredits.balance(fixture.player));
            report.addProperty("builtInMirrorAccounts", WorldCredits.data(fixture.player.server).ledger().accounts().size());
            report.addProperty("authorityPersisted", true);
            Files.writeString(Path.of("legacy-currency-runtime.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_legacy_currency", timeoutTicks = 60)
    public static void legacyInvestigationRefundRetainsEscrowUntilTheNativeWalletCanReceiveItExactly(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        helper.assertTrue(WorldCredits.legacyActive(server), "This regression exercises the original native wallet authority");
        var data = HunterSocietySavedData.get(server.overworld());
        var carrier = (SocietyServicesCarrier) (Object) data;
        var prior = carrier.hg$getServices();
        var quarantine = carrier.hg$getQuarantinedServices();
        var services = new SocietyServicesState();
        carrier.hg$setServices(services);
        carrier.hg$setQuarantinedServices(null);
        try (var fixture = TestHunters.unawakened(helper)) {
            var state = services.civic();
            long cycle = Math.max(0, data.getSimulationCycle());
            state.configure(state.revision(), 1, state.law(0));
            var accused = UUID.randomUUID();
            state.observe(accused, false, "Reported refund fixture", 0, "E", CivicState.LicenseStatus.ACTIVE, cycle);
            state.observe(fixture.player.getUUID(), true, "Refund sponsor", 0, "E", CivicState.LicenseStatus.ACTIVE, cycle);
            var caseId = UUID.randomUUID();
            helper.assertTrue(state.report(caseId, accused, 0, CivicState.Offense.THEFT, fixture.player.getUUID(),
                    CivicState.Source.REPORT, cycle), "The refundable bounty belongs to an actual unworked report");
            fixture.state().golds = 1_000.25;
            var funded = CivicService.fundInvestigation(fixture.player, caseId, 25);
            helper.assertTrue(funded.ok() && fixture.state().golds == 975.25,
                    "The original native wallet funds the exact investigation escrow");
            var escrow = state.contracts().bounty(funded.id());
            long changes = state.contracts().changes();
            fixture.state().golds = 9_007_199_254_740_992D;
            var denied = CivicService.refundInvestigation(fixture.player, funded.id());
            helper.assertTrue(!denied.ok() && fixture.state().golds == 9_007_199_254_740_992D
                            && state.contracts().bounty(funded.id()).equals(escrow) && state.contracts().changes() == changes,
                    "A native balance above the original exact-money ceiling cannot consume or round a funded refund");
            fixture.state().golds = 975.25;
            helper.assertTrue(CivicService.refundInvestigation(fixture.player, funded.id()).ok()
                            && fixture.state().golds == 1_000.25
                            && !CivicService.refundInvestigation(fixture.player, funded.id()).ok()
                            && fixture.state().golds == 1_000.25,
                    "The retained escrow returns exactly once after the native wallet has room, including its fractional Gold");
        } finally {
            carrier.hg$setServices(prior);
            carrier.hg$setQuarantinedServices(quarantine);
            data.setDirty();
        }
        helper.succeed();
    }

    private static JsonObject foodArtifacts() throws Exception {
        var mods = new JsonObject();
        for (var entry : NativeFoodCatalog.installed().mods().entrySet()) {
            var observed = new JsonObject();
            observed.addProperty("status", entry.getValue().status().name());
            observed.addProperty("version", entry.getValue().actualVersion());
            if (ModList.get().isLoaded(entry.getKey())) {
                var artifact = ModList.get().getModFileById(entry.getKey()).getFile().getFilePath();
                var digest = MessageDigest.getInstance("SHA-256");
                try (var stream = Files.newInputStream(artifact)) {
                    byte[] buffer = new byte[64 * 1024]; int count;
                    while ((count = stream.read(buffer)) != -1) digest.update(buffer, 0, count);
                }
                observed.addProperty("filename", artifact.getFileName().toString());
                observed.addProperty("sha256", HexFormat.of().formatHex(digest.digest()));
                observed.addProperty("size", Files.size(artifact));
            }
            mods.add(entry.getKey(), observed);
        }
        return mods;
    }

    private static final class NativeBank {
        static void fund(net.minecraft.server.level.ServerPlayer player, long amount) {
            var value = io.github.lightman314.lightmanscurrency.api.money.value.builtin.CoinValue.fromNumber(LightmanCredits.CHAIN, amount);
            io.github.lightman314.lightmanscurrency.api.money.bank.reference.builtin.PlayerBankReference.of(player.getUUID()).get().depositMoney(value);
        }
    }
}
