package com.huntersandgates.integration.system;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

/** Original archive identity and bounded class metadata; no donor class is executed. */
public final class PinnedSystemRoute {
    public record Pin(String id,long size,String sha256){}
    public static final Pin SLR=new Pin("sololeveling",42573194L,"06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb");
    public static final Pin SLS=new Pin("sls",349626L,"04bbce31305aa29ee806eb88ebfa2f7c4a031f44a95ba824ddf366af50fa8d0b");
    public static final Pin DUNGEONS=new Pin("slrdungeons",89310737L,"e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197");
    private static final int MAX_CLASS=512*1024;
    private PinnedSystemRoute(){}
    private static void requirePin(Path path,Pin pin)throws IOException{
        if(path==null||Files.isSymbolicLink(path)||!Files.isRegularFile(path)||Files.size(path)!=pin.size())
            throw new IOException("Missing exact native routing archive: "+pin.id());
        try{
            var digest=MessageDigest.getInstance("SHA-256");long total=0;
            try(var in=Files.newInputStream(path)){
                byte[] buffer=new byte[65536];
                for(int n;(n=in.read(buffer))!=-1;){
                    total+=n;if(total>pin.size())throw new IOException("Archive changed during read");
                    digest.update(buffer,0,n);
                }
            }
            if(total!=pin.size()||!pin.sha256().equals(HexFormat.of().formatHex(digest.digest())))
                throw new IOException("Changed native routing archive: "+pin.id());
        }catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    private static ClassNode read(Path path,String owner)throws IOException{
        try(var archive=new ZipFile(path.toFile())){
            var entries=archive.stream().filter(e->e.getName().equals(owner+".class")).limit(2).toList();
            if(entries.size()!=1||entries.getFirst().getSize()<=0||entries.getFirst().getSize()>MAX_CLASS)
                throw new IOException("Missing, duplicated or oversized native subscriber: "+owner);
            byte[] bytes;
            try(var in=archive.getInputStream(entries.getFirst())){bytes=in.readNBytes(MAX_CLASS+1);}
            if(bytes.length!=entries.getFirst().getSize())throw new IOException("Truncated subscriber class");
            var node=new ClassNode();
            new ClassReader(bytes).accept(node,ClassReader.SKIP_CODE|ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
            return node;
        }
    }
    public static SystemRouteOrder.Plan inspect(Path slr,Path sls,Path dungeon)throws IOException{
        requirePin(slr,SLR);requirePin(sls,SLS);requirePin(dungeon,DUNGEONS);
        return SystemRouteOrder.choose(read(sls,SystemRouteOrder.SLS),read(dungeon,SystemRouteOrder.DUNGEONS));
    }
}
