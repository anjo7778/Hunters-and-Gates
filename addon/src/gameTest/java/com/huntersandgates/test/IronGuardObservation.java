package com.huntersandgates.test;

import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.NativeCastCommits;
import com.nexshey.huntersociety.combat.HunterCombatMovementManager;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.solocraft.entity.HunterEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Passive observations of the unchanged original Iron campaign only.
 * No damage, resource, movement, admission, RNG or proof writes. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class IronGuardObservation {
    private static final Map<UUID,Integer> OBSERVED=new HashMap<>();
    private IronGuardObservation(){}
    public static void open(HunterEntity actor){OBSERVED.put(actor.getUUID(),0);}
    public static void close(UUID actor){OBSERVED.remove(actor);}
    private static boolean take(HunterEntity actor){
        var n=OBSERVED.get(actor.getUUID());
        if(n==null||n>=2000)return false;
        OBSERVED.put(actor.getUUID(),n+1);return true;
    }
    public static void frame(HunterEntity actor){
        if(actor.level().getGameTime()%20!=0||!take(actor))return;
        var tag=actor.getPersistentData();var target=actor.getTarget();
        LogUtils.getLogger().info("HG_IRON_OBSERVE_FRAME body={} tick={} pos={} health={}/{} fatigue={} intent={} intent_until={} target={} distance={} active={} nearest={}",
                actor.getUUID(),actor.level().getGameTime(),actor.position(),actor.getHealth(),actor.getMaxHealth(),tag.getInt("hs_ai_fatigue"),
                tag.getString(HunterCombatMovementManager.TAG_INTENT),tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL),
                target,target==null?-1:actor.distanceTo(target),PowerRuntime.activeTechniques(actor,PowerCatalog.Operator.BARRIER,PowerCatalog.Operator.AUTOMATIC_DEFENSE),
                actor.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,actor.getBoundingBox().inflate(16),
                    enemy->enemy.isAlive()&&enemy.getTarget()==actor).stream().sorted(java.util.Comparator.comparingDouble(actor::distanceToSqr))
                    .limit(4).map(enemy->enemy.getUUID()+":"+actor.distanceTo(enemy)+":"+enemy.getHealth()).toList());
    }
    public static void payment(HunterEntity actor,NativeCastCommits.Receipt receipt){
        if(!take(actor))return;var target=actor.getTarget();
        LogUtils.getLogger().info("HG_IRON_OBSERVE_PAYMENT body={} tick={} ability={} event={} pos={} target={} distance={} intent={}",
                actor.getUUID(),actor.level().getGameTime(),receipt.abilityId(),receipt.eventId(),actor.position(),target,
                target==null?-1:actor.distanceTo(target),actor.getPersistentData().getString(HunterCombatMovementManager.TAG_INTENT));
    }
    private static void damage(LivingIncomingDamageEvent event,String phase){
        if(!(event.getEntity() instanceof HunterEntity actor)||!take(actor))return;
        var source=event.getSource().getEntity();
        LogUtils.getLogger().info("HG_IRON_OBSERVE_DAMAGE phase={} body={} tick={} amount={} cancelled={} source={} distance={} active={}",
                phase,actor.getUUID(),actor.level().getGameTime(),event.getAmount(),event.isCanceled(),source,
                source==null?-1:actor.distanceTo(source),PowerRuntime.activeTechniques(actor,PowerCatalog.Operator.BARRIER,PowerCatalog.Operator.AUTOMATIC_DEFENSE));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true)
    public static void before(LivingIncomingDamageEvent event){damage(event,"before");}
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void after(LivingIncomingDamageEvent event){damage(event,"after");}
}
