package com.huntersandgates.worldgen.provider;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class CityArchitecturePolicyTest {
    @TempDir Path directory;
    @Test void resolvedPoolAndMapOrderDoNotRerollSavedIdentity(){
        var a=new LinkedHashMap<String,List<String>>();a.put("wall",List.of("white","gray"));a.put("roof",List.of());
        var b=new LinkedHashMap<String,List<String>>();b.put("roof",List.of());b.put("wall",List.of("gray","white"));
        assertEquals(CityMaterialIdentity.digest(a,Map.of("template","a")),CityMaterialIdentity.digest(b,Map.of("template","a")));
    }
    @Test void materialThemeAndTemplateChangesCannotKeepTheSavedIdentity(){
        var original=CityMaterialIdentity.digest(Map.of("wall",List.of("white","gray")),Map.of("template","a","theme","temperate"));
        assertNotEquals(original,CityMaterialIdentity.digest(Map.of("wall",List.of("white")),Map.of("template","a","theme","temperate")));
        assertNotEquals(original,CityMaterialIdentity.digest(Map.of("wall",List.of("white","gray")),Map.of("template","b","theme","temperate")));
        assertNotEquals(original,CityMaterialIdentity.digest(Map.of("wall",List.of("white","gray")),Map.of("template","a","theme","arid")));
        assertNotEquals(CityMaterialIdentity.digest(Map.of("wall",List.of()),Map.of()),CityMaterialIdentity.digest(Map.of(),Map.of()));
    }
    @Test void originalAssetsInstallIdempotentlyWithoutChangingOtherBuildings()throws Exception{
        Path other=directory.resolve("Lowrise/player.nbt");Files.createDirectories(other.getParent());Files.writeString(other,"my own building");
        var pack=Map.of("Lowrise/hg_corner.nbt",new byte[]{1,2,3},"Lowrise/hg_corner.nbt.yml",new byte[]{4,5});
        OriginalArchitectureFiles.install(directory,pack);OriginalArchitectureFiles.install(directory,pack);
        assertEquals("my own building",Files.readString(other));assertArrayEquals(new byte[]{1,2,3},Files.readAllBytes(directory.resolve("Lowrise/hg_corner.nbt")));
    }
    @Test void conflictingAssetPreflightPreservesTheWholeExistingLibrary()throws Exception{
        Path old=directory.resolve("Midrise/hg_old.nbt");Files.createDirectories(old.getParent());Files.writeString(old,"preserve me");
        var pack=new LinkedHashMap<String,byte[]>();pack.put("Lowrise/hg_new.nbt",new byte[]{1});pack.put("Midrise/hg_old.nbt",new byte[]{2});
        assertThrows(java.io.IOException.class,()->OriginalArchitectureFiles.install(directory,pack));
        assertEquals("preserve me",Files.readString(old));assertFalse(Files.exists(directory.resolve("Lowrise/hg_new.nbt")));
    }
    @Test void unsafeOrEmptyAssetsNeverEnterTheExternalNativeLibrary(){
        assertThrows(IllegalArgumentException.class,()->OriginalArchitectureFiles.install(directory,Map.of("../other.nbt",new byte[]{1})));
        assertThrows(IllegalArgumentException.class,()->OriginalArchitectureFiles.install(directory,Map.of("Lowrise/hg_empty.nbt",new byte[0])));
    }
    @Test void compressedBuildingsHavePairedNativeBedsDoorsAndRealStairBlocks()throws Exception{
        for(String name:List.of("hg_corner_apartments_01","hg_courtyard_apartments_01","hg_terraced_row_homes_01","hg_arcade_terrace_homes_01","hg_market_lane_homes_01")){
            var tag=NbtIo.readCompressed(Path.of("src/cityArchitecture/resources/city-architecture/Lowrise/"+name+".nbt"),NbtAccounter.create(8_388_608));
            var size=tag.getList("size",3);assertEquals(List.of(32,18,32),List.of(size.getInt(0),size.getInt(1),size.getInt(2)));
            assertEquals(3955,tag.getInt("DataVersion"));
            var palette=tag.getList("palette",10);var blocks=tag.getList("blocks",10);assertEquals(32*18*32,blocks.size());
            var placed=new java.util.HashMap<String,net.minecraft.nbt.CompoundTag>();
            for(var value:blocks){var block=(net.minecraft.nbt.CompoundTag)value;var pos=block.getList("pos",3);placed.put(pos.getInt(0)+","+pos.getInt(1)+","+pos.getInt(2),palette.getCompound(block.getInt("state")));}
            int beds=0,doors=0,stairs=0;
            for(var value:blocks){
                var block=(net.minecraft.nbt.CompoundTag)value;var state=palette.getCompound(block.getInt("state"));var properties=state.getCompound("Properties");var pos=block.getList("pos",3);
                int x=pos.getInt(0),y=pos.getInt(1),z=pos.getInt(2);
                if(state.getString("Name").equals("minecraft:light_blue_bed")&&properties.getString("part").equals("foot")){
                    beds++;var head=placed.get(x+","+y+","+(z-1));assertEquals("minecraft:light_blue_bed",head.getString("Name"));assertEquals("head",head.getCompound("Properties").getString("part"));
                }
                if(state.getString("Name").equals("minecraft:birch_door")&&properties.getString("half").equals("lower")){
                    doors++;assertEquals("upper",placed.get(x+","+(y+1)+","+z).getCompound("Properties").getString("half"));
                }
                if(state.getString("Name").equals("minecraft:polished_andesite_stairs"))stairs++;
            }
            assertEquals(name.equals("hg_market_lane_homes_01")?8:name.equals("hg_arcade_terrace_homes_01")?9:6,beds,name);assertTrue(doors>=(name.equals("hg_arcade_terrace_homes_01")?2:3),name);assertEquals(name.equals("hg_terraced_row_homes_01")?40:20,stairs,name);
        }
    }
}
