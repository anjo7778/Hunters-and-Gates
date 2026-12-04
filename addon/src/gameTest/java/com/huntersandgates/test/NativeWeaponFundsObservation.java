package com.huntersandgates.test;

import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.math.BigInteger;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.solocraft.entity.HunterEntity;

/** Bounded, read-only evidence for each original paid native melee case.
 * No wallet, payment, profile, body, service state, native clock or assertion
 * is changed here. Native systems continue to run during the original bound. */
final class NativeWeaponFundsObservation {
    private static final int MAX_SNAPSHOTS = 32;
    private static final int MAX_PAYABLES = 16;
    private final NativeSocietyCommerceGameTests.Fixture fixture;
    private final TestHunters seller;
    private final SocietyHunterProfile profile;
    private final String item;
    private final String role;
    private final boolean streamLive;
    private final java.util.List<String> buffered = new java.util.ArrayList<>();
    private HunterEntity body;
    private UUID lot;
    private CommerceState selected;
    private Map<String, Object> previousMoney;
    private long previousTick;
    private long nativeStarted = -1;
    private boolean firstChange;
    private boolean unavailable;
    private int snapshots;

    NativeWeaponFundsObservation(NativeSocietyCommerceGameTests.Fixture fixture, TestHunters seller,
                                SocietyHunterProfile profile, String item, String role) {
        this.fixture = fixture;
        this.seller = seller;
        this.profile = profile;
        this.item = item;
        this.role = role;
        // Preserve the original successful control trace. Other matrix cases
        // retain the same finite observations in memory and publish them only
        // on failure, so successful cases cannot crowd a failed case out of
        // the existing bounded CI diagnostic collector.
        this.streamLive = item.equals("argentite_mace") && role.equals("Tanker");
        this.selected = fixture.state;
    }

    void lot(UUID identity) { lot = identity; }
    void body(HunterEntity entity) { body = entity; }

    void beginNativeTicks(long started) {
        nativeStarted = started;
        previousMoney = null;
        observe("native_ticks_begin", fixture.state);
    }

    void tick() {
        if (firstChange || unavailable) return;
        try {
            var current = money(selected);
            if (previousMoney != null && !previousMoney.equals(current))
                recordFirstChange("native_tick", selected, current);
            previousMoney = current;
            previousTick = fixture.helper.getLevel().getGameTime();
        } catch (RuntimeException failure) {
            unavailable("native_tick", failure);
        }
    }

    void observe(String stage, CommerceState state) { observe(stage, state, Map.of()); }

    void observe(String stage, CommerceState state, Map<String, Object> detail) {
        if (unavailable) return;
        selected = state;
        try {
            var current = money(state);
            if (nativeStarted >= 0 && !firstChange && previousMoney != null && !previousMoney.equals(current))
                recordFirstChange(stage, state, current);
            emit(stage, state, current, detail);
            previousMoney = current;
            previousTick = fixture.helper.getLevel().getGameTime();
        } catch (RuntimeException failure) {
            unavailable(stage, failure);
        }
    }

    void failed(Throwable failure) {
        String message = String.valueOf(failure.getMessage());
        observe("original_assertion_failure", selected, Map.of("failure_class", failure.getClass().getName(),
                "failure_message", message.substring(0, Math.min(512, message.length()))));
        try {
            var directory = java.nio.file.Path.of("native-weapon-funds");
            java.nio.file.Files.createDirectories(directory);
            var receipt = Map.of("schema", 1, "scope", "failed_native_melee_payment_observations",
                    "status", "diagnostic_only", "item", item, "role", role,
                    "profile_id", profile.hunterId.toString(), "snapshot_limit", MAX_SNAPSHOTS,
                    "snapshots", buffered.stream().map(value -> com.google.gson.JsonParser.parseString(value)).toList());
            java.nio.file.Files.writeString(directory.resolve(profile.hunterId + ".json"),
                    new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(receipt) + "\n");
        } catch (java.io.IOException | RuntimeException unavailable) {
            unavailable("failure_receipt", new IllegalStateException(unavailable));
        }
        if (!streamLive) {
            for (var snapshot : buffered)
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_WEAPON_FUNDS {}", snapshot);
            buffered.clear();
        }
    }

    private void recordFirstChange(String stage, CommerceState state, Map<String, Object> current) {
        firstChange = true;
        emit("first_wallet_or_payment_change", state, current, Map.of(
                "observed_at_stage", stage, "previous_server_tick", previousTick, "previous_money", previousMoney));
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
        if (snapshots >= MAX_SNAPSHOTS) return;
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
        result.put("fixture_cycle", fixture.cycle);
        result.put("native_last_simulation_tick", fixture.data.getLastSimulationTick());
        result.put("overworld_game_tick", fixture.server.overworld().getGameTime());
        result.put("native_daily_salary", profile.dailySalary);
        result.put("native_market_value", profile.marketValue);
        result.put("native_market_purchases", profile.marketPurchases);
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
        String snapshot = new com.google.gson.Gson().toJson(result);
        buffered.add(snapshot);
        if (streamLive) com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_WEAPON_FUNDS {}", snapshot);
    }

    private void unavailable(String stage, RuntimeException failure) {
        unavailable = true;
        com.mojang.logging.LogUtils.getLogger().warn("HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE stage={} type={}",
                stage, failure.getClass().getName());
    }
}
