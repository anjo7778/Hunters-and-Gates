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
        private final RangedBonePlanning.Prepared bones;
        private final RangedGravityPlanning.Prepared gravity;
        private final RangedShortcutPlanning.Prepared shortcut;
        private final RangedEvasionPlanning.Prepared evasion;
        private final RangedManifestationPlanning.Prepared manifestation;
        private final RangedAuthorityPlanning.Prepared authority;
        private final RangedVerdictPlanning.Prepared verdict;
        private final RangedFlightPlanning.Prepared flight;
        private final RangedUtilityPlanning.Prepared utility;
        private final RangedCapacityLedger.Occupied before;
        private RangedCapacityLedger.Occupied reserved;
        private RangedCapacityLedger.Reservation reservation;
        private RangedCapacityLedger.Lease lease;
        private UUID source;
        private boolean closed;
        private final boolean persistent;
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan){
            this(owner,original,runtime,choices,development,plan,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones){
            this(owner,original,runtime,choices,development,plan,bones,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity){
            this(owner,original,runtime,choices,development,plan,bones,gravity,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,RangedShortcutPlanning.Prepared shortcut){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,evasion,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedManifestationPlanning.Prepared manifestation){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,evasion,manifestation,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedManifestationPlanning.Prepared manifestation,RangedAuthorityPlanning.Prepared authority){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,evasion,manifestation,authority,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedManifestationPlanning.Prepared manifestation,RangedAuthorityPlanning.Prepared authority,RangedVerdictPlanning.Prepared verdict){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,evasion,manifestation,authority,verdict,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedManifestationPlanning.Prepared manifestation,RangedAuthorityPlanning.Prepared authority,RangedVerdictPlanning.Prepared verdict,RangedFlightPlanning.Prepared flight){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,evasion,manifestation,authority,verdict,flight,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedManifestationPlanning.Prepared manifestation,RangedAuthorityPlanning.Prepared authority,RangedVerdictPlanning.Prepared verdict,RangedFlightPlanning.Prepared flight,RangedUtilityPlanning.Prepared utility){
            if((plan==null?0:1)+(bones==null?0:1)+(gravity==null?0:1)+(shortcut==null?0:1)+(evasion==null?0:1)+(manifestation==null?0:1)+(authority==null?0:1)+(verdict==null?0:1)+(flight==null?0:1)+(utility==null?0:1)!=1)throw new IllegalArgumentException("Exactly one native action plan required");
            this.utility=utility;
            this.flight=flight;
            this.verdict=verdict;
            this.authority=authority;
            this.manifestation=manifestation;
            this.shortcut=shortcut;this.evasion=evasion;
            persistent=plan!=null&&RangedGasterIntent.requested(owner);
            this.gravity=gravity;
            this.owner=owner;this.original=original;this.runtime=runtime;this.choices=choices;this.development=development;this.plan=plan;this.bones=bones;
            definition=utility!=null?RangedExecutionDefinitions.utility(original):flight!=null?RangedExecutionDefinitions.flight(original):verdict!=null?RangedExecutionDefinitions.verdict(original):authority!=null?RangedExecutionDefinitions.authority(original):manifestation!=null?RangedExecutionDefinitions.manifestation(original):evasion!=null?RangedExecutionDefinitions.evasion(original):shortcut!=null?RangedExecutionDefinitions.shortcut(original):plan!=null?RangedExecutionDefinitions.gaster(original):bones!=null?RangedExecutionDefinitions.bones(original):RangedExecutionDefinitions.gravity(original);
            program=plan==null?null:RangedGasterEmissionProgram.prepare(plan);before=runtime.capacity().occupied();
        }
        public boolean persistent(){return persistent;}
        public ServerPlayer owner(){return owner;}
        public PowerCatalog.Ability original(){return original;}
        public PowerCatalog.Ability definition(){return definition;}
        public RangedGasterPlanning.Prepared gaster(){if(plan==null)throw new IllegalStateException("Not Gaster");return plan;}
        public RangedBonePlanning.Prepared bones(){if(bones==null)throw new IllegalStateException("Not Bone Dominion");return bones;}
        public boolean boneAction(){return bones!=null;}
        public boolean gravityAction(){return gravity!=null;}
        public boolean shortcutAction(){return shortcut!=null;}
        public boolean evasionAction(){return evasion!=null;}
        public boolean manifestationAction(){return manifestation!=null;}
        public boolean authorityAction(){return authority!=null;}
        public boolean verdictAction(){return verdict!=null;}
        public boolean flightAction(){return flight!=null;}
        public boolean utilityAction(){return utility!=null;}
        public RangedUtilityPlanning.Prepared utility(){if(utility==null)throw new IllegalStateException("Not an optional paid utility");return utility;}
        public RangedFlightPlanning.Prepared flight(){if(flight==null)throw new IllegalStateException("Not personal flight");return flight;}
        public RangedVerdictPlanning.Prepared verdict(){if(verdict==null)throw new IllegalStateException("Not earned Final Verdict");return verdict;}
        public RangedAuthorityPlanning.Prepared authority(){if(authority==null)throw new IllegalStateException("Not an earned Authority action");return authority;}
        public RangedManifestationPlanning.Prepared manifestation(){if(manifestation==null)throw new IllegalStateException("Not Low Manifestation");return manifestation;}
        public boolean movementAction(){return shortcut!=null||evasion!=null;}
        public RangedEvasionPlanning.Prepared evasion(){if(evasion==null)throw new IllegalStateException("Not evasion");return evasion;}
        public RangedShortcutPlanning.Prepared shortcut(){if(shortcut==null)throw new IllegalStateException("Not personal Shortcut");return shortcut;}
        public RangedGravityPlanning.Prepared gravity(){if(gravity==null)throw new IllegalStateException("Not soul gravity");return gravity;}
        public RangedGasterEmissionProgram.Program program(){if(program==null)throw new IllegalStateException("Not Gaster");return program;}
        public RangedCombatRuntime runtime(){return runtime;}
        public int nativePrice(){return utility!=null?utility.resource().numerical().nativeManaCost():flight!=null?flight.resource().numerical().nativeManaCost():verdict!=null?verdict.resource().numerical().nativeManaCost():authority!=null?authority.resource().numerical().nativeManaCost():manifestation!=null?manifestation.resource().numerical().nativeManaCost():evasion!=null?evasion.resource().numerical().nativeManaCost():shortcut!=null?shortcut.resource().numerical().nativeManaCost():gravity!=null?gravity.program().nativeEntryPrice():bones==null?program.nativeEntryPrice():bones.program().nativeEntryPrice();}
        public int nativeCooldown(){if(utility!=null)return original.cooldown();if(evasion!=null)return development.dodgeRecoveryTicks;return PowerCatalog.get().abilities().get(RangedLegacyRoutes.route(original.id()).orElseThrow().destination().canonicalRoot).cooldown();}
        private boolean observationCurrent(){return utility!=null?utility.currentObservation(owner):flight!=null?flight.currentObservation(owner):verdict!=null?verdict.currentObservation(owner):authority!=null?authority.currentObservation(owner):manifestation!=null?manifestation.currentObservation(owner):evasion!=null?runtime.evasionAvailable()&&evasion.currentObservation(owner):shortcut!=null?runtime.movementAvailable()&&shortcut.currentObservation(owner):gravity!=null?gravity.currentObservation(owner):bones==null?plan.geometry().currentObservation(owner)&&plan.chargeBenefitCurrent():bones.currentObservation(owner);}
        private boolean resourcesCurrent(){return utility!=null?utility.resource().current(owner,choices):flight!=null?flight.resource().current(owner,choices):verdict!=null?verdict.resource().current(owner,choices):authority!=null?authority.resource().current(owner,choices):manifestation!=null?manifestation.resource().current(owner,choices):evasion!=null?evasion.resource().current(owner,choices):shortcut!=null?shortcut.resource().current(owner,choices):gravity!=null?gravity.resource().current(owner,choices):bones==null?plan.resource().current(owner,choices):bones.resource().current(owner,choices);}
        private RangedCapacityLedger.Limits limits(){return RangedEarnedDevelopment.limits(owner,development);}
        public boolean retained(){
            return !closed&&runtime.live()&&(utility==null||utility.retained(owner))&&(manifestation==null||manifestation.currentObservation(owner))
                    &&(authority==null||authority.currentObservation(owner))&&(verdict==null||verdict.retained(owner))&&(flight==null||flight.retained(owner))
                    &&RangedEarnedDevelopment.current(owner).ordinal()>=development.ordinal();
        }
        /** Called by the original pinned native registry immediately before
         * its real debit. Read-only geometry, never payment/funding authority. */
        public boolean finalNativeGeometry(){return (utility==null||utility.currentObservation(owner))&&(evasion==null||evasion.currentActivation(owner))
                &&(verdict==null||verdict.currentObservation(owner))&&(flight==null||flight.currentObservation(owner))&&(bones==null||bones.currentActivation(owner))
                &&(plan==null||plan.chargeBenefitCurrent()&&plan.geometry().currentActivation(owner));}
        public boolean beforePayment(){
            if(!retained()||RangedNativeCooldownMigration.currentGroupRemaining(owner,original.id())>0||!resourcesCurrent()||!observationCurrent())return false;
            var current=RangedPreferencesStore.read(owner).preferences().orElse(null);if(!choices.equals(current))return false;
            if(reservation==null)return runtime.capacity().occupied().equals(before);
            return lease==null&&reservation.pending()&&runtime.capacity().occupied().equals(reserved)
                    &&runtime.capacity().valid(reservation,limits(),owner.server.getTickCount());
        }
        public boolean reserve(UUID nativeInvocation,UUID actualSource){
            if(source!=null||actualSource==null||nativeInvocation==null||!beforePayment())return false;
            reservation=utility!=null||flight!=null||verdict!=null||authority!=null||manifestation!=null||gravity!=null||shortcut!=null||evasion!=null?runtime.capacity().reserveUtility(nativeInvocation,actualSource,limits(),owner.server.getTickCount()).orElse(null)
                    :runtime.capacity().reserve(nativeInvocation,actualSource,bones==null?plan.geometry().weightedPoints():0,bones==null?0:bones.program().weightedPoints(),limits(),owner.server.getTickCount()).orElse(null);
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
        Optional<RangedCapacityLedger.Retained> retainedCapacity(UUID actualSource){
            if(!capacityActive(actualSource))return Optional.empty();
            var current=RangedEarnedDevelopment.current(owner);
            return runtime.capacity().retained(lease,RangedEarnedDevelopment.limits(owner,current),owner.server.getTickCount());
        }
        public boolean validatePending(UUID actualSource){
            if(source==null||!source.equals(actualSource)||!retained())return false;
            if(lease!=null)return lease.active();
            if(NativeCastCommits.rangedSpentFor(owner,this,actualSource))return reservation!=null
                    &&runtime.capacity().valid(reservation,limits(),owner.server.getTickCount())&&observationCurrent();
            return beforePayment();
        }
        public double totalNativeDamage(){
            if(verdict!=null)return verdict.maximumDamage();
            if(utility!=null||flight!=null||authority!=null||manifestation!=null||shortcut!=null||evasion!=null)throw new IllegalStateException("Utility has no independent damage budget");
            double total=gravity!=null?gravity.program().totalNativeDamage():bones==null?0:bones.program().totalNativeDamage();
            if(gravity==null&&bones==null)total=program.totalNativeDamage();
            if(!Double.isFinite(total)||total<=0)throw new IllegalStateException("Invalid committed ranged exposure budget");return total;
        }
        public void close(){
            if(closed)return;closed=true;
            if(lease!=null)runtime.capacity().release(lease);if(reservation!=null)runtime.capacity().abort(reservation);
        }
        public void committed(NativeCastCommits.Receipt receipt){
            if(receipt.actorId().equals(owner.getUUID())&&receipt.ability()==original&&receipt.paidAmount()==nativePrice())
                {RangedNativeCooldownMigration.preserveCommittedAlias(owner,receipt);runtime.spending(utility!=null?utility.resource().spending():flight!=null?flight.resource().spending():verdict!=null?verdict.resource().spending():authority!=null?authority.resource().spending():manifestation!=null?manifestation.resource().spending():evasion!=null?evasion.resource().spending():shortcut!=null?shortcut.resource().spending():gravity!=null?gravity.resource().spending():bones==null?plan.resource().spending():bones.resource().spending());
                 if(bones!=null)runtime.boneCommitted(bones.program().pattern());}
            else throw new IllegalStateException("Native ranged commit does not match its exact prepared alias/output");
        }
    }
    private RangedNativeAdmission(){}
    // Explain the original planner result. Re-running placement for a
    // diagnostic would compete with the player's own per-tick work budget.
    static String geometryFeedback(RangedBlasterGeometryPlan.Denial reason){
        return switch(reason){
            case WORK_BUDGET -> "Gaster placement reached its safety limit. Move closer or try a clearer angle.";
            case OBSTRUCTED_TARGET -> "The beam path is blocked. Try another angle.";
            case NO_CLEAR_MUZZLE -> "No clear space to summon Gaster here.";
            case NODE_OVERLAP -> "Gaster heads overlap. Try fewer heads or another formation.";
            case OUT_OF_REACH -> "That Gaster placement is out of reach.";
            case UNAVAILABLE -> "Gaster cannot verify the surrounding terrain.";
            case STALE_OBSERVATION,NO_TARGET,FOCUS_REQUIRED -> "Gaster needs a current visible target.";
            case INVALID_BATCH,BAD_CONTEXT,NONE -> "Gaster could not validate this placement.";
        };
    }
    private static Result deny(Denial denial,String reason){return new Result(denial,Optional.empty(),reason);}
    public static Result prepare(ServerPlayer owner,PowerCatalog.Ability canonical){
        if(owner==null||owner.server==null||!owner.server.isSameThread())return deny(Denial.UNAVAILABLE,"Original native player context required.");
        if(canonical==null||!canonical.family().equals("sans")||PowerCatalog.get().abilities().get(canonical.id())!=canonical)
            return deny(Denial.UNAVAILABLE,"This is not an owned Sans skill.");
        var currentRoute=RangedCurrentRoutes.route(com.huntersandgates.policy.PowerPolicyServer.sansRangedVersion(owner.server),canonical.id()).orElse(null);
        if(currentRoute==null||!currentRoute.castRequest())return deny(Denial.ARCHIVED,"This skill is unavailable, archived or passive.");
        var route=currentRoute.legacy();var utilityMode=currentRoute.utility();
        var runtime=RangedCombatRuntime.current(owner).orElse(null);
        if(runtime==null)return deny(Denial.MIGRATION,RangedPlayerSessions.pendingReason(owner));
        if(utilityMode==null&&route.destination()!=RangedLegacyRoutes.Destination.GASTER_DOMINION&&route.destination()!=RangedLegacyRoutes.Destination.BONE_DOMINION&&route.destination()!=RangedLegacyRoutes.Destination.SOUL_GRAVITY&&route.destination()!=RangedLegacyRoutes.Destination.SHORTCUT&&route.destination()!=RangedLegacyRoutes.Destination.AUTOMATIC_EVASION&&route.destination()!=RangedLegacyRoutes.Destination.MANIFESTATION&&route.destination()!=RangedLegacyRoutes.Destination.FINAL_VERDICT&&route.destination()!=RangedLegacyRoutes.Destination.LEVITATION&&RangedAuthorityRules.mode(canonical.id()).isEmpty())
            return deny(Denial.UNAVAILABLE,"This ranged action is not available yet.");
        var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        if(choices==null)return deny(Denial.SETTINGS,"Original Sans settings are unavailable and have been preserved.");
        try{
            if(RangedNativeCooldownMigration.currentGroupRemaining(owner,canonical.id())>0)
                return deny(Denial.COOLDOWN,"This Sans action is still recovering from its previous native cast.");
            int emergency=HunterMana.cost(owner,AbilityCost.LOW);
            if(emergency<1||HunterMana.isFree(owner))return deny(Denial.RESOURCE,"A valid native paid resource context is required.");
            var development=RangedEarnedDevelopment.current(owner);
            if(utilityMode!=null){
                var result=RangedUtilityPlanning.prepare(owner,canonical,choices,runtime,development).orElse(null);
                if(result==null)return deny(Denial.PLAN,"This utility requires the completed Judgment Job, a current supported observation and enough reserved native mana.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,null,null,null,null,result);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The original utility or resisted control context changed.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.LEVITATION){
                var result=RangedFlightPlanning.prepare(owner,canonical,choices,runtime,development).orElse(null);
                if(result==null)return deny(Denial.PLAN,"Personal flight needs the completed native Job, loaded ground within your hover height and enough unreserved mana.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,null,null,null,result);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The personal flight or resource context changed.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.FINAL_VERDICT){
                var result=RangedVerdictPlanning.prepare(owner,canonical,choices,runtime,development).orElse(null);
                if(result==null)return deny(Denial.PLAN,"Final Verdict requires Complete Authority, a visible Karma-marked hostile and enough unreserved mana.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,null,null,result);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The original Karma, target or resource context changed.");
            }
            if(RangedAuthorityRules.mode(canonical.id()).isPresent()){
                var result=RangedAuthorityPlanning.prepare(owner,canonical,choices,runtime,development).orElse(null);
                if(result==null)return deny(Denial.PLAN,"This Authority requires returned Last Judgment inheritance and a loaded, payable original territory.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,null,result);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The Authority source, territory or resource context changed.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.MANIFESTATION){
                var result=RangedManifestationPlanning.prepare(owner,canonical,choices,runtime,development).orElse(null);
                if(result==null)return deny(Denial.PLAN,"Low Manifestation requires the completed native Judgment Job, one source, and a payable reserved workload.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,result);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The Manifestation resource or native Job context changed.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.AUTOMATIC_EVASION){
                var observed=RangedThreatObservation.capture(owner).snapshot().orElse(null);
                if(observed==null||!observed.currentlyThreatened())return deny(Denial.OBSERVATION,"No current perceived incoming threat.");
                var result=RangedEvasionPlanning.prepare(owner,choices,runtime,development,observed,emergency);
                if(result.prepared().isEmpty())return deny(Denial.PLAN,"No safe paid evasion: "+result.denial());
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,result.prepared().orElseThrow());
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The evasion source/route changed.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.SHORTCUT){
                var result=RangedShortcutPlanning.prepare(owner,choices,runtime,development,emergency);
                if(result.prepared().isEmpty())return deny(Denial.PLAN,"Personal Shortcut cannot honor the request: "+result.denial());
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,result.prepared().orElseThrow());
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The personal route changed; request again.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.SOUL_GRAVITY){
                var focus=runtime.focus().orElse(null);
                var observed=RangedCombatObservation.captureForAction(owner,64,focus,t->t.level()==owner.level()&&owner.serverLevel().getWorldBorder().isWithinBounds(t.getBoundingBox()),RangedGravityPlanning.targetLimit(development)).orElse(null);
                if(observed==null||focus!=null&&observed.targets().stream().noneMatch(RangedCombatObservation.Target::focused))return deny(Denial.OBSERVATION,"No current legal gravity target observation.");
                var result=RangedGravityPlanning.prepare(owner,choices,observed,runtime,development,emergency);
                if(result.prepared().isEmpty())return deny(Denial.PLAN,"Soul gravity cannot honor the request: "+result.denial());
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,result.prepared().orElseThrow());
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The gravity plan changed; request again.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.BONE_DOMINION){
                runtime.capacity().tick(owner.server.getTickCount());
                int free=RangedEarnedDevelopment.limits(owner,development).bones()-runtime.capacity().occupied().bones();
                if(free<1)return deny(Denial.PLAN,"Bone Dominion cannot honor the request: CAPACITY");
                var focus=runtime.focus().orElse(null);
                var observed=RangedCombatObservation.captureForAction(owner,64,focus,t->t.level()==owner.level()&&owner.serverLevel().getWorldBorder().isWithinBounds(t.getBoundingBox())&&RangedAuthorityController.requestAllowsTarget(owner,t),Math.min(RangedCombatObservation.MAX_TARGETS,free)).orElse(null);
                if(observed==null||focus!=null&&observed.targets().stream().noneMatch(RangedCombatObservation.Target::focused))return deny(Denial.OBSERVATION,"No current legal bone target observation.");
                var result=RangedBonePlanning.prepare(owner,choices,observed,runtime,development,runtime.manaDemands(),emergency,runtime.recentBones());
                if(result.prepared().isEmpty())return deny(Denial.PLAN,"Bone Dominion cannot honor the request: "+result.denial());
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,result.prepared().orElseThrow());
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The bone plan changed; request again.");
            }
            double reach=128; // Independent loaded Gaster reach; travel range never sets attack range.
            runtime.capacity().tick(owner.server.getTickCount());
            int free=RangedEarnedDevelopment.limits(owner,development).blasters()-runtime.capacity().occupied().blasters();
            if(free<1)return deny(Denial.PLAN,"Gaster cannot honor the current request: CAPACITY");
            var focus=runtime.focus().orElse(null);
            var observed=RangedCombatObservation.captureForAction(owner,reach,focus,target->target.level()==owner.level()
                    &&owner.serverLevel().getWorldBorder().isWithinBounds(target.getBoundingBox())&&RangedAuthorityController.requestAllowsTarget(owner,target),Math.min(RangedCombatObservation.MAX_TARGETS,free)).orElse(null);
            if(observed==null)return deny(Denial.OBSERVATION,"No complete legal target observation is available.");
            if(focus!=null&&observed.targets().stream().noneMatch(RangedCombatObservation.Target::focused))
                return deny(Denial.OBSERVATION,"The focused target is outside the current legal visible observation.");
            var plan=RangedGasterPlanning.prepare(owner,choices,observed,runtime.capacity(),development,
                    development.ordinal()>=RangedDevelopmentLimits.ADVANCED.ordinal(),runtime.manaDemands(),runtime.committedDamage(),runtime.spending(),emergency,reach);
            if(plan.plan().isEmpty()&&plan.denial()==RangedGasterPlanning.Denial.GEOMETRY)
                return deny(Denial.PLAN,geometryFeedback(plan.geometryReason()));
            if(plan.plan().isEmpty())return deny(Denial.PLAN,"Gaster cannot honor the current request: "+(plan.denial()==RangedGasterPlanning.Denial.RESOURCE?plan.resourceReason():plan.denial()));
            var prepared=new Prepared(owner,canonical,runtime,choices,development,plan.plan().orElseThrow());
            if(!prepared.beforePayment())return deny(Denial.PLAN,"The native resource or target plan changed; request again.");
            return new Result(Denial.NONE,Optional.of(prepared),"");
        }catch(IllegalArgumentException|IllegalStateException invalid){return deny(Denial.PLAN,"Original native state is unavailable or requires custody review.");}
    }
}
