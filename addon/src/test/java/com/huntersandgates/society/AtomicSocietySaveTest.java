package com.huntersandgates.society;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AtomicSocietySaveTest {
    @TempDir Path directory;
    private static CompoundTag snapshot(int value){
        var data=new CompoundTag();data.putInt("checkpoint",value);
        var root=new CompoundTag();root.put("data",data);root.putInt("DataVersion",1);return root;
    }
    @Test void completeNativeNbtIsAtomicallyReplacedWithoutSidecarLedger()throws Exception{
        var file=directory.resolve("society.dat");
        AtomicSocietySave.write(file,snapshot(1));
        assertEquals(snapshot(1),NbtIo.readCompressed(file,NbtAccounter.create(1048576)));
        AtomicSocietySave.write(file,snapshot(2));
        assertEquals(snapshot(2),NbtIo.readCompressed(file,NbtAccounter.create(1048576)));
        try(var files=Files.list(directory)){
            assertEquals(1,files.count());
        }
    }
    @Test void failedAtomicReplacementDoesNotDeleteExistingDestination()throws Exception{
        var occupied=Files.createDirectory(directory.resolve("society.dat"));
        var sentinel=Files.writeString(occupied.resolve("keep"),"previous");
        assertThrows(java.io.IOException.class,()->AtomicSocietySave.write(occupied,snapshot(2)));
        assertEquals("previous",Files.readString(sentinel));
        try(var files=Files.list(directory)){
            assertEquals(1,files.count());
        }
    }
    @Test void validStrictCheckpointMatchesNativeCompressedBytesAndReader()throws Exception{
        var expected=snapshot(3);
        var data=expected.getCompound("data");
        data.putString("valid_unicode","\u00e9".repeat(32_000)+"\u0000\u4e16\u754c\ud83d\ude80");
        data.putByteArray("bytes",new byte[]{-128,-1,0,1,127});
        data.putIntArray("integers",new int[]{Integer.MIN_VALUE,0,Integer.MAX_VALUE});
        data.putLongArray("longs",new long[]{Long.MIN_VALUE,0,Long.MAX_VALUE});
        var nativeBytes=new ByteArrayOutputStream();
        NbtIo.writeCompressed(expected,nativeBytes);
        var file=directory.resolve("society.dat");
        AtomicSocietySave.write(file,expected);
        assertArrayEquals(nativeBytes.toByteArray(),Files.readAllBytes(file),
            "Valid values retain the exact native compressed NBT representation");
        assertEquals(expected,NbtIo.readCompressed(file,NbtAccounter.create(1048576)));
    }
}
