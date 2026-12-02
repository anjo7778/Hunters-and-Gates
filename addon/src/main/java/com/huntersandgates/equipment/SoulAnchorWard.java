package com.huntersandgates.equipment;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Paid, short-lived, single-hit ward. Never resurrects a dead actor or changes a native death policy. */
public final class SoulAnchorWard {
    private record Ward(ServerLevel level,long until,Predicate<LivingEntity> authorized){}
    private static final Map<LivingEntity,Ward> ARMED=new WeakHashMap<>();
    private static boolean eligible(ServerPlayer player){
        return UniqueAegisService.survival(player)&&NativeHunterAccess.isAwakened(player)
            &&!PowerOperations.suppressed(player)&&!PowerOperations.phasing(player);
    }
    private static boolean serverActor(LivingEntity actor){
        return actor!=null&&actor.isAlive()&&!actor.isRemoved()&&actor.level() instanceof ServerLevel level
            &&level.getServer().isSameThread()
            &&!com.huntersandgates.tournament.TournamentSuppression.limited(actor)
            &&!com.huntersandgates.tournament.TournamentService.protectedEntity(actor)
            &&!PowerOperations.suppressed(actor)&&!PowerOperations.phasing(actor);
    }
    public static boolean armed(ServerPlayer player){return eligible(player)&&armedNative(player);}
    /** Read-only check; the same entity, level and authorization must still hold. */
    public static boolean armedNative(LivingEntity actor){
        if(!serverActor(actor))return false;
        var ward=ARMED.get(actor);
        return ward!=null&&ward.level()==actor.level()&&actor.level().getGameTime()<ward.until()
            &&ward.authorized().test(actor);
    }
    static boolean canArm(ServerPlayer player){return eligible(player)&&!armed(player);}
    static boolean arm(ServerPlayer player,int ticks){
        return eligible(player)&&armChecked(player,ticks,a->a instanceof ServerPlayer p&&eligible(p));
    }
    /** Internal nonplayer artifact transaction supplies its native identity authorization. */
    public static boolean armNpc(LivingEntity actor,int ticks,Predicate<LivingEntity> authorized){
        return !(actor instanceof Player)&&armChecked(actor,ticks,authorized);
    }
    private static boolean armChecked(LivingEntity actor,int ticks,Predicate<LivingEntity> authorized){
        if(ticks<20||ticks>300||authorized==null||!serverActor(actor)
                ||!authorized.test(actor)||armedNative(actor))return false;
        long now=actor.level().getGameTime();
        if(now<0||now>Long.MAX_VALUE-ticks)return false;
        ARMED.put(actor,new Ward((ServerLevel)actor.level(),now+ticks,authorized));
        return true;
    }
    public static void forgetNative(LivingEntity actor){ARMED.remove(actor);}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void intercept(LivingDamageEvent.Pre event){
        var actor=event.getEntity();
        if(!armedNative(actor))return;
        float health=actor.getHealth(),damage=event.getNewDamage();
        if(!Float.isFinite(health)||!Float.isFinite(damage)||health<=0||damage<health
            ||event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        // Consume before mutating the final health-damage amount. A second hit
        // cannot use the same reservation; ordinary native health/death remains authoritative.
        ARMED.remove(actor);
        event.setNewDamage(Math.max(0F,health-1F));
        if(actor instanceof ServerPlayer player)player.displayClientMessage(Component.literal("Soul Anchor shattered the fatal blow."),true);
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
