package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.util.ArrayDeque;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;

/** Non-spendable observations at the actual native regeneration callback.
 * Native base and existing stage gains are separate. Login, refunds, death,
 * reservoir refresh and arbitrary tick-to-tick MP changes are never samples.
 * Only a paid Manifestation interval can add a separate bounded increment
 * after the native stage. That increment never enters either recovery rate.
 * Staged only; real callback ordering and native profiles remain unqualified. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedNativeRecovery {
    private static final int WINDOW=20,MAX_EVENTS=64,MAX_ACTORS=128,MAX_OPEN=16;
    private static final StackWalker WALKER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final WeakHashMap<ServerPlayer,History> HISTORY=new WeakHashMap<>();
    // Present only within the original callback's try/finally. A nested call
    // must invalidate its outer observation: otherwise its actual gain would
    // also appear in that outer delta and could be counted twice.
    private static final WeakHashMap<ServerPlayer,Scope> OPEN=new WeakHashMap<>();
    private record Gain(int tick,double base,double stage,double bonus){}
    private record Bank(int tick,double actual){}
    private static final class History {
        final ServerLevel world;
        final UUID session;
        final int started;
        final ArrayDeque<Gain> gains=new ArrayDeque<>();
        final ArrayDeque<Bank> banks=new ArrayDeque<>();
        int last,unavailableUntil;
        long revision;
        History(ServerPlayer owner,UUID session,int tick){world=owner.serverLevel();this.session=session;started=last=tick;}
    }
    /** Actual current native resource readings plus the previous complete
     * native-second recovery window. These are observations, never future cash. */
    public static final class Snapshot {
        private final ServerPlayer body;
        private final ServerLevel world;
        private final int tick;
        private final UUID session;
        private final History history;
        private final long revision;
        private final double bank,maximum,base,stage,bonus;
        private final boolean complete;
        private final OptionalDouble net;
        private Snapshot(ServerPlayer body,History history,int tick,double bank,double maximum,double base,double stage,double bonus,
                         boolean complete,OptionalDouble net){
            this.body=body;world=body.serverLevel();this.tick=tick;
            this.history=history;revision=history.revision;session=history.session;
            this.bank=bank;this.maximum=maximum;this.base=base;this.stage=stage;this.bonus=bonus;
            this.complete=complete;
            this.net=net;
        }
        public double nativeMana(){return bank;}
        public double nativeMaximum(){return maximum;}
        public double baseRecoveredLastSecond(){return base;}
        public double stageRecoveredLastSecond(){return stage;}
        /** Display only. A paid bonus never finances the next forecast. */
        double displayedRecovery(){return base+stage+bonus;}
        public boolean completeRecoveryWindow(){return complete;}
        /** Actual current native MP minus the original body/session's sampled
         * bank20native ticks ago. This is a bank change, not an inference of
         * regeneration or a claim that every debit/refund has been classified. */
        public OptionalDouble observedManaChangeLastSecond(){return net;}
        /** Original native observation context after an actual debit. This
         * deliberately excludes only the changed bank; never proves payment. */
        boolean contextCurrent(ServerPlayer owner){return owner==body&&valid(owner)&&owner.serverLevel()==world
                &&owner.server.getTickCount()==tick&&PowerCombat.isCurrentSession(owner,session)
                &&HISTORY.get(owner)==history&&history.revision==revision&&Double.compare(HunterMana.maximum(owner),maximum)==0;}
        public boolean current(ServerPlayer owner){return contextCurrent(owner)&&Double.compare(HunterMana.current(owner),bank)==0;}
    }
    private RangedNativeRecovery(){}
    private static boolean finite(double value){return Double.isFinite(value)&&value>=0;}
    private static boolean valid(ServerPlayer owner){return owner!=null&&owner.getServer()!=null&&owner.getServer().isSameThread()
            &&owner.server.getPlayerList().getPlayer(owner.getUUID())==owner
            &&owner.server.getTickCount()>=0&&owner.server.getTickCount()<=Integer.MAX_VALUE-WINDOW
            &&owner.isAlive()&&!owner.isRemoved()&&!owner.isSpectator()&&!owner.getAbilities().instabuild
            &&PowerCombat.eligible(owner,PowerFamily.SANS);}

    /** Called immediately before the original ManaRegenProcedure. The opaque
     * scope reads the same real capability; callers cannot submit gain numbers. */
    public static Scope begin(Entity entity){
        if(!nativeBoundary())return null;
        if(!(entity instanceof ServerPlayer owner)||!valid(owner))return null;
        var outer=OPEN.get(owner);
        if(outer!=null){outer.invalid=true;return null;}
        if(OPEN.size()>=MAX_OPEN)return null;
        var cap=owner.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null);
        if(cap==null||!finite(cap.MP))return null;
        var scope=new Scope(owner,cap);OPEN.put(owner,scope);return scope;
    }
    private static boolean nativeBoundary(){
        // WrapMethod is merged into this pinned real native class. Merely
        // calling this public observer from an addon cannot manufacture a
        // natural-regeneration event for a future funded Manifestation source.
        return WALKER.walk(frames->frames.map(StackWalker.StackFrame::getDeclaringClass)
                .dropWhile(type->type==RangedNativeRecovery.class||type==Scope.class).findFirst()
                .map(type->type.getName().equals("net.solocraft.procedures.ManaRegenProcedure")).orElse(false));
    }
    public static final class Scope implements AutoCloseable {
        private final ServerPlayer owner;
        private final ServerLevel world;
        private final SololevelingModVariables.PlayerVariables cap;
        private final int tick;
        private final UUID session;
        private final double before;
        private double afterBase,afterStage,paidBonus;
        private boolean baseFinished,stageFinished,closed,invalid,manifestChecked;
        private Scope(ServerPlayer owner,SololevelingModVariables.PlayerVariables cap){
            this.owner=owner;this.cap=cap;world=owner.serverLevel();tick=owner.server.getTickCount();before=cap.MP;
            session=PowerCombat.castSession(owner);
        }
        private boolean current(){return !closed&&!invalid&&OPEN.get(owner)==this&&valid(owner)&&owner.serverLevel()==world&&owner.server.getTickCount()==tick
                &&PowerCombat.isCurrentSession(owner,session)
                &&owner.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null)==cap;}
        public void baseFinished(){
            if(!nativeBoundary()){invalid=true;return;}
            if(baseFinished||stageFinished){invalid=true;return;}
            if(current()){afterBase=cap.MP;baseFinished=true;}
        }
        public void stageFinished(){
            if(!nativeBoundary()){invalid=true;return;}
            if(!baseFinished||stageFinished){invalid=true;return;}
            if(current()){afterStage=cap.MP;stageFinished=true;}
        }
        public void manifestation(net.neoforged.bus.api.Event event){
            if(manifestChecked||!stageFinished||!baseFinished||!(event instanceof net.neoforged.neoforge.event.tick.PlayerTickEvent.Post post)
                    ||post.getEntity()!=owner||!finite(afterBase)||!finite(afterStage)||afterBase<=before||afterStage<afterBase
                    ||!current()||cap.MP!=afterStage||!nativeBoundary())return;
            manifestChecked=true;
            var source=RangedCombatRuntime.paidManifest(owner);
            if(source==null||!playerTickBoundary()||HunterMana.isFree(owner))return;
            double maximum=HunterMana.maximum(owner);
            if(!finite(maximum)||maximum<=afterStage||HunterMana.current(owner)!=afterStage)return;
            try(var permit=source.recovery(owner,tick,afterBase-before,maximum-afterStage)){
                if(permit==null)return;
                double next=permit.playerBankAfter(afterStage,maximum);
                if(next<=afterStage||!current()||RangedCombatRuntime.paidManifest(owner)!=source
                        ||HunterMana.maximum(owner)!=maximum||cap.MP!=afterStage)return;
                permit.committed(next-afterStage);
                cap.MP=next;paidBonus=next-afterStage;
                cap.syncPlayerVariables(owner);
            }
        }
        private static boolean playerTickBoundary(){
            // The public execute(Entity) overload and independently posted
            // events cannot supply a natural player tick. Inspect only the
            // original short path from the native subscriber to Player.tick.
            return WALKER.walk(frames->{
                var it=frames.limit(32).iterator();boolean subscriber=false;
                while(it.hasNext()){
                    var frame=it.next();var type=frame.getDeclaringClass();
                    if(type==net.solocraft.procedures.ManaRegenProcedure.class&&frame.getMethodName().equals("onPlayerTick")){
                        if(subscriber)return false;
                        subscriber=true;
                    }
                    if(type==net.neoforged.neoforge.event.EventHooks.class&&frame.getMethodName().equals("firePlayerTickPost")){
                        if(!subscriber||!it.hasNext())return false;
                        var parent=it.next();
                        return parent.getDeclaringClass()==net.minecraft.world.entity.player.Player.class&&parent.getMethodName().equals("tick");
                    }
                }
                return false;
            });
        }
        @Override public void close(){
            if(closed)return;
            boolean commit=nativeBoundary()&&current()&&baseFinished&&stageFinished&&finite(afterBase)&&finite(afterStage);
            closed=true;OPEN.remove(owner,this);
            if(commit&&finite(cap.MP))observe(owner,session,tick,Math.max(0,afterBase-before),Math.max(0,afterStage-afterBase),paidBonus,cap.MP);
        }
    }
    private static void prune(History history,int tick){
        while(!history.gains.isEmpty()&&tick-history.gains.getFirst().tick()>=WINDOW)history.gains.removeFirst();
        while(!history.banks.isEmpty()&&tick-history.banks.getFirst().tick()>WINDOW)history.banks.removeFirst();
    }
    private static void observe(ServerPlayer owner,UUID session,int tick,double base,double stage,double bonus,double bank){
        if(!finite(base)||!finite(stage)||!finite(bonus))return;
        var history=HISTORY.get(owner);
        if(history==null||history.world!=owner.serverLevel()||!history.session.equals(session)||tick<history.last
                ||history.revision==Long.MAX_VALUE){
            if(history==null&&HISTORY.size()>=MAX_ACTORS)return;
            history=new History(owner,session,tick);HISTORY.put(owner,history);
        }
        prune(history,tick);history.last=tick;history.revision++;
        if(!history.banks.isEmpty()&&history.banks.getLast().tick()==tick)history.banks.removeLast();
        history.banks.addLast(new Bank(tick,bank));
        if(history.gains.size()>=MAX_EVENTS){
            history.gains.clear();history.unavailableUntil=tick+WINDOW;return;
        }
        history.gains.addLast(new Gain(tick,base,stage,bonus));
    }
    public static Optional<Snapshot> snapshot(ServerPlayer owner){
        if(!valid(owner))return Optional.empty();
        var history=HISTORY.get(owner);int tick=owner.server.getTickCount();
        if(history==null||history.world!=owner.serverLevel()||tick<history.last||!PowerCombat.isCurrentSession(owner,history.session)){
            if(history==null&&HISTORY.size()>=MAX_ACTORS)return Optional.empty();
            history=new History(owner,PowerCombat.castSession(owner),tick);HISTORY.put(owner,history);
        }
        // Missing/warming recovery history is never prospective cash. Still
        // expose the actual current native bank so a paid manual cast need not
        // wait for a full second of estimation. Use zero projected recovery
        // until the observed window is complete and recent.
        boolean complete=tick-history.started>=WINDOW&&tick>=history.unavailableUntil&&tick-history.last<=WINDOW;
        prune(history,tick);double base=0,stage=0,bonus=0;
        if(complete)for(var sample:history.gains){base+=sample.base();stage+=sample.stage();bonus+=sample.bonus();}
        double bank=HunterMana.current(owner),maximum=HunterMana.maximum(owner);
        if(!finite(bank)||!finite(maximum)||maximum==0||!finite(base)||!finite(stage)||!finite(bonus))return Optional.empty();
        OptionalDouble net=OptionalDouble.empty();
        if(!history.banks.isEmpty()&&history.banks.getFirst().tick()==tick-WINDOW)
            net=OptionalDouble.of(bank-history.banks.getFirst().actual());
        return Optional.of(new Snapshot(owner,history,tick,bank,maximum,base,stage,bonus,complete,net));
    }
    private static void forget(ServerPlayer owner){
        HISTORY.remove(owner);var open=OPEN.remove(owner);if(open!=null)open.invalid=true;
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer owner&&owner.server.isSameThread())forget(owner);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event){
        if(event.getOriginal() instanceof ServerPlayer original&&original.server.isSameThread())forget(original);
        if(event.getEntity() instanceof ServerPlayer replacement&&replacement.server.isSameThread())forget(replacement);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        // Weak keys alone are insufficient if a value retains its old world,
        // whose native player/entity lists may still retain the key at shutdown.
        HISTORY.entrySet().removeIf(entry->entry.getKey().getServer()==event.getServer());
        for(var owner:new java.util.ArrayList<>(OPEN.keySet()))if(owner.getServer()==event.getServer())forget(owner);
    }
}
