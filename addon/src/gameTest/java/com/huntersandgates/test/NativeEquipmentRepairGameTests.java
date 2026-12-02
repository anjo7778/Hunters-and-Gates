package com.huntersandgates.test;

import java.util.*;
import com.huntersandgates.equipment.EquipmentReinforcement;
import com.huntersandgates.equipment.EquipmentRunestones;
import com.huntersandgates.equipment.GearProfiles;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The real vanilla anvil owns the repair result, XP and inventory transaction. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeEquipmentRepairGameTests {
    private record Gear(String item,String repair){}
    private static final List<Gear> GEAR=List.of(
        new Gear("huntersgates:argentite_sword","huntersgates:argentite_ingot"),
        new Gear("huntersgates:argentite_dagger","huntersgates:argentite_ingot"),
        new Gear("huntersgates:mithril_sword","huntersgates:mithril_ingot"),
        new Gear("huntersgates:runefrost_helmet","huntersgates:mithril_ingot"),
        new Gear("huntersgates:runefrost_chestplate","huntersgates:mithril_ingot"),
        new Gear("huntersgates:runefrost_leggings","huntersgates:mithril_ingot"),
        new Gear("huntersgates:runefrost_boots","huntersgates:mithril_ingot"),
        new Gear("huntersgates:runeblaze_helmet","huntersgates:mithril_ingot"),
        new Gear("huntersgates:runeblaze_chestplate","huntersgates:mithril_ingot"),
        new Gear("huntersgates:runeblaze_leggings","huntersgates:mithril_ingot"),
        new Gear("huntersgates:runeblaze_boots","huntersgates:mithril_ingot"),
        new Gear("huntersgates:adamantite_greatsword","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:orichalcum_runeblade","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:aetherium_blade","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:abyssium_reaver","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:astralite_edge","huntersgates:astralite_ingot"),
        new Gear("huntersgates:adamantite_guardian_helmet","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:adamantite_guardian_chestplate","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:adamantite_guardian_leggings","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:adamantite_guardian_boots","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:orichalcum_arcanist_helmet","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:orichalcum_arcanist_chestplate","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:orichalcum_arcanist_leggings","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:orichalcum_arcanist_boots","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:voidsteel_saber","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:primordium_greatblade","huntersgates:primordium_ingot"),
        new Gear("huntersgates:argentite_battleaxe","huntersgates:argentite_ingot"),
        new Gear("huntersgates:mithril_waraxe","huntersgates:mithril_ingot"),
        new Gear("huntersgates:adamantite_cleaver","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:orichalcum_executioner","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:aetherium_battleaxe","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:abyssium_waraxe","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:astralite_cleaver","huntersgates:astralite_ingot"),
        new Gear("huntersgates:voidsteel_executioner","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:primordium_worldsplitter","huntersgates:primordium_ingot"),
        new Gear("huntersgates:argentite_spear","huntersgates:argentite_ingot"),
        new Gear("huntersgates:mithril_lance","huntersgates:mithril_ingot"),
        new Gear("huntersgates:adamantite_halberd","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:orichalcum_glaive","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:aetherium_spear","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:abyssium_lance","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:astralite_halberd","huntersgates:astralite_ingot"),
        new Gear("huntersgates:voidsteel_glaive","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:primordium_skyspike","huntersgates:primordium_ingot"),
        new Gear("huntersgates:argentite_katana","huntersgates:argentite_ingot"),
        new Gear("huntersgates:mithril_moonblade","huntersgates:mithril_ingot"),
        new Gear("huntersgates:adamantite_crimson_edge","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:orichalcum_sunblade","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:aetherium_storm_katana","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:abyssium_nightfang","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:astralite_starcleaver","huntersgates:astralite_ingot"),
        new Gear("huntersgates:voidsteel_eclipse","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:primordium_heavens_edge","huntersgates:primordium_ingot"),
        new Gear("huntersgates:argentite_mace","huntersgates:argentite_ingot"),
        new Gear("huntersgates:mithril_warhammer","huntersgates:mithril_ingot"),
        new Gear("huntersgates:adamantite_maul","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:orichalcum_sun_mace","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:aetherium_thunderhammer","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:abyssium_gravity_maul","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:astralite_comet_mace","huntersgates:astralite_ingot"),
        new Gear("huntersgates:voidsteel_dreadhammer","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:primordium_earthshaker","huntersgates:primordium_ingot"),
        new Gear("huntersgates:argentite_shortbow","huntersgates:argentite_ingot"),
        new Gear("huntersgates:mithril_repeater","huntersgates:mithril_ingot"),
        new Gear("huntersgates:adamantite_longbow","huntersgates:adamantite_ingot"),
        new Gear("huntersgates:orichalcum_arbalest","huntersgates:orichalcum_ingot"),
        new Gear("huntersgates:aetherium_windbow","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:abyssium_boltcaster","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:astralite_starbow","huntersgates:astralite_ingot"),
        new Gear("huntersgates:voidsteel_voidcaster","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:primordium_horizonbow","huntersgates:primordium_ingot"),
        new Gear("huntersgates:aetherium_vanguard_helmet","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:aetherium_vanguard_chestplate","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:aetherium_vanguard_leggings","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:aetherium_vanguard_boots","huntersgates:aetherium_ingot"),
        new Gear("huntersgates:abyssium_bastion_helmet","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:abyssium_bastion_chestplate","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:abyssium_bastion_leggings","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:abyssium_bastion_boots","huntersgates:abyssium_ingot"),
        new Gear("huntersgates:astralite_strider_helmet","huntersgates:astralite_ingot"),
        new Gear("huntersgates:astralite_strider_chestplate","huntersgates:astralite_ingot"),
        new Gear("huntersgates:astralite_strider_leggings","huntersgates:astralite_ingot"),
        new Gear("huntersgates:astralite_strider_boots","huntersgates:astralite_ingot"),
        new Gear("huntersgates:voidsteel_aegis_helmet","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:voidsteel_aegis_chestplate","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:voidsteel_aegis_leggings","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:voidsteel_aegis_boots","huntersgates:voidsteel_ingot"),
        new Gear("huntersgates:primordium_warden_helmet","huntersgates:primordium_ingot"),
        new Gear("huntersgates:primordium_warden_chestplate","huntersgates:primordium_ingot"),
        new Gear("huntersgates:primordium_warden_leggings","huntersgates:primordium_ingot"),
        new Gear("huntersgates:primordium_warden_boots","huntersgates:primordium_ingot"),
        new Gear("huntersgates:sovereign_blade","huntersgates:mana_crystal_omega"),
        new Gear("huntersgates:origin_edge","huntersgates:mana_crystal_god"),
        new Gear("huntersgates:celestial_guard_helmet","huntersgates:mana_crystal_omega"),
        new Gear("huntersgates:celestial_guard_chestplate","huntersgates:mana_crystal_omega"),
        new Gear("huntersgates:celestial_guard_leggings","huntersgates:mana_crystal_omega"),
        new Gear("huntersgates:celestial_guard_boots","huntersgates:mana_crystal_omega"),
        new Gear("huntersgates:origin_regalia_helmet","huntersgates:mana_crystal_god"),
        new Gear("huntersgates:origin_regalia_chestplate","huntersgates:mana_crystal_god"),
        new Gear("huntersgates:origin_regalia_leggings","huntersgates:mana_crystal_god"),
        new Gear("huntersgates:origin_regalia_boots","huntersgates:mana_crystal_god")
    );
    private static ItemStack stack(String id){
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    @GameTest(template="empty",batch="equipment_repair",timeoutTicks=100)
    public static void allNativeWeaponsAndArmorRepairWithTheirOwnIngot(GameTestHelper helper){
        var level=helper.getLevel();
        var local=new BlockPos(3,2,3);
        helper.setBlock(local.below(),Blocks.STONE);
        var pos=helper.absolutePos(local);
        var enchantment=level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.UNBREAKING);
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;
            player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-1.5);
            // Fund all 101 real transactions; each still pays its exact native XP.
            player.giveExperienceLevels(512);
            var expected=new LinkedHashMap<String,String>();
            for(var gear:GEAR)helper.assertTrue(expected.putIfAbsent(gear.item(),gear.repair())==null,"No duplicate repair fixture");
            var actual=new LinkedHashMap<String,String>();
            for(var profile:GearProfiles.all())if(profile.reinforceable())actual.put(profile.id(),profile.repair());
            helper.assertTrue(expected.equals(actual),"Every finished native gear profile has an explicit repair fixture");
            int completed=0;
            for(var gear:GEAR){
                // A fresh actual placed anvil for each transaction avoids
                // random native anvil wear changing the next test's fixture.
                helper.setBlock(local,Blocks.ANVIL);
                var damaged=stack(gear.item());
                var material=stack(gear.repair());
                helper.assertTrue(!damaged.isEmpty()&&!material.isEmpty()&&damaged.isDamageableItem(),"Registered repair contract: "+gear.item());
                int max=damaged.getMaxDamage(),priorDamage=max/2;
                damaged.setDamageValue(priorDamage);
                String label="HG repair "+completed;
                damaged.set(DataComponents.CUSTOM_NAME,Component.literal(label));
                damaged.enchant(enchantment,1);
                var profile=GearProfiles.find(damaged).orElseThrow();
                var rune=profile.weapon()?EquipmentRunestones.Rune.PRECISION:EquipmentRunestones.Rune.PROTECTION;
                CustomData.update(DataComponents.CUSTOM_DATA,damaged,tag->{
                    tag.putInt(EquipmentReinforcement.LEVEL_KEY,1);
                    tag.putString(EquipmentRunestones.SOCKET_KEY,rune.id());
                });
                helper.assertTrue(EquipmentRunestones.socket(damaged).valid(),"Valid enhancement fixture: "+gear.item());
                var menu=new AnvilMenu(1,player.getInventory(),ContainerLevelAccess.create(level,pos));
                menu.getSlot(0).set(damaged.copy());
                menu.setItemName(label);
                // The actual native output must reject the wrong material.
                menu.getSlot(1).set(new ItemStack(Items.NETHERITE_INGOT));
                helper.assertTrue(menu.getSlot(2).getItem().isEmpty(),"Wrong native repair material rejected: "+gear.item());
                menu.getSlot(1).set(material.copy());
                var preview=menu.getSlot(2).getItem().copy();
                int cost=menu.getCost(),xp=player.experienceLevel;
                helper.assertTrue(!preview.isEmpty()&&preview.is(damaged.getItem())&&preview.getCount()==1
                    &&preview.getDamageValue()==priorDamage-max/4&&cost>0&&cost<=xp,
                    "Native anvil computes exact repair and nonzero XP cost: "+gear.item());
                helper.assertTrue(preview.getHoverName().getString().equals(label)
                    &&EnchantmentHelper.getItemEnchantmentLevel(enchantment,preview)==1,"Retain custom name and existing enchantment");
                helper.assertTrue(EquipmentReinforcement.level(preview)==1
                    &&EquipmentRunestones.socket(preview).valid()&&EquipmentRunestones.socket(preview).rune()==rune,
                    "Repair preserves reinforcement and rune: "+gear.item());
                helper.assertTrue(ItemStack.matches(menu.getSlot(0).getItem(),damaged)
                    &&ItemStack.matches(menu.getSlot(1).getItem(),material)&&player.experienceLevel==xp,
                    "Preview does not consume gear, repair material or XP");
                helper.assertTrue(menu.getCarried().isEmpty(),"Empty cursor before native repair pickup");
                menu.clicked(2,0,ClickType.PICKUP,player);
                var collected=menu.getCarried();
                helper.assertTrue(ItemStack.matches(collected,preview)&&menu.getSlot(0).getItem().isEmpty()
                    &&menu.getSlot(1).getItem().isEmpty()&&menu.getSlot(2).getItem().isEmpty()
                    &&player.experienceLevel==xp-cost,"Real native pickup consumes item, one ingot and exact XP");
                menu.setCarried(ItemStack.EMPTY);
                completed++;
            }
            helper.assertTrue(completed==101,"Every registered finished weapon and armor piece physically repaired");
        }
        helper.succeed();
    }
}
