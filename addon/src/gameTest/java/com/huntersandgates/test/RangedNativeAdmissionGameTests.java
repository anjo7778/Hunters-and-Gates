package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.power.*;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;

/** Genuine native bodies; a private execution shape is not a cast/payment grant. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedNativeAdmissionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void aCallerCannotUsePrivateRangedGeometryAsNativeFunding(GameTestHelper h){
        try(var f=TestHunters.unawakened(h)){
            f.observeNativePresences();h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Native class fixture");
            PowerProfiles.assignForTest(f.player,PowerFamily.SANS);f.state().Intelligence=100;f.state().Mana=1000;f.state().MP=800;
            var original=PowerCatalog.get().abilities().get("gaster_blaster");
            h.assertTrue(NativeCastCommits.executionDefinition(f.player,original)==original,"Legacy worlds retain their original definition without adoption");
            var forged=new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                    original.cost(),original.cooldown(),original.tier(),List.of(RangedExecutionDefinitions.GASTER),original.requiredMastery());
            int bodies=FamilyConstructs.count(f.player);double mp=HunterMana.current(f.player);var session=PowerCombat.castSession(f.player);
            h.assertTrue(!PowerEngine.execute(f.player,forged),"A caller-created private shape has no genuine native issuer frame");
            h.assertTrue(!NativeCastCommits.rangedSpentFor(f.player,null,UUID.randomUUID()),"No caller-provided plan/source identity can manufacture debit proof");
            h.assertTrue(FamilyConstructs.count(f.player)==bodies&&HunterMana.current(f.player)==mp&&PowerCombat.isCurrentSession(f.player,session),
                    "Rejected shape creates no effect, payment or new cast session");
            h.assertTrue(RangedNativeAdmission.prepare(f.player,original).prepared().isEmpty(),"A legacy world cannot acquire ranged readiness by requesting a plan");
            h.assertTrue(PowerCatalog.get().abilities().get(original.id())==original,"The original native skill catalogue remains intact");
        }
        h.succeed();
    }
}
