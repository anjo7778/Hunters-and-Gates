package com.huntersandgates.families.sans.ranged;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
/** Synchronous explicit key4 intent only; never a paid/funding/stage token. */
final class RangedGasterIntent {
    private static final ThreadLocal<ServerPlayer> REQUEST=new ThreadLocal<>();
    private RangedGasterIntent(){}
    static boolean requested(ServerPlayer owner){return REQUEST.get()==owner;}
    static boolean invoke(ServerPlayer owner,BooleanSupplier cast){
        if(owner==null||cast==null||!owner.server.isSameThread()||REQUEST.get()!=null)return false;
        REQUEST.set(owner);try{return cast.getAsBoolean();}finally{REQUEST.remove();}
    }
}
