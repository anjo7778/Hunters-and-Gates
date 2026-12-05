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
    private static void captureNativeFurniture(ServerLevel level,TreeMap<String,String> resources){
        if(!net.neoforged.fml.ModList.get().isLoaded("mcwfurnitures"))return;
        var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates_city_architecture","furniture-lock.json");
        try(var input=level.getServer().getResourceManager().getResource(id).orElseThrow().open()){
            var lock=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(input,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            if(lock.get("schema").getAsInt()!=1||lock.getAsJsonArray("mods").size()!=1)throw new IllegalStateException("Unsupported native furniture identity");
            var pin=lock.getAsJsonArray("mods").get(0).getAsJsonObject();
            if(!pin.get("modId").getAsString().equals("mcwfurnitures"))throw new IllegalStateException("Unexpected native furniture provider");
            var info=net.neoforged.fml.ModList.get().getModContainerById("mcwfurnitures").orElseThrow().getModInfo();
            Path file=info.getOwningFile().getFile().getFilePath();long length=Files.size(file);
            if(!Files.isRegularFile(file)||length<=0||length>16_777_216||length!=pin.get("size").getAsLong()
                    ||!info.getVersion().toString().equals(pin.get("version").getAsString()))throw new IllegalStateException("Native furniture binary/version differs from its selected profile");
            var digest=MessageDigest.getInstance("SHA-256");
            try(var bytes=Files.newInputStream(file)){
                byte[] buffer=new byte[65536];int count;long total=0;
                while((count=bytes.read(buffer))!=-1){if((total+=count)>length)throw new IllegalStateException("Native furniture changed during identity capture");digest.update(buffer,0,count);}
                if(total!=length)throw new IllegalStateException("Native furniture changed during identity capture");
            }
            String actual=HexFormat.of().formatHex(digest.digest());
            if(!actual.equals(pin.get("sha256").getAsString()))throw new IllegalStateException("Native furniture differs from the pinned original binary");
            resources.put("native-furniture/mcwfurnitures",info.getVersion()+"/"+actual);
            captureFurniturePalette(level,resources,actual);
        }catch(java.io.IOException|java.security.NoSuchAlgorithmException failure){throw new IllegalStateException("Native furniture identity cannot be read",failure);}
    }
    private static void captureFurniturePalette(ServerLevel level,TreeMap<String,String> resources,String binary)throws java.io.IOException,java.security.NoSuchAlgorithmException{
        var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates_city_architecture","furniture-palette.json");
        var selected=level.getServer().getResourceManager().getResource(id);
        boolean roomAdapter=net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_furniture_rooms");
        if(selected.isEmpty()){
            if(roomAdapter)throw new IllegalStateException("Native room adapter requires its declared new material policy");
            return; // The original optional-furniture profile retains its prior identity.
        }
        byte[] bytes;
        try(var input=selected.orElseThrow().open()){
            bytes=input.readNBytes(16_385);
            if(bytes.length>16_384)throw new IllegalStateException("Native furniture palette exceeds its bound");
        }
        var manifest=com.google.gson.JsonParser.parseString(new String(bytes,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        String policy=manifest.get("policy").getAsString();boolean rooms=policy.equals("contemporary_neutral_2_native_rooms");
        if(manifest.get("schema").getAsInt()!=1||(!rooms&&!policy.equals("contemporary_neutral_1"))
                ||!manifest.get("binary_sha256").getAsString().equals(binary)||rooms!=roomAdapter)
            throw new IllegalStateException("Native furniture palette differs from its selected original binary/room adapter");
        var expected=manifest.getAsJsonObject("pools");
        var names=new java.util.HashSet<>(java.util.Set.of("bookshelf","cabinet","chair","counter","desk","drawer","sink","sofa","table","wardrobe"));
        if(rooms)names.add("lamp");
        if(!expected.keySet().equals(names))throw new IllegalStateException("Native furniture palette has missing or unknown categories");
        for(String name:names){
            var entries=expected.getAsJsonArray(name);
            if(entries.isEmpty()||entries.size()>8)throw new IllegalStateException("Native furniture category exceeds its bound: "+name);
            var planned=new java.util.TreeSet<String>();
            for(var item:entries){
                String value=item.getAsString();
                if(!(name.equals("lamp")?value.equals("minecraft:lantern"):value.matches("mcwfurnitures:[a-z0-9_]{1,96}"))||!planned.add(value))throw new IllegalStateException("Invalid or duplicate native furniture reference");
            }
            var tag=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cityworld","furniture/"+name));
            var actual=new java.util.TreeSet<String>();
            net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTag(tag).orElseThrow(()->new IllegalStateException("Missing native furniture category "+name))
                    .forEach(holder->actual.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(holder.value()).toString()));
            if(!actual.equals(planned))throw new IllegalStateException("Resolved native furniture palette differs from its original selected references: "+name);
        }
        if(rooms){
            String version=net.neoforged.fml.ModList.get().getModContainerById("huntersgates_city_furniture_rooms").orElseThrow().getModInfo().getVersion().toString();
            if(!version.equals("0.1.0")||!manifest.get("role_policy").getAsString().equals("native_room_tables_v1"))throw new IllegalStateException("Unsupported native room-role implementation");
            var roles=manifest.getAsJsonObject("native_roles");
            if(!roles.keySet().equals(java.util.Set.of("living_table","accent_table")))throw new IllegalStateException("Missing or unknown native room roles");
            for(String role:java.util.Set.of("living_table","accent_table")){
                var entries=roles.getAsJsonArray(role);var planned=new java.util.TreeSet<String>();
                if(entries.isEmpty()||entries.size()>8)throw new IllegalStateException("Native room role exceeds its bound");
                for(var item:entries){String value=item.getAsString();if(!value.matches("mcwfurnitures:[a-z0-9_]{1,96}")||!planned.add(value))throw new IllegalStateException("Invalid native room-role reference");}
                var tag=net.minecraft.tags.TagKey.create(Registries.BLOCK,net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates_city_furniture_rooms","furniture/"+role));
                var actual=new java.util.TreeSet<String>();BuiltInRegistries.BLOCK.getTag(tag).orElseThrow(()->new IllegalStateException("Missing native room-role tag"))
                        .forEach(holder->actual.add(BuiltInRegistries.BLOCK.getKey(holder.value()).toString()));
                if(!actual.equals(planned))throw new IllegalStateException("Actual native room-role pool differs from its declared policy");
                resources.put("native-furniture/room-role/"+role,String.join(";",actual));
            }
            resources.put("native-furniture/room-role-adapter",version+"/native_room_tables_v1");
        }
        resources.put("native-furniture/selected-palette",policy+"/"+java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)));
    }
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
        captureNativeFurniture(level,resources);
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
