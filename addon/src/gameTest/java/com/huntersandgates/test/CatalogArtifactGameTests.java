package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CatalogArtifactGameTests {
    private static CatalogArtifactContent.Definition artifact(String id){return CatalogArtifactContent.find(id).orElseThrow();}
    @GameTest(template="empty",batch="equipment_artifacts",timeoutTicks=120)
    public static void allCatalogArtifactsHaveRegisteredItemsExclusiveRecipesAndFiniteCharges(GameTestHelper helper)throws Exception{
        helper.assertTrue(CatalogArtifactContent.all().size()==55,"All actual accessory types");
        var manager=helper.getLevel().getRecipeManager();
        for(var d:CatalogArtifactContent.all()){
            var stack=new ItemStack(d.item());var p=EquipmentMarketValue.profile(stack).orElseThrow();
            helper.assertTrue(d.remaining(stack)==d.charges()&&stack.getMaxStackSize()==1
                &&p.grade().name().equals(d.grade())&&p.rarity().name().equals(d.rarity()),
                "Native item grade and exact initial finite charges");
            helper.assertTrue(!d.item().isValidRepairItem(stack,new ItemStack(Items.IRON_INGOT)),"No free charge refill");
            var id=ResourceLocation.fromNamespaceAndPath("huntersgates",d.id());
            var fallback=manager.byKey(id);
            boolean nativeRecipe=manager.byKey(ResourceLocation.fromNamespaceAndPath("huntersgates","forgeworks/"+d.id())).isPresent();
            if(d.discoveryOnly())helper.assertTrue(fallback.isEmpty()&&!nativeRecipe&&p.discoveryOnly()&&!p.unique(),"Discovery-only exceptional accessory has no recipe");
            else helper.assertTrue(fallback.isPresent()!=nativeRecipe,"One exclusive actual manufacturing path");
            if(fallback.isPresent()){
                var recipe=(CraftingRecipe)fallback.orElseThrow().value();
                var metal=NativeTwoSlotRecipeChecks.stack(helper,d.metal());
                var crystal=NativeTwoSlotRecipeChecks.stack(helper,d.crystal());
                var catalyst=NativeTwoSlotRecipeChecks.stack(helper,d.catalyst());
                var input=CraftingInput.of(2,2,List.of(metal,metal.copy(),crystal,catalyst));
                helper.assertTrue(recipe.matches(input,helper.getLevel())&&ItemStack.matches(recipe.assemble(input,helper.getLevel().registryAccess()),stack),
                    "Exact ordinary fallback recipe");
                helper.assertTrue(!recipe.matches(CraftingInput.of(3,1,List.of(metal,crystal,catalyst)),helper.getLevel()),"Missing metal denies crafting");
            }
            var paid=d.spent(stack);
            var saved=ItemStack.parse(helper.getLevel().registryAccess(),paid.save(helper.getLevel().registryAccess())).orElseThrow();
            helper.assertTrue(d.remaining(saved)==d.charges()-1&&d.remaining(stack)==d.charges(),"Copy-only paid state persists");
            CustomData.update(DataComponents.CUSTOM_DATA,saved,t->t.putInt(CatalogArtifactContent.SPENT,d.charges()-1));
            helper.assertTrue(d.spent(saved).isEmpty(),"Final charge consumes item");
            CustomData.update(DataComponents.CUSTOM_DATA,saved,t->t.putString(CatalogArtifactContent.SPENT,"invalid"));
            helper.assertTrue(d.remaining(saved)==0,"Malformed charge state fails closed");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_artifacts",timeoutTicks=60)
    public static void catalogEffectsPayActualChargesAndShareCooldownBetweenDifferentGrades(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper);var other=TestHunters.awakened(helper);var civilian=TestHunters.unawakened(helper)){
            var player=actor.player;var hand=InteractionHand.MAIN_HAND;var off=InteractionHand.OFF_HAND;
            var wind=artifact("windstep_ring");var gale=artifact("gale_strider_ring");
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
            player.setItemInHand(hand,new ItemStack(wind.item()));
            var initial=player.getMainHandItem().copy();
            var failed=new ArtifactActivation.Access(){
                public ItemStack read(){return initial.copy();}
                public boolean replace(ItemStack a,ItemStack b){return false;}
            };
            helper.assertTrue(ArtifactActivation.activate(player,wind,failed)==ArtifactActivation.Result.SLOT_CHANGED
                &&!player.hasEffect(MobEffects.MOVEMENT_SPEED)&&ArtifactCooldowns.remaining(player,wind.key())==0,
                "Failed payment cannot grant effect");
            wind.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED)&&player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration()==wind.effect().ticks()
                &&wind.remaining(player.getMainHandItem())==wind.charges()-1&&ArtifactCooldowns.remaining(player,wind.key())==wind.cooldown(),
                "Real finite native status and one exact charge");
            player.removeEffect(MobEffects.MOVEMENT_SPEED);player.getCooldowns().removeCooldown(wind.item());
            player.setItemInHand(off,new ItemStack(gale.item()));gale.item().use(helper.getLevel(),player,off);
            helper.assertTrue(!player.hasEffect(MobEffects.MOVEMENT_SPEED)&&gale.remaining(player.getOffhandItem())==gale.charges()
                &&gale.key().equals(wind.key()),"Higher-grade variant cannot bypass shared persisted deadline");
            var heal=artifact("mercy_pendant");player.setHealth(player.getMaxHealth());
            player.setItemInHand(hand,new ItemStack(heal.item()));heal.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(heal.remaining(player.getMainHandItem())==heal.charges()&&ArtifactCooldowns.remaining(player,heal.key())==0,
                "Full health no payment");
            player.setHealth(Math.max(1,player.getMaxHealth()-6));float before=player.getHealth();
            heal.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(Math.abs(player.getHealth()-Math.min(player.getMaxHealth(),before+4))<1e-6
                &&heal.remaining(player.getMainHandItem())==heal.charges()-1,"Native bounded paid heal");
            var clarity=artifact("clarity_pendant");
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,100,0));
            player.setItemInHand(hand,new ItemStack(clarity.item()));clarity.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(!player.hasEffect(MobEffects.WEAKNESS)&&clarity.remaining(player.getMainHandItem())==clarity.charges()-1,
                "Actual native detrimental effect removed after payment");
            var thaw=artifact("winterheart_ward");other.player.setTicksFrozen(100);
            other.player.setItemInHand(hand,new ItemStack(thaw.item()));thaw.item().use(helper.getLevel(),other.player,hand);
            helper.assertTrue(other.player.getTicksFrozen()==0&&thaw.remaining(other.player.getMainHandItem())==thaw.charges()-1,
                "Actual frozen tick state changes");
            var sight=artifact("nightglass_charm");
            player.removeEffect(MobEffects.NIGHT_VISION);
            player.setItemInHand(hand,new ItemStack(sight.item()));
            sight.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION)
                &&sight.remaining(player.getMainHandItem())==sight.charges()-1,
                "Real paid native night vision");
            var citadel=artifact("citadel_ring");
            other.player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            other.player.setItemInHand(hand,new ItemStack(citadel.item()));
            citadel.item().use(helper.getLevel(),other.player,hand);
            helper.assertTrue(other.player.hasEffect(MobEffects.DAMAGE_RESISTANCE)
                &&other.player.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier()==1
                &&citadel.remaining(other.player.getMainHandItem())==citadel.charges()-1,
                "Real paid native Resistance II");
            other.player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            var bastion=artifact("bastion_ring");
            other.player.setItemInHand(off,new ItemStack(bastion.item()));
            bastion.item().use(helper.getLevel(),other.player,off);
            helper.assertTrue(!other.player.hasEffect(MobEffects.DAMAGE_RESISTANCE)
                &&bastion.remaining(other.player.getOffhandItem())==bastion.charges(),
                "A different grade of defense artifact cannot bypass the family deadline");
            var spring=artifact("springheel_ring");
            player.removeEffect(MobEffects.JUMP);
            player.setItemInHand(hand,new ItemStack(spring.item()));
            spring.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(player.hasEffect(MobEffects.JUMP)
                &&spring.remaining(player.getMainHandItem())==spring.charges()-1,
                "Real paid native jump boost");
            var valor=artifact("warheart_band");
            player.removeEffect(MobEffects.DAMAGE_BOOST);
            player.setItemInHand(hand,new ItemStack(valor.item()));
            valor.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(player.hasEffect(MobEffects.DAMAGE_BOOST)
                &&player.getEffect(MobEffects.DAMAGE_BOOST).getAmplifier()==1
                &&valor.remaining(player.getMainHandItem())==valor.charges()-1,
                "Real paid native Strength II");
            var fire=artifact("cinderbreak_seal");
            player.clearFire();
            player.setItemInHand(hand,new ItemStack(fire.item()));
            fire.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(fire.remaining(player.getMainHandItem())==fire.charges()
                &&ArtifactCooldowns.remaining(player,fire.key())==0,"No fire means no charge spent");
            player.setRemainingFireTicks(100);
            fire.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(player.getRemainingFireTicks()==20
                &&fire.remaining(player.getMainHandItem())==fire.charges()-1,
                "Exactly 80 actual remaining burn ticks removed after debit");
            var ash=artifact("ashen_refuge");
            player.setItemInHand(off,new ItemStack(ash.item()));
            ash.item().use(helper.getLevel(),player,off);
            helper.assertTrue(player.getRemainingFireTicks()==20
                &&ash.remaining(player.getOffhandItem())==ash.charges(),
                "Switching fire-reduction variants does not bypass shared deadline");
            player.clearFire();
            var breath=artifact("breathstone");
            player.setAirSupply(player.getMaxAirSupply());
            player.setItemInHand(hand,new ItemStack(breath.item()));
            breath.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(breath.remaining(player.getMainHandItem())==breath.charges()
                &&ArtifactCooldowns.remaining(player,breath.key())==0,"Full air supply means no charge spent");
            int maximum=player.getMaxAirSupply();
            player.setAirSupply(maximum-100);
            breath.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(player.getAirSupply()==maximum-40
                &&breath.remaining(player.getMainHandItem())==breath.charges()-1,
                "Actual missing native air ticks restored, not a second air pool");
            var lung=artifact("abyssal_lung");
            other.player.setAirSupply(other.player.getMaxAirSupply()-10);
            other.player.setItemInHand(hand,new ItemStack(lung.item()));
            lung.item().use(helper.getLevel(),other.player,hand);
            helper.assertTrue(other.player.getAirSupply()==other.player.getMaxAirSupply()
                &&lung.remaining(other.player.getMainHandItem())==lung.charges()-1,
                "Air restoration capped at actual native maximum");
            exerciseTargetedArtifacts(helper,player);
            civilian.player.setItemInHand(hand,new ItemStack(wind.item()));wind.item().use(helper.getLevel(),civilian.player,hand);
            helper.assertTrue(!civilian.player.hasEffect(MobEffects.MOVEMENT_SPEED)&&wind.remaining(civilian.player.getMainHandItem())==wind.charges(),
                "Unawakened actor cannot spend or benefit");
        }
        helper.succeed();
    }
    private static void exerciseTargetedArtifacts(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player){
        var origin=helper.absolutePos(new BlockPos(3,2,1));
        player.setPos(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
        player.setYRot(0);player.setXRot(0);
        var hand=InteractionHand.MAIN_HAND;
        var foe=helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE,new BlockPos(3,2,4));
        foe.setNoAi(true);
        var wolf=helper.spawn(net.minecraft.world.entity.EntityType.WOLF,new BlockPos(2,2,2));
        wolf.setNoAi(true);wolf.setOwnerUUID(player.getUUID());
        try{
            var mark=artifact("hunters_mark");
            player.setItemInHand(hand,new ItemStack(mark.item()));
            helper.assertTrue(com.huntersandgates.platform.PowerTargets.aimed(player,8)==foe,"Actual aimed hostile selected by native targeting");
            mark.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(foe.hasEffect(MobEffects.GLOWING)&&!wolf.hasEffect(MobEffects.GLOWING)
                &&mark.remaining(player.getMainHandItem())==mark.charges()-1,"Paid native enemy marking excludes allied pet");
            var slow=artifact("gravitic_binding");
            player.setItemInHand(hand,new ItemStack(slow.item()));
            slow.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                &&foe.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier()==1
                &&slow.remaining(player.getMainHandItem())==slow.charges()-1,"Paid hostile slowing");
            var heal=artifact("field_medic_charm");
            wolf.setHealth(wolf.getMaxHealth());player.setItemInHand(hand,new ItemStack(heal.item()));
            helper.assertTrue(com.huntersandgates.platform.PowerTargets.ally(player,wolf),"Native owner alliance");
            wolf.setHealth(Math.max(1,wolf.getMaxHealth()-6));float before=wolf.getHealth();
            float ownerBefore=player.getHealth();
            heal.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(Math.abs(wolf.getHealth()-Math.min(wolf.getMaxHealth(),before+4))<1e-6
                &&player.getHealth()==ownerBefore&&heal.remaining(player.getMainHandItem())==heal.charges()-1,
                "Paid ally heal affects wounded pet, not owner");
            var purity=artifact("purity_seal");
            wolf.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,100,0));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,100,0));
            player.setItemInHand(hand,new ItemStack(purity.item()));
            purity.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(!wolf.hasEffect(MobEffects.WEAKNESS)&&player.hasEffect(MobEffects.WEAKNESS)
                &&purity.remaining(player.getMainHandItem())==purity.charges()-1,
                "Paid ally cleanse preserves owner's separate effect");
            player.removeEffect(MobEffects.WEAKNESS);
            var scout=artifact("scouts_beacon");
            wolf.removeEffect(MobEffects.MOVEMENT_SPEED);
            player.setItemInHand(hand,new ItemStack(scout.item()));
            scout.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(wolf.hasEffect(MobEffects.MOVEMENT_SPEED)
                &&scout.remaining(player.getMainHandItem())==scout.charges()-1
                &&!foe.hasEffect(MobEffects.MOVEMENT_SPEED),"Paid speed applies only to visible native ally");
            var shield=artifact("bulwark_emblem");
            wolf.removeEffect(MobEffects.ABSORPTION);wolf.setAbsorptionAmount(0);
            player.setItemInHand(hand,new ItemStack(shield.item()));
            shield.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(wolf.hasEffect(MobEffects.ABSORPTION)
                &&wolf.getEffect(MobEffects.ABSORPTION).getAmplifier()==1
                &&shield.remaining(player.getMainHandItem())==shield.charges()-1,
                "Paid absorption uses the real native ally effect");
            var lesser=artifact("iron_covenant");
            player.setItemInHand(hand,new ItemStack(lesser.item()));
            lesser.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(lesser.remaining(player.getMainHandItem())==lesser.charges()
                &&wolf.getEffect(MobEffects.ABSORPTION).getAmplifier()==1,"Existing ally shield is not replaced");
            var frost=artifact("frostbind_sigil");
            foe.setTicksFrozen(0);player.setItemInHand(hand,new ItemStack(frost.item()));
            frost.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(foe.getTicksFrozen()==Math.min(60,foe.getTicksRequiredToFreeze())
                &&wolf.getTicksFrozen()==0&&frost.remaining(player.getMainHandItem())==frost.charges()-1,
                "Paid freezing affects only the valid hostile's actual frozen ticks");
            var ember=artifact("dragonfire_signet");
            foe.clearFire();player.setItemInHand(hand,new ItemStack(ember.item()));
            ember.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(foe.getRemainingFireTicks()==120&&wolf.getRemainingFireTicks()<=0
                &&ember.remaining(player.getMainHandItem())==ember.charges()-1,
                "Paid native ignition excludes ally");
            var lesserFire=artifact("emberfang_seal");
            player.setItemInHand(hand,new ItemStack(lesserFire.item()));
            lesserFire.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(foe.getRemainingFireTicks()==120
                &&lesserFire.remaining(player.getMainHandItem())==lesserFire.charges(),
                "Shorter ignition does not replace a longer native duration");
        }finally{wolf.discard();foe.discard();}
    }
    @GameTest(template="empty",batch="equipment_artifacts",timeoutTicks=60)
    public static void dimensionalRingRejectsWallAndConsumesOnlyOnSupportedNativeMovement(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper)){
            var player=actor.player;var ring=artifact("dimensional_ring");
            for(int x=0;x<=6;x++)for(int z=0;z<=6;z++)helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            var start=helper.absolutePos(new BlockPos(3,2,1));
            player.setPos(start.getX()+.5,start.getY(),start.getZ()+.5);player.setYRot(0);player.setXRot(0);
            var hand=InteractionHand.MAIN_HAND;player.setItemInHand(hand,new ItemStack(ring.item()));
            helper.setBlock(new BlockPos(3,2,3),Blocks.STONE);
            helper.assertTrue(CatalogArtifactEffects.destination(player,4).isEmpty(),"Swept-body path sees actual solid wall");
            ring.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(ring.remaining(player.getMainHandItem())==ring.charges()&&ArtifactCooldowns.remaining(player,ring.key())==0,
                "Blocked movement spends nothing");
            helper.setBlock(new BlockPos(3,2,3),Blocks.AIR);
            helper.assertTrue(CatalogArtifactEffects.destination(player,4).isPresent(),"Loaded supported destination available");
            ring.item().use(helper.getLevel(),player,hand);
            helper.assertTrue(Math.abs(player.getZ()-(start.getZ()+4.5))<.1&&ring.remaining(player.getMainHandItem())==ring.charges()-1
                &&ArtifactCooldowns.remaining(player,ring.key())==ring.cooldown(),"Actual native player movement and exact charge");
        }
        helper.succeed();
    }
}
