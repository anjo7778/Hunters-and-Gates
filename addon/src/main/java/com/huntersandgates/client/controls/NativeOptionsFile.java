package com.huntersandgates.client.controls;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** A transaction around Minecraft's own options writer, never a replacement
 * serializer. Original bytes and recovery files stay in the local options folder.
 */
public final class NativeOptionsFile {
    private NativeOptionsFile(){}
    public static final class SaveFailure extends IllegalStateException {
        private final boolean memoryRestored,diskRestored;
        private final Path recoveryFile;
        private SaveFailure(boolean memory,boolean disk,Path recovery,Exception cause){
            super("Could not save controls. "+(memory?"Previous bindings restored in memory. ":"In-memory restoration could not be verified. ")
                    +(disk?"Original options file restored and verified.":"Options file restoration could not be verified."
                    +(recovery==null?"":" Local recovery copy: "+recovery.getFileName())),cause);
            memoryRestored=memory;diskRestored=disk;recoveryFile=recovery;
        }
        public boolean memoryRestored(){return memoryRestored;}
        public boolean diskRestored(){return diskRestored;}
        public Path recoveryFile(){return recoveryFile;}
    }

    public static void save(Path requested,Set<String> nativeRows,Map<String,String> bindings,
                            Runnable apply,Runnable restoreMemory,Runnable nativeSave){
        final Path file;final byte[] original;final boolean existed;final Path backup;
        try{
            if(Files.isSymbolicLink(requested)&&!Files.exists(requested))throw new IOException("Options link has no readable target");
            existed=Files.exists(requested);
            file=existed?requested.toRealPath():requested.toAbsolutePath().getParent().toRealPath().resolve(requested.getFileName());
            if(existed&&!Files.isRegularFile(file))throw new IOException("Options path is not a regular file");
            original=existed?Files.readAllBytes(file):new byte[0];
            if(existed){
                backup=Files.createTempFile(file.getParent(),"hg-controls-",".backup");
                try{
                    Files.write(backup,original);
                    try(var channel=FileChannel.open(backup,StandardOpenOption.WRITE)){channel.force(true);}
                    if(!Arrays.equals(original,Files.readAllBytes(backup)))throw new IOException("Options recovery copy was not retained");
                }catch(IOException failure){Files.deleteIfExists(backup);throw failure;}
            }else backup=null;
        }catch(IOException failure){throw new IllegalStateException("Could not preserve the original options file. No controls were changed.",failure);}
        var required=new HashSet<>(nativeRows);
        // Detect loss of unrelated native rows, including a partially written
        // prefix. Old bindings for removed mods may legitimately disappear.
        for(String key:rows(original,false).keySet())
            if(!key.startsWith("key_")&&!key.equals("fullscreenResolution"))required.add(key);
        boolean retainBackup=false;
        try{
            apply.run();nativeSave.run();verify(file,required,bindings);
        }catch(Exception failure){
            boolean memory=false,disk=false;
            try{restoreMemory.run();memory=true;}catch(Exception restoreFailure){failure.addSuppressed(restoreFailure);}
            try{
                if(existed)Files.move(backup,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                else Files.deleteIfExists(file);
                disk=existed?Files.isRegularFile(file)&&Arrays.equals(original,Files.readAllBytes(file)):!Files.exists(file);
                if(!disk)throw new IOException("Restored options bytes did not match the original");
            }catch(IOException restoreFailure){failure.addSuppressed(restoreFailure);}
            retainBackup=!disk&&backup!=null&&Files.isRegularFile(backup);
            throw new SaveFailure(memory,disk,retainBackup?backup:null,failure);
        }finally{
            if(!retainBackup&&backup!=null)try{Files.deleteIfExists(backup);}catch(IOException ignored){}
        }
    }

    public static void verify(Path file,Set<String> requiredRows,Map<String,String> bindings)throws IOException{
        byte[] bytes=Files.readAllBytes(file);
        if(bytes.length==0||bytes[bytes.length-1]!='\n')throw new IOException("Native options output is incomplete");
        Map<String,String> actual;
        try{actual=rows(bytes,true);}catch(IllegalArgumentException failure){throw new IOException("Native options output is malformed",failure);}
        if(!actual.keySet().containsAll(requiredRows)||!actual.keySet().containsAll(bindings.keySet()))
            throw new IOException("Native options output omitted required rows");
        for(var expected:bindings.entrySet())if(!expected.getValue().equals(actual.get(expected.getKey())))
            throw new IOException("Native options did not retain a reviewed binding");
    }
    private static Map<String,String> rows(byte[] bytes,boolean strict){
        var out=new LinkedHashMap<String,String>();
        for(String line:new String(bytes,StandardCharsets.UTF_8).split("\\R")){
            if(line.isEmpty())continue;
            int colon=line.indexOf(':');
            if(colon<=0){if(strict)throw new IllegalArgumentException("Missing option name");continue;}
            String key=line.substring(0,colon),value=line.substring(colon+1);
            if(out.put(key,value)!=null&&strict)throw new IllegalArgumentException("Duplicate option name");
        }
        return out;
    }
}
