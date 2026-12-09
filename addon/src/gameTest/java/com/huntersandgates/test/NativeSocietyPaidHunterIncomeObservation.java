package com.huntersandgates.test;

import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.MinecraftServer;

/** Passive accounting of the pinned original native daily-income call after
 * an already-paid journey. Never credits a wallet or changes a native clock. */
final class NativeSocietyPaidHunterIncomeObservation implements NativeMarketIncomeObservation.Observer,AutoCloseable {
    private final MinecraftServer server;private final HunterSocietySavedData data;private final SocietyHunterProfile profile;private final long paidBalance;
    private long credited,events,before,expected,cycle;private boolean inside;private String problem;
    NativeSocietyPaidHunterIncomeObservation(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile profile,long paidBalance){
        this.server=server;this.data=data;this.profile=profile;this.paidBalance=paidBalance;
        if(profile.marketGold!=paidBalance||paidBalance<=0)throw new IllegalArgumentException("Original paid Hunter balance is not established");
        NativeMarketIncomeObservation.register(server,this);
    }
    public void before(long cycle){
        if(problem!=null)return;
        if(inside||data.getHunterProfile(profile.hunterId)!=profile||profile.status==HunterLifeStatus.DEAD||profile.marketGold!=balance()){
            problem="Paid Hunter identity, lifetime, balance or native market call ownership changed";return;
        }
        inside=true;this.cycle=cycle;before=profile.marketGold;
        try{
            long cap=Math.max(2000,Math.addExact(Math.multiplyExact(profile.marketValue,2),Math.multiplyExact(profile.dailySalary,30)));
            expected=Math.min(cap,Math.addExact(before,Math.max(20,profile.dailySalary)));
        }catch(RuntimeException error){problem=error.toString();}
    }
    public void after(long cycle){
        if(problem!=null)return;
        if(!inside||this.cycle!=cycle||data.getHunterProfile(profile.hunterId)!=profile||profile.marketGold!=expected){
            problem="Original native market delta differs: before="+before+" expected="+expected+" actual="+profile.marketGold;return;
        }
        credited=Math.addExact(credited,expected-before);events++;inside=false;
        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_PAID_HUNTER_INCOME cycle={} before={} after={} observed_income={} events={}",cycle,before,profile.marketGold,credited,events);
    }
    long balance(){return Math.addExact(paidBalance,credited);}long credited(){return credited;}long events(){return events;}String problem(){return problem;}
    public void close(){NativeMarketIncomeObservation.remove(server,this);}
}
