package com.huntersandgates.test;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedStatChannels;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.util.ManaRules;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeCheckedManaGameTests {
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=100)
    public static void checkedNativeManaRejectsOverflowAndNegativeFreeCast(GameTestHelper h) {
        boolean prior = NativeStatProjectionConfig.ENABLED.get();
        try (var f = TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            f.state().Intelligence = 1_000_000;
            f.state().MP = 3_000_000_000d;
            int quote = ManaRules.cost(f.player, ManaRules.Band.APEX, 5, Integer.MAX_VALUE, 100);
            h.assertTrue(quote == -1, "Unrepresentable real native cost must be rejected, never int-saturated");
            h.assertTrue(!HunterMana.canAfford(f.player, quote), "Rejected quote must fail actual native precheck");
            h.assertTrue(!HunterMana.spend(f.player, quote), "Rejected quote must fail actual native debit");
            h.assertTrue(f.state().MP == 3_000_000_000d, "Rejected cast does not change native MP");
            NativeStatProjectionConfig.ENABLED.set(false);
            h.assertTrue(ManaRules.cost(f.player, ManaRules.Band.APEX,5,Integer.MAX_VALUE,100) == Integer.MAX_VALUE,
                    "Default-off preserves the legacy cost path");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=100)
    public static void checkedNativeManaPaysActualQuotesAtEveryCheckpoint(GameTestHelper h) {
        boolean prior = NativeStatProjectionConfig.ENABLED.get();
        try (var f = TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            for (int level : new int[]{10,50,100,250,1000,10000,100000,1000000}) {
                f.state().Intelligence = level;
                f.state().MP = 1_000_000_000;
                int cost = ManaRules.cost(f.player, ManaRules.Band.HIGH);
                int expected = (int)Math.ceil(Math.max(600,UncappedStatChannels.manaBasis(level)*.09));
                h.assertTrue(cost == expected, "Actual native output quote at checkpoint " + level);
                h.assertTrue(HunterMana.canAfford(f.player,cost) && HunterMana.spend(f.player,cost),
                        "Actual native payment at checkpoint " + level);
                h.assertTrue(f.state().MP == 1_000_000_000d-cost, "Exactly one native debit at " + level);
            }
            f.state().MP = Double.MAX_VALUE;
            h.assertTrue(!HunterMana.canAfford(f.player,20) && !HunterMana.spend(f.player,20),
                    "A double bank unable to represent the debit cannot fund a cast");
            h.assertTrue(f.state().MP == Double.MAX_VALUE, "Unrepresentable debit preserves bank");
            f.state().MP = Double.NaN;
            h.assertTrue(!HunterMana.canAfford(f.player,20) && !HunterMana.spend(f.player,20),
                    "Malformed MP cannot fund an effect");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void checkedNativeManaQuarantinesMalformedResolvedStatsWithoutRewritingThem(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,
                    com.huntersandgates.progression.UncappedProgressionRules.MAX_EXACT_INTEGER_STAT+1}) {
                var s=f.state(); s.Intelligence=invalid; s.Strength=invalid; s.Vitality=invalid; s.MP=900;
                h.assertTrue(NativeStatProjectionConfig.linear(invalid)==0,"Invalid channel contributes no derived attribute");
                h.assertTrue(ManaRules.cost(f.player,ManaRules.Band.HIGH)==-1,
                        "Malformed resolved Intelligence cannot become a cheap baseline quote");
                h.assertTrue(!HunterMana.canAfford(f.player,20)&&!HunterMana.spend(f.player,20),
                        "Direct integer payments cannot bypass malformed stat admission");
                h.assertTrue(s.MP==900&&Double.doubleToLongBits(s.Intelligence)==Double.doubleToLongBits(invalid)
                        &&Double.doubleToLongBits(s.Strength)==Double.doubleToLongBits(invalid)
                        &&Double.doubleToLongBits(s.Vitality)==Double.doubleToLongBits(invalid),
                        "Quarantine never rewrites saved raw investments or the original MP bank");
            }
        } finally {NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }
}
