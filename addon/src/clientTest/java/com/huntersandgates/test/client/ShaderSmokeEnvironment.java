package com.huntersandgates.test.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;

/** Test-only runtime proof. No production linkage to optional shader mods. */
final class ShaderSmokeEnvironment {
    private static final String MODE=System.getProperty("huntersgates.shaderSmokeMode","baseline");
    private static final boolean ACTIVE=MODE.equals("complementary")||MODE.equals("photon");
    private static final Set<String> WORLD_CAPTURES=Set.of(
            "gaster_blaster","gaster_beam","shortcut","reconnected","fx_color_reference","fx_gallery_low","fx_gallery_cinematic",
            "fx_animation_early","gate_gallery_omega_break","native_red_gate_low","native_red_gate_high",
            "native_portal1_low","native_portal1_high","native_datapack_gate_low","native_datapack_gate_high","city_packs_active","city_packs_restored");
    private static final boolean TOGGLE=Boolean.getBoolean("huntersgates.shaderToggleSmoke");
    private static final boolean EQUIPMENT=Boolean.getBoolean("huntersgates.equipmentShaderSmoke");
    private static final Set<String> GEAR_CAPTURES=Set.of(
            "equipment_pilot_before","equipment_pilot_active","equipment_pilot_restored",
            "equipment_glow_dark_base","equipment_glow_dark_active","equipment_glow_dark_low",
            "equipment_glow_dark_restored","weapon_glow_dark_base","weapon_glow_dark_active",
            "weapon_glow_dark_restored","equipment_all_effects_active","epic_trail_crimson",
            "epic_armor_idle_high","epic_armor_idle_low","epic_armor_optout",
            "wom_trail_attack_netherite_greataxe","wom_trail_attack_satsujin","wom_trail_attack_moonless","wom_trail_attack_antitheus");
    static boolean equipmentRequested(){
        check(!EQUIPMENT||(!TOGGLE&&!MODE.equals("baseline")&&!VeilLightingProbe.requested()),
                "Dedicated gear smoke requires one pinned Iris profile");
        return EQUIPMENT;
    }
    /** Never attribute a shader shadow draw to visible native equipment. */
    static boolean visibleWorldPass(){
        if(!equipmentRequested())return true;
        try{
            var type=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object api=type.getMethod("getInstance").invoke(null);
            return Boolean.FALSE.equals(type.getMethod("isRenderingShadowPass").invoke(api));
        }catch(ReflectiveOperationException|LinkageError unavailable){return false;}
    }
    private static final Set<String> TOGGLE_CAPTURES=Set.of("fx_gallery_shader_before_toggle",
            "fx_gallery_shader_disabled","fx_gallery_shader_restored");
    private final Map<String,Map<String,Object>> checkpoints=new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> toggleCheckpoints=new LinkedHashMap<>();
    private Map<String,Object> latest=Map.of();
    private boolean pinsVerified;
    private String shaderDigest="";

    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private static String version(String mod){
        return ModList.get().getModContainerById(mod).orElseThrow().getModInfo().getVersion().toString();
    }
    private static String verifyFile(Path path,int size,String sha,String label) throws Exception{
        check(size>0&&size<=128*1024*1024&&sha.matches("[a-f0-9]{64}"),"Invalid expected artifact identity: "+label);
        check(Files.isRegularFile(path)&&!Files.isSymbolicLink(path)&&Files.size(path)==size,
                "Unexpected runtime artifact size: "+label);
        byte[] data;
        try(var stream=Files.newInputStream(path)){data=stream.readNBytes(size+1);}
        String actual=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        check(data.length==size&&actual.equals(sha),"Actual runtime artifact bytes differ from reviewed lock: "+label);
        return actual;
    }
    private static void verifyPin(String mod,int size,String sha) throws Exception{
        verifyFile(ModList.get().getModFileById(mod).getFile().getFilePath(),size,sha,mod);
    }
    private static String expectedShader(){
        String name=System.getProperty("huntersgates.shaderSmokeName","");
        check(name.matches("[A-Za-z0-9_.+ -]+[.]zip")&&!name.startsWith("."),
                "Missing or unsafe locked shader filename");
        return name;
    }
    private static String verifyShader() throws Exception{
        String name=expectedShader();
        var directory=Minecraft.getInstance().gameDirectory.toPath().resolve("shaderpacks");
        return verifyFile(directory.resolve(name),Integer.parseInt(System.getProperty("huntersgates.shaderSmokeSize","0")),
                System.getProperty("huntersgates.shaderSmokeSha256",""),name);
    }

    boolean usesActiveShaders(){return ACTIVE;}

    static boolean toggleRequested(){
        check(!TOGGLE||ACTIVE,"Shader toggle smoke requires an active shader mode");
        return TOGGLE;
    }

    /** Verify the isolated Photon compatibility option without modifying the original ZIP. */
    private static void verifyPhotonOption() throws Exception{
        if(!MODE.equals("photon"))return;
        var sidecar=Minecraft.getInstance().gameDirectory.toPath().resolve("shaderpacks")
                .resolve(expectedShader()+".txt");
        check(Files.isRegularFile(sidecar)&&!Files.isSymbolicLink(sidecar)&&Files.size(sidecar)<=65536,
                "Missing isolated Photon option file");
        var props=new java.util.Properties();
        try(var reader=Files.newBufferedReader(sidecar)){props.load(reader);}
        check("false".equals(props.getProperty("SH_SKYLIGHT")),"Photon SH Skylight compatibility setting not retained");
    }

    /** Only the opt-in disposable client may call the native Iris configuration API. */
    void applyToggle(boolean enabled){
        check(toggleRequested()&&Minecraft.getInstance().level!=null,
                "Shader toggle is not authorized for this test context");
        try{
            var type=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var configType=Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig");
            Object config=type.getMethod("getConfig").invoke(type.getMethod("getInstance").invoke(null));
            boolean previous=(Boolean)configType.getMethod("areShadersEnabled").invoke(config);
            check(previous!=enabled,"Shader toggle did not start in the opposite state");
            configType.getMethod("setShadersEnabledAndApply",boolean.class).invoke(config,enabled);
        }catch(Exception error){
            throw new IllegalStateException("Native Iris toggle failed: "+enabled,error);
        }
    }

    /** Evidence is sampled in the actual frame, not inferred from a config file. */
    void sampleFrame(String capture){
        if(equipmentRequested()&&GEAR_CAPTURES.contains(capture)){
            sample("frame/"+capture);
        }else if(toggleRequested()&&TOGGLE_CAPTURES.contains(capture)){
            sample("frame/"+capture,!capture.equals("fx_gallery_shader_disabled"),true);
        }else if(ACTIVE&&WORLD_CAPTURES.contains(capture))sample("frame/"+capture);
    }

    void sample(String stage){sample(stage,ACTIVE,false);}

    private void sample(String stage,boolean expectedActive,boolean toggleFrame){
        boolean iris=ModList.get().isLoaded("iris"),sodium=ModList.get().isLoaded("sodium"),
                oculus=ModList.get().isLoaded("oculus");
        if(MODE.equals("baseline")){
            check(!iris&&!sodium&&!oculus,"Shader-free baseline unexpectedly contains a renderer mod");
            latest=Map.of("iris_loaded",false,"oculus_loaded",false,"mode","baseline-no-shader");
            return;
        }
        check((MODE.equals("iris-off")||ACTIVE)&&iris&&sodium&&!oculus,
                "Expected actual Iris/Sodium test client");
        try{
            String iv=version("iris"),sv=version("sodium");
            check(iv.equals("1.8.12-snapshot+mc1.21.1-local")&&sv.equals("0.6.13+mc1.21.1"),
                    "Unexpected actual renderer mod versions: "+iv+" / "+sv);
            if(!pinsVerified){
                verifyPin("iris",2438548,"3e3f94d2d5cdcb8145c4385d521974aa2d8669b2cc212351f70cf06488182e83");
                verifyPin("sodium",1162994,"7acd7af2ef75ec883a6872c17494ead65e38025151eb08a1d60e36d34377f403");
                if(ACTIVE){shaderDigest=verifyShader();verifyPhotonOption();}
                pinsVerified=true;
            }
            if(ACTIVE&&stage.equals("completed")){shaderDigest=verifyShader();verifyPhotonOption();}
            var type=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var configType=Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig");
            Object api=type.getMethod("getInstance").invoke(null);
            Object config=type.getMethod("getConfig").invoke(api);
            boolean enabled=(Boolean)configType.getMethod("areShadersEnabled").invoke(config);
            boolean active=(Boolean)type.getMethod("isShaderPackInUse").invoke(api);
            Map<String,Object> receipt=new LinkedHashMap<>();
            receipt.put("mode",MODE);
            receipt.put("iris_loaded",true);
            receipt.put("sodium_loaded",true);
            receipt.put("oculus_loaded",false);
            receipt.put("iris_version",iv);
            receipt.put("sodium_version",sv);
            receipt.put("shaders_enabled",enabled);
            receipt.put("shader_pack_in_use",active);
            receipt.put("runtime_pins_verified",true);
            if(ACTIVE){
                // Pinned Iris exposes these status methods. A selected filename
                // alone is not evidence of a working world-rendering pipeline.
                var irisType=Class.forName("net.irisshaders.iris.Iris");
                String name=(String)irisType.getMethod("getCurrentPackName").invoke(null);
                boolean fallback=(Boolean)irisType.getMethod("isFallback").invoke(null);
                receipt.put("shader_pack_name",name==null?"":name);
                receipt.put("shader_pack_sha256",shaderDigest);
                receipt.put("fallback",fallback);
                receipt.put("shader_test_profile",MODE.equals("photon")?"sh-skylight-off":"original-settings");
                if(toggleFrame){
                    Object irisConfig=irisType.getMethod("getIrisConfig").invoke(null);
                    Object configured=irisConfig.getClass().getMethod("getShaderPackName").invoke(irisConfig);
                    String selected=configured instanceof java.util.Optional<?> value
                            ? value.map(Object::toString).orElse("") : "";
                    receipt.put("selected_pack_name",selected);
                    // Re-hash the exact staged bytes at each transition.
                    receipt.put("shader_pack_sha256",verifyShader());
                    verifyPhotonOption();
                }
                latest=Map.copyOf(receipt);
                check(enabled==expectedActive&&!fallback&&
                                (expectedActive?expectedShader().equals(name):"(off)".equals(name)),
                        "Wrong shader state, identity or fallback at "+stage+": "+latest);
                check(stage.equals("title")||active==expectedActive,
                        "Unexpected world pipeline at "+stage+": "+latest);
                if(toggleFrame)check(expectedShader().equals(latest.get("selected_pack_name")),
                        "Native toggle lost the selected shader identity at "+stage);
            }else{
                latest=Map.copyOf(receipt);
                check(!enabled&&!active,"Shader-off experiment has shaders enabled or active at "+stage);
            }
            (toggleFrame?toggleCheckpoints:checkpoints).put(stage,latest);
        }catch(Exception error){
            throw new IllegalStateException("Cannot verify actual shader test environment at "+stage,error);
        }
    }
    Map<String,Object> environment(){
        if(!latest.isEmpty())return latest;
        if(MODE.equals("baseline"))return Map.of("iris_loaded",ModList.get().isLoaded("iris"),
                "oculus_loaded",ModList.get().isLoaded("oculus"),"mode","baseline-no-shader");
        return Map.of("mode",MODE,"state","not-sampled");
    }
    Map<String,Map<String,Object>> checkpoints(){return Map.copyOf(checkpoints);}
    Map<String,Map<String,Object>> toggleCheckpoints(){return Map.copyOf(toggleCheckpoints);}
}
