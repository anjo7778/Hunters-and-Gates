package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** One genuine paid source owns one transient native flight modifier. Normal
 * native movement, collisions, damage, inventory and current skin remain owned
 * by Minecraft. No synthetic movement, free upkeep or saved active flag. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedFlightController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final ResourceLocation FLIGHT=ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"ranged_soul_flight");
    private static final IdentityHashMap<ServerPlayer,RangedFlightController> SOURCES=new IdentityHashMap<>();
    private RangedNativeAdmission.Prepared plan;
    private FamilyExecution execution;
    private RangedManifestationRules.PaidWindow window;
    private Continuation pending;
    private boolean advancing,tracked,flightOwned;
    private float originalSpeed,appliedSpeed,paidSpeed;
    private int lastDebit=-1,lastPrice,renewals;
    private long upkeepMana;
    private final ArrayDeque<FamilyExecution.FlightDebit> debits=new ArrayDeque<>();

    public RangedFlightController(EntityType<? extends RangedFlightController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean followsOwner(){return true;}
    @Override protected boolean sustainedLifetime(){return true;}
    static boolean canAdmit(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return false;
        var old=SOURCES.get(owner);if(old!=null&&old.isRemoved()){SOURCES.remove(owner,old);old=null;}
        return old==null&&SOURCES.size()<64;
    }
    public static boolean dismiss(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return false;var source=SOURCES.get(owner);
        if(source==null)return false;source.discard();return true;
    }
    @Override protected boolean initialize(FamilyExecution value){
        execution=value;plan=NativeCastCommits.rangedPlan(value);
        if(plan==null||!plan.flightAction()||!canAdmit(plan.owner())||!plan.flight().currentObservation(plan.owner())
                ||!plan.reserve(value.lease().nativeCastIdentity(),getUUID()))return false;
        paidSpeed=plan.flight().speed();setPos(plan.owner().position());SOURCES.put(plan.owner(),this);return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution value){return plan!=null&&plan.flightAction()
            &&SOURCES.get(plan.owner())==this&&plan.validatePending(getUUID());}
    private boolean retained(){return plan!=null&&execution!=null&&SOURCES.get(plan.owner())==this&&fundedActive()&&leaseValid()
            &&plan.capacityActive(getUUID())&&committedPlayerMana()==plan.nativePrice()&&plan.flight().retained(plan.owner());}
    private boolean reserveCurrent(){
        if(plan==null)return false;var owner=plan.owner();var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        if(choices==null||HunterMana.isFree(owner))return false;
        int emergency=HunterMana.cost(owner,AbilityCost.LOW);double bank=HunterMana.current(owner);
        return emergency>0&&Double.isFinite(bank)&&bank>=Math.max(choices.reserveMana(),2.0*emergency);
    }
    public record ContinuationTerms(int nativeMana,double protectedMana){}
    public static final class Continuation {
        private final RangedFlightController source;
        private final RangedPreferences choices;
        private final RangedManaPlanner.WorkQuote quote;
        private final int tick;
        private boolean consumed;
        private Continuation(RangedFlightController source,RangedPreferences choices,RangedManaPlanner.WorkQuote quote){
            this.source=source;this.choices=choices;this.quote=quote;tick=source.getServer().getTickCount();
        }
        public ContinuationTerms consume(FamilyExecution original,LeasedFamilyController actual){
            if(consumed||original!=source.execution||actual!=source||source.pending!=this||!source.retained()
                    ||source.getServer().getTickCount()!=tick||source.lastDebit==tick||source.window==null)return null;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            if(!choices.equals(live)||!quote.current(source.plan.owner(),live)||!source.window.beginPayment(tick))return null;
            consumed=true;source.pending=null;source.lastDebit=tick;
            return new ContinuationTerms(quote.numerical().nativeManaCost(),quote.reserveMana());
        }
        public boolean afterNativeDebitCurrent(FamilyExecution original,LeasedFamilyController actual){
            if(!consumed||original!=source.execution||actual!=source||source.lastDebit!=tick
                    ||source.getServer().getTickCount()!=tick||!source.retained())return false;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            return choices.equals(live)&&quote.selectionCurrent(source.plan.owner(),live);
        }
    }
    private boolean renew(int now){
        var owner=plan.owner();var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        var selected=RangedFlightPlanning.choose(owner,choices,plan.runtime(),RangedEarnedDevelopment.current(owner),this).orElse(null);
        if(selected==null)return false;
        pending=new Continuation(this,choices,selected.resource());
        var debit=execution.spendFlight(pending);pending=null;
        if(debit==null||!window.confirmPayment(now))return false;
        lastPrice=debit.paidMana();upkeepMana+=lastPrice;renewals++;paidSpeed=selected.speed();
        debits.addLast(debit);while(debits.size()>8)debits.removeFirst();
        plan.runtime().spending(selected.resource().spending());return true;
    }
    private boolean startFlight(){
        var owner=plan.owner();var attribute=owner.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if(attribute==null||attribute.getModifier(FLIGHT)!=null||owner.mayFly()||owner.getAbilities().flying||owner.isNoGravity())return false;
        originalSpeed=owner.getAbilities().getFlyingSpeed();
        attribute.addTransientModifier(new AttributeModifier(FLIGHT,1,AttributeModifier.Operation.ADD_VALUE));flightOwned=true;
        appliedSpeed=paidSpeed;owner.getAbilities().setFlyingSpeed(appliedSpeed);owner.getAbilities().flying=true;owner.onUpdateAbilities();return true;
    }
    private boolean advance(){
        if(advancing||!retained()||!reserveCurrent()||!RangedFlightPlanning.supported(plan.owner(),RangedEarnedDevelopment.current(plan.owner())))return false;
        advancing=true;
        try{
            int elapsed=elapsedNativePaidTicks(),now=getServer().getTickCount();if(elapsed<0)return false;
            if(window==null){
                int entry=now-elapsed;if(entry<0||entry>Integer.MAX_VALUE-RangedFlightRules.INTERVAL_TICKS)return false;
                window=new RangedManifestationRules.PaidWindow(entry);lastPrice=committedPlayerMana();
            }
            if(now>=window.dueTick()&&!renew(now))return false;
            if(!window.active(now))return false;
            var owner=plan.owner();
            if(!flightOwned)return startFlight();
            var attribute=owner.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
            if(attribute==null||attribute.getModifier(FLIGHT)==null||!owner.getAbilities().flying||owner.isNoGravity())return false;
            // Another owner changing the speed ends this source; it is never
            // repeatedly overwritten by the flight loop.
            if(owner.getAbilities().getFlyingSpeed()!=appliedSpeed)return false;
            if(appliedSpeed!=paidSpeed){appliedSpeed=paidSpeed;owner.getAbilities().setFlyingSpeed(appliedSpeed);owner.onUpdateAbilities();}
            return true;
        }finally{advancing=false;}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void beforeWorldTick(ServerTickEvent.Pre event){
        for(var entry:List.copyOf(SOURCES.entrySet())){
            var source=entry.getValue();if(entry.getKey().server!=event.getServer()||source.pendingFunding()||source.advancing)continue;
            if(source.plan!=null&&source.plan.owner().level()==source.level())source.setPos(source.plan.owner().position());
            if(!source.advance())source.discard();
        }
    }
    @Override protected void serverTick(FamilyExecution value,int age){
        if(!advance()){discard();return;}
        if(!tracked){plan.runtime().track(this,this);tracked=true;}
    }
    public record Observation(UUID source,int entryMana,int renewals,long upkeepMana,int paidThrough,float speed,boolean active){}
    /** Original bounded native debit observations; no payment or flight authority. */
    public List<FamilyExecution.FlightDebit> continuingDebits(){return List.copyOf(debits);}
    public static Optional<Observation> observe(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return Optional.empty();var source=SOURCES.get(owner);
        if(source==null||source.window==null||!source.fundedActive())return Optional.empty();
        return Optional.of(new Observation(source.getUUID(),source.committedPlayerMana(),source.renewals,source.upkeepMana,
                source.window.dueTick(),source.paidSpeed,source.flightOwned&&source.retained()&&source.reserveCurrent()
                &&source.window.active(owner.server.getTickCount())));
    }
    @Override public Map<UUID,Double> committedDamage(){return Map.of();}
    @Override public List<RangedManaForecast.Demand> manaDemands(){
        return retained()&&window!=null&&lastPrice>0?List.of(new RangedManaForecast.Demand(RangedManaForecast.Channel.FLIGHT,
                lastPrice,Math.max(0,window.dueTick()-getServer().getTickCount()),RangedFlightRules.INTERVAL_TICKS,5)):List.of();
    }
    @Override protected void cleanup(FamilyExecution value){
        pending=null;if(window!=null)window.end();
        if(plan==null)return;var owner=plan.owner();
        try{
            if(flightOwned){
                var attribute=owner.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);if(attribute!=null)attribute.removeModifier(FLIGHT);
                if(!owner.mayFly())owner.getAbilities().flying=false;
                if(owner.getAbilities().getFlyingSpeed()==appliedSpeed)owner.getAbilities().setFlyingSpeed(originalSpeed);
                owner.onUpdateAbilities();flightOwned=false;
            }
        }finally{SOURCES.remove(owner,this);plan.runtime().removed(this);plan.close();}
    }
    @SubscribeEvent public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer owner)dismiss(owner);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var entry:List.copyOf(SOURCES.entrySet()))if(entry.getKey().server==event.getServer())entry.getValue().discard();
    }
}
