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
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_acallercannotuseprivaterangedgeometryasnativefunding")
    public static void aCallerCannotUsePrivateRangedGeometryAsNativeFunding(GameTestHelper h){
        try(var f=TestHunters.unawakened(h)){
            f.observeNativePresences();
            // A real GameTest login inherits its Creative default. This paid
            // native admission fixture must explicitly use ordinary Survival.
            f.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Native class fixture");
            f.qualifyJobIdentity(h,"judgment");f.state().Intelligence=100;f.state().Mana=1000;f.state().MP=800;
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
            var bone=PowerCatalog.get().abilities().get("bone_barrage");
            var forgedBone=new PowerCatalog.Ability(bone.id(),bone.family(),bone.name(),bone.summary(),bone.detail(),bone.color(),bone.cost(),bone.cooldown(),bone.tier(),List.of(RangedExecutionDefinitions.BONES),bone.requiredMastery());
            h.assertTrue(!PowerEngine.execute(f.player,forgedBone)&&HunterMana.current(f.player)==mp&&FamilyConstructs.count(f.player)==bodies,
                    "A forged Bone shape has no native payment, capacity or source authority either");
            var gravity=PowerCatalog.get().abilities().get("sans_soul_grip");
            var forgedGravity=new PowerCatalog.Ability(gravity.id(),gravity.family(),gravity.name(),gravity.summary(),gravity.detail(),gravity.color(),gravity.cost(),gravity.cooldown(),gravity.tier(),List.of(RangedExecutionDefinitions.GRAVITY),gravity.requiredMastery());
            h.assertTrue(!PowerEngine.execute(f.player,forgedGravity)&&HunterMana.current(f.player)==mp&&FamilyConstructs.count(f.player)==bodies,
                    "A caller-created gravity definition cannot fund native movement or control");
            var shortcut=PowerCatalog.get().abilities().get("shortcut");
            var forgedShortcut=new PowerCatalog.Ability(shortcut.id(),shortcut.family(),shortcut.name(),shortcut.summary(),shortcut.detail(),shortcut.color(),shortcut.cost(),shortcut.cooldown(),shortcut.tier(),List.of(RangedExecutionDefinitions.SHORTCUT),shortcut.requiredMastery());
            var beforePosition=f.player.position();
            h.assertTrue(!PowerEngine.execute(f.player,forgedShortcut)&&f.player.position().equals(beforePosition)&&HunterMana.current(f.player)==mp&&FamilyConstructs.count(f.player)==bodies,
                    "A private personal route cannot counterfeit actual native funding/commit or move an actor");
            var evasion=PowerCatalog.get().abilities().get("sans_emergency_shortcut");
            h.assertTrue(!RangedEvasionEligibility.available(f.player,evasion),"A staged player without original saved custody/readiness cannot receive adopted Beginner evasion eligibility");
            var forgedEvasion=new PowerCatalog.Ability(evasion.id(),evasion.family(),evasion.name(),evasion.summary(),evasion.detail(),evasion.color(),evasion.cost(),evasion.cooldown(),evasion.tier(),List.of(RangedExecutionDefinitions.EVASION),evasion.requiredMastery());
            h.assertTrue(!PowerEngine.execute(f.player,forgedEvasion)&&f.player.position().equals(beforePosition)&&HunterMana.current(f.player)==mp&&FamilyConstructs.count(f.player)==bodies,
                    "Private evasion geometry cannot counterfeit original learned native payment/source or issue movement");
            var core=new RangedPrisonCore(RangedBoneRegistration.CORE.get(),h.getLevel());float integrity=core.integrity();
            h.assertTrue(!core.hurt(f.player.damageSources().playerAttack(f.player),100)&&core.integrity()==integrity,
                    "An unbound core and copied summoner metadata cannot manufacture a paid prison");core.discard();
            h.assertTrue(PowerCatalog.get().abilities().get(original.id())==original,"The original native skill catalogue remains intact");
        }
        h.succeed();
    }
}
