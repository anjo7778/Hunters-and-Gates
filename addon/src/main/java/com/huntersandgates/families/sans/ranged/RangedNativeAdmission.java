package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.progression.PowerProgression;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** Actual player preparation for the original native cast frame. Preparing a
 * plan cannot mint payment/funding; NativeCastCommits must retain this exact
 * object, execute its reviewed definition and commit the native MP/cooldown. */
public final class RangedNativeAdmission {
    public enum Denial { NONE,MIGRATION,SETTINGS,COOLDOWN,ARCHIVED,UNAVAILABLE,RESOURCE,OBSERVATION,PLAN }
    public record Result(Denial denial,Optional<Prepared> prepared,String reason){}
    public static final class Prepared {
        private final ServerPlayer owner;
        private final PowerCatalog.Ability original,definition;
        private final RangedCombatRuntime runtime;
        private final RangedPreferences choices;
        private final RangedDevelopmentLimits development;
        private final RangedGasterPlanning.Prepared plan;
        private final RangedGasterEmissionProgram.Program program;
        private final RangedCapacityLedger.Occupied before;
        private RangedCapacityLedger.Occupied reserved;
        private RangedCapacityLedger.Reservation reservation;
        private RangedCapacityLedger.Lease lease;
        private UUID source;
        private boolean closed;
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan){
            this.owner=owner;this.original=original;this.runtime=runtime;this.choices=choices;this.development=development;this.plan=plan;
            definition=RangedExecutionDefinitions.gaster(original);program=RangedGasterEmissionProgram.prepare(plan);before=runtime.capacity().occupied();
        }
        public ServerPlayer owner(){return owner;}
        public PowerCatalog.Ability original(){return original;}
        public PowerCatalog.Ability definition(){return definition;}
        public RangedGasterPlanning.Prepared gaster(){return plan;}
        public RangedGasterEmissionProgram.Program program(){return program;}
        public RangedCombatRuntime runtime(){return runtime;}
        public int nativePrice(){return program.nativeEntryPrice();}
        public int nativeCooldown(){return PowerCatalog.get().abilities().get("gaster_blaster").cooldown();}
        private RangedCapacityLedger.Limits limits(){return new RangedCapacityLedger.Limits(development.blasterPoints,development.bonePoints);}
        public boolean retained(){
            return !closed&&runtime.live()&&RangedBaselineDevelopment.fromMastery(PowerProgression.earned(owner,"sans")).ordinal()>=development.ordinal();
        }
        public boolean beforePayment(){
            if(!retained()||RangedNativeCooldownMigration.currentGroupRemaining(owner,original.id())>0||!plan.resource().current(owner,choices)||!plan.geometry().currentObservation(owner))return false;
            var current=RangedPreferencesStore.read(owner).preferences().orElse(null);if(!choices.equals(current))return false;
            if(reservation==null)return runtime.capacity().occupied().equals(before);
            return lease==null&&reservation.pending()&&runtime.capacity().occupied().equals(reserved)
                    &&runtime.capacity().valid(reservation,limits(),owner.server.getTickCount());
        }
        public boolean reserve(UUID nativeInvocation,UUID actualSource){
            if(source!=null||actualSource==null||nativeInvocation==null||!beforePayment())return false;
            reservation=runtime.capacity().reserve(nativeInvocation,actualSource,plan.geometry().weightedPoints(),0,limits(),owner.server.getTickCount()).orElse(null);
            if(reservation==null)return false;source=actualSource;reserved=runtime.capacity().occupied();return true;
        }
        /** Called only by the original funding owner after an exact native debit.
         * Readiness and an integer price alone can never activate capacity. */
        public boolean activateCapacity(UUID actualSource){
            if(!retained()||source==null||!source.equals(actualSource)||lease!=null||reservation==null
                    ||!NativeCastCommits.rangedSpentFor(owner,this,actualSource))return false;
            lease=runtime.capacity().commit(reservation,limits(),owner.server.getTickCount()).orElse(null);return lease!=null;
        }
        public boolean capacityActive(UUID actualSource){return retained()&&source!=null&&source.equals(actualSource)&&lease!=null&&lease.active();}
        public boolean validatePending(UUID actualSource){
            if(source==null||!source.equals(actualSource)||!retained())return false;
            if(lease!=null)return lease.active();
            if(NativeCastCommits.rangedSpentFor(owner,this,actualSource))return reservation!=null
                    &&runtime.capacity().valid(reservation,limits(),owner.server.getTickCount())&&plan.geometry().currentObservation(owner);
            return beforePayment();
        }
        public double totalNativeDamage(){
            double total=0;for(var shot:program.shots())total+=program.nativeDamage(shot);
            if(!Double.isFinite(total)||total<=0)throw new IllegalStateException("Invalid committed Gaster exposure budget");return total;
        }
        public void close(){
            if(closed)return;closed=true;
            if(lease!=null)runtime.capacity().release(lease);if(reservation!=null)runtime.capacity().abort(reservation);
        }
        public void committed(NativeCastCommits.Receipt receipt){
            if(receipt.actorId().equals(owner.getUUID())&&receipt.ability()==original&&receipt.paidAmount()==nativePrice())
                {RangedNativeCooldownMigration.preserveCommittedAlias(owner,receipt);runtime.spending(plan.resource().spending());}
            else throw new IllegalStateException("Native ranged commit does not match its exact prepared alias/output");
        }
    }
    private RangedNativeAdmission(){}
    private static Result deny(Denial denial,String reason){return new Result(denial,Optional.empty(),reason);}
    public static Result prepare(ServerPlayer owner,PowerCatalog.Ability canonical){
        if(canonical==null||!canonical.family().equals("sans")||PowerCatalog.get().abilities().get(canonical.id())!=canonical)
            return deny(Denial.UNAVAILABLE,"This is not an owned Sans skill.");
        var route=RangedLegacyRoutes.route(canonical.id()).orElse(null);
        if(route==null||!route.destination().castRequest())return deny(Denial.ARCHIVED,"This legacy skill is archived or passive.");
        var runtime=RangedCombatRuntime.current(owner).orElse(null);
        if(runtime==null)return deny(Denial.MIGRATION,RangedPlayerSessions.pendingReason(owner));
        if(route.destination()!=RangedLegacyRoutes.Destination.GASTER_DOMINION)
            return deny(Denial.UNAVAILABLE,"This ranged action is not available yet.");
        var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        if(choices==null)return deny(Denial.SETTINGS,"Original Sans settings are unavailable and have been preserved.");
        try{
            if(RangedNativeCooldownMigration.currentGroupRemaining(owner,canonical.id())>0)
                return deny(Denial.COOLDOWN,"Gaster is still recovering from its previous native cast.");
            int emergency=HunterMana.cost(owner,AbilityCost.LOW);
            if(emergency<1||HunterMana.isFree(owner))return deny(Denial.RESOURCE,"A valid native paid resource context is required.");
            var development=RangedBaselineDevelopment.fromMastery(PowerProgression.earned(owner,"sans"));
            // Authority stages will be supplied by the separate genuinely earned
            // trial owner; legacy Transcendent labels never grant them here.
            double reach=128; // Independent loaded Gaster reach; travel range never sets attack range.
            var focus=runtime.focus().orElse(null);
            var observed=RangedCombatObservation.capture(owner,reach,focus,target->target.level()==owner.level()
                    &&owner.serverLevel().getWorldBorder().isWithinBounds(target.getBoundingBox())).orElse(null);
            if(observed==null)return deny(Denial.OBSERVATION,"No complete legal target observation is available.");
            if(focus!=null&&observed.targets().stream().noneMatch(RangedCombatObservation.Target::focused))
                return deny(Denial.OBSERVATION,"The focused target is outside the current legal visible observation.");
            var plan=RangedGasterPlanning.prepare(owner,choices,observed,runtime.capacity(),development,
                    development.ordinal()>=RangedDevelopmentLimits.ADVANCED.ordinal(),List.of(),runtime.committedDamage(),runtime.spending(),emergency,reach);
            if(plan.plan().isEmpty())return deny(Denial.PLAN,"Gaster cannot honor the current request: "+plan.denial());
            var prepared=new Prepared(owner,canonical,runtime,choices,development,plan.plan().orElseThrow());
            if(!prepared.beforePayment())return deny(Denial.PLAN,"The native resource or target plan changed; request again.");
            return new Result(Denial.NONE,Optional.of(prepared),"");
        }catch(IllegalArgumentException|IllegalStateException invalid){return deny(Denial.PLAN,"Original native state is unavailable or requires custody review.");}
    }
}
