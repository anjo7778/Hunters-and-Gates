package com.huntersandgates.families.sans.client.music;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Objects;

/** A client-selected, external Vorbis stream. No file is copied, cached as an
 * asset, serialized into character data, uploaded, or transmitted to peers. */
public final class LocalSoundtrackFile {
    private static final long MAX_BYTES=64L*1024*1024;
    private final Path path;
    private final long bytes;
    private final java.nio.file.attribute.FileTime modified;
    private final Object key;
    private final int channels,sampleRate;
    private LocalSoundtrackFile(Path path,BasicFileAttributes attributes,int channels,int sampleRate){
        this.path=path;bytes=attributes.size();modified=attributes.lastModifiedTime();key=attributes.fileKey();
        this.channels=channels;this.sampleRate=sampleRate;
    }
    private static BasicFileAttributes attributes(Path path)throws IOException{
        var info=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if(!info.isRegularFile()||info.isSymbolicLink()||info.size()<64||info.size()>MAX_BYTES)
            throw new IOException("Select a regular local Vorbis OGG within the supported size");
        return info;
    }
    public static LocalSoundtrackFile inspect(Path selected)throws IOException{
        Path path=Objects.requireNonNull(selected).toAbsolutePath().normalize();var info=attributes(path);
        try(var stream=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){
            byte[] page=stream.readNBytes(27);
            if(page.length!=27||page[0]!='O'||page[1]!='g'||page[2]!='g'||page[3]!='S'||page[4]!=0||(page[5]&2)==0)
                throw new IOException("The selected soundtrack is not an OGG beginning-of-stream page");
            int count=Byte.toUnsignedInt(page[26]);byte[] table=stream.readNBytes(count);
            if(count==0||table.length!=count)throw new IOException("Missing OGG packet table");
            int packet=0;boolean complete=false;
            for(byte segment:table){int length=Byte.toUnsignedInt(segment);packet+=length;if(length<255){complete=true;break;}}
            if(!complete||packet<30||packet>4096)throw new IOException("Unsupported Vorbis identification packet");
            byte[] header=stream.readNBytes(30);
            if(header.length!=30||!Arrays.equals(Arrays.copyOf(header,7),new byte[]{1,'v','o','r','b','i','s'}))
                throw new IOException("Minecraft requires OGG Vorbis audio");
            var data=ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            int version=data.getInt(7),channels=Byte.toUnsignedInt(header[11]),rate=data.getInt(12);
            if(version!=0||(channels!=1&&channels!=2)||rate<8000||rate>192000||(header[29]&1)==0)
                throw new IOException("Unsupported Vorbis channels or sample rate");
            var inspected=new LocalSoundtrackFile(path,info,channels,rate);
            inspected.checkIdentity();
            return inspected;
        }
    }
    private void checkIdentity()throws IOException{
        var current=attributes(path);
        if(current.size()!=bytes||!current.lastModifiedTime().equals(modified)||!Objects.equals(current.fileKey(),key))
            throw new IOException("The local soundtrack changed; reload its client resources");
    }
    public InputStream open()throws IOException{
        checkIdentity();
        var opened=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS);
        try{checkIdentity();return opened;}
        catch(IOException|RuntimeException failure){
            try{opened.close();}catch(IOException cleanup){failure.addSuppressed(cleanup);}
            throw failure;
        }
    }
    public int channels(){return channels;}
    public int sampleRate(){return sampleRate;}
    public long bytes(){return bytes;}
}
