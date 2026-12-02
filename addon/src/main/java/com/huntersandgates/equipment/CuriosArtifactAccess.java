package com.huntersandgates.equipment;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Optional Curios public API adapter. No Curios types occur in the class
 * signature or common artifact items. Missing/incompatible API is unavailable.
 * Cosmetic stacks, inactive slots and client-supplied inventory indices are
 * never eligible for artifact activation.
 */
public final class CuriosArtifactAccess {
    private static final int MAX_SLOT_COUNT=64;
    private static final AtomicBoolean warned=new AtomicBoolean();
    private record Api(Method inventory,Method slots,Method stacks,Method active){
        static Api load()throws ReflectiveOperationException{
            var api=Class.forName("top.theillusivec4.curios.api.CuriosApi");
            var handler=Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            var slot=Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            return new Api(api.getMethod("getCuriosInventory",LivingEntity.class),handler.getMethod("getStacksHandler",String.class),
                slot.getMethod("getStacks"),handler.getMethod("isSlotActive",String.class,int.class));
        }
    }
    private static final class ApiHolder {
        static final Api API=resolve();
        private static Api resolve(){
            try{return Api.load();}
            catch(ReflectiveOperationException|LinkageError failure){warn(failure);return null;}
        }
    }
    private static void warn(Throwable failure){
        if(warned.compareAndSet(false,true))LogUtils.getLogger().warn("Optional Curios artifact API unavailable",failure);
    }
    private record Slots(Api api,Object inventory,IItemHandlerModifiable stacks,String name){
        boolean active(int index)throws ReflectiveOperationException{
            return Boolean.TRUE.equals(api.active().invoke(inventory,name,index));
        }
    }
    private static Slots slots(ServerPlayer player,String name)throws ReflectiveOperationException{
        if(!ModList.get().isLoaded("curios"))return null;
        Api api=ApiHolder.API;if(api==null)return null;
        var inventory=(Optional<?>)api.inventory().invoke(null,player);
        if(inventory.isEmpty())return null;
        var handler=(Optional<?>)api.slots().invoke(inventory.get(),name);
        if(handler.isEmpty())return null;
        Object stacks=api.stacks().invoke(handler.get());
        if(!(stacks instanceof IItemHandlerModifiable items)||items.getSlots()<0||items.getSlots()>MAX_SLOT_COUNT)return null;
        return new Slots(api,inventory.get(),items,name);
    }

    public static ArtifactActivation.Result activate(ServerPlayer player,ArtifactActivation.Spec kind){
        if(player==null||kind==null||player.getServer()==null||!player.getServer().isSameThread()
            ||!player.isAlive()||player.isSpectator()||!ModList.get().isLoaded("curios"))return ArtifactActivation.Result.UNAVAILABLE;
        try{
            var slots=slots(player,kind.slot());if(slots==null)return ArtifactActivation.Result.UNAVAILABLE;
            for(int i=0;i<slots.stacks().getSlots();i++){
                if(!slots.active(i)||kind.remaining(slots.stacks().getStackInSlot(i))==0)continue;
                final int index=i;
                return ArtifactActivation.activate(player,kind,new ArtifactActivation.Access(){
                    public ItemStack read(){return slots.stacks().getStackInSlot(index);}
                    public boolean replace(ItemStack expected,ItemStack replacement){
                        try{
                            if(!slots.active(index)||!ItemStack.matches(read(),expected))return false;
                            slots.stacks().setStackInSlot(index,replacement.copy());
                            return ItemStack.matches(read(),replacement);
                        }catch(ReflectiveOperationException|RuntimeException failure){warn(failure);return false;}
                    }
                });
            }
            return ArtifactActivation.Result.NOT_EQUIPPED;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError failure){warn(failure);return ArtifactActivation.Result.UNAVAILABLE;}
    }
    private CuriosArtifactAccess(){}
}
