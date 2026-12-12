package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.client.music.LocalSoundtrackFile;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LocalSoundtrackTest {
    @TempDir Path folder;

    // Identification page fragment only. No decoder or listening claim.
    private byte[] page(){
        var b=ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{79,103,103,83,0,2});
        b.position(26);b.put(new byte[]{1,30,1,118,111,114,98,105,115});
        b.putInt(0).put((byte)2).putInt(48000);b.put(57,(byte)1);
        return b.array();
    }
    @Test void opensTheSameObservedFileForAnotherLoop()throws Exception{
        var path=Files.write(folder.resolve("loop.ogg"),page());
        var selected=LocalSoundtrackFile.inspect(path);
        assertEquals(2,selected.channels());assertEquals(48000,selected.sampleRate());
        try(var a=selected.open();var b=selected.open()){assertArrayEquals(page(),a.readAllBytes());assertEquals(79,b.read());}
    }
    @Test void replacementWithTheSameLengthAndTimeCannotBorrowAFileKey()throws Exception{
        var path=Files.write(folder.resolve("loop.ogg"),page());
        var key=Files.readAttributes(path,java.nio.file.attribute.BasicFileAttributes.class).fileKey();
        var time=Files.getLastModifiedTime(path);var selected=LocalSoundtrackFile.inspect(path);
        Files.move(path,folder.resolve("previous.ogg"));
        var other=page();other[40]=1;
        Files.setLastModifiedTime(Files.write(path,other),time);
        if(key!=null)assertThrows(IOException.class,selected::open);
        Files.write(path,new byte[65]);
        assertThrows(IOException.class,selected::open);
    }
    @Test void invalidHeadersAreRejectedBeforeTheNativeDecoder()throws Exception{
        var path=folder.resolve("bad.ogg");
        for(int offset:new int[]{0,5,26,27,28,29,39,57}){
            var data=page();data[offset]=0;Files.write(path,data);
            assertThrows(IOException.class,()->LocalSoundtrackFile.inspect(path),"header offset "+offset);
        }
        var badRate=page();ByteBuffer.wrap(badRate).order(ByteOrder.LITTLE_ENDIAN).putInt(40,192001);
        Files.write(path,badRate);assertThrows(IOException.class,()->LocalSoundtrackFile.inspect(path));
        assertThrows(IOException.class,()->LocalSoundtrackFile.inspect(folder));
    }
}
