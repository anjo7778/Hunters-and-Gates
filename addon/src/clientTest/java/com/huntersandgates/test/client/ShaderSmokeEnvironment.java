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
            "gaster_blaster","gaster_beam","shortcut","reconnected","fx_gallery_cinematic",
            "fx_animation_early","gate_gallery_omega_break","city_packs_active","city_packs_restored");
    private final Map<String,Map<String,Object>> checkpoints=new LinkedHashMap<>();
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

    /** Evidence is sampled in the actual frame, not inferred from a config file. */
    void sampleFrame(String capture){
        if(ACTIVE&&WORLD_CAPTURES.contains(capture))sample("frame/"+capture);
    }

    void sample(String stage){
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
                if(ACTIVE)shaderDigest=verifyShader();
                pinsVerified=true;
            }
            if(ACTIVE&&stage.equals("completed"))shaderDigest=verifyShader();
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
                latest=Map.copyOf(receipt);
                check(enabled&&expectedShader().equals(name)&&!fallback,
                        "Wrong shader or fallback at "+stage+": "+latest);
                // At the title screen a world pipeline may not yet exist.
                // Every in-world checkpoint and requested frame requires it.
                check(stage.equals("title")||active,"Shader pipeline inactive at "+stage+": "+latest);
            }else{
                latest=Map.copyOf(receipt);
                check(!enabled&&!active,"Shader-off experiment has shaders enabled or active at "+stage);
            }
            checkpoints.put(stage,latest);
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
}
