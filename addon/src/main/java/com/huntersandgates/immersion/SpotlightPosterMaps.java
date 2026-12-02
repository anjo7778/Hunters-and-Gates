package com.huntersandgates.immersion;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Uses the world's existing native map-id and saved-data owners. No custom renderer or chunk reads. */
public final class SpotlightPosterMaps {
    private SpotlightPosterMaps() {}

    public record Prepared(MapItemSavedData data,ItemStack item) {
        public ItemStack finish(ServerLevel level) {
            var id=level.getFreeMapId();
            item.set(DataComponents.MAP_ID,id);
            level.setMapData(id,data);
            data.setDirty();
            return item;
        }
    }

    /** Prepare the complete image before committing the daily print appointment or allocating an ID. */
    public static Prepared prepare(ServerLevel level,HunterPublicityService.Feature feature,long cycle) {
        var counts=feature.counts();
        byte[] pixels=SpotlightPosterArt.render(feature.name(),feature.rank(),counts.raids(),counts.rescues(),
                counts.discoveries(),counts.wins(),cycle);
        MapColor accent=switch(feature.rank()){
            case "E","D" -> MapColor.COLOR_LIGHT_BLUE;
            case "C","B" -> MapColor.COLOR_CYAN;
            case "A","S" -> MapColor.GOLD;
            default -> MapColor.COLOR_PURPLE;
        };
        return prepareImage(level,pixels,
                new MapColor[]{MapColor.COLOR_BLACK,MapColor.DEEPSLATE,MapColor.QUARTZ,accent,MapColor.COLOR_LIGHT_GRAY},
                "Hunter poster: "+feature.name(),List.of(
                        Component.literal("Public rank at printing: "+feature.rank()),
                        Component.literal(counts.summary()),
                        Component.literal("Society day "+cycle+" | historical print"),
                        Component.literal("Symbolic illustration; place in an item frame"),
                        Component.literal("Not a license, current assessment or endorsement")));
    }

    /** Shared native map preparation, with strict bounded artwork and no map ID allocation yet. */
    static Prepared prepareImage(ServerLevel level,byte[] pixels,MapColor[] colors,String name,List<Component> lore) {
        if(pixels.length!=SpotlightPosterArt.SIZE*SpotlightPosterArt.SIZE||colors.length!=5)
            throw new IllegalArgumentException("Invalid poster dimensions or palette");
        for(byte pixel:pixels)if(pixel<0||pixel>=colors.length)
            throw new IllegalArgumentException("Invalid poster palette index");
        byte[] packed=new byte[colors.length];
        for(int i=0;i<colors.length;i++)packed[i]=colors[i].getPackedId(MapColor.Brightness.HIGH);
        var data=MapItemSavedData.createFresh(0,0,(byte)0,false,false,level.dimension()).locked();
        for(int y=0;y<SpotlightPosterArt.SIZE;y++)for(int x=0;x<SpotlightPosterArt.SIZE;x++)
            data.setColor(x,y,packed[pixels[y*SpotlightPosterArt.SIZE+x]]);
        var item=new ItemStack(Items.FILLED_MAP);
        item.set(DataComponents.CUSTOM_NAME,Component.literal(name));
        item.set(DataComponents.LORE,new ItemLore(List.copyOf(lore)));
        return new Prepared(data,item);
    }
}
