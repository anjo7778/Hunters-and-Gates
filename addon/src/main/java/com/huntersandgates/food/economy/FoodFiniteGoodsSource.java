package com.huntersandgates.food.economy;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.FiniteGoodsSupplyCoordinator;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/** Non-food intake view of the original Food owner. All inventory, invoices,
 * courier reservations, sequence allocation and acknowledgements stay in that
 * owner. A native caller supplies authenticated destination geometry and live
 * driver eligibility; neither callback is permission to skip physical arrival
 * or independently decoded primary checkpoints. */
public final class FoodFiniteGoodsSource implements FiniteGoodsSupplyCoordinator.OriginalSource {
    private final FoodEconomy food;
    private final CityLifeState.FiniteGoodsSupplier supplier;
    private final Function<String,FoodEconomy.Position> destinations;
    private final Predicate<UUID> drivers;

    public FoodFiniteGoodsSource(FoodEconomy food,String source,
            Function<String,FoodEconomy.Position> destinations,Predicate<UUID> drivers){
        this.food=Objects.requireNonNull(food);
        this.supplier=supplier(source);
        this.destinations=Objects.requireNonNull(destinations);
        this.drivers=Objects.requireNonNull(drivers);
    }

    public static CityLifeState.FiniteGoodsSupplier supplier(String source){
        return new CityLifeState.FiniteGoodsSupplier(CityLifeState.FINITE_GOODS_VERSION,
                CityLifeState.FiniteGoodsOwner.FOOD_ECONOMY,source);
    }

    /** Exact namespace and commodity conversion. Food uses its original food
     * intake contract and cannot be relabelled as industrial cargo. */
    public static CityLifeState.FiniteGoodsIntakeReceipt receipt(FoodEconomy.CitySupplyManifest manifest){
        if(manifest==null)return null;
        var good=Arrays.stream(CityLifeState.Good.values())
                .filter(value->!value.foodSupply()&&value.item().equals(manifest.commodity())).findFirst().orElse(null);
        return good==null?null:new CityLifeState.FiniteGoodsIntakeReceipt(manifest.sequence(),supplier(manifest.source()),
                manifest.destination(),good,manifest.quantity(),manifest.payment());
    }

    @Override public CityLifeState.FiniteGoodsSupplier supplier(){return supplier;}
    @Override public CityLifeState.FiniteGoodsIntakeReceipt pendingReceipt(){
        return receipt(food.pendingCityGoodsFrom(supplier.source()));
    }
    @Override public CityLifeState.FiniteGoodsIntakeReceipt latestAcknowledgement(){
        return receipt(food.latestCityGoodsAcknowledgement(supplier.source()));
    }

    /** Existing cargo keeps its saved destination even if live mapping changes
     * or disappears. Never reconstruct an old receipt from current geometry. */
    public FoodEconomy.CitySupplyManifest manifest(CityLifeState.FiniteGoodsIntakeReceipt receipt){
        if(!owned(receipt))return null;
        var pending=food.pendingCityGoodsFrom(supplier.source());
        if(receipt.equals(receipt(pending)))return pending;
        var acknowledged=food.latestCityGoodsAcknowledgement(supplier.source());
        return receipt.equals(receipt(acknowledged))?acknowledged:null;
    }

    @Override public CitySupplyRecovery.Source evidence(CityLifeState.FiniteGoodsIntakeReceipt receipt){
        if(!owned(receipt))return CitySupplyRecovery.Source.CONFLICT;
        var original=manifest(receipt);
        if(original!=null)return food.citySupplyEvidence(original);
        // A prospective quote has no saved manifest yet. Only NOT_RESERVED is
        // usable from its current mapping; an older unmatched sequence is a
        // conflict, never evidence of payment, arrival or retirement.
        var position=destinations.apply(receipt.destination());
        if(position==null)return CitySupplyRecovery.Source.CONFLICT;
        try{
            var proposed=new FoodEconomy.CitySupplyManifest(receipt.sequence(),supplier.source(),receipt.destination(),
                    receipt.commodity(),receipt.quantity(),receipt.payment(),position);
            return food.citySupplyEvidence(proposed)==CitySupplyRecovery.Source.NOT_RESERVED
                    ?CitySupplyRecovery.Source.NOT_RESERVED:CitySupplyRecovery.Source.CONFLICT;
        }catch(IllegalArgumentException invalid){return CitySupplyRecovery.Source.CONFLICT;}
    }

    @Override public CityLifeState.FiniteGoodsIntakeReceipt quote(CityLifeState.FiniteGoodsAdmission admission,
            int quantity,long maximumPayment){
        if(admission==null||!supplier.equals(admission.supplier()))return null;
        var position=destinations.apply(admission.destination());
        if(position==null)return null;
        var offer=food.quoteCitySupply(supplier.source(),admission.destination(),position,admission.good().item(),
                quantity,maximumPayment,drivers);
        return offer==null?null:receipt(offer.manifest());
    }

    @Override public boolean reserve(CityLifeState.FiniteGoodsIntakeReceipt receipt){
        if(!owned(receipt))return false;
        var position=destinations.apply(receipt.destination());
        if(position==null)return false;
        var offer=food.quoteCitySupply(supplier.source(),receipt.destination(),position,receipt.commodity(),
                receipt.quantity(),receipt.payment(),drivers);
        return offer!=null&&receipt.equals(receipt(offer.manifest()))
                &&offer.manifest().equals(food.reserveCitySupply(offer,drivers));
    }

    @Override public boolean canAcknowledge(CityLifeState.FiniteGoodsIntakeReceipt receipt){
        var original=manifest(receipt);
        return original!=null&&food.canAcknowledgeCitySupply(original);
    }

    @Override public boolean acknowledgeDurableIntake(CityLifeState.FiniteGoodsIntakeReceipt receipt){
        var original=manifest(receipt);
        return original!=null&&food.acknowledgeDurableCitySupply(original);
    }

    private boolean owned(CityLifeState.FiniteGoodsIntakeReceipt receipt){
        return receipt!=null&&supplier.equals(receipt.supplier());
    }
}
