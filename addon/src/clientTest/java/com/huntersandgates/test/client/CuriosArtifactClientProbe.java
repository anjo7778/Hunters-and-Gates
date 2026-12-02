package com.huntersandgates.test.client;

import com.huntersandgates.equipment.*;
import com.mojang.logging.LogUtils;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Actual optional Curios inventory integration in the disposable client world only. */
final class CuriosArtifactClientProbe {
    private record Slots(Object inventory,IItemHandlerModifiable items,java.lang.reflect.Method active,java.lang.reflect.Method setActive,String id){
        boolean active(int index)throws ReflectiveOperationException{return Boolean.TRUE.equals(active.invoke(inventory,id,index));}
    }
    private static Slots slots(ServerPlayer player,String id)throws ReflectiveOperationException{
        var api=Class.forName("top.theillusivec4.curios.api.CuriosApi");
        var inventoryClass=Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
        var slotClass=Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
        var inventory=((Optional<?>)api.getMethod("getCuriosInventory",LivingEntity.class).invoke(null,player)).orElseThrow();
        var slot=((Optional<?>)inventoryClass.getMethod("getStacksHandler",String.class).invoke(inventory,id)).orElseThrow();
        var stacks=(IItemHandlerModifiable)slotClass.getMethod("getStacks").invoke(slot);
        return new Slots(inventory,stacks,inventoryClass.getMethod("isSlotActive",String.class,int.class),
            inventoryClass.getMethod("setSlotActive",String.class,int.class,boolean.class),id);
    }
    static void run(ServerPlayer player){
        check(player.getServer()!=null&&player.getServer().isSameThread()
            &&Boolean.getBoolean("huntersgates.clientSmoke")&&"hunters-gates-client-smoke".equals(player.getServer().getWorldData().getLevelName()),
            "Disposable integrated client only");
        var hand=player.getMainHandItem().copy();var off=player.getOffhandItem().copy();float health=player.getHealth();
        Slots rings=null,necklace=null;boolean wrote=false;
        try{
            rings=slots(player,"ring");necklace=slots(player,"necklace");
            check(rings.items().getSlots()>=2&&necklace.items().getSlots()>=1,"Actual registered Curios accessory slots");
            check(rings.active(0)&&rings.active(1)&&necklace.active(0),"Actual active Curios slots");
            check(rings.items().getStackInSlot(0).isEmpty()&&rings.items().getStackInSlot(1).isEmpty()
                &&necklace.items().getStackInSlot(0).isEmpty(),"Test accessory slots start empty");
            check(!player.hasEffect(MobEffects.REGENERATION)&&!player.hasEffect(MobEffects.ABSORPTION)
                &&player.getAbsorptionAmount()==0F,"No pre-existing healing or ward effect");
            var ring=new ItemStack(ArtifactContent.REGENERATION_RING.get());
            var pendant=new ItemStack(ArtifactContent.GUARDIAN_PENDANT.get());
            check(rings.items().isItemValid(0,ring)&&necklace.items().isItemValid(0,pendant),"Native slot validators accept both artifacts");
            wrote=true;
            check(rings.items().insertItem(0,ring.copy(),false).isEmpty()&&rings.items().insertItem(1,ring.copy(),false).isEmpty()
                &&necklace.items().insertItem(0,pendant.copy(),false).isEmpty(),"Actual Curios inventory inserts");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            player.setHealth(Math.max(1F,player.getMaxHealth()-6F));
            var result=CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.REGENERATION);
            check(result==ArtifactActivation.Result.ACTIVATED&&player.hasEffect(MobEffects.REGENERATION)
                &&RegenerationRingItem.remaining(rings.items().getStackInSlot(0))==5
                &&RegenerationRingItem.remaining(rings.items().getStackInSlot(1))==6,"Equipped ring activates and only one real slot pays");
            player.removeEffect(MobEffects.REGENERATION);
            player.getCooldowns().removeCooldown(ring.getItem());
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.REGENERATION)==ArtifactActivation.Result.COOLDOWN,
                "Second equipped ring cannot reset saved cooldown");
            player.setItemInHand(InteractionHand.OFF_HAND,ring.copy());
            ring.getItem().use(player.level(),player,InteractionHand.OFF_HAND);
            check(!player.hasEffect(MobEffects.REGENERATION)&&RegenerationRingItem.remaining(player.getOffhandItem())==6,
                "Hand copy shares equipped ring cooldown");
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.GUARDIAN)==ArtifactActivation.Result.ACTIVATED
                &&player.hasEffect(MobEffects.ABSORPTION)&&necklace.items().getStackInSlot(0).getDamageValue()==1
                &&player.getMainHandItem().is(Items.IRON_SWORD),"Equipped necklace activates without consuming weapon hand");
            LogUtils.getLogger().info("HG_CURIOS_ARTIFACTS_PASS ring_slots={} necklace_slots={} finiteCharges=true sharedCooldown=true mainHandPreserved=true",
                rings.items().getSlots(),necklace.items().getSlots());
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native Curios API",failure);}
        finally{
            if(wrote){
                if(rings!=null)for(int i=0;i<2;i++)rings.items().setStackInSlot(i,ItemStack.EMPTY);
                if(necklace!=null)necklace.items().setStackInSlot(0,ItemStack.EMPTY);
                player.removeEffect(MobEffects.REGENERATION);player.removeEffect(MobEffects.ABSORPTION);player.setAbsorptionAmount(0);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND,hand);player.setItemInHand(InteractionHand.OFF_HAND,off);
            if(player.isAlive())player.setHealth(Math.min(health,player.getMaxHealth()));
        }
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private CuriosArtifactClientProbe(){}
}
