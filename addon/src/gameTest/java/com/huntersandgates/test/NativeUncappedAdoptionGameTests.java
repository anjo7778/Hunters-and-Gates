package com.huntersandgates.test;

import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicySavedData;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.SharedProgressionWorldPolicy;
import com.huntersandgates.progression.UncappedStatChannels;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.util.ManaRules;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeUncappedAdoptionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionSavedPolicyKeepsLegacyAndQuarantinesFutureVersions(GameTestHelper h) {
        var original=new PowerPolicySavedData(PowerPolicy.defaults(),false).save(new CompoundTag(),h.getLevel().registryAccess());
        var legacy=PowerPolicySavedData.load(original.copy(),h.getLevel().registryAccess());
        h.assertTrue(legacy.healthy() && legacy.sharedProgressionVersion()==0,"Existing saves default to legacy policy");
        var adopted=original.copy(); adopted.putInt(SharedProgressionWorldPolicy.SAVED_VERSION,1);
        var loaded=PowerPolicySavedData.load(adopted.copy(),h.getLevel().registryAccess());
        h.assertTrue(loaded.healthy() && loaded.sharedProgressionVersion()==1,"Read the explicit native world adoption version");
        var saved=loaded.save(new CompoundTag(),h.getLevel().registryAccess());
        h.assertTrue(saved.equals(adopted),"Retain policy JSON, holdings, revision and existing acquisition restrictions exactly");
        adopted.putInt(SharedProgressionWorldPolicy.SAVED_VERSION,2);
        var future=PowerPolicySavedData.load(adopted.copy(),h.getLevel().registryAccess());
        h.assertTrue(!future.healthy() && future.save(new CompoundTag(),h.getLevel().registryAccess()).equals(adopted),
                "Unsupported future policy is quarantined without replacing the original record");
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionRuntimeMatchesAdoptedNativeWorldAfterRestart(GameTestHelper h) {
        int expected=Integer.parseInt(System.getProperty("huntersgates.progressionExpectedVersion","0"));
        h.assertTrue(expected==0 || expected==1,"Only known native world policy versions can qualify");
        h.assertTrue(PowerPolicyServer.sharedProgressionVersion(h.getLevel().getServer())==expected,
                "Read adoption from the actual reopened world's existing SavedData owner");
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(false);
            h.assertTrue(NativeStatProjectionConfig.enabled()==(expected==1),"Actual startup policy works independently of the experimental switch");
            var s=f.state(); s.Intelligence=10_000;
            double level=s.Level,points=s.SkillPoints,job=s.JOB,mp=s.MP,rank=s.HunterRank;
            boolean system=s.Player;
            double basis=ManaRules.costBasis(f.player);
            double projected=expected==1?UncappedStatChannels.manaBasis(10_000):1_001_000;
            h.assertTrue(Math.abs(basis-projected)<1e-6,"Reopened native mana quote uses the adopted channel exactly once");
            h.assertTrue(s.Level==level && s.SkillPoints==points && s.JOB==job && s.MP==mp && s.HunterRank==rank && s.Player==system,
                    "Policy activation cannot grant levels, points, System, jobs, ranks or mana");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionWireCarriesOnlyKnownPolicyVersions(GameTestHelper h) {
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess());
        try {
            SharedProgressionWorldPolicy.Sync.CODEC.encode(buffer,new SharedProgressionWorldPolicy.Sync(1));
            h.assertTrue(SharedProgressionWorldPolicy.Sync.CODEC.decode(buffer).version()==1,"Client receives the exact active server policy version");
            buffer.clear(); buffer.writeVarInt(2);
            boolean denied=false;
            try { SharedProgressionWorldPolicy.Sync.CODEC.decode(buffer); } catch(IllegalArgumentException expected) { denied=true; }
            h.assertTrue(denied,"Unknown client policy versions are refused rather than silently applied");
            h.assertTrue(PowerPolicyServer.sharedProgressionVersion(h.getLevel().getServer())==0
                    || SharedProgressionWorldPolicy.active(),"Client codec never mutates server world ownership");
        } finally { buffer.release(); }
        h.succeed();
    }
}
