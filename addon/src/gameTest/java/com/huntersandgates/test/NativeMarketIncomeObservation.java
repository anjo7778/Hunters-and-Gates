package com.huntersandgates.test;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;

/** Passive original native market call boundaries; no native dependency or
 * economic mutation. An observer is scoped to one explicit disposable fixture. */
public final class NativeMarketIncomeObservation {
    public interface Observer {void before(long cycle);void after(long cycle);
        default void purchasesBegin(){} default void transaction(Object transaction){} default void seller(Object listing,long amount){}
    }
    private static final ThreadLocal<Observer> CURRENT=new ThreadLocal<>();
    public static void purchasesBegin(){var observer=CURRENT.get();if(observer!=null)observer.purchasesBegin();}
    public static void transaction(Object transaction){var observer=CURRENT.get();if(observer!=null)observer.transaction(transaction);}
    public static void seller(Object listing,long amount){var observer=CURRENT.get();if(observer!=null)observer.seller(listing,amount);}
    private static final Map<MinecraftServer,Observer> ACTIVE=new WeakHashMap<>();
    private NativeMarketIncomeObservation(){}
    public static void register(MinecraftServer server,Observer observer){
        if(ACTIVE.putIfAbsent(server,observer)!=null)throw new IllegalStateException("Competing native income observation");
    }
    public static void remove(MinecraftServer server,Observer observer){ACTIVE.remove(server,observer);if(CURRENT.get()==observer)CURRENT.remove();}
    public static void observe(MinecraftServer server,long cycle,boolean before){
        var observer=ACTIVE.get(server);if(observer!=null){if(before){CURRENT.set(observer);observer.before(cycle);}else{try{observer.after(cycle);}finally{CURRENT.remove();}}}
    }
}
