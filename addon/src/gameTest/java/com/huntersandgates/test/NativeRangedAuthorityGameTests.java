package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.PowerCombat;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;

/** Native negative input/source checks. Positive earned territory behavior
 * belongs to the actual Last Judge journey, not a manufactured certificate. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeRangedAuthorityGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="alpha2_native_authority_original_sources")
    public static void copiedChoiceAndUnfundedBodyCannotGrantAuthorityEffects(GameTestHelper helper){
        try(var fixture=TestHunters.unawakened(helper)){
            fixture.observeNativePresences();
            helper.assertTrue(HunterClassRegistry.assign(fixture.player,HunterClassRegistry.FIGHTER),"Original class prerequisite only");
            var player=fixture.player;player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            double before=HunterMana.current(player);var session=PowerCombat.castSession(player);var position=player.position();
            for(var mode:RangedAuthorityRules.Mode.values()){
                var original=PowerCatalog.get().abilities().get(mode.destination.canonicalRoot);
                helper.assertTrue(!RangedAuthorityEligibility.available(player,original)&&RangedLastJudgmentQualification.earnedStage(player).isEmpty(),
                        "A native class or saved preference does not supply returned Last Judgment inheritance");
                var choice=RangedWheelFields.AUTHORITY.apply(RangedPreferences.DEFAULT,mode==RangedAuthorityRules.Mode.DOMAIN?1:2);
                helper.assertTrue(choice.authority()!=(RangedPreferences.Authority.MANIFESTATION)
                                &&RangedNativeAdmission.prepare(player,original).prepared().isEmpty(),
                        "A selected Authority remains a preference without original native admission");
                var forged=new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                        original.cost(),original.cooldown(),original.tier(),List.of(RangedExecutionDefinitions.AUTHORITY),original.requiredMastery());
                helper.assertTrue(!PowerEngine.execute(player,forged),"A copied private shape cannot create a paid Authority source");
                var body=new RangedAuthorityController(RangedAuthorityRegistration.TYPE.get(),helper.getLevel());body.setPos(player.position());
                helper.assertTrue(helper.getLevel().addFreshEntity(body),"The unbound original native body joins only as a negative fixture");
                body.tick();
                helper.assertTrue(body.isRemoved()&&!body.fundedActive()&&RangedAuthorityController.observe(player,mode).isEmpty()
                                &&!RangedAuthorityController.dismiss(player,mode),
                        "An unbound Domain or Gate immediately retires without effects, upkeep or child casts");
            }
            helper.assertTrue(RangedAuthorityController.gravityMultiplier(player,player)==1
                            &&HunterMana.current(player)==before&&player.position().equals(position)&&PowerCombat.isCurrentSession(player,session),
                    "Rejected Authority cannot supply gravity, mana, movement or a new native session");
        }
        helper.succeed();
    }
}
