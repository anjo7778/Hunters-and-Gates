package com.huntersandgates.immersion;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Historic print classification only: editable item data confers no credentials or rights. */
public final class PrintedCollectible {
    private static final String KEY="huntersgates_publicity";
    private PrintedCollectible() {}

    static ItemStack mark(ItemStack stack,CollectorMarketPolicy.Print print) {
        CompoundTag data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        CompoundTag tag=new CompoundTag();
        tag.putInt("version",1);tag.putUUID("subject",print.subject());
        tag.putString("edition",print.edition().name());tag.putLong("day",print.day());
        data.put(KEY,tag);
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        return stack;
    }

    /** One actual book/card, not arbitrary named paper or a map pointing to missing saved data. */
    public static CollectorMarketPolicy.Print read(ItemStack stack) {
        if(stack.isEmpty()||stack.getCount()!=1||(!stack.is(Items.PAPER)&&!stack.is(Items.WRITTEN_BOOK)))return null;
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(!data.contains(KEY,Tag.TAG_COMPOUND))return null;
        CompoundTag tag=data.getCompound(KEY);
        if(!tag.contains("version",Tag.TAG_INT)||tag.getInt("version")!=1||!tag.hasUUID("subject")
                ||!tag.contains("edition",Tag.TAG_STRING)||!tag.contains("day",Tag.TAG_LONG))return null;
        try{
            var edition=CollectorMarketPolicy.Edition.valueOf(tag.getString("edition"));
            if(edition==CollectorMarketPolicy.Edition.MAGAZINE
                    ?!stack.is(Items.WRITTEN_BOOK)||!stack.has(DataComponents.WRITTEN_BOOK_CONTENT)
                    :!stack.is(Items.PAPER)||!stack.has(DataComponents.CUSTOM_NAME)||!stack.has(DataComponents.LORE))
                return null;
            return new CollectorMarketPolicy.Print(tag.getUUID("subject"),edition,tag.getLong("day"));
        }catch(IllegalArgumentException invalid){return null;}
    }
}
