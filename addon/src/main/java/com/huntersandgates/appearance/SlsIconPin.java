package com.huntersandgates.appearance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Published SLS file 1.2.2 actually declares internal version 1.2.0. */
public final class SlsIconPin {
    public static final String RELEASE="1.2.2",METADATA_VERSION="1.2.0";
    public static final int SIZE=349626;
    public static final String SHA256="04bbce31305aa29ee806eb88ebfa2f7c4a031f44a95ba824ddf366af50fa8d0b";
    private SlsIconPin(){}
    public static boolean matches(String version,Path path){
        if(!METADATA_VERSION.equals(version)||path==null)return false;
        try{
            if(!Files.isRegularFile(path)||Files.size(path)!=SIZE)return false;
            byte[] data;
            try(var in=Files.newInputStream(path)){data=in.readNBytes(SIZE+1);}
            if(data.length!=SIZE)return false;
            return SHA256.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)));
        }catch(IOException|SecurityException|NoSuchAlgorithmException unavailable){return false;}
    }
}
