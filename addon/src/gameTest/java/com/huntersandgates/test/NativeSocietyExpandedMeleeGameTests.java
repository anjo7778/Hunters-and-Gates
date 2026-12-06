package com.huntersandgates.test;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Candidate compatibility matrix for each native melee role and each new
 * item class at its lowest/highest registered damage. The common fixture uses
 * actual paid custody and unchanged ticking native AI, requiring complete
 * original damaging-roll evidence within the 700-tick observation maximum.
 * NativeSocietyWeaponContractGameTests separately requires actual hit and miss
 * branch coverage for every same item/role. Its original wear is
 * retained; NPC reach, impact, player combos and per-hit wear are not claimed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyExpandedMeleeGameTests {
    @GameTest(template="empty",batch="native_polearm_fighter_d",timeoutTicks=800)
    public static void nativeFighterUsesPaidWornPolearmThroughNativeMelee(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"argentite_spear","Fighter");
    }
    @GameTest(template="empty",batch="native_polearm_fighter_x",timeoutTicks=800)
    public static void nativeFighterUsesPaidWornHighPolearmWithoutRankGrant(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"primordium_skyspike","Fighter");
    }
    @GameTest(template="empty",batch="native_polearm_tanker_d",timeoutTicks=800)
    public static void nativeTankerUsesPaidWornPolearmThroughNativeMelee(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"argentite_spear","Tanker");
    }
    @GameTest(template="empty",batch="native_polearm_tanker_x",timeoutTicks=800)
    public static void nativeTankerUsesPaidWornHighPolearmWithoutRankGrant(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"primordium_skyspike","Tanker");
    }
    @GameTest(template="empty",batch="native_katana_fighter_d",timeoutTicks=800)
    public static void nativeFighterUsesPaidWornKatanaThroughNativeMelee(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"argentite_katana","Fighter");
    }
    @GameTest(template="empty",batch="native_katana_fighter_x",timeoutTicks=800)
    public static void nativeFighterUsesPaidWornHighKatanaWithoutRankGrant(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"primordium_heavens_edge","Fighter");
    }
    @GameTest(template="empty",batch="native_katana_tanker_d",timeoutTicks=800)
    public static void nativeTankerUsesPaidWornKatanaThroughNativeMelee(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"argentite_katana","Tanker");
    }
    @GameTest(template="empty",batch="native_katana_tanker_x",timeoutTicks=800)
    public static void nativeTankerUsesPaidWornHighKatanaWithoutRankGrant(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"primordium_heavens_edge","Tanker");
    }
    @GameTest(template="empty",batch="native_blunt_fighter_d",timeoutTicks=800)
    public static void nativeFighterUsesPaidWornMaceThroughNativeMelee(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"argentite_mace","Fighter");
    }
    @GameTest(template="empty",batch="native_blunt_fighter_x",timeoutTicks=800)
    public static void nativeFighterUsesPaidWornWarhammerWithoutRankGrant(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"primordium_earthshaker","Fighter");
    }
    @GameTest(template="empty",batch="native_blunt_tanker_d",timeoutTicks=800)
    public static void nativeTankerUsesPaidWornMaceThroughNativeMelee(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"argentite_mace","Tanker");
    }
    @GameTest(template="empty",batch="native_blunt_tanker_x",timeoutTicks=800)
    public static void nativeTankerUsesPaidWornWarhammerWithoutRankGrant(GameTestHelper h){
        NativeSocietyExpandedWeaponGameTests.run(h,"primordium_earthshaker","Tanker");
    }
    private NativeSocietyExpandedMeleeGameTests(){}
}
