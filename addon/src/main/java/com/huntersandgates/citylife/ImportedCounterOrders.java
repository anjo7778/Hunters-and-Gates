package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.Good;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.CounterReceipts.*;
import com.huntersandgates.society.SocietyServices;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One bread, treatment or hotel stay per server-issued confirmation. The native owner
 * persists receipts and attests effects across the player and city save boundary. */
public final class ImportedCounterOrders {
    private final ImportedServiceAccess access;
    private final Journal journal;

    public ImportedCounterOrders(ImportedServiceAccess access, Journal journal) {
        this.access = Objects.requireNonNull(access);
        this.journal = Objects.requireNonNull(journal);
    }

    /** Called after the server verifies the actual interaction, hand and protection rules.
     * Show the saved terms. Only the opaque request id comes back from the player. */
    public Optional<Entry> select(ServerPlayer player, Position clicked) {
        var offer = current(player,clicked,null);
        return offer == null ? Optional.empty() : CounterReceipts.issue(journal,offer);
    }

    /** Quote a stay at the server-observed private threshold. The room owner
     * supplies the live vacancy check through ImportedServiceAccess. */
    public Optional<Entry> selectStay(ServerPlayer player, Position clicked, int nights) {
        if (!access.present(player)) return Optional.empty();
        var offer = stay(player,CityLifeService.state(player.server),clicked,nights);
        return offer == null ? Optional.empty() : CounterReceipts.issue(journal,offer);
    }

    private Offer stay(ServerPlayer player, CityLifeState state, Position clicked, int nights) {
        if (nights < 1 || nights > 30 || player.getInventory().getFreeSlot() < 0) return null;
        var deed = access.hotelAt(player,clicked,state);
        long cycle = CityLifeService.cycle(player.server);
        if (deed == null || cycle < 0 || cycle > Long.MAX_VALUE-nights
                || deed.owner().kind() != CityLifeState.OwnerKind.PUBLIC
                || deed.renter() != null && deed.rentalUntil() > cycle
                || deed.nightlyRent() < 1 || deed.nightlyRent() > CityLifeState.MAX_MONEY/nights) return null;
        return new Offer(player.getUUID(),state.infrastructureFingerprint(),deed.id(),clicked,deed.version(),
                cycle,Product.HOTEL_STAY,deed.nightlyRent()*nights,0,0,0,0,null,nights);
    }

    public Result confirm(ServerPlayer player, UUID request) {
        return run(player,request,false);
    }

    /** Server-only recovery after the previous attempt has stopped. A packet retry
     * must use confirm, which can only read a pending or completed claim. */
    public Result reconcile(ServerPlayer player, UUID request) {
        return run(player,request,true);
    }

    private Result run(ServerPlayer player, UUID request, boolean recovery) {
        if (!access.present(player)) return Result.REJECTED;
        var state = CityLifeService.state(player.server);
        if (state == null) return Result.REJECTED;
        return CounterReceipts.run(journal,request,player.getUUID(),state.infrastructureFingerprint(),recovery,
                (offer,previous) -> settle(player,state,offer,previous));
    }

    private Offer current(ServerPlayer player, Position counter, Offer deliveredCare) {
        var id = access.counterAt(player,counter);
        if (id == null) return null;
        var state = CityLifeService.state(player.server);
        var deed = state.property(id);
        long cycle = CityLifeService.cycle(player.server);
        if (deed.locked() || cycle < 0) return null;
        var actor = player.getUUID();
        if (deed.kind().equals("RESTAURANT")) {
            var bread = CityLifeService.shopOffers(player.server,id).stream()
                    .filter(o -> o.id().equals("bread") && o.item().equals(Good.BREAD.item()))
                    .findFirst().orElse(null);
            if (bread == null || bread.available() < 1 || bread.price() != Good.BREAD.price()) return null;
            return new Offer(actor,state.infrastructureFingerprint(),id,counter,deed.version(),cycle,
                    Product.BREAD,bread.price(),bread.available(),state.business(id).totalSales(),0,0);
        }
        if (!deed.kind().equals("HOSPITAL") || state.recoveryUsedCycle.getOrDefault(actor,-1L) >= cycle
                || !RecoveryRecords.hasRoom(state,actor,cycle)) return null;
        float health = player.getHealth();
        if (deliveredCare == null) {
            if (!treatable(player)) return null;
        } else {
            // Only a confirmed player-side save may resume the missing city leg.
            // A health increase on its own is never evidence of this payment.
            if (health != Math.min(deliveredCare.maximum(),deliveredCare.health()+8)) return null;
            health = deliveredCare.health();
        }
        return new Offer(actor,state.infrastructureFingerprint(),id,counter,deed.version(),cycle,
                Product.TREATMENT,CityMedicalResponse.FARE,0,0,health,player.getMaxHealth());
    }

    private static boolean treatable(ServerPlayer player) {
        return player.getHealth() > 0 && player.getHealth() < player.getMaxHealth()
                && !TrainingService.active(player)
                && !com.huntersandgates.tournament.TournamentSuppression.limited(player);
    }

    private Result settle(ServerPlayer player, CityLifeState state, Offer offer, Effects previous) {
        if (state != CityLifeService.state(player.server)) return Result.PENDING;
        if (offer.product() == Product.HOTEL_STAY) {
            // Rent owns both the debit and the key. A partial save must be
            // reconciled by the owner. Never call rent again after a debit.
            if (previous != Effects.NONE) return Result.PENDING;
            if (!offer.equals(stay(player,state,offer.counter(),offer.nights()))) return Result.DECLINED;
            if (!CityLifeService.rent(player,offer.facility(),offer.nights(),offer.version(),access).ok())
                return Result.DECLINED;
            var deed = state.property(offer.facility());
            return deed != null && offer.actor().equals(deed.renter()) && deed.version() == offer.version()+1
                    && deed.rentalUntil() == offer.cycle()+offer.nights()
                    && CityLifeService.carriesCurrentKeycard(player,deed) ? Result.COMPLETED : Result.PENDING;
        }
        if (previous == Effects.BOOKED) return deliverBooked(player,state,offer);
        var deliveredCare = previous == Effects.DELIVERED && offer.product() == Product.TREATMENT ? offer : null;
        if (!offer.equals(current(player,offer.counter(),deliveredCare))) return Result.DECLINED;
        if (previous != Effects.NONE) return finishPaid(player,state,offer,previous);

        // Initial settlement stays with the original native wallet, inventory and city handlers.
        if (offer.product() == Product.BREAD) {
            int slot = player.getInventory().getFreeSlot();
            if (slot < 0 || !access.buyGoods(player,offer.facility(),"bread",1).ok()) return Result.DECLINED;
            var shop = state.business(offer.facility());
            return delivered(player,slot) && shop.stock.get(Good.BREAD) == offer.stock()-1
                    && shop.totalSales == offer.sales()+offer.price() ? Result.COMPLETED : Result.PENDING;
        }
        if (!access.medicalCareAt(player,offer.counter()).ok()) return Result.DECLINED;
        return healed(player,offer) && recorded(state,offer) ? Result.COMPLETED : Result.PENDING;
    }

    /** Resume only an attested debit whose city update did not persist. Never spend again.
     * Match the exact quoted stock/sales or health and day before completing the missing leg. */
    private Result finishPaid(ServerPlayer player, CityLifeState state, Offer offer, Effects previous) {
        if (previous != Effects.DEBITED && previous != Effects.DELIVERED) return Result.PENDING;
        long fee = offer.price();
        if (state.externalInflow > CityLifeState.MAX_MONEY-fee) return Result.PENDING;
        if (offer.product() == Product.BREAD) {
            var shop = state.business(offer.facility());
            if (shop.cash > CityLifeState.MAX_MONEY-fee || shop.totalSales > Long.MAX_VALUE-fee)
                return Result.PENDING;
            if (previous == Effects.DEBITED && !deliver(player)) return Result.PENDING;
            shop.stock.put(Good.BREAD,offer.stock()-1);
            shop.cash += fee;
            shop.totalSales += fee;
            state.externalInflow += fee;
        } else {
            if (!state.creditPublic(state.property(offer.facility()).country(),fee))
                return Result.PENDING;
            RecoveryRecords.record(state,offer.actor(),offer.cycle());
        }
        state.changed();
        SocietyServices.changed(player.server);
        return offer.product() == Product.TREATMENT && previous == Effects.DEBITED
                ? heal(player,offer) : Result.COMPLETED;
    }

    /** The city leg persisted, but the player-side item or heal did not. No stock or
     * account changes are permitted here, including when the last bread was sold. */
    private Result deliverBooked(ServerPlayer player, CityLifeState state, Offer offer) {
        String id = offer.facility();
        if (CityLifeService.cycle(player.server) != offer.cycle()
                || !id.equals(access.counterAt(player,offer.counter()))) return Result.PENDING;
        var deed = state.property(id);
        if (deed.locked() || deed.version() != offer.version()) return Result.PENDING;
        if (offer.product() == Product.BREAD) {
            var shop = state.business(id);
            if (!deed.kind().equals("RESTAURANT") || offer.price() != Good.BREAD.price()
                    || shop.totalSales != offer.sales()+offer.price()
                    || shop.stock.getOrDefault(Good.BREAD,-1) != offer.stock()-1
                    || CityLifeService.shopOffers(player.server,id).isEmpty()) return Result.PENDING;
            return deliver(player) ? Result.COMPLETED : Result.PENDING;
        }
        if (!deed.kind().equals("HOSPITAL") || offer.price() != CityMedicalResponse.FARE
                || !recorded(state,offer) || !treatable(player) || player.getHealth() != offer.health()
                || player.getMaxHealth() != offer.maximum()) return Result.PENDING;
        return heal(player,offer);
    }

    private static boolean recorded(CityLifeState state, Offer offer) {
        return state.recoveryUsedCycle.getOrDefault(offer.actor(),-1L) == offer.cycle();
    }

    private static Result heal(ServerPlayer player, Offer offer) {
        player.heal(Math.min(8,offer.maximum()-offer.health()));
        return healed(player,offer) ? Result.COMPLETED : Result.PENDING;
    }

    private static boolean healed(ServerPlayer player, Offer offer) {
        return player.getHealth() > offer.health();
    }

    private static boolean deliver(ServerPlayer player) {
        int slot = player.getInventory().getFreeSlot();
        if (slot < 0) return false;
        player.getInventory().setItem(slot,new ItemStack(Items.BREAD,1));
        return delivered(player,slot);
    }

    private static boolean delivered(ServerPlayer player, int slot) {
        var stack = player.getInventory().getItem(slot);
        return stack.is(Items.BREAD) && stack.getCount() == 1;
    }
}
