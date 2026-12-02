package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class EquipmentReinforcementGameTests {
    private static ItemStack stack(String id){return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));}
    private static AnvilMenu menu(GameTestHelper helper,ServerPlayer player,ItemStack left,ItemStack right){
        var local=new BlockPos(3,2,3);
        helper.setBlock(local.below(),Blocks.STONE);helper.setBlock(local,Blocks.ANVIL);
        var pos=helper.absolutePos(local);
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-1.5);
        var menu=new AnvilMenu(1,player.getInventory(),ContainerLevelAccess.create(helper.getLevel(),pos));
        menu.getSlot(0).set(left.copy());menu.setItemName(left.getHoverName().getString());
        menu.getSlot(1).set(right.copy());
        return menu;
    }
    private static ItemStack crystals(int amount){var stack=new ItemStack(EquipmentContent.RESONANCE_CRYSTAL.get());stack.setCount(amount);return stack;}
    private static void checkBonus(GameTestHelper helper,ItemStack stack,int expected){
        var profile=GearProfiles.find(stack).orElseThrow();
        var modifiers=stack.getAttributeModifiers().modifiers();
        var found=modifiers.stream().filter(e->e.modifier().id().equals(EquipmentReinforcement.modifierId(profile))).toList();
        if(expected==0){
            helper.assertTrue(found.isEmpty(),"No free native reinforcement modifier");return;
        }
        var slot=profile.weapon()?EquipmentSlot.MAINHAND:((ArmorItem)stack.getItem()).getEquipmentSlot();
        double bonus=profile.weapon()?ReinforcementRules.weaponBonus(expected):ReinforcementRules.armorToughness(expected);
        helper.assertTrue(found.size()==1&&found.getFirst().attribute().equals(profile.weapon()?Attributes.ATTACK_DAMAGE:Attributes.ARMOR_TOUGHNESS)
            &&found.getFirst().slot().test(slot)&&found.getFirst().modifier().amount()==bonus,
            "Exact nonstacking native gear attribute on correct slot");
        if(profile.weapon())helper.assertTrue(!found.getFirst().slot().test(EquipmentSlot.OFFHAND),"No duplicate offhand damage");
        var baseline=new ItemStack(stack.getItem()).getAttributeModifiers().modifiers();
        helper.assertTrue(modifiers.containsAll(baseline),"Original native gear attributes retained");
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=100)
    public static void polearmsHaveBoundedNativeReachAndPaidWeaponSockets(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;
            player.giveExperienceLevels(100);
            helper.assertTrue(PolearmContent.all().size()==9,"Nine real polearm definitions");
            for(var d:PolearmContent.all()){
                var item=stack("huntersgates:"+d.id());
                var profile=GearProfiles.find(item).orElseThrow();
                helper.assertTrue(PolearmContent.isPolearm(item)&&profile.weapon()&&profile.grade().equals(d.grade())
                    &&profile.rarity().equals(d.rarity())&&item.getMaxDamage()==d.durability(),"Native polearm identity and grade");
                helper.assertTrue(item.getItem().isValidRepairItem(item,stack(d.repair()))
                    &&!item.getItem().isValidRepairItem(item,new ItemStack(Items.IRON_INGOT)),"Exact matching ingot only");
                var mods=item.getAttributeModifiers().modifiers();
                var reach=mods.stream().filter(e->e.attribute().equals(Attributes.ENTITY_INTERACTION_RANGE)).toList();
                helper.assertTrue(reach.size()==1&&reach.getFirst().modifier().id().equals(PolearmContent.REACH_ID)
                    &&reach.getFirst().modifier().amount()==PolearmContent.REACH_BONUS
                    &&reach.getFirst().slot().test(EquipmentSlot.MAINHAND)&&!reach.getFirst().slot().test(EquipmentSlot.OFFHAND),
                    "Exactly one bounded main-hand native reach modifier");
                double damage=1+mods.stream().filter(e->e.attribute().equals(Attributes.ATTACK_DAMAGE)
                    &&e.slot().test(EquipmentSlot.MAINHAND)).mapToDouble(e->e.modifier().amount()).sum();
                double speed=4+mods.stream().filter(e->e.attribute().equals(Attributes.ATTACK_SPEED)
                    &&e.slot().test(EquipmentSlot.MAINHAND)).mapToDouble(e->e.modifier().amount()).sum();
                helper.assertTrue(Math.abs(damage-d.damage())<.001&&Math.abs(speed-d.speed())<.001,
                    "Exact provisional native polearm damage and attack speed");
                if(net.neoforged.fml.ModList.get().isLoaded("epicfight"))EpicFightPresetProbe.spear(helper,item);
            }
            var weapon=stack("huntersgates:mithril_lance");
            var m=menu(helper,player,weapon,stack("huntersgates:precision_runestone"));
            var result=m.getSlot(2).getItem().copy();
            int cost=m.getCost(),xp=player.experienceLevel;
            helper.assertTrue(result.is(weapon.getItem())&&EquipmentRunestones.socket(result).rune()==EquipmentRunestones.Rune.PRECISION
                &&cost==EquipmentRunestones.BASE_XP,"Native paid polearm socket");
            m.clicked(2,0,ClickType.PICKUP,player);
            helper.assertTrue(ItemStack.matches(result,m.getCarried())&&m.getSlot(1).getItem().isEmpty()
                &&player.experienceLevel==xp-cost,"Actual rune and experience payment");
            helper.assertTrue(result.getAttributeModifiers().modifiers().stream().anyMatch(e->e.modifier().id().equals(PolearmContent.REACH_ID)
                &&e.attribute().equals(Attributes.ENTITY_INTERACTION_RANGE)&&e.modifier().amount()==PolearmContent.REACH_BONUS),
                "Native reach remains after paid socket");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=100)
    public static void katanasHaveNativeCombatProfilesAndPaidWeaponSockets(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;
            player.giveExperienceLevels(100);
            helper.assertTrue(KatanaContent.all().size()==9,"Nine real katana definitions");
            for(var d:KatanaContent.all()){
                var item=stack("huntersgates:"+d.id());
                var profile=GearProfiles.find(item).orElseThrow();
                helper.assertTrue(item.getItem() instanceof SwordItem&&KatanaContent.isKatana(item)
                    &&profile.weapon()&&profile.grade().equals(d.grade())&&profile.rarity().equals(d.rarity())
                    &&item.getMaxDamage()==d.durability(),"Native katana identity, grade and durability");
                helper.assertTrue(item.getItem().isValidRepairItem(item,stack(d.repair()))
                    &&!item.getItem().isValidRepairItem(item,new ItemStack(Items.IRON_INGOT)),
                    "Exact matching katana metal repair only");
                var mods=item.getAttributeModifiers().modifiers();
                double damage=1+mods.stream().filter(e->e.attribute().equals(Attributes.ATTACK_DAMAGE)
                    &&e.slot().test(EquipmentSlot.MAINHAND)).mapToDouble(e->e.modifier().amount()).sum();
                double speed=4+mods.stream().filter(e->e.attribute().equals(Attributes.ATTACK_SPEED)
                    &&e.slot().test(EquipmentSlot.MAINHAND)).mapToDouble(e->e.modifier().amount()).sum();
                helper.assertTrue(Math.abs(damage-d.damage())<.001&&Math.abs(speed-d.speed())<.001,
                    "Exact provisional katana attack attributes");
                if(net.neoforged.fml.ModList.get().isLoaded("epicfight"))EpicFightPresetProbe.katana(helper,item);
            }
            var weapon=stack("huntersgates:mithril_moonblade");
            var m=menu(helper,player,weapon,stack("huntersgates:precision_runestone"));
            var result=m.getSlot(2).getItem().copy();int cost=m.getCost(),xp=player.experienceLevel;
            helper.assertTrue(result.is(weapon.getItem())&&EquipmentRunestones.socket(result).rune()==EquipmentRunestones.Rune.PRECISION
                &&cost==EquipmentRunestones.BASE_XP,"Real katana accepts the native paid socket");
            m.clicked(2,0,ClickType.PICKUP,player);
            helper.assertTrue(ItemStack.matches(result,m.getCarried())&&m.getSlot(1).getItem().isEmpty()
                &&player.experienceLevel==xp-cost,"Exact rune and experience paid");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=100)
    public static void bluntWeaponsHaveBoundedNativeImpactAndPaidSockets(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;
            player.giveExperienceLevels(100);
            helper.assertTrue(BluntWeaponContent.all().size()==9,"Nine real blunt weapon definitions");
            for(var d:BluntWeaponContent.all()){
                var item=stack("huntersgates:"+d.id());
                var profile=GearProfiles.find(item).orElseThrow();
                helper.assertTrue(BluntWeaponContent.isBluntWeapon(item)&&profile.weapon()
                    &&profile.grade().equals(d.grade())&&profile.rarity().equals(d.rarity())
                    &&item.getMaxDamage()==d.durability(),"Native blunt identity, grade and durability");
                helper.assertTrue(item.getItem().isValidRepairItem(item,stack(d.repair()))
                    &&!item.getItem().isValidRepairItem(item,new ItemStack(Items.IRON_INGOT)),
                    "Exact matching metal repair only");
                var mods=item.getAttributeModifiers().modifiers();
                var impact=mods.stream().filter(e->e.modifier().id().equals(BluntWeaponContent.IMPACT_ID)).toList();
                helper.assertTrue(impact.size()==1&&impact.getFirst().attribute().equals(Attributes.ATTACK_KNOCKBACK)
                    &&impact.getFirst().slot().test(EquipmentSlot.MAINHAND)&&!impact.getFirst().slot().test(EquipmentSlot.OFFHAND)
                    &&Math.abs(impact.getFirst().modifier().amount()-d.knockback())<.001
                    &&d.knockback()<=.9,"One bounded native main-hand impact modifier");
                double damage=1+mods.stream().filter(e->e.attribute().equals(Attributes.ATTACK_DAMAGE)
                    &&e.slot().test(EquipmentSlot.MAINHAND)).mapToDouble(e->e.modifier().amount()).sum();
                double speed=4+mods.stream().filter(e->e.attribute().equals(Attributes.ATTACK_SPEED)
                    &&e.slot().test(EquipmentSlot.MAINHAND)).mapToDouble(e->e.modifier().amount()).sum();
                helper.assertTrue(Math.abs(damage-d.damage())<.001&&Math.abs(speed-d.speed())<.001,
                    "Exact provisional blunt attack attributes");
                if(net.neoforged.fml.ModList.get().isLoaded("epicfight"))EpicFightPresetProbe.blunt(helper,item,d.form());
            }
            var weapon=stack("huntersgates:mithril_warhammer");
            var m=menu(helper,player,weapon,stack("huntersgates:precision_runestone"));
            var result=m.getSlot(2).getItem().copy();int cost=m.getCost(),xp=player.experienceLevel;
            helper.assertTrue(result.is(weapon.getItem())&&EquipmentRunestones.socket(result).rune()==EquipmentRunestones.Rune.PRECISION
                &&cost==EquipmentRunestones.BASE_XP,"Real blunt weapon accepts the native paid socket");
            m.clicked(2,0,ClickType.PICKUP,player);
            helper.assertTrue(ItemStack.matches(result,m.getCarried())&&m.getSlot(1).getItem().isEmpty()
                &&player.experienceLevel==xp-cost,"Exact rune and experience paid");
            helper.assertTrue(result.getAttributeModifiers().modifiers().stream().anyMatch(e->e.modifier().id().equals(BluntWeaponContent.IMPACT_ID)),
                "Paid socket preserves native impact");
        }
        helper.succeed();
    }

    /** Optional native capability access isolated from the absent-mod class-loading path. */
    private static final class EpicFightPresetProbe{
        static void blunt(GameTestHelper helper,ItemStack item,String form){
            var cap=yesman.epicfight.world.capabilities.EpicFightCapabilities.getItemCapability(item).orElseThrow();
            String preset=form.equals("mace")?"axe":"greatsword";
            helper.assertTrue(cap instanceof yesman.epicfight.world.capabilities.item.WeaponCapability weapon
                &&weapon.hasMatchingTag(ResourceLocation.fromNamespaceAndPath("epicfight",preset))
                &&weapon.hasMatchingTag(ResourceLocation.fromNamespaceAndPath("huntersgates","blunt")),
                "Actual loaded native preset and first-party blunt tag");
        }
        static void katana(GameTestHelper helper,ItemStack item){
            var cap=yesman.epicfight.world.capabilities.EpicFightCapabilities.getItemCapability(item).orElseThrow();
            helper.assertTrue(cap.isWeaponCategory(yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories.UCHIGATANA),
                "Actual loaded Epic Fight Uchigatana category rather than the fallback sword category");
        }
        static void spear(GameTestHelper helper,ItemStack item){
            var cap=yesman.epicfight.world.capabilities.EpicFightCapabilities.getItemCapability(item).orElseThrow();
            helper.assertTrue(cap.isWeaponCategory(yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories.SPEAR),
                "Epic Fight's actual loaded spear category, not the fallback sword class");
        }
        static void axe(GameTestHelper helper,ItemStack item){
            var cap=yesman.epicfight.world.capabilities.EpicFightCapabilities.getItemCapability(item).orElseThrow();
            helper.assertTrue(cap instanceof yesman.epicfight.world.capabilities.item.WeaponCapability weapon
                &&weapon.hasMatchingTag(ResourceLocation.fromNamespaceAndPath("epicfight","axe")),
                "Epic Fight's actual loaded axe preset tag");
        }
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=100)
    public static void battleaxesHaveNativeAttributesRepairAndPaidRunes(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;
            player.giveExperienceLevels(100);
            var axeTag=net.minecraft.tags.TagKey.create(Registries.ITEM,ResourceLocation.withDefaultNamespace("axes"));
            helper.assertTrue(BattleAxeContent.all().size()==9,"Nine real axe definitions");
            for(var d:BattleAxeContent.all()){
                var item=stack("huntersgates:"+d.id());
                var profile=GearProfiles.find(item).orElseThrow();
                helper.assertTrue(item.getItem() instanceof AxeItem&&item.is(axeTag)&&BattleAxeContent.isBattleAxe(item)
                    &&profile.weapon()&&profile.grade().equals(d.grade())&&profile.rarity().equals(d.rarity())
                    &&item.getMaxDamage()==d.durability(),"Native axe identity, tag, grade and durability");
                helper.assertTrue(item.getItem().isValidRepairItem(item,stack(d.repair()))
                    &&!item.getItem().isValidRepairItem(item,new ItemStack(Items.IRON_INGOT)),"Exact real repair material");
                var modifiers=item.getAttributeModifiers().modifiers();
                double damage=1+modifiers.stream().filter(e->e.attribute().equals(Attributes.ATTACK_DAMAGE)&&e.slot().test(EquipmentSlot.MAINHAND))
                    .mapToDouble(e->e.modifier().amount()).sum();
                double speed=4+modifiers.stream().filter(e->e.attribute().equals(Attributes.ATTACK_SPEED)&&e.slot().test(EquipmentSlot.MAINHAND))
                    .mapToDouble(e->e.modifier().amount()).sum();
                helper.assertTrue(Math.abs(damage-d.damage())<.001&&Math.abs(speed-d.speed())<.001,"Exact provisional native attack attributes");
                if(net.neoforged.fml.ModList.get().isLoaded("epicfight"))EpicFightPresetProbe.axe(helper,item);
            }
            var axe=stack("huntersgates:mithril_waraxe");
            var rune=stack("huntersgates:precision_runestone");
            var m=menu(helper,player,axe,rune);
            var result=m.getSlot(2).getItem().copy();int cost=m.getCost(),xp=player.experienceLevel;
            helper.assertTrue(result.is(axe.getItem())&&EquipmentRunestones.socket(result).rune()==EquipmentRunestones.Rune.PRECISION
                &&cost==EquipmentRunestones.BASE_XP,"Real axe uses native paid weapon socket");
            m.clicked(2,0,ClickType.PICKUP,player);
            helper.assertTrue(ItemStack.matches(result,m.getCarried())&&m.getSlot(1).getItem().isEmpty()
                &&player.experienceLevel==xp-cost,"Paid axe socket consumes exact rune and XP");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=120)
    public static void actualAnvilReinforcementChargesCrystalsAndXpAndRetainsItem(GameTestHelper helper){
        var enchantment=helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.UNBREAKING);
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;
            for(String id:List.of("huntersgates:argentite_sword","huntersgates:adamantite_guardian_chestplate","huntersgates:mithril_waraxe","huntersgates:mithril_lance","huntersgates:mithril_moonblade","huntersgates:mithril_warhammer")){
                var item=stack(id);int damage=item.getMaxDamage()/2;item.setDamageValue(damage);
                item.set(DataComponents.CUSTOM_NAME,Component.literal("Persistent test item"));
                item.enchant(enchantment,1);
                CustomData.update(DataComponents.CUSTOM_DATA,item,t->t.putString("other_fixture_data","retained"));
                player.giveExperienceLevels(100);
                checkBonus(helper,item,0);
                for(int i=1;i<=3;i++){
                    var input=item.copy();var m=menu(helper,player,input,crystals(4));
                    var preview=m.getSlot(2).getItem().copy();int xp=player.experienceLevel,cost=m.getCost();
                    helper.assertTrue(EquipmentReinforcement.level(input)==i-1&&EquipmentReinforcement.level(preview)==i
                        &&preview.is(input.getItem())&&preview.getCount()==1&&cost==6*i
                        &&m.getSlot(1).getItem().getCount()==4&&player.experienceLevel==xp,
                        "Preview does not consume inputs or XP");
                    m.clicked(2,0,ClickType.PICKUP,player);
                    item=m.getCarried().copy();
                    helper.assertTrue(ItemStack.matches(item,preview)&&m.getSlot(0).getItem().isEmpty()
                        &&m.getSlot(1).getItem().getCount()==4-i&&m.getSlot(2).getItem().isEmpty()
                        &&player.experienceLevel==xp-cost,"Actual native pickup pays exact material and XP cost");
                    m.setCarried(ItemStack.EMPTY);
                    helper.assertTrue(item.getDamageValue()==damage&&item.getMaxDamage()==input.getMaxDamage()
                        &&item.getHoverName().getString().equals("Persistent test item")&&item.getEnchantmentLevel(enchantment)==1
                        &&item.get(DataComponents.CUSTOM_DATA).copyTag().getString("other_fixture_data").equals("retained"),
                        "Enhancement preserves damage, enchantments, name and unrelated custom data");
                    item=ItemStack.parse(helper.getLevel().registryAccess(),item.save(helper.getLevel().registryAccess())).orElseThrow();
                    helper.assertTrue(EquipmentReinforcement.level(item)==i,"Native serialized stack retains paid reinforcement");
                    checkBonus(helper,item,i);
                }
                var capped=menu(helper,player,item,crystals(64));
                helper.assertTrue(capped.getSlot(2).getItem().isEmpty(),"Maximum reinforcement cannot be exceeded");
                var profile=GearProfiles.find(item).orElseThrow();
                var repair=menu(helper,player,item,stack(profile.repair()));
                var repaired=repair.getSlot(2).getItem().copy();
                helper.assertTrue(!repaired.isEmpty()&&repaired.getDamageValue()<damage
                    &&EquipmentReinforcement.level(repaired)==3,"Native ordinary repair retains reinforcement");
                checkBonus(helper,repaired,3);
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=120)
    public static void paidEvolutionRetainsReinforcementAndNativeIdentity(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;
            var enchantment=helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.UNBREAKING);
            for(String id:List.of("huntersgates:argentite_sword","huntersgates:adamantite_guardian_chestplate","huntersgates:mithril_waraxe","huntersgates:mithril_lance","huntersgates:mithril_moonblade","huntersgates:mithril_warhammer")){
                var item=stack(id);
                var reagent=new ItemStack(EquipmentContent.CORRUPTED_CRYSTAL.get(),8);
                helper.assertTrue(menu(helper,player,item,reagent).getSlot(2).getItem().isEmpty(),
                    "Evolution requires existing maximum reinforcement");
                CustomData.update(DataComponents.CUSTOM_DATA,item,t->t.putInt(EquipmentReinforcement.LEVEL_KEY,3));
                var profile=GearProfiles.find(item).orElseThrow();
                item.setDamageValue(item.getMaxDamage()/2);
                int damage=item.getDamageValue();
                item.set(DataComponents.CUSTOM_NAME,Component.literal("Evolving gear"));
                item.enchant(enchantment,1);
                CustomData.update(DataComponents.CUSTOM_DATA,item,t->t.putString("unrelated","kept"));
                player.giveExperienceLevels(100);
                for(int stage=1;stage<=4;stage++){
                    int xp=player.experienceLevel;
                    var m=menu(helper,player,item,reagent);
                    var preview=m.getSlot(2).getItem().copy();
                    int cost=m.getCost();
                    helper.assertTrue(EquipmentReinforcement.evolution(item)==stage-1
                        &&EquipmentReinforcement.evolution(preview)==stage&&EquipmentReinforcement.level(preview)==3
                        &&cost==6+6*stage&&m.getSlot(1).getItem().getCount()==8&&player.experienceLevel==xp,
                        "Preview preserves previous state and charges only on pickup");
                    m.clicked(2,0,ClickType.PICKUP,player);
                    var obtained=m.getCarried().copy();
                    helper.assertTrue(ItemStack.matches(obtained,preview)&&m.getSlot(0).getItem().isEmpty()
                        &&m.getSlot(1).getItem().getCount()==8-2*stage&&player.experienceLevel==xp-cost,
                        "Native anvil consumes exact catalysts and XP");
                    m.setCarried(ItemStack.EMPTY);
                    item=ItemStack.parse(helper.getLevel().registryAccess(),obtained.save(helper.getLevel().registryAccess())).orElseThrow();
                    helper.assertTrue(item.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)))
                        &&item.getDamageValue()==damage&&item.getEnchantmentLevel(enchantment)==1
                        &&item.getHoverName().getString().equals("Evolving gear")
                        &&item.get(DataComponents.CUSTOM_DATA).copyTag().getString("unrelated").equals("kept")
                        &&EquipmentReinforcement.evolution(item)==stage,
                        "Native serialization retains exact gear identity, condition, components and evolution");
                    checkBonus(helper,item,3);
                    var mods=item.getAttributeModifiers().modifiers().stream().filter(e->e.modifier().id().equals(EquipmentReinforcement.evolutionModifierId(profile))).toList();
                    var slot=profile.weapon()?EquipmentSlot.MAINHAND:((ArmorItem)item.getItem()).getEquipmentSlot();
                    double expected=profile.weapon()?EvolutionRules.weaponBonus(stage):EvolutionRules.armorToughness(stage);
                    helper.assertTrue(mods.size()==1&&mods.getFirst().slot().test(slot)
                        &&mods.getFirst().attribute().equals(profile.weapon()?Attributes.ATTACK_DAMAGE:Attributes.ARMOR_TOUGHNESS)
                        &&mods.getFirst().modifier().amount()==expected,"One bounded evolution modifier in actual slot");
                }
                helper.assertTrue(menu(helper,player,item,reagent).getSlot(2).getItem().isEmpty(),"Transcendent equipment cannot advance");
                var repair=menu(helper,player,item,stack(profile.repair())).getSlot(2).getItem();
                helper.assertTrue(!repair.isEmpty()&&repair.getDamageValue()<damage
                    &&EquipmentReinforcement.level(repair)==3&&EquipmentReinforcement.evolution(repair)==4,
                    "Native repair retains both paid enhancement states");
            }
            var forged=stack("huntersgates:argentite_sword");
            CustomData.update(DataComponents.CUSTOM_DATA,forged,t->t.putInt(EquipmentReinforcement.EVOLUTION_KEY,4));
            helper.assertTrue(EquipmentReinforcement.evolution(forged)==-1
                &&menu(helper,player,forged,crystals(64)).getSlot(2).getItem().isEmpty(),
                "Malformed evolution cannot be legitimized by ordinary reinforcement");
            checkBonus(helper,forged,0);
            var ordinary=menu(helper,player,new ItemStack(Items.DIAMOND_SWORD),new ItemStack(EquipmentContent.CORRUPTED_CRYSTAL.get(),8));
            helper.assertTrue(ordinary.getSlot(2).getItem().isEmpty(),"Unrelated vanilla equipment cannot evolve");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=100)
    public static void invalidMaterialsLevelsAndUnpaidPickupCannotCreateEnhancement(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;var item=stack("huntersgates:mithril_sword");
            var noXp=menu(helper,player,item,crystals(1));
            int xp=player.experienceLevel;player.giveExperienceLevels(-xp);
            helper.assertTrue(noXp.getCost()==6&&!noXp.getSlot(2).getItem().isEmpty(),"Real preview available before payment");
            noXp.clicked(2,0,ClickType.PICKUP,player);
            helper.assertTrue(noXp.getCarried().isEmpty()&&!noXp.getSlot(0).getItem().isEmpty()
                &&noXp.getSlot(1).getItem().getCount()==1&&player.experienceLevel==0,"Native anvil rejects unpaid pickup");
            var malformed=item.copy();
            CustomData.update(DataComponents.CUSTOM_DATA,malformed,t->t.putInt(EquipmentReinforcement.LEVEL_KEY,999));
            helper.assertTrue(EquipmentReinforcement.level(malformed)==-1&&menu(helper,player,malformed,crystals(64)).getSlot(2).getItem().isEmpty(),"Invalid stored level fails closed");
            checkBonus(helper,malformed,0);
            var ordinary=menu(helper,player,new ItemStack(Items.DIAMOND_SWORD),crystals(64));
            helper.assertTrue(ordinary.getSlot(2).getItem().isEmpty(),"No unrelated item enhancement");
            var artifact=menu(helper,player,new ItemStack(ArtifactContent.GUARDIAN_PENDANT.get()),crystals(64));
            helper.assertTrue(artifact.getSlot(2).getItem().isEmpty(),"No finite-charge artifact enhancement");
            // Every listed item is real and type-checked, including the two endgame weapons.
            helper.assertTrue(GearProfiles.all().size()==161,"Exact finished gear catalogue");
            for(var p:GearProfiles.all())helper.assertTrue(GearProfiles.find(stack(p.id())).filter(p::equals).isPresent(),"Real registered gear metadata "+p.id());
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=120)
    public static void paidRunestonesUseNativeRecipesAndExactlyOneCompatibleSocket(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;
            var enchantment=helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.UNBREAKING);
            for(var rune:List.of(EquipmentRunestones.Rune.PRECISION,EquipmentRunestones.Rune.PROTECTION,EquipmentRunestones.Rune.SWIFTNESS)){
                String id=rune==EquipmentRunestones.Rune.PRECISION?"huntersgates:argentite_sword":
                    "huntersgates:adamantite_guardian_chestplate";
                String catalyst=rune.catalyst();
                var recipeId=ResourceLocation.parse("huntersgates:"+rune.id()+"_runestone");
                var holder=helper.getLevel().getRecipeManager().byKey(recipeId).orElseThrow();
                helper.assertTrue(holder.value() instanceof net.minecraft.world.item.crafting.CraftingRecipe,"Ordinary native runestone recipe");
                var recipe=(net.minecraft.world.item.crafting.CraftingRecipe)holder.value();
                var input=net.minecraft.world.item.crafting.CraftingInput.of(3,1,List.of(
                    stack("huntersgates:resonance_crystal"),stack(catalyst),stack("sololeveling:mana_crystal_c")));
                helper.assertTrue(recipe.matches(input,helper.getLevel()),"Exact paid recipe inputs");
                var reagent=recipe.assemble(input,helper.getLevel().registryAccess());
                helper.assertTrue(rune.isItem(reagent)&&reagent.getCount()==1,"Native crafting produces a single correct runestone");
                var gear=stack(id);
                gear.setDamageValue(gear.getMaxDamage()/2);
                int damage=gear.getDamageValue();
                gear.set(DataComponents.CUSTOM_NAME,Component.literal("Socket test"));
                gear.enchant(enchantment,1);
                CustomData.update(DataComponents.CUSTOM_DATA,gear,t->{
                    t.putInt(EquipmentReinforcement.LEVEL_KEY,3);
                    t.putInt(EquipmentReinforcement.EVOLUTION_KEY,1);
                    t.putString("unrelated","preserved");
                });
                player.giveExperienceLevels(100);
                var m=menu(helper,player,gear,reagent.copyWithCount(2));
                int xp=player.experienceLevel,cost=m.getCost();
                var preview=m.getSlot(2).getItem().copy();
                helper.assertTrue(cost==EquipmentRunestones.BASE_XP
                    &&EquipmentRunestones.socket(gear).rune()==null
                    &&EquipmentRunestones.socket(preview).rune()==rune
                    &&m.getSlot(1).getItem().getCount()==2&&player.experienceLevel==xp,"Preview is read-only");
                m.clicked(2,0,ClickType.PICKUP,player);
                var result=m.getCarried().copy();
                helper.assertTrue(ItemStack.matches(result,preview)&&m.getSlot(0).getItem().isEmpty()
                    &&m.getSlot(1).getItem().getCount()==1&&player.experienceLevel==xp-cost,"Actual anvil pickup consumes one rune and exact XP");
                m.setCarried(ItemStack.EMPTY);
                result=ItemStack.parse(helper.getLevel().registryAccess(),result.save(helper.getLevel().registryAccess())).orElseThrow();
                var profile=GearProfiles.find(result).orElseThrow();
                helper.assertTrue(EquipmentRunestones.socket(result).valid()&&EquipmentRunestones.socket(result).rune()==rune
                    &&result.getDamageValue()==damage&&result.getEnchantmentLevel(enchantment)==1
                    &&result.getHoverName().getString().equals("Socket test")
                    &&result.get(DataComponents.CUSTOM_DATA).copyTag().getString("unrelated").equals("preserved")
                    &&EquipmentReinforcement.level(result)==3&&EquipmentReinforcement.evolution(result)==1,
                    "Serialized exact gear retains all unrelated components and enhancement states");
                var mods=result.getAttributeModifiers().modifiers().stream()
                    .filter(e->e.modifier().id().equals(EquipmentRunestones.modifierId(profile))).toList();
                var attribute=rune.attribute();
                var slot=profile.weapon()?EquipmentSlot.MAINHAND:((ArmorItem)result.getItem()).getEquipmentSlot();
                helper.assertTrue(mods.size()==1&&mods.getFirst().slot().test(slot)
                    &&mods.getFirst().attribute().equals(attribute)&&mods.getFirst().modifier().amount()==rune.bonus(),
                    "Single native modifier on the correct equipment slot");
                checkBonus(helper,result,3);
                helper.assertTrue(menu(helper,player,result,reagent).getSlot(2).getItem().isEmpty(),"No second rune or free replacement");
                var repair=menu(helper,player,result,stack(profile.repair())).getSlot(2).getItem();
                helper.assertTrue(!repair.isEmpty()&&repair.getDamageValue()<damage&&EquipmentRunestones.socket(repair).rune()==rune,
                    "Native repair retains socket");
                var wrong=stack(profile.weapon()?"huntersgates:runefrost_boots":"huntersgates:argentite_sword");
                helper.assertTrue(menu(helper,player,wrong,reagent).getSlot(2).getItem().isEmpty(),"Wrong category denied");
                helper.assertTrue(menu(helper,player,new ItemStack(Items.IRON_SWORD),reagent).getSlot(2).getItem().isEmpty(),"Unreviewed gear denied");
                var malformed=gear.copy();
                CustomData.update(DataComponents.CUSTOM_DATA,malformed,t->t.putString(EquipmentRunestones.SOCKET_KEY,"unknown"));
                helper.assertTrue(!EquipmentRunestones.socket(malformed).valid()
                    &&menu(helper,player,malformed,reagent).getSlot(2).getItem().isEmpty()
                    &&menu(helper,player,malformed,new ItemStack(EquipmentContent.CORRUPTED_CRYSTAL.get(),8)).getSlot(2).getItem().isEmpty(),
                    "Unknown saved rune cannot be replaced or legitimated through evolution");
                player.giveExperienceLevels(-player.experienceLevel);
                var unpaid=menu(helper,player,gear,reagent);
                unpaid.clicked(2,0,ClickType.PICKUP,player);
                helper.assertTrue(unpaid.getCarried().isEmpty()&&!unpaid.getSlot(0).getItem().isEmpty()
                    &&unpaid.getSlot(1).getItem().getCount()==1,"No free socket without XP");
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=160)
    public static void allRankedRunestoneRecipesAndRaritySocketsPreserveActualState(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;player.giveExperienceLevels(100);
            var distinct=new HashSet<String>();
            for(var rune:EquipmentRunestones.Rune.values()){
                if(!rune.ordinary())continue;
                var recipeId=ResourceLocation.parse("huntersgates:"+rune.id()+"_runestone");
                helper.assertTrue(distinct.add(recipeId.toString()),"Unique registered rune identity");
                var recipe=(net.minecraft.world.item.crafting.CraftingRecipe)helper.getLevel().getRecipeManager().byKey(recipeId).orElseThrow().value();
                var input=net.minecraft.world.item.crafting.CraftingInput.of(3,1,List.of(
                    stack("huntersgates:resonance_crystal"),stack(rune.catalyst()),stack(rune.crystal())));
                helper.assertTrue(recipe.matches(input,helper.getLevel()),"Native paid ranked rune recipe: "+rune.id());
                var assembled=recipe.assemble(input,helper.getLevel().registryAccess());
                helper.assertTrue(rune.isItem(assembled)&&assembled.getCount()==1,"Exact registered rune output");
                helper.assertTrue(!recipe.matches(net.minecraft.world.item.crafting.CraftingInput.of(2,1,List.of(
                    stack(rune.catalyst()),stack(rune.crystal()))),helper.getLevel()),"Missing actual catalyst input denied");
                // Every actual effect and grade can now be previewed on compatible X gear.
                var candidate=java.util.List.of(stack("huntersgates:primordium_greatblade"),
                    stack("huntersgates:primordium_warden_chestplate"),stack("huntersgates:primordium_warden_boots"))
                    .stream().filter(item->rune.supports(GearProfiles.find(item).orElseThrow())).findFirst().orElseThrow();
                var paidPreview=menu(helper,player,candidate,assembled).getSlot(2).getItem();
                var gearProfile=GearProfiles.find(candidate).orElseThrow();
                helper.assertTrue(EquipmentRunestones.socket(paidPreview).runes().equals(List.of(rune)),
                    "All fifty runes have an actual compatible native socket preview: "+rune.id());
                var mods=paidPreview.getAttributeModifiers().modifiers().stream().filter(e->e.modifier().id()
                    .equals(EquipmentRunestones.modifierId(gearProfile))).toList();
                helper.assertTrue(mods.size()==1&&mods.getFirst().attribute().equals(rune.attribute())
                    &&mods.getFirst().modifier().amount()==rune.bonus(),"Actual native attribute for each of fifty rune variants");
            }
            helper.assertTrue(distinct.size()==50,"Ten effects across five real grades");
            var armor=stack("huntersgates:adamantite_guardian_chestplate");
            var profile=GearProfiles.find(armor).orElseThrow();
            helper.assertTrue(EquipmentRunestones.capacity(profile)==2,"Rare armor permits two distinct families");
            CustomData.update(DataComponents.CUSTOM_DATA,armor,tag->{tag.putString(EquipmentRunestones.SOCKET_KEY,"protection");tag.putString("unrelated","retain");});
            var legacy=EquipmentRunestones.socket(armor);
            helper.assertTrue(legacy.valid()&&legacy.runes().size()==1,"Existing single-string socket is compatible");
            var second=EquipmentRunestones.Rune.VITALITY;
            var m=menu(helper,player,armor,new ItemStack(second.item()));
            var preview=m.getSlot(2).getItem().copy();int xp=player.experienceLevel,cost=m.getCost();
            helper.assertTrue(cost==second.xp()&&EquipmentRunestones.socket(preview).runes().equals(List.of(EquipmentRunestones.Rune.PROTECTION,second))
                &&EquipmentRunestones.socket(armor).runes().size()==1,"Second preview is a copy of legacy data");
            m.clicked(2,0,ClickType.PICKUP,player);
            var paid=m.getCarried().copy();m.setCarried(ItemStack.EMPTY);
            helper.assertTrue(ItemStack.matches(paid,preview)&&player.experienceLevel==xp-cost&&m.getSlot(1).getItem().isEmpty(),"Exact real second socket payment");
            var restored=ItemStack.parse(helper.getLevel().registryAccess(),paid.save(helper.getLevel().registryAccess())).orElseThrow();
            helper.assertTrue(EquipmentRunestones.socket(restored).runes().equals(List.of(EquipmentRunestones.Rune.PROTECTION,second))
                &&restored.get(DataComponents.CUSTOM_DATA).copyTag().getString("unrelated").equals("retain"),
                "Multi-socket list and unrelated data survive native stack serialization");
            for(int i=0;i<2;i++){
                var rune=EquipmentRunestones.socket(restored).runes().get(i);
                var mods=restored.getAttributeModifiers().modifiers().stream().filter(e->e.modifier().id().equals(
                    EquipmentRunestones.modifierId(profile,rune,EquipmentRunestones.socket(restored).runes().indexOf(rune)))).toList();
                helper.assertTrue(mods.size()==1&&mods.getFirst().attribute().equals(rune.attribute())
                    &&mods.getFirst().slot().test(EquipmentSlot.CHEST)&&mods.getFirst().modifier().amount()==rune.bonus(),
                    "Each distinct modifier is native and correct-slot only");
            }
            helper.assertTrue(menu(helper,player,restored,new ItemStack(EquipmentRunestones.Rune.SWIFTNESS.item())).getSlot(2).getItem().isEmpty(),
                "Third socket on Rare gear denied");
            helper.assertTrue(menu(helper,player,armor,new ItemStack(EquipmentRunestones.Rune.PROTECTION_B.item())).getSlot(2).getItem().isEmpty(),
                "Same family cannot be stacked even with a different grade");
            helper.assertTrue(menu(helper,player,armor,new ItemStack(EquipmentRunestones.Rune.VITALITY_X.item())).getSlot(2).getItem().isEmpty(),
                "Higher-grade rune cannot bypass gear grade");
            helper.assertTrue(menu(helper,player,armor,new ItemStack(EquipmentRunestones.Rune.LEAP.item())).getSlot(2).getItem().isEmpty(),
                "Boot-only rune cannot be put on chest armor");
            var malformed=restored.copy();CustomData.update(DataComponents.CUSTOM_DATA,malformed,t->t.putString(EquipmentRunestones.SOCKET_KEY,"protection"));
            helper.assertTrue(!EquipmentRunestones.socket(malformed).valid(),"Mixed legacy and new fields fail closed");
            var sword=stack("huntersgates:primordium_greatblade");
            helper.assertTrue(EquipmentRunestones.capacity(GearProfiles.find(sword).orElseThrow())==3,"Mythical X weapon has three sockets");
            for(var rune:List.of(EquipmentRunestones.Rune.PRECISION_X,EquipmentRunestones.Rune.FURY_X,EquipmentRunestones.Rune.IMPACT_X)){
                var anvil=menu(helper,player,sword,new ItemStack(rune.item()));int old=player.experienceLevel,fee=anvil.getCost();
                helper.assertTrue(fee==rune.xp(),"Exact grade-dependent XP");
                anvil.clicked(2,0,ClickType.PICKUP,player);sword=anvil.getCarried().copy();anvil.setCarried(ItemStack.EMPTY);
                helper.assertTrue(!sword.isEmpty()&&player.experienceLevel==old-fee,"Real paid high-grade rune pickup");
            }
            helper.assertTrue(EquipmentRunestones.socket(sword).runes().size()==3,"All three distinct weapon families installed");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_enhancement",timeoutTicks=60)
    public static void exceptionalRunesHavePaidNativeSocketsAndNoCraftingRecipe(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;player.giveExperienceLevels(100);int count=0;
            for(var rune:EquipmentRunestones.Rune.values())if(!rune.ordinary()){
                count++;
                var id=ResourceLocation.parse("huntersgates:"+rune.id()+"_runestone");
                helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id).isEmpty(),"No ordinary exceptional rune recipe");
                var gear=List.of(stack("huntersgates:origin_edge"),stack("huntersgates:origin_regalia_chestplate"))
                    .stream().filter(g->rune.supports(GearProfiles.find(g).orElseThrow())).findFirst().orElseThrow();
                var m=menu(helper,player,gear,new ItemStack(rune.item()));
                var preview=m.getSlot(2).getItem().copy();int xp=player.experienceLevel,cost=m.getCost();
                helper.assertTrue(cost==rune.xp()&&EquipmentRunestones.socket(preview).rune()==rune,"Exact native exceptional rune preview");
                m.clicked(2,0,ClickType.PICKUP,player);
                var paid=m.getCarried().copy();m.setCarried(ItemStack.EMPTY);
                helper.assertTrue(ItemStack.matches(paid,preview)&&player.experienceLevel==xp-cost&&m.getSlot(1).getItem().isEmpty(),
                    "Actual rune and XP payment");
                player.giveExperienceLevels(cost);
                var profile=GearProfiles.find(gear).orElseThrow();
                var mods=paid.getAttributeModifiers().modifiers().stream()
                    .filter(e->e.modifier().id().equals(EquipmentRunestones.modifierId(profile))).toList();
                helper.assertTrue(mods.size()==1&&mods.getFirst().attribute().equals(rune.attribute())
                    &&mods.getFirst().modifier().amount()==rune.bonus(),"Exact native exceptional modifier");
                var x=profile.weapon()?stack("huntersgates:primordium_greatblade"):stack("huntersgates:primordium_warden_chestplate");
                helper.assertTrue(menu(helper,player,x,new ItemStack(rune.item())).getSlot(2).getItem().isEmpty(),"X gear cannot accept an exceptional rune");
            }
            helper.assertTrue(count==5,"Five exceptional equipment rune variants");
        }
        helper.succeed();
    }
}
