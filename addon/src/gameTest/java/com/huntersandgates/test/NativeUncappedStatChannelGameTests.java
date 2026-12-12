package com.huntersandgates.test;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedStatChannels;
import com.huntersandgates.society.NpcMonarchProgress;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.HunterStats;
import net.solocraft.procedures.ManaRegenProcedure;
import net.solocraft.procedures.StrengthUpdateProcedure;
import net.solocraft.util.ManaRules;
import net.solocraft.util.PlayerVitalSync;
import net.solocraft.util.StatInvestmentHelper;

/** Prepared native component fixtures. Explicit controlled level/stat setup is not earned progression evidence.
 * Each temporary opt-in is synchronous on the owning GameTest server thread and restored before returning.
 * Run in a disposable isolated world only. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeUncappedStatChannelGameTests {
    private static void close(GameTestHelper h, double actual, double expected, String reason) {
        h.assertTrue(Double.isFinite(actual) && Math.abs(actual-expected)<1e-5*Math.max(1, Math.abs(expected)),reason+": "+actual+" expected "+expected);
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void projectedNativeManaSharesBasisAndRegenWithoutRewritingStats(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            var p=f.player;var s=f.state();s.Intelligence=10_000;s.manaregen=1;
            NativeStatProjectionConfig.ENABLED.set(false);
            close(h,ManaRules.costBasis(p),1_001_000,"Disabled policy retains original basis");
            NativeStatProjectionConfig.ENABLED.set(true);
            double raw=HunterStats.intelligence(p),basis=UncappedStatChannels.manaBasis(raw);
            close(h,ManaRules.costBasis(p),basis,"Native basis exactly once");
            close(h,HunterMana.maximum(p),basis+ManaRules.flatManaBonus(p),"Actual maximum retains native reservoir grants");
            int quote=ManaRules.cost(p,ManaRules.Band.NOMINAL);
            h.assertTrue(quote==(int)Math.ceil(Math.max(20,basis*.0035)),"Native band and projection agree");
            s.Mana=HunterMana.maximum(p);s.MP=100;
            ManaRegenProcedure.execute(p);
            close(h,s.MP,100+UncappedStatChannels.regenPerSecond(raw,1)/20,"Actual one native regeneration operation");
            h.assertTrue(s.Intelligence==10_000&&HunterStats.intelligence(p)==raw,"Saved and shared magic stat remains native");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void projectedNativeAttributesRetainRawAndEquipmentOwners(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            var p=f.player;var s=f.state();s.Strength=10_000;s.Vitality=4000;s.MP=123;
            NativeStatProjectionConfig.ENABLED.set(true);
            double strength=HunterStats.strength(p);
            StrengthUpdateProcedure.execute(h.getLevel(),p);
            PlayerVitalSync.applyDerivedAttributes(p);
            close(h,p.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue(),UncappedStatChannels.physicalBase(strength),"Native physical attribute base");
            close(h,p.getAttribute(Attributes.MAX_HEALTH).getBaseValue(),UncappedStatChannels.healthBase(s.Vitality),"Native health base");
            close(h,p.getAttribute(Attributes.ARMOR).getBaseValue(),UncappedStatChannels.armorBase(s.Vitality),"Native armor base");
            h.assertTrue(s.Strength==10_000&&s.Vitality==4000&&s.MP==123,"No raw rewrite or mana refill on refresh");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void wideNativePerceptionInvestmentConservesPointsAndDisabledRule(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            var p=f.player;var s=f.state();s.perception=100;s.SkillPoints=3_000_000_000.5;
            NativeStatProjectionConfig.ENABLED.set(false);
            StatInvestmentHelper.invest(p,StatInvestmentHelper.Stat.PERCEPTION,100);
            h.assertTrue(s.perception==100&&s.SkillPoints==3_000_000_000.5,"Disabled policy preserves native cap");
            NativeStatProjectionConfig.ENABLED.set(true);
            StatInvestmentHelper.invest(p,StatInvestmentHelper.Stat.PERCEPTION,100);
            h.assertTrue(s.perception==200&&s.SkillPoints==2_999_999_900.5,"Native transaction spends exact wide bank and retains fractional points");
            StatInvestmentHelper.invest(p,StatInvestmentHelper.Stat.PERCEPTION,100_000);
            h.assertTrue(s.perception==10_200&&s.SkillPoints==2_999_989_900.5,"Bounded native request without lost points");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void independentNpcProjectionKeepsOriginalEarnedRecord(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try {
            // This tests the original record projection, not authenticated Society presence gameplay.
            var owner=NpcMonarchProgress.begin("judgment").earn(100_000_000);
            NativeStatProjectionConfig.ENABLED.set(false);
            long old=owner.project(100_000);
            NativeStatProjectionConfig.ENABLED.set(true);
            long projected=owner.project(100_000);
            h.assertTrue(projected==UncappedStatChannels.npcProjection(100_000,owner.level())&&projected<old&&owner.level()==1_000_001,
                    "Derived projection only; original independently earned record intact");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }
}
