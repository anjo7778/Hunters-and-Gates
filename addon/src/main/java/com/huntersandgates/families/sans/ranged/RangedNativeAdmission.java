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
        private final RangedFlightPlanning.Prepared flight;
        private final RangedEyePlanning.Prepared eye;
        private final RangedManifestPlanning.Prepared manifest;
        private final RangedVerdictPlanning.Prepared verdict;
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
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,
                RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedFlightPlanning.Prepared flight){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,evasion,flight,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,
                RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedFlightPlanning.Prepared flight,RangedEyePlanning.Prepared eye){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,evasion,flight,eye,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,
                RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedFlightPlanning.Prepared flight,RangedEyePlanning.Prepared eye,RangedVerdictPlanning.Prepared verdict){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,evasion,flight,eye,verdict,null);
        }
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,
                RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedFlightPlanning.Prepared flight,RangedEyePlanning.Prepared eye,RangedVerdictPlanning.Prepared verdict,RangedManifestPlanning.Prepared manifest){
            this(owner,original,runtime,choices,development,plan,bones,gravity,shortcut,evasion,flight,eye,verdict,manifest,null);
        }
        private final RangedGatePlanning.Prepared gate;
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedCombatRuntime runtime,RangedPreferences choices,
                RangedDevelopmentLimits development,RangedGasterPlanning.Prepared plan,RangedBonePlanning.Prepared bones,RangedGravityPlanning.Prepared gravity,
                RangedShortcutPlanning.Prepared shortcut,RangedEvasionPlanning.Prepared evasion,RangedFlightPlanning.Prepared flight,RangedEyePlanning.Prepared eye,RangedVerdictPlanning.Prepared verdict,RangedManifestPlanning.Prepared manifest,RangedGatePlanning.Prepared gate){
            this.gate=gate;
            this.manifest=manifest;
            this.verdict=verdict;
            if((plan==null?0:1)+(bones==null?0:1)+(gravity==null?0:1)+(shortcut==null?0:1)+(evasion==null?0:1)+(flight==null?0:1)+(eye==null?0:1)+(verdict==null?0:1)+(manifest==null?0:1)+(gate==null?0:1)!=1)throw new IllegalArgumentException("Exactly one native action plan required");
            this.eye=eye;
            this.flight=flight;
            this.shortcut=shortcut;this.evasion=evasion;
            persistent=plan!=null&&RangedGasterIntent.requested(owner);
            this.gravity=gravity;
            this.owner=owner;this.original=original;this.runtime=runtime;this.choices=choices;this.development=development;this.plan=plan;this.bones=bones;
            definition=gate!=null?RangedExecutionDefinitions.gate(original):verdict!=null?RangedExecutionDefinitions.verdict(original):manifest!=null?RangedExecutionDefinitions.manifest(original):eye!=null?RangedExecutionDefinitions.eye(original):flight!=null?RangedExecutionDefinitions.flight(original):evasion!=null?RangedExecutionDefinitions.evasion(original):shortcut!=null?RangedExecutionDefinitions.shortcut(original):plan!=null?RangedExecutionDefinitions.gaster(original):bones!=null?RangedExecutionDefinitions.bones(original):RangedExecutionDefinitions.gravity(original);
            program=plan==null?null:RangedGasterEmissionProgram.prepare(plan);before=runtime.capacity().occupied();
        }
        public boolean persistent(){return persistent;}
        public ServerPlayer owner(){return owner;}
        public PowerCatalog.Ability original(){return original;}
        public PowerCatalog.Ability definition(){return definition;}
        public RangedGasterPlanning.Prepared gaster(){if(plan==null)throw new IllegalStateException("Not Gaster");return plan;}
        public RangedBonePlanning.Prepared bones(){if(bones==null)throw new IllegalStateException("Not Bone Dominion");return bones;}
        public boolean flightAction(){return flight!=null;}
        public boolean manifestAction(){return manifest!=null;}
        RangedManifestPlanning.Prepared manifest(){if(manifest==null)throw new IllegalStateException("Missing Manifestation");return manifest;}
        public boolean eyeAction(){return eye!=null;}
        public boolean gateAction(){return gate!=null;}
        RangedGatePlanning.Prepared gate(){if(gate==null)throw new IllegalStateException("Missing Gate");return gate;}
        public boolean verdictAction(){return verdict!=null;}
        public RangedVerdictPlanning.Prepared verdict(){if(verdict==null)throw new IllegalStateException("Not Final Verdict");return verdict;}
        RangedFlightPlanning.Prepared flight(){if(flight==null)throw new IllegalStateException("Not personal levitation");return flight;}
        public boolean boneAction(){return bones!=null;}
        public boolean gravityAction(){return gravity!=null;}
        public boolean shortcutAction(){return shortcut!=null;}
        public boolean evasionAction(){return evasion!=null;}
        public boolean movementAction(){return shortcut!=null||evasion!=null;}
        public RangedEvasionPlanning.Prepared evasion(){if(evasion==null)throw new IllegalStateException("Not evasion");return evasion;}
        public RangedShortcutPlanning.Prepared shortcut(){if(shortcut==null)throw new IllegalStateException("Not personal Shortcut");return shortcut;}
        public RangedGravityPlanning.Prepared gravity(){if(gravity==null)throw new IllegalStateException("Not soul gravity");return gravity;}
        public RangedGasterEmissionProgram.Program program(){if(program==null)throw new IllegalStateException("Not Gaster");return program;}
        public RangedCombatRuntime runtime(){return runtime;}
        public int nativePrice(){return gate!=null?gate.resource().numerical().nativeManaCost():verdict!=null?verdict.resource().numerical().nativeManaCost():manifest!=null?manifest.resource().numerical().nativeManaCost():eye!=null?eye.resource().numerical().nativeManaCost():flight!=null?flight.resource().numerical().nativeManaCost():evasion!=null?evasion.resource().numerical().nativeManaCost():shortcut!=null?shortcut.resource().numerical().nativeManaCost():gravity!=null?gravity.program().nativeEntryPrice():bones==null?program.nativeEntryPrice():bones.program().nativeEntryPrice();}
        public int nativeCooldown(){if(evasion!=null)return development.dodgeRecoveryTicks;return PowerCatalog.get().abilities().get(RangedLegacyRoutes.route(original.id()).orElseThrow().destination().canonicalRoot).cooldown();}
        private boolean observationCurrent(){return gate!=null?gate.currentObservation(owner):verdict!=null?verdict.currentObservation(owner):manifest!=null?manifest.currentObservation(owner):eye!=null?eye.currentObservation(owner):flight!=null?flight.currentObservation(owner):evasion!=null?runtime.evasionAvailable()&&evasion.currentObservation(owner):shortcut!=null?runtime.movementAvailable()&&shortcut.currentObservation(owner):gravity!=null?gravity.currentObservation(owner):bones==null?plan.chargeCurrent(owner)&&plan.geometry().currentObservation(owner):bones.currentObservation(owner);}
        private boolean resourcesCurrent(){return gate!=null?gate.resource().current(owner,choices):verdict!=null?verdict.resource().current(owner,choices):manifest!=null?manifest.resource().current(owner,choices):eye!=null?eye.resource().current(owner,choices):flight!=null?flight.resource().current(owner,choices):evasion!=null?evasion.resource().current(owner,choices):shortcut!=null?shortcut.resource().current(owner,choices):gravity!=null?gravity.resource().current(owner,choices):bones==null?plan.resource().current(owner,choices):bones.resource().current(owner,choices);}
        private RangedCapacityLedger.Limits limits(){return RangedCombatRuntime.liveLimits(owner,development);}
        public boolean retained(){
            return !closed&&runtime.live()
                    &&(manifest==null||manifest.hall()==null||RangedManifestPlanning.hallQualified(owner)&&RangedManifestPlanning.inside(owner,manifest.hall().anchor()))
                    &&(gate==null||RangedGatePlanning.qualified(owner))&&(verdict==null||RangedVerdictPlanning.qualified(owner))&&RangedBaselineDevelopment.fromMastery(PowerProgression.earned(owner,"sans")).ordinal()>=development.ordinal();
        }
        /** Called by the original pinned native registry immediately before
         * its real debit. Read-only geometry, never payment/funding authority. */
        public boolean finalNativeGeometry(){return gate!=null?gate.currentActivation(owner):verdict!=null?verdict.currentObservation(owner):manifest!=null?manifest.currentObservation(owner):eye!=null?eye.currentObservation(owner):flight!=null?flight.currentObservation(owner):evasion!=null?evasion.currentActivation(owner):bones!=null?bones.currentActivation(owner):plan==null||plan.chargeCurrent(owner)&&plan.geometry().currentActivation(owner);}
        public boolean beforePayment(){
            if(!retained()||RangedNativeCooldownMigration.currentGroupRemaining(owner,original.id())>0||!resourcesCurrent()||!observationCurrent())return false;
            var current=RangedPreferencesStore.read(owner).preferences().orElse(null);if(!choices.equals(current))return false;
            if(reservation==null)return runtime.capacity().occupied().equals(before);
            return lease==null&&reservation.pending()&&runtime.capacity().occupied().equals(reserved)
                    &&runtime.capacity().valid(reservation,limits(),owner.server.getTickCount());
        }
        public boolean reserve(UUID nativeInvocation,UUID actualSource){
            if(source!=null||actualSource==null||nativeInvocation==null||!beforePayment())return false;
            reservation=gate!=null?runtime.capacity().reserve(nativeInvocation,actualSource,gate.layout().blasters(),gate.layout().bones(),limits(),owner.server.getTickCount()).orElse(null)
                    :verdict!=null||manifest!=null||eye!=null||flight!=null||gravity!=null||shortcut!=null||evasion!=null?runtime.capacity().reserveUtility(nativeInvocation,actualSource,limits(),owner.server.getTickCount()).orElse(null)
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
            var current=RangedBaselineDevelopment.fromMastery(PowerProgression.earned(owner,"sans"));
            return runtime.capacity().retained(lease,RangedCombatRuntime.liveLimits(owner,current),owner.server.getTickCount());
        }
        public boolean validatePending(UUID actualSource){
            if(source==null||!source.equals(actualSource)||!retained())return false;
            if(lease!=null)return lease.active();
            if(NativeCastCommits.rangedSpentFor(owner,this,actualSource))return reservation!=null
                    &&runtime.capacity().valid(reservation,limits(),owner.server.getTickCount())&&observationCurrent();
            return beforePayment();
        }
        public double totalNativeDamage(){
            if(gate!=null)return gate.total();
            if(verdict!=null)return verdict.damage();
            if(manifest!=null||eye!=null||flight!=null||shortcut!=null||evasion!=null)throw new IllegalStateException("Personal movement/perception/Manifestation has no damage budget");
            double total=gravity!=null?gravity.program().totalNativeDamage():bones==null?0:bones.program().totalNativeDamage();
            if(gravity==null&&bones==null)for(var shot:program.shots())total+=program.nativeDamage(shot);
            if(!Double.isFinite(total)||total<=0)throw new IllegalStateException("Invalid committed ranged exposure budget");return total;
        }
        public void close(){
            if(closed)return;closed=true;
            if(lease!=null)runtime.capacity().release(lease);if(reservation!=null)runtime.capacity().abort(reservation);
        }
        public void committed(NativeCastCommits.Receipt receipt){
            if(receipt.actorId().equals(owner.getUUID())&&receipt.ability()==original&&receipt.paidAmount()==nativePrice())
                {RangedNativeCooldownMigration.preserveCommittedAlias(owner,receipt);runtime.spending(gate!=null?gate.resource().spending():verdict!=null?verdict.resource().spending():manifest!=null?manifest.resource().spending():eye!=null?eye.resource().spending():flight!=null?flight.resource().spending():evasion!=null?evasion.resource().spending():shortcut!=null?shortcut.resource().spending():gravity!=null?gravity.resource().spending():bones==null?plan.resource().spending():bones.resource().spending());
                 if(bones!=null)runtime.boneCommitted(bones.program().pattern());}
            else throw new IllegalStateException("Native ranged commit does not match its exact prepared alias/output");
        }
    }
    private RangedNativeAdmission(){}
    private static Result deny(Denial denial,String reason){return new Result(denial,Optional.empty(),reason);}
    public static Result prepare(ServerPlayer owner,PowerCatalog.Ability canonical){
        if(canonical==null||!canonical.family().equals("sans")||PowerCatalog.get().abilities().get(canonical.id())!=canonical)
            return deny(Denial.UNAVAILABLE,"This is not an owned Sans skill.");
        var route=RangedLegacyRoutes.route(canonical.id()).orElse(null);
        boolean awakenedEye=route!=null&&route.destination()==RangedLegacyRoutes.Destination.KARMA&&RangedEyeIntent.requested(owner);
        if(route==null||!route.destination().castRequest()&&!awakenedEye)return deny(Denial.ARCHIVED,"This legacy skill is archived or passive.");
        var runtime=RangedCombatRuntime.current(owner).orElse(null);
        if(runtime==null)return deny(Denial.MIGRATION,RangedPlayerSessions.pendingReason(owner));
        if(!awakenedEye&&route.destination()!=RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT&&route.destination()!=RangedLegacyRoutes.Destination.JUDGMENT_HALL&&route.destination()!=RangedLegacyRoutes.Destination.MANIFESTATION&&route.destination()!=RangedLegacyRoutes.Destination.GASTER_DOMINION&&route.destination()!=RangedLegacyRoutes.Destination.BONE_DOMINION&&route.destination()!=RangedLegacyRoutes.Destination.SOUL_GRAVITY&&route.destination()!=RangedLegacyRoutes.Destination.SHORTCUT&&route.destination()!=RangedLegacyRoutes.Destination.AUTOMATIC_EVASION&&route.destination()!=RangedLegacyRoutes.Destination.LEVITATION&&route.destination()!=RangedLegacyRoutes.Destination.FINAL_VERDICT)
            return deny(Denial.UNAVAILABLE,"This ranged action is not available yet.");
        var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        if(choices==null)return deny(Denial.SETTINGS,"Original Sans settings are unavailable and have been preserved.");
        try{
            if(RangedNativeCooldownMigration.currentGroupRemaining(owner,canonical.id())>0)
                return deny(Denial.COOLDOWN,"This Sans action is still recovering from its previous native cast.");
            int emergency=HunterMana.cost(owner,AbilityCost.LOW);
            if(emergency<1||HunterMana.isFree(owner))return deny(Denial.RESOURCE,"A valid native paid resource context is required.");
            var development=RangedBaselineDevelopment.fromMastery(PowerProgression.earned(owner,"sans"));
            if(route.destination()==RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT){
                if(!RangedGatePlanning.qualified(owner))return deny(Denial.PLAN,"Gate of Judgment requires earned Authority.");
                var gate=RangedGatePlanning.prepare(owner,choices,runtime,development,emergency).orElse(null);
                if(gate==null)return deny(Denial.PLAN,"Select Gate of Judgment with a visible hostile, clear space and free Gaster and bone capacity.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,null,null,null,null,gate);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"Gate admission changed.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.JUDGMENT_HALL){
                if(!RangedManifestPlanning.hallQualified(owner)||choices.authority()!=RangedPreferences.Authority.DOMAIN
                        ||runtime.hall()!=null)return deny(Denial.PLAN,"Judgment Hall requires earned Authority and a free Domain.");
                var center=new JudgmentHallFootprint.Anchor(owner.getX(),owner.getY(),owner.getZ());
                var result=RangedManifestPlanning.hall(owner,choices,runtime,development,emergency,null,center).orElse(null);
                if(result==null)return deny(Denial.PLAN,"Judgment Hall needs visible, loaded space and sufficient mana above reserve.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,null,null,null,result);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"Judgment Hall admission changed.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.MANIFESTATION){
                if(!RangedSovereignResistance.active(owner)||choices.authority()!=RangedPreferences.Authority.MANIFESTATION
                        ||runtime.manifestation()!=null)return deny(Denial.PLAN,"Select Manifestation after native Soul Warden Job Change.");
                var result=RangedManifestPlanning.prepare(owner,choices,runtime,development,emergency,null).orElse(null);
                if(result==null)return deny(Denial.PLAN,"Manifestation cannot sustain a paid interval while protecting your reserve.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,null,null,null,result);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"Manifestation admission changed.");
            }
            if(awakenedEye){
                if(runtime.awakenedEye()!=null)return deny(Denial.PLAN,"Awakened Eye is already active.");
                var result=RangedEyePlanning.prepare(owner,choices,runtime,development,emergency,null).orElse(null);
                if(result==null||!RangedEyeIntent.claim(owner))return deny(Denial.PLAN,"Awakened Eye cannot honor the current paid resource context.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,null,result);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The awakened Eye context changed; request again.");
            }
            // Authority stages will be supplied by the separate genuinely earned
            // trial owner; legacy Transcendent labels never grant them here.
            if(route.destination()==RangedLegacyRoutes.Destination.FINAL_VERDICT){
                if(!RangedVerdictPlanning.qualified(owner))return deny(Denial.UNAVAILABLE,"Final Verdict is unavailable; its earned Complete Authority path is not ready.");
                var result=RangedVerdictPlanning.prepare(owner,choices,runtime,development,emergency).orElse(null);
                if(result==null)return deny(Denial.PLAN,"Final Verdict requires an actually marked visible legal target and its finite paid native resource context.");
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,null,null,result);
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The original Verdict context changed; request again.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.LEVITATION){
                if(runtime.personalFlight()!=null)return deny(Denial.PLAN,"Personal levitation is already active.");
                var result=RangedFlightPlanning.prepare(owner,choices,runtime,development,emergency,null);
                if(result.prepared().isEmpty())return deny(Denial.PLAN,"Personal levitation cannot honor the request: "+result.denial());
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,null,null,null,null,result.prepared().orElseThrow());
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The personal motion context changed; request again.");
            }
            if(route.destination()==RangedLegacyRoutes.Destination.AUTOMATIC_EVASION){
                var observed=RangedCombatRuntime.automaticObservation(owner);
                if(observed==null)observed=RangedThreatObservation.capture(owner).snapshot().orElse(null);
                if(observed==null||!observed.current(owner)||!observed.currentlyThreatened())return deny(Denial.OBSERVATION,"No current perceived incoming threat.");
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
                int free=RangedCombatRuntime.liveLimits(owner,development).bones()-runtime.capacity().occupied().bones();
                if(free<1)return deny(Denial.PLAN,"Bone Dominion cannot honor the request: CAPACITY");
                var focus=runtime.focus().orElse(null);
                var observed=RangedCombatObservation.captureForAction(owner,64,focus,t->t.level()==owner.level()&&owner.serverLevel().getWorldBorder().isWithinBounds(t.getBoundingBox()),Math.min(RangedCombatObservation.MAX_TARGETS,free)).orElse(null);
                if(observed==null||focus!=null&&observed.targets().stream().noneMatch(RangedCombatObservation.Target::focused))return deny(Denial.OBSERVATION,"No current legal bone target observation.");
                var result=RangedBonePlanning.prepare(owner,choices,observed,runtime,development,runtime.manaDemands(),emergency,runtime.recentBones());
                if(result.prepared().isEmpty())return deny(Denial.PLAN,"Bone Dominion cannot honor the request: "+result.denial());
                var prepared=new Prepared(owner,canonical,runtime,choices,development,null,result.prepared().orElseThrow());
                return prepared.beforePayment()?new Result(Denial.NONE,Optional.of(prepared),""):deny(Denial.PLAN,"The bone plan changed; request again.");
            }
            double reach=128; // Independent loaded Gaster reach; travel range never sets attack range.
            runtime.capacity().tick(owner.server.getTickCount());
            int free=RangedCombatRuntime.liveLimits(owner,development).blasters()-runtime.capacity().occupied().blasters();
            if(free<1)return deny(Denial.PLAN,"Gaster cannot honor the current request: CAPACITY");
            var focus=runtime.focus().orElse(null);
            var observed=RangedCombatObservation.captureForAction(owner,reach,focus,target->target.level()==owner.level()
                    &&owner.serverLevel().getWorldBorder().isWithinBounds(target.getBoundingBox()),Math.min(RangedCombatObservation.MAX_TARGETS,free)).orElse(null);
            if(observed==null)return deny(Denial.OBSERVATION,"No complete legal target observation is available.");
            if(focus!=null&&observed.targets().stream().noneMatch(RangedCombatObservation.Target::focused))
                return deny(Denial.OBSERVATION,"The focused target is outside the current legal visible observation.");
            var plan=RangedGasterPlanning.prepare(owner,choices,observed,runtime.capacity(),development,
                    development.ordinal()>=RangedDevelopmentLimits.ADVANCED.ordinal(),runtime.manaDemands(),runtime.committedDamage(),runtime.spending(),emergency,reach);
            runtime.observedGasterPreparation(plan);
            if(plan.plan().isEmpty())return deny(Denial.PLAN,"Gaster cannot honor the current request: "+(plan.denial()==RangedGasterPlanning.Denial.RESOURCE?plan.resourceReason():plan.denial()));
            var prepared=new Prepared(owner,canonical,runtime,choices,development,plan.plan().orElseThrow());
            if(!prepared.beforePayment())return deny(Denial.PLAN,"The native resource or target plan changed; request again.");
            return new Result(Denial.NONE,Optional.of(prepared),"");
        }catch(IllegalArgumentException|IllegalStateException invalid){return deny(Denial.PLAN,"Original native state is unavailable or requires custody review.");}
    }
}
