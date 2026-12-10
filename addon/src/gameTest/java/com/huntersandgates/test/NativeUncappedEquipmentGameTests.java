package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedStatChannels;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.solocraft.api.HunterMana;
import net.solocraft.api.HunterStats;
import net.solocraft.init.SololevelingModItems;
import net.solocraft.init.SololevelingModMobEffects;
import net.solocraft.procedures.StrengthUpdateProcedure;
import net.solocraft.util.ManaRules;
import net.solocraft.util.PlayerVitalSync;
import net.solocraft.util.TemporaryStatBonusManager;

/** Actual installed native item/effect/accessory components; not earned item or trial proof. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeUncappedEquipmentGameTests {
    private static void close(GameTestHelper h,double actual,double expected,String label) {
        h.assertTrue(Double.isFinite(actual)&&Math.abs(actual-expected)<1e-6*Math.max(1,Math.abs(expected)),label+": "+actual+" expected "+expected);
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionNativeEquipmentAndEffectsRemainNativeAtAllCheckpoints(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            var p=f.player;var s=f.state();
            for(int level:new int[]{10,50,100,250,1000,10000,100000,1000000}) {
                s.Strength=level;s.Intelligence=level;s.Speed=level;
                p.addEffect(new MobEffectInstance(SololevelingModMobEffects.PHYSICAL_BUFF,200));
                p.addEffect(new MobEffectInstance(SololevelingModMobEffects.HASTE_BUFF,200));
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SololevelingModItems.DEMON_KINGS_DAGGER.get()));
                p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(SololevelingModItems.DEMON_KINGS_DAGGER.get()));
                double strength=level+30+20+Math.floor(level*.2);
                close(h,HunterStats.strength(p),strength,"Two as One and Physical Buff resolve once at "+level);
                close(h,HunterStats.agility(p),level+30,"Haste remains a native temporary contribution at "+level);
                StrengthUpdateProcedure.execute(h.getLevel(),p);
                close(h,p.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue(),UncappedStatChannels.physicalBase(strength),"Project the complete physical snapshot once at "+level);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SololevelingModItems.KAMISH_WRATH.get()));
                p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(SololevelingModItems.KAMISH_WRATH_2.get()));
                close(h,HunterStats.strength(p),level+30+2*(20+2*Math.floor(level*.1)),"Each Kamish fang uses permanent STR/INT without recursive amplification");
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SololevelingModItems.DEMON_KINGS_LONG_SWORD.get()));
                p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(SololevelingModItems.ORB_OF_AVARICE.get()));
                double intelligence=level+2*(10+Math.floor(level*.1));
                close(h,HunterStats.intelligence(p),intelligence,"Separate native percentage sources resolve from permanent INT");
                close(h,ManaRules.costBasis(p),UncappedStatChannels.manaBasis(intelligence),"Project the combined intelligence snapshot once");
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SololevelingModItems.STORM_GRIAMORE.get()));
                p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(SololevelingModItems.STORM_GRIAMORE.get()));
                close(h,HunterStats.intelligence(p),level+10+Math.floor(level*.1),"One named native source is not duplicated by identical held copies");
                p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
                p.removeEffect(SololevelingModMobEffects.PHYSICAL_BUFF);p.removeEffect(SololevelingModMobEffects.HASTE_BUFF);
                close(h,HunterStats.strength(p),level,"Removing native effects and equipment leaves no projected residue");
                close(h,HunterStats.intelligence(p),level,"Unequipping restores the native resolved snapshot");
                h.assertTrue(s.Strength==level&&s.Speed==level&&s.Intelligence==level,"No permanent point rewrite");
            }
        } finally {NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionNativeAttributeModifiersAndEnchantmentRemainSeparate(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            var p=f.player;var s=f.state();s.Strength=10_000;s.Vitality=10_000;s.Intelligence=10_000;s.MP=123;
            var id=ResourceLocation.fromNamespaceAndPath("huntersgates","progression_compat_fixture");
            var attack=p.getAttribute(Attributes.ATTACK_DAMAGE);var health=p.getAttribute(Attributes.MAX_HEALTH);
            attack.addTransientModifier(new AttributeModifier(id,17,AttributeModifier.Operation.ADD_VALUE));
            health.addTransientModifier(new AttributeModifier(id,25,AttributeModifier.Operation.ADD_VALUE));
            try {
                StrengthUpdateProcedure.execute(h.getLevel(),p);PlayerVitalSync.applyDerivedAttributes(p);
                close(h,attack.getValue(),UncappedStatChannels.physicalBase(10_000)+17,"External native attack attribute modifier is not softened or duplicated");
                close(h,health.getValue(),UncappedStatChannels.healthBase(10_000)+25,"External health modifier remains separate from raw vitality");
                var weapon=new ItemStack(SololevelingModItems.DEMON_KINGS_LONG_SWORD.get());
                var sharpness=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
                weapon.enchant(sharpness,3);
                p.setItemInHand(InteractionHand.MAIN_HAND,weapon);
                double resolved=HunterStats.intelligence(p);
                close(h,ManaRules.costBasis(p),UncappedStatChannels.manaBasis(resolved),"Enchanted native gear uses its original single Intelligence contribution");
                var restored=ItemStack.parse(h.getLevel().registryAccess(),weapon.save(h.getLevel().registryAccess())).orElseThrow();
                h.assertTrue(ItemStack.matches(weapon,restored),"Native item serialization retains enchantments and equipment identity");
                p.setItemInHand(InteractionHand.MAIN_HAND,restored);PlayerVitalSync.refreshClientState(p);
                close(h,HunterStats.intelligence(p),resolved,"Serialized native gear cannot acquire a duplicate temporary contribution");
                h.assertTrue(s.MP==123&&s.Strength==10_000&&s.Vitality==10_000&&s.Intelligence==10_000,"Refresh and gear round-trip grant no MP or points");
            } finally {attack.removeModifier(id);health.removeModifier(id);}
        } finally {NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionNativeCuriosPaysRealChargeWithoutCreatingRegeneration(GameTestHelper h) throws Exception {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            var p=f.player;var s=f.state();s.Intelligence=10_000;
            if(!ModList.get().isLoaded("curios")) {
                h.assertTrue(CuriosArtifactAccess.activate(p,ArtifactActivation.Kind.MANA_HEART)==ArtifactActivation.Result.UNAVAILABLE,"Absent optional accessory API cannot spend or grant mana");
            } else {
                var api=Class.forName("top.theillusivec4.curios.api.CuriosApi");
                var inventory=(Optional<?>)api.getMethod("getCuriosInventory",LivingEntity.class).invoke(null,p);
                h.assertTrue(inventory.isPresent(),"Actual installed Curios capability is attached");
                var type=Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
                var slot=(Optional<?>)type.getMethod("getStacksHandler",String.class).invoke(inventory.get(),"necklace");
                h.assertTrue(slot.isPresent(),"Actual native necklace slot exists");
                var slotType=Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
                var stacks=(IItemHandlerModifiable)slotType.getMethod("getStacks").invoke(slot.get());
                h.assertTrue(stacks.getSlots()>0,"Actual necklace has an active stack slot");
                var original=stacks.getStackInSlot(0).copy();
                try {
                    stacks.setStackInSlot(0,new ItemStack(ArtifactContent.MANA_HEART.get()));
                    double maximum=HunterMana.maximum(p);s.MP=maximum/2;double before=s.MP;
                    double expected=ManaHeartItem.gain(before,maximum);
                    h.assertTrue(CuriosArtifactAccess.activate(p,ArtifactActivation.Kind.MANA_HEART)==ArtifactActivation.Result.ACTIVATED,"Installed accessory adapter performs a paid native activation");
                    close(h,s.MP,before+expected,"Accessory restores only its finite paid amount to the original MP owner");
                    h.assertTrue(ManaHeartItem.remaining(stacks.getStackInSlot(0))==4,"Exactly one real accessory charge is consumed");
                    double paid=s.MP;
                    CuriosArtifactAccess.activate(p,ArtifactActivation.Kind.MANA_HEART);
                    h.assertTrue(s.MP==paid&&ManaHeartItem.remaining(stacks.getStackInSlot(0))==4,"Persisted item cooldown prevents duplicate accessory payments");
                    close(h,ManaRules.costBasis(p),UncappedStatChannels.manaBasis(10_000),"Accessory restoration does not add output Intelligence or a passive regeneration source");
                } finally {stacks.setStackInSlot(0,original);}
            }
        } finally {NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sharedProgressionNativeMalformedEquippedStatsCannotThrowBeforeAdmission(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            var p=f.player;var s=f.state();s.Intelligence=Double.NaN;s.Strength=Double.POSITIVE_INFINITY;s.Vitality=Double.NaN;s.MP=900;
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SololevelingModItems.ORB_OF_AVARICE.get()));
            h.assertTrue(TemporaryStatBonusManager.sources(p,TemporaryStatBonusManager.Stat.INTELLIGENCE).isEmpty(),"Invalid permanent values cannot enter checked percentage-source constructors");
            h.assertTrue(ManaRules.cost(p,ManaRules.Band.HIGH)==-1&&!HunterMana.spend(p,20),"Held equipment cannot turn corrupt Intelligence into a free or cheap cast");
            PlayerVitalSync.applyDerivedAttributes(p);StrengthUpdateProcedure.execute(h.getLevel(),p);
            close(h,p.getAttribute(Attributes.MAX_HEALTH).getBaseValue(),20,"Malformed Vitality cannot poison the native attribute");
            close(h,p.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue(),1,"Malformed Strength cannot poison the native attribute");
            h.assertTrue(Double.isNaN(s.Intelligence)&&Double.isNaN(s.Vitality)&&s.Strength==Double.POSITIVE_INFINITY&&s.MP==900,"Keep corrupt raw state and original balance intact for diagnosis");
            s.Strength=10_000;
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SololevelingModItems.KAMISH_WRATH.get()));
            h.assertTrue(TemporaryStatBonusManager.sources(p,TemporaryStatBonusManager.Stat.STRENGTH).isEmpty(),"Cross-stat Mana Sensitivity cannot construct a NaN source from corrupt permanent INT");
            StrengthUpdateProcedure.execute(h.getLevel(),p);
            close(h,p.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue(),UncappedStatChannels.physicalBase(10_000),"Valid permanent Strength remains preserved during temporary source quarantine");
        } finally {NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }
}
