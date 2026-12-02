package com.huntersandgates.equipment;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.ArmorItem;

/** Descriptive equipment grade, not a Hunter licence or native gate threat. */
public final class GearProfiles {
    public record Profile(String id,String kind,String grade,String rarity,String repair){
        public boolean weapon(){return kind.equals("weapon");}
        public boolean armor(){return kind.equals("armor");}
        public boolean reinforceable(){return weapon()||armor();}
    }
    private static final List<Profile> PROFILES=List.of(
        new Profile("huntersgates:argentite_sword","weapon","D","COMMON","huntersgates:argentite_ingot"),
        new Profile("huntersgates:argentite_dagger","weapon","D","COMMON","huntersgates:argentite_ingot"),
        new Profile("huntersgates:mithril_sword","weapon","C","COMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:runefrost_helmet","armor","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:runefrost_chestplate","armor","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:runefrost_leggings","armor","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:runefrost_boots","armor","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:runeblaze_helmet","armor","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:runeblaze_chestplate","armor","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:runeblaze_leggings","armor","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:runeblaze_boots","armor","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:adamantite_greatsword","weapon","B","UNCOMMON","huntersgates:adamantite_ingot"),
        new Profile("huntersgates:orichalcum_runeblade","weapon","A","UNCOMMON","huntersgates:orichalcum_ingot"),
        new Profile("huntersgates:aetherium_blade","weapon","S","RARE","huntersgates:aetherium_ingot"),
        new Profile("huntersgates:abyssium_reaver","weapon","SS","RARE","huntersgates:abyssium_ingot"),
        new Profile("huntersgates:astralite_edge","weapon","SSS","RARE","huntersgates:astralite_ingot"),
        new Profile("huntersgates:adamantite_guardian_helmet","armor","B","RARE","huntersgates:adamantite_ingot"),
        new Profile("huntersgates:adamantite_guardian_chestplate","armor","B","RARE","huntersgates:adamantite_ingot"),
        new Profile("huntersgates:adamantite_guardian_leggings","armor","B","RARE","huntersgates:adamantite_ingot"),
        new Profile("huntersgates:adamantite_guardian_boots","armor","B","RARE","huntersgates:adamantite_ingot"),
        new Profile("huntersgates:orichalcum_arcanist_helmet","armor","A","RARE","huntersgates:orichalcum_ingot"),
        new Profile("huntersgates:orichalcum_arcanist_chestplate","armor","A","RARE","huntersgates:orichalcum_ingot"),
        new Profile("huntersgates:orichalcum_arcanist_leggings","armor","A","RARE","huntersgates:orichalcum_ingot"),
        new Profile("huntersgates:orichalcum_arcanist_boots","armor","A","RARE","huntersgates:orichalcum_ingot"),
        new Profile("huntersgates:guardian_pendant","artifact","A","RARE",null),
        new Profile("huntersgates:regeneration_ring","artifact","S","RARE",null),
        new Profile("huntersgates:phantom_cloak","artifact","SS","RARE",null),
        new Profile("huntersgates:eternal_aegis","artifact","OMEGA","UNIQUE",null),
        new Profile("huntersgates:mana_heart","artifact","SS","EPIC",null),
        new Profile("huntersgates:voidsteel_saber","weapon","EX","LEGENDARY","huntersgates:voidsteel_ingot"),
        new Profile("huntersgates:primordium_greatblade","weapon","X","MYTHICAL","huntersgates:primordium_ingot"),
        new Profile("huntersgates:aetherium_vanguard_helmet","armor","S","RARE","huntersgates:aetherium_ingot"),
        new Profile("huntersgates:aetherium_vanguard_chestplate","armor","S","RARE","huntersgates:aetherium_ingot"),
        new Profile("huntersgates:aetherium_vanguard_leggings","armor","S","RARE","huntersgates:aetherium_ingot"),
        new Profile("huntersgates:aetherium_vanguard_boots","armor","S","RARE","huntersgates:aetherium_ingot"),
        new Profile("huntersgates:abyssium_bastion_helmet","armor","SS","EPIC","huntersgates:abyssium_ingot"),
        new Profile("huntersgates:abyssium_bastion_chestplate","armor","SS","EPIC","huntersgates:abyssium_ingot"),
        new Profile("huntersgates:abyssium_bastion_leggings","armor","SS","EPIC","huntersgates:abyssium_ingot"),
        new Profile("huntersgates:abyssium_bastion_boots","armor","SS","EPIC","huntersgates:abyssium_ingot"),
        new Profile("huntersgates:astralite_strider_helmet","armor","SSS","EPIC","huntersgates:astralite_ingot"),
        new Profile("huntersgates:astralite_strider_chestplate","armor","SSS","EPIC","huntersgates:astralite_ingot"),
        new Profile("huntersgates:astralite_strider_leggings","armor","SSS","EPIC","huntersgates:astralite_ingot"),
        new Profile("huntersgates:astralite_strider_boots","armor","SSS","EPIC","huntersgates:astralite_ingot"),
        new Profile("huntersgates:voidsteel_aegis_helmet","armor","EX","LEGENDARY","huntersgates:voidsteel_ingot"),
        new Profile("huntersgates:voidsteel_aegis_chestplate","armor","EX","LEGENDARY","huntersgates:voidsteel_ingot"),
        new Profile("huntersgates:voidsteel_aegis_leggings","armor","EX","LEGENDARY","huntersgates:voidsteel_ingot"),
        new Profile("huntersgates:voidsteel_aegis_boots","armor","EX","LEGENDARY","huntersgates:voidsteel_ingot"),
        new Profile("huntersgates:primordium_warden_helmet","armor","X","MYTHICAL","huntersgates:primordium_ingot"),
        new Profile("huntersgates:primordium_warden_chestplate","armor","X","MYTHICAL","huntersgates:primordium_ingot"),
        new Profile("huntersgates:primordium_warden_leggings","armor","X","MYTHICAL","huntersgates:primordium_ingot"),
        new Profile("huntersgates:primordium_warden_boots","armor","X","MYTHICAL","huntersgates:primordium_ingot"),
        new Profile("huntersgates:sovereign_blade","weapon","OMEGA","MYTHICAL","huntersgates:mana_crystal_omega"),
        new Profile("huntersgates:origin_edge","weapon","GOD","DIVINE","huntersgates:mana_crystal_god"),
        new Profile("huntersgates:celestial_guard_helmet","armor","OMEGA","MYTHICAL","huntersgates:mana_crystal_omega"),
        new Profile("huntersgates:celestial_guard_chestplate","armor","OMEGA","MYTHICAL","huntersgates:mana_crystal_omega"),
        new Profile("huntersgates:celestial_guard_leggings","armor","OMEGA","MYTHICAL","huntersgates:mana_crystal_omega"),
        new Profile("huntersgates:celestial_guard_boots","armor","OMEGA","MYTHICAL","huntersgates:mana_crystal_omega"),
        new Profile("huntersgates:origin_regalia_helmet","armor","GOD","DIVINE","huntersgates:mana_crystal_god"),
        new Profile("huntersgates:origin_regalia_chestplate","armor","GOD","DIVINE","huntersgates:mana_crystal_god"),
        new Profile("huntersgates:origin_regalia_leggings","armor","GOD","DIVINE","huntersgates:mana_crystal_god"),
        new Profile("huntersgates:origin_regalia_boots","armor","GOD","DIVINE","huntersgates:mana_crystal_god"),
        new Profile("huntersgates:spatial_compass","artifact","A","EPIC",null),
        new Profile("huntersgates:astral_compass","artifact","SS","EPIC",null),
        new Profile("huntersgates:dimensional_ring","artifact","S","EPIC",null),
        new Profile("huntersgates:voidstep_ring","artifact","EX","LEGENDARY",null),
        new Profile("huntersgates:suppression_bracelet","artifact","A","EPIC",null),
        new Profile("huntersgates:nullstrike_bracelet","artifact","SSS","LEGENDARY",null),
        new Profile("huntersgates:kinetic_gauntlet","artifact","B","RARE",null),
        new Profile("huntersgates:titan_gauntlet","artifact","X","MYTHICAL",null),
        new Profile("huntersgates:ember_ward","artifact","B","RARE",null),
        new Profile("huntersgates:inferno_ward","artifact","S","EPIC",null),
        new Profile("huntersgates:tidal_pendant","artifact","C","RARE",null),
        new Profile("huntersgates:abyss_diver_pendant","artifact","A","EPIC",null),
        new Profile("huntersgates:windstep_ring","artifact","C","RARE",null),
        new Profile("huntersgates:gale_strider_ring","artifact","S","EPIC",null),
        new Profile("huntersgates:feather_charm","artifact","C","RARE",null),
        new Profile("huntersgates:skyfall_cloak","artifact","SS","EPIC",null),
        new Profile("huntersgates:miners_seal","artifact","B","RARE",null),
        new Profile("huntersgates:deepforge_seal","artifact","A","EPIC",null),
        new Profile("huntersgates:clarity_pendant","artifact","A","EPIC",null),
        new Profile("huntersgates:purifying_amulet","artifact","X","MYTHICAL",null),
        new Profile("huntersgates:mercy_pendant","artifact","C","RARE",null),
        new Profile("huntersgates:lifeweaver_pendant","artifact","S","EPIC",null),
        new Profile("huntersgates:frost_ward","artifact","B","RARE",null),
        new Profile("huntersgates:winterheart_ward","artifact","SS","EPIC",null),
        new Profile("huntersgates:nightglass_charm","artifact","C","RARE",null),
        new Profile("huntersgates:eclipse_lens","artifact","A","EPIC",null),
        new Profile("huntersgates:bastion_ring","artifact","B","RARE",null),
        new Profile("huntersgates:citadel_ring","artifact","SS","EPIC",null),
        new Profile("huntersgates:springheel_ring","artifact","C","RARE",null),
        new Profile("huntersgates:skyrunner_band","artifact","S","EPIC",null),
        new Profile("huntersgates:valor_band","artifact","B","RARE",null),
        new Profile("huntersgates:warheart_band","artifact","SS","EPIC",null),
        new Profile("huntersgates:cinderbreak_seal","artifact","B","RARE",null),
        new Profile("huntersgates:ashen_refuge","artifact","S","EPIC",null),
        new Profile("huntersgates:breathstone","artifact","C","RARE",null),
        new Profile("huntersgates:abyssal_lung","artifact","SS","EPIC",null),
        new Profile("huntersgates:hunters_mark","artifact","A","EPIC",null),
        new Profile("huntersgates:truthseeker_eye","artifact","SS","EPIC",null),
        new Profile("huntersgates:snare_seal","artifact","B","RARE",null),
        new Profile("huntersgates:gravitic_binding","artifact","SSS","LEGENDARY",null),
        new Profile("huntersgates:field_medic_charm","artifact","C","RARE",null),
        new Profile("huntersgates:lifebond_pendant","artifact","S","EPIC",null),
        new Profile("huntersgates:purity_seal","artifact","B","RARE",null),
        new Profile("huntersgates:sanctum_relic","artifact","X","MYTHICAL",null),
        new Profile("huntersgates:scouts_beacon","artifact","C","RARE",null),
        new Profile("huntersgates:pathfinder_standard","artifact","SS","EPIC",null),
        new Profile("huntersgates:iron_covenant","artifact","B","RARE",null),
        new Profile("huntersgates:bulwark_emblem","artifact","SSS","LEGENDARY",null),
        new Profile("huntersgates:frostbind_sigil","artifact","B","RARE",null),
        new Profile("huntersgates:winters_grasp","artifact","SSS","LEGENDARY",null),
        new Profile("huntersgates:emberfang_seal","artifact","B","RARE",null),
        new Profile("huntersgates:dragonfire_signet","artifact","SS","EPIC",null),
        new Profile("huntersgates:soul_anchor","artifact","X","MYTHICAL",null),
        new Profile("huntersgates:monarchs_crown","artifact","GOD","DIVINE",null),
        new Profile("huntersgates:nullstone_relic","artifact","OMEGA","MYTHICAL",null),
        new Profile("huntersgates:argentite_battleaxe","weapon","D","COMMON","huntersgates:argentite_ingot"),
        new Profile("huntersgates:mithril_waraxe","weapon","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:adamantite_cleaver","weapon","B","RARE","huntersgates:adamantite_ingot"),
        new Profile("huntersgates:orichalcum_executioner","weapon","A","RARE","huntersgates:orichalcum_ingot"),
        new Profile("huntersgates:aetherium_battleaxe","weapon","S","EPIC","huntersgates:aetherium_ingot"),
        new Profile("huntersgates:abyssium_waraxe","weapon","SS","EPIC","huntersgates:abyssium_ingot"),
        new Profile("huntersgates:astralite_cleaver","weapon","SSS","EPIC","huntersgates:astralite_ingot"),
        new Profile("huntersgates:voidsteel_executioner","weapon","EX","LEGENDARY","huntersgates:voidsteel_ingot"),
        new Profile("huntersgates:primordium_worldsplitter","weapon","X","MYTHICAL","huntersgates:primordium_ingot"),
        new Profile("huntersgates:argentite_spear","weapon","D","COMMON","huntersgates:argentite_ingot"),
        new Profile("huntersgates:mithril_lance","weapon","C","UNCOMMON","huntersgates:mithril_ingot"),
        new Profile("huntersgates:adamantite_halberd","weapon","B","RARE","huntersgates:adamantite_ingot"),
        new Profile("huntersgates:orichalcum_glaive","weapon","A","RARE","huntersgates:orichalcum_ingot"),
        new Profile("huntersgates:aetherium_spear","weapon","S","EPIC","huntersgates:aetherium_ingot"),
        new Profile("huntersgates:abyssium_lance","weapon","SS","EPIC","huntersgates:abyssium_ingot"),
        new Profile("huntersgates:astralite_halberd","weapon","SSS","EPIC","huntersgates:astralite_ingot"),
        new Profile("huntersgates:voidsteel_glaive","weapon","EX","LEGENDARY","huntersgates:voidsteel_ingot"),
        new Profile("huntersgates:primordium_skyspike","weapon","X","MYTHICAL","huntersgates:primordium_ingot")
    );
    private static final Map<String,Profile> INDEX=build();
    private static Map<String,Profile> build(){
        var result=new LinkedHashMap<String,Profile>();
        for(var p:PROFILES)if(result.putIfAbsent(p.id(),p)!=null)throw new IllegalStateException("Duplicate gear ID: "+p.id());
        return Map.copyOf(result);
    }
    public static List<Profile> all(){return PROFILES;}
    public static Optional<Profile> find(ItemStack stack){
        if(stack==null||stack.isEmpty())return Optional.empty();
        var profile=INDEX.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if(profile==null||profile.weapon()&&!(stack.getItem() instanceof SwordItem)&&!BattleAxeContent.isBattleAxe(stack)
            ||profile.armor()&&!(stack.getItem() instanceof ArmorItem))return Optional.empty();
        return Optional.of(profile);
    }
    private GearProfiles(){}
}
