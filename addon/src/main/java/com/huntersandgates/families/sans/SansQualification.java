package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.PowerProgression;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.SystemAuthorityManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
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
        if (!nativeAuthorityAttuned(player) || !SansAuthorityProgression.hasClaimedAuthority(player))
            return Stage.SOVEREIGN_OF_JUDGMENT;
        return nativeGodQualification(player) && SansAuthorityProgression.hasClaimedAscension(player)
                ? Stage.GOD_OF_JUDGMENT : Stage.ABSOLUTE_JUDGMENT;
    }
    public static boolean trueAuthority(ServerPlayer player) { return stage(player).ordinal() >= Stage.ABSOLUTE_JUDGMENT.ordinal(); }
    public static boolean godQualified(ServerPlayer player) { return stage(player) == Stage.GOD_OF_JUDGMENT; }
    /** The contributed progression owner reads committed real-item/trial receipts; no legacy skill or level grants it. */
    static boolean nativeAuthorityAttuned(ServerPlayer player) { return SansAuthorityProgression.hasAttunement(player); }
    static boolean nativeGodQualification(ServerPlayer player) { return SansGodQualification.qualified(player); }
    /** Read actual gate metadata: a compressed new milestone does not lower a preserved legacy prerequisite. */
    public static List<String> transcendentConfigurationWarnings(ServerPlayer player) {
        if(player==null||player.getServer()==null||!player.getServer().isSameThread())return List.of();
        int cap=SystemAuthorityManager.levelCap(player.serverLevel());
        if(cap<=0)return List.of();
        int reachable=Math.max(cap,NativeHunterAccess.level(player));
        Set<String> completed=PowerProgression.get(player).map(p->p.families().get("sans"))
                .map(p->p.completed()).orElse(Set.of());
        var warnings=new ArrayList<String>();
        var catalog=PowerCatalog.get().abilities();
        for(var certificate:SansBranchMastery.certificates()){
            var challenge=certificate.challenge();
            if(completed.contains(challenge.id()))continue;
            var lowest=challenge.abilities().stream().map(catalog::get).filter(a->a!=null&&a.family().equals("sans"))
                    .min(Comparator.comparingInt((PowerCatalog.Ability a)->admissionLevel(player,a)).thenComparing(PowerCatalog.Ability::id));
            if(lowest.isEmpty()||admissionLevel(player,lowest.get())<=reachable)continue;
            warnings.add("Native cap "+cap+" blocks the remaining "+certificate.branch().label()+" certificate: "
                    +lowest.get().name()+" requires native level "+admissionLevel(player,lowest.get())+". New Transcendent is unavailable until this prerequisite is reachable.");
        }
        return List.copyOf(warnings);
    }
    private static int admissionLevel(ServerPlayer player,PowerCatalog.Ability ability){
        return SansRoadmapRules.contains(ability.id())?effectiveLevel(player,SansRoadmapRules.level(ability.id()))
                :PowerEvolution.minimumLevel(ability);
    }
    private static String nativeJobConfigurationWarning(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread())return "";
        int cap=SystemAuthorityManager.levelCap(player.serverLevel());
        var job=JudgmentNativeAccess.view(player);
        if(cap<=0||job.isEmpty()||job.get().nativeFinished()||!job.get().vacant()
                ||cap>=job.get().jobLevel()||job.get().level()>=job.get().jobLevel())return "";
        return "Native cap "+cap+" is below Job Change level "+job.get().jobLevel()
                +". Soul Warden requires the native quest setting to become reachable; compressing Sans milestones does not change that quest.";
    }
    /** Bounded, server-authored settings hints. Never mutate learned skills, native levels, jobs or completed evidence. */
    public static List<String> configurationWarnings(ServerPlayer player){
        var warnings=new ArrayList<>(transcendentConfigurationWarnings(player));
        String job=nativeJobConfigurationWarning(player);if(!job.isBlank())warnings.add(job);
        return List.copyOf(warnings);
    }
    public static String lockReason(ServerPlayer player, Trial trial) {
        if (!owner(player)) return "An awakened Sans owner is required.";
        return switch(trial) {
            case JOB_CHANGE -> JudgmentTrialStore.jobReady(player) ? "" : !nativeJobConfigurationWarning(player).isBlank()
                    ?nativeJobConfigurationWarning(player):"Earn native Job Change eligibility, pending selection and required advancement points with a vacant job.";
            case TRANSCENDENCE -> mayEnterTranscendent(player) ? "" : !transcendentConfigurationWarnings(player).isEmpty()
                    ?String.join(" ",transcendentConfigurationWarnings(player))
                    :"Requires effective level " + effectiveLevel(player,100) + ", existing Transcendent mastery and all six Master certificates; no job required.";
            case AUTHORITY -> !NativeHunterAccess.isSystemPlayer(player) ? "True Authority requires your native System."
                    : !newTranscendent(player) ? "Earn all six Master certificates and the separate Transcendent qualification first."
                    : JudgmentNativeAccess.view(player).filter(v->v.soulWarden()&&v.nativeFinished()).isEmpty()
                        ? "Authority lineage requires your actual finished native Soul Warden job; another job is preserved."
                    : !nativeAuthorityAttuned(player) ? "Earn and collect a genuine Judgment Fragment, then /hunterjudgment attune."
                    : "";
            case ASCENSION -> !SansAuthorityProgression.hasClaimedAuthority(player)
                    ? "Complete and claim the separate Authority trial first."
                    : SansGodQualification.lockReason(player);
        };
    }
}
