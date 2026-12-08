package com.huntersandgates.food.economy;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeState.FoodIntakeResult;
import com.huntersandgates.citylife.CityLifeState.FoodSupplyAuthority;
import com.huntersandgates.citylife.CityLifeState.Good;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/** Bounded admission of one actual shipment for an already enrolled store.
 * Both saved owners must have been independently decoded from their healthy
 * primary files. The trusted native caller supplies the exact mapped route
 * and an original-driver eligibility predicate. No activation or new owner. */
public final class CitySupplyAdmission {
    private CitySupplyAdmission(){}

    public static boolean previousComplete(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState liveCity,
                                           CityLifeState savedCity,String destination,String supplier){
        if(liveFood==null||savedFood==null||liveCity==null||savedCity==null||destination==null||supplier==null
                ||liveCity.infrastructureFingerprint().isEmpty()
                ||!liveCity.infrastructureFingerprint().equals(savedCity.infrastructureFingerprint())
                ||!liveCity.hasFiniteFoodSupplier(destination,supplier)||!savedCity.hasFiniteFoodSupplier(destination,supplier)
                ||liveFood.pendingCitySupply(destination)!=null||savedFood.pendingCitySupply(destination)!=null)return false;
        var paid=liveFood.latestCitySupplyAcknowledgement(destination);
        if(!Objects.equals(paid,savedFood.latestCitySupplyAcknowledgement(destination)))return false;
        var received=liveCity.business(destination).lastFoodIntake();
        if(!Objects.equals(received,savedCity.business(destination).lastFoodIntake()))return false;
        // A first delivery requires established absence in both decoded
        // ledgers, never missing files or a missing previously allocated ID.
        if(paid==null)return received==null;
        return supplier.equals(paid.source())&&Objects.equals(received,CitySupplyCoordinator.receipt(paid))
                &&liveFood.citySupplyEvidence(paid)==CitySupplyRecovery.Source.RETIRED
                &&savedFood.citySupplyEvidence(paid)==CitySupplyRecovery.Source.RETIRED
                &&CitySupplyCoordinator.receiverEvidence(liveCity,received)==CitySupplyRecovery.Receiver.APPLIED
                &&CitySupplyCoordinator.receiverEvidence(savedCity,received)==CitySupplyRecovery.Receiver.APPLIED;
    }

    /** Lowest-stock eligible food first, then stable commodity identity.
     * Try the largest funded/source-available batch up to the original
     * eight-unit cap; failed offers are entirely read-only. One admission
     * maximum per call, with no fabricated stock or payment escrow. */
    public static FoodEconomy.CitySupplyManifest reserveNext(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState liveCity,
            CityLifeState savedCity,String destination,String supplier,FoodEconomy.Position position,
            boolean commissionedLocalRoute,Predicate<UUID> driverAllowed){
        if(!commissionedLocalRoute||position==null||driverAllowed==null
                ||!previousComplete(liveFood,savedFood,liveCity,savedCity,destination,supplier))return null;
        var business=liveCity.business(destination);
        var demand=liveCity.foodSupplyDemand(destination);
        var goods=demand.keySet().stream().sorted(Comparator.<Good>comparingInt(g->business.stock().getOrDefault(g,0))
                .thenComparing(Good::item)).toList();
        for(var good:goods){
            for(int quantity=demand.get(good);quantity>0;quantity--){
                var offer=liveFood.quoteCitySupply(supplier,destination,position,good.item(),quantity,business.cash(),driverAllowed);
                // A rolled-back live sequence must not reuse an ID allocated
                // by the saved source, even for a different destination.
                if(offer==null||savedFood.citySupplyEvidence(offer.manifest())!=CitySupplyRecovery.Source.NOT_RESERVED)continue;
                var receipt=CitySupplyCoordinator.receipt(offer.manifest());
                if(liveCity.quoteFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY)!=FoodIntakeResult.ACCEPTED)continue;
                return liveFood.reserveCitySupply(offer,driverAllowed);
            }
        }
        return null;
    }

    /** Domain-only regional leather admission. The trusted caller supplies
     * exact currently required quantity and commissioned route evidence.
     * Both primary owners must agree on previous completed receipts. The
     * native adapter deliberately does not call this material admission yet. */
    public static FoodEconomy.CitySupplyManifest reserveRegionalLeather(FoodEconomy liveFood,FoodEconomy savedFood,
            CityLifeState liveCity,CityLifeState savedCity,String destination,String supplier,FoodEconomy.Position position,
            int quantity,boolean commissionedLocalRoute,Predicate<UUID> driverAllowed){
        if(!commissionedLocalRoute||position==null||driverAllowed==null||quantity<1||quantity>3
                ||!previousComplete(liveFood,savedFood,liveCity,savedCity,destination,supplier))return null;
        if(!liveCity.regionalLeatherCleared(destination)||!savedCity.regionalLeatherCleared(destination))return null;
        var property=liveCity.property(destination);var savedProperty=savedCity.property(destination);
        if(property==null||savedProperty==null||!property.kind().equals("GOVERNMENT")
                ||!savedProperty.kind().equals("GOVERNMENT")||property.country()!=savedProperty.country()
                ||property.city()!=savedProperty.city())return null;
        long budget=Math.max(0,Math.min(liveCity.publicBalance(property.country()),
                savedCity.publicBalance(property.country()))-100);
        var offer=liveFood.quoteRegionalLeatherSupply(supplier,destination,position,quantity,budget,driverAllowed);
        if(offer==null||savedFood.citySupplyEvidence(offer.manifest())!=CitySupplyRecovery.Source.NOT_RESERVED)return null;
        var receipt=CitySupplyCoordinator.receipt(offer.manifest());
        if(liveCity.quoteFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY)!=FoodIntakeResult.ACCEPTED
                ||savedCity.quoteFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY)!=FoodIntakeResult.ACCEPTED)return null;
        return liveFood.reserveCitySupply(offer,driverAllowed);
    }
}
