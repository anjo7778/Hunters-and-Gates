package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Observe the actual configured world, without replacing any active policy. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeLastJudgmentProfileGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_last_judge_actual_profile")
    public static void originalConfiguredAlpha2WorldOwnsTheLastJudgmentComponents(GameTestHelper helper){
        var server=helper.getLevel().getServer();
        helper.assertTrue(server instanceof GameTestServer&&!server.isPublished()
                        &&Boolean.getBoolean("huntersgates.alpha2MonarchAdmissionTests")
                        &&Boolean.getBoolean("huntersgates.alpha2LastJudgmentTests"),
                "Separate disposable actual Alpha2 native component launcher required");
        helper.assertTrue(Alpha1Profile.monarchsDevelopment()&&!Alpha1Profile.enabled()&&Alpha1Profile.newMonarchsWorld()
                        &&PowerPolicyServer.healthy(server)&&PowerPolicyServer.authorityHealthy(server)
                        &&PowerPolicyServer.sharedProgressionVersion(server)==1&&PowerPolicyServer.sansRangedVersion(server)==1
                        &&PowerPolicyServer.policy(server).monarchs().equals(MonarchRules.recommended()),
                "The original configured fresh release and native saved policy own every qualification");
        helper.assertTrue(helper.getLevel()==server.overworld()&&helper.getLevel().getSeed()==9L
                        &&helper.getLevel().getChunkSource().getGenerator().getClass()==NoiseBasedChunkGenerator.class,
                "Original normal seed9 generation and production settlement validation remain active");
        var arena=server.getLevel(com.huntersandgates.families.sans.ranged.RangedJobTrial.DIMENSION);
        var stems=server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.LEVEL_STEM);
        var supplied=stems.get(com.huntersandgates.families.sans.ranged.RangedJobTrial.DIMENSION.location());
        helper.assertTrue(arena!=null&&supplied!=null&&arena!=server.overworld()
                        &&arena.dimensionTypeRegistration().equals(supplied.type())
                        &&arena.getChunkSource().getGenerator()==supplied.generator()
                        &&arena.getChunkSource().getGenerator().getClass()==net.minecraft.world.level.levelgen.FlatLevelSource.class
                        &&arena.getDifficulty()==net.minecraft.world.Difficulty.NORMAL,
                "The actual supplied native hostile Judgment LevelStem must be present; no manual level-map insertion or weakened admission");
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_ALPHA2_LAST_JUDGMENT_PROFILE alpha2={} fresh={} shared={} ranged={} mode={} seed={}",
                Alpha1Profile.monarchsDevelopment(),Alpha1Profile.newMonarchsWorld(),PowerPolicyServer.sharedProgressionVersion(server),
                PowerPolicyServer.sansRangedVersion(server),PowerPolicyServer.policy(server).monarchs().mode().name(),helper.getLevel().getSeed());
        helper.succeed();
    }
}
