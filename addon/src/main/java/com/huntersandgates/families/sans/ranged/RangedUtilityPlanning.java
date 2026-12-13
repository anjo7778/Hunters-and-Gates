package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** Read-only optional utility admission. Real learning, native payment and
 * the current original control owner still authorize every effect. */
public final class RangedUtilityPlanning {
    public static final class Prepared {
        private final ServerPlayer owner;private final ServerLevel level;private final PowerCatalog.Ability original;
        private final RangedUtilityRules.Mode mode;private final RangedManaPlanner.WorkQuote resource;
        private final PowerOperations.ResistedRelease release;
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedUtilityRules.Mode mode,
                RangedManaPlanner.WorkQuote resource,PowerOperations.ResistedRelease release){
            this.owner=owner;level=owner.serverLevel();this.original=original;this.mode=mode;this.resource=resource;this.release=release;
        }
        public RangedUtilityRules.Mode mode(){return mode;}public RangedManaPlanner.WorkQuote resource(){return resource;}
        public PowerOperations.ResistedRelease release(){return release;}
        public boolean retained(ServerPlayer actor){return actor==owner&&actor.serverLevel()==level&&available(actor,original);}
        public boolean currentObservation(ServerPlayer actor){return retained(actor)&&(release==null
                ||release.current(actor)&&release.resistedBy(resource.numerical().outputRawIntelligence()));}
    }
    private RangedUtilityPlanning(){}
    public static boolean available(ServerPlayer owner,PowerCatalog.Ability original){return owner!=null&&owner.server.isSameThread()
            &&owner.isAlive()&&!owner.isRemoved()&&!owner.isCreative()&&!owner.isSpectator()&&!owner.isInvulnerable()&&!owner.noPhysics
            &&original!=null&&RangedUtilityRules.mode(original.id()).isPresent()&&original.family().equals("sans")
            &&PowerCatalog.get().abilities().get(original.id())==original&&HunterAdvancements.permits(owner,original)
            &&RangedJobTrial.adopted(owner)
            &&(RangedUtilityRules.BREAK_FREE.equals(original.id())
                ?RangedManifestationEligibility.qualified(owner):RangedLearningEligibility.utilityUnlocked(owner,original.id()))
            &&!PowerOperations.suppressed(owner);}
    public static Optional<Prepared> prepare(ServerPlayer owner,PowerCatalog.Ability original,RangedPreferences choices,
            RangedCombatRuntime runtime,RangedDevelopmentLimits development){
        if(!available(owner,original)||runtime==null||!runtime.live()||choices==null||development==null)return Optional.empty();
        var mode=RangedUtilityRules.mode(original.id()).orElseThrow();
        if(mode==RangedUtilityRules.Mode.EYE&&!RangedUtilityController.canAdmitEye(owner))return Optional.empty();
        var release=mode==RangedUtilityRules.Mode.BREAK_FREE?PowerOperations.observeResistedRelease(owner).orElse(null):null;
        if(mode==RangedUtilityRules.Mode.BREAK_FREE&&release==null)return Optional.empty();
        int emergency=HunterMana.cost(owner,AbilityCost.LOW);if(emergency<1||HunterMana.isFree(owner))return Optional.empty();
        var limits=RangedEarnedDevelopment.limits(owner,development);
        var result=mode==RangedUtilityRules.Mode.EYE
                ?RangedManaPlanner.utility(owner,choices,runtime.capacity(),limits,RangedUtilityRules.SAMPLES,emergency,runtime.spending(),runtime.manaDemands())
                :RangedManaPlanner.work(owner,choices,runtime.capacity(),limits,RangedManaPlanner.Pool.UTILITY,release.work(),1,1,
                    emergency,runtime.manaDemands(),runtime.spending(),UncappedProgressionRules.Band.NOMINAL);
        var quote=result.quote().orElse(null);if(quote==null)return Optional.empty();
        var prepared=new Prepared(owner,original,mode,quote,release);
        return prepared.currentObservation(owner)?Optional.of(prepared):Optional.empty();
    }
}
