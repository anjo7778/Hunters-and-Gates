package com.huntersandgates.test.client;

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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import yesman.epicfight.api.client.animation.property.TrailInfo;
import yesman.epicfight.client.events.engine.RenderEngine;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Disposable native renderer/attack/particle verification only. */
public final class NativeEpicTrailSmoke {
    private static final String FILE="HG-EpicFight-Weapon-Trails.zip",ID="file/"+FILE;
    private static final Map<String,int[]> COLORS=Map.of("iron",new int[]{156,212,255},
            "diamond",new int[]{128,255,226},"netherite",new int[]{255,91,104});
    private static boolean armed;
    private static int frameDraws,frameEdges;
    private static double frameMotion;
    private static String frameJoint="";
    private final Minecraft mc;
    private final Map<String,Object> evidence=new LinkedHashMap<>();
    private final Map<ResourceLocation,String> before=new LinkedHashMap<>(),expected=new LinkedHashMap<>();
    private final Map<String,TrailInfo> original=new LinkedHashMap<>();
    private List<String> prior;
    private CompletableFuture<Void> reload;
    private ItemStack priorHand;
    private boolean priorMode;
    NativeEpicTrailSmoke(Minecraft mc){this.mc=mc;}
    Map<String,Object> evidence(){return Map.copyOf(evidence);}
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private static ResourceLocation skin(String m){return ResourceLocation.withDefaultNamespace("item_skins/"+m+"_sword.json");}
    private static ResourceLocation texture(String m){return ResourceLocation.fromNamespaceAndPath("huntersgates","textures/particle/weapon_trails/"+m+".png");}
    private static ItemStack stack(String m){
        return new ItemStack(switch(m){case "iron"->Items.IRON_SWORD;case "diamond"->Items.DIAMOND_SWORD;default->Items.NETHERITE_SWORD;});
    }
    private static String hash(byte[] b){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
        catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    private String hashResource(ResourceLocation id){
        var r=mc.getResourceManager().getResource(id);
        if(r.isEmpty())return "missing";
        try(var in=r.get().open()){return hash(in.readAllBytes());}
        catch(IOException e){throw new IllegalStateException(e);}
    }
    private TrailInfo info(String m){
        var renderer=RenderEngine.getInstance().getItemRenderer(stack(m));
        check(renderer!=null&&renderer.trailInfo()!=null,"Missing native Epic Fight sword skin "+m);
        return renderer.trailInfo();
    }
    private List<String> combinedSelection=List.of();
    void enableCombined(){
        var repo=mc.getResourcePackRepository();repo.reload();
        prior=List.copyOf(repo.getSelectedIds());
        var additions=List.of("file/HG-Weapon-Glow-Pilot.zip","file/HG-Equipment-Glow-Pilot.zip",ID);
        check(prior.contains("file/HG-Equipment-Pilot.zip")&&repo.getAvailableIds().containsAll(additions)
                &&additions.stream().noneMatch(prior::contains),"Combined equipment packs unavailable or preselected");
        try(var zip=new ZipFile(mc.gameDirectory.toPath().resolve("resourcepacks").resolve(FILE).toFile())){
            for(String m:COLORS.keySet()){
                original.put(m,info(m));
                for(var resource:List.of(skin(m),texture(m))){
                    String path="assets/"+resource.getNamespace()+"/"+resource.getPath();
                    try(var in=zip.getInputStream(zip.getEntry(path))){expected.put(resource,hash(in.readAllBytes()));}
                    before.put(resource,hashResource(resource));
                }
            }
            check(zip.size()==8&&expected.size()==6,"Unexpected trail pack scope");
        }catch(IOException e){throw new IllegalStateException(e);}
        var selected=new ArrayList<>(prior);selected.addAll(additions);
        combinedSelection=List.copyOf(selected);repo.setSelected(selected);reload=mc.reloadResourcePacks();
    }
    boolean reloadComplete(){
        if(reload==null||!reload.isDone()||mc.getOverlay()!=null)return false;
        reload.join();return true;
    }
    private static boolean matches(TrailInfo t,String m){
        if(t==null||!texture(m).equals(t.texturePath()))return false;
        var rgb=COLORS.get(m);
        return Math.abs(t.rCol()-rgb[0]/255f)<.003&&Math.abs(t.gCol()-rgb[1]/255f)<.003
                &&Math.abs(t.bCol()-rgb[2]/255f)<.003&&t.blockLight()==15&&t.skyLight()==15;
    }
    void verifyActive(){
        var receipts=new LinkedHashMap<String,Object>();
        for(var e:expected.entrySet()){
            var r=mc.getResourceManager().getResource(e.getKey()).orElseThrow();
            check(ID.equals(r.sourcePackId())&&hashResource(e.getKey()).equals(e.getValue()),"Trail resource not loaded from pilot");
        }
        for(String m:COLORS.keySet()){
            var a=original.get(m);var b=info(m);
            check(matches(b,m),"Native skin loader ignored color/texture/light: "+m);
            check(a.start().equals(b.start())&&a.end().equals(b.end())&&a.trailLifetime()==b.trailLifetime()
                    &&a.interpolateCount()==b.interpolateCount()&&a.particle()==b.particle(),"Native trail anchors or lifecycle changed");
            receipts.put(m,Map.of("texture",b.texturePath().toString(),"lifetime",b.trailLifetime(),
                    "interpolations",b.interpolateCount(),"light",b.blockLight()+"/"+b.skyLight()));
        }
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(combinedSelection),"Combined pack order changed");
        evidence.put("native_skins",receipts);evidence.put("loaded_resources",expected.size());
    }
    private LocalPlayerPatch patch(){
        var p=EpicFightCapabilities.getEntityPatch(mc.player,LocalPlayerPatch.class);
        check(p!=null,"Actual Epic Fight player patch absent");return p;
    }
    void equip(ServerPlayer p){
        priorHand=p.getMainHandItem().copy();
        p.setItemInHand(InteractionHand.MAIN_HAND,stack("netherite"));
        p.connection.teleport(.5,81,.5,0,0);
    }
    boolean equipped(){return mc.player!=null&&mc.player.getMainHandItem().is(Items.NETHERITE_SWORD);}
    void arm(){
        priorMode=patch().isEpicFightMode();patch().toEpicFightMode(true);
        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        mc.options.hideGui=true;armed=true;frameDraws=frameEdges=0;frameMotion=0;
    }
    void attack(){
        check(equipped()&&patch().isEpicFightMode(),"Actual sword fixture not ready");
        patch().playAnimationSynchronized(Animations.SWORD_AUTO1,0);
    }
    public static void startFrame(RenderFrameEvent.Pre event){frameDraws=frameEdges=0;frameMotion=0;frameJoint="";}
    /** Observe only when the native particle executes its first actual vertex call. */
    public static void observe(Object particle){
        if(!armed||!ShaderSmokeEnvironment.visibleWorldPass()||!particle.getClass().getName().equals("yesman.epicfight.client.particle.AnimationTrailParticle"))return;
        try{
            var base=particle.getClass().getSuperclass();
            var ownerField=base.getDeclaredField("owner");var infoField=base.getDeclaredField("trailInfo");
            var edgeField=base.getDeclaredField("trailEdges");var jointField=particle.getClass().getDeclaredField("joint");
            var animationField=particle.getClass().getDeclaredField("animation");
            for(var field:List.of(ownerField,infoField,edgeField,jointField,animationField))if(!field.trySetAccessible())return;
            var owner=(yesman.epicfight.world.capabilities.entitypatch.EntityPatch<?>)ownerField.get(particle);
            var info=(TrailInfo)infoField.get(particle);
            if(owner.getOriginal()!=Minecraft.getInstance().player||!matches(info,"netherite")
                    ||animationField.get(particle)!=Animations.SWORD_AUTO1)return;
            var joint=(yesman.epicfight.api.animation.Joint)jointField.get(particle);
            var edges=(List<?>)edgeField.get(particle);
            if(joint==null||edges.size()<2||edges.size()>128)return;
            var a=edges.getFirst();var b=edges.getLast();
            var start=a.getClass().getField("start");var end=a.getClass().getField("end");
            var v1=(net.minecraft.world.phys.Vec3)start.get(a);var v2=(net.minecraft.world.phys.Vec3)start.get(b);
            var t1=(net.minecraft.world.phys.Vec3)end.get(a);var t2=(net.minecraft.world.phys.Vec3)end.get(b);
            double movement=Math.max(v1.distanceTo(v2),t1.distanceTo(t2));
            if(!Double.isFinite(movement)||movement<.04||movement>8)return;
            frameDraws++;frameEdges=Math.max(frameEdges,edges.size());frameMotion=Math.max(frameMotion,movement);frameJoint=joint.getName();
        }catch(ReflectiveOperationException|ClassCastException e){throw new IllegalStateException("Pinned trail observer ABI changed",e);}
    }
    static boolean visibleFrame(){return armed&&frameDraws>0&&frameEdges>=2&&frameMotion>=.04;}
    void recordFrame(){
        check(visibleFrame(),"No actual native animated trail vertex call");
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(combinedSelection),
                "Native attack screenshot did not retain all four equipment packs");
        var active=List.of("file/HG-Equipment-Pilot.zip","file/HG-Weapon-Glow-Pilot.zip",
                "file/HG-Equipment-Glow-Pilot.zip",ID);
        check(combinedSelection.containsAll(active),"Missing combined equipment pack in actual trail frame");
        evidence.put("combined_attack_packs",active);
        evidence.put("native_render_calls",frameDraws);evidence.put("native_edges",frameEdges);
        evidence.put("native_joint",frameJoint);evidence.put("observed_motion_blocks",frameMotion);
        evidence.put("native_fullbright",true);
    }
    boolean quiet(){return frameDraws==0;}
    void finish(){
        armed=false;
        if(!priorMode)patch().toVanillaMode(true);
        mc.options.hideGui=false;mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
    }
    void restoreHand(ServerPlayer p){p.setItemInHand(InteractionHand.MAIN_HAND,priorHand);}
    void disable(){mc.getResourcePackRepository().setSelected(prior);reload=mc.reloadResourcePacks();}
    void verifyRestored(){
        check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(prior),"Trail pack order not restored");
        for(var e:before.entrySet())check(hashResource(e.getKey()).equals(e.getValue()),"Trail resource not restored");
        for(String m:COLORS.keySet())check(info(m).equals(original.get(m)),"Native trail skin not restored");
        evidence.put("restored_resources",before.size());evidence.put("native_skins_restored",true);
    }
}
