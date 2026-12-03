package com.huntersandgates.immersion;

import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** An NPC hand is a temporary view of one exact warehouse lot, not a second item owner. */
public final class DutyItemProjection {
    private static final String MARKER="huntersgates:duty_view";
    private DutyItemProjection(){}
    public static boolean marked(ItemStack item){
        return item!=null&&!item.isEmpty()
                &&item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().contains(MARKER);
    }
    public static boolean matches(ItemStack item,UUID lot){
        if(item==null||item.isEmpty()||lot==null)return false;
        var tag=item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return tag.hasUUID(MARKER)&&lot.equals(tag.getUUID(MARKER));
    }
    public static ItemStack attach(ItemStack original,UUID lot){
        if(original==null||original.isEmpty()||lot==null||marked(original))return ItemStack.EMPTY;
        ItemStack view=original.copy();
        var data=view.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        data.putUUID(MARKER,lot);
        view.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        return view;
    }
    public static ItemStack detach(ItemStack view,UUID lot){
        if(!matches(view,lot))return ItemStack.EMPTY;
        ItemStack exact=view.copy();
        var data=exact.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        data.remove(MARKER);
        if(data.isEmpty())exact.remove(DataComponents.CUSTOM_DATA);
        else exact.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        return exact;
    }
}
