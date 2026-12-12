package com.huntersandgates.test;

import com.huntersandgates.progression.NativeLevelBatchPlan;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedProgressionRules;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.procedures.LevelUpProcedure;
import net.solocraft.util.SystemPlayerAccess;

/** Controlled synthetic starting-state fixtures, not earned progression playthroughs.
 * Every actual advancement invokes the original installed SLR procedure. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeUncappedLevelBatchGameTests {
    private static void invoke(TestHunters f) {
        var p=f.player;
        LevelUpProcedure.execute(p.level(),p.getX(),p.getY(),p.getZ(),p);
    }
    private static void seed(TestHunters f,double level,double bank) {
        var s=f.state();
        s.Player=true; s.Level=level; s.prevLevel=level; s.Xp=bank;
        s.HunterRank=0; // No evaluator assignment or free native job/Monarch promotion.
        s.Strength=10; s.Speed=20; s.perception=30; s.Vitality=40;
        s.Intelligence=50; s.Durability=60; s.SkillPoints=7; s.Fatigue=13;
    }
    private static double xp(int from,int to,double extra) {
        return UncappedProgressionRules.requiredBetween(from,to).doubleValue()+extra;
    }
    private static void assertGain(GameTestHelper h,TestHunters f,int starting,int reached,double remaining) {
        var s=f.state(); long n=(long)reached-starting;
        h.assertTrue(s.Level==reached && s.Xp==remaining,"Native level and exact XP bank");
        h.assertTrue(s.Strength==10+n && s.Speed==20+n && s.perception==30+n
                && s.Vitality==40+n && s.Intelligence==50+n && s.Durability==60+n,
                "All six original automatic attribute rewards preserved");
        h.assertTrue(s.SkillPoints==7+3L*n,"Exact original spendable point reward");
        h.assertTrue(s.HunterRank==0,"An unranked fixture cannot earn an evaluator rank through the adapter");
        h.assertTrue(s.Fatigue==0,"Original level-up fatigue reset still runs");
    }
    // Positive discriminator before any huge native award: unpatched SLR narrows fractional
    // level 0.5 to 0 and spends 8 XP. This candidate must reject it without changing state.
    private static void requireAdapter(GameTestHelper h,TestHunters f) {
        seed(f,.5,8);
        h.assertTrue(SystemPlayerAccess.hasSystem(f.player),"Fixture must enter actual System owner");
        invoke(f);
        h.assertTrue(f.state().Level==.5 && f.state().Xp==8 && f.state().SkillPoints==7
                && f.state().Fatigue==13,"Exact native batch adapter must be active before extreme tests");
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void nativeLevelBatchPreservesExactRewards(GameTestHelper h) {
        var cap=h.getLevel().getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP);
        int old=cap.get();
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            cap.set(0,h.getLevel().getServer()); requireAdapter(h,f);
            seed(f,10,xp(10,25,.125)); invoke(f); assertGain(h,f,10,25,.125);
            h.assertTrue(f.player.hasEffect(MobEffects.REGENERATION),"Original native level-up effect remains present");
            invoke(f); assertGain(h,f,10,25,.125);
            h.succeed();
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); cap.set(old,h.getLevel().getServer()); }
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void nativeLevelBatchRetainsBankAcrossCapChanges(GameTestHelper h) {
        var cap=h.getLevel().getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP);
        int old=cap.get();
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            cap.set(0,h.getLevel().getServer()); requireAdapter(h,f);
            cap.set(150,h.getLevel().getServer());
            seed(f,149,xp(149,160,.125)); invoke(f);
            assertGain(h,f,149,150,xp(150,160,.125));
            h.assertTrue(f.player.getPersistentData().getBoolean("slr_level_peak_announced"),"Original cap notification marker retained");
            invoke(f); assertGain(h,f,149,150,xp(150,160,.125));
            cap.set(0,h.getLevel().getServer()); invoke(f); assertGain(h,f,149,160,.125);
            h.succeed();
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); cap.set(old,h.getLevel().getServer()); }
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void nativeLevelBatchRejectsUnrepresentableRewards(GameTestHelper h) {
        var cap=h.getLevel().getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP);
        int old=cap.get();
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            cap.set(0,h.getLevel().getServer()); requireAdapter(h,f);
            seed(f,0,8); f.state().SkillPoints=UncappedProgressionRules.MAX_EXACT_INTEGER_STAT;
            invoke(f);
            h.assertTrue(f.state().Level==0 && f.state().Xp==8 && f.state().Strength==10
                    && f.state().SkillPoints==UncappedProgressionRules.MAX_EXACT_INTEGER_STAT,
                    "Reject the entire unrepresentable award without partial level, XP or stat mutation");
            h.succeed();
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); cap.set(old,h.getLevel().getServer()); }
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void nativeLevelBatchPassesMillionAndOverflowBoundary(GameTestHelper h) {
        var cap=h.getLevel().getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP);
        int old=cap.get();
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            cap.set(0,h.getLevel().getServer()); requireAdapter(h,f);
            seed(f,0,xp(0,1_000_000,.125)); invoke(f); assertGain(h,f,0,1_000_000,.125);
            // Do not tick the extreme-stat fixture. This qualifies only native level-up,
            // not extreme native movement, health, damage, saved state or rendered combat.
            int boundary=134_217_728;
            seed(f,boundary,xp(boundary,boundary+4,.25)); invoke(f);
            assertGain(h,f,boundary,boundary+4,.25);
            h.succeed();
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); cap.set(old,h.getLevel().getServer()); }
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void nativeLevelBatchKeepsWideAwardAcrossTwoCommits(GameTestHelper h) {
        var cap=h.getLevel().getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP);
        int old=cap.get();
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            cap.set(0,h.getLevel().getServer()); requireAdapter(h,f);
            int n=NativeLevelBatchPlan.MAX_LEVELS_PER_BATCH;
            seed(f,0,xp(0,2*n,0)); invoke(f); assertGain(h,f,0,n,xp(n,2*n,0));
            invoke(f); assertGain(h,f,0,2*n,0);
            invoke(f); assertGain(h,f,0,2*n,0);
            h.succeed();
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); cap.set(old,h.getLevel().getServer()); }
    }
}
