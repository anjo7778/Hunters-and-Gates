package com.huntersandgates.equipment;

import com.mojang.logging.LogUtils;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** One authoritative finite-charge transaction for either a hand or an equipped accessory. */
public final class ArtifactActivation {
    /** Shared paid activation boundary for legacy and catalogue-driven artifacts. */
    public interface Spec {
        String slot();
        String key();
        int cooldown();
        Item item();
        int charges();
        int remaining(ItemStack stack);
        boolean available(Player player,ItemStack stack);
        ItemStack spent(ItemStack stack);
        boolean apply(ServerPlayer player);
    }
    public enum Kind implements Spec {
        GUARDIAN("necklace",ArtifactCooldowns.GUARDIAN_PENDANT,GuardianPendantItem.COOLDOWN_TICKS),
        REGENERATION("ring",ArtifactCooldowns.REGENERATION_RING,RegenerationRingItem.COOLDOWN_TICKS),
        PHANTOM("back",ArtifactCooldowns.PHANTOM_CLOAK,PhantomCloakItem.COOLDOWN_TICKS),
        MANA_HEART("necklace",ArtifactCooldowns.MANA_HEART,ManaHeartItem.COOLDOWN_TICKS),
        AEGIS("necklace","eternal_aegis",UniqueAegisService.COOLDOWN);
        private final String slot,key;
        private final int cooldown;
        Kind(String slot,String key,int cooldown){this.slot=slot;this.key=key;this.cooldown=cooldown;}
        public String slot(){return slot;}
        public String key(){return key;}
        public int cooldown(){return cooldown;}
        public Item item(){return switch(this){
            case GUARDIAN -> ArtifactContent.GUARDIAN_PENDANT.get();
            case REGENERATION -> ArtifactContent.REGENERATION_RING.get();
            case AEGIS -> ArtifactContent.ETERNAL_AEGIS.get();
            case PHANTOM -> ArtifactContent.PHANTOM_CLOAK.get();
            case MANA_HEART -> ArtifactContent.MANA_HEART.get();
        };}
        public int charges(){return switch(this){
            case GUARDIAN -> GuardianPendantItem.CHARGES;
            case REGENERATION -> RegenerationRingItem.CHARGES;
            case PHANTOM -> PhantomCloakItem.CHARGES;
            case MANA_HEART -> ManaHeartItem.CHARGES;
            case AEGIS -> 1;
        };}
        public int remaining(ItemStack stack){
            if(stack==null||!stack.is(item())||stack.getCount()!=1)return 0;
            if(this==REGENERATION)return RegenerationRingItem.remaining(stack);
            if(this==PHANTOM)return PhantomCloakItem.remaining(stack);
            if(this==MANA_HEART)return ManaHeartItem.remaining(stack);
            if(this==AEGIS)return UniqueAegisService.hasToken(stack)?1:0;
            int damage=stack.getDamageValue();
            return damage>=0&&damage<GuardianPendantItem.CHARGES?GuardianPendantItem.CHARGES-damage:0;
        }
        public boolean available(Player player,ItemStack stack){
            if(remaining(stack)==0||!player.isAlive()||player.isSpectator())return false;
            if(this==PHANTOM)return !player.hasEffect(MobEffects.INVISIBILITY)&&!player.isInvisible();
            if(this==MANA_HEART)return ManaHeartItem.available(player);
            if(this!=REGENERATION)return !player.hasEffect(MobEffects.ABSORPTION)&&player.getAbsorptionAmount()<=0F;
            return player.getHealth()<player.getMaxHealth()&&!player.hasEffect(MobEffects.REGENERATION);
        }
        public boolean apply(ServerPlayer player){
            return this==MANA_HEART?ManaHeartItem.restore(player):player.addEffect(effect());
        }
        private MobEffectInstance effect(){
            return switch(this){
                case GUARDIAN -> new MobEffectInstance(MobEffects.ABSORPTION,GuardianPendantItem.DURATION_TICKS,0);
                case REGENERATION -> new MobEffectInstance(MobEffects.REGENERATION,RegenerationRingItem.DURATION_TICKS,RegenerationRingItem.AMPLIFIER);
                case PHANTOM -> new MobEffectInstance(MobEffects.INVISIBILITY,PhantomCloakItem.DURATION_TICKS,0);
                case AEGIS,MANA_HEART -> throw new IllegalStateException("Non-potion artifact uses its own native effect");
            };
        }
        public ItemStack spent(ItemStack stack){
            int left=remaining(stack)-1;
            if(left<=0)return ItemStack.EMPTY;
            var next=stack.copy();
            if(this==GUARDIAN)next.setDamageValue(GuardianPendantItem.CHARGES-left);
            else if(this==PHANTOM)CustomData.update(DataComponents.CUSTOM_DATA,next,t->t.putInt(PhantomCloakItem.SPENT,PhantomCloakItem.CHARGES-left));
            else if(this==MANA_HEART)CustomData.update(DataComponents.CUSTOM_DATA,next,t->t.putInt(ManaHeartItem.SPENT,ManaHeartItem.CHARGES-left));
            else CustomData.update(DataComponents.CUSTOM_DATA,next,t->t.putInt(RegenerationRingItem.SPENT,RegenerationRingItem.CHARGES-left));
            return next;
        }
    }
    public enum Result { ACTIVATED,UNAVAILABLE,NOT_EQUIPPED,INELIGIBLE,COOLDOWN,SLOT_CHANGED,EFFECT_REJECTED }
    /** Replace only the still-current expected stack; never mutate a borrowed inventory view. */
    public interface Access {
        ItemStack read();
        boolean replace(ItemStack expected,ItemStack replacement);
    }

    public static InteractionResultHolder<ItemStack> useInHand(Spec kind,Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(level.isClientSide)return kind.available(player,stack)&&!player.getCooldowns().isOnCooldown(kind.item())
            ?InteractionResultHolder.success(stack):InteractionResultHolder.fail(stack);
        if(!(player instanceof ServerPlayer serverPlayer))return InteractionResultHolder.fail(stack);
        var outcome=activate(serverPlayer,kind,new Access(){
            public ItemStack read(){return player.getItemInHand(hand);}
            public boolean replace(ItemStack expected,ItemStack replacement){
                if(!ItemStack.matches(read(),expected))return false;
                player.setItemInHand(hand,replacement.copy());
                return ItemStack.matches(read(),replacement);
            }
        });
        return outcome==Result.ACTIVATED?InteractionResultHolder.consume(player.getItemInHand(hand))
            :InteractionResultHolder.fail(player.getItemInHand(hand));
    }

    public static Result activate(ServerPlayer player,Spec kind,Access slot){
        if(player==null||kind==null||slot==null||player.getServer()==null||!player.getServer().isSameThread())return Result.UNAVAILABLE;
        if(com.huntersandgates.tournament.TournamentSuppression.limited(player)||com.huntersandgates.tournament.TournamentService.protectedEntity(player))return Result.INELIGIBLE;
        if(kind==Kind.AEGIS)return UniqueAegisService.activate(player,slot);
        var current=Objects.requireNonNull(slot.read()).copy();
        if(!kind.available(player,current))return Result.INELIGIBLE;
        long remaining=ArtifactCooldowns.remaining(player,kind.key());
        if(remaining!=0||player.getCooldowns().isOnCooldown(kind.item())){
            if(remaining>0&&remaining<=kind.cooldown()&&!player.getCooldowns().isOnCooldown(kind.item()))
                player.getCooldowns().addCooldown(kind.item(),(int)remaining);
            return Result.COOLDOWN;
        }
        boolean paid=!player.getAbilities().instabuild;
        var next=paid?kind.spent(current):current.copy();
        long token=ArtifactCooldowns.tryStart(player,kind.key(),kind.cooldown());
        if(token<0)return Result.COOLDOWN;
        try{
            // Reserve and debit the actual slot before giving any benefit.
            // A reentrant or failed write cannot grant a free effect.
            if(paid){
                if(!slot.replace(current,next)){
                    if(ItemStack.matches(slot.read(),current))ArtifactCooldowns.rollback(player,kind.key(),token);
                    return Result.SLOT_CHANGED;
                }
            }else if(!ItemStack.matches(slot.read(),current)){
                ArtifactCooldowns.rollback(player,kind.key(),token);return Result.SLOT_CHANGED;
            }
            boolean applied=kind.apply(player);
            if(!applied){
                // Native effect cancellation: refund only the exact slot we changed.
                if(!paid||slot.replace(next,current))ArtifactCooldowns.rollback(player,kind.key(),token);
                return Result.EFFECT_REJECTED;
            }
            player.getCooldowns().addCooldown(kind.item(),kind.cooldown());
            return Result.ACTIVATED;
        }catch(RuntimeException failure){
            // Do not blindly refund on a foreign callback exception: the
            // inventory/effect may already have changed. Fail closed.
            LogUtils.getLogger().error("Artifact activation transaction failed; preserving its reservation",failure);
            return Result.UNAVAILABLE;
        }
    }
    private ArtifactActivation(){}
}
