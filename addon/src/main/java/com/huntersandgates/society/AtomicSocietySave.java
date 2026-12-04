package com.huntersandgates.society;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

/**
 * Preserve the previous complete native Society save if serialization or
 * replacement fails. No independent wallet, population, or stock file.
 * Atomic replacement is required; there is deliberately no truncate fallback.
 */
public final class AtomicSocietySave {
    public static void write(Path destination,CompoundTag root)throws IOException{
        var target=destination.toAbsolutePath().normalize();
        var parent=target.getParent();
        if(parent==null||!Files.isDirectory(parent))throw new IOException("Missing native Society save directory");
        var temporary=Files.createTempFile(parent,".hg-society-", ".tmp");
        try{
            NbtIo.writeCompressed(root,temporary);
            try(var channel=FileChannel.open(temporary,StandardOpenOption.WRITE)){channel.force(true);}
            Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            try(var channel=FileChannel.open(target,StandardOpenOption.WRITE)){channel.force(true);}
        }finally{
            Files.deleteIfExists(temporary);
        }
    }
    private AtomicSocietySave(){}
}
