package com.huntersandgates.test;
import java.util.IdentityHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
/** Read-only capture of the one actual native Player.doTick movement, before
 * the embedded transport restores its old position. No physics is supplied. */
public final class NativeEntrantMovementObservation implements AutoCloseable {
    public record Frame(ServerLevel level,long tick,Vec3 before,Vec3 after,boolean ground) {}
    private static final IdentityHashMap<ServerPlayer,NativeEntrantMovementObservation> ACTIVE=new IdentityHashMap<>();
    private final ServerPlayer player;
    private Vec3 before;
    private ServerLevel level;
    private Frame frame;
    private NativeEntrantMovementObservation(ServerPlayer player){this.player=player;}
    public static NativeEntrantMovementObservation watch(ServerPlayer player){
        if(!player.server.isSameThread()||!Boolean.getBoolean("huntersgates.npcAegisAcquisition")||!ACTIVE.isEmpty())
            throw new IllegalStateException("Movement observation requires its single explicit native entrant");
        var result=new NativeEntrantMovementObservation(player);ACTIVE.put(player,result);return result;
    }
    public static void beforeNativeTick(ServerPlayer player){
        var active=ACTIVE.get(player);if(active==null)return;
        active.before=player.position();active.level=player.serverLevel();active.frame=null;
    }
    public static void afterNativeTick(ServerPlayer player){
        var active=ACTIVE.get(player);if(active==null||active.before==null)return;
        if(active.level==player.serverLevel())active.frame=new Frame(active.level,active.level.getGameTime(),
                active.before,player.position(),player.onGround());
        active.before=null;
    }
    public Frame poll(){var result=frame;frame=null;return result;}
    @Override public void close(){if(ACTIVE.get(player)==this)ACTIVE.remove(player);frame=null;before=null;}
}
