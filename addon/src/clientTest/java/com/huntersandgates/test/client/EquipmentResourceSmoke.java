package com.huntersandgates.test.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipFile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Disposable, actual equipment models and native pack reload; no gameplay changes. */
final class EquipmentResourceSmoke {
    static final String FILE="HG-Equipment-Pilot.zip",ID="file/"+FILE;
    static final List<String> MATERIALS=List.of("iron","diamond","netherite");
    static final List<String> ITEMS=List.of("sword","helmet","chestplate","leggings","boots");
    private final Minecraft mc;
    private final Map<String,String> before=new LinkedHashMap<>(),expected=new LinkedHashMap<>();
    private final Map<String,Object> evidence=new LinkedHashMap<>();
    private volatile List<UUID> stands=List.of();
    private final Set<UUID> rendered=new HashSet<>();
    private List<String> prior;
    private CompletableFuture<Void> reload;
    EquipmentResourceSmoke(Minecraft mc){this.mc=mc;}
    Map<String,Object> evidence(){return Map.copyOf(evidence);}
    private static void check(boolean yes,String message){if(!yes)throw new IllegalStateException(message);}
    private static ResourceLocation id(String path){
        return ResourceLocation.withDefaultNamespace(path.substring("assets/minecraft/".length()));
    }
    private static String hash(byte[] bytes){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static String path(String material,String piece){return "assets/minecraft/textures/item/"+material+"_"+piece+".png";}
    private static Set<String> paths(){
        Set<String> result=new HashSet<>();
        for(String material:MATERIALS){
            for(String item:ITEMS)result.add(path(material,item));
            for(int i=1;i<=2;i++)result.add("assets/minecraft/textures/models/armor/"+material+"_layer_"+i+".png");
        }
        return result;
    }
    private String resourceHash(String path){
        try(var in=mc.getResourceManager().getResource(id(path)).orElseThrow(
                ()->new IllegalStateException("Missing native equipment resource: "+path)).open()){
            return hash(in.readAllBytes());
        }catch(IOException error){throw new IllegalStateException(error);}
    }
    private static ItemStack stack(String material,String item){
        var key=ResourceLocation.withDefaultNamespace(material+"_"+item);
        check(BuiltInRegistries.ITEM.containsKey(key),"Missing native item "+key);
        return new ItemStack(BuiltInRegistries.ITEM.get(key));
    }
    private static List<EquipmentSlot> slots(){
        return List.of(EquipmentSlot.MAINHAND,EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
    }
    void spawn(ServerPlayer p){
        var world=p.serverLevel();
        var list=new ArrayList<UUID>();
        for(int i=0;i<MATERIALS.size();i++){
            var stand=new ArmorStand(world,.5+(i-1)*1.55,81,5.5);
            stand.setNoGravity(true);stand.setShowArms(true);stand.setNoBasePlate(true);
            stand.setYRot(180);stand.setYBodyRot(180);
            for(int j=0;j<ITEMS.size();j++)stand.setItemSlot(slots().get(j),stack(MATERIALS.get(i),ITEMS.get(j)));
            check(world.addFreshEntity(stand),"Cannot add equipment fixture stand");
            list.add(stand.getUUID());
        }
        stands=List.copyOf(list);
        p.connection.teleport(.5,81,.5,0,0);
        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    }
    boolean visible(){
        if(mc.level==null||mc.player==null||stands.size()!=3||mc.player.position().distanceToSqr(
                new net.minecraft.world.phys.Vec3(.5,81,.5))>.04)return false;
        for(int i=0;i<stands.size();i++){
            final UUID expectedId=stands.get(i);
            ArmorStand stand=null;
            for(var entity:mc.level.entitiesForRendering())
                if(entity.getUUID().equals(expectedId)&&entity instanceof ArmorStand s){stand=s;break;}
            if(stand==null||!stand.isShowArms()||!mc.player.hasLineOfSight(stand))return false;
            for(int j=0;j<ITEMS.size();j++)
                if(!ItemStack.isSameItemSameComponents(stand.getItemBySlot(slots().get(j)),stack(MATERIALS.get(i),ITEMS.get(j))))return false;
        }
        return true;
    }
    void observed(RenderLivingEvent.Post<?,?> event){
        if(event.getEntity() instanceof ArmorStand&&event.getRenderer() instanceof ArmorStandRenderer
                &&stands.contains(event.getEntity().getUUID()))rendered.add(event.getEntity().getUUID());
    }
    void resetRenderObservation(){rendered.clear();}
    boolean renderedAll(){return stands.size()==3&&rendered.containsAll(stands)&&visible();}
    void recordRendered(String key){check(renderedAll(),"Actual equipped armor stand renderer not observed");evidence.put(key,rendered.size());}
    void enable(){
        var repo=mc.getResourcePackRepository();repo.reload();
        prior=List.copyOf(repo.getSelectedIds());
        check(repo.getAvailableIds().contains(ID)&&!prior.contains(ID),"Equipment pilot missing or preselected");
        Path file=mc.gameDirectory.toPath().resolve("resourcepacks").resolve(FILE);
        try(var archive=new ZipFile(file.toFile())){
            var entries=archive.entries();
            while(entries.hasMoreElements()){
                var e=entries.nextElement();String name=e.getName();
                if(name.equals("pack.png")||name.equals("pack.mcmeta"))continue;
                check(!e.isDirectory()&&paths().contains(name)&&!expected.containsKey(name),"Unexpected equipment pilot member "+name);
                try(var in=archive.getInputStream(e)){expected.put(name,hash(in.readAllBytes()));}
                before.put(name,resourceHash(name));
                check(!before.get(name).equals(expected.get(name)),"Pilot texture identical to source");
            }
        }catch(IOException error){throw new IllegalStateException(error);}
        check(expected.keySet().equals(paths()),"Incomplete equipment pilot");
        var selected=new ArrayList<>(prior);selected.add(ID);repo.setSelected(selected);
        reload=mc.reloadResourcePacks();
    }
    boolean reloadComplete(){
        if(reload==null||!reload.isDone()||mc.getOverlay()!=null)return false;
        reload.join();return true;
    }
    void verifyActive(){
        check(mc.getResourcePackRepository().getSelectedIds().contains(ID),"Equipment pilot not selected");
        for(var e:expected.entrySet()){
            var loaded=mc.getResourceManager().getResource(id(e.getKey())).orElseThrow();
            check(loaded.sourcePackId().equals(ID)&&resourceHash(e.getKey()).equals(e.getValue()),
                    "Equipment resource source/hash mismatch "+e.getKey());
        }
        int sprites=0;
        for(String material:MATERIALS)for(String item:ITEMS){
            var model=mc.getItemRenderer().getModel(stack(material,item),mc.level,mc.player,0);
            var quads=new ArrayList<>(model.getQuads(null,null,RandomSource.create(42)));
            for(Direction dir:Direction.values())quads.addAll(model.getQuads(null,dir,RandomSource.create(42)));
            var target=ResourceLocation.withDefaultNamespace("item/"+material+"_"+item);
            check(quads.stream().anyMatch(q->q.getSprite().contents().name().equals(target)
                    &&q.getSprite().contents().width()==64&&q.getSprite().contents().height()==64),
                    "Missing actual baked equipment sprite "+target);
            sprites++;
        }
        evidence.put("loaded_resources",expected.size());evidence.put("baked_item_sprites",sprites);
        evidence.put("worn_layer_resources",6);
        resetRenderObservation();
    }
    void disable(){
        mc.getResourcePackRepository().setSelected(prior);
        reload=mc.reloadResourcePacks();
    }
    void verifyRestored(){
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(prior),"Equipment pack selection not restored");
        for(var e:before.entrySet())check(resourceHash(e.getKey()).equals(e.getValue()),"Native equipment resource not restored: "+e.getKey());
        evidence.put("restored_resources",before.size());
        evidence.put("selection_restored",true);
        resetRenderObservation();
    }
    void compareFrames(Path output){
        try(var before=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("equipment_pilot_before.png")));
            var active=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("equipment_pilot_active.png")));
            var restored=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("equipment_pilot_restored.png")))){
            int w=before.getWidth(),h=before.getHeight();
            check(w==active.getWidth()&&h==active.getHeight()&&w==restored.getWidth()&&h==restored.getHeight(),"Fixture viewport changed");
            int change=0,revert=0;
            // Static equipped stands occupy the central world region. Exclude HUD.
            for(int y=h/5;y<4*h/5;y+=2)for(int x=w/5;x<4*w/5;x+=2){
                int a=before.getPixelRGBA(x,y),b=active.getPixelRGBA(x,y),c=restored.getPixelRGBA(x,y);
                if(delta(a,b)>=24){change++;if(delta(a,c)<12)revert++;}
            }
            check(change>=120&&revert>=change*.50,"Equipped artwork pixel change/restore not proven: "+change+"/"+revert);
            evidence.put("changed_world_pixels",change);evidence.put("restored_world_pixels",revert);
        }catch(IOException error){throw new IllegalStateException(error);}
    }
    private static int delta(int a,int b){
        int d=0;for(int shift=0;shift<=16;shift+=8)d=Math.max(d,Math.abs((a>>shift&255)-(b>>shift&255)));
        return d;
    }
    void discard(ServerPlayer p){
        for(UUID uuid:stands){
            var e=p.serverLevel().getEntity(uuid);
            check(e instanceof ArmorStand,"Equipment fixture stand lost");
            e.discard();
        }
    }
    boolean removed(){
        if(mc.level==null)return false;
        for(var e:mc.level.entitiesForRendering())if(stands.contains(e.getUUID()))return false;
        evidence.put("fixture_removed",true);stands=List.of();rendered.clear();return true;
    }
}
