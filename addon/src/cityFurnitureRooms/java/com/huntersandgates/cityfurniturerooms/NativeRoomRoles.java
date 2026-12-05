package com.huntersandgates.cityfurniturerooms;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.daddychurchill.CityWorld.Support.FurnitureTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.common.Mod;

/** Opt-in native appearance adapter. No world edits, lifecycle, economy or service owner. */
@Mod(NativeRoomRoles.ID)
public final class NativeRoomRoles {
    public static final String ID="huntersgates_city_furniture_rooms";
    public static final String POLICY="native_room_tables_v1";
    private static final TagKey<Block> LIVING=tag("living_table"),ACCENT=tag("accent_table");
    public NativeRoomRoles(){
        if(!"neutral_2".equals(System.getProperty("huntersgates.cityFurnishingsPalette")))
            throw new IllegalStateException("Native room roles require their explicit new furniture profile");
    }
    private static TagKey<Block> tag(String role){return TagKey.create(Registries.BLOCK,ResourceLocation.fromNamespaceAndPath(ID,"furniture/"+role));}
    public static Material pick(TagKey<Block> role,Odds odds,boolean living,Operation<Material> original){
        if(!role.equals(FurnitureTags.TABLE))return original.call(role,odds);
        // Reuse the original picker, native footprint filter and single odds draw.
        // The native placer retains support, facing, connections and block lifecycle.
        Material result=FurnitureTags.pick(living?LIVING:ACCENT,odds);
        if(result==null)throw new IllegalStateException("Declared native table role has no fitting original furniture");
        return result;
    }
}
