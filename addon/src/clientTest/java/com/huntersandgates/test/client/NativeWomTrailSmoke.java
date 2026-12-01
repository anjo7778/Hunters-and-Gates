package com.huntersandgates.test.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.client.animation.property.ClientAnimationProperties;
import yesman.epicfight.api.client.animation.property.TrailInfo;
import yesman.epicfight.client.events.engine.RenderEngine;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Disposable test only: registry-resolved WoM equipment and its own native combo animation. */
public final class NativeWomTrailSmoke {
    static final List<String> AXES=List.of("diamond_greataxe","golden_greataxe","iron_greataxe","netherite_greataxe");
    static final List<String> SIGNATURE=List.of("satsujin","moonless","antitheus");
    static final List<String> ATTACKS=List.of("netherite_greataxe","satsujin","moonless","antitheus");
    static final String AXE_PACK="HG-WoM-Weapon-Trails-Pilot.zip",SIGNATURE_PACK="HG-WoM-Signature-Trails-Pilot.zip";
    private static boolean armed;
    private static String activeWeapon;
    private static Object activeAnimation;
    private static int frameCalls,frameEdges;
    private static double frameMotion;
    private static String frameJoint="";
    private final Minecraft mc;
    private final Map<String,Object> evidence=new LinkedHashMap<>();
    private final Map<String,Object> attacks=new LinkedHashMap<>();
    private final Map<ResourceLocation,String> before=new LinkedHashMap<>(),expected=new LinkedHashMap<>(),owners=new LinkedHashMap<>();
    private final Map<String,TrailInfo> original=new LinkedHashMap<>();
    private final Map<String,String> rendererClasses=new LinkedHashMap<>();
    private final Map<String,Boolean> vanillaFirstPerson=new LinkedHashMap<>();
    private final Map<String,JsonObject> originalSkins=new LinkedHashMap<>();
    private static final List<String> GEAR_PACKS=List.of("file/HG-Equipment-Pilot.zip","file/HG-Equipment-Glow-Pilot.zip","file/HG-Weapon-Glow-Pilot.zip","file/HG-EpicFight-Weapon-Trails.zip");
    private List<String> prior,selectedSix;
    private CompletableFuture<Void> reload;
    private ItemStack savedHand,savedOffhand;
    private boolean savedMode,savedGui;
    private CameraType savedCamera;
    NativeWomTrailSmoke(Minecraft mc){this.mc=mc;}
    Map<String,Object> evidence(){return Map.copyOf(evidence);}
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private static List<String> weapons(){
        var list=new ArrayList<>(AXES);list.addAll(SIGNATURE);return List.copyOf(list);
    }
    private static ResourceLocation itemId(String m){return ResourceLocation.fromNamespaceAndPath("wom",m);}
    private static ResourceLocation skin(String m){return ResourceLocation.fromNamespaceAndPath("wom","item_skins/"+m+".json");}
    private static ResourceLocation texture(String m){
        return ResourceLocation.fromNamespaceAndPath("huntersgates","textures/particle/"
                +(AXES.contains(m)?"wom_pilot/":"wom_signature/")+m+".png");
    }
    private static ItemStack stack(String m){
        var id=itemId(m);
        check(BuiltInRegistries.ITEM.containsKey(id),"Native WoM item registry entry absent: "+id);
        return new ItemStack(BuiltInRegistries.ITEM.get(id));
    }
    private static String hash(byte[] b){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
        catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    private String resourceHash(ResourceLocation id){
        var r=mc.getResourceManager().getResource(id);
        if(r.isEmpty())return "missing";
        try(var in=r.get().open()){return hash(in.readAllBytes());}
        catch(IOException e){throw new IllegalStateException(e);}
    }
    private JsonObject skinJson(String m){
        try(var reader=mc.getResourceManager().getResource(skin(m)).orElseThrow().openAsReader()){
            return JsonParser.parseReader(reader).getAsJsonObject();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    private yesman.epicfight.client.renderer.patched.item.RenderItemBase renderer(String m){
        var result=RenderEngine.getInstance().getItemRenderer(stack(m));
        check(result!=null&&result.trailInfo()!=null,"Native WoM item renderer or trail absent: "+m);
        return result;
    }
    void enable(){
        var repo=mc.getResourcePackRepository();repo.reload();
        prior=List.copyOf(repo.getSelectedIds());
        check(prior.containsAll(GEAR_PACKS),"Four verified gear packs must remain selected during WoM integration");
        var additions=List.of("file/"+AXE_PACK,"file/"+SIGNATURE_PACK);
        check(repo.getAvailableIds().containsAll(additions)&&additions.stream().noneMatch(prior::contains),"WoM packs unavailable or preselected");
        for(String m:weapons()){
            var r=renderer(m);original.put(m,r.trailInfo());rendererClasses.put(m,r.getClass().getName());
            vanillaFirstPerson.put(m,r.forceVanillaFirstPerson());
            originalSkins.put(m,skinJson(m));
        }
        for(String pack:List.of(AXE_PACK,SIGNATURE_PACK)){
            var members=pack.equals(AXE_PACK)?AXES:SIGNATURE;
            try(var z=new ZipFile(mc.gameDirectory.toPath().resolve("resourcepacks").resolve(pack).toFile())){
                check(z.size()==2+2*members.size(),"WoM pilot scope changed: "+pack);
                for(String m:members)for(var id:List.of(skin(m),texture(m))){
                    String path="assets/"+id.getNamespace()+"/"+id.getPath();
                    try(var in=z.getInputStream(z.getEntry(path))){expected.put(id,hash(in.readAllBytes()));}
                    before.put(id,resourceHash(id));owners.put(id,"file/"+pack);
                }
            }catch(IOException e){throw new IllegalStateException(e);}
        }
        check(expected.size()==14,"Incomplete WoM pilot");
        var selected=new ArrayList<>(prior);selected.addAll(additions);selectedSix=List.copyOf(selected);
        repo.setSelected(selected);reload=mc.reloadResourcePacks();
    }
    boolean reloadComplete(){
        if(reload==null||!reload.isDone()||mc.getOverlay()!=null)return false;
        reload.join();return true;
    }
    void verifyActive(){
        for(var e:expected.entrySet()){
            var loaded=mc.getResourceManager().getResource(e.getKey()).orElseThrow();
            check(owners.get(e.getKey()).equals(loaded.sourcePackId())&&resourceHash(e.getKey()).equals(e.getValue()),"WoM pack source/hash mismatch "+e.getKey());
        }
        var skins=new LinkedHashMap<String,Object>();
        for(String m:weapons()){
            var source=originalSkins.get(m);var changed=skinJson(m);
            check(changed.getAsJsonObject("trail").get("texture_path").getAsString().equals(texture(m).toString()),"Incorrect native skin texture path");
            // Compare every native JSON field, including custom nested renderer,
            // afterimage and alternate-hand metadata, except the one art path.
            changed.getAsJsonObject("trail").add("texture_path",source.getAsJsonObject("trail").get("texture_path"));
            check(changed.equals(source),"Native signature skin metadata changed: "+m);
            var r=renderer(m);var a=original.get(m);var b=r.trailInfo();
            check(r.getClass().getName().equals(rendererClasses.get(m))&&r.forceVanillaFirstPerson()==vanillaFirstPerson.get(m),
                    "Native custom weapon renderer replaced: "+m);
            check(texture(m).equals(b.texturePath())&&a.equals(b.unpackAsBuilder().texture(a.texturePath()).create()),
                    "Native resolved trail fields changed: "+m);
            skins.put(m,Map.of("registry",itemId(m).toString(),"renderer",r.getClass().getName(),
                    "texture",b.texturePath().toString(),"lifetime",b.trailLifetime(),
                    "interpolations",b.interpolateCount(),"retained_fields",source.keySet().stream().sorted().toList()));
        }
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(selectedSix),"Six-pack activation order changed");
        evidence.put("loaded_resources",expected.size());evidence.put("native_skins",skins);
    }
    private LocalPlayerPatch patch(){
        var p=EpicFightCapabilities.getEntityPatch(mc.player,LocalPlayerPatch.class);
        check(p!=null,"Actual Epic Fight player patch absent");return p;
    }
    void saveHands(ServerPlayer p){savedHand=p.getMainHandItem().copy();savedOffhand=p.getOffhandItem().copy();}
    void equip(ServerPlayer p,String m){
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.MAIN_HAND,stack(m));
        p.connection.teleport(.5,81,.5,0,0);p.setDeltaMovement(Vec3.ZERO);
    }
    boolean equipped(String m){return mc.player!=null&&mc.player.getMainHandItem().is(stack(m).getItem())&&mc.player.getOffhandItem().isEmpty();}
    void begin(){
        savedMode=patch().isEpicFightMode();savedCamera=mc.options.getCameraType();savedGui=mc.options.hideGui;
        patch().toEpicFightMode(true);mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.options.hideGui=true;
    }
    private AnimationAccessor<? extends AttackAnimation> chosen;
    void arm(String m){
        check(equipped(m)&&patch().isEpicFightMode(),"Native WoM fixture not ready: "+m);
        var combo=patch().getAdvancedHoldingItemCapability(InteractionHand.MAIN_HAND).getAutoAttackMotion(patch());
        // The weapon owns its combo list. Do not substitute a generic sword
        // animation or override an animation-specific trail. Choose a native
        // attack whose item-skin path is actually used by the particle provider.
        var itemTrail=renderer(m).trailInfo();
        chosen=null;
        for(var animation:combo){
            if(animation==null)continue;
            var trails=animation.get().getProperty(ClientAnimationProperties.TRAIL_EFFECT);
            if(trails.isEmpty())continue;
            if(trails.get().stream().anyMatch(t->t.hand()==InteractionHand.MAIN_HAND
                    &&texture(m).equals(itemTrail.overwrite(t).texturePath()))){
                chosen=animation;break;
            }
        }
        check(chosen!=null,"No native auto attack consumes reviewed default trail: "+m);
        activeWeapon=m;activeAnimation=chosen;armed=true;frameCalls=frameEdges=0;frameMotion=0;frameJoint="";
    }
    void attack(){
        check(armed&&equipped(activeWeapon)&&patch().isEpicFightMode(),"Wrong native weapon during trail capture");
        patch().playAnimationSynchronized(chosen,0);
    }
    public static void startFrame(RenderFrameEvent.Pre event){
        frameCalls=frameEdges=0;frameMotion=0;frameJoint="";
    }
    /** Test-only observation of the native particle's actual vertex invocation. */
    public static void observe(Object particle){
        if(!armed||!ShaderSmokeEnvironment.visibleWorldPass()||!particle.getClass().getName().equals("yesman.epicfight.client.particle.AnimationTrailParticle"))return;
        try{
            var type=particle.getClass();var base=type.getSuperclass();
            var ownerField=base.getDeclaredField("owner");var infoField=base.getDeclaredField("trailInfo");
            var edgesField=base.getDeclaredField("trailEdges");var jointField=type.getDeclaredField("joint");
            var animField=type.getDeclaredField("animation");
            for(var f:List.of(ownerField,infoField,edgesField,jointField,animField))if(!f.trySetAccessible())return;
            var owner=(yesman.epicfight.world.capabilities.entitypatch.EntityPatch<?>)ownerField.get(particle);
            var info=(TrailInfo)infoField.get(particle);
            if(owner.getOriginal()!=Minecraft.getInstance().player||!texture(activeWeapon).equals(info.texturePath())
                    ||animField.get(particle)!=activeAnimation)return;
            var joint=(yesman.epicfight.api.animation.Joint)jointField.get(particle);
            var edges=(List<?>)edgesField.get(particle);
            if(joint==null||edges.size()<2||edges.size()>2048)return;
            var a=edges.getFirst();var b=edges.getLast();
            var start=a.getClass().getField("start");var end=a.getClass().getField("end");
            var v1=(Vec3)start.get(a);var v2=(Vec3)start.get(b);
            var t1=(Vec3)end.get(a);var t2=(Vec3)end.get(b);
            double motion=Math.max(v1.distanceTo(v2),t1.distanceTo(t2));
            if(!Double.isFinite(motion)||motion<.04||motion>16)return;
            frameCalls++;frameEdges=Math.max(frameEdges,edges.size());frameMotion=Math.max(frameMotion,motion);frameJoint=joint.getName();
        }catch(ReflectiveOperationException|ClassCastException e){throw new IllegalStateException("Pinned WoM trail observer ABI changed",e);}
    }
    static boolean visibleFrame(){return armed&&frameCalls>0&&frameEdges>=2&&frameMotion>=.04;}
    boolean quiet(){return frameCalls==0;}
    void recordFrame(String name){
        check(visibleFrame()&&name.equals("wom_trail_attack_"+activeWeapon),"Wrong native WoM capture");
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(selectedSix),"All six packs must remain selected for the native attack frame");
        var armor=com.huntersandgates.client.appearance.NativeArmorGlow.animatedReceipt();
        check(armor.baseLayers()>=4&&armor.glowLayers()>=4,"Native WoM attack must retain animated armor glow");
        attacks.put(activeWeapon,Map.of("native_render_calls",frameCalls,"native_edges",frameEdges,"motion_blocks",frameMotion,
                "joint",frameJoint,"texture",texture(activeWeapon).toString(),"animation",String.valueOf(activeAnimation),
                "armor_base_layers",armor.baseLayers(),"armor_glow_layers",armor.glowLayers(),
                "equipment_packs",java.util.stream.Stream.concat(GEAR_PACKS.stream(),java.util.stream.Stream.of("file/"+AXE_PACK,"file/"+SIGNATURE_PACK)).toList()));
        evidence.put("native_attacks",Map.copyOf(attacks));
    }
    void disarm(){check(quiet(),"Native WoM trail still drawing after natural expiry");armed=false;activeWeapon=null;activeAnimation=null;}
    void finish(){
        check(attacks.keySet().containsAll(ATTACKS),"Incomplete native attack evidence");
        if(!savedMode)patch().toVanillaMode(true);
        mc.options.setCameraType(savedCamera);mc.options.hideGui=savedGui;
    }
    void restoreHands(ServerPlayer p){p.setItemInHand(InteractionHand.MAIN_HAND,savedHand);p.setItemInHand(InteractionHand.OFF_HAND,savedOffhand);}
    void disable(){mc.getResourcePackRepository().setSelected(prior);reload=mc.reloadResourcePacks();}
    void verifyRestored(){
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(prior),"WoM prior pack order not restored");
        for(var e:before.entrySet())check(resourceHash(e.getKey()).equals(e.getValue()),"WoM original resource not restored: "+e.getKey());
        for(String m:weapons()){
            var r=renderer(m);
            check(r.getClass().getName().equals(rendererClasses.get(m))&&r.trailInfo().equals(original.get(m))
                    &&skinJson(m).equals(originalSkins.get(m)),"Original WoM native renderer or skin not restored: "+m);
        }
        evidence.put("restored_resources",before.size());evidence.put("native_skins_restored",true);
    }
}
