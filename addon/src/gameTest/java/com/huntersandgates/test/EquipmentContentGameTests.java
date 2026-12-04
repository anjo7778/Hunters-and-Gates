package com.huntersandgates.test;

import com.huntersandgates.equipment.EquipmentContent;
import com.huntersandgates.equipment.EquipmentRunestones;
import com.huntersandgates.equipment.EquipmentReinforcement;
import com.huntersandgates.equipment.GearProfiles;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.tournament.TournamentSuppression;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class EquipmentContentGameTests {
    @GameTest(template = "empty", batch = "equipment_content", timeoutTicks = 40)
    public static void prototypeRegistersAndRetainsNativeCrystal(GameTestHelper helper) {
        var ore = EquipmentContent.ARGENTITE_ORE.get();
        helper.assertTrue(BuiltInRegistries.BLOCK.getKey(ore).toString().equals("huntersgates:argentite_ore"),
            "Stable ore block ID");
        helper.assertTrue(EquipmentContent.ARGENTITE_ORE_ITEM.get().getBlock() == ore, "Correct block item");
        var sword = EquipmentContent.ARGENTITE_SWORD.get();
        helper.assertTrue(sword instanceof SwordItem, "Native sword class");
        helper.assertTrue(sword.getTier().getRepairIngredient().test(new ItemStack(EquipmentContent.ARGENTITE_INGOT.get())),
            "Argentite is a valid repair material");
        helper.assertTrue(!sword.getTier().getRepairIngredient().test(new ItemStack(Items.IRON_INGOT)),
            "Ordinary iron does not repair argentite");
        var dagger = EquipmentContent.ARGENTITE_DAGGER.get();
        helper.assertTrue(dagger.getTier() == sword.getTier(), "Dagger uses the same material tier");
        helper.assertTrue(dagger.getTier().getRepairIngredient().test(new ItemStack(EquipmentContent.ARGENTITE_INGOT.get())), "Dagger repairs with argentite");
        var mithril = EquipmentContent.MITHRIL_SWORD.get();
        helper.assertTrue(mithril.getTier().getUses() > sword.getTier().getUses(), "Mithril has distinct durability");
        helper.assertTrue(mithril.getTier().getRepairIngredient().test(new ItemStack(EquipmentContent.MITHRIL_INGOT.get())), "Mithril has its own repair material");
        helper.assertTrue(EquipmentContent.MITHRIL_ORE_ITEM.get().getBlock() == EquipmentContent.MITHRIL_ORE.get(), "Mithril ore block item");
        var crystal = ResourceLocation.fromNamespaceAndPath("sololeveling", "mana_crystal_c");
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(crystal), "Existing native crystal remains registered");
        for (String id : new String[]{"argentite_ingot", "argentite_ingot_blasting", "resonance_crystal", "mithril_ingot", "mithril_ingot_blasting", "flame_crystal", "frost_crystal"}) {
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(
                ResourceLocation.fromNamespaceAndPath("huntersgates", id)).isPresent(), "Missing prototype recipe: " + id);
        }
        var recipes=helper.getLevel().getRecipeManager();
        helper.assertTrue(recipes.byKey(ResourceLocation.parse("huntersgates:corrupted_crystal")).isPresent()!=
            recipes.byKey(ResourceLocation.parse("huntersgates:forgeworks/corrupted_crystal")).isPresent(),
            "Exactly one finite-trophy corrupted crystal manufacturing route");
        // Existing mandatory equipment acceptance also covers the integrated Phase 5
        // admission boundary. Query the real registered stacks, not catalogue mocks.
        int reviewed=0, artifacts=0, upperArmor=0, exceptionalGear=0, axes=0, polearms=0, katanas=0, blunt=0, ranged=0;
        for (var profile : GearProfiles.all()) {
            var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(profile.id()));
            helper.assertTrue(item!=Items.AIR, "Profile is backed by a registered item: "+profile.id());
            var stack=new ItemStack(item);
            if (!profile.reinforceable()) {
                artifacts++;
                helper.assertTrue(!TournamentSuppression.itemIssue(stack, EquipmentSlot.MAINHAND, Rank.GOD).isEmpty(),
                    "Active artifact must not be admitted as ordinary tournament equipment: "+profile.id());
                continue;
            }
            if(com.huntersandgates.equipment.RangedWeaponContent.isRangedWeapon(stack)){
                ranged++;
                helper.assertTrue(profile.weapon()&&GearProfiles.find(stack).filter(profile::equals).isPresent()
                    &&EquipmentRunestones.eligible(stack),"Exact native ranged profile and existing paid weapon sockets");
                helper.assertTrue(!TournamentSuppression.itemIssue(stack,EquipmentSlot.MAINHAND,Rank.GOD).isEmpty(),
                    "New ranged family remains excluded pending explicit combat review");
                continue;
            }
            if(com.huntersandgates.equipment.BluntWeaponContent.isBluntWeapon(stack)){
                blunt++;
                helper.assertTrue(profile.weapon()&&GearProfiles.find(stack).filter(profile::equals).isPresent()
                    &&EquipmentRunestones.eligible(stack),"Exact native blunt profile and existing paid weapon sockets");
                helper.assertTrue(!TournamentSuppression.itemIssue(stack,EquipmentSlot.MAINHAND,Rank.GOD).isEmpty(),
                    "New blunt family remains excluded pending explicit combat review");
                continue;
            }
            if(com.huntersandgates.equipment.KatanaContent.isKatana(stack)){
                katanas++;
                helper.assertTrue(profile.weapon()&&GearProfiles.find(stack).filter(profile::equals).isPresent()
                    &&EquipmentRunestones.eligible(stack),"Exact native katana profile and existing paid weapon sockets");
                helper.assertTrue(!TournamentSuppression.itemIssue(stack,EquipmentSlot.MAINHAND,Rank.GOD).isEmpty(),
                    "New katana family remains excluded pending explicit combat review");
                continue;
            }
            if(com.huntersandgates.equipment.PolearmContent.isPolearm(stack)){
                polearms++;
                helper.assertTrue(profile.weapon()&&GearProfiles.find(stack).filter(profile::equals).isPresent()
                    &&EquipmentRunestones.eligible(stack),"Exact native polearm profile and existing paid weapon sockets");
                helper.assertTrue(!TournamentSuppression.itemIssue(stack,EquipmentSlot.MAINHAND,Rank.GOD).isEmpty(),
                    "New polearm family remains excluded pending explicit combat review");
                continue;
            }
            if(com.huntersandgates.equipment.BattleAxeContent.isBattleAxe(stack)){
                axes++;
                helper.assertTrue(item instanceof net.minecraft.world.item.AxeItem&&profile.weapon()
                    &&GearProfiles.find(stack).filter(profile::equals).isPresent(),
                    "Exact real native battleaxe profile");
                helper.assertTrue(EquipmentRunestones.eligible(stack),"Native battleaxe supports the existing paid weapon sockets");
                helper.assertTrue(!TournamentSuppression.itemIssue(stack,EquipmentSlot.MAINHAND,Rank.GOD).isEmpty(),
                    "New axe family remains excluded pending explicit combat review");
                continue;
            }
            if(com.huntersandgates.equipment.ExceptionalGearContent.isExceptional(stack)){
                exceptionalGear++;
                var actualSlot=item instanceof ArmorItem armor?armor.getEquipmentSlot():EquipmentSlot.MAINHAND;
                helper.assertTrue(!TournamentSuppression.itemIssue(stack,actualSlot,Rank.GOD).isEmpty(),"Exceptional equipment stays outside tournament review");
                continue;
            }
            if(com.huntersandgates.equipment.RankedArmorContent.isRankedArmor(stack)){
                upperArmor++;
                helper.assertTrue(!TournamentSuppression.itemIssue(stack,((ArmorItem)item).getEquipmentSlot(),Rank.GOD).isEmpty(),
                    "New upper-grade armor stays excluded until explicit competition review");
                continue;
            }
            reviewed++;
            var slot=item instanceof ArmorItem armor?armor.getEquipmentSlot():EquipmentSlot.MAINHAND;
            var minimum=Rank.valueOf(profile.grade());
            String reason=TournamentSuppression.itemIssue(stack,slot,minimum);
            helper.assertTrue(reason.isEmpty(), "Reviewed native base gear allowed at grade: "+profile.id()+" "+reason);
            helper.assertTrue(!TournamentSuppression.itemIssue(stack,slot,Rank.values()[minimum.ordinal()-1]).isEmpty(),
                "Grade minimum rejects stronger equipment in lower division: "+profile.id());
            var socketed=stack.copy();
            CustomData.update(DataComponents.CUSTOM_DATA,socketed,tag->tag.putString(
                EquipmentRunestones.SOCKET_KEY,profile.weapon()?"precision":"protection"));
            helper.assertTrue(EquipmentRunestones.socket(socketed).valid()
                &&!TournamentSuppression.itemIssue(socketed,slot,Rank.GOD).isEmpty(),
                "Socketed equipment is excluded until tournament rune review: "+profile.id());
            var evolved=stack.copy();
            CustomData.update(DataComponents.CUSTOM_DATA,evolved,tag->{
                tag.putInt(EquipmentReinforcement.LEVEL_KEY,3);
                tag.putInt(EquipmentReinforcement.EVOLUTION_KEY,1);
            });
            helper.assertTrue(EquipmentReinforcement.evolution(evolved)==1
                &&!TournamentSuppression.itemIssue(evolved,slot,Rank.GOD).isEmpty(),
                "Advanced gear is excluded until explicit division balance review: "+profile.id());
            CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putInt(EquipmentReinforcement.LEVEL_KEY,999));
            helper.assertTrue(!TournamentSuppression.itemIssue(stack,slot,Rank.GOD).isEmpty(),
                "Malformed reinforcement is rejected even in highest division: "+profile.id());
        }
        helper.assertTrue(reviewed==26 && artifacts==60 && upperArmor==20 && exceptionalGear==10 && axes==9 && polearms==9 && katanas==9 && blunt==9 && ranged==9, "Explicitly review every new profile before expanding admission");
        helper.succeed();
    }
}
