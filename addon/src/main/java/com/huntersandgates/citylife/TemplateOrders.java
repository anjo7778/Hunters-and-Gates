package com.huntersandgates.citylife;

import com.huntersandgates.citylife.TemplateCommission.Effect;
import com.huntersandgates.citylife.TemplateCommission.Order;
import com.huntersandgates.citylife.TemplateCommission.Phase;
import com.huntersandgates.citylife.TemplatePlot.Bounds;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/** Server-thread view of the existing city save. Retain final request IDs even
 * when marker retirement has made a cancelled plot safe to reuse. */
public final class TemplateOrders implements TemplateCommission.Orders {
    static final int LIMIT = 512;
    record Entry(Order order, boolean released) {}
    public record Receipt(Order claim, Effect effect) {}

    /** Server owner only. A dirty flag is not a durable checkpoint. Return the
     * exact persisted claim before any external write, a conclusive receipt
     * only once the provider is quiescent, and the exact cancelled order only
     * after its own markers are verified retired. Missing proof holds the lot. */
    public interface Proof {
        default Order checkpoint(Order claim) { return null; }
        default Receipt settled(Order claim) { return null; }
        default Order retired(Order cancelled) { return null; }
    }

    private final CityLifeState city;
    private final Supplier<CityLifeState> active;
    private final Runnable dirty;
    private final Proof proof;

    TemplateOrders(CityLifeState city, Supplier<CityLifeState> active, Runnable dirty, Proof proof) {
        this.city = Objects.requireNonNull(city);
        this.active = Objects.requireNonNull(active);
        this.dirty = Objects.requireNonNull(dirty);
        this.proof = Objects.requireNonNull(proof);
    }

    @Override public Order find(UUID id) {
        var entry = active.get() == city ? city.commissions.get(id) : null;
        return entry == null ? null : entry.order();
    }

    private static boolean overlaps(Bounds a, Bounds b) {
        return a.low().x() <= b.high().x() && b.low().x() <= a.high().x()
                && a.low().z() <= b.high().z() && b.low().z() <= a.high().z();
    }

    private static boolean valid(Order order) {
        long min = switch (order.phase()) {
            case QUOTED -> 0;
            case CHARGING, CANCELLED -> 1;
            case SCHEDULED -> 2;
            case STAGING, PLACING, PAUSED, REFUNDING -> 3;
            case STAGED, COMPLETED, REFUND_DUE -> 4;
        };
        return order.revision() >= min && (order.phase() != Phase.QUOTED && order.phase() != Phase.CHARGING
                || order.revision() == min)
                && (order.municipal() || !order.buyer().equals(CityLifeState.Owner.publicOwner(order.plot().country()).id()));
    }

    static boolean insert(CityLifeState city, Entry next) {
        var order = next.order();
        var plot = order.plot();
        var p = city.property(plot.deed());
        var records = city.commissions;
        if (records.size() >= LIMIT || records.containsKey(order.id()) || !valid(order)
                || next.released() && order.phase() != Phase.CANCELLED
                || !city.infrastructureFingerprint().equals(plot.infrastructure()) || p == null
                || p.country() != plot.country() || p.city() != plot.city() || !p.kind().equals(plot.kind().name())
                || !p.address().equals(plot.address()) || p.version() < order.version()) return false;
        if (!next.released()) for (var existing : records.values()) {
            var held = existing.order().plot();
            if (!existing.released() && (plot.deed().equals(held.deed()) || overlaps(plot.plot(),held.plot())))
                return false;
        }
        records.put(order.id(),next);
        return true;
    }

    private static boolean allowed(Phase from, Phase to) {
        return switch (from) {
            case QUOTED -> to == Phase.CHARGING || to == Phase.CANCELLED;
            case CHARGING -> to == Phase.SCHEDULED || to == Phase.CANCELLED;
            case SCHEDULED -> to == Phase.STAGING || to == Phase.PLACING || to == Phase.PAUSED || to == Phase.REFUNDING;
            case STAGING, PLACING -> to == Phase.SCHEDULED || to == Phase.STAGED || to == Phase.PAUSED
                    || from == Phase.PLACING && to == Phase.COMPLETED;
            case STAGED -> to == Phase.PLACING || to == Phase.PAUSED || to == Phase.REFUNDING;
            case PAUSED -> to == Phase.PLACING || to == Phase.REFUNDING;
            case REFUNDING -> to == Phase.REFUND_DUE || to == Phase.CANCELLED;
            case REFUND_DUE -> to == Phase.REFUNDING;
            case CANCELLED, COMPLETED -> false;
        };
    }

    @Override public boolean replace(Order expected, Order next) {
        if (active.get() != city || next == null) return false;
        if (expected == null) {
            if (next.phase() != Phase.QUOTED
                    || !next.plot().controlled(city,next.buyer(),next.version(),next.municipal())
                    || !insert(city,new Entry(next,false))) return false;
        } else {
            if (!expected.equals(find(next.id())) || expected.revision() == Long.MAX_VALUE
                    || !allowed(expected.phase(),next.phase()) || !expected.next(next.phase()).equals(next)) return false;
            city.commissions.put(next.id(),new Entry(next,false));
        }
        city.changed();
        dirty.run();
        return true;
    }

    @Override public boolean ready(Order claim) {
        if (!claim.equals(find(claim.id()))) return false;
        // Municipal transfers and their phase live in one city snapshot.
        if (claim.municipal() && (claim.phase() == Phase.CHARGING || claim.phase() == Phase.REFUNDING)) return true;
        return claim.equals(proof.checkpoint(claim)) && claim.equals(find(claim.id()));
    }

    @Override public Effect evidence(Order claim) {
        if (!claim.equals(find(claim.id()))) return Effect.UNKNOWN;
        var receipt = proof.settled(claim);
        return receipt != null && claim.equals(receipt.claim()) && claim.equals(find(claim.id()))
                ? receipt.effect() : Effect.UNKNOWN;
    }

    boolean retire(UUID id) {
        if (active.get() != city) return false;
        var entry = city.commissions.get(id);
        if (entry == null || entry.released() || entry.order().phase() != Phase.CANCELLED
                || !entry.order().equals(proof.retired(entry.order()))
                || active.get() != city || city.commissions.get(id) != entry) return false;
        city.commissions.put(id,new Entry(entry.order(),true));
        city.changed();
        dirty.run();
        return true;
    }
}
