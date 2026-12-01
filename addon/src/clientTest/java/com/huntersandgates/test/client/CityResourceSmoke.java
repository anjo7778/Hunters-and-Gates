package com.huntersandgates.test.client;

import java.io.IOException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipFile;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Native resource-pack round trip in the disposable client only. */
final class CityResourceSmoke {
    private static final List<String> FILENAMES=List.of("HG-City-Architecture.zip","HG-City-Roads.zip","HG-Dungeon-Environments.zip","HG-SLR-Skill-Art.zip","HG-Forgeworks-Materials.zip","HG-EpicFight-Skill-Art.zip","HG-WoM-Skill-Art.zip","HG-HunterSociety-Office-Materials.zip");
    private final Minecraft mc;
    private List<String> previousSelection;
    private CompletableFuture<Void> reload;
    private final Map<String,String> before=new LinkedHashMap<>();
    private final Map<String,String> expected=new LinkedHashMap<>();
    private final Map<String,String> owners=new LinkedHashMap<>();
    private final Map<String,String> slrDimensions=new LinkedHashMap<>();
    private final Map<String,String> forgeDimensions=new LinkedHashMap<>();
    private final Map<String,String> combatDimensions=new LinkedHashMap<>();
    private final Map<String,String> societyDimensions=new LinkedHashMap<>();
    private final Map<String,String> protectedComputer=new LinkedHashMap<>();
    private final Map<String,Object> evidence=new LinkedHashMap<>();
    CityResourceSmoke(Minecraft mc){this.mc=mc;}
    Map<String,Object> evidence(){return Map.copyOf(evidence);}
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}

    void enable(){
        var repo=mc.getResourcePackRepository();
        for(String stem:List.of("clavier","souris","ecran")){
            String path="assets/hunter_society/textures/block/computer/"+stem+".png";
            String hash=resourceHash(path);
            check(!hash.equals("missing"),"Protected computer texture missing: "+path);
            protectedComputer.put(path,hash);
        }
        repo.reload();
        previousSelection=List.copyOf(repo.getSelectedIds());
        var selected=new ArrayList<>(previousSelection);
        for(String name:FILENAMES){
            String packId="file/"+name;
            check(repo.getAvailableIds().contains(packId),"City pack missing from native repository: "+packId);
            check(!selected.contains(packId),"City fixture requires a previously inactive pack");
            selected.add(packId);
            Path file=mc.gameDirectory.toPath().resolve("resourcepacks").resolve(name);
            try(var archive=new ZipFile(file.toFile())){
                var entries=archive.entries();
                while(entries.hasMoreElements()){
                    var entry=entries.nextElement();
                    String path=entry.getName();
                    if(entry.isDirectory()||!path.startsWith("assets/"))continue;
                    check(!expected.containsKey(path),"Overlapping city assets: "+path);
                    try(var stream=archive.getInputStream(entry)){
                        expected.put(path,hash(stream.readAllBytes()));
                    }
                    owners.put(path,packId);
                    String original=resourceHash(path);
                    boolean combat=path.startsWith("assets/epicfight/")||path.startsWith("assets/wom/");
                    boolean society=path.startsWith("assets/hunter_society/");
                    check(!protectedComputer.containsKey(path),"Optional pack replaces protected computer artwork: "+path);
                    if(path.startsWith("assets/minecraft/")||path.startsWith("assets/sololeveling/")||path.startsWith("assets/slrforge/")||combat||society)
                        check(!original.equals("missing"),"Override does not target an existing resource: "+path);
                    if(path.startsWith("assets/sololeveling/")||path.startsWith("assets/slrforge/")||combat||society){
                        var loaded=mc.getResourceManager().getResource(id(path)).orElseThrow();
                        try(var originalStream=loaded.open();var newStream=archive.getInputStream(entry)){
                            byte[] a=originalStream.readNBytes(24),b=newStream.readNBytes(24);
                            check(a.length==24&&b.length==24&&Arrays.equals(Arrays.copyOfRange(a,16,24),Arrays.copyOfRange(b,16,24)),
                                    "Native SLR icon dimensions changed: "+path);
                            var dimensions=java.nio.ByteBuffer.wrap(a,16,8);
                            (society?societyDimensions:combat?combatDimensions:path.startsWith("assets/slrforge/")?forgeDimensions:slrDimensions)
                                    .put(path,dimensions.getInt()+"x"+dimensions.getInt());
                        }
                    }
                    before.put(path,original);
                }
            }catch(IOException error){throw new IllegalStateException("Cannot read generated city ZIP",error);}
        }
        check(expected.size()==93&&slrDimensions.size()==6&&forgeDimensions.size()==4&&combatDimensions.size()==10&&societyDimensions.size()==3,"Combined environment/mod art fixture is incomplete");
        repo.setSelected(selected);
        reload=mc.reloadResourcePacks();
    }
    boolean reloadComplete(){
        if(reload==null||!reload.isDone()||mc.getOverlay()!=null)return false;
        reload.join();
        return true;
    }
    void verifyEnabled(){
        var repo=mc.getResourcePackRepository();
        for(String name:FILENAMES)check(repo.getSelectedIds().contains("file/"+name),"City pack not selected");
        int textures=0,models=0;
        for(var item:expected.entrySet()){
            var resource=mc.getResourceManager().getResource(id(item.getKey())).orElseThrow(
                    ()->new IllegalStateException("Loaded city resource missing: "+item.getKey()));
            check(resource.sourcePackId().equals(owners.get(item.getKey())),"Unexpected city resource provider: "+item.getKey());
            check(resourceHash(item.getKey()).equals(item.getValue()),"Loaded city resource differs from generated ZIP: "+item.getKey());
            if(item.getKey().endsWith(".png"))textures++;
            if(item.getKey().endsWith(".json"))models++;
        }
        // Validate the actual baked top-face sprite for each directional road
        // state, rather than merely checking that model JSON is present.
        int facings=0;
        facings+=road(Blocks.WHITE_GLAZED_TERRACOTTA,"white_line");
        facings+=road(Blocks.YELLOW_GLAZED_TERRACOTTA,"yellow_dash");
        facings+=road(Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA,"crosswalk");
        facings+=road(Blocks.ORANGE_GLAZED_TERRACOTTA,"parking_corner");
        int interiors=0;
        interiors+=face(Blocks.POLISHED_ANDESITE,Direction.UP,"polished_andesite");
        interiors+=face(Blocks.POLISHED_DIORITE,Direction.UP,"polished_diorite");
        interiors+=face(Blocks.IRON_BLOCK,Direction.NORTH,"iron_block");
        interiors+=face(Blocks.QUARTZ_BLOCK,Direction.NORTH,"quartz_block_side");
        interiors+=face(Blocks.QUARTZ_BLOCK,Direction.UP,"quartz_block_top");
        // Vanilla 1.21.1 uses cube_column for quartz_block; both ends use top.
        // Smooth quartz is the actual consumer of quartz_block_bottom.
        interiors+=face(Blocks.QUARTZ_BLOCK,Direction.DOWN,"quartz_block_top");
        interiors+=face(Blocks.SMOOTH_QUARTZ,Direction.DOWN,"quartz_block_bottom");
        interiors+=face(Blocks.LIGHT_BLUE_CONCRETE,Direction.NORTH,"light_blue_concrete");
        interiors+=face(Blocks.GREEN_CONCRETE,Direction.NORTH,"green_concrete");
        interiors+=face(Blocks.LIGHT_GRAY_CARPET,Direction.UP,"light_gray_wool");
        interiors+=face(Blocks.SEA_LANTERN,Direction.DOWN,"sea_lantern");
        interiors+=face(Blocks.GRAY_STAINED_GLASS,Direction.NORTH,"gray_stained_glass");
        int dungeons=0;
        dungeons+=face(Blocks.TUFF,Direction.NORTH,"tuff");
        dungeons+=face(Blocks.CALCITE,Direction.NORTH,"calcite");
        dungeons+=face(Blocks.DRIPSTONE_BLOCK,Direction.NORTH,"dripstone_block");
        dungeons+=face(Blocks.DEEPSLATE_TILES,Direction.NORTH,"deepslate_tiles");
        dungeons+=face(Blocks.STONE_BRICKS,Direction.NORTH,"stone_bricks");
        dungeons+=face(Blocks.CRACKED_STONE_BRICKS,Direction.NORTH,"cracked_stone_bricks");
        dungeons+=face(Blocks.MOSSY_STONE_BRICKS,Direction.NORTH,"mossy_stone_bricks");
        dungeons+=face(Blocks.CHISELED_STONE_BRICKS,Direction.NORTH,"chiseled_stone_bricks");
        dungeons+=face(Blocks.PRISMARINE_BRICKS,Direction.NORTH,"prismarine_bricks");
        dungeons+=face(Blocks.DARK_PRISMARINE,Direction.NORTH,"dark_prismarine");
        dungeons+=face(Blocks.CHISELED_SANDSTONE,Direction.NORTH,"chiseled_sandstone");
        dungeons+=face(Blocks.CUT_SANDSTONE,Direction.NORTH,"cut_sandstone");
        dungeons+=face(Blocks.PACKED_ICE,Direction.NORTH,"packed_ice");
        dungeons+=face(Blocks.BLUE_ICE,Direction.NORTH,"blue_ice");
        dungeons+=face(Blocks.SNOW_BLOCK,Direction.UP,"snow");
        dungeons+=face(Blocks.LIGHT_BLUE_TERRACOTTA,Direction.NORTH,"light_blue_terracotta");
        dungeons+=face(Blocks.NETHER_BRICKS,Direction.NORTH,"nether_bricks");
        dungeons+=face(Blocks.RED_NETHER_BRICKS,Direction.NORTH,"red_nether_bricks");
        dungeons+=face(Blocks.POLISHED_BLACKSTONE_BRICKS,Direction.NORTH,"polished_blackstone_bricks");
        dungeons+=face(Blocks.GILDED_BLACKSTONE,Direction.NORTH,"gilded_blackstone");
        dungeons+=face(Blocks.OBSIDIAN,Direction.NORTH,"obsidian");
        dungeons+=face(Blocks.CRYING_OBSIDIAN,Direction.NORTH,"crying_obsidian");
        dungeons+=face(Blocks.AMETHYST_BLOCK,Direction.NORTH,"amethyst_block");
        dungeons+=face(Blocks.PURPLE_TERRACOTTA,Direction.NORTH,"purple_terracotta");
        dungeons+=face(Blocks.SMOOTH_BASALT,Direction.NORTH,"smooth_basalt");
        dungeons+=face(Blocks.BLACKSTONE,Direction.NORTH,"blackstone");
        dungeons+=face(Blocks.RED_TERRACOTTA,Direction.NORTH,"red_terracotta");
        dungeons+=face(Blocks.ORANGE_TERRACOTTA,Direction.NORTH,"orange_terracotta");
        dungeons+=face(Blocks.MOSS_BLOCK,Direction.NORTH,"moss_block");
        dungeons+=face(Blocks.ROOTED_DIRT,Direction.NORTH,"rooted_dirt");
        dungeons+=face(Blocks.MUD_BRICKS,Direction.NORTH,"mud_bricks");
        dungeons+=face(Blocks.STRIPPED_DARK_OAK_LOG,Direction.NORTH,"stripped_dark_oak_log");
        dungeons+=face(Blocks.END_STONE_BRICKS,Direction.NORTH,"end_stone_bricks");
        dungeons+=face(Blocks.PURPUR_BLOCK,Direction.NORTH,"purpur_block");
        dungeons+=face(Blocks.GOLD_BLOCK,Direction.NORTH,"gold_block");
        dungeons+=face(Blocks.CHISELED_QUARTZ_BLOCK,Direction.NORTH,"chiseled_quartz_block");
        dungeons+=face(Blocks.SOUL_SOIL,Direction.NORTH,"soul_soil");
        dungeons+=face(Blocks.SOUL_SAND,Direction.NORTH,"soul_sand");
        dungeons+=face(Blocks.WARPED_WART_BLOCK,Direction.NORTH,"warped_wart_block");
        dungeons+=face(Blocks.NETHER_WART_BLOCK,Direction.NORTH,"nether_wart_block");
        evidence.put("combat_art_dimensions",Map.copyOf(combatDimensions));
        evidence.put("forgeworks_dimensions",Map.copyOf(forgeDimensions));
        evidence.put("forgeworks_baked_bindings",verifyMaterialBindings("slrforge",forgeDimensions));
        evidence.put("society_dimensions",Map.copyOf(societyDimensions));
        evidence.put("society_baked_bindings",verifyMaterialBindings("hunter_society",societyDimensions));
        verifyProtectedComputer();
        evidence.put("protected_computer_images",protectedComputer.size());
        evidence.put("slr_art_dimensions",Map.copyOf(slrDimensions));
        evidence.put("baked_dungeon_faces",dungeons);
        evidence.put("baked_interior_faces",interiors);
        evidence.put("loaded_textures",textures);
        evidence.put("loaded_models",models);
        evidence.put("baked_road_facings",facings);
        evidence.put("active_pack_ids",FILENAMES.stream().map(n->"file/"+n).toList());
    }

    /** Require each original texture to occur on an actual loaded station model.
     * Inspect only the pinned namespace and bounded native block states.
     */
    private Map<String,String> verifyMaterialBindings(String namespace,Map<String,String> dimensions){
        Map<ResourceLocation,String> needed=new LinkedHashMap<>();
        for(String path:dimensions.keySet()){
            var resource=id(path);
            String spritePath=resource.getPath().substring("textures/".length(),resource.getPath().length()-4);
            needed.put(ResourceLocation.fromNamespaceAndPath(resource.getNamespace(),spritePath),path);
        }
        Map<String,String> bindings=new LinkedHashMap<>();
        int states=0;
        for(Block block:net.minecraft.core.registries.BuiltInRegistries.BLOCK){
            var key=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
            if(!key.getNamespace().equals(namespace))continue;
            for(var state:block.getStateDefinition().getPossibleStates()){
                check(++states<=4096,"Unexpectedly large Forgeworks state inventory");
                var model=mc.getBlockRenderer().getBlockModel(state);
                List<net.minecraft.client.renderer.block.model.BakedQuad> quads=new ArrayList<>(
                        model.getQuads(state,null,RandomSource.create(42)));
                for(Direction face:Direction.values())quads.addAll(model.getQuads(state,face,RandomSource.create(42)));
                for(var quad:quads){
                    var sprite=quad.getSprite().contents();
                    String path=needed.get(sprite.name());
                    if(path!=null){
                        check(dimensions.get(path).equals(sprite.width()+"x"+sprite.height()),
                                "Forgeworks baked sprite dimension mismatch: "+path);
                        bindings.putIfAbsent(path,key.toString());
                    }
                }
                if(bindings.size()==needed.size())return Map.copyOf(bindings);
            }
        }
        throw new IllegalStateException("Missing actual "+namespace+" baked texture bindings: "+bindings.keySet());
    }

    private int face(Block block,Direction direction,String name){
        var state=block.defaultBlockState();
        var model=mc.getBlockRenderer().getBlockModel(state);
        var quads=new ArrayList<>(model.getQuads(state,direction,RandomSource.create(42)));
        for(var quad:model.getQuads(state,null,RandomSource.create(42)))
            if(quad.getDirection()==direction)quads.add(quad);
        var expectedSprite=ResourceLocation.withDefaultNamespace("block/"+name);
        check(quads.stream().anyMatch(q->q.getSprite().contents().name().equals(expectedSprite)
                &&q.getSprite().contents().width()==64&&q.getSprite().contents().height()==64),
                "Missing baked interior sprite: "+name+"/"+direction);
        return 1;
    }

    private int road(Block block,String name){
        var expectedSprite=ResourceLocation.fromNamespaceAndPath("huntersgates_city","block/"+name);
        var signatures=new HashSet<String>();
        int facings=0;
        for(Direction direction:Direction.Plane.HORIZONTAL){
            var state=block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,direction);
            var model=mc.getBlockRenderer().getBlockModel(state);
            var top=model.getQuads(state,Direction.UP,RandomSource.create(42));
            check(!top.isEmpty(),"Missing baked road top: "+name+"/"+direction);
            var signature=new ArrayList<String>();
            for(var quad:top){
                var sprite=quad.getSprite();
                check(sprite.contents().name().equals(expectedSprite),"Wrong baked road sprite: "+name+"/"+direction);
                check(sprite.contents().width()==64&&sprite.contents().height()==64,"Wrong road sprite resolution");
                int[] data=quad.getVertices();int stride=data.length/4;
                check(stride>=6&&data.length==stride*4,"Invalid baked vertex format");
                for(int i=0;i<4;i++){
                    int k=i*stride;
                    // Compare position-to-UV mappings, not baked vertex order.
                    signature.add(Arrays.toString(new int[]{data[k],data[k+1],data[k+2],data[k+4],data[k+5]}));
                }
            }
            signature.sort(String::compareTo);
            signatures.add(signature.toString());
            var sides=model.getQuads(state,Direction.NORTH,RandomSource.create(42));
            check(!sides.isEmpty()&&sides.stream().allMatch(q->q.getSprite().contents().name()
                    .equals(ResourceLocation.withDefaultNamespace("block/black_concrete"))),"Road side is not asphalt: "+name);
            facings++;
        }
        check(signatures.size()==4,"Road UV does not rotate through four facings: "+name);
        return facings;
    }

    void disable(){
        mc.getResourcePackRepository().setSelected(previousSelection);
        reload=mc.reloadResourcePacks();
    }
    private void verifyProtectedComputer(){
        for(var item:protectedComputer.entrySet())check(resourceHash(item.getKey()).equals(item.getValue()),
                "Protected computer image changed: "+item.getKey());
    }

    void verifyRestored(){
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(previousSelection),
                "Original resource-pack selection was not restored");
        for(var item:before.entrySet())
            check(resourceHash(item.getKey()).equals(item.getValue()),"Resource did not restore after disable: "+item.getKey());
        evidence.put("restored_slr_art",slrDimensions.size());
        evidence.put("restored_forgeworks_art",forgeDimensions.size());
        evidence.put("restored_combat_art",combatDimensions.size());
        evidence.put("restored_society_art",societyDimensions.size());
        verifyProtectedComputer();
        evidence.put("restored_resources",before.size());
        evidence.put("restored",true);
    }

    private static ResourceLocation id(String path){
        String[] parts=path.split("/",3);
        return ResourceLocation.fromNamespaceAndPath(parts[1],parts[2]);
    }
    private String resourceHash(String path){
        var result=mc.getResourceManager().getResource(id(path));
        if(result.isEmpty())return "missing";
        try(var stream=result.get().open()){return hash(stream.readAllBytes());}
        catch(IOException error){throw new IllegalStateException("Cannot read resource "+path,error);}
    }
    private static String hash(byte[] bytes){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
}
