package com.huntersandgates.appearance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Separate local cosmetic file, never rewrites skin PNGs or native options. */
public final class EyeAnchorStore {
    private EyeAnchorStore(){}
    public static EyeAnchor load(Path file){
        try{
            if(!Files.isRegularFile(file)||Files.isSymbolicLink(file)||Files.size(file)>128)
                return EyeAnchor.DEFAULT;
            return EyeAnchor.decode(Files.readString(file,StandardCharsets.UTF_8).trim());
        }catch(IOException|IllegalArgumentException invalid){return EyeAnchor.DEFAULT;}
    }
    public static void save(Path file,EyeAnchor value)throws IOException{
        var target=file.toAbsolutePath().normalize();
        if(value==null||Files.isSymbolicLink(target))throw new IOException("Unsafe eye anchor file");
        Files.createDirectories(target.getParent());
        var temporary=Files.createTempFile(target.getParent(),"hg-eye-",".tmp");
        try{
            Files.writeString(temporary,value.encode()+"\n",StandardCharsets.UTF_8);
            try{Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ignored){Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temporary);}
    }
}
