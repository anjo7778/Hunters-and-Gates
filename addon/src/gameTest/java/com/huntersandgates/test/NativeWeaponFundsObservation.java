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
import net.solocraft.network.SololevelingModVariables;

/** Bounded, read-only evidence for all original paid melee cases.
 * No wallet, payment, profile, body, service state, native clock or assertion
 * is changed here. Native systems continue to run during the original bound. */
final class NativeWeaponFundsObservation implements AutoCloseable {
    private static final int MAX_SNAPSHOTS = 32;
    private static final int MAX_PAYABLES = 16;
    private final NativeSocietyCommerceGameTests.Fixture fixture;
    private final TestHunters seller;
    private final SocietyHunterProfile profile;
    private final String item;
    private final String role;
    private final boolean enabled;
    private final NativeWeaponFundsFields fields;
    private final AutoCloseable marketListener;
    private final NativeWeaponSalaryAudit salaryAudit = new NativeWeaponSalaryAudit();
    private Map<String, Object> originalSalePayments;
    private TestHunters tradeSupplier;
    private SocietyHunterProfile tradeCounterparty;
    private CommerceState.Lot tradeStock;
    private HunterEntity body;
    private UUID lot;
    private CommerceState selected;
    private Map<String, Object> previousMoney;
    private long previousTick;
    private long previousCycle;
    private Map<String, Object> previousEconomics;
    private long nativeStarted = -1;
    private boolean firstChange;
    private boolean unavailable;
    private int snapshots;
    private boolean closed;

    NativeWeaponFundsObservation(NativeSocietyCommerceGameTests.Fixture fixture, TestHunters seller,
                                SocietyHunterProfile profile, String item, String role) {
        this.fixture = fixture;
        this.seller = seller;
        this.profile = profile;
        this.item = item;
        this.role = role;
        this.enabled = (item.equals("argentite_mace") || item.equals("primordium_worldsplitter")) && role.equals("Tanker");
        this.fields = new NativeWeaponFundsFields(item + ":" + role,
                line -> com.mojang.logging.LogUtils.getLogger().info("{}", line));
        this.selected = fixture.state;
        var listener = NativeWeaponFundsEvents.listen(fixture.server, profile, this::nativeMarketDaily);
        this.marketListener = listener;
        if (!listener.active()) {
            salaryAudit.invalidate();
            fields.emit("market_listener_unavailable", Map.of("availability", listener.availability));
        }
    }

    void lot(UUID identity) { lot = identity; }
    void body(HunterEntity entity) { body = entity; }

    void beginNativeTicks(long started) {
        nativeStarted = started;
        var currentPayments = payments(fixture.state);
        if (originalSalePayments == null) originalSalePayments = currentPayments;
        boolean sealed = salaryAudit.seal(seller.state().golds, profile.marketGold);
        if (!originalSalePayments.equals(currentPayments) || !originalSaleFunded(currentPayments) || !sealed)
            salaryAudit.invalidate();
        previousMoney = null;
        observe("native_ticks_begin", fixture.state);
    }

    /** Observe the existing Tanker spear's one finite trade; never change any native funds. */
    void beginIndependentResale(TestHunters supplier) {
        if (nativeStarted >= 0 || tradeSupplier != null || supplier == null || supplier.player == seller.player
                || !item.equals("argentite_spear") || !role.equals("Tanker")) { salaryAudit.invalidate(); return; }
        tradeSupplier = supplier;
        originalSalePayments = payments(fixture.state);
        if (!originalSaleFunded(originalSalePayments)) { salaryAudit.invalidate(); return; }
        salaryAudit.beginTrade(tradeSnapshot());
        compact("funded_setup_trade_begin", Map.of("supplier_native_gold", supplier.state().golds));
    }

    /** Called before the actual counterparty purchase, after the original one-Gold stock purchase. */
    void quoteIndependentResale(SocietyHunterProfile counterparty, CommerceState.Lot stock) {
        if (nativeStarted >= 0 || tradeSupplier == null || tradeCounterparty != null || counterparty == null
                || stock == null || fixture.state.lot(stock.id) != stock
                || !stock.owner.equals(CommerceState.Owner.hunter(profile.hunterId))
                || stock.status != CommerceState.LotStatus.FIXED_PRICE
                || !java.util.Objects.equals(originalSalePayments, payments(fixture.state))) {
            salaryAudit.invalidate(); return;
        }
        tradeCounterparty = counterparty;
        tradeStock = stock;
        // This is the original fixture's literal purchase input, paired with
        // the native listing's actual reserve before any counterparty debit.
        salaryAudit.fundTrade(tradeSnapshot(), 1, stock.reserve);
        compact("funded_setup_trade_quote", Map.of("stock_purchase_cost", 1L, "native_resale_quote", stock.reserve,
                "counterparty_before_gold", counterparty.marketGold, "supplier_native_gold", tradeSupplier.state().golds,
                "resale_lot", stock.id.toString()));
    }

    void finishIndependentResale() {
        if (nativeStarted >= 0 || tradeCounterparty == null || tradeStock == null
                || !java.util.Objects.equals(originalSalePayments, payments(fixture.state))) {
            salaryAudit.invalidate(); return;
        }
        salaryAudit.finishTrade(tradeSnapshot());
        compact("funded_setup_trade_finished", Map.of("stock_purchase_cost", salaryAudit.stockCost(),
                "native_resale_proceeds", salaryAudit.resaleProceeds(), "counterparty_after_gold", tradeCounterparty.marketGold,
                "supplier_native_gold", tradeSupplier.state().golds, "resale_lot", tradeStock.id.toString()));
    }

    private NativeWeaponSalaryAudit.TradeSnapshot tradeSnapshot() {
        var services = fixture.carrier.hg$getServices();
        var live = services == null ? null : services.commerce();
        long cycle = fixture.data.getSimulationCycle();
        boolean canonical = live == fixture.state && fixture.data.getHunterProfile(profile.hunterId) == profile
                && (tradeCounterparty == null || fixture.data.getHunterProfile(tradeCounterparty.hunterId) == tradeCounterparty)
                && (tradeStock == null || fixture.state.lot(tradeStock.id) == tradeStock);
        var sale = new NativeWeaponSalaryAudit.Snapshot(fixture.helper.getLevel().getGameTime(), cycle, cycle,
                canonical, profile.marketGold, profile.dailySalary, seller.state().golds, live, economics(), payments(live));
        return new NativeWeaponSalaryAudit.TradeSnapshot(sale, fixture.server.overworld().getGameTime(), profile,
                tradeSupplier.player, tradeSupplier.state().golds, tradeCounterparty,
                tradeCounterparty == null ? 0 : tradeCounterparty.marketGold, tradeStock,
                payable(live, CommerceState.Owner.player(tradeSupplier.player.getUUID())),
                payable(live, CommerceState.Owner.hunter(profile.hunterId)));
    }

    private static NativeWeaponSalaryAudit.Payable payable(CommerceState state, CommerceState.Owner owner) {
        if (state == null) return new NativeWeaponSalaryAudit.Payable(-1, -1);
        long count = 0, amount = 0;
        for (var payment : state.payments()) if (payment.owner.equals(owner)) {
            count++;
            amount = Math.addExact(amount, payment.amount);
        }
        return new NativeWeaponSalaryAudit.Payable(count, amount);
    }

    private static boolean originalSaleFunded(Map<String, Object> payments) {
        return Boolean.TRUE.equals(payments.get("state_present"))
                && Integer.valueOf(1).equals(payments.get("matching_count")) && "20".equals(payments.get("total_amount"))
                && Boolean.FALSE.equals(payments.get("truncated"));
    }

    void tick() {
        if (closed || firstChange || unavailable) return;
        try {
            var current = money(selected);
            if (previousMoney != null && !previousMoney.equals(current))
                recordFirstChange("native_tick", selected, current);
            previousMoney = current;
            previousTick = fixture.helper.getLevel().getGameTime();
            previousCycle = fixture.data.getSimulationCycle();
            previousEconomics = economics();
        } catch (RuntimeException failure) {
            unavailable("native_tick", failure);
        }
    }

    void observe(String stage, CommerceState state) { observe(stage, state, Map.of()); }

    void observe(String stage, CommerceState state, Map<String, Object> detail) {
        if (closed || unavailable) return;
        selected = state;
        try {
            var current = money(state);
            if (nativeStarted >= 0 && !firstChange && previousMoney != null && !previousMoney.equals(current))
                recordFirstChange(stage, state, current);
            emit(stage, state, current, detail);
            previousMoney = current;
            previousTick = fixture.helper.getLevel().getGameTime();
            previousCycle = fixture.data.getSimulationCycle();
            previousEconomics = economics();
        } catch (RuntimeException failure) {
            unavailable(stage, failure);
        }
    }

    void failed(Throwable failure) {
        String message = failure == null ? "unavailable" : String.valueOf(failure.getMessage());
        String type = failure == null ? "unavailable" : failure.getClass().getName();
        compact("original_assertion_failure", Map.of("failure_class", type,
                "failure_message", message.substring(0, Math.min(512, message.length()))));
        observe("original_assertion_failure", selected, Map.of("failure_class", type,
                "failure_message", message.substring(0, Math.min(512, message.length()))));
    }

    private void recordFirstChange(String stage, CommerceState state, Map<String, Object> current) {
        firstChange = true;
        // The ordinary final proceeds claim is still fully traced by the two
        // original controls. Compact evidence covers actual decision-tick
        // changes and changed buyer funds in every paid-weapon case.
        if (stage.equals("native_tick") || !java.util.Objects.equals(previousMoney.get("fixture_profile_gold"),
                current.get("fixture_profile_gold"))) {
            var detail = new LinkedHashMap<String, Object>();
            detail.put("observed_at_stage", stage);
            detail.put("previous_server_tick", previousTick);
            detail.put("previous_native_cycle", previousCycle);
            previousMoney.forEach((key, value) -> detail.put("previous_" + key, value));
            if (previousEconomics != null) detail.put("previous_native_economics", previousEconomics);
            compact("first_wallet_or_payment_change", detail);
        }
        emit("first_wallet_or_payment_change", state, current, Map.of(
                "observed_at_stage", stage, "previous_server_tick", previousTick, "previous_money", previousMoney));
    }

    private Map<String, Object> money(CommerceState state) {
        var result = new LinkedHashMap<String, Object>();
        var nativeState = seller.player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElse(null);
        result.put("seller_native_state_present", nativeState != null);
        if (nativeState != null) {
            double nativeGold = nativeState.golds;
            result.put("seller_native_gold", Double.toString(nativeGold));
            result.put("seller_native_gold_hex", Double.toHexString(nativeGold));
        }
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
        if (!enabled || snapshots >= MAX_SNAPSHOTS) return;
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
        result.put("native_economics", economics());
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
    }

    private void unavailable(String stage, RuntimeException failure) {
        unavailable = true;
        com.mojang.logging.LogUtils.getLogger().warn("HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE stage={} type={}",
                stage, failure.getClass().getName());
    }

    private Map<String, Object> economics() {
        var result = new LinkedHashMap<String, Object>();
        result.put("daily_salary", profile.dailySalary);
        result.put("market_value", profile.marketValue);
        result.put("economy_version", profile.economyVersion);
        result.put("market_purchases", profile.marketPurchases);
        result.put("market_sales", profile.marketSales);
        result.put("affiliation", String.valueOf(profile.affiliationStatus));
        result.put("guild", String.valueOf(profile.slrGuildId));
        result.put("salary_customized", profile.contractSalaryCustomized);
        result.put("rank", profile.rank);
        result.put("level", profile.level);
        result.put("potential", profile.potential);
        return Map.copyOf(result);
    }

    private void nativeMarketDaily(boolean entering, long cycle) {
        if (closed) return;
        if (nativeStarted >= 0) {
            try {
                var services = fixture.carrier.hg$getServices();
                var live = services == null ? null : services.commerce();
                var observedPayments = payments(live);
                if (!java.util.Objects.equals(originalSalePayments, observedPayments)) salaryAudit.invalidate();
                salaryAudit.observe(entering, new NativeWeaponSalaryAudit.Snapshot(
                        fixture.helper.getLevel().getGameTime(), fixture.data.getSimulationCycle(), cycle,
                        fixture.data.getHunterProfile(profile.hunterId) == profile, profile.marketGold,
                        profile.dailySalary, seller.state().golds, live, economics(), observedPayments));
            } catch (RuntimeException failure) {
                salaryAudit.invalidate();
            }
        }
        compact(entering ? "actual_native_market_daily_enter" : "actual_native_market_daily_return",
                Map.of("native_method_cycle_argument", cycle));
    }

    boolean readyForOriginalClaim(CommerceState state) {
        var services = fixture.carrier.hg$getServices();
        return services != null && services.commerce() == state
                && fixture.data.getHunterProfile(profile.hunterId) == profile
                && originalSalePayments != null && originalSalePayments.equals(payments(state))
                && salaryAudit.readyForClaim(seller.state().golds, profile.marketGold);
    }

    boolean conservesOriginalSale(CommerceState state) {
        var services = fixture.carrier.hg$getServices();
        var remaining = payments(state);
        return services != null && services.commerce() == state
                && fixture.data.getHunterProfile(profile.hunterId) == profile
                && Integer.valueOf(0).equals(remaining.get("matching_count"))
                && "0".equals(remaining.get("total_amount"))
                && salaryAudit.conserves(seller.state().golds, profile.marketGold);
    }

    long observedSalaryCredits() { return salaryAudit.credits(); }
    long observedStockCost() { return salaryAudit.stockCost(); }
    long observedResaleProceeds() { return salaryAudit.resaleProceeds(); }

    private void compact(String stage, Map<String, Object> detail) {
        if (closed) return;
        if (!fields.accepts(stage)) { fields.omitted(); return; }
        try {
            var result = new LinkedHashMap<String, Object>();
            var canonical = fixture.data.getHunterProfile(profile.hunterId);
            var services = fixture.carrier.hg$getServices();
            result.put("server_tick", fixture.helper.getLevel().getGameTime());
            result.put("native_cycle", fixture.data.getSimulationCycle());
            result.put("native_started", nativeStarted);
            result.put("profile_id", profile.hunterId.toString());
            result.put("original_profile_identity", Integer.toUnsignedString(System.identityHashCode(profile)));
            result.put("canonical_profile_is_original", canonical == profile);
            result.put("seller_id", seller.player.getUUID().toString());
            result.put("original_data_identity", Integer.toUnsignedString(System.identityHashCode(fixture.data)));
            result.put("original_state_identity", Integer.toUnsignedString(System.identityHashCode(fixture.state)));
            result.put("selected_state_identity", Integer.toUnsignedString(System.identityHashCode(selected)));
            result.put("live_state_is_selected", services != null && services.commerce() == selected);
            result.put("original_lot", String.valueOf(lot));
            result.put("native_economics", economics());
            result.putAll(money(selected));
            result.putAll(detail);
            fields.emit(stage, result);
        } catch (RuntimeException failure) {
            var unavailableDetail = new LinkedHashMap<String, Object>(detail);
            unavailableDetail.put("observation_read_failure", failure.getClass().getName());
            fields.emit(stage, unavailableDetail);
        }
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        try { marketListener.close(); }
        catch (Exception ignored) { /* No observation may change cleanup. */ }
    }
}
