package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.LocalAvatarSkins;
import com.huntersandgates.appearance.SkinPngRules;
import com.huntersandgates.appearance.AppearanceProject;
import com.huntersandgates.appearance.BodyShape;
import com.huntersandgates.appearance.LocalSkinFile;
import com.huntersandgates.client.appearance.AppearanceScreen;
import com.huntersandgates.client.appearance.EpicBodyContour;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.client.events.engine.ControlEngine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * Synthetic UV fixture in a disposable integrated world. Captures real framebuffers
 * and installed texture selection, NOT subjective mesh or combat-animation approval.
 * The existing native client smoke continues unchanged after equipment restoration.
 */
final class Phase2AppearanceProbe {
    private static final Map<String, Object> report = new LinkedHashMap<>();
    private static final List<Double> frames = new ArrayList<>();
    private static final EnumMap<EquipmentSlot, ItemStack> original = new EnumMap<>(EquipmentSlot.class);
    private static CameraType originalCamera;
    private static long previousFrame, importNanos;
    private static int expected;
    private static boolean slim;
    private static String beforeDisconnect;
    private static BodyShape expectedShape=BodyShape.DEFAULT;
    private static Map<String,Object> projectIdentity;
    private static String expectedProjectPngHash;
    private static EpicBodyContour.Audit beforeShape;
    private static PlayerPatch.PlayerMode originalMode;
    private static Vec3 movementStart;
    private static long movementDraws;
    private static double jumpStart;
    private static Set<String> expectedCombo=Set.of();
    private static String comboWeapon;
    private static List<String> neutralCombo=List.of();
    private static int comboIndex;
    private static boolean comboObservationActive;
    private static final List<String> serverChain=new ArrayList<>(),clientChain=new ArrayList<>();

    private Phase2AppearanceProbe() {}

    static void auditControls(Minecraft mc) {
        var groups = new TreeMap<String, List<String>>();
        var entries = new ArrayList<Map<String, String>>();
        for (var key : mc.options.keyMappings) {
            String binding = key.saveString();
            entries.add(Map.of("name", key.getName(), "category", key.getCategory(), "binding", binding));
            if (!key.isUnbound()) groups.computeIfAbsent(binding, k -> new ArrayList<>()).add(key.getName());
        }
        groups.entrySet().removeIf(entry -> entry.getValue().size() < 2);
        report.put("key_mappings", entries);
        report.put("shared_keys_for_context_review", groups);
        report.put("key_audit_scope", "Recorded bindings; shared keys require context/input testing.");
        report.put("loaded_mods",Map.of("epicfight",net.neoforged.fml.ModList.get().isLoaded("epicfight"),"wom",net.neoforged.fml.ModList.get().isLoaded("wom"),"parcool",net.neoforged.fml.ModList.get().isLoaded("parcool"),"epicparcool",net.neoforged.fml.ModList.get().isLoaded("epicparcool")));
    }

    static void equip(ServerPlayer p) {
        var gear = Map.of(EquipmentSlot.HEAD, Items.IRON_HELMET, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE,
                EquipmentSlot.LEGS, Items.IRON_LEGGINGS, EquipmentSlot.FEET, Items.IRON_BOOTS,
                EquipmentSlot.MAINHAND, Items.IRON_SWORD, EquipmentSlot.OFFHAND, Items.SHIELD);
        gear.forEach((slot,item) -> {
            original.put(slot,p.getItemBySlot(slot).copy());
            p.setItemSlot(slot,new ItemStack(item));
        });
    }

    static void restore(ServerPlayer p) {
        original.forEach(p::setItemSlot);
        original.clear();
    }

    static void camera(Minecraft mc, boolean first) {
        view(mc,first ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
    }
    static void view(Minecraft mc,CameraType type){
        mc.options.setCameraType(type);
        frames.clear();
        previousFrame = 0;
    }

    static void install(Minecraft mc, Path output, int size, boolean useSlim) {
        try {
            if (originalCamera == null) originalCamera = mc.options.getCameraType();
            Files.createDirectories(output);
            Path source = output.resolve("phase2_fixture_" + size + ".png");
            if (!Files.exists(source)) {
                int s = size / 64;
                // Original high-contrast grid, no personal skin or external artwork.
                try (NativeImage png = new NativeImage(size, size, true)) {
                    png.fillRect(0, 0, 32*s, 16*s, 0xff2878cc);
                    png.fillRect(0, 16*s, 56*s, 16*s, 0xff79b845);
                    png.fillRect(16*s, 48*s, 32*s, 16*s, 0xff8a38a4);
                    png.fillRect(8*s, 8*s, 8*s, 8*s, 0xff47b9ed);
                    png.fillRect(20*s, 20*s, 8*s, 12*s, 0xffb36932);
                    png.fillRect(40*s, 8*s, 4*s, 2*s, 0xffcc44cc);
                    png.writeToFile(source);
                }
            }
            long start = System.nanoTime();
            LocalAvatarSkins.importSkin(mc, source, useSlim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE);
            importNanos = System.nanoTime() - start;
            expected = size;
            slim = useSlim;
            expectedShape=BodyShape.DEFAULT;
            verify(mc);
            camera(mc, false);
        } catch (Exception ex) { throw new IllegalStateException("Phase 2 texture import " + size, ex); }
    }

    private static void verify(Minecraft mc) {
        if (!matches(mc)) throw new IllegalStateException("Native skin texture/model did not adopt imported selection");
    }

    private static boolean matches(Minecraft mc) {
        return mc.player != null && LocalAvatarSkins.size() == expected && LocalAvatarSkins.texture() != null
                && LocalAvatarSkins.texture().equals(mc.player.getSkin().texture())
                && mc.player.getSkin().model() == (slim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE)
                && LocalAvatarSkins.shape().equals(expectedShape);
    }

    static void equipContour(ServerPlayer p,boolean armor) {
        equip(p);
        if(!armor)for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))
            p.setItemSlot(slot,ItemStack.EMPTY);
    }
    static void nativeMode(Minecraft mc){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch==null)throw new IllegalStateException("Missing native local player patch");
        if(originalMode==null)originalMode=patch.getPlayerMode();
        patch.toMode(PlayerPatch.PlayerMode.EPICFIGHT,true);
    }
    static void restoreMode(Minecraft mc){
        if(originalMode!=null){
            var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
            if(patch!=null)patch.toMode(originalMode,true);
            originalMode=null;
        }
    }
    static void installProject(Minecraft mc,Path output){
        String external=System.getenv("HG_PHASE2_APPEARANCE_PROJECT");
        boolean privateFixture=external!=null&&!external.isBlank();
        try{
            if(originalCamera==null)originalCamera=mc.options.getCameraType();
            Path file;
            if(privateFixture){
                if(System.getenv("GITHUB_ACTIONS")!=null||System.getenv("CI")!=null)
                    throw new IllegalStateException("Private appearance fixtures are only permitted in local disposable tests");
                file=Path.of(external);
            }else{
                // Original synthetic skin from the existing 1024 fixture; Studio-format numeric settings.
                file=output.resolve("phase2_synthetic.appearance.json");
                // Use deliberately cut-out front, sleeve and hat overlays. No user artwork.
                Path shellFixture=output.resolve("phase2_shell_fixture_1024.png");
                try(var input=Files.newInputStream(output.resolve("phase2_fixture_1024.png"));var image=NativeImage.read(input)){
                    int q=16;
                    image.fillRect(20*q,36*q,8*q,12*q,0x00000000);
                    image.fillRect(21*q,37*q,2*q,10*q,0xff40a0e0);
                    image.fillRect(25*q,37*q,2*q,10*q,0xffb060d0);
                    image.fillRect(44*q,36*q,3*q,12*q,0x00000000);
                    image.fillRect(44*q,37*q,3*q,3*q,0xffcc6633);
                    image.fillRect(44*q,43*q,2*q,3*q,0xffcc6633);
                    image.fillRect(52*q,52*q,3*q,12*q,0x00000000);
                    image.fillRect(52*q,53*q,3*q,3*q,0xffcc6633);
                    image.fillRect(52*q,59*q,2*q,3*q,0xffcc6633);
                    image.writeToFile(shellFixture);
                }
                byte[] png=Files.readAllBytes(shellFixture);
                var s=new LinkedHashMap<String,Object>();
                s.put("body","slim");s.put("bodyContour",true);s.put("layers",true);s.put("connectedLayers",true);
                s.put("chestProjection","0.85");s.put("chestWidth","1");s.put("chestHeight","7.85");
                s.put("waistContour","0.06");s.put("hipWidth","1.075");s.put("shoulderWidth","1.025");
                s.put("limbTaper","0.12");s.put("layerGap","0.08");s.put("clothShell","0.14");
                Files.writeString(file,new Gson().toJson(Map.of("schema","hd-skin-studio","version",2,"mode","cinematic",
                        "settings",s,"sourcePNG","data:image/png;base64,"+Base64.getEncoder().encodeToString(png))));
            }
            byte[] projectBytes=readProjectBytes(file);
            var selection=AppearanceProject.parse(new String(projectBytes,StandardCharsets.UTF_8));
            if(!selection.shape().enabled()||!selection.shape().layers()||!selection.shape().connectedLayers())
                throw new IllegalStateException("Use a shaped profile with connected clothing layers and visible alpha edges");
            expected=SkinPngRules.dimension(selection.png());slim=selection.slim();expectedShape=selection.shape();
            String selectedPngHash=sha256(selection.png());
            var selectedIdentity=Map.<String,Object>of("source_mode",privateFixture?"local":"synthetic",
                    "project_sha256",sha256(projectBytes),"png_sha256",selectedPngHash,
                    "project_bytes",projectBytes.length,"png_bytes",selection.png().length,
                    "resolution",expected,"model",slim?"slim":"classic");
            if(projectIdentity!=null&&!projectIdentity.equals(selectedIdentity))
                throw new IllegalStateException("The selected appearance project changed during the test");
            var screen=new AppearanceScreen(null);
            mc.setScreen(screen);
            long start=System.nanoTime();
            screen.onFilesDrop(List.of(file));
            importNanos=System.nanoTime()-start;
            screen.onClose();
            verify(mc);camera(mc,false);
            if(!selectedIdentity.get("project_sha256").equals(sha256(readProjectBytes(file))))
                throw new IllegalStateException("The appearance project changed during native import");
            requireSavedSelection(mc,selectedPngHash);
            projectIdentity=selectedIdentity;expectedProjectPngHash=selectedPngHash;
            nativeMode(mc);
            report.put("project_source",privateFixture?"local user fixture":"original synthetic PNG in Studio v2 format");
            report.put("project_settings",new Gson().toJsonTree(expectedShape));
            report.put("project_identity",projectIdentity);
            beginShape();
        }catch(Exception ex){
            // Local file exceptions can contain a private filename or path. Keep
            // private input out of the disposable report and its console stack.
            if(privateFixture)throw new IllegalStateException("Local Phase 2 appearance-project import failed ("+ex.getClass().getSimpleName()+")");
            throw new IllegalStateException("Phase 2 appearance-project import",ex);
        }
    }
    private static byte[] readProjectBytes(Path file)throws java.io.IOException{
        if(!Files.isRegularFile(file)||!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
            throw new java.io.IOException("Select a local HD Skin Studio JSON project");
        try(var input=Files.newInputStream(file)){
            byte[] bytes=input.readNBytes(AppearanceProject.MAX_PROJECT_BYTES+1);
            if(bytes.length>AppearanceProject.MAX_PROJECT_BYTES)throw new java.io.IOException("Appearance project exceeds 100 MiB");
            return bytes;
        }
    }
    private static String sha256(byte[] bytes)throws java.security.NoSuchAlgorithmException{
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
    private static void requireSavedSelection(Minecraft mc,String pngHash)throws Exception{
        var file=mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT)
                .resolve("huntersgates-appearance").resolve(mc.player.getUUID()+".avatar");
        var saved=LocalSkinFile.read(file);
        if(saved.slim()!=slim||!saved.shape().equals(expectedShape)||!pngHash.equals(sha256(saved.png())))
            throw new IllegalStateException("Saved appearance does not match the exact selected PNG, model and body settings");
    }
    static void beginShape(){beforeShape=EpicBodyContour.audit();}
    static boolean shapedTorso(){
        var a=EpicBodyContour.audit();
        return beforeShape!=null&&a.torsoDraws()>beforeShape.torsoDraws()&&a.jacketDraws()>beforeShape.jacketDraws()&&a.jacketEdgeDraws()>beforeShape.jacketEdgeDraws()&&a.lastVertices()>0;
    }
    static boolean shapedFirst(){
        var a=EpicBodyContour.audit();
        return beforeShape!=null&&a.firstPersonDraws()>beforeShape.firstPersonDraws()&&a.armDraws()>beforeShape.armDraws()&&a.armEdgeDraws()>beforeShape.armEdgeDraws();
    }
    static boolean armorFallback(){
        var a=EpicBodyContour.audit();
        return beforeShape!=null&&a.armoredDraws()>beforeShape.armoredDraws()&&a.torsoDraws()==beforeShape.torsoDraws()&&a.jacketEdgeDraws()==beforeShape.jacketEdgeDraws()&&a.armEdgeDraws()==beforeShape.armEdgeDraws();
    }
    static void captureShape(Minecraft mc,Path output,String name){
        capture(mc,output,name);
        report.put(name+"_native_mesh",new Gson().toJsonTree(EpicBodyContour.audit()));
        report.put(name+"_native_mesh_before",new Gson().toJsonTree(beforeShape));
        if(name.equals("phase2_"+comboWeapon+"_chain"))comboObservationActive=false;
    }

    static boolean comboObservationActive(){return comboObservationActive;}

    static void contour(Minecraft mc,boolean enabled){
        try{
            LocalAvatarSkins.changeShape(mc,expectedShape.enabled(enabled));
            expectedShape=expectedShape.enabled(enabled);
            verify(mc);beginShape();frames.clear();previousFrame=0;
        }catch(java.io.IOException ex){throw new IllegalStateException("Native contour toggle",ex);}
    }
    static boolean shapeOff(){
        return !LocalAvatarSkins.shape().enabled()&&beforeShape!=null&&EpicBodyContour.audit().draws()==beforeShape.draws();
    }
    static void explorationMode(Minecraft mc){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch==null)throw new IllegalStateException("Native movement patch unavailable");
        patch.toMode(PlayerPatch.PlayerMode.VANILLA,true);
    }
    static void beginWalk(Minecraft mc){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch==null||!patch.isVanillaMode())throw new IllegalStateException("Expected ordinary exploration mode");
        movementStart=mc.player.position();movementDraws=EpicBodyContour.audit().torsoDraws();
        frames.clear();previousFrame=0;mc.options.keyUp.setDown(true);
    }
    static boolean walked(Minecraft mc){
        return movementStart!=null&&mc.player.position().distanceToSqr(movementStart)>.36
                &&EpicBodyContour.audit().torsoDraws()>movementDraws;
    }
    static void endWalk(Minecraft mc){
        mc.options.keyUp.setDown(false);
        if(!walked(mc))throw new IllegalStateException("No actual shaped walking displacement");
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        report.put("shaped_walk",Map.of("blocks",Math.sqrt(mc.player.position().distanceToSqr(movementStart)),
                "native_torso_frames",EpicBodyContour.audit().torsoDraws()-movementDraws,
                "mode",patch.getPlayerMode().name(),"input","synthetic native KeyMapping hold"));
        movementStart=null;
    }
    static void beginJump(Minecraft mc){
        jumpStart=mc.player.getY();movementDraws=EpicBodyContour.audit().torsoDraws();
        mc.options.keyJump.setDown(true);
    }
    static boolean jumped(Minecraft mc){return mc.player.getY()>jumpStart+.12&&EpicBodyContour.audit().torsoDraws()>movementDraws;}
    static void endJump(Minecraft mc){
        mc.options.keyJump.setDown(false);
        if(!jumped(mc))throw new IllegalStateException("No actual shaped jump");
        report.put("shaped_jump",Map.of("height_delta",mc.player.getY()-jumpStart,"native_torso_frames",EpicBodyContour.audit().torsoDraws()-movementDraws));
    }

    static void equipNativeWeapon(ServerPlayer p,String name){
        var id=ResourceLocation.fromNamespaceAndPath("wom",name);
        if(!BuiltInRegistries.ITEM.containsKey(id))throw new IllegalStateException("Missing native weapon "+id);
        p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(BuiltInRegistries.ITEM.get(id)));
        p.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
    }
    static boolean nativeWeaponReady(Minecraft mc,String name){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        return patch!=null&&patch.isEpicFightMode()&&patch.getEntityState().canBasicAttack()&&
                BuiltInRegistries.ITEM.getKey(mc.player.getMainHandItem().getItem()).toString().equals("wom:"+name);
    }
    static void castCombo(Minecraft mc,String name){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(!nativeWeaponReady(mc,name))throw new IllegalStateException("Native weapon not ready: "+name);
        var capability=EpicFightCapabilities.getItemStackCapability(mc.player.getMainHandItem());
        var motions=capability.getAutoAttackMotion(patch);
        Set<String> ids=new TreeSet<>();for(var motion:motions)ids.add(motion.registryName().toString());
        if(ids.isEmpty())throw new IllegalStateException("Missing mapped native combo");
        comboWeapon=name;expectedCombo=Set.copyOf(ids);
        // Native mapping reserves the final two entries for dash/air attacks.
        neutralCombo=motions.subList(0,motions.size()-2).stream().map(m->m.registryName().toString()).toList();
        int expectedLength=name.equals("agony")?4:3;
        if(neutralCombo.size()!=expectedLength||new HashSet<>(neutralCombo).size()!=expectedLength)
            throw new IllegalStateException("Unexpected pinned neutral chain: "+name+" "+neutralCombo);
        comboIndex=0;serverChain.clear();clientChain.clear();beginShape();
        comboObservationActive=true;
        report.put("native_"+name+"_neutral_mapping",neutralCombo);
        var cast=patch.getSkill(SkillSlots.COMBO_ATTACKS).sendCastRequest(patch,ControlEngine.getInstance());
        if(!cast.isExecutable())throw new IllegalStateException("Native combo cast rejected: "+name);
        report.put("native_"+name+"_mapped",ids);
    }
    static boolean nextComboReady(Minecraft mc,String name){
        return nativeWeaponReady(mc,name)&&mc.player.onGround()&&!mc.player.isSprinting();
    }
    static boolean nextComboReadyServer(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        return patch!=null&&patch.isEpicFightMode()&&patch.getEntityState().canBasicAttack()&&p.onGround()&&!p.isSprinting();
    }
    static void nextCombo(Minecraft mc,String name){
        if(!name.equals(comboWeapon)||comboIndex+1>=neutralCombo.size()||!nextComboReady(mc,name)
            ||serverChain.size()!=comboIndex+1||clientChain.size()!=comboIndex+1)
            throw new IllegalStateException("Native next combo is not ready");
        comboIndex++;beginShape();
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        var cast=patch.getSkill(SkillSlots.COMBO_ATTACKS).sendCastRequest(patch,ControlEngine.getInstance());
        if(!cast.isExecutable())throw new IllegalStateException("Native chained attack rejected "+name+" "+comboIndex);
    }
    static void recordInnateMapping(Minecraft mc,String name){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        var cap=patch.getPrimaryItemCapability();
        var slot=patch.getSkill(SkillSlots.WEAPON_INNATE);
        var innate=cap.getInnateSkill(patch,mc.player.getItemInHand(patch.getPrimaryHand()));
        if(innate==null||slot.getSkill()!=innate)throw new IllegalStateException("Native innate mapping/slot not synchronized for "+name);
        report.put("native_"+name+"_innate_mapping",Map.of("skill",innate.getRegistryName().toString(),
            "resource",innate.getResourceType().name(),"activation",innate.getActivateType().name(),
            "consumption",innate.getConsumption(),"stack",slot.getStack(),"max_resource",slot.getMaxResource(),
            "class",innate.getClass().getName()));
    }
    static boolean serverCombo(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        if(patch==null)return false;
        var animation=String.valueOf(patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName());
        if(!neutralCombo.get(comboIndex).equals(animation))return false;
        if(serverChain.size()==comboIndex)serverChain.add(animation);
        if(comboIndex==0)report.put("native_"+comboWeapon+"_server_animation",animation);
        report.put("native_"+comboWeapon+"_chain_server",List.copyOf(serverChain));
        return true;
    }
    static boolean clientCombo(Minecraft mc){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch==null)return false;
        var animation=String.valueOf(patch.getClientAnimator().getPlayerFor(null).getRealAnimation().registryName());
        if(!neutralCombo.get(comboIndex).equals(animation)||!shapedTorso())return false;
        if(clientChain.size()==comboIndex)clientChain.add(animation);
        if(comboIndex==0)report.put("native_"+comboWeapon+"_client_animation",animation);
        report.put("native_"+comboWeapon+"_chain_client",List.copyOf(clientChain));
        return true;
    }
    // A disposable survival fixture supplies one native charge; execution, costs,
    // movement, animation and recovery remain entirely owned by Epic Fight/WoM.
    private static volatile float innateStaminaBefore;
    private static volatile int innateStackBefore;
    private static volatile String innateBefore,innateObserved;
    private static volatile String innateWeapon;
    static void prepareInnate(ServerPlayer p,String weapon){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        var slot=patch.getSkill(SkillSlots.WEAPON_INNATE);
        if(p.isCreative()||slot.getSkill()==null||!patch.isEpicFightMode())
            throw new IllegalStateException("Native survival innate slot required");
        String wanted=weapon.equals("agony")?"wom:agony_plunge":"wom:lunar_eclipse";
        if(!wanted.equals(slot.getSkill().getRegistryName().toString()))
            throw new IllegalStateException("Unexpected weapon innate: "+slot.getSkill().getRegistryName());
        patch.setStamina(patch.getMaxStamina());
        slot.getSkill().setStackSynchronize(slot,1);
        innateStackBefore=slot.getStack();innateStaminaBefore=patch.getStamina();
        if(innateStackBefore!=1)throw new IllegalStateException("Native fixture charge not installed");
        innateWeapon=weapon;innateObserved=null;
        innateBefore=String.valueOf(patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName());
    }
    static boolean innateReady(Minecraft mc,String weapon){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch==null||!nativeWeaponReady(mc,weapon)||!mc.player.onGround()||!recovered(mc))return false;
        var slot=patch.getSkill(SkillSlots.WEAPON_INNATE);
        return slot.getSkill()!=null&&slot.getStack()==1&&patch.getEntityState().canUseSkill()
            &&Math.abs(patch.getStamina()-innateStaminaBefore)<.01;
    }
    static void castInnate(Minecraft mc,String weapon){
        if(!weapon.equals(innateWeapon)||!innateReady(mc,weapon))
            throw new IllegalStateException("Innate not ready");
        beginShape();
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        var cast=patch.getSkill(SkillSlots.WEAPON_INNATE).sendCastRequest(patch,ControlEngine.getInstance());
        if(!cast.isExecutable())throw new IllegalStateException("Native innate request rejected "+weapon);
    }
    static boolean serverInnate(ServerPlayer p,String weapon){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        var slot=patch.getSkill(SkillSlots.WEAPON_INNATE);
        String anim=String.valueOf(patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName());
        String prefix=weapon.equals("agony")?"wom:biped/":"wom:biped/";
        if(anim.equals(innateBefore)||!anim.startsWith(prefix)||expectedCombo.contains(anim))return false;
        // The first Agony activation may use native stamina rather than charge.
        float stamina=patch.getStamina();int stacks=slot.getStack();
        if(!(stamina<innateStaminaBefore-.01||stacks<innateStackBefore))return false;
        innateObserved=anim;
        report.put("native_"+weapon+"_innate_execution",Map.of("animation",anim,
            "stamina_before",innateStaminaBefore,"stamina_after",stamina,"stack_before",innateStackBefore,
            "stack_after",stacks,"fixture_charge",true,"skill",slot.getSkill().getRegistryName().toString()));
        return true;
    }
    static boolean clientInnate(Minecraft mc,String weapon){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch==null||innateObserved==null)return false;
        String anim=String.valueOf(patch.getClientAnimator().getPlayerFor(null).getRealAnimation().registryName());
        if(!innateObserved.equals(anim)||!shapedTorso())return false;
        report.put("native_"+weapon+"_innate_client",anim);
        return true;
    }
    static boolean recovered(Minecraft mc){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        return patch!=null&&!patch.getEntityState().inaction()&&patch.getEntityState().canBasicAttack();
    }
    static void beforeDisconnect() {
        if (LocalAvatarSkins.texture()==null) throw new IllegalStateException("Missing saved texture before disconnect");
        beforeDisconnect=LocalAvatarSkins.texture().toString();
        frames.clear();
        previousFrame=0;
    }

    static boolean rejoined(Minecraft mc) {
        if (!matches(mc) || beforeDisconnect==null || beforeDisconnect.equals(LocalAvatarSkins.texture().toString())) return false;
        if (!report.containsKey("fresh_texture_after_rejoin")) {
            try{
                if(expectedProjectPngHash==null)throw new IllegalStateException("Missing selected appearance identity");
                requireSavedSelection(mc,expectedProjectPngHash);
            }catch(Exception ex){throw new IllegalStateException("Saved appearance identity did not survive reconnect");}
            report.put("fresh_texture_after_rejoin", true);
            report.put("body_settings_after_rejoin",new Gson().toJsonTree(LocalAvatarSkins.shape()));
            report.put("model_after_rejoin",LocalAvatarSkins.model()==PlayerSkin.Model.SLIM?"slim":"classic");
            report.put("resolution_after_rejoin",LocalAvatarSkins.size());
            report.put("png_sha256_after_rejoin",expectedProjectPngHash);
            frames.clear();
            previousFrame=0;
        }
        return true;
    }

    static void frame() {
        if (expected == 0 || frames.size() >= 600) return;
        long now = System.nanoTime();
        if (previousFrame != 0) frames.add((now-previousFrame)/1e6);
        previousFrame = now;
    }

    static void capture(Minecraft mc, Path output, String name) {
        verify(mc);
        if (frames.size() < 2) throw new IllegalStateException("Insufficient actual appearance frames");
        try {
            Path file = output.resolve(name + ".png");
            try (NativeImage screenshot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                screenshot.writeToFile(file);
            }
            var sorted = frames.stream().sorted().toList();
            var entry = new LinkedHashMap<String,Object>();
            entry.put("resolution", expected);
            entry.put("model", slim ? "slim" : "classic");
            entry.put("decoded_rgba_bytes", SkinPngRules.decodedBytes(expected));
            entry.put("import_ms", importNanos / 1e6);
            entry.put("camera", mc.options.getCameraType().name());
            entry.put("contour_enabled",LocalAvatarSkins.shape().enabled());
            entry.put("frame_samples", sorted.size());
            entry.put("frame_mean_ms", sorted.stream().mapToDouble(Double::doubleValue).average().orElseThrow());
            entry.put("frame_p95_ms", sorted.get((int)((sorted.size()-1)*.95)));
            entry.put("file", file.getFileName().toString());
            entry.put("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            report.put(name,entry);
            frames.clear();
            previousFrame=0;
        } catch (Exception ex) { throw new IllegalStateException("Phase 2 framebuffer capture",ex); }
    }

    static void rejectMalformed(Minecraft mc, Path output) {
        try {
            Path malformed = output.resolve("phase2_invalid_fixture.png");
            Files.write(malformed,new byte[]{1,2,3});
            var before = LocalAvatarSkins.texture();
            boolean rejected = false;
            try { LocalAvatarSkins.importSkin(mc,malformed,PlayerSkin.Model.WIDE); }
            catch (IllegalArgumentException | java.io.IOException expected) { rejected=true; }
            if (!rejected || !before.equals(LocalAvatarSkins.texture())) throw new IllegalStateException("Invalid PNG altered previous texture");
            verify(mc);
            report.put("invalid_import_preserved_selection",true);
        } catch (java.io.IOException ex) { throw new IllegalStateException(ex); }
    }

    static void reset(Minecraft mc) {
        try {
            LocalAvatarSkins.reset(mc);
            if (LocalAvatarSkins.texture()!=null || LocalAvatarSkins.size()!=0) throw new IllegalStateException("Reset did not release local texture");
            if (originalCamera != null) mc.options.setCameraType(originalCamera);
            restoreMode(mc);
            expected=0;
            expectedShape=BodyShape.DEFAULT;
            previousFrame=0;
            frames.clear();
            report.put("account_fallback_restored",true);
        } catch (java.io.IOException ex) { throw new IllegalStateException(ex); }
    }

    static Map<String,Object> evidence() { return Map.copyOf(report); }
}
