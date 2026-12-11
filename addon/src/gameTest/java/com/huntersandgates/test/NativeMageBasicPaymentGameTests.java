package com.huntersandgates.test;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.procedures.UseSkillOnKeyPressedProcedure;
import net.solocraft.util.CooldownManager;
import net.solocraft.util.FireMageSpellManager;
import net.solocraft.util.MageSpellProgression;
import net.solocraft.util.QTEResult;

/** Original native basic-spell input components. The class/stat starting records
 * are explicit fixture setup, not earned progression or a completed campaign. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeMageBasicPaymentGameTests {
    private static final String BASIC="Flame Weaving";
    private NativeMageBasicPaymentGameTests(){}

    private static void prepare(GameTestHelper helper,TestHunters fixture){
        helper.assertTrue(HunterClassRegistry.assign(fixture.player,HunterClassRegistry.COMBAT_MAGE),
                "Original native class owner assigns the controlled Mage prerequisite");
        var state=fixture.state();state.Player=true;state.Level=40;state.prevLevel=40;state.Intelligence=100;
        MageSpellProgression.reconcilePlayerSkills(fixture.player);
        helper.assertTrue(MageSpellProgression.canCastLearnedSkill(fixture.player,BASIC),
                "The original native Mage learning owner supplies its basic spell");
        state.PselectedPower=BASIC;
        helper.assertTrue(!fixture.player.isCreative()&&!fixture.player.isSpectator()
                        &&!fixture.player.getAbilities().instabuild,
                "The actual native basic-spell input is a Survival actor, not creative free casting");
    }
    private static void input(TestHunters fixture){
        var player=fixture.player;
        UseSkillOnKeyPressedProcedure.execute(player.level(),player.getX(),player.getY(),player.getZ(),player);
    }

    @GameTest(template="formation_arena",batch="alpha2_native_mage_basic",setupTicks=4,timeoutTicks=100)
    public static void checkedNativeZeroManaBasicRetainsOriginalInputCooldownAndRecovery(GameTestHelper helper){
        boolean previous=NativeStatProjectionConfig.ENABLED.get();
        try{
            NativeStatProjectionConfig.ENABLED.set(true);
            for(double original:new double[]{0,900})try(var fixture=TestHunters.unawakened(helper)){
                prepare(helper,fixture);fixture.state().MP=original;
                try{
                    int stage=FireMageSpellManager.outputStage(fixture.player);
                    helper.assertTrue(stage>0&&FireMageSpellManager.manaCost(fixture.player,BASIC,stage,QTEResult.MISS)==0,
                            "The pinned original basic spell explicitly quotes zero MP in Survival");
                    helper.assertTrue(CooldownManager.getRemainingTicks(fixture.player,BASIC)==0
                                    &&CooldownManager.getRemainingTicks(fixture.player,"mana_refresh")==0,
                            "A fresh actor has no artificially cleared native cast or recovery clock");
                    String learned=fixture.state().Plist;
                    input(fixture);
                    helper.assertTrue(fixture.state().MP==original
                                    &&CooldownManager.getRemainingTicks(fixture.player,BASIC)==9
                                    &&CooldownManager.getRemainingTicks(fixture.player,"mana_refresh")==40,
                            "Original learned-skill input accepts its zero-MP attack with the actual9tick cooldown and40tick recovery delay");
                    input(fixture);
                    helper.assertTrue(!FireMageSpellManager.cast(fixture.player,BASIC,QTEResult.MISS)
                                    &&fixture.state().MP==original
                                    &&CooldownManager.getRemainingTicks(fixture.player,BASIC)==9
                                    &&CooldownManager.getRemainingTicks(fixture.player,"mana_refresh")==40
                                    &&learned.equals(fixture.state().Plist),
                            "Repeated input cannot bypass cooldown, mint mana or alter original learned skills");
                }finally{FireMageSpellManager.resetPlayerState(fixture.player);}
            }
        }finally{NativeStatProjectionConfig.ENABLED.set(previous);}
        helper.succeed();
    }

    @GameTest(template="formation_arena",batch="alpha2_native_mage_basic",setupTicks=4,timeoutTicks=100)
    public static void checkedNativeZeroManaBasicStillRejectsMalformedBanksStatsAndUnlearnedInput(GameTestHelper helper){
        boolean previous=NativeStatProjectionConfig.ENABLED.get();
        try{
            NativeStatProjectionConfig.ENABLED.set(true);
            for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1})try(var fixture=TestHunters.unawakened(helper)){
                prepare(helper,fixture);fixture.state().MP=invalid;
                try{
                    input(fixture);
                    helper.assertTrue(Double.doubleToLongBits(fixture.state().MP)==Double.doubleToLongBits(invalid)
                                    &&CooldownManager.getRemainingTicks(fixture.player,BASIC)==0
                                    &&CooldownManager.getRemainingTicks(fixture.player,"mana_refresh")==0,
                            "Zero cost cannot turn a malformed actual MP bank into valid native spell admission");
                }finally{FireMageSpellManager.resetPlayerState(fixture.player);}
            }
            try(var fixture=TestHunters.unawakened(helper)){
                prepare(helper,fixture);fixture.state().MP=900;fixture.state().Intelligence=Double.NaN;
                try{
                    input(fixture);
                    helper.assertTrue(Double.isNaN(fixture.state().Intelligence)&&fixture.state().MP==900
                                    &&CooldownManager.getRemainingTicks(fixture.player,BASIC)==0
                                    &&CooldownManager.getRemainingTicks(fixture.player,"mana_refresh")==0,
                            "Malformed original stat ownership remains refused without rewriting the saved investment");
                }finally{FireMageSpellManager.resetPlayerState(fixture.player);}
            }
            try(var fixture=TestHunters.unawakened(helper)){
                prepare(helper,fixture);fixture.state().MP=900;fixture.state().Plist="";
                try{
                    helper.assertTrue(!MageSpellProgression.canCastLearnedSkill(fixture.player,BASIC),
                            "The controlled unlearned actor genuinely lacks the original native prerequisite");
                    input(fixture);
                    helper.assertTrue(fixture.state().MP==900
                                    &&CooldownManager.getRemainingTicks(fixture.player,BASIC)==0
                                    &&CooldownManager.getRemainingTicks(fixture.player,"mana_refresh")==0,
                            "A zero-cost quote does not bypass the original learned-skill input owner");
                }finally{FireMageSpellManager.resetPlayerState(fixture.player);}
            }
        }finally{NativeStatProjectionConfig.ENABLED.set(previous);}
        helper.succeed();
    }
}
