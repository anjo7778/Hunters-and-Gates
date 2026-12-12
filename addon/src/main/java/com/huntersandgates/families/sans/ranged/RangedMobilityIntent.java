package com.huntersandgates.families.sans.ranged;

import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;

/** Synchronous actual input context only. It grants no native cast, resource,
 * readiness, target, cooldown or movement permission. No saved/client token. */
final class RangedMobilityIntent {
    enum Mode { QUICK,PRECISE }
    private record Request(ServerPlayer owner,Mode mode){}
    private static final ThreadLocal<Request> ACTIVE=new ThreadLocal<>();
    private RangedMobilityIntent(){}
    static Mode current(ServerPlayer owner){var r=ACTIVE.get();return r!=null&&r.owner()==owner?r.mode():Mode.QUICK;}
    static boolean invoke(ServerPlayer owner,Mode mode,BooleanSupplier actualNativeCast){
        if(owner==null||mode==null||actualNativeCast==null||!owner.server.isSameThread()||ACTIVE.get()!=null)return false;
        ACTIVE.set(new Request(owner,mode));try{return actualNativeCast.getAsBoolean();}finally{ACTIVE.remove();}
    }
}
