package com.huntersandgates.cityprovider;

import com.huntersandgates.worldgen.provider.CityMaterialIdentity;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import me.daddychurchill.CityWorld.worldgen.BiomeThemes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.loading.FMLPaths;

/** Binds actual resolved native palettes and external schematics before this new world generates. */
final class CityArchitectureIdentity {
    private CityArchitectureIdentity(){}
    static String capture(ServerLevel level){
        var pools=new TreeMap<String,List<String>>();var resources=new TreeMap<String,String>();
        BuiltInRegistries.BLOCK.getTags().forEach(pair->{
            var key=pair.getFirst().location();if(!key.getNamespace().equals("cityworld"))return;
            var values=new ArrayList<String>();
            pair.getSecond().forEach(holder->values.add(BuiltInRegistries.BLOCK.getKey(holder.value()).toString()));
            pools.put("block/"+key,values);
        });
        level.registryAccess().registryOrThrow(BiomeThemes.THEMES).entrySet().forEach(entry->resources.put("theme/"+entry.getKey().location(),
                BiomeThemes.Theme.CODEC.encodeStart(JsonOps.INSTANCE,entry.getValue()).getOrThrow().toString()));
        // A theme may match native biome tags as well as direct names. Capture their actual membership.
        level.registryAccess().registryOrThrow(Registries.BIOME).holders().forEach(holder->
                pools.put("biome/"+holder.key().location(),holder.tags().map(key->key.location().toString()).toList()));
        Path base=FMLPaths.CONFIGDIR.get().resolve("cityworld/schematics").toAbsolutePath().normalize();
        long bytes=0;int count=0;
        try(var paths=Files.walk(base,2)){
            for(Path path:paths.sorted().toList()){
                if(Files.isSymbolicLink(path))throw new IllegalStateException("Linked city schematic policies are unsupported");
                if(!Files.isRegularFile(path))continue;
                String name=base.relativize(path).toString().replace('\\','/');
                if(!name.matches("[^/]+/[^/]+\\.(nbt|schem|schematic|litematic|yml)"))continue;
                long length=Files.size(path);
                if(length>67_108_864L||(bytes+=length)>536_870_912L||++count>4096)throw new IllegalStateException("City schematic policy exceeds its bounded admission size");
                var sha=MessageDigest.getInstance("SHA-256");
                try(var input=Files.newInputStream(path)){
                    byte[] buffer=new byte[65536];int read;long actual=0;
                    while((read=input.read(buffer))!=-1){
                        if((actual+=read)>length)throw new IllegalStateException("City schematic changed during policy admission");
                        sha.update(buffer,0,read);
                    }
                    if(actual!=length)throw new IllegalStateException("City schematic changed during policy admission");
                }
                resources.put("schematic/"+name,HexFormat.of().formatHex(sha.digest()));
            }
        }catch(java.io.IOException|java.security.NoSuchAlgorithmException failure){throw new IllegalStateException("Native city material/library policy could not be read",failure);}
        return CityMaterialIdentity.digest(pools,resources);
    }
}
