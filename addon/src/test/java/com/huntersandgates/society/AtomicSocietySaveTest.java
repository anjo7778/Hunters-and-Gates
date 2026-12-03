package com.huntersandgates.society;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AtomicSocietySaveTest {
    @TempDir Path directory;
    private static CompoundTag snapshot(int value){
        var data=new CompoundTag();data.putInt("checkpoint",value);
        var root=new CompoundTag();root.put("data",data);return NbtUtils.addCurrentDataVersion(root);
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
}
