package com.huntersandgates.test;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.monarch.MonarchAuthorityRules;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.monarch.MonarchEndgameQualification;
import com.huntersandgates.monarch.god.NativeGodQualification;
import com.huntersandgates.policy.AuthorityLedgerCodec;
import com.huntersandgates.policy.MonarchAuthorityJourney;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.release.Alpha1Profile;
import java.util.Collection;
import java.util.List;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.HunterMana;
import net.solocraft.util.VesselClaimSavedData;

/** Actual-profile negative components. Synthetic pending Job prerequisites
 * are explicitly supplied, then the original selector and claim owner run.
 * These cases certify no expedition, paid victory, earned stage or God combat. */
@GameTestHolder("huntersgates")
public final class NativeMonarchAuthorityAdmissionGameTests {
    @GameTestGenerator public static Collection<TestFunction> configuredComponents(){
        if(!Boolean.getBoolean(Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY))return List.of();
        return MonarchAuthorityRules.IDENTITIES.stream().sorted().map(id->new TestFunction(
                "alpha2_shared_authority_"+id,
                "huntersgates:alpha2_"+id+"_native_job_cannot_replace_earned_authority",
                "huntersgates:formation_arena",100,4,true,h->retainAssertions(h,()->unearned(h,id)))).toList();
    }
    /** GameTestInfo catches ordinary exceptions, but a fixture AssertionError
     * must also remain this failed case with its original cause, not crash the
     * entire native server before XML can retain the other required cases. */
    static void retainAssertions(GameTestHelper h,Runnable original){
        try{original.run();}catch(AssertionError failure){h.testInfo.fail(failure);}
    }
    private static void unearned(GameTestHelper h,String identity){
        var server=h.getLevel().getServer();
        h.assertTrue(Alpha1Profile.monarchsDevelopment()&&Alpha1Profile.newMonarchsWorld()
                        &&PowerPolicyServer.sharedProgressionVersion(server)==1&&PowerPolicyServer.authorityHealthy(server),
                "Shared Authority component runs in the original configured new Alpha 2 profile");
        try(var f=TestHunters.awakened(h)){
            f.observeNativePresences();
            var p=f.player;
            // Real login installs the GameTest server's Creative default. The
            // actual Alpha 2 selector correctly rejects Creative/free actors;
            // explicitly restore this component's declared paying Survival body.
            p.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());p.onUpdateAbilities();
            h.assertTrue(!p.isCreative()&&!p.isSpectator()&&!p.isInvulnerable()&&!HunterMana.isFree(p)
                            &&server.getPlayerList().getPlayer(p.getUUID())==p&&p.serverLevel().getEntity(p.getUUID())==p,
                    "The original logged-in component actor is vulnerable Survival before native Job selection");
            f.qualifyJobIdentity(h,identity);
            h.assertTrue(HunterAdvancements.definition(p).filter(d->d.id().equals(identity)).isPresent(),
                    "Actual protected native selector commits this explicitly supplied Job prerequisite");
            var authority=PowerPolicyServer.authorityLedger(server);
            var saved=AuthorityLedgerCodec.write(authority);
            var claims=VesselClaimSavedData.get(server.overworld()).save(new CompoundTag(),server.registryAccess()).copy();
            var position=p.position();var session=PowerCombat.castSession(p);double mana=HunterMana.current(p),health=p.getHealth();
            h.assertTrue(MonarchEndgameQualification.earnedAuthority(p).isEmpty()
                            &&MonarchEndgameQualification.earnedGod(p).isEmpty()&&!NativeGodQualification.earned(p),
                    "High native level, System, Job and exact claim create no earned Authority or Divine certificate");
            for(var kind:MonarchAuthorityJourney.Kind.values()){
                MonarchAuthorityTrials.begin(p,kind);
                h.assertTrue(MonarchAuthorityTrials.observe(p).isEmpty()&&!MonarchAuthorityTrials.ownsReturn(p)
                                &&PowerPolicyServer.authorityLedger(server)==authority,
                        "Without the original earned prerequisites a public command cannot reserve or award "+kind);
            }
            MonarchAuthorityTrials.outcome(null);
            MonarchAuthorityTrials.leave(p);
            h.assertTrue(saved.equals(AuthorityLedgerCodec.write(PowerPolicyServer.authorityLedger(server)))
                            &&claims.equals(VesselClaimSavedData.get(server.overworld()).save(new CompoundTag(),server.registryAccess()))
                            &&p.position().equals(position)&&PowerCombat.isCurrentSession(p,session)
                            &&HunterMana.current(p)==mana&&p.getHealth()==health,
                    "Rejected entries and return requests preserve native claims, resources, position, session and every prior Authority row");
        }
        h.succeed();
    }
}
