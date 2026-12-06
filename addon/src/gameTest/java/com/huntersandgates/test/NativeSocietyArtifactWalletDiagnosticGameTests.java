package com.huntersandgates.test;

import com.google.gson.Gson;
import com.huntersandgates.equipment.CatalogArtifactContent;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.market.HunterMarketManager;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import org.slf4j.Logger;

/** Opt-in original-owner observation in a separate disposable native server.
 * Not a normal-suite case or a reproduction of an earlier scheduler history.
 * runDaily affects the whole native market; the process must be discarded after
 * this explicitly selected control, rather than reused for other acceptance. */
@GameTestHolder("huntersgates")
public final class NativeSocietyArtifactWalletDiagnosticGameTests {
    static final String TEST = "huntersgates:artifact_wallet_native_market_control";
    private static final String BATCH = "artifact_wallet_native_market_diagnostic";
    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson JSON = new Gson();

    @GameTestGenerator
    public static Collection<TestFunction> explicitNativeMarketControl() {
        // Require the exact literal identity, not a broad substring/regex or a
        // default full-suite selection. Existing diagnostic filtering then
        // selects this one required generated test in its separate invocation.
        if (!TEST.equals(System.getProperty("huntersgates.gameTestFilter", ""))) return List.of();
        return List.of(new TestFunction(BATCH, TEST, "huntersgates:empty", 100, 0, true,
                NativeSocietyArtifactWalletDiagnosticGameTests::observeOriginalOwner));
    }

    private static void observeOriginalOwner(GameTestHelper helper) {
        try (var fixture = new NativeSocietyCommerceGameTests.Fixture(helper);
                var seller = TestHunters.unawakened(helper)) {
            var buyer = fixture.hunter("Explicit native market observation owner", 1000, "Fighter");
            var minor = CatalogArtifactContent.find("nightglass_charm").orElseThrow();
            var major = CatalogArtifactContent.find("eclipse_lens").orElseThrow();
            var low = fixture.sellToNpc(seller, buyer, new ItemStack(minor.item()));
            var high = fixture.sellToNpc(seller, buyer, new ItemStack(major.item()));
            long originalPaidBalance = buyer.marketGold;
            var observation = new NativeArtifactWalletObservation(fixture, seller, buyer, low, high);
            try (observation) {
                fixture.materialize(buyer);
                var before = Clocks.read(fixture);
                long goldBefore = buyer.marketGold;
                var profileBefore = buyer.save();
                observation.checkpoint("explicit_native_market_control_before");
                LOG.warn("HG_NATIVE_ARTIFACT_WALLET_CONTROL {}", JSON.toJson(Map.of(
                        "stage", "explicit_invocation_begin", "test", TEST,
                        "diagnostic_only", true, "historical_failure_reproduction", false,
                        "owner_method", "HunterMarketManager.runDaily", "method_cycle", before.nativeCycle(),
                        "clocks", before, "buyer_gold", goldBefore)));
                boolean returned = false;
                try {
                    // Exactly one call of the unchanged original owner, using
                    // its current native cycle. No simulation/clock advance.
                    HunterMarketManager.runDaily(fixture.server, before.nativeCycle());
                    returned = true;
                } finally {
                    observation.checkpoint("explicit_native_market_control_after");
                    var profileAfter = buyer.save();
                    var keys = new java.util.TreeSet<>(profileBefore.getAllKeys());
                    keys.addAll(profileAfter.getAllKeys());
                    var changedKeys = keys.stream().filter(key -> !java.util.Objects.equals(
                            profileBefore.get(key), profileAfter.get(key))).toList();
                    profileBefore.remove("marketGold");profileAfter.remove("marketGold");
                    LOG.warn("HG_NATIVE_ARTIFACT_WALLET_CONTROL {}", JSON.toJson(Map.of(
                            "stage", "original_profile_field_changes", "test", TEST,
                            "diagnostic_only", true, "historical_failure_reproduction", false,
                            "changed_keys", changedKeys, "only_gold_changed", profileBefore.equals(profileAfter))));
                    LOG.warn("HG_NATIVE_ARTIFACT_WALLET_CONTROL {}", JSON.toJson(Map.of(
                            "stage", "explicit_invocation_finished", "test", TEST,
                            "diagnostic_only", true, "historical_failure_reproduction", false,
                            "clocks_before", before, "clocks_after", Clocks.read(fixture),
                            "buyer_gold_before", goldBefore, "buyer_gold_after", buyer.marketGold,
                            "owner_returned", returned,
                            "canonical_profile_retained", fixture.data.getHunterProfile(buyer.hunterId) == buyer)));
                }
                helper.assertTrue(before.equals(Clocks.read(fixture)),
                        "The explicit original market call does not advance server/level time, native cycle or simulation deadline");
                helper.assertTrue(fixture.data.getHunterProfile(buyer.hunterId) == buyer,
                        "The original paid buyer remains the canonical native profile");
            }
            // The observer has closed, so its missing-RETURN and cleanup faults
            // are included. The native owner determines the actual outcome;
            // a trade or any unclassified change fails this salary control.
            helper.assertTrue(observation.nativeMarketCalls() == 1
                            && observation.observerFailureCount() == 0,
                    "Exactly one original native market invocation has complete fault-free observation");
            helper.assertTrue(observation.preservesPaidGold(originalPaidBalance)
                            && observation.expectedNativeCredits() == Math.max(20, buyer.dailySalary),
                    "The strict audit recognizes the original native salary from its unchanged context and HEAD inputs: "
                            + "before=" + originalPaidBalance + ", after=" + buyer.marketGold
                            + ", independentlyExpectedCredit=" + observation.expectedNativeCredits()
                            + ", auditHealthy=" + observation.auditHealthy());
        }
        helper.succeed();
    }

    private record Clocks(int serverTick, long levelGameTime, long levelDayTime,
                          long overworldGameTime, long overworldDayTime,
                          long nativeCycle, long lastSimulationTick, boolean worldAgeInitialized) {
        static Clocks read(NativeSocietyCommerceGameTests.Fixture fixture) {
            var level = fixture.helper.getLevel();
            var overworld = fixture.server.overworld();
            return new Clocks(fixture.server.getTickCount(), level.getGameTime(), level.getDayTime(),
                    overworld.getGameTime(), overworld.getDayTime(), fixture.data.getSimulationCycle(),
                    fixture.data.getLastSimulationTick(), fixture.data.isWorldAgeInitialized());
        }
    }

    private NativeSocietyArtifactWalletDiagnosticGameTests() {}
}
