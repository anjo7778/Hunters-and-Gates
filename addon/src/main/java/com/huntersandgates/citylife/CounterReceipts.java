package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.Position;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/** One server-issued offer and its outcome. No funds, stock or items live here. */
public final class CounterReceipts {
    private CounterReceipts() {}

    public enum Product { BREAD, TREATMENT, EQUIPMENT, HOTEL_STAY, VEHICLE }
    public enum Status { OFFERED, CLAIMED, COMPLETED, DECLINED }
    public enum Result { COMPLETED, REPLAY, DECLINED, PENDING, REJECTED }

    /** Exact effects already committed, attested by the transaction owner after a failure.
     * DELIVERED and BOOKED both include a debit. UNKNOWN must never initiate another debit. */
    public enum Effects {
        UNKNOWN, NONE, DEBITED, DELIVERED, BOOKED, ALL;

        /** A new owner report must include every effect already acknowledged. */
        boolean covers(Effects known) {
            return this != UNKNOWN && (known == NONE || this == known || this == ALL
                    || known == DEBITED && (this == DELIVERED || this == BOOKED));
        }
    }

    /** Receipt identity for a whole native consignment. Components remain in the
     * native lot and the server's one-use quote, never in a second inventory. */
    public record Equipment(UUID lot, UUID seller, UUID worker, UUID installation, int row,
                            String item, int quantity, int damage, int maxDamage) {
        public Equipment {
            Objects.requireNonNull(lot);
            Objects.requireNonNull(seller);
            Objects.requireNonNull(worker);
            Objects.requireNonNull(installation);
            if (row < 0 || item.isBlank() || item.length() > 256 || quantity < 1
                    || damage < 0 || damage > maxDamage)
                throw new IllegalArgumentException("Invalid equipment terms");
        }
    }

    /** The registration is allocated by the server before settlement, never supplied by a client.
     * It is distinct from both the request token and the physical vehicle entity. */
    public record VehicleOrder(UUID registration, UUID installation, UUID clerk, String garage,
                               long garageVersion, String model) {
        public VehicleOrder {
            Objects.requireNonNull(registration);
            Objects.requireNonNull(installation);
            Objects.requireNonNull(clerk);
            if(garage.isBlank() || garage.length()>96 || garageVersion<0 || model.isBlank() || model.length()>192)
                throw new IllegalArgumentException("Invalid collection terms");
        }
    }

    public record Offer(UUID actor, String infrastructure, String facility, Position counter,
                        long version, long cycle, Product product, long price,
                        int stock, long sales, float health, float maximum, Equipment equipment, int nights,
                        VehicleOrder vehicle) {
        public Offer(UUID actor, String infrastructure, String facility, Position counter,
                     long version, long cycle, Product product, long price,
                     int stock, long sales, float health, float maximum, Equipment equipment, int nights) {
            this(actor,infrastructure,facility,counter,version,cycle,product,price,stock,sales,health,maximum,equipment,nights,null);
        }
        /** Existing counter records have no stay duration and decode with zero nights. */
        public Offer(UUID actor, String infrastructure, String facility, Position counter,
                     long version, long cycle, Product product, long price,
                     int stock, long sales, float health, float maximum, Equipment equipment) {
            this(actor,infrastructure,facility,counter,version,cycle,product,price,stock,sales,health,maximum,equipment,0);
        }

        public Offer(UUID actor, String infrastructure, String facility, Position counter,
                     long version, long cycle, Product product, long price,
                     int stock, long sales, float health, float maximum) {
            this(actor,infrastructure,facility,counter,version,cycle,product,price,stock,sales,health,maximum,null);
        }

        public Offer {
            Objects.requireNonNull(actor);
            Objects.requireNonNull(counter);
            Objects.requireNonNull(product);
            if (!infrastructure.matches("[a-f0-9]{64}") || facility.isBlank() || facility.length() > 128
                    || version < 0 || cycle < 0 || price <= 0 || price > CityLifeState.MAX_MONEY)
                throw new IllegalArgumentException("Invalid counter offer");
            if (product != Product.HOTEL_STAY && nights != 0)
                throw new IllegalArgumentException("Unexpected stay duration");
            if ((product == Product.VEHICLE) != (vehicle != null))
                throw new IllegalArgumentException("Missing or unexpected vehicle terms");
            boolean valid = switch (product) {
                case VEHICLE -> equipment == null && stock == 0 && sales == 0 && health == 0 && maximum == 0
                        && !vehicle.garage().equals(facility);
                case HOTEL_STAY -> equipment == null && stock == 0 && sales == 0 && health == 0 && maximum == 0
                        && nights >= 1 && nights <= 30 && cycle <= Long.MAX_VALUE-nights && version < Long.MAX_VALUE;
                case BREAD -> equipment == null && stock >= 1 && stock <= 64 && sales >= 0
                        && health == 0 && maximum == 0;
                case TREATMENT -> equipment == null && stock == 0 && sales == 0
                        && Float.isFinite(maximum) && health > 0 && health < maximum;
                case EQUIPMENT -> equipment != null && stock == 0 && sales == 0 && health == 0 && maximum == 0;
            };
            if (!valid) throw new IllegalArgumentException("Invalid counter terms");
        }
    }

    public record Entry(UUID request, Offer offer, Status status, long attempt, Effects known) {
        public Entry {
            Objects.requireNonNull(request);
            Objects.requireNonNull(offer);
            Objects.requireNonNull(status);
            Objects.requireNonNull(known);
            if (attempt < 0 || (status == Status.OFFERED) != (attempt == 0)
                    || known == Effects.UNKNOWN || status == Status.COMPLETED && known != Effects.ALL
                    || (status == Status.OFFERED || status == Status.DECLINED) && known != Effects.NONE)
                throw new IllegalArgumentException("Invalid counter attempt");
        }
    }

    /** Server-owned durable store scoped to one save. Null expected means insert only.
     * Compare the complete record and persist before returning true. A claim must also
     * exclude other unsettled requests for this actor. Never evict a live claim.
     * Associate native effects with (request, attempt). A COMPLETED write may only
     * succeed once all player and city effects are durable. Otherwise retain the claim. */
    public interface Journal {
        Entry find(UUID request);
        boolean replace(Entry expected, Entry next);
        /** Cumulative evidence for this request through the quiescent interrupted attempt.
         * Never infer effects from a balance or item count. */
        default Effects evidence(Entry claim) { return Effects.UNKNOWN; }
    }

    @FunctionalInterface
    interface Settlement {
        Result apply(Offer offer, Effects previous);
    }

    static Optional<Entry> issue(Journal journal, Offer offer) {
        return issue(journal,offer,UUID.randomUUID());
    }

    /** One server-issued identity per workshop view, independent of the client-visible token. */
    static Optional<Entry> issue(Journal journal, Offer offer, UUID request) {
        var entry = new Entry(request,offer,Status.OFFERED,0,Effects.NONE);
        return journal.replace(null,entry) ? Optional.of(entry) : Optional.empty();
    }

    /** An exception during settlement deliberately leaves the claim pending. Only the
     * server's reconciliation path may resume it after the owner establishes what persisted. */
    static Result run(Journal journal, UUID request, UUID actor, String infrastructure,
                      boolean reconcile, Settlement settlement) {
        return run(journal,request,actor,infrastructure,reconcile,
                offer -> offer.product() == Product.BREAD || offer.product() == Product.TREATMENT
                        || offer.product() == Product.HOTEL_STAY,settlement);
    }

    /** Check the receiving adapter before claiming, replaying or attesting effects. */
    static Result run(Journal journal, UUID request, UUID actor, String infrastructure,
                      boolean reconcile, Predicate<Offer> accepts, Settlement settlement) {
        if (request == null || actor == null) return Result.REJECTED;
        var entry = journal.find(request);
        if (entry == null || !request.equals(entry.request()) || !actor.equals(entry.offer().actor())
                || !entry.offer().infrastructure().equals(infrastructure)
                || !accepts.test(entry.offer())) return Result.REJECTED;
        if (entry.status() == Status.COMPLETED) return Result.REPLAY;
        if (entry.status() == Status.DECLINED) return Result.DECLINED;
        if (entry.status() == Status.OFFERED && reconcile) return Result.REJECTED;
        Effects effects = Effects.NONE;
        if (entry.status() == Status.CLAIMED) {
            if (!reconcile || entry.attempt() == Long.MAX_VALUE) return Result.PENDING;
            effects = journal.evidence(entry);
            if (effects == null || !effects.covers(entry.known())) return Result.PENDING;
        }
        var claim = new Entry(request,entry.offer(),Status.CLAIMED,entry.attempt()+1,effects);
        if (!journal.replace(entry,claim)) return Result.PENDING;
        var result = effects == Effects.ALL ? Result.COMPLETED : settlement.apply(claim.offer(),effects);
        if (result != Result.COMPLETED && (result != Result.DECLINED || effects != Effects.NONE))
            return Result.PENDING;
        var status = result == Result.COMPLETED ? Status.COMPLETED : Status.DECLINED;
        var receipt = new Entry(request,claim.offer(),status,claim.attempt(),
                status == Status.COMPLETED ? Effects.ALL : Effects.NONE);
        return journal.replace(claim,receipt) ? result : Result.PENDING;
    }
}
