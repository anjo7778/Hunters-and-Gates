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
    private List<String> priorGlow;
    private final Map<ResourceLocation,String> glowHashes=new LinkedHashMap<>();
    private long glowFrame;
    private com.huntersandgates.appearance.VisualQuality priorQuality;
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
        if(ShaderSmokeEnvironment.visibleWorldPass()&&event.getEntity() instanceof ArmorStand&&event.getRenderer() instanceof ArmorStandRenderer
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
    private static final String WEAPON_FILE="HG-Weapon-Glow-Pilot.zip",WEAPON_ID="file/"+WEAPON_FILE;
    private List<String> weaponPrior;
    private final Map<ResourceLocation,String> weaponExpected=new LinkedHashMap<>(),weaponBefore=new LinkedHashMap<>();
    private final Map<String,float[]> weaponTransforms=new LinkedHashMap<>();
    private String weaponHash(ResourceLocation id){
        var loaded=mc.getResourceManager().getResource(id);
        if(loaded.isEmpty())return "missing";
        try(var in=loaded.get().open()){return hash(in.readAllBytes());}
        catch(IOException error){throw new IllegalStateException(error);}
    }
    private static ResourceLocation swordModel(String m){return ResourceLocation.withDefaultNamespace("models/item/"+m+"_sword.json");}
    private static ResourceLocation swordTexture(String m,String layer){
        return ResourceLocation.fromNamespaceAndPath("huntersgates","textures/item/equipment/pilot/"+m+"_sword_"+layer+".png");
    }
    private net.minecraft.client.resources.model.BakedModel sword(String m){
        return mc.getItemRenderer().getModel(stack(m,"sword"),mc.level,mc.player,0);
    }
    private void captureTransforms(String m,boolean verify){
        var model=sword(m);
        for(var context:net.minecraft.world.item.ItemDisplayContext.values()){
            boolean left=context==net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                    ||context==net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            var pose=new com.mojang.blaze3d.vertex.PoseStack();
            model.applyTransform(context,pose,left);
            float[] matrix=pose.last().pose().get(new float[16]);
            String key=m+":"+context.name();
            if(!verify)weaponTransforms.put(key,matrix);
            else{
                var before=weaponTransforms.get(key);
                for(int i=0;i<16;i++)check(Math.abs(matrix[i]-before[i])<.0001f,
                        "Native handheld transform changed: "+key);
            }
        }
    }
    void beginWeaponGlow(){
        var repo=mc.getResourcePackRepository();
        weaponPrior=List.copyOf(repo.getSelectedIds());
        check(weaponPrior.contains(ID)&&repo.getAvailableIds().contains(WEAPON_ID)
                &&!weaponPrior.contains(WEAPON_ID),"Weapon glow pack not available or already selected");
        for(String m:MATERIALS){
            captureTransforms(m,false);
            var id=swordModel(m);
            // The pilot only replaces the reviewed vanilla simple handheld model.
            // Refuse a pre-existing custom model in this disposable fixture.
            try(var in=mc.getResourceManager().getResource(id).orElseThrow().openAsReader()){
                var json=com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
                check("minecraft:item/handheld".equals(json.get("parent").getAsString())
                        &&!json.has("overrides")&&!json.has("loader")&&!json.has("display"),
                        "Unexpected native sword model: "+m);
            }catch(IOException error){throw new IllegalStateException(error);}
        }
        var paths=new LinkedHashMap<String,ResourceLocation>();
        for(String m:MATERIALS){
            var model=swordModel(m);paths.put("assets/minecraft/"+model.getPath(),model);
            for(String layer:List.of("base","glow")){
                var tex=swordTexture(m,layer);paths.put("assets/huntersgates/"+tex.getPath(),tex);
            }
        }
        try(var z=new ZipFile(mc.gameDirectory.toPath().resolve("resourcepacks").resolve(WEAPON_FILE).toFile())){
            check(z.size()==11&&z.stream().allMatch(e->paths.containsKey(e.getName())
                    ||e.getName().equals("pack.png")||e.getName().equals("pack.mcmeta")),"Unexpected weapon glow pack contents");
            for(var entry:paths.entrySet()){
                try(var in=z.getInputStream(z.getEntry(entry.getKey()))){weaponExpected.put(entry.getValue(),hash(in.readAllBytes()));}
                weaponBefore.put(entry.getValue(),weaponHash(entry.getValue()));
            }
        }catch(IOException error){throw new IllegalStateException(error);}
        var selected=new ArrayList<>(weaponPrior);selected.add(WEAPON_ID);
        repo.setSelected(selected);reload=mc.reloadResourcePacks();
    }
    void verifyWeaponGlow(){
        for(var e:weaponExpected.entrySet()){
            var loaded=mc.getResourceManager().getResource(e.getKey()).orElseThrow();
            check(loaded.sourcePackId().equals(WEAPON_ID)&&weaponHash(e.getKey()).equals(e.getValue()),
                    "Weapon glow source/hash mismatch "+e.getKey());
        }
        for(var e:expected.entrySet())check(resourceHash(e.getKey()).equals(e.getValue()),"Weapon pack changed original pilot artwork");
        int baseQuads=0,glowQuads=0;
        var quadCounts=new LinkedHashMap<String,Integer>();
        for(String m:MATERIALS){
            captureTransforms(m,true);
            var model=sword(m);
            var original=ResourceLocation.fromNamespaceAndPath("huntersgates","item/equipment/pilot/"+m+"_sword_base");
            var glow=ResourceLocation.fromNamespaceAndPath("huntersgates","item/equipment/pilot/"+m+"_sword_glow");
            int normal=0,bright=0;
            for(var pass:model.getRenderPasses(stack(m,"sword"),true)){
                var quads=new ArrayList<>(pass.getQuads(null,null,RandomSource.create(42)));
                for(Direction dir:Direction.values())quads.addAll(pass.getQuads(null,dir,RandomSource.create(42)));
                for(var quad:quads){
                    var sprite=quad.getSprite().contents();
                    boolean isBase=sprite.name().equals(original),isGlow=sprite.name().equals(glow);
                    check(isBase||isGlow,"Unreviewed weapon layer sprite: "+sprite.name());
                    check(sprite.width()==64&&sprite.height()==64,"Weapon layer sprite size changed");
                    int[] data=quad.getVertices();int stride=data.length/4;
                    check(stride>=8&&data.length==stride*4,"Unexpected baked vertex format");
                    for(int i=0;i<4;i++){
                        int light=data[i*stride+6];
                        if(isGlow)check((light&0x00F000F0)==0x00F000F0,"Glow quad lacks both baked light channels");
                        else check((light&0x00F000F0)==0,"Ordinary material incorrectly baked fullbright");
                    }
                    if(isGlow)bright++;else normal++;
                }
            }
            check(normal>=2&&bright>=2,"Missing independently baked sword layers "+m);
            baseQuads+=normal;glowQuads+=bright;quadCounts.put(m,bright);
        }
        evidence.put("weapon_glow_resources",weaponExpected.size());
        evidence.put("weapon_glow_base_quads",baseQuads);
        evidence.put("weapon_glow_fullbright_quads",glowQuads);
        evidence.put("weapon_glow_per_sword",quadCounts);
        evidence.put("weapon_glow_transform_count",weaponTransforms.size());
        resetRenderObservation();
    }
    void removeWeaponGlow(){
        mc.getResourcePackRepository().setSelected(weaponPrior);reload=mc.reloadResourcePacks();
    }
    void verifyWeaponRestored(){
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(weaponPrior),"Weapon glow selection not restored");
        for(var e:weaponBefore.entrySet())check(weaponHash(e.getKey()).equals(e.getValue()),"Weapon resource not restored");
        for(String m:MATERIALS)captureTransforms(m,true);
        for(var e:expected.entrySet())check(resourceHash(e.getKey()).equals(e.getValue()),"Weapon opt-out changed base pilot");
        evidence.put("weapon_glow_restored_resources",weaponBefore.size());
        resetRenderObservation();
    }
    void darkenWeaponFixture(ServerPlayer p){p.serverLevel().setDayTime(18000);}
    void restoreWeaponDay(ServerPlayer p){p.serverLevel().setDayTime(6000);}
    void compareWeaponFrames(Path output){
        try(var before=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("weapon_glow_dark_base.png")));
            var active=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("weapon_glow_dark_active.png")));
            var restored=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("weapon_glow_dark_restored.png")))){
            int w=before.getWidth(),h=before.getHeight();
            check(w==active.getWidth()&&h==active.getHeight()&&w==restored.getWidth()&&h==restored.getHeight(),"Weapon fixture viewport changed");
            int brighter=0,reverted=0;
            for(int y=h/5;y<4*h/5;y++)for(int x=w/5;x<4*w/5;x++){
                int a=before.getPixelRGBA(x,y),b=active.getPixelRGBA(x,y);
                int oldMax=Math.max(a&255,Math.max(a>>8&255,a>>16&255));
                int newMax=Math.max(b&255,Math.max(b>>8&255,b>>16&255));
                if(newMax-oldMax>=20&&delta(a,b)>=24){
                    brighter++;
                    if(delta(a,restored.getPixelRGBA(x,y))<16)reverted++;
                }
            }
            check(brighter>=15&&reverted>=brighter*.5,"No reversible visible sword glow: "+brighter+"/"+reverted);
            evidence.put("weapon_glow_brighter_pixels",brighter);
            evidence.put("weapon_glow_reverted_pixels",reverted);
        }catch(IOException error){throw new IllegalStateException(error);}
    }

    private static com.huntersandgates.client.appearance.NativeArmorGlow.Receipt glowReceipt(){
        return com.huntersandgates.client.appearance.NativeArmorGlow.lastReceipt();
    }
    void darken(ServerPlayer p){p.serverLevel().setDayTime(18000);}
    void restoreDay(ServerPlayer p){p.serverLevel().setDayTime(6000);}
    void beginGlow(){
        var repo=mc.getResourcePackRepository();
        priorGlow=List.copyOf(repo.getSelectedIds());
        String pack=com.huntersandgates.client.appearance.NativeArmorGlow.GLOW_PACK;
        check(priorGlow.contains(ID)&&repo.getAvailableIds().contains(pack)&&!priorGlow.contains(pack),
                "Independent glow pack not available or already enabled");
        priorQuality=com.huntersandgates.client.appearance.ClientVisualSettings.quality();
        check(com.huntersandgates.client.appearance.ClientVisualSettings.set(
                com.huntersandgates.appearance.VisualQuality.HIGH),"Cannot set test glow quality");
        Path file=mc.gameDirectory.toPath().resolve("resourcepacks").resolve("HG-Equipment-Glow-Pilot.zip");
        try(var archive=new ZipFile(file.toFile())){
            var names=new HashSet<String>();
            for(String m:MATERIALS)for(int layer=1;layer<=2;layer++){
                String path="textures/appearance/equipment/pilot/"+m+"_layer_"+layer+".png";
                var resource=ResourceLocation.fromNamespaceAndPath("huntersgates",path);
                String entry="assets/huntersgates/"+path;names.add(entry);
                check(mc.getResourceManager().getResource(resource).isEmpty(),"Glow mask unexpectedly supplied before opt-in");
                try(var in=archive.getInputStream(archive.getEntry(entry))){
                    glowHashes.put(resource,hash(in.readAllBytes()));
                }
            }
            names.add("pack.mcmeta");names.add("pack.png");
            check(archive.size()==names.size()&&archive.stream().allMatch(e->names.contains(e.getName())),
                    "Unexpected glow pilot content");
        }catch(IOException error){throw new IllegalStateException(error);}
        var selected=new ArrayList<>(priorGlow);selected.add(pack);
        repo.setSelected(selected);reload=mc.reloadResourcePacks();
    }
    void verifyGlowResources(){
        var manager=mc.getResourceManager();
        for(var e:glowHashes.entrySet()){
            var resource=manager.getResource(e.getKey()).orElseThrow();
            check(resource.sourcePackId().equals(com.huntersandgates.client.appearance.NativeArmorGlow.GLOW_PACK),
                    "Glow mask is not from the opt-in pack");
            try(var in=resource.open()){check(hash(in.readAllBytes()).equals(e.getValue()),"Glow mask hash changed");}
            catch(IOException error){throw new IllegalStateException(error);}
        }
        for(var e:expected.entrySet())check(resourceHash(e.getKey()).equals(e.getValue()),
                "Glow selection changed base artwork");
        evidence.put("glow_masks",glowHashes.size());glowFrame=glowReceipt().frame();
    }
    boolean glowRendered(){
        var r=glowReceipt();
        if(r.frame()<=glowFrame+2||r.overlays()<12||r.minimumBlockLight()>7||r.masks().size()!=6)return false;
        for(String m:MATERIALS)for(int layer=1;layer<=2;layer++){
            int n=r.masks().getOrDefault("huntersgates:textures/appearance/equipment/pilot/"+m+"_layer_"+layer+".png",0);
            if(n<(layer==1?3:1))return false;
        }
        return visible();
    }
    void recordGlow(){
        check(glowRendered(),"Native fullbright armor layers not observed");
        var r=glowReceipt();
        evidence.put("glow_native_overlays",r.overlays());
        evidence.put("glow_base_block_light",r.minimumBlockLight());
        evidence.put("glow_native_masks",r.masks());
    }
    void setGlowLow(){
        check(com.huntersandgates.client.appearance.ClientVisualSettings.set(
                com.huntersandgates.appearance.VisualQuality.LOW),"Cannot set Low quality");
        glowFrame=glowReceipt().frame();
    }
    boolean glowAbsent(){
        var r=glowReceipt();
        return r.frame()>glowFrame+2&&r.overlays()==0&&r.masks().isEmpty()&&visible();
    }
    void recordGlowLow(){
        check(glowAbsent(),"Low quality still submits optional glow");
        evidence.put("glow_low_disabled",true);
    }
    void removeGlow(){
        check(com.huntersandgates.client.appearance.ClientVisualSettings.set(
                com.huntersandgates.appearance.VisualQuality.HIGH),"Cannot restore High for opt-out check");
        mc.getResourcePackRepository().setSelected(priorGlow);
        reload=mc.reloadResourcePacks();
    }
    void verifyGlowRemoved(){
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(priorGlow),"Glow selection failed to restore");
        for(var id:glowHashes.keySet())check(mc.getResourceManager().getResource(id).isEmpty(),"Glow mask remains after opt-out");
        for(var e:expected.entrySet())check(resourceHash(e.getKey()).equals(e.getValue()),"Glow opt-out changed base artwork");
        glowFrame=glowReceipt().frame();
    }
    void recordGlowRemoved(){
        check(glowAbsent(),"Glow still submitted with only the base pack enabled");
        evidence.put("glow_optout_disabled",true);
        check(com.huntersandgates.client.appearance.ClientVisualSettings.set(priorQuality),"Cannot restore prior quality");
    }
    void compareGlowFrames(Path output){
        try(var before=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("equipment_glow_dark_base.png")));
            var active=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("equipment_glow_dark_active.png")));
            var low=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("equipment_glow_dark_low.png")));
            var restored=com.mojang.blaze3d.platform.NativeImage.read(Files.newInputStream(output.resolve("equipment_glow_dark_restored.png")))){
            int w=before.getWidth(),h=before.getHeight();
            for(var image:List.of(active,low,restored))check(w==image.getWidth()&&h==image.getHeight(),"Glow fixture viewport changed");
            int changes=0,lowRevert=0,removedRevert=0;
            for(int y=h/5;y<4*h/5;y++)for(int x=w/5;x<4*w/5;x++){
                int a=before.getPixelRGBA(x,y),b=active.getPixelRGBA(x,y);
                // Require actual brighter accent pixels, not just a changed screenshot.
                int oldMax=Math.max(a&255,Math.max(a>>8&255,a>>16&255));
                int newMax=Math.max(b&255,Math.max(b>>8&255,b>>16&255));
                if(delta(a,b)<28||newMax-oldMax<25)continue;
                changes++;
                if(delta(a,low.getPixelRGBA(x,y))<16)lowRevert++;
                if(delta(a,restored.getPixelRGBA(x,y))<16)removedRevert++;
            }
            check(changes>=30&&lowRevert>=changes*.50&&removedRevert>=changes*.50,
                    "Fullbright world pixel difference/opt-out not proven: "+changes+"/"+lowRevert+"/"+removedRevert);
            evidence.put("glow_brightened_pixels",changes);
            evidence.put("glow_low_reverted_pixels",lowRevert);
            evidence.put("glow_removed_reverted_pixels",removedRevert);
        }catch(IOException error){throw new IllegalStateException(error);}
    }
    void prepareCombinedQuality(){
        // Both standalone opt-out tests have already restored their prior
        // selection and captured the exact source hashes/transforms.
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(weaponPrior)
                &&weaponPrior.equals(priorGlow),"Standalone pilot selection was not restored");
        check(com.huntersandgates.client.appearance.ClientVisualSettings.set(
                com.huntersandgates.appearance.VisualQuality.HIGH),"Cannot enable optional armor glow");
    }
    void verifyCombinedResources(){
        verifyWeaponGlow();
        verifyGlowResources();
        var selected=mc.getResourcePackRepository().getSelectedIds();
        check(selected.containsAll(List.of(ID,WEAPON_ID,
                com.huntersandgates.client.appearance.NativeArmorGlow.GLOW_PACK,
                "file/HG-EpicFight-Weapon-Trails.zip")),"Combined equipment packs not all active");
    }
    void recordCombined(){
        check(glowRendered()&&renderedAll(),"Combined native equipped armor/glow rendering missing");
        var r=glowReceipt();
        evidence.put("combined_armor_overlays",r.overlays());
        evidence.put("combined_mask_bindings",r.masks());
        evidence.put("combined_equipped_renderers",rendered.size());
        evidence.put("combined_equipment_resources",expected.size()+weaponExpected.size()+glowHashes.size());
    }
    void verifyCombinedRestored(){
        verifyWeaponRestored();
        verifyGlowRemoved();
    }
    void recordCombinedRestored(){
        check(glowAbsent()&&visible(),"Combined glow did not stop or equipped fixture lost");
        recordGlowRemoved();
        evidence.put("combined_optout_restored",true);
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
            // Fixed 960x540 test viewport, camera at (.5,81,.5), three
            // armor stands at z=5.5, spacing 1.55. Measure the actual head,
            // chest and leggings interiors, not changing clouds, shadows
            // or ground reflections outside those projected regions.
            check(w*9==h*16,"Unexpected equipment fixture aspect ratio");
            int change=0,revert=0;
            var localized=new LinkedHashMap<String,Object>();
            for(int i=0;i<MATERIALS.size();i++){
                double cx=.375+.125*i;
                int changed=0,restoredCount=0;
                for(int y=(int)(h*.45);y<(int)(h*.715);y+=2)
                    for(int x=(int)(w*(cx-.035));x<(int)(w*(cx+.035));x+=2){
                        int a=before.getPixelRGBA(x,y),b=active.getPixelRGBA(x,y),c=restored.getPixelRGBA(x,y);
                        if(delta(a,b)>=24){changed++;if(delta(a,c)<12)restoredCount++;}
                    }
                check(changed>=120&&restoredCount>=changed*.50,
                        "Equipped "+MATERIALS.get(i)+" artwork pixel change/restore not proven: "+changed+"/"+restoredCount);
                localized.put(MATERIALS.get(i),Map.of("changed",changed,"restored",restoredCount));
                change+=changed;revert+=restoredCount;
            }
            evidence.put("equipment_pixel_regions",localized);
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
