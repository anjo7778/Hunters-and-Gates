package com.huntersandgates.test;

import com.nexshey.huntersociety.data.*;
import net.minecraft.server.MinecraftServer;
import java.util.*;

/** Passive exact native income, purchase receipts and seller boundaries.
 * Never changes a wallet, equipment, inventory, fare or original clock. */
final class NativeSocietyPaidHunterIncomeObservation implements NativeMarketIncomeObservation.Observer,AutoCloseable {
    private static final class Balance {
        final SocietyHunterProfile profile;final long before;long expected,purchases,sales;
        Balance(SocietyHunterProfile profile,long expected){this.profile=profile;before=profile.marketGold;this.expected=expected;purchases=profile.marketPurchases;sales=profile.marketSales;}
    }
    private final MinecraftServer server;private final HunterSocietySavedData data;private final SocietyHunterProfile profile;
    private final long paidBalance;private final boolean allProfiles;
    private final Map<UUID,Balance> pending=new LinkedHashMap<>();private final Map<String,Integer> stocks=new HashMap<>();
    private long credited,totalCredited,focusNet,events,cycle,purchaseGold;private boolean inside,purchasing;private String problem;
    private HunterMarketWorldState.NpcListing seller;
    NativeSocietyPaidHunterIncomeObservation(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile profile,long paidBalance){this(server,data,profile,paidBalance,false);}
    NativeSocietyPaidHunterIncomeObservation(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile profile,long paidBalance,boolean allProfiles){
        this.server=server;this.data=data;this.profile=profile;this.paidBalance=paidBalance;this.allProfiles=allProfiles;
        if(profile.marketGold!=paidBalance||paidBalance<=0)throw new IllegalArgumentException("Original paid Hunter balance is not established");
        NativeMarketIncomeObservation.register(server,this);
    }
    /** Passive all-profile first-day observation has no paid focal Hunter.
     * Every original per-profile income, purchase, stock and seller boundary
     * remains checked; no wallet or native market input is changed. */
    NativeSocietyPaidHunterIncomeObservation(MinecraftServer server,HunterSocietySavedData data){
        this.server=Objects.requireNonNull(server);this.data=Objects.requireNonNull(data);
        this.profile=null;this.paidBalance=0;this.allProfiles=true;
        NativeMarketIncomeObservation.register(server,this);
    }
    public void before(long cycle){
        if(problem!=null)return;
        if(inside||profile!=null&&(data.getHunterProfile(profile.hunterId)!=profile||profile.status==HunterLifeStatus.DEAD||profile.marketGold!=balance())){
            problem="Paid Hunter identity, lifetime, balance or native market call ownership changed";return;
        }
        inside=true;purchasing=false;this.cycle=cycle;pending.clear();stocks.clear();seller=null;
        try{
            for(var current:allProfiles?data.allHunterProfiles():List.of(profile)){
                if(current==null||current.hunterId==null||data.getHunterProfile(current.hunterId)!=current)throw new IllegalStateException("Noncanonical original native profile");
                long before=current.marketGold,expected=before;
                if(current.status!=HunterLifeStatus.DEAD){
                    long opening=before>0?before:Math.max(300,Math.max(Math.multiplyExact(current.dailySalary,6),current.marketValue/8));
                    long cap=Math.max(2000,Math.addExact(Math.multiplyExact(current.marketValue,2),Math.multiplyExact(current.dailySalary,30)));
                    expected=Math.min(cap,Math.addExact(opening,Math.max(20,current.dailySalary)));
                }
                if(pending.putIfAbsent(current.hunterId,new Balance(current,expected))!=null)throw new IllegalStateException("Duplicate original native market profile");
            }
        }catch(RuntimeException error){problem=error.toString();}
    }
    public void purchasesBegin(){
        if(problem!=null)return;
        if(!inside||purchasing){problem="Native pre-purchase income boundary changed";return;}
        for(var value:pending.values()){
            if(value.profile.marketGold!=value.expected){problem="Original native income differs before purchases for "+value.profile.hunterId;return;}
            if(value.profile==profile)credited=Math.addExact(credited,Math.subtractExact(value.expected,value.before));
        }
        for(var item:data.hunterMarketState().officialItems())stocks.put(item.itemId,item.stock);
        purchasing=true;
    }
    private Balance buyer(String name,long price){
        var candidates=pending.values().stream().filter(b->Objects.equals(b.profile.name,name)&&b.profile.marketGold==Math.subtractExact(b.expected,price)&&b.profile.marketPurchases==Math.addExact(b.purchases,1)).toList();
        if(candidates.size()>1)throw new IllegalStateException("Ambiguous original native purchase identity: "+name);
        if(candidates.isEmpty()&&allProfiles)throw new IllegalStateException("Missing original native purchase identity: "+name);
        return candidates.isEmpty()?null:candidates.getFirst();
    }
    public void seller(Object raw,long amount){
        if(problem!=null)return;
        try{
            if(!inside||!purchasing||seller!=null)throw new IllegalStateException("Unexpected original seller boundary");
            seller=(HunterMarketWorldState.NpcListing)raw;
            if(seller==null||amount<=0||amount!=seller.askingPrice||!seller.open(cycle))throw new IllegalStateException("Original seller price or listing changed");
            var nativeSeller=seller.sellerHunterId==null?null:data.getHunterProfile(seller.sellerHunterId);
            var tracked=nativeSeller==null?null:pending.get(nativeSeller.hunterId);
            if(tracked!=null){tracked.expected=Math.addExact(tracked.expected,amount);tracked.sales=Math.addExact(tracked.sales,1);}
        }catch(RuntimeException error){problem=error.toString();}
    }
    public void transaction(Object raw){
        if(problem!=null)return;
        try{
            if(!inside||!purchasing)throw new IllegalStateException("Unexpected original market receipt boundary");
            var transaction=(HunterMarketWorldState.Transaction)raw;
            if(transaction.cycle!=cycle||transaction.quantity!=1||transaction.price<=0)throw new IllegalStateException("Original market receipt fields changed");
            var buyer=buyer(transaction.buyerName,transaction.price);
            if(transaction.source.equals("NPC_OFFICIAL")){
                var item=data.hunterMarketState().getOfficialItem(transaction.itemId);var before=stocks.get(transaction.itemId);
                if(seller!=null||item==null||before==null||before<=0||item.stock!=before-1||item.currentPrice!=transaction.price
                        ||!transaction.sellerName.equals("Official Hunter Shop"))throw new IllegalStateException("Original official purchase lacks its exact native price and stock decrement");
                stocks.put(transaction.itemId,item.stock);
            }else if(transaction.source.equals("NPC_SECOND_HAND")){
                if(seller==null||!seller.itemId.equals(transaction.itemId)||seller.askingPrice!=transaction.price
                        ||!Objects.equals(seller.sellerName,transaction.sellerName)||!seller.status.equals("SOLD")
                        ||data.hunterMarketState().getNpcListing(seller.id)!=null)throw new IllegalStateException("Original secondhand receipt lacks its actual sold listing and seller credit");
                seller=null;
            }else throw new IllegalStateException("Unrecognized native market receipt during paid travel: "+transaction.source);
            if(buyer!=null){buyer.expected=Math.subtractExact(buyer.expected,transaction.price);buyer.purchases=Math.addExact(buyer.purchases,1);purchaseGold=Math.addExact(purchaseGold,transaction.price);}
        }catch(RuntimeException error){problem=error.toString();}
    }
    public void after(long cycle){
        if(problem!=null)return;
        if(!inside||!purchasing||seller!=null||this.cycle!=cycle){problem="Native market call boundaries changed";return;}
        if(allProfiles&&data.allHunterProfiles().size()!=pending.size()){problem="Native market changed the observed profile set";return;}
        long totalDelta=0,focusDelta=0;
        for(var value:pending.values()){
            if(data.getHunterProfile(value.profile.hunterId)!=value.profile||value.profile.marketGold!=value.expected
                    ||value.profile.marketPurchases!=value.purchases||value.profile.marketSales!=value.sales){
                problem="Original native market income/receipt delta differs for "+value.profile.hunterId+": before="+value.before+" expected="+value.expected+" actual="+value.profile.marketGold;return;
            }
            long delta=Math.subtractExact(value.expected,value.before);totalDelta=Math.addExact(totalDelta,delta);if(value.profile==profile)focusDelta=delta;
        }
        focusNet=Math.addExact(focusNet,focusDelta);totalCredited=Math.addExact(totalCredited,totalDelta);events++;inside=false;
        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_PAID_HUNTER_INCOME cycle={} focus_after={} exact_income={} exact_all_profiles_market_net={} receipt_purchase_gold={} profiles={} events={}",cycle,profile==null?0:profile.marketGold,credited,totalCredited,purchaseGold,pending.size(),events);
    }
    long balance(){return Math.addExact(paidBalance,focusNet);}long credited(){return credited;}long totalCredited(){return totalCredited;}long purchaseGold(){return purchaseGold;}long events(){return events;}String problem(){return problem;}
    public void close(){NativeMarketIncomeObservation.remove(server,this);}
}
