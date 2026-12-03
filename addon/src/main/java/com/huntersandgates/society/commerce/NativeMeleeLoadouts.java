package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.BattleAxeContent;
import com.huntersandgates.equipment.BluntWeaponContent;
import com.huntersandgates.equipment.KatanaContent;
import com.huntersandgates.equipment.PolearmContent;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Exact ordinary loadouts reviewed against the pinned native combat manager.
 * Grade changes the item attributes, never the owner's rank or training.
 * Native skills read held attack damage; this does not add weapon callbacks,
 * reach, attack-speed scheduling, ammunition or per-hit durability costs. */
final class NativeMeleeLoadouts {
    private static final Set<String> REVIEWED_MELEE = Set.of(
            "huntersgates:argentite_battleaxe", "huntersgates:mithril_waraxe",
            "huntersgates:adamantite_cleaver", "huntersgates:orichalcum_executioner",
            "huntersgates:aetherium_battleaxe", "huntersgates:abyssium_waraxe",
            "huntersgates:astralite_cleaver", "huntersgates:voidsteel_executioner",
            "huntersgates:primordium_worldsplitter",
            "huntersgates:argentite_spear", "huntersgates:mithril_lance",
            "huntersgates:adamantite_halberd", "huntersgates:orichalcum_glaive",
            "huntersgates:aetherium_spear", "huntersgates:abyssium_lance",
            "huntersgates:astralite_halberd", "huntersgates:voidsteel_glaive", "huntersgates:primordium_skyspike",
            "huntersgates:argentite_katana", "huntersgates:mithril_moonblade",
            "huntersgates:adamantite_crimson_edge", "huntersgates:orichalcum_sunblade",
            "huntersgates:aetherium_storm_katana", "huntersgates:abyssium_nightfang",
            "huntersgates:astralite_starcleaver", "huntersgates:voidsteel_eclipse", "huntersgates:primordium_heavens_edge",
            "huntersgates:argentite_mace", "huntersgates:mithril_warhammer",
            "huntersgates:adamantite_maul", "huntersgates:orichalcum_sun_mace",
            "huntersgates:aetherium_thunderhammer", "huntersgates:abyssium_gravity_maul",
            "huntersgates:astralite_comet_mace", "huntersgates:voidsteel_dreadhammer", "huntersgates:primordium_earthshaker");

    static boolean expandedMelee(ItemStack stack) {
        return stack != null && !stack.isEmpty() && (BattleAxeContent.isBattleAxe(stack)
                || PolearmContent.isPolearm(stack) || KatanaContent.isKatana(stack) || BluntWeaponContent.isBluntWeapon(stack));
    }

    static boolean allows(SocietyHunterProfile hunter, ItemStack stack) {
        if (hunter == null || hunter.canonical || !hunter.weaponLoadoutAssigned
                || stack == null || stack.getCount() != 1 || !expandedMelee(stack)
                || !REVIEWED_MELEE.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
                || hunter.offWeaponId == null || !hunter.offWeaponId.isBlank()) return false;
        return ("Fighter".equalsIgnoreCase(hunter.hunterClass) && "MELEE".equals(hunter.weaponStyle))
                || ("Tanker".equalsIgnoreCase(hunter.hunterClass) && "HEAVY".equals(hunter.weaponStyle));
    }

    private NativeMeleeLoadouts() {}
}
