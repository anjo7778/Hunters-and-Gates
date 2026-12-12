package com.huntersandgates.families.sans.client.ranged;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.neoforged.fml.loading.FMLPaths;

/** A small atomic client file. Unknown/malformed files are preserved and
 * cannot be overwritten by a UI click. Audio bytes are never copied here. */
public final class RangedPresentationConfig {
    private static final com.google.gson.Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static RangedPresentationPreferences value;
    private static boolean writable=true;
    private static String problem="";
    private RangedPresentationConfig(){}
    public static Path file(){return FMLPaths.CONFIGDIR.get().resolve("huntersgates-sans-presentation.json");}
    public static Path audioDirectory(){return FMLPaths.CONFIGDIR.get().resolve("huntersgates-local-audio");}
    public static RangedPresentationPreferences get(){
        if(value!=null)return value;value=RangedPresentationPreferences.DEFAULT;Path path=file();
        try{
            if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return value;
            if(Files.isSymbolicLink(path)||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>32768)
                throw new IOException("Invalid local settings file");
            var root=JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            if(!root.keySet().equals(Set.of("schema","preferences"))||root.get("schema").getAsInt()!=1)
                throw new IOException("Unknown local settings version");
            var prefs=root.getAsJsonObject("preferences");
            if(!prefs.keySet().equals(Set.of("hud","audio","playedTrials"))
                    ||!prefs.getAsJsonObject("hud").keySet().equals(Set.of("visible","x","y","scale","opacity"))
                    ||!prefs.getAsJsonObject("audio").keySet().equals(Set.of("enabled","file","loop","volume","fadeTicks","resume")))
                throw new IOException("Unknown local settings fields");
            value=JSON.fromJson(prefs,RangedPresentationPreferences.class);
        }catch(IOException|RuntimeException invalid){writable=false;problem="preserved_invalid_settings";}
        return value;
    }
    public static String problem(){get();return problem;}
    public static boolean update(UnaryOperator<RangedPresentationPreferences> change){
        var before=get();if(!writable)return false;var next=change.apply(before);if(next.equals(before))return true;
        Path pending=null;
        try{
            Path path=file();Files.createDirectories(path.getParent());
            if(Files.isSymbolicLink(path))throw new IOException("Linked local settings file");
            var root=new JsonObject();root.addProperty("schema",1);root.add("preferences",JSON.toJsonTree(next));
            pending=Files.createTempFile(path.getParent(),"hg-sans-presentation-",".tmp");
            Files.writeString(pending,JSON.toJson(root)+"\n",StandardOpenOption.TRUNCATE_EXISTING);
            try{Files.move(pending,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(java.nio.file.AtomicMoveNotSupportedException unsupported){Files.move(pending,path,StandardCopyOption.REPLACE_EXISTING);}
            value=next;problem="";return true;
        }catch(IOException failure){problem="settings_not_saved";return false;}
        finally{if(pending!=null)try{Files.deleteIfExists(pending);}catch(IOException ignored){}}
    }
}
