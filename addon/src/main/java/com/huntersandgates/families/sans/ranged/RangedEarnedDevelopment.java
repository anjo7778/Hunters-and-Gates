package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.progression.PowerProgression;
import net.minecraft.server.level.ServerPlayer;

/** Actual original mastery plus the separate earned encounter certificate.
 * Character level and legacy Transcendent labels never supply a trial stage. */
public final class RangedEarnedDevelopment {
    private RangedEarnedDevelopment() {}

    public static RangedDevelopmentLimits current(ServerPlayer player) {
        var baseline=RangedBaselineDevelopment.fromMastery(PowerProgression.earned(player,"sans"));
        var authority=RangedLastJudgmentQualification.earnedStage(player).orElse(null);
        if(authority==AuthorityLedger.Stage.COMPLETE)return RangedDevelopmentLimits.COMPLETE_AUTHORITY;
        if(authority==AuthorityLedger.Stage.PARTIAL)return RangedDevelopmentLimits.PARTIAL_AUTHORITY;
        return baseline;
    }
    /** The existing paid manifestation is one non-stacking capacity source.
     * Every new attack still reserves these points and pays its own work. */
    public static RangedCapacityLedger.Limits limits(ServerPlayer player,RangedDevelopmentLimits development){
        var intensity=RangedManifestationController.observedIntensity(player).orElse(null);
        return new RangedCapacityLedger.Limits(
                RangedManifestationRules.enhancedCapacity(development.blasterPoints,72,intensity),
                RangedManifestationRules.enhancedCapacity(development.bonePoints,384,intensity));
    }
}
