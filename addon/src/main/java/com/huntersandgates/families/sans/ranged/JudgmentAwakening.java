package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.families.sans.JudgmentNativeAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;

/** The Association owns the initial decision. A family, a native job mirror
 * or a copied character attachment alone never proves this route. */
public final class JudgmentAwakening {
    private JudgmentAwakening() {}
    private static final StackWalker CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final String CLAIM = "vessel:" + JudgmentNativeAccess.SOUL_WARDEN;
    private static final ThreadLocal<ServerPlayer> ASSIGNING = new ThreadLocal<>();
    public static final String REPORT = "Hunter Association · Initial evaluation\nAbility: Judgment\n"
            + "Classification: Unknown\nPrevious recorded holders: None\nPotential: Undetermined\n"
            + "Estimated power: Inconclusive\nRegistered rank: Provisional E-rank";
    public static boolean trialsEnabled() {
        return Boolean.getBoolean("huntersgates.judgment.legacyTrials");
    }
    public static boolean selected(ServerPlayer p) {
        return p != null && !trialsEnabled() && PowerPolicyServer.judgmentSelected(p);
    }
    private static boolean current(ServerPlayer p) {
        return p != null && p.server.isSameThread() && p.isAlive() && !p.isRemoved() && !p.isSpectator()
                && p.server.getPlayerList().getPlayer(p.getUUID()) == p && p.serverLevel().getEntity(p.getUUID()) == p;
    }
    public static boolean available(ServerPlayer p) {
        if (!current(p) || p.isCreative() || p.hasData(PowerProfiles.FAMILY) || p.hasData(PowerProfiles.JUDGMENT)
                || ASSIGNING.get()!=null || !PowerPolicyServer.canRegisterJudgment(p)
                || p.hasData(PowerProfiles.PROGRESSION)
                || p.hasData(PowerProfiles.CLASS_ADVANCEMENTS) && !p.getData(PowerProfiles.CLASS_ADVANCEMENTS).isEmpty()
                || !com.huntersandgates.release.Alpha1Profile.permitsNewAdvancement("judgment")
                || !PowerPolicyServer.ownedFamilies(p.server,PowerHolder.player(p.getUUID())).isEmpty()
                || !MonarchNativeAccess.claimOwnerAvailable(p.server)
                || MonarchNativeAccess.hasAnyClaim(p.server,p.getUUID())
                || JudgmentNativeAccess.view(p).filter(v -> v.vacant() && !v.selectionPending() && !v.nativeFinished()).isEmpty()
                || VesselRegistry.byId(JudgmentNativeAccess.SOUL_WARDEN).orElse(null) != JudgmentNativeAccess.definition()) return false;
        int limit = VesselManager.vesselLimit(p);
        return limit <= 0 || VesselClaimSavedData.get(p.serverLevel()).count(CLAIM) < limit;
    }
    public static boolean consumeAssignment(ServerPlayer p,Vessel vessel) {
        if (p==null || ASSIGNING.get() != p || vessel != JudgmentNativeAccess.definition()) return false;
        ASSIGNING.remove();
        return true;
    }
    /** Only invoked inside SLR commitInitial after native class, rank and reward handling. */
    public static void complete(ServerPlayer p,CompoundTag evaluation,int rank) {
        if (CALLER.getCallerClass()!=net.solocraft.util.HunterEvaluationManager.class
                || !selected(p) || !evaluation.getBoolean("InitialComplete") || rank != 1
                || !NativeHunterAccess.isAwakened(p) || !available(p)
                || com.huntersandgates.classes.HunterClassAccess.role(p).isEmpty()) return;
        var claims = VesselClaimSavedData.get(p.serverLevel());
        if (!claims.tryClaim(CLAIM,p.getUUID(),VesselManager.vesselLimit(p))) return;
        try {
            ASSIGNING.set(p);
            if (!VesselRegistry.assign(p,JudgmentNativeAccess.definition()) || !identity(p))
                throw new IllegalStateException("Native Soul Warden registration refused");
        } finally {
            ASSIGNING.remove();
            if (VesselRegistry.of(p).isEmpty() && MonarchNativeAccess.holdsClaim(p.server,p.getUUID(),CLAIM))
                claims.release(p.getUUID());
        }
        // Publish only after the one-use native assignment and claim agree.
        // This pilot retains the class advancement owner. It never acquires
        // an independent family, sets System or imports a mastery baseline.
        var receipt = UUID.randomUUID();
        PowerPolicyServer.recordJudgment(p,receipt);
        var data = new CompoundTag();
        data.putUUID("owner",p.getUUID());
        data.putUUID("receipt",receipt);
        p.setData(PowerProfiles.JUDGMENT,data);
        if (!awakened(p)) throw new IllegalStateException("Association class advancement was not acquired");
        com.huntersandgates.classes.HunterClassAccess.ensurePlayer(p);
    }
    private static boolean identity(ServerPlayer p) {
        return VesselRegistry.of(p).orElse(null) == JudgmentNativeAccess.definition()
                && MonarchNativeAccess.holdsClaim(p.server,p.getUUID(),CLAIM);
    }
    public static boolean awakened(ServerPlayer p) {
        return current(p) && registered(p) && NativeHunterAccess.isAwakened(p) && PowerProgression.owns(p,"sans");
    }
    // The quest recovery hook also runs while a new body is being joined.
    public static boolean registered(ServerPlayer p) {
        if (p == null || !p.server.isSameThread() || !p.hasData(PowerProfiles.JUDGMENT) || !PowerPolicyServer.healthy(p.server)
                || PowerPolicyServer.sansRangedVersion(p.server) != 1) return false;
        var data = p.getData(PowerProfiles.JUDGMENT);
        return data.hasUUID("owner") && p.getUUID().equals(data.getUUID("owner"))
                && data.hasUUID("receipt") && data.getUUID("receipt").equals(PowerPolicyServer.judgmentReceipt(p))
                && PowerPolicyServer.judgmentSelected(p)
                && identity(p);
    }
}
