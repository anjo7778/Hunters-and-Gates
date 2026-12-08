package com.huntersandgates.integration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/** Read-only observation of an existing native primary checkpoint.
 * Never consults a live SavedData cache, backup, or recovery file; never
 * initializes a ledger. A caller must bind the actual native owner path
 * and establish the completed save/flush barrier separately. File readback
 * is not by itself proof of an fsync or power-loss durability. */
public final class PrimarySavedDataCheckpoint {
    private PrimarySavedDataCheckpoint() {}

    public static Optional<CompoundTag> read(Path primary,long byteBudget){
        if(primary==null||primary.getFileName()==null||!primary.getFileName().toString().endsWith(".dat")
                ||byteBudget<1)return Optional.empty();
        try{
            var before=attributes(primary);
            if(!before.isRegularFile()||before.size()<1||before.size()>byteBudget)return Optional.empty();
            CompoundTag root;
            try(var input=Files.newInputStream(primary,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){
                root=NbtIo.readCompressed(input,NbtAccounter.create(byteBudget));
            }
            var after=attributes(primary);
            if(!after.isRegularFile()||before.size()!=after.size()
                    ||!before.lastModifiedTime().equals(after.lastModifiedTime())
                    ||!Objects.equals(before.fileKey(),after.fileKey()))return Optional.empty();
            // The evidence reader does not migrate old versions or interpret
            // future data. Only the native current-version envelope is proof.
            if(!root.contains("DataVersion",Tag.TAG_INT)
                    ||root.getInt("DataVersion")!=SharedConstants.getCurrentVersion().getDataVersion().getVersion()
                    ||!root.contains("data",Tag.TAG_COMPOUND))return Optional.empty();
            return Optional.of(root.getCompound("data"));
        }catch(IOException|RuntimeException|LinkageError unavailable){
            return Optional.empty();
        }
    }

    private static BasicFileAttributes attributes(Path path)throws IOException{
        return Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
    }
}
