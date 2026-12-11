package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.PowerProgression;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.procedures.SenseEffectProcedure;

/** Adopted Sans uses real paid perceived evasion, never this native random
 * incoming-damage cancellation/unchecked one-block teleport. All legacy
 * worlds, other families and non-player actors retain their native procedure.
 * This declines the old procedure; it never cancels or changes damage. */
public final class RangedLegacyChanceDodge {
    private static final StackWalker CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final WeakHashMap<ServerPlayer,Long> RETIRED=new WeakHashMap<>();
    private RangedLegacyChanceDodge(){}
    public static boolean retireNative(Entity actor){
        if(!(actor instanceof ServerPlayer p)||!p.server.isSameThread()||!p.isAlive()||p.isRemoved()
                ||p.server.getPlayerList().getPlayer(p.getUUID())!=p||p.serverLevel().getEntity(p.getUUID())!=p
                ||!PowerPolicyServer.healthy(p.server)||PowerPolicyServer.sansRangedVersion(p.server)!=1||!PowerProgression.owns(p,"sans"))return false;
        if(!CALLER.walk(frames->frames.map(StackWalker.StackFrame::getDeclaringClass).dropWhile(type->type==RangedLegacyChanceDodge.class)
                .findFirst().filter(type->type==SenseEffectProcedure.class).isPresent()))return false;
        long before=RETIRED.getOrDefault(p,0L);RETIRED.put(p,before==Long.MAX_VALUE?before:before+1);return true;
    }
    /** Read-only native-call count. Caller-created inputs cannot increment it. */
    public static long observedNativeRetirements(ServerPlayer p){
        return p!=null&&p.server.isSameThread()&&p.server.getPlayerList().getPlayer(p.getUUID())==p?RETIRED.getOrDefault(p,0L):0;
    }
}
