package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** One fixed Low workload through the original output-price/forecast owner.
 * Preparation never starts a manifestation, grants a stage or debits mana. */
public final class RangedManifestationPlanning {
    public static final class Prepared {
        private final ServerPlayer owner;
        private final PowerCatalog.Ability original;
        private final RangedManaPlanner.WorkQuote resource;
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedManaPlanner.WorkQuote resource){
            this.owner=owner;this.original=original;this.resource=resource;
        }
        public RangedManaPlanner.WorkQuote resource(){return resource;}
        public boolean currentObservation(ServerPlayer actor){return actor==owner&&RangedManifestationEligibility.available(actor,original);}
    }
    private RangedManifestationPlanning(){}
    public static Optional<Prepared> prepare(ServerPlayer owner,PowerCatalog.Ability original,RangedPreferences choices,
            RangedCombatRuntime runtime,RangedDevelopmentLimits development){
        if(!RangedManifestationEligibility.available(owner,original)||!RangedManifestationController.canAdmit(owner))return Optional.empty();
        return quote(owner,choices,runtime,development,null).map(resource->new Prepared(owner,original,resource));
    }
    static Optional<RangedManaPlanner.WorkQuote> quote(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,
            RangedDevelopmentLimits development,LeasedFamilyController existing){
        if(owner==null||choices==null||runtime==null||!runtime.live()||development==null)return Optional.empty();
        int emergency=HunterMana.cost(owner,AbilityCost.LOW);
        if(emergency<1||HunterMana.isFree(owner))return Optional.empty();
        return RangedManaPlanner.work(owner,choices,runtime.capacity(),
                new RangedCapacityLedger.Limits(development.blasterPoints,development.bonePoints),
                RangedManaPlanner.Pool.UTILITY,RangedManifestationRules.WORK_WEIGHT,RangedManifestationRules.LOW_OUTPUT,1,
                emergency,runtime.manaDemands(existing),runtime.spending(),UncappedProgressionRules.Band.NOMINAL).quote();
    }
}
