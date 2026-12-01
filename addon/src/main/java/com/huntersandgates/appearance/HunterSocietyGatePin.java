package com.huntersandgates.appearance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Exact reviewed native GateEntryScreen ABI and byte identity. */
public final class HunterSocietyGatePin {
    public static final int SIZE=2664252;
    public static final String SHA256="f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd";
    private HunterSocietyGatePin(){}
    public static boolean matches(Path file){
        if(file==null)return false;
        try{
            if(!Files.isRegularFile(file)||Files.isSymbolicLink(file)||Files.size(file)!=SIZE)return false;
            byte[] raw;
            try(var in=Files.newInputStream(file)){raw=in.readNBytes(SIZE+1);}
            return raw.length==SIZE&&SHA256.equals(HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(raw)));
        }catch(IOException|SecurityException|NoSuchAlgorithmException error){return false;}
    }
}
