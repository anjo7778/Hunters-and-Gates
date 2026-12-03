package com.huntersandgates.families.sans;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.EventContext;
import yesman.epicfight.api.event.types.entity.TakeDamageEvent;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

/** Observe original native combat outcomes. Never issues attacks, changes their
 * damage, cancels an animation, or changes a native skill/resource container. */
public final class OsteoforgeNativeEvidence {
    private record Hit(DamageSource damage,long tick,float health,SansOsteoforgeEvidence.HitWitness witness){}
    private static final Map<LivingEntity,ArrayDeque<Hit>> HITS=new WeakHashMap<>();
    private static final Map<TakeDamageEvent.Income,OsteoforgeManifestation.Request> GUARDS=new WeakHashMap<>();
    private static boolean registered;
    private OsteoforgeNativeEvidence(){}

    static synchronized void register(IEventBus bus){
        if(registered)return;
        SansOsteoforgeEvidence.bindValidator(OsteoforgeNativeEvidence::current);
        NeoForge.EVENT_BUS.register(OsteoforgeNativeEvidence.class);
        bus.addListener(OsteoforgeNativeEvidence::setup);
        registered=true;
    }
    private static void setup(FMLCommonSetupEvent event){
        event.enqueueWork(()->{
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.registerContextAwareEvent(
                    OsteoforgeNativeEvidence::beforeGuard,"huntersgates:osteoforge_guard_before",Integer.MAX_VALUE);
            // Original GuardSkill resolves at priority 1 and cancels a successful
            // block. The final context-aware observer still receives that result.
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.registerContextAwareEvent(
                    OsteoforgeNativeEvidence::afterGuard,"huntersgates:osteoforge_guard_after",Integer.MIN_VALUE);
        });
    }
    private static boolean current(ServerPlayer owner,UUID source,long generation,String form){
        return generation>0&&OsteoforgeManifestation.current(owner).filter(c->c.getUUID().equals(source)
                &&c.manifested()&&c.generation()==generation&&c.form().map(f->name(f).equals(form)).orElse(false)).isPresent();
    }
    private static String name(OsteoforgeNativeForms.Form form){return form.name().toLowerCase(Locale.ROOT);}
    private static OsteoforgeManifestation.Request current(ServerPlayer owner){
        return OsteoforgeManifestation.request(owner.getMainHandItem()).filter(r->r.owner().equals(owner.getUUID())
                &&current(owner,r.source(),r.generation(),name(r.form()))).orElse(null);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void beforeHit(LivingDamageEvent.Pre event){
        if(!(event.getSource() instanceof EpicFightDamageSource damage)||damage.getAnimation()==null
                ||!(damage.getEntity() instanceof ServerPlayer owner)||damage.getDirectEntity()!=owner
                ||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0
                ||!ItemStack.matches(damage.getUsedItem(),owner.getMainHandItem()))return;
        var request=current(owner);if(request==null)return;
        var witness=SansOsteoforgeEvidence.captureHit(owner,event.getEntity(),name(request.form()),request.source(),request.generation());
        if(witness==null)return;
        long tick=owner.level().getGameTime();
        if(!HITS.containsKey(event.getEntity())&&HITS.size()>=512)return;
        var pending=HITS.computeIfAbsent(event.getEntity(),ignored->new ArrayDeque<>());
        pending.removeIf(hit->hit.tick()!=tick);
        if(pending.size()>=8)return;
        pending.addLast(new Hit(damage,tick,event.getEntity().getHealth(),witness));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void afterHit(LivingDamageEvent.Post event){
        var pending=HITS.get(event.getEntity());if(pending==null)return;
        Hit match=null;
        for(var iterator=pending.descendingIterator();iterator.hasNext();){
            var hit=iterator.next();
            if(hit.damage()==event.getSource()){match=hit;iterator.remove();break;}
        }
        if(pending.isEmpty())HITS.remove(event.getEntity());
        if(match==null||match.tick()!=event.getEntity().level().getGameTime())return;
        double actual=Math.min(event.getNewDamage(),Math.max(0,match.health()-event.getEntity().getHealth()));
        if(Double.isFinite(actual)&&actual>0)SansOsteoforgeEvidence.paidHit(match.witness(),actual);
    }
    private static void beforeGuard(TakeDamageEvent.Income event,EventContext context){
        if(!(event.getEntityPatch() instanceof ServerPlayerPatch patch))return;
        var request=current(patch.getOriginal());
        if(request!=null&&GUARDS.size()<128)GUARDS.put(event,request);
    }
    private static void afterGuard(TakeDamageEvent.Income event,EventContext context){
        var request=GUARDS.remove(event);
        if(request==null||!event.isCanceled()||event.getResult()!=AttackResult.ResultType.BLOCKED
                ||!(event.getEntityPatch() instanceof ServerPlayerPatch patch)
                ||!(event.getDamageSource().getEntity() instanceof LivingEntity attacker))return;
        SansOsteoforgeEvidence.paidDefense(patch.getOriginal(),attacker,name(request.form()),request.source(),request.generation(),event.getDamage());
    }
    static void switched(ServerPlayer owner,OsteoforgeNativeForms.Form from,OsteoforgeNativeForms.Form to,UUID source,long generation){
        var threats=com.huntersandgates.platform.PowerTargets.hostiles(owner,24,1);
        if(!threats.isEmpty())SansOsteoforgeEvidence.safeSwitch(owner,threats.getFirst(),name(from),name(to),source,generation);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){HITS.clear();GUARDS.clear();}
}
