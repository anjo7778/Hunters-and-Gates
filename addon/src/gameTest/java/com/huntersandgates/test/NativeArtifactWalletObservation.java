package com.huntersandgates.test;

import com.google.gson.Gson;
import com.huntersandgates.equipment.CatalogArtifactContent;
import com.huntersandgates.society.commerce.CommerceState;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/** Passive evidence and strict accounting for the original timed artifact case.
 * No wallet, stored item, profile, clock, scheduler or native method is changed. */
final class NativeArtifactWalletObservation implements AutoCloseable {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson JSON = new Gson();
    private static final int MAX_SNAPSHOTS = 192;
    private static final int MAX_FAULT_DETAILS = 16;
    private final NativeSocietyCommerceGameTests.Fixture fixture;
    private final TestHunters seller;
    private final SocietyHunterProfile profile;
    private final CommerceState.Lot low;
    private final CommerceState.Lot high;
    private final CompoundTag originalLow;
    private final CompoundTag originalHigh;
    private final UUID originalProfileId;
    private final UUID originalSellerId;
    private final Object originalServices;
    private final Object originalSellerState;
    private final long originalPrincipal;
    private final NativeArtifactWalletAudit audit;
    private final NativeWeaponFundsEvents.Subscription subscription;
    private final List<String> faults = new ArrayList<>();
    private final long startedTick;
    private int snapshots;
    private int omitted;
    private int failureCount;
    private int nativeCalls;
    private boolean closed;
    private boolean loggingUnavailable;
    private NativeArtifactWalletAudit.Snapshot pending;

    /** Referential comparison without delegating to a mutable owner's equals(). */
    private record Identity(Object value) {
        @Override public boolean equals(Object other) {
            return other instanceof Identity identity && value == identity.value;
        }
        @Override public int hashCode() { return System.identityHashCode(value); }
    }

    /** Deeply copied NBT with no accessor exposing its mutable representation. */
    private static final class FrozenTag {
        private final CompoundTag value;
        FrozenTag(CompoundTag value) { this.value = Objects.requireNonNull(value).copy(); }
        @Override public boolean equals(Object other) {
            return other instanceof FrozenTag tag && value.equals(tag.value);
        }
        @Override public int hashCode() { return value.hashCode(); }
    }

    private record LotSnapshot(Identity original, Identity live, FrozenTag saved,
                               long rawUniqueLastPaid) {}
    private record PaymentSnapshot(Identity original, UUID id, CommerceState.Owner owner,
                                   long amount, String reason) {}
    private record Owners(Identity data, Identity carrier, Identity profile, Identity canonical,
                          Identity services, Identity commerce, Identity fixtureCommerce,
                          Identity seller, Identity sellerState, UUID hunterId, UUID sellerId) {}
    private record PairContext(FrozenTag profile, LotSnapshot low, LotSnapshot high,
                               List<PaymentSnapshot> sellerPayables, long sellerGoldBits,
                               Owners owners) {
        PairContext { sellerPayables = List.copyOf(sellerPayables); }
    }

    NativeArtifactWalletObservation(NativeSocietyCommerceGameTests.Fixture fixture,
            TestHunters seller, SocietyHunterProfile profile,
            CommerceState.Lot low, CommerceState.Lot high) {
        this.fixture = Objects.requireNonNull(fixture);
        this.seller = Objects.requireNonNull(seller);
        this.profile = Objects.requireNonNull(profile);
        this.low = Objects.requireNonNull(low);
        this.high = Objects.requireNonNull(high);
        originalLow = low.stack.copy();
        originalHigh = high.stack.copy();
        originalProfileId = profile.hunterId;
        originalSellerId = seller.player.getUUID();
        originalServices = fixture.carrier.hg$getServices();
        originalSellerState = seller.state();
        originalPrincipal = profile.marketGold;
        audit = new NativeArtifactWalletAudit(originalPrincipal);
        startedTick = fixture.helper.getLevel().getGameTime();
        subscription = NativeWeaponFundsEvents.listen(fixture.server, profile, this::nativeMarketDaily);
        if (!subscription.active()) fault("registration", subscription.availability);
        checkpoint("observation_begin");
    }

    /** A named observation immediately before/after an original operation or wait. */
    void checkpoint(String stage) {
        if (closed) return;
        try {
            // A native callback uses observe(), not this completion checkpoint.
            // Never compare a HEAD wallet with completed-credit accounting while
            // its unchanged native owner has not yet returned.
            if (pending != null) fault(stage, "checkpoint_with_unmatched_native_head");
            else preservesPaidGold(originalPrincipal);
            observe(bounded(stage), -1, Map.of());
        } catch (RuntimeException | LinkageError | AssertionError failure) {
            fault("checkpoint", failure);
        }
    }

    /** Read-only completeness checks for the separately selected native control. */
    int nativeMarketCalls() { return nativeCalls; }
    int observerFailureCount() { return failureCount; }

    long currentGold() { return profile.marketGold; }
    long expectedNativeCredits() { return audit.expectedCredits(); }
    boolean auditHealthy() { return audit.healthy() && pending == null && failureCount == 0 && omitted == 0; }

    /** Also valid after close, until the owning fixture removes its original actors. */
    boolean preservesPaidGold(long originalCapturedWallet) {
        try {
            if (!closed && !subscription.active()) fault("conservation", "listener_unavailable");
            if (pending != null) audit.invalidate();
            return audit.conserves(originalCapturedWallet, currentGold(), canonicalOwners());
        } catch (RuntimeException | LinkageError | AssertionError failure) {
            fault("conservation", failure);
            return false;
        }
    }

    private boolean canonicalOwners() {
        var services = fixture.carrier.hg$getServices();
        return originalProfileId.equals(profile.hunterId)
                && fixture.data.getHunterProfile(originalProfileId) == profile
                && services != null && services == originalServices
                && services.commerce() == fixture.state
                && fixture.state.lot(low.id) == low && fixture.state.lot(high.id) == high
                && fixture.carrier.hg$getQuarantinedServices() == null
                && originalSellerId.equals(seller.player.getUUID()) && seller.state() == originalSellerState;
    }

    private NativeArtifactWalletAudit.Snapshot boundary(long methodCycle) {
        var services = fixture.carrier.hg$getServices();
        var live = Objects.requireNonNull(services, "Original services unavailable").commerce();
        var canonical = fixture.data.getHunterProfile(originalProfileId);
        var sellerState = seller.state();
        if (!Double.isFinite(sellerState.golds)) throw new IllegalStateException("Nonfinite seller wallet");
        var savedProfile = profile.save().copy();
        savedProfile.remove("marketGold");
        // The original serializer is read-only and includes otherwise private
        // lot fields such as workshopFor. Select only these two paid lots; other
        // native market actors are outside this observer's acceptance scope.
        var savedCommerce = live.toTag();
        var payments = live.payments().stream()
                .filter(payment -> payment.owner.equals(CommerceState.Owner.player(originalSellerId)))
                .map(payment -> new PaymentSnapshot(new Identity(payment), payment.id,
                        payment.owner, payment.amount, payment.reason))
                .sorted(Comparator.comparing(PaymentSnapshot::id)).toList();
        var owners = new Owners(new Identity(fixture.data), new Identity(fixture.carrier),
                new Identity(profile), new Identity(canonical), new Identity(services),
                new Identity(live), new Identity(fixture.state), new Identity(seller.player),
                new Identity(sellerState), profile.hunterId, seller.player.getUUID());
        var context = new PairContext(new FrozenTag(savedProfile), savedLot(savedCommerce, live, low),
                savedLot(savedCommerce, live, high), payments,
                Double.doubleToRawLongBits(sellerState.golds), owners);
        return new NativeArtifactWalletAudit.Snapshot(fixture.server.getTickCount(),
                fixture.helper.getLevel().getGameTime(), fixture.server.overworld().getGameTime(),
                fixture.data.getSimulationCycle(), methodCycle, canonicalOwners(), profile.marketGold,
                profile.dailySalary, profile.marketValue, profile.marketPurchases, profile.marketSales, context);
    }

    private static LotSnapshot savedLot(CompoundTag saved, CommerceState live, CommerceState.Lot original) {
        CompoundTag exact = null;
        for (var entry : saved.getList("lots", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) entry;
            if (!row.getUUID("id").equals(original.id)) continue;
            if (exact != null) throw new IllegalStateException("Duplicate original lot record");
            exact = row;
        }
        if (exact == null) throw new IllegalStateException("Original lot record unavailable");
        // The serializer omits this raw field when uniqueAegis is false. Preserve
        // it too, so the pair comparison cannot hide an otherwise unsaved change.
        return new LotSnapshot(new Identity(original), new Identity(live.lot(original.id)),
                new FrozenTag(exact), original.uniqueLastPaid);
    }

    private void nativeMarketDaily(boolean entering, long methodCycle) {
        if (closed) return;
        try {
            var current = boundary(methodCycle);
            var detail = new LinkedHashMap<String, Object>();
            if (entering) {
                if (pending != null) fault("native_market_enter", "unmatched_previous_head");
                pending = current;
                nativeCalls++;
            } else {
                var before = pending;
                pending = null;
                detail.put("paired_head", before != null);
                if (before == null) fault("native_market_return", "return_without_head");
                else {
                    boolean sameBoundary = before.serverTick() == current.serverTick()
                            && before.levelTick() == current.levelTick()
                            && before.overworldTick() == current.overworldTick()
                            && before.cycle() == current.cycle() && before.methodCycle() == current.methodCycle()
                            && before.canonical() && current.canonical();
                    detail.put("same_tick_cycle_and_canonical_profile", sameBoundary);
                    if (!sameBoundary) fault("native_market_return", "mismatched_boundary_or_profile");
                    detail.put("wallet_before", before.gold());
                    detail.put("wallet_after", current.gold());
                    detail.put("observed_wallet_delta", difference(current.gold(), before.gold()));
                    detail.put("observed_purchase_counter_delta", difference(current.purchases(), before.purchases()));
                    detail.put("observed_sale_counter_delta", difference(current.sales(), before.sales()));
                }
            }
            audit.observe(entering, current);
            detail.put("native_call", nativeCalls);
            detail.put("audit_healthy", audit.healthy());
            detail.put("expected_native_credits", audit.expectedCredits());
            observe(entering ? "native_market_enter" : "native_market_return", methodCycle, detail);
        } catch (RuntimeException | LinkageError | AssertionError failure) {
            fault(entering ? "native_market_enter" : "native_market_return", failure);
        }
    }

    private void observe(String stage, long methodCycle, Map<String, Object> detail) {
        if (snapshots >= MAX_SNAPSHOTS) {
            if (omitted++ == 0) fault(stage, "snapshot_limit_reached");
            return;
        }
        try {
            var services = fixture.carrier.hg$getServices();
            var live = services == null ? null : services.commerce();
            var canonical = fixture.data.getHunterProfile(profile.hunterId);
            var sample = new LinkedHashMap<String, Object>();
            sample.put("sample", ++snapshots);
            sample.put("snapshot_limit", MAX_SNAPSHOTS);
            sample.put("stage", stage);
            sample.put("diagnostic_only", true);
            sample.put("server_tick", fixture.server.getTickCount());
            sample.put("level_tick", fixture.helper.getLevel().getGameTime());
            sample.put("overworld_tick", fixture.server.overworld().getGameTime());
            sample.put("elapsed_native_ticks", fixture.helper.getLevel().getGameTime() - startedTick);
            sample.put("native_cycle", fixture.data.getSimulationCycle());
            sample.put("fixture_cycle", fixture.cycle);
            sample.put("native_method_cycle", methodCycle);
            sample.put("world_age_initialized", fixture.data.isWorldAgeInitialized());
            sample.put("last_simulation_tick", fixture.data.getLastSimulationTick());
            sample.put("profile_id", profile.hunterId.toString());
            sample.put("profile_identity", identity(profile));
            sample.put("canonical_profile_identity", identity(canonical));
            sample.put("canonical_profile_is_original", canonical == profile);
            sample.put("original_profile", economics(profile));
            if (canonical != null && canonical != profile) sample.put("replacement_profile", economics(canonical));
            sample.put("seller_id", seller.player.getUUID().toString());
            sample.put("seller_gold", seller.state().golds);
            sample.put("native_data_identity", identity(fixture.data));
            sample.put("services_identity", identity(services));
            sample.put("live_commerce_identity", identity(live));
            sample.put("fixture_commerce_identity", identity(fixture.state));
            sample.put("live_commerce_is_original", live == fixture.state);
            sample.put("services_quarantined", fixture.carrier.hg$getQuarantinedServices() != null);
            sample.put("fixture_commerce_changes", fixture.state.changes());
            sample.put("seller_payables", payments(live));
            sample.put("low_lot", lot(live, low, originalLow));
            sample.put("high_lot", lot(live, high, originalHigh));
            sample.put("bodies", fixture.entities.stream().limit(4).map(body -> {
                var row = new LinkedHashMap<String, Object>();
                row.put("id", body.getUUID().toString());
                row.put("alive", body.isAlive());
                row.put("removed", body.isRemoved());
                row.put("no_ai", body.isNoAi());
                row.put("ticks", body.tickCount);
                row.put("night_vision_ticks", body.hasEffect(MobEffects.NIGHT_VISION)
                        ? body.getEffect(MobEffects.NIGHT_VISION).getDuration() : -1);
                row.put("hand_item", BuiltInRegistries.ITEM.getKey(body.getMainHandItem().getItem()).toString());
                return row;
            }).toList());
            if (fixture.entities.size() > 4) fault(stage, "fixture_body_inventory_exceeds_bound");
            sample.put("observer_failure_count", failureCount);
            sample.put("audit_original_principal", originalPrincipal);
            sample.put("audit_expected_native_credits", audit.expectedCredits());
            sample.put("audit_healthy", audit.healthy());
            sample.put("detail", detail);
            LOG.info("HG_NATIVE_ARTIFACT_WALLET {}", JSON.toJson(sample));
        } catch (RuntimeException | LinkageError | AssertionError failure) {
            fault(stage, failure);
        }
    }

    private static Map<String, Object> economics(SocietyHunterProfile p) {
        var row = new LinkedHashMap<String, Object>();
        row.put("gold", p.marketGold);
        row.put("daily_salary", p.dailySalary);
        row.put("market_value", p.marketValue);
        row.put("purchases", p.marketPurchases);
        row.put("sales", p.marketSales);
        row.put("economy_version", p.economyVersion);
        row.put("salary_customized", p.contractSalaryCustomized);
        row.put("affiliation", String.valueOf(p.affiliationStatus));
        row.put("guild", String.valueOf(p.slrGuildId));
        row.put("status", String.valueOf(p.status));
        row.put("presence_entity", String.valueOf(p.presenceEntityId));
        row.put("main_weapon", bounded(p.mainWeaponId));
        row.put("off_weapon", bounded(p.offWeaponId));
        row.put("weapon_style", bounded(p.weaponStyle));
        row.put("weapon_loadout_assigned", p.weaponLoadoutAssigned);
        row.put("equipment_tier", p.equipmentTier);
        row.put("equipment_quality", p.equipmentQuality);
        row.put("equipment_power_bonus", p.equipmentPowerBonus);
        return row;
    }

    private Map<String, Object> lot(CommerceState live, CommerceState.Lot original, CompoundTag before) {
        var current = live == null ? null : live.lot(original.id);
        var row = new LinkedHashMap<String, Object>();
        row.put("id", original.id.toString());
        row.put("live_present", current != null);
        row.put("live_is_original", current == original);
        row.put("original", lotState(original, before));
        if (current != null && current != original) row.put("replacement", lotState(current, before));
        return row;
    }

    private Map<String, Object> lotState(CommerceState.Lot value, CompoundTag before) {
        var stack = ItemStack.parseOptional(fixture.server.registryAccess(), value.stack);
        var definition = CatalogArtifactContent.find(stack).orElse(null);
        var row = new LinkedHashMap<String, Object>();
        row.put("owner_kind", value.owner.kind().name());
        row.put("owner_id", value.owner.id().toString());
        row.put("status", String.valueOf(value.status));
        row.put("last_action_cycle", value.lastActionCycle);
        row.put("original_stack_unchanged", value.stack.equals(before));
        row.put("nbt_hash_code", Integer.toUnsignedString(value.stack.hashCode()));
        row.put("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        row.put("count", stack.getCount());
        row.put("damage", stack.getDamageValue());
        row.put("artifact", definition == null ? "unrecognized" : definition.id());
        row.put("remaining_charges", definition == null ? -1 : definition.remaining(stack));
        row.put("accessory_slot", bounded(value.accessorySlot));
        row.put("accessory_selected_at", value.accessorySelectedAt);
        row.put("equipped", value.equipped);
        row.put("bidder", String.valueOf(value.bidder));
        return row;
    }

    private Map<String, Object> payments(CommerceState state) {
        if (state == null) return Map.of("state_present", false);
        var owner = CommerceState.Owner.player(seller.player.getUUID());
        BigInteger amount = BigInteger.ZERO;
        int matching = 0;
        for (var payment : state.payments()) if (payment.owner.equals(owner)) {
            amount = amount.add(BigInteger.valueOf(payment.amount));
            matching++;
        }
        return Map.of("state_present", true, "matching_count", matching, "total_amount", amount.toString());
    }

    private void fault(String stage, Throwable failure) {
        fault(stage, failure.getClass().getName() + ":" + bounded(failure.getMessage()));
    }

    private void fault(String stage, String reason) {
        audit.invalidate();
        failureCount++;
        if (faults.size() >= MAX_FAULT_DETAILS) return;
        String detail = bounded(stage) + ":" + bounded(reason);
        faults.add(detail);
        try {
            LOG.warn("HG_NATIVE_ARTIFACT_WALLET_OBSERVER_FAILURE {}", detail);
        } catch (RuntimeException | LinkageError | AssertionError unavailable) {
            // Keep the failure in the final in-memory summary even if this
            // individual diagnostic emission is unavailable.
            loggingUnavailable = true;
        }
    }

    private static String difference(long after, long before) {
        return BigInteger.valueOf(after).subtract(BigInteger.valueOf(before)).toString();
    }

    private static String identity(Object value) {
        return value == null ? "absent" : Integer.toUnsignedString(System.identityHashCode(value));
    }

    private static String bounded(String value) {
        String text = String.valueOf(value);
        return text.length() <= 160 ? text : text.substring(0, 160);
    }

    @Override public void close() {
        if (closed) return;
        try {
            if (pending != null) fault("close", "unmatched_native_market_head");
            checkpoint("observation_end");
            var summary = new LinkedHashMap<String, Object>(Map.of(
                    "diagnostic_only", true, "profile_id", profile.hunterId.toString(),
                    "snapshots", snapshots, "snapshot_limit", MAX_SNAPSHOTS,
                    "native_market_calls", nativeCalls, "omitted_snapshots", omitted,
                    "observer_failure_count", failureCount, "failure_details", List.copyOf(faults),
                    "logging_unavailable", loggingUnavailable, "listener_registered", subscription.active()));
            summary.put("audit_original_principal", originalPrincipal);
            summary.put("audit_expected_native_credits", audit.expectedCredits());
            summary.put("audit_healthy", auditHealthy());
            LOG.info("HG_NATIVE_ARTIFACT_WALLET_SUMMARY {}", JSON.toJson(summary));
        } catch (RuntimeException | LinkageError | AssertionError failure) {
            fault("close", failure);
        } finally {
            closed = true;
            try {
                subscription.close();
            } catch (RuntimeException | LinkageError | AssertionError failure) {
                fault("subscription_close", failure);
            }
        }
    }
}
