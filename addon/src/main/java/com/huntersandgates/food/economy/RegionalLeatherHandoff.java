package com.huntersandgates.food.economy;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeState.FoodIntakeReceipt;
import com.huntersandgates.citylife.CityLifeState.NativeLeatherRelease;
import com.huntersandgates.citylife.CityLifeState.Position;
import java.util.Objects;
import java.util.UUID;

/** One ordered transition of already paid leather into its original native
 * locker. The trusted native adapter supplies independently read primary
 * evidence; this class never writes a chunk or invents a receipt. */
public final class RegionalLeatherHandoff {
    private RegionalLeatherHandoff(){}
    public enum Decision { PREPARE_INTENT, WAIT_INTENT_SAVE, APPLY_NATIVE, WAIT_NATIVE_SAVE,
        CLEAR_STAGED, WAIT_CITY_SAVE, COMPLETE, BLOCKED }
    public record Locker(UUID identity,Position position,String infrastructure,String destination,FoodIntakeReceipt applied){
        public Locker {
            Objects.requireNonNull(identity);Objects.requireNonNull(position);
            Objects.requireNonNull(infrastructure);Objects.requireNonNull(destination);
            if(applied!=null&&(!applied.good().regionalMaterial()||!applied.destination().equals(destination)))
                throw new IllegalArgumentException("Foreign native leather receipt");
        }
    }
    public record Result(Decision decision,boolean cityChanged){}
    private static Result blocked(){return new Result(Decision.BLOCKED,false);}
    private static Result waitFor(Decision d){return new Result(d,false);}

    /** Source acknowledgement and the city staging receipt must both be
     * durable BEFORE a native intent. A missing or ambiguous locker marker
     * is not evidence of non-delivery. Only the actual original identity,
     * exact prior receipt and exact current receipt can authorize replay. */
    public static Result step(FoodEconomy liveFood,FoodEconomy savedFood,CityLifeState city,CityLifeState savedCity,
                              FoodEconomy.CitySupplyManifest manifest,Locker live,Locker saved,boolean commissioned){
        if(!commissioned||manifest==null||!manifest.regionalLeather()||live==null||saved==null
                ||!CitySupplyAdmission.previousComplete(liveFood,savedFood,city,savedCity,manifest.destination(),manifest.source())
                ||liveFood.citySupplyEvidence(manifest)!=CitySupplyRecovery.Source.RETIRED
                ||savedFood.citySupplyEvidence(manifest)!=CitySupplyRecovery.Source.RETIRED)return blocked();
        var receipt=CitySupplyCoordinator.receipt(manifest);
        if(receipt==null||CitySupplyCoordinator.receiverEvidence(city,receipt)!=CitySupplyRecovery.Receiver.APPLIED
                ||CitySupplyCoordinator.receiverEvidence(savedCity,receipt)!=CitySupplyRecovery.Receiver.APPLIED
                ||!live.identity().equals(saved.identity())||!live.position().equals(saved.position())
                ||!live.infrastructure().equals(city.infrastructureFingerprint())
                ||!saved.infrastructure().equals(live.infrastructure())
                ||!receipt.destination().equals(live.destination())||!live.destination().equals(saved.destination()))return blocked();
        var business=city.business(receipt.destination());var disk=savedCity.business(receipt.destination());
        var intent=business.nativeLeatherRelease();var diskIntent=disk.nativeLeatherRelease();
        boolean staged=business.stock().getOrDefault(receipt.good(),0)==receipt.quantity();
        boolean diskStaged=disk.stock().getOrDefault(receipt.good(),0)==receipt.quantity();
        if(intent==null||!intent.receipt().equals(receipt)){
            if(!staged||!diskStaged||!Objects.equals(intent,diskIntent)
                    ||intent!=null&&(!intent.completed()||!intent.locker().equals(live.identity())
                        ||!intent.position().equals(live.position())))return blocked();
            var prior=intent==null?null:intent.receipt();
            if(!Objects.equals(live.applied(),prior)||!Objects.equals(saved.applied(),prior))return blocked();
            return city.beginNativeLeatherRelease(receipt,live.position(),live.identity())
                    ?new Result(Decision.PREPARE_INTENT,true):blocked();
        }
        if(!intent.locker().equals(live.identity())||!intent.position().equals(live.position()))return blocked();
        boolean liveApplied=receipt.equals(live.applied()),savedApplied=receipt.equals(saved.applied());
        boolean liveBefore=Objects.equals(intent.previous(),live.applied()),savedBefore=Objects.equals(intent.previous(),saved.applied());
        if(intent.completed()){
            if(staged||!liveApplied||!savedApplied)return blocked();
            if(intent.equals(diskIntent)&&!diskStaged)return waitFor(Decision.COMPLETE);
            if(diskIntent!=null&&diskStaged&&!diskIntent.completed()&&diskIntent.finish().equals(intent))
                return waitFor(Decision.WAIT_CITY_SAVE);
            return blocked();
        }
        if(!staged||!diskStaged)return blocked();
        if(!intent.equals(diskIntent)){
            boolean old=diskIntent==null?intent.previous()==null:
                    diskIntent.completed()&&diskIntent.receipt().equals(intent.previous())
                    &&diskIntent.position().equals(intent.position())&&diskIntent.locker().equals(intent.locker());
            return old&&liveBefore&&savedBefore?waitFor(Decision.WAIT_INTENT_SAVE):blocked();
        }
        if(liveBefore&&savedBefore)return waitFor(Decision.APPLY_NATIVE);
        if(liveApplied&&savedBefore)return waitFor(Decision.WAIT_NATIVE_SAVE);
        if(liveApplied&&savedApplied)return city.finishNativeLeatherRelease(intent)
                ?new Result(Decision.CLEAR_STAGED,true):blocked();
        return blocked();
    }
}
