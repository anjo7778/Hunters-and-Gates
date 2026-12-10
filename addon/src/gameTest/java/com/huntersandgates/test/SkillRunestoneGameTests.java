package com.huntersandgates.test;

import com.huntersandgates.equipment.SkillRunestoneContent;
import com.huntersandgates.integration.NativeHunterAccess;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.SkillListHelper;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SkillRunestoneGameTests{
    private static ItemStack stack(String id){return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));}
    @GameTest(template="empty",batch="equipment_techniques",timeoutTicks=180)
    public static void everyOrdinaryRunestoneHasNativeRecipeRegistryAndPaidLearning(GameTestHelper helper){
        var all=SkillRunestoneContent.ordinary();
        helper.assertTrue(all.size()==100&&all.stream().map(SkillRunestoneContent.Definition::family).distinct().count()==20,"Twenty ordinary techniques at five distinct grades");
        var seen=new HashSet<String>();
        for(var family:all.stream().map(SkillRunestoneContent.Definition::family).distinct().toList()){
            try(var fixture=TestHunters.awakened(helper)){
                var player=fixture.player;
                prepareNativeClass(helper,player,family);
                var variants=all.stream().filter(d->d.family()==family).toList();
                var top=variants.getLast();
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SkillRunestoneContent.item(top)));
                helper.assertTrue(!SkillRunestoneContent.learn(player,InteractionHand.MAIN_HAND,top)
                    &&player.getMainHandItem().is(SkillRunestoneContent.item(top)),"Advanced grade requires preceding native learned grades");
                for(var d:variants){
                    helper.assertTrue(seen.add(d.name())&&HunterAbilityRegistry.isContributed(d.name()),"Actual native registry technique");
                    var recipe=(CraftingRecipe)helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("huntersgates",d.itemId())).orElseThrow().value();
                    var input=CraftingInput.of(2,2,List.of(stack("huntersgates:resonance_crystal"),stack(d.crystal()),
                        stack("minecraft:paper"),stack(d.catalyst())));
                    helper.assertTrue(recipe.matches(input,helper.getLevel()),"Actual native crafting inputs "+d.itemId());
                    var rune=recipe.assemble(input,helper.getLevel().registryAccess());
                    helper.assertTrue(rune.is(SkillRunestoneContent.item(d))&&rune.getCount()==1,"Exact native skill rune output");
                    player.setItemInHand(InteractionHand.MAIN_HAND,rune.copyWithCount(2));
                    rune.getItem().use(helper.getLevel(),player,InteractionHand.MAIN_HAND);
                    helper.assertTrue(NativeHunterAccess.hasLearned(player,d.name())&&player.getMainHandItem().getCount()==1
                        &&SkillListHelper.skills(player).stream().filter(d.name()::equals).count()==1,
                        "Actual native list learns once and charges one physical rune");
                    helper.assertTrue(!SkillRunestoneContent.learn(player,InteractionHand.MAIN_HAND,d)&&player.getMainHandItem().getCount()==1,
                        "Duplicate native learning consumes nothing");
                    helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player),"Learning ordinary techniques grants no System");
                }
            }
        }
        try(var civilian=TestHunters.unawakened(helper)){
            var d=all.getFirst();civilian.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SkillRunestoneContent.item(d)));
            helper.assertTrue(!SkillRunestoneContent.learn(civilian.player,InteractionHand.MAIN_HAND,d)
                &&civilian.player.getMainHandItem().getCount()==1&&!NativeHunterAccess.hasLearned(civilian.player,d.name()),
                "No ordinary technique before native awakening");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch="equipment_techniques",timeoutTicks=60)
    public static void learnedTechniqueUsesNativeManaAndSharedCooldownAcrossGrades(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            var c=SkillRunestoneContent.find("technique_fleet_step_c").orElseThrow();
            prepareNativeClass(helper,player,c.family());
            var b=SkillRunestoneContent.find("technique_fleet_step_b").orElseThrow();
            for(var d:List.of(c,b)){
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SkillRunestoneContent.item(d)));
                helper.assertTrue(SkillRunestoneContent.learn(player,InteractionHand.MAIN_HAND,d),"Actual paid native learning");
            }
            fixture.state().MP=HunterMana.maximum(player);
            double before=HunterMana.current(player);int cost=HunterMana.cost(player,c.cost());
            helper.assertTrue(cost>0&&before>=cost,"Actual nonzero native survival mana cost");
            HunterAbilityRegistry.cast(player,c.name());
            helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED)&&player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration()==c.duration()
                &&Math.abs(HunterMana.current(player)-(before-cost))<1e-6
                &&AbilityCooldowns.isOnCooldown(player,"huntersgates",c.familyKey()),"Native cast applies real status and exactly one mana charge");
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
            before=HunterMana.current(player);
            HunterAbilityRegistry.cast(player,b.name());
            helper.assertTrue(!player.hasEffect(MobEffects.MOVEMENT_SPEED)&&HunterMana.current(player)==before,
                "Other grade cannot bypass shared native cooldown");
            AbilityCooldowns.clear(player,"huntersgates",c.familyKey());
            AbilityCooldowns.clear(player,"huntersgates",b.id());
            fixture.state().MP=HunterMana.maximum(player);
            before=HunterMana.current(player);cost=HunterMana.cost(player,b.cost());
            HunterAbilityRegistry.cast(player,b.name());
            helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED)&&player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration()==b.duration()
                &&Math.abs(HunterMana.current(player)-(before-cost))<1e-6,"Advanced variant applies its actual duration and native cost");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_techniques",timeoutTicks=100)
    public static void exceptionalSkillsRequirePaidPrerequisiteChainAndHaveNoRecipe(GameTestHelper helper){
        var exceptional=SkillRunestoneContent.all().stream().filter(d->!d.ordinary()).toList();
        helper.assertTrue(exceptional.size()==10,"Ten discovery-only exceptional technique variants");
        for(var family:exceptional.stream().map(SkillRunestoneContent.Definition::family).distinct().toList()){
            try(var fixture=TestHunters.awakened(helper)){
                var player=fixture.player;
                prepareNativeClass(helper,player,family);
                var variants=exceptional.stream().filter(d->d.family()==family).toList();
                var omega=variants.getFirst();
                var base=SkillRunestoneContent.find(omega.previous()).orElseThrow();
                helper.assertTrue(SkillRunestoneContent.requiredRole(base.family()).isEmpty()
                                ||SkillRunestoneContent.requiredRole(base.family()).equals(SkillRunestoneContent.requiredRole(family)),
                        "Exceptional technique prerequisite must be learnable by its native class: "+omega.id());
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SkillRunestoneContent.item(omega)));
                helper.assertTrue(!SkillRunestoneContent.learn(player,InteractionHand.MAIN_HAND,omega)
                    &&player.getMainHandItem().getCount()==1,"Missing ordinary prerequisite chain denies exceptional learning");
                for(var d:SkillRunestoneContent.ordinary().stream().filter(d->d.family()==base.family()).toList()){
                    player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SkillRunestoneContent.item(d)));
                    helper.assertTrue(SkillRunestoneContent.learn(player,InteractionHand.MAIN_HAND,d),"Actual paid native prerequisite chain: "+d.id());
                }
                for(var d:variants){
                    helper.assertTrue(HunterAbilityRegistry.isContributed(d.name())&&helper.getLevel().getRecipeManager()
                        .byKey(ResourceLocation.fromNamespaceAndPath("huntersgates",d.itemId())).isEmpty(),"Registered native technique without ordinary recipe");
                    player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SkillRunestoneContent.item(d)));
                    helper.assertTrue(SkillRunestoneContent.learn(player,InteractionHand.MAIN_HAND,d)&&player.getMainHandItem().isEmpty()
                        &&NativeHunterAccess.hasLearned(player,d.name())&&!NativeHunterAccess.isSystemPlayer(player),
                        "Actual rune payment and native learned state without System grant");
                }
            }
        }
        helper.succeed();
    }

    /** Native class assignment is explicit disposable fixture setup; all rune learning/casts remain real and paid. */
    private static void prepareNativeClass(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,
            SkillRunestoneContent.Family family){
        var role=SkillRunestoneContent.requiredRole(family);
        if(role.isPresent()){
            var nativeClass=net.solocraft.api.hunter.HunterClassRegistry.byId(
                    ResourceLocation.parse(role.get().nativeId())).orElseThrow();
            helper.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(player,nativeClass),
                    "The actual native registry assigns the required class in fixture setup");
        }
        helper.assertTrue(!player.hasData(com.huntersandgates.power.PowerProfiles.FAMILY)
                        &&!NativeHunterAccess.isSystemPlayer(player),
                "Class setup creates neither independent family selection nor native System eligibility");
    }
}
