package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentStoreTestAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.*;
import java.util.HashSet;
import net.minecraft.server.level.ServerPlayer;

/** Explicit synthetic earned-state fixture for gameplay tests, not evidence of earning certificates or completing trials. */
public final class SansQualificationFixture {
    private SansQualificationFixture(){}
    /** Synthetic earlier-earned prerequisites only; the independent trial remains unfinished. */
    public static void transcendentTrialPrerequisites(ServerPlayer player){
        var portfolio=PowerProgression.get(player).orElseThrow();var old=portfolio.families().get("sans");
        var completed=new HashSet<>(old.completed());for(var certificate:SansBranchMastery.certificates())completed.add(certificate.challenge().id());
        var family=new FamilyProgress(PowerMastery.TRANSCENDENT,completed,old.evidence(),old.legacyAbilities(),old.lastOutcomeTick());
        var next=portfolio.progress("sans",family);
        if(!next.equals(portfolio)&&!PowerProgression.updatePlayer(player,portfolio.revision(),next))throw new AssertionError("Native fixture progression rejected");
        PowerProfiles.ensureAwakening(player);
    }
    public static void newTranscendent(ServerPlayer player){
        transcendentTrialPrerequisites(player);
        player.setData(JudgmentStoreTestAccess.state().get(),new JudgmentTrialProgress(player.getUUID(),JudgmentTrialProgress.Trial.TRANSCENDENCE.bit(),null,null,0).encode());
        if(!SansQualification.newTranscendent(player))throw new AssertionError("Fixture does not meet actual new Transcendent qualification");
        PowerProfiles.ensureAwakening(player);
    }
}
