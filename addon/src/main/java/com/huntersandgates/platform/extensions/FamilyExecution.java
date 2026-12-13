package com.huntersandgates.platform.extensions;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.formation.FormationCombatBudget;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.AutomationControls;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.solocraft.entity.HunterEntity;

/** Canonical source attribution for immediate and delayed family operations; never a new resource owner. */
public final class FamilyExecution {
    private final LivingEntity actor;private final PowerEngine.StepLease lease;private final FamilyModuleRegistry.Entry entry;
    private LeasedFamilyController controller;
    private com.huntersandgates.power.NativeCastCommits.Funding funding;
    private final java.util.Map<String,Long> nextSpends=new java.util.HashMap<>();
    private final java.util.Set<String> exposureCredits=new java.util.HashSet<>();
    private final java.util.Map<String,int[]> blasterCredits=new java.util.HashMap<>();
    private boolean entryExposureClaimed;
    private record EvasionSync(net.minecraft.server.level.ServerPlayer player,net.minecraft.server.network.ServerGamePacketListenerImpl connection,
                               ServerLevel level,int tick,Vec3 origin,Vec3 actual){}
    private static final ThreadLocal<EvasionSync> EVASION_SYNC=new ThreadLocal<>();
    /** Read-only native packet offset adapter. Only the private synchronous
     * scope below can select an origin; callers cannot open or retain it. */
    public static double nativeEvasionRelativeOrigin(net.minecraft.server.level.ServerPlayer player,int axis,double nativeValue){
        var sync=EVASION_SYNC.get();
        if(sync==null||sync.player()!=player||player.connection!=sync.connection()||sync.connection().player!=player
                ||player.level()!=sync.level()||player.server.getTickCount()!=sync.tick()||!player.position().equals(sync.actual()))return nativeValue;
        return switch(axis){case 0->nativeValue==sync.actual().x?sync.origin().x:nativeValue;
            case 1->nativeValue==sync.actual().y?sync.origin().y:nativeValue;
            case 2->nativeValue==sync.actual().z?sync.origin().z:nativeValue;default->nativeValue;};
    }
    private boolean spending;
    private boolean finished;private double submittedDamage,confirmedDamage,refundedMana,refundBudget=-1;
    FamilyExecution(LivingEntity actor,PowerEngine.StepLease lease,FamilyModuleRegistry.Entry entry){this.actor=actor;this.lease=lease;this.entry=entry;}
    FamilyExecution forController(LeasedFamilyController controller,com.huntersandgates.power.NativeCastCommits.Funding token){
        var scoped=token==null?lease.narrow(actor,controller::liveSource):lease.narrowFunded(actor,controller::liveSource,token);
        if(scoped==null)return null;
        var result=new FamilyExecution(actor,scoped,entry);result.controller=controller;result.funding=token;return result;
    }
    public LivingEntity actor(){return actor;}public ServerLevel level(){return (ServerLevel)actor.level();}
    public PowerEngine.StepLease lease(){return lease;}public PowerCatalog.Step step(){return lease.step();}
    public String abilityId(){return lease.abilityId();}public String family(){return entry.family();}public FamilyModule.Limits limits(){return entry.handler().limits();}
    public boolean valid(){return lease.valid(actor)&&!PowerOperations.suppressed(actor);}
    public boolean paidSource(){return valid()&&funding!=null&&controller!=null&&funding.committedPlayerMana(controller)>0&&controller.leaseValid();}
    /** Pure plan/geometry checks only. This does not grant an effect lease or native activation. */
    public boolean planningValid(){return lease.planningValid(actor)&&!PowerOperations.suppressed(actor);}
    public List<LivingEntity> hostiles(double range,int limit){return planningValid()&&Double.isFinite(range)&&range>0?PowerTargets.hostiles(actor,Math.min(limits().range(),range),Math.max(1,Math.min(16,limit))):List.of();}
    public List<LivingEntity> allies(double range){return planningValid()&&Double.isFinite(range)&&range>=0?PowerTargets.allies(actor,Math.min(limits().range(),range)):List.of();}
    public boolean loaded(AABB body){return body!=null&&planningValid()&&body.getXsize()<=limits().range()*2&&body.getYsize()<=limits().range()*2&&body.getZsize()<=limits().range()*2
            &&body.getCenter().distanceToSqr(actor.position())<=limits().range()*limits().range()
            &&PowerCombat.isLoadedAndUnobstructed(level(),actor,body);}
    public boolean hit(LivingEntity target,double baseDamage){
        if(target==null||!valid()||!Double.isFinite(baseDamage)||baseDamage<=0||baseDamage>step().number("damage",0)
                ||actor.distanceToSqr(target)>limits().range()*limits().range()||!PowerCombat.hasLoadedLineOfSight(actor,target)
                ||!FormationCombatBudget.mayHit(actor,target.getUUID()))return false;
        if(!PowerTargets.hit(actor,target,PowerEngine.damage(actor,baseDamage),step(),lease))return false;
        FormationCombatBudget.hit(actor,target.getUUID());return true;
    }
    public boolean control(LivingEntity target,String mode,int ticks){
        if(target==null||!valid()||ticks<1||ticks>Math.min(200,step().integer("duration_ticks",limits().durationTicks()))
                ||actor.distanceToSqr(target)>limits().range()*limits().range()||!entry.handler().controls().contains(mode)
                ||PowerOperations.controlledBy(actor,target,mode,lease))return false;
        PowerOperations.applyControl(actor,target,mode,ticks,lease);return PowerOperations.controlledBy(actor,target,mode,lease);
    }
    /** New effects share one target's diminishing/rolling budget, including observed legacy control. */
    public boolean controlNew(LivingEntity target,String mode,int ticks){
        if(!NewControlAdmission.hard(mode)||!entry.handler().controls().contains(mode))return false;
        int admitted=NewControlAdmission.quote(this,target,ticks);
        if(admitted<1||!control(target,mode,admitted))return false;
        NewControlAdmission.accepted(target);return true;
    }
    private boolean movementReady(){return valid()&&actor instanceof net.minecraft.server.level.ServerPlayer player
            &&!actor.isPassenger()&&!actor.isVehicle()&&!PowerOperations.externalMotionBlocked(actor)
            &&!com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player)
            &&!com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(player);}
    /** Both complete destinations are checked before one server-thread atomic position exchange. */
    public boolean exchange(LivingEntity target){
        if(!movementReady()||target==null||!PowerTargets.standable(actor,target.position())
                ||!PowerTargets.standable(target,actor.position())||NewControlAdmission.quote(this,target,2)<1)return false;
        Vec3 from=actor.position(),to=target.position();
        if(com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,actor,to,lease)
                ||com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,target,from,lease))return false;
        if(from.distanceToSqr(to)<1||!controlNew(target,"interrupt",2))return false;
        relocate(actor,to);relocate(target,from);
        com.huntersandgates.progression.PowerMasteryEvents.teleported(actor,from,to,lease);
        effect(PowerEffectEntity.PORTAL,from,from.add(0,2,0),1,15);
        return true;
    }
    /** Source-owned forced teleport after the same resistance, policy and collision checks. */
    public boolean teleportTarget(LivingEntity target,Vec3 destination){
        if(target==null||destination==null||!Double.isFinite(destination.lengthSqr())||!valid()
                ||target.position().distanceToSqr(destination)>limits().range()*limits().range()
                ||actor.position().distanceToSqr(destination)>limits().range()*limits().range()
                ||!PowerTargets.standable(target,destination)||NewControlAdmission.quote(this,target,2)<1)return false;
        if(com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,target,destination,lease))return false;
        if(!controlNew(target,"interrupt",2))return false;relocate(target,destination);return true;
    }
    /** At most three loaded, collision-clipped blocks per separately resisted impulse. */
    public boolean moveTarget(LivingEntity target,Vec3 delta,int controlTicks){
        if(target==null||delta==null||!Double.isFinite(delta.lengthSqr())||delta.lengthSqr()<=.0001||delta.lengthSqr()>9
                ||controlTicks<1||!entry.handler().controls().contains("interrupt"))return false;
        int admitted=NewControlAdmission.quote(this,target,controlTicks);
        if(admitted<1)return false;
        // The same admission governs both the loss-of-control interval and physical impulse.
        // Partial native resistance and repeated control must not leave a full-strength displacement.
        int actual=com.huntersandgates.families.sans.SansNativePassives.incomingControl(target,"interrupt",admitted);
        delta=delta.scale(Math.min(1,actual/(double)controlTicks));
        double allowed=0,blocked=1;
        for(int i=0;i<12;i++){
            double mid=(allowed+blocked)/2;Vec3 part=delta.scale(mid);
            if(actor.position().distanceToSqr(target.position().add(part))<=limits().range()*limits().range()
                    &&PowerCombat.isLoadedAndUnobstructed(level(),target,target.getBoundingBox().expandTowards(part)))allowed=mid;
            else blocked=mid;
        }
        if(allowed*delta.length()<.05||!control(target,"interrupt",admitted))return false;
        NewControlAdmission.accepted(target);
        Vec3 destination=target.position().add(delta.scale(allowed));
        if(family().equals("sans"))destination=com.huntersandgates.families.sans.SansCorridorController.displacedDestination(this,target,target.position(),destination);
        relocate(target,destination);return true;
    }
    private static void relocate(LivingEntity target,Vec3 destination){
        if(target instanceof net.minecraft.server.level.ServerPlayer player)player.connection.teleport(destination.x,destination.y,destination.z,player.getYRot(),player.getXRot());
        else target.teleportTo(destination.x,destination.y,destination.z);
        target.setDeltaMovement(Vec3.ZERO);target.hurtMarked=true;
    }
    /** Intent is rechecked at the delayed movement boundary, not inferred from an old offensive slot. */
    /** Exact original paid private evasion only. Native collision movement,
     * followed by original connection synchronization; no velocity reset,
     * noclip, damage cancellation or invulnerability is installed. */
    public boolean rangedEvasionStep(Vec3 destination){
        if(step()!=com.huntersandgates.families.sans.ranged.RangedExecutionDefinitions.EVASION||!paidSource()||!movementReady()
                ||!(actor instanceof net.minecraft.server.level.ServerPlayer player)||player.connection.player!=player||EVASION_SYNC.get()!=null
                ||destination==null||!Double.isFinite(destination.lengthSqr()))return false;
        var delta=destination.subtract(actor.position());
        if(delta.lengthSqr()<.0025||delta.lengthSqr()>64||Math.abs(delta.y)>.001)return false;
        var origin=actor.position();actor.move(net.minecraft.world.entity.MoverType.SELF,delta);
        if(actor.position().distanceToSqr(origin)<.0025)return false;
        // Native move has already clipped the real body. Native teleport still
        // owns the absolute awaiting destination, ID, ACK and synchronization.
        // Its relative packet subtracts the true pre-step origin, not the
        // already-moved body, so the client applies this displacement while
        // preserving its own current XYZ velocity. No client velocity is set.
        EVASION_SYNC.set(new EvasionSync(player,player.connection,level(),player.server.getTickCount(),origin,actor.position()));
        try{player.connection.teleport(actor.getX(),actor.getY(),actor.getZ(),actor.getYRot(),actor.getXRot(),
                java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.X,net.minecraft.world.entity.RelativeMovement.Y,net.minecraft.world.entity.RelativeMovement.Z));}
        finally{EVASION_SYNC.remove();}
        return actor.position().distanceToSqr(destination)<.0001;
    }
    public boolean teleport(Vec3 destination){
        return valid()&&!(actor instanceof net.minecraft.server.level.ServerPlayer player
                    &&com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(player))
                &&destination.distanceToSqr(actor.position())<=limits().range()*limits().range()
                &&(!(actor instanceof HunterEntity hunter)||entry.handler().npcMayMove(hunter,step()))
                &&PowerTargets.safeTeleport(actor,destination,lease);
    }
    public boolean upkeep(AutomationControls controls){return valid()&&entry.handler().nativeUpkeep()&&PowerSustain.spend(actor,lease,controls);}
    /** Spend only through a declared channel of this exact, completed native paid controller. */
    public boolean spend(String channel,int reservePercent){
        return spend(channel,reservePercent,1,null);
    }
    /** Only Constellation's reviewed three-node volley can quote these immutable admitted profiles. */
    public boolean spendBlasterVolley(int reservePercent,int... nodes){
        if(!abilityId().equals("sans_gaster_constellation")||!blasterNodes(nodes,3))return false;
        return spend("volley",reservePercent,lease.blasters().priceMultiplier(nodes),nodes.clone());
    }
    private boolean spend(String channel,int reservePercent,double priceMultiplier,int[] nodes){
        var rule=entry.nativeSpends().get(channel);
        if(rule==null||spending||funding==null||controller==null||funding.committedPlayerMana(controller)<=0
                ||!(actor instanceof net.minecraft.server.level.ServerPlayer)||!level().getServer().isSameThread()
                ||!valid()||!controller.leaseValid()||net.solocraft.api.HunterMana.isFree(actor))return false;
        long now=level().getGameTime();if(now<nextSpends.getOrDefault(channel,Long.MIN_VALUE))return false;
        double maximum=net.solocraft.api.HunterMana.maximum(actor),current=net.solocraft.api.HunterMana.current(actor);
        int standard=NativePercentRules.quote(maximum,rule.percent());
        int amount=com.huntersandgates.families.sans.SansBlasterProfiles.weightedPrice(standard,priceMultiplier);
        if(!NativePercentRules.affordable(current,maximum,amount,reservePercent))return false;
        // Reserve cadence before native callbacks to exclude nested same-source debits.
        nextSpends.put(channel,now+rule.intervalTicks());spending=true;
        try{
            boolean paid=net.solocraft.api.HunterMana.spend(actor,amount)&&valid()&&controller.leaseValid();
            if(paid&&entry.damageBudgets().containsKey(channel)){
                exposureCredits.add(channel);
                if(nodes!=null)blasterCredits.put(channel,nodes);else blasterCredits.remove(channel);
            }
            return paid;
        }
        finally{spending=false;}
    }
    /** An opaque receipt for an exact continuing Gaster native debit. It is
     * never a new root invocation, a refundable balance or saved authority. */
    public static final class GasterDebit {
        private final FamilyExecution source;private final java.util.UUID event=java.util.UUID.randomUUID();
        private final int tick,amount;private final double before,after;private final Exposure exposure;private boolean exposureClaimed;
        private GasterDebit(FamilyExecution source,int amount,double before,double after,double damage){
            this.source=source;this.amount=amount;this.before=before;this.after=after;tick=source.level().getServer().getTickCount();
            exposure=damage>0?new Exposure(source,damage,this):null;
        }
        public java.util.UUID event(){return event;}public int nativeTick(){return tick;}public int paidMana(){return amount;}
        public double beforeMana(){return before;}public double afterMana(){return after;}
        public boolean damaging(){return exposure!=null;}
        public Exposure claimExposure(LeasedFamilyController actual){
            if(actual!=source.controller||exposureClaimed||!source.paidSource())return null;
            exposureClaimed=true;return exposure;
        }
    }
    /** Only the exact original paid final Gaster controller can privately
     * prepare this one-use current-tick workload. No caller amount is accepted. */
    public GasterDebit spendGaster(com.huntersandgates.families.sans.ranged.RangedGasterController.Continuation request){
        if(request==null||spending||step()!=com.huntersandgates.families.sans.ranged.RangedExecutionDefinitions.GASTER
                ||!(controller instanceof com.huntersandgates.families.sans.ranged.RangedGasterController)
                ||!level().getServer().isSameThread()||!paidSource()||net.solocraft.api.HunterMana.isFree(actor))return null;
        var terms=request.consume(this,controller);if(terms==null)return null;
        double before=net.solocraft.api.HunterMana.current(actor);int amount=terms.nativeMana();
        if(amount<1||!Double.isFinite(before)||before-amount<terms.protectedMana()
                ||before-(before-amount)!=amount||!net.solocraft.api.HunterMana.canAfford(actor,amount))return null;
        // Consumed request/cadence precedes all original native callbacks.
        spending=true;
        try{
            if(!net.solocraft.api.HunterMana.spend(actor,amount))return null;
            double after=net.solocraft.api.HunterMana.current(actor);
            if(!paidSource()||!request.afterNativeDebitCurrent(this,controller)||!Double.isFinite(after)||before-after!=amount||after<terms.protectedMana())return null;
            return new GasterDebit(this,amount,before,after,terms.nativeDamage());
        }finally{spending=false;}
    }
    /** Exact current native upkeep receipt for Low Manifestation. It cannot
     * be spent, copied into an exposure or used as a later-stage certificate. */
    public static final class ManifestationDebit {
        private final java.util.UUID source;
        private final int tick,amount;
        private final double before,after;
        private ManifestationDebit(FamilyExecution owner,int amount,double before,double after){
            source=owner.controller.getUUID();tick=owner.level().getServer().getTickCount();this.amount=amount;this.before=before;this.after=after;
        }
        public java.util.UUID source(){return source;}
        public int nativeTick(){return tick;}
        public int paidMana(){return amount;}
        public double beforeMana(){return before;}
        public double afterMana(){return after;}
    }
    /** The same native resource owner as other source continuations. Only
     * the exact paid controller can issue its one-use workload; no caller
     * amount, alternate bank, refund or per-hit payment is accepted. */
    public ManifestationDebit spendManifestation(com.huntersandgates.families.sans.ranged.RangedManifestationController.Continuation request){
        if(request==null||spending||step()!=com.huntersandgates.families.sans.ranged.RangedExecutionDefinitions.MANIFESTATION
                ||!(controller instanceof com.huntersandgates.families.sans.ranged.RangedManifestationController)
                ||!level().getServer().isSameThread()||!paidSource()||net.solocraft.api.HunterMana.isFree(actor))return null;
        var terms=request.consume(this,controller);if(terms==null)return null;
        double before=net.solocraft.api.HunterMana.current(actor);int amount=terms.nativeMana();
        if(amount<1||!Double.isFinite(before)||before-amount<terms.protectedMana()
                ||before-(before-amount)!=amount||!net.solocraft.api.HunterMana.canAfford(actor,amount))return null;
        spending=true;
        try{
            if(!net.solocraft.api.HunterMana.spend(actor,amount))return null;
            double after=net.solocraft.api.HunterMana.current(actor);
            if(!paidSource()||!request.afterNativeDebitCurrent(this,controller)||!Double.isFinite(after)
                    ||before-after!=amount||after<terms.protectedMana())return null;
            return new ManifestationDebit(this,amount,before,after);
        }finally{spending=false;}
    }
    /** Original paid territory upkeep. It never becomes a damage exposure or
     * grants free child attacks; Gate children each pay their original root. */
    public static final class AuthorityDebit {
        private final java.util.UUID source;
        private final int tick,amount;
        private final double before,after;
        private AuthorityDebit(FamilyExecution owner,int amount,double before,double after){
            source=owner.controller.getUUID();tick=owner.level().getServer().getTickCount();this.amount=amount;this.before=before;this.after=after;
        }
        public java.util.UUID source(){return source;}
        public int nativeTick(){return tick;}
        public int paidMana(){return amount;}
        public double beforeMana(){return before;}
        public double afterMana(){return after;}
    }
    public AuthorityDebit spendAuthority(com.huntersandgates.families.sans.ranged.RangedAuthorityController.Continuation request){
        if(request==null||spending||step()!=com.huntersandgates.families.sans.ranged.RangedExecutionDefinitions.AUTHORITY
                ||!(controller instanceof com.huntersandgates.families.sans.ranged.RangedAuthorityController)
                ||!level().getServer().isSameThread()||!paidSource()||net.solocraft.api.HunterMana.isFree(actor))return null;
        var terms=request.consume(this,controller);if(terms==null)return null;
        double before=net.solocraft.api.HunterMana.current(actor);int amount=terms.nativeMana();
        if(amount<1||!Double.isFinite(before)||before-amount<terms.protectedMana()
                ||before-(before-amount)!=amount||!net.solocraft.api.HunterMana.canAfford(actor,amount))return null;
        spending=true;
        try{
            if(!net.solocraft.api.HunterMana.spend(actor,amount))return null;
            double after=net.solocraft.api.HunterMana.current(actor);
            if(!paidSource()||!request.afterNativeDebitCurrent(this,controller)||!Double.isFinite(after)
                    ||before-after!=amount||after<terms.protectedMana())return null;
            return new AuthorityDebit(this,amount,before,after);
        }finally{spending=false;}
    }
    /** Original movement-source upkeep; this receipt cannot grant damage or a new source. */
    public static final class FlightDebit {
        private final java.util.UUID source;
        private final int tick,amount;
        private final double before,after;
        private FlightDebit(FamilyExecution owner,int amount,double before,double after){
            source=owner.controller.getUUID();tick=owner.level().getServer().getTickCount();this.amount=amount;this.before=before;this.after=after;
        }
        public java.util.UUID source(){return source;}
        public int nativeTick(){return tick;}
        public int paidMana(){return amount;}
        public double beforeMana(){return before;}
        public double afterMana(){return after;}
    }
    public FlightDebit spendFlight(com.huntersandgates.families.sans.ranged.RangedFlightController.Continuation request){
        if(request==null||spending||step()!=com.huntersandgates.families.sans.ranged.RangedExecutionDefinitions.FLIGHT
                ||!(controller instanceof com.huntersandgates.families.sans.ranged.RangedFlightController)
                ||!level().getServer().isSameThread()||!paidSource()||net.solocraft.api.HunterMana.isFree(actor))return null;
        var terms=request.consume(this,controller);if(terms==null)return null;
        double before=net.solocraft.api.HunterMana.current(actor);int amount=terms.nativeMana();
        if(amount<1||!Double.isFinite(before)||before-amount<terms.protectedMana()
                ||before-(before-amount)!=amount||!net.solocraft.api.HunterMana.canAfford(actor,amount))return null;
        spending=true;
        try{
            if(!net.solocraft.api.HunterMana.spend(actor,amount))return null;
            double after=net.solocraft.api.HunterMana.current(actor);
            if(!paidSource()||!request.afterNativeDebitCurrent(this,controller)||!Double.isFinite(after)
                    ||before-after!=amount||after<terms.protectedMana())return null;
            return new FlightDebit(this,amount,before,after);
        }finally{spending=false;}
    }
    /** An indivisible source-owned allocation. It stores exposure accounting, never a refundable resource balance. */
    public static final class Exposure {
        private final FamilyExecution source;private final double nativeBudget;private final GasterDebit continuingDebit;
        private final java.util.Map<java.util.UUID,Double> allocated=new java.util.HashMap<>();
        private Exposure(FamilyExecution source,double amount){this(source,amount,null);}
        private Exposure(FamilyExecution source,double amount,GasterDebit debit){this.source=source;nativeBudget=amount;continuingDebit=debit;}
        public double nativeBudget(){return nativeBudget;}
    }
    public Exposure claimExposure(String channel){
        return claimExposure(channel,1);
    }
    private boolean blasterNodes(int[] nodes,int required){
        var quote=lease.blasters();
        return family().equals("sans")&&quote!=null&&quote.eligible(actor)&&quote.abilityId().equals(abilityId())
                &&nodes!=null&&nodes.length==required&&java.util.Arrays.stream(nodes).distinct().count()==required
                &&java.util.Arrays.stream(nodes).allMatch(i->i>=0&&i<quote.size());
    }
    /** The native entry or exact paid volley fixes both composition and total weighted exposure. */
    public Exposure claimBlasterExposure(String channel,int... nodes){
        int required=switch(abilityId()){
            case "sans_gaster_constellation"->channel.equals("volley")?3:0;
            case "sans_gaster_armageddon"->channel.equals("entry")?48:0;
            case "sans_final_judgment"->channel.equals("entry")?12:0;
            default->0;
        };
        if(required==0||!blasterNodes(nodes,required))return null;
        if(!channel.equals("entry")&&!java.util.Arrays.equals(nodes,blasterCredits.remove(channel)))return null;
        double mean=java.util.Arrays.stream(nodes).mapToDouble(i->lease.blasters().damageMultiplier(i)).average().orElse(0);
        return claimExposure(channel,mean);
    }
    private Exposure claimExposure(String channel,double profileMultiplier){
        var multiple=entry.damageBudgets().get(channel);
        if(multiple==null||!valid()||controller==null||funding==null||funding.committedPlayerMana(controller)<=0)return null;
        if(channel.equals("entry")){if(entryExposureClaimed)return null;entryExposureClaimed=true;}
        else if(!exposureCredits.remove(channel))return null;
        double selected=funding.rangedNativeBudget(controller);
        double nativeBudget=funding.rangedSource(controller)?selected:PowerEngine.damage(actor,step().number("damage",0))*multiple*profileMultiplier;
        return Double.isFinite(nativeBudget)&&nativeBudget>0?new Exposure(this,nativeBudget):null;
    }
    /** Opaque observation issued only by this original paid native hit path.
     * No public constructor or caller-supplied paid/outcome flag exists. It is
     * not an effect lease, Karma grant, trial witness or permission to replay.
     * Entry payment is context only, not proof of a new upkeep payment. */
    public static final class PaidDamage {
        private final FamilyExecution source;
        private final LivingEntity actor,target;
        private final java.util.UUID event=java.util.UUID.randomUUID(),session,invocation,controller;
        private final ServerLevel world;
        private final int tick,entryMana;
        private final GasterDebit continuingDebit;
        private final double actual,originalAllocation,submittedMaximum;
        private final boolean karmaHostileBeforeDamage;
        public boolean karmaHostileBeforeDamage(){return karmaHostileBeforeDamage;}
        private final com.huntersandgates.families.sans.ranged.RangedManifestationController.DamageBoost manifestation;
        private PaidDamage(FamilyExecution source,LivingEntity target,double actual,Exposure exposure,double originalAllocation,double submittedMaximum,
                com.huntersandgates.families.sans.ranged.RangedManifestationController.DamageBoost manifestation,boolean karmaHostileBeforeDamage){
            this.karmaHostileBeforeDamage=karmaHostileBeforeDamage;
            continuingDebit=exposure.continuingDebit;
            this.originalAllocation=originalAllocation;this.submittedMaximum=submittedMaximum;this.manifestation=manifestation;
            this.source=source;actor=source.actor;this.target=target;world=source.level();
            session=PowerCombat.castSession(actor);invocation=source.lease.nativeCastIdentity();
            controller=source.controller.getUUID();entryMana=source.funding.committedPlayerMana(source.controller);
            tick=world.getServer().getTickCount();this.actual=actual;
        }
        public java.util.UUID event(){return event;}
        public java.util.UUID nativeInvocation(){return invocation;}
        public java.util.UUID controller(){return controller;}
        public LivingEntity actor(){return actor;}
        /** Original physical body, including an actual newly defeated target.
         * A replacement with the same UUID must never inherit its observation. */
        public LivingEntity originalTarget(){return target;}
        public String abilityId(){return source.abilityId();}
        public int entryManaPaid(){return entryMana;}
        public java.util.Optional<GasterDebit> continuingDebit(){return java.util.Optional.ofNullable(continuingDebit);}
        public double actualHealthAndAbsorptionLost(){return actual;}
        public double originalAllocatedDamage(){return originalAllocation;}
        public double submittedNativeDamageMaximum(){return submittedMaximum;}
        public java.util.Optional<com.huntersandgates.families.sans.ranged.RangedManifestationController.DamageBoost> manifestation(){return java.util.Optional.ofNullable(manifestation);}
        public int nativeServerTick(){return tick;}
        /** Read-only original producer identity; this cannot create a paid fact. */
        public boolean from(FamilyExecution original){return source==original;}
        public boolean current(){return actor.level()==world&&world.getServer().isSameThread()
                &&world.getServer().getTickCount()==tick&&PowerCombat.isCurrentSession(actor,session)
                &&source.paidSource()&&entryMana>0&&invocation!=null&&(manifestation==null||manifestation.current());}
        boolean matches(FamilyExecution expected,LivingEntity body,int observedTick){
            return source==expected&&target==body&&tick==observedTick&&current();
        }
    }
    /** Aggregate same-frame intersecting nodes before calling: one native hit preserves the common exposure cadence. */
    public boolean hitExposure(Exposure exposure,LivingEntity target,double fraction){
        if(exposure==null||exposure.source!=this||!valid()||target==null||!Double.isFinite(fraction)||fraction<=0||fraction>1
                ||actor.distanceToSqr(target)>limits().range()*limits().range()
                ||!(entry.handler().extendedRange()&&family().equals("sans")
                    ?com.huntersandgates.families.sans.SansBlasterProfiles.observed(actor,target,limits().range()):PowerCombat.hasLoadedLineOfSight(actor,target))
                ||!FormationCombatBudget.mayHit(actor,target.getUUID())||!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(actor,target))return false;
        boolean ranged=funding!=null&&controller!=null&&funding.rangedSource(controller);
        if(exposure.allocated.size()>=(ranged?128:16)&&!exposure.allocated.containsKey(target.getUUID()))return false;
        double previous=exposure.allocated.getOrDefault(target.getUUID(),0.0),share=Math.min(fraction,1-previous);
        if(share<=.000001)return false;
        // Consume an attempted exposure before native callbacks; invulnerability or a block cannot bank extra later damage.
        exposure.allocated.put(target.getUUID(),previous+share);
        try(var observation=FamilyDamageObservations.capture(this,target);
                var completion=com.huntersandgates.families.sans.ranged.RangedCompletionAchievements.beforeHit(this,target)){
            double amount=exposure.nativeBudget*share;
            if(!Double.isFinite(amount)||amount<=0||!lease.permits(actor,step()))return false;
            // A live paid attack and a separately current funded Low source
            // jointly authorize this capped contribution. The original share
            // is consumed once above; no extra hit/exposure is manufactured.
            var manifestation=ranged&&paidSource()?PowerCombat.manifestationBoost(actor,amount).orElse(null):null;
            double maximum=manifestation==null?amount:manifestation.maximumNativeDamage();
            if(manifestation!=null&&!manifestation.current())return false;
            boolean karmaHostile=ranged && actor instanceof net.minecraft.server.level.ServerPlayer owner
                    && com.huntersandgates.families.sans.ranged.RangedKarma.eligibleBeforeDamage(owner,target);
            boolean hit=ranged?paidSource()&&com.huntersandgates.integration.NativeHunterAccess.hurt(actor,target,(float)Math.min(Float.MAX_VALUE,maximum))
                    :PowerTargets.hit(actor,target,(float)amount,step(),lease);
            if(!hit)return false;
            FormationCombatBudget.hit(actor,target.getUUID());
            if(observation!=null&&paidSource()){
                double actual=observation.confirmedDamage();
                if(actual>0){
                    var paid=new PaidDamage(this,target,actual,exposure,amount,maximum,manifestation,karmaHostile);
                    if(completion!=null)completion.confirm(paid);
                    FamilyDamageObservations.complete(observation,paid);
                    if(ranged&&paid.current()){
                        com.huntersandgates.families.sans.ranged.RangedKarma.observe(paid);
                        com.huntersandgates.families.sans.ranged.RangedUtilityController.observePaidDamage(paid);
                        com.huntersandgates.progression.PowerMasteryEvents.damage(actor,target,step(),lease,(float)Math.min(Float.MAX_VALUE,actual),true);
                    }
                }
            }
        }
        return true;
    }
    /** Exact actual-damage return from one bounded paid channel; pulses cannot each add full INT scaling. */
    public double hitAndRefund(LivingEntity target,double baseShare,double sourceDamageBudget){
        double fraction=entry.handler().maxRefundFraction(),base=step().number("damage",0);
        if(fraction<=0||funding==null||controller==null||funding.committedPlayerMana(controller)<=0||!valid()
                ||target==null||target==actor||target.level()!=level()||!Double.isFinite(baseShare)||baseShare<=0||baseShare>base
                ||!Double.isFinite(sourceDamageBudget)||sourceDamageBudget<=0||sourceDamageBudget>PowerEngine.damage(actor,base)+.0001
                ||target.getPersistentData().contains("huntersgates_summoner")
                ||target instanceof net.minecraft.world.entity.OwnableEntity
                ||!(target instanceof net.minecraft.world.entity.monster.Enemy||target instanceof net.minecraft.world.entity.player.Player||target instanceof net.solocraft.entity.HunterEntity)
                ||actor.distanceToSqr(target)>limits().range()*limits().range()||!PowerCombat.hasLoadedLineOfSight(actor,target)
                ||!FormationCombatBudget.mayHit(actor,target.getUUID()))return 0;
        if(refundBudget<0)refundBudget=sourceDamageBudget;
        if(Math.abs(refundBudget-sourceDamageBudget)>.0001)return 0;
        double amount=Math.min(refundBudget-submittedDamage,refundBudget*(baseShare/base));if(amount<=0)return 0;
        submittedDamage+=amount;
        float before=target.getHealth()+target.getAbsorptionAmount();
        if(!PowerTargets.hit(actor,target,(float)amount,step(),lease))return 0;
        FormationCombatBudget.hit(actor,target.getUUID());
        double actual=Math.max(0,before-target.getHealth()-target.getAbsorptionAmount());confirmedDamage+=Math.min(amount,actual);
        double cap=funding.committedPlayerMana(controller)*fraction;
        double entitled=Math.min(cap,cap*confirmedDamage/refundBudget),request=Math.max(0,entitled-refundedMana);
        if(request>0&&valid()&&actor instanceof net.minecraft.server.level.ServerPlayer){
            var nativeState=actor.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
            double maximum=net.solocraft.api.HunterMana.maximum(actor);
            if(nativeState!=null&&nativeState.isPresent()&&Double.isFinite(maximum)&&maximum>0&&Double.isFinite(nativeState.get().MP)){
                double restored=Math.min(request,Math.max(0,maximum-nativeState.get().MP));
                // Consume this earned refund even at a full pool: no delayed bank or resource loop.
                refundedMana=entitled;
                if(restored>0){nativeState.get().MP+=restored;nativeState.get().syncPlayerVariables(actor);}
            }
        }
        return actual;
    }
    void finish(){
        if(finished)return;finished=true;
        if(funding!=null&&controller!=null)funding.exitCooldown(controller,entry.handler().exitCooldownTicks());
    }
    public boolean status(LivingEntity target,net.minecraft.world.effect.MobEffectInstance effect){
        return valid()&&FamilyModules.permitsStatus(actor,target,effect,lease)&&PowerRuntime.applyStatus(actor,target,effect,lease);
    }
    /** Release this exact source even after revocation; never removes another lease's contribution. */
    public PowerRuntime.StatusRelease releaseStatuses(){return PowerRuntime.releaseStatuses(actor,lease);}
    public boolean spawn(LeasedFamilyController controller){return FamilyConstructs.spawn(this,controller);}
    public boolean spawnFunded(LeasedFamilyController controller){return FamilyConstructs.spawnFunded(this,controller);}
    public PowerEffectEntity effect(int style,Vec3 origin,Vec3 end,float radius,int ticks){
        if(!valid()||!Float.isFinite(radius)||radius<=0||radius>limits().range()||style<0||style>PowerEffectEntity.SOUL_STATE||ticks<1||ticks>limits().durationTicks()||origin.distanceToSqr(actor.position())>limits().range()*limits().range()
                ||end.distanceToSqr(actor.position())>limits().range()*limits().range())return null;
        return PowerEffectEntity.spawn(actor,abilityId(),style,origin,end,radius,ticks);
    }
}
