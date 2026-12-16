package com.huntersandgates.citylife;

import com.huntersandgates.citylife.TemplatePlot.Safety;
import com.huntersandgates.integration.WorldClockDomains.Calendar;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** One order on the owning server thread. The save owner persists the complete
 * record, including its claim before each external effect. No local order cache. */
public final class TemplateCommission {
    private TemplateCommission() {}

    public record Terms(long gold, long delay, long duration) {
        public Terms {
            if (gold < 1 || gold > CityLifeState.MAX_MONEY || delay < 0 || duration < 1)
                throw new IllegalArgumentException("Invalid catalogue terms");
        }
    }

    public enum Phase {
        QUOTED, CHARGING, SCHEDULED, STAGING, STAGED, PAUSED, PLACING, COMPLETED, REFUNDING, REFUND_DUE, CANCELLED
    }
    public enum Effect { APPLIED, NONE, UNKNOWN }

    /** Dates are native solar units in one Living Time epoch. A rate change
     * does not change the date. A paused or unavailable clock cannot advance. */
    public record Order(UUID id, UUID buyer, TemplatePlot plot, long version, Terms terms,
                        UUID epoch, long quoted, Phase phase, long revision, boolean municipal) {
        /** Orders saved before public commissions were player orders. */
        public Order(UUID id, UUID buyer, TemplatePlot plot, long version, Terms terms,
                     UUID epoch, long quoted, Phase phase, long revision) {
            this(id,buyer,plot,version,terms,epoch,quoted,phase,revision,false);
        }
        public Order {
            Objects.requireNonNull(id);
            Objects.requireNonNull(buyer);
            Objects.requireNonNull(plot);
            Objects.requireNonNull(epoch);
            Objects.requireNonNull(phase);
            if (municipal && !buyer.equals(CityLifeState.Owner.publicOwner(plot.country()).id()))
                throw new IllegalArgumentException("Wrong public account");
            if (version < 0 || quoted < 0 || revision < 0 || !plot.fits()
                    || terms.delay() > Long.MAX_VALUE-quoted
                    || terms.duration() > Long.MAX_VALUE-quoted-terms.delay())
                throw new IllegalArgumentException("Invalid commission");
        }
        public long start() { return quoted+terms.delay(); }
        public long due() { return start()+terms.duration(); }
        Order next(Phase next) {
            return new Order(id,buyer,plot,version,terms,epoch,quoted,next,Math.incrementExact(revision),municipal);
        }
    }

    /** Adapter to the transaction owner's save. Compare the whole expected
     * record, reserve both ID and plot exclusively on insert and keep completed sites
     * occupied. Never discard pending claims. A cancelled site's unchanged
     * markers must be retired by project id before allowing a new reservation. */
    public interface Orders {
        Order find(UUID project);
        boolean replace(Order expected, Order next);
        /** Refuse an external effect until the exact claim is durable. */
        boolean ready(Order claim);
        /** Only after the previous attempt is quiescent. NONE means verified
         * zero effects. Partial changes always remain UNKNOWN for the owner. */
        default Effect evidence(Order claim) { return Effect.UNKNOWN; }
    }

    public interface Site extends TemplatePlot.Survey {
        Terms catalogue(TemplatePlot plot);
        /** The server's demand owner must still require this exact district template
         * at these terms, on this vacant public lot, for this stable request ID.
         * Refuse other reservations. Rechecked under the order's own claim. */
        default boolean requested(UUID request, TemplatePlot plot, Terms terms) { return false; }
        /** Compare the entire surveyed baseline again under the placement lock.
         * Stage only the reviewed temporary fence, sign and equipment. Complete
         * only with the existing template and verified entrance. A partial or
         * ambiguous write must never report NONE or permit a blind retry. */
        Effect place(Order claim);
    }

    @FunctionalInterface
    interface Payment { boolean apply(Order claim); }

    static Optional<Order> quote(Orders orders, Site site, CityLifeState city, Calendar clock,
                                 UUID buyer, String deed) {
        if (buyer == null) return Optional.empty();
        return reserve(orders,site,city,clock,UUID.randomUUID(),buyer,deed,false);
    }

    private static Optional<Order> reserve(Orders orders, Site site, CityLifeState city, Calendar clock,
                                           UUID id, UUID buyer, String deed, boolean municipal) {
        if (city == null || clock == null || deed == null) return Optional.empty();
        var plot = site.reviewed(deed);
        var property = city.property(deed);
        if (plot == null || !deed.equals(plot.deed()) || property == null
                || !plot.controlled(city,buyer,property.version(),municipal)) return Optional.empty();
        var terms = site.catalogue(plot);
        if (terms == null || (municipal && !fundedRequest(site,city,id,plot,terms))
                || plot.inspect(site,id,false) != Safety.SAFE) return Optional.empty();
        long now = clock.position().nativeDayTime();
        if (terms.delay() > Long.MAX_VALUE-now || terms.duration() > Long.MAX_VALUE-now-terms.delay())
            return Optional.empty();
        var order = new Order(id,buyer,plot,property.version(),terms,clock.epoch(),now,Phase.QUOTED,0,municipal);
        return orders.replace(null,order) ? Optional.of(order) : Optional.empty();
    }

    private static boolean fundedRequest(Site site, CityLifeState city, UUID id, TemplatePlot plot, Terms terms) {
        return city.publicBalance(plot.country()) >= terms.gold()
                && city.externalOutflow() <= CityLifeState.MAX_MONEY-terms.gold()
                && site.requested(id,plot,terms);
    }

    /** One candidate per call. Replay may resume a saved quote, never a claimed debit. */
    static Optional<Order> commission(Orders orders, Site site, CityLifeState city, Calendar clock,
                                      UUID request, String deed, Runnable changed) {
        if (city == null || clock == null || request == null || deed == null) return Optional.empty();
        var order = lookup(orders,request);
        if (order == null) {
            var property = city.property(deed);
            if (property == null) return Optional.empty();
            var payer = CityLifeState.Owner.publicOwner(property.country());
            order = reserve(orders,site,city,clock,request,payer.id(),deed,true).orElse(null);
        }
        if (order == null || !order.municipal() || !order.plot().deed().equals(deed)
                || !order.plot().infrastructure().equals(city.infrastructureFingerprint())) return Optional.empty();
        if (order.phase() == Phase.QUOTED) {
            if (charge(orders,site,city,clock,order,
                    claim -> city.spendPublic(claim.plot().country(),claim.terms().gold()))) changed.run();
            order = lookup(orders,request);
        }
        return Optional.ofNullable(order);
    }

    private static Order lookup(Orders orders, UUID id) {
        var order = id == null ? null : orders.find(id);
        return order != null && id.equals(order.id()) ? order : null;
    }

    private static boolean current(Order order, CityLifeState city, Calendar clock) {
        return city != null && clock != null && order.epoch().equals(clock.epoch())
                && clock.position().nativeDayTime() >= order.quoted()
                && order.plot().controlled(city,order.buyer(),order.version(),order.municipal());
    }

    static void confirm(Orders orders, Site site, CityLifeState city, Calendar clock,
                        UUID id, UUID buyer, Payment spend) {
        var order = lookup(orders,id);
        if (order == null || order.municipal() || !order.buyer().equals(buyer)) return;
        charge(orders,site,city,clock,order,spend);
    }

    private static boolean charge(Orders orders, Site site, CityLifeState city, Calendar clock, Order order, Payment spend) {
        if (order.phase() != Phase.QUOTED) return false;
        if (!available(order,site,city,clock)) {
            orders.replace(order,order.next(Phase.CANCELLED));
            return false;
        }
        var claim = order.next(Phase.CHARGING);
        if (!orders.replace(order,claim) || !orders.ready(claim)) return false;
        if (!available(claim,site,city,clock)) {
            finish(orders,claim,Effect.NONE);
            return false;
        }
        boolean paid = spend.apply(claim);
        finish(orders,claim,paid ? Effect.APPLIED : Effect.NONE);
        return paid;
    }

    private static boolean available(Order order, Site site, CityLifeState city, Calendar clock) {
        return current(order,city,clock) && clock.position().nativeDayTime() <= order.start()
                && order.terms().equals(site.catalogue(order.plot()))
                && (!order.municipal() || fundedRequest(site,city,order.id(),order.plot(),order.terms()))
                && order.plot().inspect(site,order.id(),false) == Safety.SAFE;
    }

    /** No chunk tickets and no catch-up writes. A due job can skip decoration.
     * A paused job needs a deliberate retry with another full inspection. */
    static void advance(Orders orders, Site site, CityLifeState city, Calendar clock, UUID id, boolean retry) {
        var order = lookup(orders,id);
        if (order == null || city == null || clock == null) return;
        var phase = order.phase();
        if (phase == Phase.QUOTED && (!order.epoch().equals(clock.epoch())
                || clock.position().nativeDayTime() > order.start())) {
            orders.replace(order,order.next(Phase.CANCELLED));
            return;
        }
        if (phase != Phase.SCHEDULED && phase != Phase.STAGED && !(retry && phase == Phase.PAUSED)) return;
        long now = clock.position().nativeDayTime();
        if (current(order,city,clock)) {
            if (now < order.start() || phase != Phase.SCHEDULED && now < order.due()) return;
            var safety = order.plot().inspect(site,id,phase != Phase.SCHEDULED);
            if (safety == Safety.UNLOADED) return;
            if (safety == Safety.SAFE) {
                var claim = order.next(now >= order.due() ? Phase.PLACING : Phase.STAGING);
                if (!orders.replace(order,claim) || !orders.ready(claim)) return;
                // Saving the claim can itself invalidate the loaded snapshot.
                var recheck = current(claim,city,clock)
                        ? claim.plot().inspect(site,id,phase != Phase.SCHEDULED) : Safety.UNSAFE;
                if (recheck == Safety.UNLOADED) {
                    // No placement was attempted. Resume the prior phase on load, keeping
                    // an explicit retry paused. A failed save leaves the claim for recovery.
                    orders.replace(claim,claim.next(phase));
                } else if (recheck == Safety.SAFE) {
                    finish(orders,claim,site.place(claim));
                } else {
                    finish(orders,claim,Effect.NONE);
                }
                return;
            }
        }
        if (phase != Phase.PAUSED) orders.replace(order,order.next(Phase.PAUSED));
    }

    /** Cancellation belongs to the payer even if the property changes hands.
     * No clock, active review or loaded plot is needed to settle a refund. */
    static void cancel(Orders orders, UUID id, UUID buyer, Payment refund) {
        var order = lookup(orders,id);
        if (order == null || order.municipal() || !order.buyer().equals(buyer)) return;
        cancel(orders,order,refund);
    }

    static void cancelMunicipal(Orders orders, CityLifeState city, UUID id, Runnable changed) {
        var order = lookup(orders,id);
        if (city == null || order == null || !order.municipal()
                || !order.plot().infrastructure().equals(city.infrastructureFingerprint())) return;
        if (cancel(orders,order,claim -> city.creditPublic(claim.plot().country(),claim.terms().gold()))) changed.run();
    }

    private static boolean cancel(Orders orders, Order order, Payment refund) {
        switch (order.phase()) {
            case QUOTED -> orders.replace(order,order.next(Phase.CANCELLED));
            case SCHEDULED, STAGED, PAUSED, REFUND_DUE -> {
                var claim = order.next(Phase.REFUNDING);
                if (!orders.replace(order,claim) || !orders.ready(claim)) return false;
                boolean credited = refund.apply(claim);
                finish(orders,claim,credited ? Effect.APPLIED : Effect.NONE);
                return credited;
            }
            default -> { }
        }
        return false;
    }

    static void recover(Orders orders, UUID id) {
        var claim = lookup(orders,id);
        if (claim == null) return;
        switch (claim.phase()) {
            case CHARGING, STAGING, PLACING, REFUNDING -> finish(orders,claim,orders.evidence(claim));
            default -> { }
        }
    }

    private static void finish(Orders orders, Order claim, Effect effect) {
        if (effect == null || effect == Effect.UNKNOWN) return;
        boolean done = effect == Effect.APPLIED;
        var result = switch (claim.phase()) {
            case CHARGING -> done ? Phase.SCHEDULED : Phase.CANCELLED;
            case STAGING -> done ? Phase.STAGED : Phase.PAUSED;
            case PLACING -> done ? Phase.COMPLETED : Phase.PAUSED;
            case REFUNDING -> done ? Phase.CANCELLED : Phase.REFUND_DUE;
            default -> throw new IllegalArgumentException("No effect claimed");
        };
        orders.replace(claim,claim.next(result));
    }
}
