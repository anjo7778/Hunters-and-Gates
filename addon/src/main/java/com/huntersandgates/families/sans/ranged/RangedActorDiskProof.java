package com.huntersandgates.families.sans.ranged;

import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.neoforged.neoforge.attachment.AttachmentHolder;

/** Read-only original native save verification for the migration worker.
 * No actor, world or mutable capability is accessed on this IO thread. */
final class RangedActorDiskProof {
    enum Result { MATCH,PENDING,QUARANTINED }
    private static final long MAX_COMPRESSED=16L*1024*1024,MAX_NATIVE=32L*1024*1024;
    private RangedActorDiskProof(){}
    static Result verify(Path playerDirectory,RangedActorJournal.Saved expected){
        try{
            if(!Files.isDirectory(playerDirectory,LinkOption.NOFOLLOW_LINKS)
                    ||!playerDirectory.toRealPath().equals(playerDirectory.toAbsolutePath().normalize()))return Result.QUARANTINED;
            var file=playerDirectory.resolve(expected.owner()+".dat");
            if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS))return Result.PENDING;
            var before=Files.readAttributes(file,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(!before.isRegularFile()||before.isSymbolicLink()||before.size()<1||before.size()>MAX_COMPRESSED
                    ||!file.toRealPath().equals(file.toAbsolutePath().normalize()))return Result.QUARANTINED;
            net.minecraft.nbt.CompoundTag nativeSave;
            try(var channel=FileChannel.open(file,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS);
                var input=Channels.newInputStream(channel)){
                nativeSave=NbtIo.readCompressed(input,NbtAccounter.create(MAX_NATIVE));
            }
            var after=Files.readAttributes(file,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(!Objects.equals(before.fileKey(),after.fileKey())||before.size()!=after.size()
                    ||!before.lastModifiedTime().equals(after.lastModifiedTime()))return Result.PENDING;
            if(!nativeSave.hasUUID("UUID")||!nativeSave.getUUID("UUID").equals(expected.owner()))return Result.QUARANTINED;
            var attachments=nativeSave.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
            if(!attachments.contains(RangedActorJournal.SERIALIZED_KEY))return Result.PENDING;
            if(!attachments.contains(RangedActorJournal.SERIALIZED_KEY,net.minecraft.nbt.Tag.TAG_COMPOUND))return Result.QUARANTINED;
            var actual=RangedActorJournal.decode(expected.owner(),attachments.getCompound(RangedActorJournal.SERIALIZED_KEY));
            if(actual.isEmpty())return Result.QUARANTINED;
            return actual.filter(expected::equals).isPresent()?Result.MATCH:Result.PENDING;
        }catch(java.io.IOException unavailable){return Result.PENDING;}
        catch(RuntimeException malformed){return Result.QUARANTINED;}
    }
}
