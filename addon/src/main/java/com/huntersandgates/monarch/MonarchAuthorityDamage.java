package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.progression.PowerMasteryEvents;
import java.util.ArrayDeque;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** One original hurt sequence, not a net-health estimate. Reentrant hits on
 * the same body invalidate the outer observation, even with a reused source.
 * This owner performs no damage and creates no payment or victory. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonarchAuthorityDamage {
    private static final StackWalker CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final ThreadLocal<ArrayDeque<Capture>> ACTIVE=new ThreadLocal<>();
    private MonarchAuthorityDamage(){}
    public static final class Original {
        private final DamageSource source;private final double actual;private final boolean lethal;
        private Original(Capture c,double actual){source=c.source;this.actual=actual;lethal=c.target.getHealth()<=0;}
        public DamageSource source(){return source;}public double actual(){return actual;}public boolean lethal(){return lethal;}
    }
    public static final class Capture implements AutoCloseable {
        private final LivingEntity actor,target;private final PowerEngine.StepLease lease;private final ServerLevel world;
        private final int tick;private final float beforeHealth,beforeAbsorption;
        private DamageSource source;private DamageContainer container;private int incoming,pre,post;
        private float preHealth,preAbsorption,healthDamage,absorbed;private boolean invalid,closed,claimed;
        private Capture(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease){
            this.actor=actor;this.target=target;this.lease=lease;world=(ServerLevel)actor.level();
            tick=world.getServer().getTickCount();beforeHealth=target.getHealth();beforeAbsorption=target.getAbsorptionAmount();
        }
        public LivingEntity actor(){return actor;}public LivingEntity target(){return target;}public PowerEngine.StepLease lease(){return lease;}
        private Original claim(){
            var stack=ACTIVE.get();
            if(closed||claimed||invalid||stack==null||stack.peekLast()!=this||incoming!=1||pre!=1||post!=1
                    ||source==null||container==null||source!=container.getSource()
                    ||source.getEntity()!=actor||source.getDirectEntity()!=actor
                    ||!world.getServer().isSameThread()||world.getServer().getTickCount()!=tick
                    ||actor.level()!=world||target.level()!=world||world.getEntity(actor.getUUID())!=actor
                    ||world.getEntity(target.getUUID())!=target||!lease.valid(actor)
                    ||!same(preHealth,beforeHealth)||!same(preAbsorption,Math.max(0,beforeAbsorption-absorbed))
                    ||!same(target.getHealth(),Math.max(0,preHealth-healthDamage))
                    ||!same(target.getAbsorptionAmount(),preAbsorption))return null;
            double actual=(double)Math.min(preHealth,healthDamage)+Math.min(beforeAbsorption,absorbed);
            if(!Double.isFinite(actual)||actual<=0)return null;claimed=true;return new Original(this,actual);
        }
        @Override public void close(){
            if(closed)return;closed=true;var stack=ACTIVE.get();if(stack==null)return;
            if(stack.peekLast()!=this){invalid=true;for(var capture:stack)capture.invalid=true;}
            stack.removeLastOccurrence(this);if(stack.isEmpty())ACTIVE.remove();
        }
    }
    public static Capture begin(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease){
        var caller=CALLER.getCallerClass();return caller==PowerTargets.class||caller==MonarchFrostState.class?capture(actor,target,lease):null;
    }
    /** Only the transformed original Player.attack primary hurt invocation. */
    public static Capture melee(Player actor,Entity target){
        if(CALLER.getCallerClass()!=Player.class||!(target instanceof LivingEntity living))return null;
        for(var ability:PowerRuntime.activeTechniques(actor,PowerCatalog.Operator.TRANSFORMATION)){
            var lease=PowerRuntime.paidMonarchManifestationLease(actor,ability);if(lease!=null)return capture(actor,living,lease);
        }
        return null;
    }
    private static Capture capture(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease){
        if(actor==null||target==null||lease==null||!lease.valid(actor)||!(actor.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||(!MonarchAuthorityTrials.observing(actor)&&!NaturalMonarchProgress.observing(actor))
                ||target.level()!=level||!target.isAlive()||target.isRemoved()||level.getEntity(target.getUUID())!=target
                ||!Float.isFinite(target.getHealth())||target.getHealth()<=0
                ||!Float.isFinite(target.getAbsorptionAmount())||target.getAbsorptionAmount()<0)return null;
        var stack=ACTIVE.get();if(stack!=null&&stack.size()>=16){for(var c:stack)c.invalid=true;return null;}
        if(stack==null){stack=new ArrayDeque<>();ACTIVE.set(stack);}
        var capture=new Capture(actor,target,lease);stack.addLast(capture);return capture;
    }
    /** Read once inside the original operator. Deferred native payment keeps
     * this immutable original fact, never a transferable damage scope. */
    public static Original confirmed(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease){
        if(CALLER.getCallerClass()!=PowerMasteryEvents.class)return null;
        var stack=ACTIVE.get();var c=stack==null?null:stack.peekLast();
        return c!=null&&c.actor==actor&&c.target==target&&c.lease==lease?c.claim():null;
    }
    private static boolean same(float a,float b){return Float.isFinite(a)&&Float.isFinite(b)
            &&Math.abs((double)a-b)<=Math.max(Math.ulp(a),Math.ulp(b))*4.0;}
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true)
    public static void incoming(LivingIncomingDamageEvent event){
        if(event.getEntity().level().isClientSide)return;var stack=ACTIVE.get();if(stack==null)return;
        for(var c:stack)if(c.target==event.getEntity()){
            if(++c.incoming!=1||event.isCanceled()||event.getSource().getEntity()!=c.actor||event.getSource().getDirectEntity()!=c.actor)c.invalid=true;
            else{c.source=event.getSource();c.container=event.getContainer();}
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void beforeHealth(LivingDamageEvent.Pre event){
        if(event.getEntity().level().isClientSide)return;var stack=ACTIVE.get();if(stack==null)return;
        for(var c:stack)if(c.target==event.getEntity()){
            if(++c.pre!=1||event.getContainer()!=c.container||event.getSource()!=c.source)c.invalid=true;
            c.preHealth=event.getEntity().getHealth();c.preAbsorption=event.getEntity().getAbsorptionAmount();
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void afterHealth(LivingDamageEvent.Post event){
        if(event.getEntity().level().isClientSide)return;var stack=ACTIVE.get();if(stack==null)return;
        for(var c:stack)if(c.target==event.getEntity()){
            if(++c.post!=1||event.getSource()!=c.source)c.invalid=true;
            c.healthDamage=event.getNewDamage();c.absorbed=event.getReduction(DamageContainer.Reduction.ABSORPTION);
            if(!Float.isFinite(c.healthDamage)||c.healthDamage<0||!Float.isFinite(c.absorbed)||c.absorbed<0)c.invalid=true;
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.remove();}
}
