package com.huntersandgates.test;

import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.world.level.storage.LevelResource;
import net.solocraft.entity.HunterEntity;

/** Bounded, read-only evidence for the original paid Tanker cases.
 * No wallet, payment, profile, body, service state, native clock or assertion
 * is changed here. Native systems continue to run during the original bound. */
final class NativeWeaponFundsObservation {
    private static final int MAX_SNAPSHOTS = 32;
    private static final int MAX_PAYABLES = 16;
    private static final int MAX_RECEIPT_BYTES = 512 * 1024;
    private final NativeSocietyCommerceGameTests.Fixture fixture;
    private final TestHunters seller;
    private final SocietyHunterProfile profile;
    private final String item;
    private final String role;
    private final boolean enabled;
    private final boolean salaryEnabled;
    private NativeWeaponSalaryObservation.Session salaryWitness;
    private String salaryObservationFailure = "";
    private boolean salaryFinished;
    private HunterEntity body;
    private UUID lot;
    private CommerceState selected;
    private Map<String, Object> previousMoney;
    private Map<String, Object> previousEconomy;
    private long previousTick;
    private long nativeStarted = -1;
    private boolean firstChange;
    private boolean unavailable;
    private int snapshots;
    private final ArrayList<Map<String, Object>> retained = new ArrayList<>();
    private int omittedByCount;
    private int omittedByBytes;
    private boolean retentionUnavailable;
    private Map<String, Object> observerError = Map.of();

    NativeWeaponFundsObservation(NativeSocietyCommerceGameTests.Fixture fixture, TestHunters seller,
                                SocietyHunterProfile profile, String item, String role) {
        this.fixture = fixture;
        this.seller = seller;
        this.profile = profile;
        this.item = item;
        this.role = role;
        this.enabled = (item.equals("argentite_mace") || item.equals("primordium_worldsplitter")
                || item.equals("primordium_heavens_edge")) && role.equals("Tanker");
        this.salaryEnabled = item.equals("primordium_heavens_edge") && role.equals("Tanker");
        this.selected = fixture.state;
        if (salaryEnabled) fixture.helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { finishSalaryWitness(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { finishSalaryWitness(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { finishSalaryWitness(); }
        });
    }

    void lot(UUID identity) { lot = identity; }
    void body(HunterEntity entity) { body = entity; }

    void beginNativeTicks(long started) {
        nativeStarted = started;
        previousMoney = null;
        previousEconomy = null;
        if (salaryEnabled) {
            try {
                if (profile.marketGold != 980 || seller.state().golds != 0.0 || profile.dailySalary != 2466
                        || fixture.data.getHunterProfile(profile.hunterId) != profile)
                    throw new IllegalStateException("Original paid salary observation boundary differs");
                salaryWitness = NativeWeaponSalaryObservation.begin(fixture.server, fixture.data, profile,
                        started, fixture.data.getSimulationCycle());
            } catch (RuntimeException | Error failure) {
                salaryObservationFailure = failure.getClass().getName();
            }
        }
        observe("native_ticks_begin", fixture.state);
    }

    // These predicates are prepared for separate review only. The original
    // compatibility case still uses its unchanged absolute 1000 assertion.
    boolean salaryAccountingApplies() { return salaryEnabled; }

    boolean conservesWithWitnessedSalary() {
        return salaryEnabled && salaryWitness != null && salaryObservationFailure.isEmpty()
                && !unavailable && !retentionUnavailable
                && salaryWitness.verifiesBalances(seller.state().golds, profile.marketGold);
    }

    private void finishSalaryWitness() {
        if (salaryFinished) return;
        salaryFinished = true;
        if (salaryWitness != null) NativeWeaponSalaryObservation.end(salaryWitness);
        retain();
    }

    private Map<String, Object> salaryEvidence() {
        return Map.of("enabled_for_original_case", salaryEnabled,
                "armed", salaryWitness != null, "finished", salaryFinished,
                "observation_failure", salaryObservationFailure,
                "witness", salaryWitness == null ? Map.of() : salaryWitness.evidence());
    }

    void tick() {
        if (!enabled || firstChange || unavailable) return;
        try {
            var current = money(selected);
            if (previousMoney != null && !previousMoney.equals(current))
                recordFirstChange("native_tick", selected, current);
            previousMoney = current;
            previousTick = fixture.helper.getLevel().getGameTime();
            previousEconomy = economy();
        } catch (RuntimeException failure) {
            unavailable("native_tick", failure);
        }
    }

    void observe(String stage, CommerceState state) { observe(stage, state, Map.of()); }

    void observe(String stage, CommerceState state, Map<String, Object> detail) {
        if (!enabled || unavailable) return;
        selected = state;
        try {
            var current = money(state);
            if (nativeStarted >= 0 && !firstChange && previousMoney != null && !previousMoney.equals(current))
                recordFirstChange(stage, state, current);
            emit(stage, state, current, detail);
            previousMoney = current;
            previousTick = fixture.helper.getLevel().getGameTime();
            previousEconomy = economy();
        } catch (RuntimeException failure) {
            unavailable(stage, failure);
        }
    }

    void failed(Throwable failure) {
        String message = String.valueOf(failure.getMessage());
        observe("original_assertion_failure", selected, Map.of("failure_class", failure.getClass().getName(),
                "failure_message", message.substring(0, Math.min(512, message.length()))));
    }

    private void recordFirstChange(String stage, CommerceState state, Map<String, Object> current) {
        firstChange = true;
        emit("first_wallet_or_payment_change", state, current, Map.of(
                "observed_at_stage", stage, "previous_server_tick", previousTick, "previous_money", previousMoney,
                "previous_native_economy", previousEconomy == null ? Map.of() : previousEconomy));
    }

    private Map<String, Object> economy() {
        var result = new LinkedHashMap<String, Object>();
        result.put("native_cycle", fixture.data.getSimulationCycle());
        result.put("last_simulation_tick", fixture.data.getLastSimulationTick());
        result.put("world_age_initialized", fixture.data.isWorldAgeInitialized());
        result.put("fixture_profile", income(profile));
        var canonical = fixture.data.getHunterProfile(profile.hunterId);
        result.put("canonical_profile_present", canonical != null);
        result.put("canonical_profile_is_fixture", canonical == profile);
        if (canonical != null) result.put("canonical_profile", income(canonical));
        return Map.copyOf(result);
    }

    private static Map<String, Object> income(SocietyHunterProfile profile) {
        var result = new LinkedHashMap<String, Object>();
        result.put("market_gold", profile.marketGold);
        result.put("daily_salary", profile.dailySalary);
        result.put("market_value", profile.marketValue);
        result.put("economy_version", profile.economyVersion);
        result.put("market_purchases", profile.marketPurchases);
        result.put("market_sales", profile.marketSales);
        result.put("rank", String.valueOf(profile.rank));
        result.put("level", profile.level);
        result.put("potential", profile.potential);
        result.put("hunter_class", String.valueOf(profile.hunterClass));
        result.put("status", String.valueOf(profile.status));
        result.put("affiliation_status", String.valueOf(profile.affiliationStatus));
        result.put("guild_id", String.valueOf(profile.slrGuildId));
        return Map.copyOf(result);
    }

    private Map<String, Object> money(CommerceState state) {
        var result = new LinkedHashMap<String, Object>();
        double nativeGold = seller.state().golds;
        result.put("seller_native_gold", Double.toString(nativeGold));
        result.put("seller_native_gold_hex", Double.toHexString(nativeGold));
        result.put("fixture_profile_gold", profile.marketGold);
        var canonical = fixture.data.getHunterProfile(profile.hunterId);
        result.put("canonical_profile_present", canonical != null);
        if (canonical != null) result.put("canonical_profile_gold", canonical.marketGold);
        var services = fixture.carrier.hg$getServices();
        result.put("fixture_payables", payments(fixture.state));
        result.put("selected_payables", payments(state));
        result.put("live_payables", payments(services == null ? null : services.commerce()));
        return Map.copyOf(result);
    }

    private Map<String, Object> payments(CommerceState state) {
        if (state == null) return Map.of("state_present", false);
        var owner = CommerceState.Owner.player(seller.player.getUUID());
        var all = state.payments();
        var matching = all.stream().filter(payment -> payment.owner.equals(owner))
                .sorted(Comparator.comparing(payment -> payment.id.toString())).toList();
        BigInteger amount = BigInteger.ZERO;
        for (var payment : matching) amount = amount.add(BigInteger.valueOf(payment.amount));
        return Map.of("state_present", true, "matching_count", matching.size(), "total_amount", amount.toString(),
                "row_limit", MAX_PAYABLES,
                "truncated", matching.size() > MAX_PAYABLES,
                "rows", matching.stream().limit(MAX_PAYABLES).map(payment -> Map.of(
                        "id", payment.id.toString(), "owner_kind", payment.owner.kind().name(),
                        "owner_id", payment.owner.id().toString(), "amount", payment.amount, "reason", payment.reason)).toList());
    }

    private Map<String, Object> state(CommerceState state) {
        if (state == null) return Map.of("present", false);
        var result = new LinkedHashMap<String, Object>();
        result.put("present", true);
        result.put("object_identity", Integer.toUnsignedString(System.identityHashCode(state)));
        result.put("changes", state.changes());
        result.put("pending_cycle", state.toTag().getLong("pending_cycle"));
        result.put("pending_actors", state.pendingActors());
        result.put("payment_count", state.payments().size());
        var owned = lot == null ? null : state.lot(lot);
        result.put("lot_present", owned != null);
        if (owned != null) result.put("lot", Map.of("id", owned.id.toString(), "owner_kind", owned.owner.kind().name(),
                "owner_id", owned.owner.id().toString(), "status", owned.status.name(), "equipped", owned.equipped,
                "stack_empty", owned.stack.isEmpty(), "last_action_cycle", owned.lastActionCycle));
        return Map.copyOf(result);
    }

    private void emit(String stage, CommerceState state, Map<String, Object> current, Map<String, Object> detail) {
        if (snapshots >= MAX_SNAPSHOTS) { omittedByCount++; retain(); return; }
        var result = new LinkedHashMap<String, Object>();
        long tick = fixture.helper.getLevel().getGameTime();
        var services = fixture.carrier.hg$getServices();
        var live = services == null ? null : services.commerce();
        var canonical = fixture.data.getHunterProfile(profile.hunterId);
        result.put("sample", ++snapshots);
        result.put("snapshot_limit", MAX_SNAPSHOTS);
        result.put("stage", stage);
        result.put("item", item);
        result.put("role", role);
        result.put("server_tick", tick);
        result.put("native_observation_start_tick", nativeStarted);
        result.put("native_observation_elapsed_ticks", nativeStarted < 0 ? -1 : tick - nativeStarted);
        result.put("native_cycle", fixture.data.getSimulationCycle());
        result.put("native_economy", economy());
        if (salaryEnabled) result.put("native_salary_instruction", salaryEvidence());
        result.put("fixture_cycle", fixture.cycle);
        result.put("profile_id", profile.hunterId.toString());
        result.put("fixture_profile_identity", Integer.toUnsignedString(System.identityHashCode(profile)));
        result.put("canonical_profile_is_fixture", canonical == profile);
        if (canonical != null) {
            result.put("canonical_profile_identity", Integer.toUnsignedString(System.identityHashCode(canonical)));
            result.put("canonical_profile_id", canonical.hunterId.toString());
            result.put("canonical_profile_status", String.valueOf(canonical.status));
        }
        result.put("seller_id", seller.player.getUUID().toString());
        result.put("seller_is_in_player_list", fixture.server.getPlayerList().getPlayer(seller.player.getUUID()) == seller.player);
        result.put("native_data_identity", Integer.toUnsignedString(System.identityHashCode(fixture.data)));
        result.put("live_services_identity", services == null ? "absent" : Integer.toUnsignedString(System.identityHashCode(services)));
        result.put("live_state_is_selected", live == state);
        result.put("live_state_is_fixture", live == fixture.state);
        result.put("fixture_state", state(fixture.state));
        result.put("selected_state", state(state));
        result.put("live_state", state(live));
        result.put("money", current);
        result.put("detail", detail);
        if (body != null) result.put("native_body", Map.of("id", body.getUUID().toString(), "alive", body.isAlive(),
                "removed", body.isRemoved(), "hand_item", BuiltInRegistries.ITEM.getKey(body.getMainHandItem().getItem()).toString(),
                "hand_count", body.getMainHandItem().getCount(), "hand_wear", body.getMainHandItem().getDamageValue()));
        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_WEAPON_FUNDS {}", new com.google.gson.Gson().toJson(result));
        retained.add(result);
        retain();
    }

    private void retain() {
        if (retentionUnavailable) return;
        try {
            var report = new LinkedHashMap<String, Object>();
            report.put("schema", 1);
            report.put("status", "diagnostic_only");
            report.put("source_commit", String.valueOf(System.getenv("GITHUB_SHA")));
            report.put("scope", "Original staged wallet and native economy observations; no income cause or test acceptance inferred.");
            report.put("item", item);
            report.put("role", role);
            report.put("snapshot_reads_are_not_atomic", true);
            report.put("limits", Map.of("snapshots", MAX_SNAPSHOTS, "payables_per_snapshot", MAX_PAYABLES,
                    "receipt_bytes", MAX_RECEIPT_BYTES));
            report.put("emitted_snapshots", snapshots);
            report.put("snapshots_omitted_by_count", omittedByCount);
            report.put("snapshots_omitted_by_bytes", omittedByBytes);
            report.put("observation_unavailable", unavailable);
            report.put("observer_error", observerError);
            if (salaryEnabled) report.put("native_salary_instruction", salaryEvidence());
            report.put("snapshots", retained);
            var gson = new com.google.gson.Gson();
            byte[] bytes = gson.toJson(report).getBytes(StandardCharsets.UTF_8);
            // Omit whole original rows; retain the earliest and most recent
            // observations whenever they fit. Never rewrite financial values.
            while (bytes.length > MAX_RECEIPT_BYTES && !retained.isEmpty()) {
                retained.remove(retained.size() > 2 ? 1 : 0);
                report.put("snapshots_omitted_by_bytes", ++omittedByBytes);
                bytes = gson.toJson(report).getBytes(StandardCharsets.UTF_8);
            }
            if (bytes.length > MAX_RECEIPT_BYTES) throw new java.io.IOException("Bounded receipt metadata exceeded limit");
            var file = fixture.server.getWorldPath(LevelResource.ROOT)
                    .resolve("weapon-funds-evidence/" + item + "-" + role.toLowerCase(java.util.Locale.ROOT) + ".json");
            Files.createDirectories(file.getParent());
            Files.write(file, bytes);
        } catch (Exception failure) {
            retentionUnavailable = true;
            com.mojang.logging.LogUtils.getLogger().warn("HG_NATIVE_WEAPON_FUNDS_RETENTION_UNAVAILABLE type={}",
                    failure.getClass().getName());
        }
    }

    private void unavailable(String stage, RuntimeException failure) {
        unavailable = true;
        observerError = Map.of("stage", stage, "type", failure.getClass().getName());
        com.mojang.logging.LogUtils.getLogger().warn("HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE stage={} type={}",
                stage, failure.getClass().getName());
        retain();
    }
}
