package com.huntersandgates.cityarchitecture;

import com.google.gson.JsonParser;
import com.huntersandgates.worldgen.provider.OriginalArchitectureFiles;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;

/** Original assets and native palettes only; no property, business, population or transport ownership. */
@Mod("huntersgates_city_architecture")
public final class CityArchitecturePack {
    public CityArchitecturePack(){
        try{
            var manifest=JsonParser.parseString(new String(read("manifest.json"),StandardCharsets.UTF_8)).getAsJsonObject();
            if(manifest.get("schema").getAsInt()!=1||!manifest.get("policy").getAsString().equals("hg_city_architecture_1"))
                throw new IllegalArgumentException("Unsupported original architecture library");
            var files=new LinkedHashMap<String,byte[]>();
            for(var value:manifest.getAsJsonArray("files")){
                var item=value.getAsJsonObject();String path=item.get("path").getAsString();byte[] data=read(path);
                if(data.length!=item.get("size").getAsInt()||!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).equals(item.get("sha256").getAsString())||files.putIfAbsent(path,data)!=null)
                    throw new IllegalArgumentException("Changed or duplicated original city architecture: "+path);
            }
            OriginalArchitectureFiles.install(FMLPaths.CONFIGDIR.get().resolve("cityworld/schematics"),files);
        }catch(Exception failure){throw new IllegalStateException("Original city architecture could not be validated; existing files were preserved",failure);}
    }
    private static byte[] read(String name)throws java.io.IOException{
        if(!name.equals("manifest.json")&&!name.matches("(Lowrise|Midrise|Neighborhood)/hg_[a-z0-9_]+\\.nbt(\\.yml)?"))throw new IllegalArgumentException("Invalid architecture resource path");
        try(var stream=CityArchitecturePack.class.getResourceAsStream("/city-architecture/"+name)){
            if(stream==null)throw new java.io.IOException("Missing original architecture asset: "+name);
            byte[] data=stream.readNBytes(2_097_153);
            if(data.length>2_097_152)throw new java.io.IOException("Architecture asset exceeds its bound");
            return data;
        }
    }
}
