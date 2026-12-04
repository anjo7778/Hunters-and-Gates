package com.huntersandgates.society;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.zip.GZIPOutputStream;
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
            // The native convenience writer uses StringFallbackDataOutput,
            // replacing an oversized UTF value with an empty string. A durable
            // owner checkpoint must fail instead of publishing altered state.
            // Keep the identical native unnamed-root/GZIP format, using the
            // public strict writer and closing the complete stream before force.
            try(var file=Files.newOutputStream(temporary,StandardOpenOption.WRITE,
                        StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.SYNC);
                var buffered=new BufferedOutputStream(file);
                var compressed=new GZIPOutputStream(buffered);
                var output=new DataOutputStream(new BufferedOutputStream(compressed))){
                NbtIo.writeUnnamedTag(root,output);
            }
            try(var channel=FileChannel.open(temporary,StandardOpenOption.WRITE)){channel.force(true);}
            Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            try(var channel=FileChannel.open(target,StandardOpenOption.WRITE)){channel.force(true);}
        }finally{
            Files.deleteIfExists(temporary);
        }
    }
    private AtomicSocietySave(){}
}
