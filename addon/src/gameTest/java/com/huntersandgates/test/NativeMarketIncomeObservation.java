package com.huntersandgates.test;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;

/** Passive original native market call boundaries; no native dependency or
 * economic mutation. An observer is scoped to one explicit disposable fixture. */
public final class NativeMarketIncomeObservation {
    public interface Observer {void before(long cycle);void after(long cycle);}
    private static final Map<MinecraftServer,Observer> ACTIVE=new WeakHashMap<>();
    private NativeMarketIncomeObservation(){}
    public static void register(MinecraftServer server,Observer observer){
        if(ACTIVE.putIfAbsent(server,observer)!=null)throw new IllegalStateException("Competing native income observation");
    }
    public static void remove(MinecraftServer server,Observer observer){ACTIVE.remove(server,observer);}
    public static void observe(MinecraftServer server,long cycle,boolean before){
        var observer=ACTIVE.get(server);if(observer!=null){if(before)observer.before(cycle);else observer.after(cycle);}
    }
}
