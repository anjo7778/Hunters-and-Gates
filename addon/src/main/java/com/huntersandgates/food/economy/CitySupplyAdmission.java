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

    /** Regional enrollment owns future food reservations at this exact
     * destination. Other commodities and other stores keep their existing
     * local behavior; this read-only test never rebinds a supplier. */
    public static boolean localReservationAllowed(FoodEconomy food,String destination){
        return food!=null&&destination!=null&&food.regionalRoutes().stream()
                .noneMatch(route->route.destination().equals(destination)&&route.commodity().equals("food"));
    }

    public static FoodEconomy.CitySupplyManifest reserveNextLocal(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState liveCity,
            CityLifeState savedCity,String destination,String supplier,FoodEconomy.Position position,
            boolean commissionedLocalRoute,Predicate<UUID> driverAllowed){
        if(!localReservationAllowed(liveFood,destination)||!localReservationAllowed(savedFood,destination))return null;
        return reserveNext(liveFood,savedFood,liveCity,savedCity,destination,supplier,position,commissionedLocalRoute,driverAllowed);
    }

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
        return reserveNext(liveFood,savedFood,liveCity,savedCity,destination,supplier,position,
                commissionedLocalRoute,driverAllowed,CityLifeState.MAX_MONEY);
    }

    /** Reserve only the invoice budget left after the native caller has
     * allowed for the actual freight quote. This cap is read-only: it creates
     * no second money reservation and never relaxes original owner barriers. */
    public static FoodEconomy.CitySupplyManifest reserveNext(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState liveCity,
            CityLifeState savedCity,String destination,String supplier,FoodEconomy.Position position,
            boolean commissionedLocalRoute,Predicate<UUID> driverAllowed,long maximumPayment){
        if(maximumPayment<0||maximumPayment>CityLifeState.MAX_MONEY||!commissionedLocalRoute||position==null||driverAllowed==null
                ||!previousComplete(liveFood,savedFood,liveCity,savedCity,destination,supplier))return null;
        var business=liveCity.business(destination);
        // An unsaved retailer purchase, deposit or reopening is not durable
        // demand or funding. Use the intersection of both original owner views.
        long budget=Math.min(maximumPayment,Math.min(business.cash(),savedCity.business(destination).cash()));
        var demand=liveCity.foodSupplyDemand(destination);
        var savedDemand=savedCity.foodSupplyDemand(destination);
        var goods=demand.keySet().stream().sorted(Comparator.<Good>comparingInt(g->business.stock().getOrDefault(g,0))
                .thenComparing(Good::item)).toList();
        for(var good:goods){
            for(int quantity=Math.min(demand.get(good),savedDemand.getOrDefault(good,0));quantity>0;quantity--){
                var offer=liveFood.quoteCitySupply(supplier,destination,position,good.item(),quantity,budget,driverAllowed);
                // A rolled-back live sequence must not reuse an ID allocated
                // by the saved source, even for a different destination.
                if(offer==null||offer.manifest().payment()>budget
                        ||savedFood.citySupplyEvidence(offer.manifest())!=CitySupplyRecovery.Source.NOT_RESERVED)continue;
                var receipt=CitySupplyCoordinator.receipt(offer.manifest());
                if(liveCity.quoteFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY)!=FoodIntakeResult.ACCEPTED
                        ||savedCity.quoteFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY)!=FoodIntakeResult.ACCEPTED)continue;
                return liveFood.reserveCitySupply(offer,driverAllowed);
            }
        }
        return null;
    }
}
