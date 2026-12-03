package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.PowerProgression;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.SystemAuthorityManager;
import static com.huntersandgates.families.sans.JudgmentTrialProgress.Trial;
import static com.huntersandgates.families.sans.JudgmentTrialRules.Stage;

/** Read-only earned qualification. Legacy mastery/Authority and native jobs are never rewritten. */
public final class SansQualification {
    private SansQualification() {}
    private static boolean owner(ServerPlayer p) {
        return p != null && p.getServer() != null && p.getServer().isSameThread()
                && p.isAlive() && !p.isRemoved() && !p.isSpectator() && PowerCombat.eligible(p,PowerFamily.SANS);
    }
    public static int effectiveLevel(ServerPlayer player, int originalLevel) {
        return SansProgressionLevels.effective(originalLevel, player == null ? 0
                : SystemAuthorityManager.levelCap(player.serverLevel()));
    }
    public static boolean branchCertified(ServerPlayer player, SansBranchMastery.Branch branch) {
        return owner(player) && branch != null && (branchMask(player) & branch.bit()) != 0;
    }
    public static int branchMask(ServerPlayer player) {
        return owner(player) ? PowerProgression.get(player).map(p->p.families().get("sans"))
                .map(SansBranchMastery::mask).orElse(0) : 0;
    }
    public static boolean mayEnterTranscendent(ServerPlayer player) {
        return owner(player) && NativeHunterAccess.level(player) >= effectiveLevel(player,100)
                && PowerProgression.earned(player,"sans") == PowerMastery.TRANSCENDENT
                && branchMask(player) == JudgmentTrialRules.ALL_MASTER_BRANCHES;
    }
    public static boolean newTranscendent(ServerPlayer player) {
        return mayEnterTranscendent(player) && JudgmentTrialStore.read(player)
                .filter(s->s.certified(Trial.TRANSCENDENCE)).isPresent();
    }
    public static Stage stage(ServerPlayer player) {
        if (!owner(player)) return Stage.UNCLAIMED;
        var nativeJob=JudgmentNativeAccess.view(player);
        if (nativeJob.isEmpty() || !nativeJob.get().soulWarden() || !nativeJob.get().nativeFinished()) return Stage.UNCLAIMED;
        if (!newTranscendent(player)) return Stage.SOUL_WARDEN;
        if (!nativeAuthorityAttuned(player) || !JudgmentTrialStore.read(player).filter(s->s.certified(Trial.AUTHORITY)).isPresent())
            return Stage.SOVEREIGN_OF_JUDGMENT;
        return nativeGodQualification(player) && JudgmentTrialStore.read(player).filter(s->s.certified(Trial.ASCENSION)).isPresent()
                ? Stage.GOD_OF_JUDGMENT : Stage.ABSOLUTE_JUDGMENT;
    }
    public static boolean trueAuthority(ServerPlayer player) { return stage(player).ordinal() >= Stage.ABSOLUTE_JUDGMENT.ordinal(); }
    public static boolean godQualified(ServerPlayer player) { return stage(player) == Stage.GOD_OF_JUDGMENT; }
    /** The pinned API has no verified family-specific fragment/attunement owner. Never fabricate one from level or an addon flag. */
    static boolean nativeAuthorityAttuned(ServerPlayer player) { return false; }
    static boolean nativeGodQualification(ServerPlayer player) { return false; }
    public static String lockReason(ServerPlayer player, Trial trial) {
        if (!owner(player)) return "An awakened Sans owner is required.";
        return switch(trial) {
            case JOB_CHANGE -> JudgmentTrialStore.jobReady(player) ? "" : "Earn native Job Change eligibility, pending selection and required advancement points with a vacant job.";
            case TRANSCENDENCE -> mayEnterTranscendent(player) ? "" : "Requires effective level " + effectiveLevel(player,100) + ", existing Transcendent mastery and all six Master certificates; no job required.";
            case AUTHORITY -> "Native Sans fragment and Authority attunement integration is unavailable; no substitute entitlement is granted.";
            case ASCENSION -> "Native God-class ascension integration is unavailable; display rank alone cannot authorize it.";
        };
    }
}
