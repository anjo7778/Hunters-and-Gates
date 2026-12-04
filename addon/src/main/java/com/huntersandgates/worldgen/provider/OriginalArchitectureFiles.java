package com.huntersandgates.worldgen.provider;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;

/** Installs only original named assets through CityWorld's supported external library. */
public final class OriginalArchitectureFiles {
    private OriginalArchitectureFiles(){}
    public static void install(Path directory,Map<String,byte[]> assets) throws IOException {
        if(assets.isEmpty()||assets.size()>128)throw new IllegalArgumentException("Invalid original architecture library");
        Path base=directory.toAbsolutePath().normalize();long bytes=0;
        // Preflight the entire library before creating anything. Existing player files are never replaced.
        for(var entry:assets.entrySet()){
            String name=entry.getKey();byte[] data=entry.getValue();
            if(!name.matches("(Lowrise|Midrise|Neighborhood)/hg_[a-z0-9_]+\\.nbt(\\.yml)?")||data==null||data.length==0
                    ||data.length>2_097_152||(bytes+=data.length)>16_777_216)throw new IllegalArgumentException("Invalid original architecture asset");
            Path target=base.resolve(name).normalize();
            if(!target.startsWith(base))throw new IllegalArgumentException("Architecture path escapes its library");
            for(Path parent=target;parent!=null;parent=parent.getParent())
                if(Files.isSymbolicLink(parent))throw new IOException("Linked architecture libraries are not supported: "+parent);
            if(Files.exists(target)&&(!Files.isRegularFile(target)||!java.util.Arrays.equals(Files.readAllBytes(target),data)))
                throw new IOException("Original city architecture differs at "+target+". It was preserved; restore the recorded library or use a separate instance.");
        }
        for(var entry:assets.entrySet()){
            Path target=base.resolve(entry.getKey());
            if(!Files.exists(target)){
                Files.createDirectories(target.getParent());
                Files.write(target,entry.getValue(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            }
        }
    }
}
