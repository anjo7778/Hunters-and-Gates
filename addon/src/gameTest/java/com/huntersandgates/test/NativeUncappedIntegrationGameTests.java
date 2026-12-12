package com.huntersandgates.test;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedProgressionRules;
import com.huntersandgates.progression.UncappedStatChannels;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.HunterStats;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.init.SololevelingModItems;
import net.solocraft.procedures.IntelligenceUpdateProcedure;
import net.solocraft.procedures.LevelUpProcedure;
import net.solocraft.procedures.ManaRegenProcedure;
import net.solocraft.procedures.MaxXPProcedure;
import net.solocraft.util.ManaRules;
import net.solocraft.util.PlayerVitalSync;

/** Controlled native component integration, never a naturally earned trial journey. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeUncappedIntegrationGameTests {
    private static final int[] CHECKPOINTS = {10,50,100,250,1000,10000,100000,1000000};
    private static void close(GameTestHelper h, double actual, double expected, String label) {
        h.assertTrue(Double.isFinite(actual) && Math.abs(actual-expected) < 1e-6*Math.max(1,Math.abs(expected)),
                label+": "+actual+" expected "+expected);
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionNativeCheckpointsPreserveAwardsAndXpHud(GameTestHelper h) {
        var cap = h.getLevel().getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP);
        int old = cap.get();
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try (var f = TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            cap.set(0,h.getLevel().getServer());
            var s = f.state();
            for (int level : CHECKPOINTS) {
                s.Player=true; s.Level=0; s.prevLevel=0; s.HunterRank=0;
                s.Xp=UncappedProgressionRules.requiredBetween(0,level).doubleValue()+.125;
                s.Strength=0; s.Speed=0; s.perception=0; s.Vitality=0;
                s.Intelligence=0; s.Durability=0; s.SkillPoints=0;
                LevelUpProcedure.execute(h.getLevel(),f.player.getX(),f.player.getY(),f.player.getZ(),f.player);
                h.assertTrue(s.Level==level && s.Xp==.125 && s.SkillPoints==3L*level,
                        "Actual native level, fractional XP and points at "+level);
                h.assertTrue(s.Strength==level && s.Speed==level && s.perception==level && s.Vitality==level
                        && s.Intelligence==level && s.Durability==level,"Six native automatic awards at "+level);
                MaxXPProcedure.execute(h.getLevel(),f.player);
                h.assertTrue(s.MaxXP==16L*level+8,"Native HUD XP requirement at "+level);
            }
            s.Level=134_217_728;
            MaxXPProcedure.execute(h.getLevel(),f.player);
            h.assertTrue(s.MaxXP==2_147_483_656d,"Native HUD remains wide beyond integer XP boundary");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); cap.set(old,h.getLevel().getServer()); }
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionNativeArmorStillSuppressesActualRegeneration(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try (var f = TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            var p=f.player; var s=f.state(); s.manaregen=1;
            for (int level : CHECKPOINTS) {
                s.Intelligence=level; s.Mana=HunterMana.maximum(p); s.MP=100;
                ManaRegenProcedure.execute(p);
                close(h,s.MP,100+UncappedStatChannels.regenPerSecond(HunterStats.intelligence(p),1)/20,
                        "Actual permitted native regeneration at "+level);
                p.setItemSlot(EquipmentSlot.FEET,new ItemStack(SololevelingModItems.SHADOW_ARMOR_BOOTS.get()));
                s.MP=100; ManaRegenProcedure.execute(p);
                h.assertTrue(s.MP==100,"Native Shadow equipment suppresses regeneration at "+level);
                p.setItemSlot(EquipmentSlot.FEET,new ItemStack(SololevelingModItems.GOLIATH_ARMOR_BOOTS.get()));
                s.MP=100; ManaRegenProcedure.execute(p);
                h.assertTrue(s.MP==100,"Native Goliath equipment suppresses regeneration at "+level);
                p.setItemSlot(EquipmentSlot.FEET,ItemStack.EMPTY);
            }
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionNativeMaximumRefreshNeverRefillsMana(GameTestHelper h) {
        var f = TestHunters.awakened(h);
        h.runAfterDelay(20-h.getLevel().getGameTime()%20, () -> {
            boolean prior=NativeStatProjectionConfig.ENABLED.get();
            try (f) {
                h.assertTrue(h.getLevel().getGameTime()%20==0,"Use the original native refresh tick");
                NativeStatProjectionConfig.ENABLED.set(true);
                for (int level : CHECKPOINTS) {
                    var s=f.state(); s.Intelligence=level; s.Mana=1; s.MP=123;
                    IntelligenceUpdateProcedure.execute(h.getLevel(),f.player);
                    close(h,s.Mana,HunterMana.maximum(f.player),"Stored native maximum at "+level);
                    close(h,ManaRules.costBasis(f.player),UncappedStatChannels.manaBasis(HunterStats.intelligence(f.player)),
                            "Native quote basis at "+level);
                    h.assertTrue(s.MP==123,"Capacity refresh cannot refill native MP at "+level);
                }
            } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
            h.succeed();
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionNativeEquipmentAndReservoirApplyExactlyOnce(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try (var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            var p=f.player; var s=f.state(); s.Intelligence=10_000; s.MP=123;
            double raw=HunterStats.intelligence(p);
            p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(SololevelingModItems.ORB_OF_AVARICE.get()));
            double equipped=HunterStats.intelligence(p);
            h.assertTrue(equipped>raw && s.Intelligence==10_000,"Native Orb contributes without rewriting permanent Intelligence");
            close(h,ManaRules.costBasis(p),UncappedStatChannels.manaBasis(equipped),"Project resolved native equipment contribution exactly once");
            int quoted=ManaRules.cost(p,ManaRules.Band.HIGH);
            s.trueMonarchHeart="black"; // Controlled reservoir fixture; this is not an earned heart award.
            close(h,HunterMana.maximum(p),UncappedStatChannels.manaBasis(equipped)+100_000,"Native flat reservoir remains independent");
            h.assertTrue(ManaRules.cost(p,ManaRules.Band.HIGH)==quoted,"Reservoir cannot inflate native output quote");
            p.setHealth(7);
            PlayerVitalSync.refreshClientState(p);
            h.assertTrue(p.getHealth()==7 && s.MP==123,"Native refresh cannot refill health or MP");
            PlayerVitalSync.restoreAfterRespawn(p);
            close(h,s.Mana,HunterMana.maximum(p),"Original respawn owns actual projected capacity and flat reservoir");
            close(h,s.MP,HunterMana.maximum(p),"Original respawn retains its normal refill");
            p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            close(h,HunterStats.intelligence(p),raw,"Native unequip removes equipment contribution without stale projection");
            h.assertTrue(s.Intelligence==10_000,"No permanent investment rewrite across equip, refresh, respawn, unequip");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }
}
