package com.huntersandgates.test.city;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.locating.IModFile;

/** Test-only observation of the actual packaged runtime. Never installs a mod,
 * changes a world/owner, loads a chunk or substitutes a loose proof receipt. */
public final class NativeParkingPackagedRuntime {
    public static final String LOOSE="pack-cities-transport-society-city-provider-preview-no-food-mods-no-currency-mod-preserve-baseline-no-tacz";
    public static final String PACKAGED="pack-cities-transport-society-city-provider-packaged-no-food-mods-no-currency-mod-preserve-baseline-no-tacz";
    private static final String PROPERTY="huntersgates.cityParkingRuntimeProfile";
    private static final String PRESET="huntersgates_city_provider:parking_pilot";
    private static final String PROVIDER="huntersgates_city_provider";
    private static final String NESTED="META-INF/jarjar/wukong-native-staff-1.0.0-neoforge-staff-port.1.jar";
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static final String SESSION=UUID.randomUUID().toString();
    private static final Map<String,List<String>> CLASSES=Map.of(
        "huntersgates",List.of("com/huntersandgates/HuntersGates.class",
            "com/huntersandgates/transport/service/TransportService.class",
            "com/huntersandgates/transport/service/NativeRoadNavigation.class",
            "com/huntersandgates/evolution/time/LivingTimeServer.class"),
        PROVIDER,List.of("com/huntersandgates/cityprovider/CityWorldProvider.class"),
        "wukong",List.of("com/p1nero/wukong/WukongMoveset.class"));
    private static Path directory,root,runtimeFile,generatorFile;
    private static JsonObject manifest;
    private static String phase,source,run;
    private NativeParkingPackagedRuntime(){}

    public static boolean packaged(){
        String value=System.getProperty(PROPERTY,LOOSE);
        require(Set.of(LOOSE,PACKAGED).contains(value),"Unknown explicit native parking runtime profile");
        return value.equals(PACKAGED);
    }
    public static void start(Path gameDirectory,String expectedSource,String expectedRun)throws Exception{
        if(!packaged())return;
        require(directory==null,"Packaged runtime attestation was initialized twice");
        directory=gameDirectory.toAbsolutePath().normalize();source=expectedSource;run=expectedRun;
        String cut=System.getProperty("huntersgates.cityParkingCommissionPhase","");
        String nativePhase=System.getProperty("huntersgates.cityParkingNativePhase","");
        phase=nativePhase.equals("reopen")&&cut.equals("none")?"reopen":cut.equals("recovered")?"fresh":cut;
        require(Set.of("prepared","economics","fresh","reopen").contains(phase),"Wrong packaged native process phase");
        manifest=read(directory.resolve("city-parking-source.json"));
        require(manifest.get("schema").getAsInt()==2&&text(manifest,"runtime_profile").equals(PACKAGED)
            &&text(manifest,"source_commit").equals(source)&&text(manifest,"run_id").equals(run)
            &&text(manifest,"preset").equals(PRESET),"Packaged process has a loose or foreign source manifest");
        // The generated native directory is exactly repository/addon/build/name.
        root=directory.getParent().getParent().getParent();
        require(directory.getFileName().toString().matches("city-parking-packaged-native-[a-z0-9_-]{1,48}"),"Wrong packaged proof directory");
        var launch=manifest.getAsJsonObject("launch").getAsJsonObject("processes").getAsJsonObject(phase);
        String folders=System.getProperty("fml.modFolders","");
        require(folders.equals(text(launch,"mod_classes")),"Actual packaged JVM has different loose mod-folder authority");
        String environmentFolders=System.getenv("MOD_CLASSES"),foldersFile=System.getProperty("fml.modFoldersFile","");
        require((environmentFolders==null||environmentFolders.equals(folders))&&foldersFile.isEmpty(),
            "Actual FML environment/file authority adds or replaces the frozen fixture-only mod roots");
        var actualClasspath=Arrays.stream(System.getProperty("java.class.path","").split(Pattern.quote(File.pathSeparator)))
            .map(value->Path.of(value).toAbsolutePath().normalize().toString()).toList();
        var expectedClasspath=new ArrayList<String>();
        for(var value:launch.getAsJsonArray("classpath"))expectedClasspath.add(Path.of(value.getAsString()).toAbsolutePath().normalize().toString());
        require(actualClasspath.equals(expectedClasspath),"Actual JVM classpath differs from the original packaged ModDev export");
        var artifactRows=manifest.getAsJsonObject("artifacts");
        var core=ModList.get().getModFileById("huntersgates").getFile();
        var provider=ModList.get().getModFileById(PROVIDER).getFile();
        var staff=ModList.get().getModFileById("wukong").getFile();
        var mods=new LinkedHashMap<String,Object>();
        mods.put("huntersgates",artifact("huntersgates",core,artifactRows.getAsJsonObject("huntersgates")));
        mods.put(PROVIDER,artifact(PROVIDER,provider,artifactRows.getAsJsonObject(PROVIDER)));
        require(staff.getDiscoveryAttributes().parent()==core,"Actual Wukong mod is not nested in the original core artifact");
        String nestedHash=text(manifest.getAsJsonObject("nested_runtime_sha256"),NESTED);
        require(hash(staff.getFilePath()).equals(nestedHash)&&hash(core.findResource(NESTED)).equals(nestedHash),"Actual nested staff bytes changed");
        mods.put("wukong",Map.of("version",version("wukong"),"sha256",nestedHash,
            "parent_mod","huntersgates","parent_sha256",text(artifactRows.getAsJsonObject("huntersgates"),"sha256"),
            "native_path",staff.getFilePath().toUri().toString()));
        require(version("wukong").equals("1.0.0-neoforge-staff-port.1"),"Wrong actual nested staff version");
        var dependencies=new LinkedHashMap<String,Object>();
        for(var expected:Map.of("cityworld","7.3.1","roads","2.0.0","tellus","0.8.4").entrySet()){
            var file=ModList.get().getModFileById(expected.getKey()).getFile();
            require(version(expected.getKey()).equals(expected.getValue()),"A native provider candidate replaced the pinned runtime");
            Path path=file.getFilePath().toAbsolutePath().normalize();
            var pins=manifest.getAsJsonObject("provider_sha256");
            require(path.getParent().equals(root.resolve("addon/.runtime-libs"))&&pins.has(path.getFileName().toString())
                &&hash(path).equals(text(pins,path.getFileName().toString())),"Actual native provider file differs from its independent pin");
            dependencies.put(expected.getKey(),Map.of("version",expected.getValue(),"path",root.relativize(path).toString().replace('\\','/'),"sha256",hash(path)));
        }
        var allowed=new LinkedHashMap<Path,String>();
        for(var group:List.of("runtime_sha256","provider_sha256"))for(var pin:manifest.getAsJsonObject(group).entrySet())
            allowed.put(root.resolve("addon/.runtime-libs").resolve(pin.getKey()).normalize(),pin.getValue().getAsString());
        for(var row:artifactRows.entrySet())allowed.put(root.resolve(text(row.getValue().getAsJsonObject(),"path")).normalize(),text(row.getValue().getAsJsonObject(),"sha256"));
        require(ModList.get().getModFiles().size()<=128,"Unexpected unbounded actual native mod files");
        var observedFiles=new ArrayList<Object>();
        for(var info:ModList.get().getModFiles()){
            var ids=info.getMods().stream().map(value->value.getModId()).toList();
            var file=info.getFile();
            if(ids.stream().allMatch(value->Set.of("minecraft","neoforge").contains(value)))continue;
            if(ids.equals(List.of("huntersgates_city_parking_test"))){
                require(file.getFilePath().toAbsolutePath().normalize().equals(root.resolve("addon/build/classes/java/cityParkingTest"))
                    ||file.getFilePath().toAbsolutePath().normalize().equals(root.resolve("addon/build/resources/cityParkingTest")),"Unexpected loose fixture location");
                observedFiles.add(Map.of("mods",ids,"kind","original_fixture"));continue;
            }
            IModFile top=file;int depth=0;
            while(top.getDiscoveryAttributes().parent()!=null){require(++depth<=4,"Unexpected nested mod depth");top=top.getDiscoveryAttributes().parent();}
            Path topPath=top.getFilePath().toAbsolutePath().normalize();
            require(allowed.containsKey(topPath)&&hash(topPath).equals(allowed.get(topPath)),"Actual native mod file is outside the frozen packaged inputs");
            observedFiles.add(Map.of("mods",ids,"kind",depth==0?"artifact":"nested","parent_path",root.relativize(topPath).toString().replace('\\','/'),"parent_sha256",allowed.get(topPath)));
        }
        var classes=new LinkedHashMap<String,Object>();
        for(var entry:CLASSES.entrySet())for(String name:entry.getValue()){
            var file=ModList.get().getModFileById(entry.getKey()).getFile();
            var expected=entry.getKey().equals("wukong")?manifest.getAsJsonObject("nested_classes_sha256"):
                artifactRows.getAsJsonObject(entry.getKey()).getAsJsonObject("entries_sha256");
            classes.put(name,loadedClass(file,name,text(expected,name)));
        }
        var result=header();result.add("mods",JSON.toJsonTree(mods));result.add("native_dependencies",JSON.toJsonTree(dependencies));
        result.add("mod_files",JSON.toJsonTree(observedFiles));result.add("classes",JSON.toJsonTree(classes));
        result.add("java_class_path",JSON.toJsonTree(actualClasspath));result.addProperty("mod_folders",folders);
        result.addProperty("mod_classes_environment_present",environmentFolders!=null);
        result.addProperty("mod_classes_environment",environmentFolders==null?"":environmentFolders);
        result.addProperty("mod_folders_file",foldersFile);
        runtimeFile=directory.resolve("city-parking-runtime-"+phase+".json");write(runtimeFile,result);
    }

    public static void level(ServerLevel level)throws Exception{
        if(!packaged())return;
        require(runtimeFile!=null&&Files.isRegularFile(runtimeFile),"No actual packaged JVM attestation preceded owner work");
        if(generatorFile!=null)return;
        require(level.dimension().equals(Level.OVERWORLD)&&level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator,
            "Actual packaged Overworld is not the pinned CityWorld generator");
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var encoded=ChunkGenerator.CODEC.encodeStart(ops,generator).getOrThrow().getAsJsonObject();
        require(text(encoded,"type").equals("cityworld:city")&&text(encoded,"settings").equals(PRESET)
            &&text(encoded,"style").equals("modern")&&text(encoded,"terrain").equals("vanilla")
            &&encoded.get("made_with").getAsInt()==73,"Actual generator selected a test/default/terrain-preview preset");
        var file=ModList.get().getModFileById(PROVIDER).getFile();
        var settings=read(file.findResource("data/huntersgates_city_provider/cityworld/world_settings/parking_pilot.json"));
        var expected=CityWorldSettingsData.CODEC.parse(JsonOps.INSTANCE,settings).getOrThrow();
        var resolved=CityWorldSettingsData.CODEC.encodeStart(JsonOps.INSTANCE,generator.resolvedSettings()).getOrThrow();
        require(resolved.equals(CityWorldSettingsData.CODEC.encodeStart(JsonOps.INSTANCE,expected).getOrThrow()),
            "Actual resolved CityWorld settings differ from the exact packaged parking settings");
        var result=header();result.addProperty("dimension",level.dimension().location().toString());result.addProperty("seed",level.getSeed());
        result.addProperty("preset",PRESET);result.add("generator",encoded);result.add("settings",settings);result.add("resolved_settings",resolved);
        result.addProperty("runtime_attestation_sha256",hash(runtimeFile));
        generatorFile=directory.resolve("city-parking-generator-"+phase+".json");write(generatorFile,result);
    }
    public static void attach(JsonObject record)throws Exception{
        if(!packaged())return;
        require(runtimeFile!=null&&generatorFile!=null,"Missing actual packaged process/generator attestation");
        record.addProperty("runtime_profile",PACKAGED);record.addProperty("runtime_attestation_sha256",hash(runtimeFile));
        record.addProperty("generator_attestation_sha256",hash(generatorFile));
    }
    public static void attach(Map<String,Object> record)throws Exception{
        if(!packaged())return;
        var fields=new JsonObject();attach(fields);
        fields.entrySet().forEach(entry->record.put(entry.getKey(),entry.getValue().getAsString()));
    }
    private static Object artifact(String id,IModFile file,JsonObject expected)throws Exception{
        Path path=file.getFilePath().toAbsolutePath().normalize();
        require(path.equals(root.resolve(text(expected,"path")))&&Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)
            &&hash(path).equals(text(expected,"sha256"))&&Files.size(path)==expected.get("size").getAsLong()
            &&version(id).equals(text(expected,"version")),"Actual packaged mod file is loose, changed or belongs to another release");
        return Map.of("path",root.relativize(path).toString().replace('\\','/'),"sha256",hash(path),"size",Files.size(path),"version",version(id));
    }
    private static Object loadedClass(IModFile file,String resource,String expected)throws Exception{
        Class<?> type=Class.forName(resource.substring(0,resource.length()-6).replace('/','.'),false,NativeParkingPackagedRuntime.class.getClassLoader());
        var location=type.getProtectionDomain().getCodeSource();var actual=type.getResource("/"+resource);
        var nativeResource=file.findResource(resource);
        require(location!=null&&location.getLocation()!=null&&actual!=null
            &&type.getModule().isNamed()&&type.getModule().getName().equals(file.getSecureJar().name()),"Loaded class is outside its actual packaged native module");
        require(actual.toURI().equals(nativeResource.toUri())&&hash(nativeResource).equals(expected),"Loaded class resource has a loose or different native origin");
        try(InputStream input=actual.openStream()){require(hash(input).equals(expected),"Actual loaded class resource bytes differ from the artifact");}
        // SecureJar uses union: origins. Native file identity and resource bytes
        // are compared directly; a file: URL is never assumed here.
        return Map.of("module",type.getModule().getName(),"module_uri",file.getSecureJar().moduleDataProvider().uri().toString(),
            "code_source",location.getLocation().toString(),"class_resource",actual.toString(),
            "mod_resource",nativeResource.toUri().toString(),"sha256",expected);
    }
    private static String version(String id){return ModList.get().getModContainerById(id).orElseThrow().getModInfo().getVersion().toString();}
    private static JsonObject header()throws Exception{
        var result=new JsonObject();result.addProperty("schema",1);result.addProperty("status","observed");result.addProperty("runtime_profile",PACKAGED);
        result.addProperty("phase",phase);result.addProperty("source",source);result.addProperty("run_id",run);result.addProperty("session",SESSION);
        result.addProperty("process_id",ProcessHandle.current().pid());result.addProperty("captured_utc",Instant.now().toString());
        result.addProperty("source_manifest_sha256",hash(directory.resolve("city-parking-source.json")));return result;
    }
    private static JsonObject read(Path file)throws Exception{
        require(Files.isRegularFile(file)&&!Files.isSymbolicLink(file)&&Files.size(file)<=8*1024*1024,"Missing/unbounded original packaged input");
        return JSON.fromJson(Files.readString(file),JsonObject.class);
    }
    private static String text(JsonObject value,String key){require(value!=null&&value.has(key),"Missing packaged field "+key);return value.get(key).getAsString();}
    private static String hash(Path file)throws Exception{require(Files.isRegularFile(file)&&!Files.isSymbolicLink(file),"Missing actual native file");try(var input=Files.newInputStream(file)){return hash(input);}}
    private static String hash(InputStream input)throws Exception{var digest=MessageDigest.getInstance("SHA-256");var bytes=new byte[8192];int n;while((n=input.read(bytes))!=-1)digest.update(bytes,0,n);return HexFormat.of().formatHex(digest.digest());}
    private static void write(Path file,JsonObject value)throws Exception{require(!Files.exists(file),"Packaged native evidence cannot be overwritten");Files.writeString(file,JSON.toJson(value)+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
