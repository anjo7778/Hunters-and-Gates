package com.huntersandgates.equipment;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Paid, short-lived, single-hit ward. Never resurrects a dead player or changes a native death policy. */
public final class SoulAnchorWard {
    private record Ward(ServerLevel level,long until){}
    private static final Map<ServerPlayer,Ward> ARMED=new WeakHashMap<>();
    private static boolean eligible(ServerPlayer player){
        return UniqueAegisService.survival(player)&&NativeHunterAccess.isAwakened(player)
            &&!PowerOperations.suppressed(player)&&!PowerOperations.phasing(player);
    }
    public static boolean armed(ServerPlayer player){
        if(!eligible(player))return false;
        var ward=ARMED.get(player);
        return ward!=null&&ward.level()==player.serverLevel()&&player.serverLevel().getGameTime()<ward.until();
    }
    static boolean canArm(ServerPlayer player){return eligible(player)&&!armed(player);}
    static boolean arm(ServerPlayer player,int ticks){
        if(ticks<20||ticks>300||!canArm(player))return false;
        long now=player.serverLevel().getGameTime();
        if(now<0||now>Long.MAX_VALUE-ticks)return false;
        ARMED.put(player,new Ward(player.serverLevel(),now+ticks));
        return true;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void intercept(LivingDamageEvent.Pre event){
        if(!(event.getEntity() instanceof ServerPlayer player)||!armed(player))return;
        float health=player.getHealth(),damage=event.getNewDamage();
        if(!Float.isFinite(health)||!Float.isFinite(damage)||health<=0||damage<health
            ||event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        // Consume before mutating the final health-damage amount. A second hit
        // cannot use the same reservation; ordinary native health/death remains authoritative.
        ARMED.remove(player);
        event.setNewDamage(Math.max(0F,health-1F));
        player.displayClientMessage(Component.literal("Soul Anchor shattered the fatal blow."),true);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player)ARMED.remove(player);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer player)ARMED.remove(player);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event){
        if(event.getOriginal() instanceof ServerPlayer player)ARMED.remove(player);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ARMED.clear();}
    private SoulAnchorWard(){}
}
