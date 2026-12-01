package com.huntersandgates.test.client;

import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.fml.ModList;

/** Test-only runtime proof. No production linkage to optional shader mods. */
final class ShaderSmokeEnvironment {
    private static final String MODE=System.getProperty("huntersgates.shaderSmokeMode","baseline");
    private final Map<String,Map<String,Object>> checkpoints=new LinkedHashMap<>();
    private Map<String,Object> latest=Map.of();
    private boolean pinsVerified;

    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private static String version(String mod){
        return ModList.get().getModContainerById(mod).orElseThrow().getModInfo().getVersion().toString();
    }
    private static void verifyPin(String mod,int size,String sha) throws Exception{
        var path=ModList.get().getModFileById(mod).getFile().getFilePath();
        check(Files.isRegularFile(path)&&Files.size(path)==size,"Unexpected shader runtime JAR size: "+mod);
        byte[] data;
        try(var stream=Files.newInputStream(path)){data=stream.readNBytes(size+1);}
        check(data.length==size&&HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).equals(sha),
                "Actual loaded shader mod bytes differ from reviewed lock: "+mod);
    }
    void sample(String stage){
        boolean iris=ModList.get().isLoaded("iris"),sodium=ModList.get().isLoaded("sodium"),
                oculus=ModList.get().isLoaded("oculus");
        if(MODE.equals("baseline")){
            check(!iris&&!sodium&&!oculus,"Shader-free baseline unexpectedly contains a renderer mod");
            latest=Map.of("iris_loaded",false,"oculus_loaded",false,"mode","baseline-no-shader");
            return;
        }
        check(MODE.equals("iris-off")&&iris&&sodium&&!oculus,"Expected actual Iris/Sodium shader-off client");
        try{
            String iv=version("iris"),sv=version("sodium");
            check(iv.equals("1.8.12-snapshot+mc1.21.1-local")&&sv.equals("0.6.13+mc1.21.1"),
                    "Unexpected actual renderer mod versions: "+iv+" / "+sv);
            if(!pinsVerified){
                verifyPin("iris",2438548,"3e3f94d2d5cdcb8145c4385d521974aa2d8669b2cc212351f70cf06488182e83");
                verifyPin("sodium",1162994,"7acd7af2ef75ec883a6872c17494ead65e38025151eb08a1d60e36d34377f403");
                pinsVerified=true;
            }
            var type=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var configType=Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig");
            Object api=type.getMethod("getInstance").invoke(null);
            Object config=type.getMethod("getConfig").invoke(api);
            boolean enabled=(Boolean)configType.getMethod("areShadersEnabled").invoke(config);
            boolean active=(Boolean)type.getMethod("isShaderPackInUse").invoke(api);
            check(!enabled&&!active,"Shader-off experiment has shaders enabled or active at "+stage);
            latest=Map.of("mode","iris-off","iris_loaded",true,"sodium_loaded",true,"oculus_loaded",false,
                    "iris_version",iv,"sodium_version",sv,"shaders_enabled",enabled,"shader_pack_in_use",active,
                    "runtime_pins_verified",true);
            checkpoints.put(stage,latest);
        }catch(ReflectiveOperationException error){
            throw new IllegalStateException("Cannot verify actual pinned Iris API state at "+stage,error);
        }catch(Exception error){throw new IllegalStateException("Cannot verify actual shader test environment at "+stage,error);}
    }
    Map<String,Object> environment(){
        if(!latest.isEmpty())return latest;
        // Early reports may precede the title-screen API. Never certify an
        // unsampled shader state or silently label an Iris launch as baseline.
        if(MODE.equals("baseline"))return Map.of("iris_loaded",ModList.get().isLoaded("iris"),
                "oculus_loaded",ModList.get().isLoaded("oculus"),"mode","baseline-no-shader");
        return Map.of("mode",MODE,"state","not-sampled");
    }
    Map<String,Map<String,Object>> checkpoints(){return Map.copyOf(checkpoints);}
}
