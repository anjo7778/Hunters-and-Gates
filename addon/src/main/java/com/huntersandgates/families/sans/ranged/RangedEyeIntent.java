package com.huntersandgates.families.sans.ranged;

import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;

/** One explicit utility request through the original learned Karma alias.
 * This is neither native payment, learning nor a reusable cast capability. */
final class RangedEyeIntent {
    private static final class Request {final ServerPlayer owner;boolean claimed;Request(ServerPlayer owner){this.owner=owner;}}
    private static final ThreadLocal<Request> REQUEST=new ThreadLocal<>();
    private RangedEyeIntent(){}
    static boolean requested(ServerPlayer owner){var r=REQUEST.get();return r!=null&&r.owner==owner&&!r.claimed;}
    static boolean claim(ServerPlayer owner){if(!requested(owner))return false;REQUEST.get().claimed=true;return true;}
    static boolean invoke(ServerPlayer owner,BooleanSupplier cast){
        if(owner==null||cast==null||!owner.server.isSameThread()||REQUEST.get()!=null)return false;
        REQUEST.set(new Request(owner));try{return cast.getAsBoolean();}finally{REQUEST.remove();}
    }
}
