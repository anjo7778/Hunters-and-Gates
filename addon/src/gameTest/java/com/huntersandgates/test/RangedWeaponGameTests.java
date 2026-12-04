package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class RangedWeaponGameTests{
    private static ItemStack stack(String id){return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));}
    private static List<AbstractArrow> arrows(GameTestHelper h,ServerPlayer p){
        return h.getLevel().getEntitiesOfClass(AbstractArrow.class,p.getBoundingBox().inflate(8),a->a.getOwner()==p);
    }
    private static AbstractArrow shot(GameTestHelper h,ServerPlayer p,ItemStack weapon){
        var level=h.getLevel();var hand=InteractionHand.MAIN_HAND;
        p.setItemInHand(hand,weapon);
        p.getInventory().setItem(9,new ItemStack(Items.ARROW,2));
        int prior=weapon.getDamageValue();
        var before=arrows(h,p);
        if(weapon.getItem() instanceof BowItem bow){
            bow.releaseUsing(weapon,level,p,weapon.getUseDuration(p)-20);
        }else if(weapon.getItem() instanceof CrossbowItem crossbow){
            h.assertTrue(!CrossbowItem.isCharged(weapon),"Unloaded crossbow");
            crossbow.releaseUsing(weapon,level,p,weapon.getUseDuration(p)-CrossbowItem.getChargeDuration(weapon,p));
            h.assertTrue(CrossbowItem.isCharged(weapon)&&p.getInventory().getItem(9).getCount()==1,
                "Actual native loading consumes exactly one arrow");
            crossbow.use(level,p,hand);
            h.assertTrue(!CrossbowItem.isCharged(weapon),"Native shot empties charged projectile component");
        }else throw new IllegalArgumentException("Not a native ranged weapon");
        var created=arrows(h,p).stream().filter(a->!before.contains(a)).toList();
        h.assertTrue(created.size()==1&&p.getInventory().getItem(9).getCount()==1
            &&weapon.getDamageValue()==prior+1,"Actual native shot: one projectile, one ammo, one durability");
        return created.getFirst();
    }
    private static ItemStack paid(GameTestHelper h,ServerPlayer player,ItemStack weapon,ItemStack reagent,int amount){
        var local=new BlockPos(3,2,3);
        h.setBlock(local.below(),net.minecraft.world.level.block.Blocks.STONE);
        h.setBlock(local,net.minecraft.world.level.block.Blocks.ANVIL);
        var menu=new net.minecraft.world.inventory.AnvilMenu(1,player.getInventory(),
            net.minecraft.world.inventory.ContainerLevelAccess.create(h.getLevel(),h.absolutePos(local)));
        menu.getSlot(0).set(weapon.copy());menu.setItemName(weapon.getHoverName().getString());
        menu.getSlot(1).set(reagent.copy());
        var preview=menu.getSlot(2).getItem().copy();int cost=menu.getCost(),xp=player.experienceLevel;
        h.assertTrue(preview.is(weapon.getItem())&&cost>0&&xp>=cost,"Actual native paid ranged upgrade preview");
        menu.clicked(2,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
        h.assertTrue(ItemStack.matches(preview,menu.getCarried())&&menu.getSlot(0).getItem().isEmpty()
            &&menu.getSlot(1).getItem().getCount()==reagent.getCount()-amount
            &&player.experienceLevel==xp-cost,"Actual anvil pickup consumes exact material and XP");
        var result=menu.getCarried().copy();menu.setCarried(ItemStack.EMPTY);return result;
    }
    @GameTest(template="empty",batch="equipment_ranged",timeoutTicks=100)
    public static void nativeBowAndCrossbowShotsUsePaidProjectileBonuses(GameTestHelper h){
        try(var fixture=TestHunters.awakened(h)){
            var player=fixture.player;var pos=h.absolutePos(new BlockPos(2,2,2));
            player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);player.setYRot(0);player.setXRot(0);
            h.getLevel().addNewPlayer(player);
            try{
                h.assertTrue(RangedWeaponContent.all().size()==9,"All nine ranged registrations");
                for(var d:RangedWeaponContent.all()){
                    var item=stack("huntersgates:"+d.id());var profile=GearProfiles.find(item).orElseThrow();
                    h.assertTrue(RangedWeaponContent.isRangedWeapon(item)&&profile.weapon()&&profile.grade().equals(d.grade())
                        &&item.getMaxDamage()==d.durability()&&item.getItem().isValidRepairItem(item,stack(d.repair())),
                        "Native ranged item, grade, durability, metal repair");
                    h.assertTrue(EquipmentRunestones.Rune.PRECISION.supports(profile)
                        &&!EquipmentRunestones.Rune.FURY.supports(profile)&&!EquipmentRunestones.Rune.IMPACT.supports(profile),
                        "No misleading melee-only rune socket on a ranged weapon");
                    if(ModList.get().isLoaded("epicfight"))PresetProbe.check(h,item,d.form());
                }
                for(String id:List.of("huntersgates:adamantite_longbow","huntersgates:mithril_repeater")){
                    var weapon=stack(id);
                    var baseline=shot(h,player,new ItemStack(weapon.getItem() instanceof BowItem?Items.BOW:Items.CROSSBOW));
                    double base=baseline.getBaseDamage();baseline.discard();
                    var arrow=shot(h,player,weapon);
                    h.assertTrue(arrow.getPersistentData().getBoolean(RangedWeaponContent.APPLIED)
                        &&Math.abs(arrow.getBaseDamage()-base-RangedWeaponContent.arrowBonus(weapon))<.001,
                        "Native fired arrow contains exact ranked base-damage bonus");
                    double before=arrow.getBaseDamage();
                    ((ProjectileWeaponItem)weapon.getItem()).customArrow(arrow,new ItemStack(Items.ARROW),weapon);
                    h.assertTrue(arrow.getBaseDamage()==before,"Repeated hook cannot stack the same bonus");
                    arrow.discard();
                    player.giveExperienceLevels(100);
                    for(int i=1;i<=3;i++){
                        weapon=paid(h,player,weapon,stack("huntersgates:resonance_crystal").copyWithCount(4),i);
                        h.assertTrue(EquipmentReinforcement.level(weapon)==i,"Purchased exact reinforcement");
                    }
                    weapon=paid(h,player,weapon,stack("huntersgates:corrupted_crystal").copyWithCount(4),2);
                    h.assertTrue(EquipmentReinforcement.evolution(weapon)==1,"Purchased exact evolution");
                    weapon=paid(h,player,weapon,stack("huntersgates:precision_runestone"),1);
                    h.assertTrue(EquipmentRunestones.socket(weapon).rune()==EquipmentRunestones.Rune.PRECISION,
                        "Purchased real ranged Precision socket");
                    var upgraded=shot(h,player,weapon);
                    h.assertTrue(Math.abs(upgraded.getBaseDamage()-base-RangedWeaponContent.arrowBonus(weapon))<.001
                        &&upgraded.getBaseDamage()>before,"Paid enhancement state affects the real projectile, not a melee modifier");
                    upgraded.discard();
                    player.getInventory().setItem(9,ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.MAIN_HAND,weapon);
                    if(weapon.getItem() instanceof BowItem bow)bow.releaseUsing(weapon,h.getLevel(),player,weapon.getUseDuration(player)-20);
                    else ((CrossbowItem)weapon.getItem()).releaseUsing(weapon,h.getLevel(),player,
                        weapon.getUseDuration(player)-CrossbowItem.getChargeDuration(weapon,player));
                    h.assertTrue(arrows(h,player).isEmpty()&&!(weapon.getItem() instanceof CrossbowItem&&CrossbowItem.isCharged(weapon)),
                        "No survival projectile or loaded crossbow without ammunition");
                }
            }finally{
                arrows(h,player).forEach(AbstractArrow::discard);
            }
        }
        h.succeed();
    }
    private static final class PresetProbe{
        static void check(GameTestHelper h,ItemStack stack,String form){
            var cap=yesman.epicfight.world.capabilities.EpicFightCapabilities.getItemCapability(stack).orElseThrow();
            h.assertTrue(cap instanceof yesman.epicfight.world.capabilities.item.WeaponCapability weapon
                &&weapon.hasMatchingTag(ResourceLocation.fromNamespaceAndPath("epicfight",form)),
                "Actual loaded native ranged preset tag for "+form);
        }
    }
}
