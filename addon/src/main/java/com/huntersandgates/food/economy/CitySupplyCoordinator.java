package com.huntersandgates.food.economy;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeState.FoodIntakeReceipt;
import com.huntersandgates.citylife.CityLifeState.FoodIntakeResult;
import com.huntersandgates.citylife.CityLifeState.FoodSupplyAuthority;
import com.huntersandgates.citylife.CityLifeState.Good;
import java.util.Optional;

/** One ordered mutation of the two existing ledger owners. The trusted
 * server integration must supply independently verified primary evidence,
 * the exact commissioned destination/authority and a completed save barrier.
 * Not a scheduler, network action, backup recovery or automatic activation. */
public final class CitySupplyCoordinator {
    private CitySupplyCoordinator() {}

    public record Result(CitySupplyRecovery.Decision decision,boolean cityChanged,boolean foodChanged) {}

    public static FoodIntakeReceipt receipt(FoodEconomy.CitySupplyManifest manifest){
        if(manifest==null)return null;
        for(var good:Good.values())if(good.foodSupply()&&good.item().equals(manifest.commodity()))
            return new FoodIntakeReceipt(manifest.sequence(),manifest.source(),manifest.destination(),good,manifest.quantity(),manifest.payment());
        return null;
    }

    public static CitySupplyRecovery.Receiver receiverEvidence(CityLifeState city,FoodIntakeReceipt receipt){
        if(city==null)return CitySupplyRecovery.Receiver.UNAVAILABLE;
        if(receipt==null||city.infrastructureFingerprint().isEmpty())return CitySupplyRecovery.Receiver.CONFLICT;
        var business=city.business(receipt.destination());var property=city.property(receipt.destination());
        if(business==null||property==null||business.country()!=property.country()||!receipt.good().admitted(property.kind()))
            return CitySupplyRecovery.Receiver.CONFLICT;
        var previous=business.lastFoodIntake();
        if(previous!=null){
            if(previous.equals(receipt))return CitySupplyRecovery.Receiver.APPLIED;
            if(previous.shipmentSequence()>=receipt.shipmentSequence())return CitySupplyRecovery.Receiver.CONFLICT;
        }
        if(city.businesses().stream().anyMatch(b->b.lastFoodIntake()!=null
                &&b.lastFoodIntake().shipmentSequence()==receipt.shipmentSequence()))return CitySupplyRecovery.Receiver.CONFLICT;
        return CitySupplyRecovery.Receiver.NOT_APPLIED;
    }

    /** Local delivery never owns an attached regional shipment, including
     * its retained terminal receipt after the source has acknowledged it. */
    public static boolean localShipment(FoodEconomy food,FoodEconomy.CitySupplyManifest manifest){
        return food!=null&&manifest!=null&&food.regionalShipment(manifest.sequence()).isEmpty();
    }

    /** The local native adapter must check both original Food owners before
     * settling. An older live copy cannot hide a saved regional attachment.
     * A preexisting unattached local shipment may finish even if its shop was
     * subsequently enrolled for future regional deliveries. */
    public static Result localStep(FoodEconomy food,FoodEconomy savedFood,CityLifeState city,CityLifeState savedCity,
                                   FoodEconomy.CitySupplyManifest manifest,FoodSupplyAuthority authority,boolean commissioned){
        if(!localShipment(food,manifest)||!localShipment(savedFood,manifest))return blocked();
        return step(food,city,manifest,savedFood.citySupplyEvidence(manifest),Optional.ofNullable(savedCity),authority,commissioned);
    }

    /** The actual mapped store must be in finite-delivery mode and still
     * commissioned. Primary source evidence and detached city checkpoint
     * come from the native readers, after a completed save barrier.
     * After any mutation the caller must persist that owner and re-observe
     * both primaries; a return value never itself authorizes the next write. */
    public static Result step(FoodEconomy food,CityLifeState city,FoodEconomy.CitySupplyManifest manifest,
                              CitySupplyRecovery.Source savedSource,Optional<CityLifeState> savedCity,
                              FoodSupplyAuthority authority,boolean commissioned){
        if(food==null||city==null||manifest==null||savedSource==null||savedCity==null
                ||authority!=FoodSupplyAuthority.FINITE_DELIVERY_ONLY||!commissioned)return blocked();
        var receipt=receipt(manifest);
        var diskCity=savedCity.orElse(null);
        if(diskCity==null||!city.infrastructureFingerprint().equals(diskCity.infrastructureFingerprint())
                ||!city.hasFiniteFoodSupplier(manifest.destination(),manifest.source())
                ||!diskCity.hasFiniteFoodSupplier(manifest.destination(),manifest.source()))return blocked();
        var decision=CitySupplyRecovery.next(new CitySupplyRecovery.Evidence(food.citySupplyEvidence(manifest),
                savedSource,receiverEvidence(city,receipt),receiverEvidence(diskCity,receipt),
                food.canAcknowledgeCitySupply(manifest),city.quoteFoodIntake(receipt,authority)==FoodIntakeResult.ACCEPTED));
        return switch(decision){
            case APPLY_RECEIVER -> city.settleFoodIntake(receipt,authority)==FoodIntakeResult.ACCEPTED
                    ?new Result(decision,true,false):blocked();
            case ACKNOWLEDGE_SOURCE -> food.acknowledgeDurableCitySupply(manifest)
                    ?new Result(decision,false,true):blocked();
            default -> new Result(decision,false,false);
        };
    }

    private static Result blocked(){return new Result(CitySupplyRecovery.Decision.BLOCKED,false,false);}
}
