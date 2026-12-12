package com.huntersandgates.platform.extensions;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.util.IdentityHashMap;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

/** One optional observer for an actor coordinator, not another damage or reward
 * owner. Only original FamilyExecution can issue the opaque paid fact after
 * native damage. A source's real funding and consumed exposure remain mandatory.
 * Native sequence capture also works without an optional observer, so normal
 * paid combat can reach the existing mastery owner. No Karma, certificate,
 * ability, independent progression or resource owner is granted here. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class FamilyDamageObservations {
    public interface Subscription extends AutoCloseable { @Override void close(); }
    private static final int MAX_OWNERS=128;
    private static final System.Logger LOG=System.getLogger(FamilyDamageObservations.class.getName());
    private static final IdentityHashMap<LivingEntity,Registration> ACTIVE=new IdentityHashMap<>();
    private static final ThreadLocal<ArrayDeque<Capture>> IN_FLIGHT=new ThreadLocal<>();
    private FamilyDamageObservations(){}
    private static final class Registration implements Subscription {
        final LivingEntity actor;
        final ServerLevel world;
        final UUID session;
        final BooleanSupplier context;
        final Predicate<LivingEntity> boundary;
        final Consumer<FamilyExecution.PaidDamage> sink;
        boolean closed;
        String refusal="none";
        Registration(LivingEntity actor,BooleanSupplier context,Predicate<LivingEntity> boundary,Consumer<FamilyExecution.PaidDamage> sink){
            this.actor=actor;world=(ServerLevel)actor.level();session=PowerCombat.castSession(actor);
            this.context=context;this.boundary=boundary;this.sink=sink;
        }
        boolean live(){
            // Preserve the original order and evaluate every owned predicate
            // at most once. This reason is diagnostic only; it cannot open or
            // restore a subscription or certify a paid outcome.
            String denied=closed?"closed subscription":ACTIVE.get(actor)!=this?"original subscription ownership"
                    :actor.level()!=world?"original world":!world.getServer().isSameThread()?"native server thread"
                    :!actor.isAlive()?"living actor":actor.isRemoved()?"removed actor"
                    :!PowerCombat.isCurrentSession(actor,session)?"original cast session"
                    :world.getEntity(actor.getUUID())!=actor?"original physical body"
                    :actor instanceof ServerPlayer p&&p.server.getPlayerList().getPlayer(p.getUUID())!=p?"original player connection":null;
            if(denied!=null){refusal=denied;return false;}
            try{
                if(!PowerCombat.eligible(actor,PowerFamily.SANS)){refusal="native Sans eligibility";return false;}
                if(!context.getAsBoolean()){refusal="original encounter context";return false;}
                refusal="none";return true;
            }
            catch(RuntimeException invalid){LOG.log(System.Logger.Level.ERROR,"Paid damage observation context failed closed",invalid);close();return false;}
        }
        @Override public void close(){
            if(!world.getServer().isSameThread())throw new IllegalStateException("Paid outcome observation closes on its owning server thread");
            closed=true;ACTIVE.remove(actor,this);
        }
    }
    public static Optional<Subscription> open(LivingEntity actor,BooleanSupplier nativeContext,
            Predicate<LivingEntity> nativeBoundary,Consumer<FamilyExecution.PaidDamage> sink){
        if(actor==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||nativeContext==null||nativeBoundary==null||sink==null||ACTIVE.containsKey(actor)||ACTIVE.size()>=MAX_OWNERS)
            return Optional.empty();
        var registered=new Registration(actor,nativeContext,nativeBoundary,sink);ACTIVE.put(actor,registered);
        if(!registered.live()){
            LOG.log(System.Logger.Level.WARNING,"Original paid damage observation refused for "+actor.getUUID()
                    +" at native tick "+level.getServer().getTickCount()+": "+registered.refusal);
            registered.close();return Optional.empty();
        }return Optional.of(registered);
    }
    static final class Capture implements AutoCloseable {
        final Registration registration;
        final FamilyExecution source;
        final LivingEntity target;
        final int tick;
        final float beforeHealth,beforeAbsorption;
        DamageSource nativeSource;
        DamageContainer nativeContainer;
        int incoming,pre,post;
        float preHealth,preAbsorption,healthDamage,absorbed;
        boolean invalid,closed;
        Capture(Registration registration,FamilyExecution source,LivingEntity target){
            this.registration=registration;this.source=source;this.target=target;
            tick=source.level().getServer().getTickCount();beforeHealth=target.getHealth();beforeAbsorption=target.getAbsorptionAmount();
        }
        @Override public void close(){
            if(closed)return;closed=true;
            var stack=IN_FLIGHT.get();
            if(stack!=null){
                if(stack.peekLast()!=this){invalid=true;for(var capture:stack)capture.invalid=true;}
                stack.removeLastOccurrence(this);if(stack.isEmpty())IN_FLIGHT.remove();
            }
        }
        /** Only one observed original native sequence can authorize a fact.
         * Any reentrant hit on this same physical target disqualifies the outer
         * observation, even if a callback reuses its actor or DamageSource.
         * Native HP/absorption before and after must also exactly agree with
         * the immutable native Post amounts. Never infer reward from net HP. */
        double confirmedDamage(){
            if(invalid||incoming!=1||pre!=1||post!=1||!same(preHealth,beforeHealth)
                    ||!same(preAbsorption,Math.max(0,beforeAbsorption-absorbed))
                    ||!same(target.getHealth(),Math.max(0,preHealth-healthDamage))
                    ||!same(target.getAbsorptionAmount(),preAbsorption))return 0;
            double result=(double)Math.min(preHealth,healthDamage)+Math.min(beforeAbsorption,absorbed);
            return Double.isFinite(result)&&result>0?result:0;
        }
    }
    private static boolean same(float a,float b){
        return Float.isFinite(a)&&Float.isFinite(b)&&Math.abs((double)a-b)<=Math.max(Math.ulp(a),Math.ulp(b))*4.0;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true)
    public static void incoming(LivingIncomingDamageEvent event){
        if(event.getEntity().level().isClientSide)return;var stack=IN_FLIGHT.get();if(stack==null)return;
        for(var capture:stack)if(capture.target==event.getEntity()){
            if(++capture.incoming!=1||event.isCanceled()||event.getSource().getEntity()!=capture.source.actor())capture.invalid=true;
            else{capture.nativeSource=event.getSource();capture.nativeContainer=event.getContainer();}
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void beforeHealth(LivingDamageEvent.Pre event){
        if(event.getEntity().level().isClientSide)return;var stack=IN_FLIGHT.get();if(stack==null)return;
        for(var capture:stack)if(capture.target==event.getEntity()){
            if(++capture.pre!=1||event.getContainer()!=capture.nativeContainer||event.getSource()!=capture.nativeSource)capture.invalid=true;
            capture.preHealth=event.getEntity().getHealth();capture.preAbsorption=event.getEntity().getAbsorptionAmount();
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void afterHealth(LivingDamageEvent.Post event){
        if(event.getEntity().level().isClientSide)return;var stack=IN_FLIGHT.get();if(stack==null)return;
        for(var capture:stack)if(capture.target==event.getEntity()){
            if(++capture.post!=1||event.getSource()!=capture.nativeSource)capture.invalid=true;
            capture.healthDamage=event.getNewDamage();capture.absorbed=event.getReduction(DamageContainer.Reduction.ABSORPTION);
            if(!Float.isFinite(capture.healthDamage)||capture.healthDamage<0||!Float.isFinite(capture.absorbed)||capture.absorbed<0)capture.invalid=true;
        }
    }
    /** Fix the optional observing registration and permitted original body
     * BEFORE the actual native hit. Actual native damage confirmation does
     * not depend on that optional watch. Callbacks cannot arm a retroactive
     * observer or replace the original single incoming/pre/post sequence. */
    static Capture capture(FamilyExecution source,LivingEntity target){
        if(source==null||target==null||!source.family().equals("sans")||!source.paidSource()
                ||target.level()!=source.level()||!target.isAlive()||target.isRemoved()
                ||source.level().getEntity(target.getUUID())!=target
                ||!Float.isFinite(target.getHealth())||target.getHealth()<=0
                ||!Float.isFinite(target.getAbsorptionAmount())||target.getAbsorptionAmount()<0
                ||source.lease().nativeCastIdentity()==null)return null;
        var registration=ACTIVE.get(source.actor());
        try{
            if(registration!=null&&(!registration.live()||!registration.boundary.test(target)))registration=null;
        }
        catch(RuntimeException invalid){LOG.log(System.Logger.Level.ERROR,"Optional paid damage observation boundary failed closed",invalid);registration.close();registration=null;}
        var stack=IN_FLIGHT.get();
        if(stack!=null&&stack.size()>=16){for(var capture:stack)capture.invalid=true;return null;}
        if(stack==null){stack=new ArrayDeque<>();IN_FLIGHT.set(stack);}
        var capture=new Capture(registration,source,target);stack.addLast(capture);return capture;
    }
    static void complete(Capture capture,FamilyExecution.PaidDamage fact){
        if(capture==null||fact==null||capture.registration==null||!capture.registration.live()||!fact.matches(capture.source,capture.target,capture.tick))return;
        // Observers receive facts only. Their exceptions cannot refund a real
        // payment, retry a consumed exposure or alter already applied damage.
        try{capture.registration.sink.accept(fact);}catch(RuntimeException invalid){
            LOG.log(System.Logger.Level.ERROR,"Paid damage observer failed after actual native damage",invalid);capture.registration.close();
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var registration:List.copyOf(ACTIVE.values()))if(registration.world.getServer()==event.getServer()&&!registration.live())registration.close();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var registration:List.copyOf(ACTIVE.values()))if(registration.world.getServer()==event.getServer())registration.close();
        IN_FLIGHT.remove();
    }
}
