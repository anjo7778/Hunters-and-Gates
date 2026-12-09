package com.huntersandgates.test;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import java.util.*;

/** The removed dual-summon challenge has no active issuer. Save custody and new personal evidence stay independent. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusDualMasteryNativeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void legacyThirdSlotCannotGrantPersonalCombatOrAuthority(GameTestHelper h){
        try(var t=new SansSummonRetirementFixture(h,3)){
            SansSummonRetirement.migrate(t.f.player);t.cast();t.assertInert();
            var progress=PowerProgression.get(t.f.player).orElseThrow().families().get("sans");
            h.assertTrue(!progress.completed().contains("sans_cert_blaster_personal")&&!SansQualification.trueAuthority(t.f.player)&&!SansQualification.godQualified(t.f.player),"Legacy slot ownership is neither a new personal certificate nor earned Authority/God qualification");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void legacySecondSlotSurvivesActualPlayerSaveLoadWithoutRenewal(GameTestHelper h){
        try(var t=new SansSummonRetirementFixture(h,2)){
            String saved=t.f.player.getData(ColossusRecoveryStore.STATE);SansSummonRetirement.migrate(t.f.player);
            var nativeSave=t.f.player.saveWithoutId(new net.minecraft.nbt.CompoundTag());t.f.player.load(nativeSave);
            h.assertTrue(!SansSummonRetirement.migrate(t.f.player)&&saved.equals(t.f.player.getData(ColossusRecoveryStore.STATE)),"Actual native player serialization retains old certificates and wounds across idempotent migration");t.cast();t.assertInert();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void unknownFutureRosterIsPreservedAndCannotReactivateAnySlot(GameTestHelper h){
        try(var t=new SansSummonRetirementFixture(h,2)){
            t.f.player.setData(ColossusRecoveryStore.STATE,"future-version-untouched");SansSummonRetirement.migrate(t.f.player);t.cast();t.assertInert();
            h.assertTrue(t.f.player.getData(ColossusRecoveryStore.STATE).equals("future-version-untouched"),"Future saved roster data is retained exactly without fallback grants");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void retiredNativeSlotMigrationPreservesOtherSkillsAndExactSavedCustody(GameTestHelper h)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        try(var t=new SansSummonRetirementFixture(h,3)){
            var player=t.f.player;var state=t.f.state();String retired=PowerCatalog.get().abilities().get(ColossusSkillRules.ID).name();
            String retained=PowerCatalog.get().abilities().get("sans_bone_lance").name();NativeHunterAccess.learn(player,retained);
            // Explicit old-save setup: no normal equip path is allowed to admit the retired skill.
            net.solocraft.procedures.SkillSlotHelper.setSlot(state,1,retired);
            net.solocraft.procedures.SkillSlotHelper.setSlot(state,16,retired);
            net.solocraft.procedures.SkillSlotHelper.setSlot(state,2,retained);
            net.solocraft.procedures.SkillSlotHelper.setSlot(state,3,retired+" legacy alias");
            var learned=List.copyOf(NativeHunterAccess.learned(player));var inventory=player.getInventory().save(new net.minecraft.nbt.ListTag());
            String roster=player.getData(ColossusRecoveryStore.STATE);
            h.assertTrue(NativeHunterAccess.equipFirstFree(player,retired)==0
                    &&NativeHunterAccess.equipped(player,1).equals(retired)&&NativeHunterAccess.equipped(player,16).equals(retired),
                    "The native first-free helper refuses an already saved retired skill without treating stale slots as accepted equipment");
            h.assertTrue(SansSummonRetirement.migrate(player),"Actual native old-slot migration accepts the supported original owner");
            h.assertTrue(NativeHunterAccess.equipped(player,1).isEmpty()&&NativeHunterAccess.equipped(player,16).isEmpty()
                    &&NativeHunterAccess.equipped(player,2).equals(retained)&&NativeHunterAccess.equipped(player,3).equals(retired+" legacy alias"),
                    "Only exact retired names are cleared; unrelated and unknown native slot values survive unchanged");
            h.assertTrue(!NativeHunterAccess.equip(player,retired,1),"The normal native equip path cannot reintroduce the retired summon");
            h.assertTrue(NativeHunterAccess.equipFirstFree(player,retired)==0
                    &&NativeHunterAccess.equipped(player,1).isEmpty()&&NativeHunterAccess.equipped(player,16).isEmpty(),
                    "The native first-free helper cannot restore the retired skill after exact slot migration");
            h.assertTrue(player.server.getCommands().getDispatcher().execute("hunterpowers cast "+ColossusSkillRules.ID,
                    player.createCommandSourceStack().withPermission(0).withSuppressedOutput())==0,"The real unprivileged cast command refuses the compatibility ID");
            var save=player.saveWithoutId(new net.minecraft.nbt.CompoundTag());player.load(save);
            h.assertTrue(!SansSummonRetirement.migrate(player)&&learned.equals(NativeHunterAccess.learned(player))
                    &&inventory.equals(player.getInventory().save(new net.minecraft.nbt.ListTag()))&&roster.equals(player.getData(ColossusRecoveryStore.STATE)),
                    "Idempotent migration and native save/load preserve learned identities, inventory and exact legacy wounds/certificates");
            t.cast();t.assertInert();
        }h.succeed();
    }

}
