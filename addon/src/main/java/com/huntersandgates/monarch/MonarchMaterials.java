package com.huntersandgates.monarch;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/** A one-use quote against original inventory/commerce items, never a second material balance. */
public final class MonarchMaterials {
    public static final int CONSTRUCT_IRON=2, WORKSHOP_IRON=1;
    public interface Payment {
        boolean ready();
        /** Called only inside the same canonical cast's positive native afterCommit callback. */
        boolean spend();
    }
    private record Slot(int index,ItemStack original,ItemStack snapshot,int count) {}
    private MonarchMaterials() {}

    public static Optional<Payment> quote(LivingEntity actor,int count){
        if(actor==null||actor.getServer()==null||!actor.getServer().isSameThread()||count<1||count>2
                ||MonarchNativeAccess.identity(actor).filter("creation"::equals).isEmpty())return Optional.empty();
        if(actor instanceof ServerPlayer player){
            if(player.isCreative()||player.isSpectator()||net.solocraft.api.HunterMana.isFree(player))return Optional.empty();
            var selected=new ArrayList<Slot>();int remaining=count;
            for(int i=0;i<player.getInventory().getContainerSize()&&remaining>0;i++){
                var stack=player.getInventory().getItem(i);
                if(!stack.is(Items.IRON_INGOT))continue;
                int used=Math.min(remaining,stack.getCount());
                selected.add(new Slot(i,stack,stack.copy(),used));remaining-=used;
            }
            if(remaining>0)return Optional.empty();
            var slots=List.copyOf(selected);
            return Optional.of(new Payment(){
                private boolean used;
                @Override public boolean ready(){
                    return !used&&player.getServer().isSameThread()&&player.isAlive()&&!player.isRemoved()
                            &&MonarchNativeAccess.identity(player).filter("creation"::equals).isPresent()
                            &&slots.stream().allMatch(s->player.getInventory().getItem(s.index())==s.original()
                                &&ItemStack.matches(s.original(),s.snapshot())&&s.original().getCount()>=s.count());
                }
                @Override public boolean spend(){
                    if(!ready())return false;
                    used=true; // Reserve before any eventual world-join callback can reenter this quote.
                    slots.forEach(s->s.original().shrink(s.count()));
                    player.getInventory().setChanged();return true;
                }
            });
        }
        if(actor instanceof HunterEntity hunter&&ModList.get().isLoaded("hunter_society"))
            return com.huntersandgates.society.commerce.CreationMaterialAccess.quote(hunter,count);
        return Optional.empty();
    }
}
