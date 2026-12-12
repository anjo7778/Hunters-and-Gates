package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.*;

/** Original native incoming/pre/post + actual HP/absorption sequence only.
 * This passive evidence never alters damage or creates a paid outgoing fact. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedHostileDamageObservation {
    private static final ThreadLocal<ArrayDeque<Scope>> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Conversion> NATIVE_CONVERSION=new ThreadLocal<>();
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> MAGIC_BEAST=
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("sololeveling","magic_beast"));
    private static final StackWalker CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private RangedHostileDamageObservation(){}
    public static final class Scope implements AutoCloseable {
        private final ServerPlayer owner;private final LivingEntity attacker;private final DamageSource source;
        private final UUID session;private final int tick;private final float health,absorption;
        private DamageContainer container;private LivingIncomingDamageEvent originalIncoming;private Conversion conversion;private int incoming,pre,post;
        private float preHealth,preAbsorption,damage,absorbed;private boolean invalid,closed,completed;
        private Scope(ServerPlayer owner,LivingEntity attacker,DamageSource source){
            this.owner=owner;this.attacker=attacker;this.source=source;session=PowerCombat.castSession(owner);tick=owner.server.getTickCount();
            health=owner.getHealth();absorption=owner.getAbsorptionAmount();
        }
        private boolean current(){var stack=ACTIVE.get();return !closed&&!invalid&&stack!=null&&stack.peekLast()==this
                &&(conversion==null||conversion.current(this))
                &&owner.server.isSameThread()&&tick==owner.server.getTickCount()&&PowerCombat.isCurrentSession(owner,session)
                &&RangedCombatRuntime.acceptsHostileKarmaTarget(owner,attacker);}
        private double confirmed(){
            if(!current()||incoming!=1||pre!=1||post!=1||!same(health,preHealth)||!same(preAbsorption,Math.max(0,absorption-absorbed))
                    ||!same(owner.getHealth(),Math.max(0,preHealth-damage))||!same(owner.getAbsorptionAmount(),preAbsorption))return 0;
            double actual=Math.min(preHealth,damage)+(double)Math.min(absorption,absorbed);return Double.isFinite(actual)&&actual>0?actual:0;
        }
        @Override public void close(){
            if(closed)return;closed=true;var stack=ACTIVE.get();if(stack==null)return;
            if(stack.peekLast()!=this)for(var other:stack)other.invalid=true;
            stack.removeLastOccurrence(this);if(stack.isEmpty())ACTIVE.remove();
        }
    }
    /** One exact original SLR event-to-hurt conversion, not a damage fact or
     * general recursion permission. Only its transformed native call site can
     * open it; the actual inner native HP/event sequence still proves damage. */
    public static final class Conversion implements AutoCloseable {
        private final Scope parent;private final DamageSource converted;private Scope child;private boolean closed;
        private Conversion(Scope parent,DamageSource converted){this.parent=parent;this.converted=converted;}
        private boolean canClaim(ServerPlayer owner,DamageSource source,Scope top){
            return !closed&&child==null&&NATIVE_CONVERSION.get()==this&&top==parent&&parent.owner==owner
                    &&source==converted&&!parent.closed&&!parent.completed&&!parent.invalid&&parent.incoming==1&&parent.pre==0&&parent.post==0
                    &&parent.tick==owner.server.getTickCount()&&parent.originalIncoming!=null&&parent.originalIncoming.isCanceled();
        }
        private boolean current(Scope scope){
            var stack=ACTIVE.get();return !closed&&NATIVE_CONVERSION.get()==this&&child==scope&&scope.source==converted
                    &&scope.owner==parent.owner&&!parent.closed&&!parent.completed&&parent.tick==scope.owner.server.getTickCount()
                    &&parent.originalIncoming!=null&&parent.originalIncoming.isCanceled()&&stack!=null&&stack.contains(parent);
        }
        @Override public void close(){
            if(closed)return;closed=true;
            if(NATIVE_CONVERSION.get()==this)NATIVE_CONVERSION.remove();
            else{parent.invalid=true;if(child!=null)child.invalid=true;}
        }
    }
    public static Conversion beginNativeConversion(net.neoforged.bus.api.ICancellableEvent event,net.minecraft.world.level.LevelAccessor world,
            DamageSource original,net.minecraft.world.entity.Entity victim,net.minecraft.world.entity.Entity attacker,DamageSource converted,float amount){
        if(CALLER.getCallerClass()!=net.solocraft.procedures.BeforePlayerHurtProcedure.class||NATIVE_CONVERSION.get()!=null
                ||!(victim instanceof ServerPlayer owner)||!owner.server.isSameThread()||world!=owner.level()
                ||!(event instanceof LivingIncomingDamageEvent incoming)||!incoming.isCanceled()||incoming.getEntity()!=owner
                ||incoming.getSource()!=original||original==null||converted==null||converted==original||!Float.isFinite(amount)||amount<=0
                ||original.is(MAGIC_BEAST)||!converted.is(MAGIC_BEAST))return null;
        var stack=ACTIVE.get();var parent=stack==null?null:stack.peekLast();
        if(parent==null||parent.owner!=owner||parent.originalIncoming!=incoming||parent.container!=incoming.getContainer()
                ||parent.source!=original||parent.attacker!=attacker||original.getEntity()!=attacker||converted.getEntity()!=attacker
                ||converted.getDirectEntity()!=attacker||parent.closed||parent.completed||parent.invalid||parent.incoming!=1||parent.pre!=0||parent.post!=0
                ||parent.tick!=owner.server.getTickCount()||!same(parent.health,owner.getHealth())||!same(parent.absorption,owner.getAbsorptionAmount()))return null;
        var conversion=new Conversion(parent,converted);NATIVE_CONVERSION.set(conversion);return conversion;
    }
    /** Opaque one-use original native fact; callers cannot construct it. */
    public static final class Fact {
        private final Scope scope;private final double actual;private final UUID event=UUID.randomUUID();private boolean consumed;
        private Fact(Scope scope,double actual){this.scope=scope;this.actual=actual;}
        public ServerPlayer owner(){return scope.owner;}public LivingEntity attacker(){return scope.attacker;}
        public UUID event(){return event;}public double actualLost(){return actual;}
        public boolean consume(){if(consumed||!scope.completed||scope.confirmed()!=actual)return false;consumed=true;return true;}
    }
    public static Scope begin(LivingEntity body,DamageSource source){
        // Only the installed wrapper transformed into the real native owner
        // may open this scope. A caller-created event/DTO is not native entry.
        if(!(body instanceof ServerPlayer owner)||source==null
                ||!(source.getEntity() instanceof LivingEntity attacker)||!RangedCombatRuntime.acceptsHostileKarmaTarget(owner,attacker)
                ||!Float.isFinite(owner.getHealth())||owner.getHealth()<=0||!Float.isFinite(owner.getAbsorptionAmount())||owner.getAbsorptionAmount()<0
                ||CALLER.getCallerClass()!=LivingEntity.class)return null;
        boolean reentrant=false;var stack=ACTIVE.get();var conversion=NATIVE_CONVERSION.get();
        // Validate the original still-unmodified parent BEFORE invalidating
        // outer scopes. Untagged, replayed, changed-source and deeper nested
        // calls retain the original conservative recursion refusal.
        boolean converted=conversion!=null&&conversion.canClaim(owner,source,stack==null?null:stack.peekLast());
        if(stack!=null){
            for(var pending:stack)if(pending.owner==owner){pending.invalid=true;reentrant=true;}
            if(stack.size()>=16){for(var pending:stack)pending.invalid=true;return null;}
        }else{stack=new ArrayDeque<>();ACTIVE.set(stack);}
        var scope=new Scope(owner,attacker,source);scope.invalid=reentrant;
        if(reentrant&&converted){conversion.child=scope;scope.conversion=conversion;scope.invalid=false;}
        stack.addLast(scope);return scope;
    }
    public static void complete(Scope scope,boolean nativeAccepted){
        if(CALLER.getCallerClass()!=LivingEntity.class||scope==null||scope.completed||!nativeAccepted)return;
        double actual=scope.confirmed();scope.completed=true;
        if(actual>0)RangedCombatRuntime.confirmedHostileKarma(new Fact(scope,actual));
    }
    private static boolean same(float a,float b){return Float.isFinite(a)&&Float.isFinite(b)&&Math.abs((double)a-b)<=Math.max(Math.ulp(a),Math.ulp(b))*4;}
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true)
    public static void incoming(LivingIncomingDamageEvent event){
        var stack=ACTIVE.get();if(stack==null)return;
        for(var scope:stack)if(scope.owner==event.getEntity()){
            if(++scope.incoming!=1||event.isCanceled()||event.getSource()!=scope.source)scope.invalid=true;
            else{scope.container=event.getContainer();scope.originalIncoming=event;}
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void beforeHealth(LivingDamageEvent.Pre event){
        var stack=ACTIVE.get();if(stack==null)return;
        for(var scope:stack)if(scope.owner==event.getEntity()){
            if(++scope.pre!=1||event.getSource()!=scope.source||event.getContainer()!=scope.container)scope.invalid=true;
            scope.preHealth=scope.owner.getHealth();scope.preAbsorption=scope.owner.getAbsorptionAmount();
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void afterHealth(LivingDamageEvent.Post event){
        var stack=ACTIVE.get();if(stack==null)return;
        for(var scope:stack)if(scope.owner==event.getEntity()){
            if(++scope.post!=1||event.getSource()!=scope.source)scope.invalid=true;
            scope.damage=event.getNewDamage();scope.absorbed=event.getReduction(DamageContainer.Reduction.ABSORPTION);
            if(!Float.isFinite(scope.damage)||scope.damage<0||!Float.isFinite(scope.absorbed)||scope.absorbed<0)scope.invalid=true;
        }
    }
}
