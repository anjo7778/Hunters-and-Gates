package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.clienttest.mixin.JudgmentStoreClientTestAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.*;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/** Disposable client-test setup only. A rendered technique is not proof of earning its prerequisite certificates or trial. */
public final class SansClientQualificationFixture {
    private static final Set<String> ROOTS=Set.of("sans_causality_lock","sans_gaster_constellation");
    private SansClientQualificationFixture() {}
    public static boolean supports(String id) { return ROOTS.contains(id); }
    public static Map<String,Object> prepare(ServerPlayer player,String id) {
        if(!supports(id))throw new IllegalArgumentException("No synthetic qualification setup for "+id);
        return prepareNewTranscendence(player);
    }
    /** Separate from the gallery root list: legacy Absolute Judgment still uses its original gate. */
    public static Map<String,Object> prepareLegionRefinement(ServerPlayer player) {
        return prepareNewTranscendence(player);
    }
    private static Map<String,Object> prepareNewTranscendence(ServerPlayer player) {
        var nativeBefore=JudgmentNativeAccess.view(player).orElseThrow();
        var portfolio=PowerProgression.get(player).orElseThrow();
        var old=portfolio.families().get("sans");
        var completed=new HashSet<>(old.completed());
        for(var certificate:SansBranchMastery.certificates())completed.add(certificate.challenge().id());
        var family=new FamilyProgress(PowerMastery.TRANSCENDENT,completed,old.evidence(),old.legacyAbilities(),old.lastOutcomeTick());
        var next=portfolio.progress("sans",family);
        if(!next.equals(portfolio)&&!PowerProgression.updatePlayer(player,portfolio.revision(),next))
            throw new AssertionError("Client-only earned-state fixture rejected");
        player.setData(JudgmentStoreClientTestAccess.state().get(),new JudgmentTrialProgress(player.getUUID(),
                JudgmentTrialProgress.Trial.TRANSCENDENCE.bit(),null,null,0).encode());
        boolean preserved=nativeBefore.equals(JudgmentNativeAccess.view(player).orElseThrow());
        if(!preserved||!SansQualification.newTranscendent(player)||SansQualification.trueAuthority(player)||SansQualification.godQualified(player))
            throw new AssertionError("Client-only newT setup changed native qualification or failed actual newT admission");
        return Map.of("setup","synthetic_earned_state","progression_playthrough",false,
                "new_transcendent_qualified",true,"master_certificates",Integer.bitCount(SansQualification.branchMask(player)),
                "transcendence_trial_certified",JudgmentTrialStore.read(player).orElseThrow().certified(JudgmentTrialProgress.Trial.TRANSCENDENCE),
                "true_authority_qualified",false,"god_qualified",false,"native_state_preserved",preserved);
    }
}
