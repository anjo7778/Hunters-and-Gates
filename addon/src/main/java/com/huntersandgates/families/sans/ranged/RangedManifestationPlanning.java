package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** One earned intensity through the original output-price/forecast owner.
 * Preparation never starts a manifestation, grants a stage or debits mana. */
public final class RangedManifestationPlanning {
    public static final class Prepared {
        private final ServerPlayer owner;
        private final PowerCatalog.Ability original;
        private final RangedManaPlanner.WorkQuote resource;
        private final RangedManifestationRules.Intensity intensity;
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,Choice choice){
            this.owner=owner;this.original=original;this.resource=choice.resource();this.intensity=choice.intensity();
        }
        public RangedManaPlanner.WorkQuote resource(){return resource;}
        public RangedManifestationRules.Intensity intensity(){return intensity;}
        public boolean currentObservation(ServerPlayer actor){return actor==owner&&RangedManifestationEligibility.available(actor,original)
                &&intensity.ordinal()<=maximum(actor).ordinal();}
    }
    public record Choice(RangedManifestationRules.Intensity intensity,RangedManaPlanner.WorkQuote resource){}
    private RangedManifestationPlanning(){}
    static RangedManifestationRules.Intensity maximum(ServerPlayer owner){
        return RangedManifestationRules.maximum(RangedLastJudgmentQualification.earnedStage(owner).orElse(null));
    }
    public static Optional<Prepared> prepare(ServerPlayer owner,PowerCatalog.Ability original,RangedPreferences choices,
            RangedCombatRuntime runtime,RangedDevelopmentLimits development){
        if(!RangedManifestationEligibility.available(owner,original)||!RangedManifestationController.canAdmit(owner))return Optional.empty();
        return choose(owner,choices,runtime,development,null).map(choice->new Prepared(owner,original,choice));
    }
    static Optional<Choice> choose(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,
            RangedDevelopmentLimits development,LeasedFamilyController existing){
        if(owner==null||choices==null||runtime==null||!runtime.live()||development==null)return Optional.empty();
        int emergency=HunterMana.cost(owner,AbilityCost.LOW);
        if(emergency<1||HunterMana.isFree(owner))return Optional.empty();
        // A downshift is chosen before payment. The existing source/music is
        // retained; no interval inherits the preceding higher paid output.
        var intensities=RangedManifestationRules.Intensity.values();
        for(int i=maximum(owner).ordinal();i>=0;i--){
            var intensity=intensities[i];
            var quote=RangedManaPlanner.work(owner,choices,runtime.capacity(),
                    new RangedCapacityLedger.Limits(development.blasterPoints,development.bonePoints),
                    RangedManaPlanner.Pool.UTILITY,RangedManifestationRules.WORK_WEIGHT,intensity.output,1,
                    emergency,runtime.manaDemands(existing),runtime.spending(),UncappedProgressionRules.Band.NOMINAL).quote();
            if(quote.isPresent())return Optional.of(new Choice(intensity,quote.orElseThrow()));
        }
        return Optional.empty();
    }
}
