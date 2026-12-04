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

/** The removed dual-summon challenge has no V2 issuer. Save custody and new personal evidence stay independent. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusDualMasteryNativeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sansV2LegacyThirdSlotCannotGrantPersonalCombatOrAuthority(GameTestHelper h){
        try(var t=new SansV2RetirementFixture(h,3)){
            SansV2Loadouts.migrate(t.f.player);t.cast();t.assertInert();
            var progress=PowerProgression.get(t.f.player).orElseThrow().families().get("sans");
            h.assertTrue(!progress.completed().contains("sans_cert_blaster_personal")&&!SansQualification.trueAuthority(t.f.player)&&!SansQualification.godQualified(t.f.player),"Legacy slot ownership is neither a new personal certificate nor earned Authority/God qualification");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sansV2LegacySecondSlotSurvivesActualPlayerSaveLoadWithoutRenewal(GameTestHelper h){
        try(var t=new SansV2RetirementFixture(h,2)){
            String saved=t.f.player.getData(ColossusRecoveryStore.STATE);SansV2Loadouts.migrate(t.f.player);
            var nativeSave=t.f.player.saveWithoutId(new net.minecraft.nbt.CompoundTag());t.f.player.load(nativeSave);
            h.assertTrue(SansV2Loadouts.migrate(t.f.player)&&saved.equals(t.f.player.getData(ColossusRecoveryStore.STATE)),"Actual native player serialization retains old certificates and wounds across idempotent migration");t.cast();t.assertInert();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sansV2UnknownFutureRosterIsPreservedAndCannotReactivateAnySlot(GameTestHelper h){
        try(var t=new SansV2RetirementFixture(h,2)){
            t.f.player.setData(ColossusRecoveryStore.STATE,"future-version-untouched");SansV2Loadouts.migrate(t.f.player);t.cast();t.assertInert();
            h.assertTrue(t.f.player.getData(ColossusRecoveryStore.STATE).equals("future-version-untouched"),"Future saved roster data is retained exactly without fallback grants");
        }h.succeed();
    }
}
