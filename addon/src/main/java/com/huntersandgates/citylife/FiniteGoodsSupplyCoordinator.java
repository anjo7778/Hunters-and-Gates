package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.FiniteGoodsAdmission;
import com.huntersandgates.citylife.CityLifeState.FiniteGoodsIntakeReceipt;
import com.huntersandgates.citylife.CityLifeState.FiniteGoodsIntakeResult;
import com.huntersandgates.citylife.CityLifeState.FiniteGoodsSupplier;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import java.util.Objects;

/** Bounded non-food admission and settlement through the existing inventory,
 * cash, manifest and receipt owners. This class owns no stock, money, sequence,
 * persistent state, clock or runtime registration. A native adapter must prove
 * original facilities, source cargo, actual arrival and completed primary-save
 * barriers before calling it. A copied live object is not durable evidence. */
public final class FiniteGoodsSupplyCoordinator {
    private FiniteGoodsSupplyCoordinator() {}

    /** Read-only view of one existing source owner. Null pending/acknowledged
     * receipts mean established absence in a healthy owner, never an unreadable
     * save. Evidence must verify every field of the original manifest, including
     * supplier namespace, sequence, item, receiver, quantity and payment. READY
     * means actual finite cargo is reserved and has physically arrived; RETIRED
     * means that exact receipt was consumed and paid once. */
    public interface SourceView {
        FiniteGoodsSupplier supplier();
        FiniteGoodsIntakeReceipt pendingReceipt();
        FiniteGoodsIntakeReceipt latestAcknowledgement();
        CitySupplyRecovery.Source evidence(FiniteGoodsIntakeReceipt receipt);
    }

    /** Adapter to original production/freight owners only. It must serialize
     * one outstanding intake for this typed supplier across goods/receivers.
     * Quote is read-only and checks real unreserved stock and source readiness.
     * Reserve rechecks that exact offer and removes/reserves those real units.
     * Acknowledge credits the invoice and retires the original cargo together,
     * and must reject stale or changed receipts without mutation. */
    public interface OriginalSource extends SourceView {
        FiniteGoodsIntakeReceipt quote(FiniteGoodsAdmission admission,int quantity,long maximumPayment);
        boolean reserve(FiniteGoodsIntakeReceipt receipt);
        boolean canAcknowledge(FiniteGoodsIntakeReceipt receipt);
        boolean acknowledgeDurableIntake(FiniteGoodsIntakeReceipt receipt);
    }

    public record Result(CitySupplyRecovery.Decision decision,boolean cityChanged,boolean sourceChanged) {}

    private static boolean mapped(SourceView source,CityLifeState city,FiniteGoodsAdmission admission){
        return source!=null&&city!=null&&admission!=null&&admission.supplier().equals(source.supplier())
                &&admission.infrastructure().equals(city.infrastructureFingerprint());
    }

    public static CitySupplyRecovery.Receiver receiverEvidence(CityLifeState city,FiniteGoodsIntakeReceipt receipt){
        if(city==null)return CitySupplyRecovery.Receiver.UNAVAILABLE;
        if(receipt==null||city.infrastructureFingerprint().isEmpty())return CitySupplyRecovery.Receiver.CONFLICT;
        var business=city.business(receipt.destination());var property=city.property(receipt.destination());
        if(business==null||property==null||business.country()!=property.country()||!receipt.good().admitted(property.kind()))
            return CitySupplyRecovery.Receiver.CONFLICT;
        var previous=business.finiteGoodsIntakes().get(receipt.good());
        if(receipt.equals(previous))return CitySupplyRecovery.Receiver.APPLIED;
        if(previous!=null&&!previous.supplier().equals(receipt.supplier()))return CitySupplyRecovery.Receiver.CONFLICT;
        var latest=city.latestFiniteGoodsIntake(receipt.supplier());
        if(latest!=null&&latest.sequence()>=receipt.sequence())return CitySupplyRecovery.Receiver.CONFLICT;
        return CitySupplyRecovery.Receiver.NOT_APPLIED;
    }

    /** Both views must come from the same original source, and saved views
     * must be independently decoded healthy primaries. Reconcile the previous
     * exact acknowledgement across all goods before issuing another sequence. */
    public static boolean previousComplete(SourceView source,SourceView savedSource,CityLifeState city,
                                            CityLifeState savedCity,FiniteGoodsAdmission admission){
        if(!mapped(source,city,admission)||!mapped(savedSource,savedCity,admission)
                ||source.pendingReceipt()!=null||savedSource.pendingReceipt()!=null)return false;
        var paid=source.latestAcknowledgement();
        if(!Objects.equals(paid,savedSource.latestAcknowledgement())
                ||!Objects.equals(paid,city.latestFiniteGoodsIntake(admission.supplier()))
                ||!Objects.equals(paid,savedCity.latestFiniteGoodsIntake(admission.supplier())))return false;
        if(paid==null)return true;
        return paid.supplier().equals(admission.supplier())
                &&source.evidence(paid)==CitySupplyRecovery.Source.RETIRED
                &&savedSource.evidence(paid)==CitySupplyRecovery.Source.RETIRED
                &&receiverEvidence(city,paid)==CitySupplyRecovery.Receiver.APPLIED
                &&receiverEvidence(savedCity,paid)==CitySupplyRecovery.Receiver.APPLIED;
    }

    /** At most eight read-only offers and one original-source reservation.
     * Partial real stock/funding is eligible. A failed offer never changes the
     * receiver's restock policy or creates an enrollment, item or payment. */
    public static FiniteGoodsIntakeReceipt reserveNext(OriginalSource source,SourceView savedSource,CityLifeState city,
            CityLifeState savedCity,FiniteGoodsAdmission admission,boolean commissionedRoute){
        return reserveNext(source,savedSource,city,savedCity,admission,commissionedRoute,CityLifeState.MAX_MONEY);
    }

    /** The native caller leaves room for the quoted transport fare before
     * reserving real goods. An unaffordable full lot can become a smaller
     * funded shipment; no money is minted, moved or separately escrowed here. */
    public static FiniteGoodsIntakeReceipt reserveNext(OriginalSource source,SourceView savedSource,CityLifeState city,
            CityLifeState savedCity,FiniteGoodsAdmission admission,boolean commissionedRoute,long maximumPayment){
        if(maximumPayment<0||maximumPayment>CityLifeState.MAX_MONEY||!commissionedRoute
                ||!previousComplete(source,savedSource,city,savedCity,admission))return null;
        var business=city.business(admission.destination());
        if(business==null)return null;
        long budget=Math.min(business.cash(),maximumPayment);
        int demand=Math.min(city.finiteGoodsSupplyDemand(admission),savedCity.finiteGoodsSupplyDemand(admission));
        for(int quantity=demand;quantity>0;quantity--){
            var receipt=source.quote(admission,quantity,budget);
            if(!admission.matches(receipt)||receipt.quantity()!=quantity||receipt.payment()>budget
                    ||source.evidence(receipt)!=CitySupplyRecovery.Source.NOT_RESERVED
                    ||savedSource.evidence(receipt)!=CitySupplyRecovery.Source.NOT_RESERVED
                    ||city.quoteFiniteGoodsIntake(receipt,admission)!=FiniteGoodsIntakeResult.ACCEPTED
                    ||savedCity.quoteFiniteGoodsIntake(receipt,admission)!=FiniteGoodsIntakeResult.ACCEPTED)continue;
            return source.reserve(receipt)?receipt:null;
        }
        return null;
    }

    /** One ordered transition using the existing cross-save recovery policy.
     * After a write, persist that original owner and independently re-read both
     * primaries. Dirty flags or this result never authorize the next write.
     * Missing or conflicting primary evidence blocks both owners. */
    public static Result step(OriginalSource source,SourceView savedSource,CityLifeState city,CityLifeState savedCity,
                               FiniteGoodsIntakeReceipt receipt,FiniteGoodsAdmission admission,boolean commissionedRoute){
        if(!commissionedRoute||!mapped(source,city,admission)||!mapped(savedSource,savedCity,admission)
                ||!admission.matches(receipt))return blocked();
        var decision=CitySupplyRecovery.next(new CitySupplyRecovery.Evidence(source.evidence(receipt),
                savedSource.evidence(receipt),receiverEvidence(city,receipt),receiverEvidence(savedCity,receipt),
                source.canAcknowledge(receipt),city.quoteFiniteGoodsIntake(receipt,admission)==FiniteGoodsIntakeResult.ACCEPTED));
        return switch(decision){
            case APPLY_RECEIVER -> city.settleFiniteGoodsIntake(receipt,admission)==FiniteGoodsIntakeResult.ACCEPTED
                    ?new Result(decision,true,false):blocked();
            case ACKNOWLEDGE_SOURCE -> source.acknowledgeDurableIntake(receipt)
                    ?new Result(decision,false,true):blocked();
            default -> new Result(decision,false,false);
        };
    }

    private static Result blocked(){return new Result(CitySupplyRecovery.Decision.BLOCKED,false,false);}
}
