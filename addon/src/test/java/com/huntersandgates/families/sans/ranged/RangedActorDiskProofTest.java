package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Actual native NBT/file layout controls with synthetic metadata. A disk MATCH
 * is not a native session, custody settlement, earned trial or paid effect. */
final class RangedActorDiskProofTest {
    @TempDir Path directory;
    private final UUID owner=UUID.fromString("27f7ac45-f586-4131-ac44-506b9c59bc44");
    private RangedActorJournal.Saved expected(){return new RangedActorJournal.Saved(owner,2,RangedActorJournal.Phase.READY,"a".repeat(64),"b".repeat(64));}
    private Path file(){return directory.resolve(owner+".dat");}
    private CompoundTag nativeFile(CompoundTag journal){
        var root=new CompoundTag();root.putUUID("UUID",owner);root.putString("unknown_native_field","keep original");
        var attachments=new CompoundTag();attachments.put(RangedActorJournal.SERIALIZED_KEY,journal);root.put(AttachmentHolder.ATTACHMENTS_NBT_KEY,attachments);return root;
    }
    private void write(CompoundTag value)throws Exception{NbtIo.writeCompressed(value,file());}
    @Test void originalNativeAttachmentLayoutMatchesWithoutChangingAnySavedBytes()throws Exception{
        write(nativeFile(expected().encode()));byte[] before=Files.readAllBytes(file());
        assertEquals(RangedActorDiskProof.Result.MATCH,RangedActorDiskProof.verify(directory,expected()));
        assertArrayEquals(before,Files.readAllBytes(file()));
    }
    @Test void missingOrOlderNativeSaveRemainsPendingInsteadOfCreatingAFile()throws Exception{
        assertEquals(RangedActorDiskProof.Result.PENDING,RangedActorDiskProof.verify(directory,expected()));assertFalse(Files.exists(file()));
        write(nativeFile(new RangedActorJournal.Saved(owner,1,RangedActorJournal.Phase.PENDING,"a".repeat(64),"b".repeat(64)).encode()));
        byte[] before=Files.readAllBytes(file());assertEquals(RangedActorDiskProof.Result.PENDING,RangedActorDiskProof.verify(directory,expected()));assertArrayEquals(before,Files.readAllBytes(file()));
    }
    @Test void foreignNativePlayerIdentityIsQuarantinedWithoutOverwritingIt()throws Exception{
        var root=nativeFile(expected().encode());root.putUUID("UUID",UUID.randomUUID());write(root);byte[] before=Files.readAllBytes(file());
        assertEquals(RangedActorDiskProof.Result.QUARANTINED,RangedActorDiskProof.verify(directory,expected()));assertArrayEquals(before,Files.readAllBytes(file()));
    }
    @Test void futureJournalAndUnknownFieldsRemainWholeAndQuarantined()throws Exception{
        var future=expected().encode();future.putInt("schema",2);future.putString("unknown_future_custody","preserve");write(nativeFile(future));byte[] before=Files.readAllBytes(file());
        assertEquals(RangedActorDiskProof.Result.QUARANTINED,RangedActorDiskProof.verify(directory,expected()));assertArrayEquals(before,Files.readAllBytes(file()));
    }
    @Test void wrongNativeJournalTypeIsQuarantinedRatherThanDefaulted()throws Exception{
        var root=nativeFile(expected().encode());root.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).putString(RangedActorJournal.SERIALIZED_KEY,"unknown raw source");write(root);
        byte[] before=Files.readAllBytes(file());assertEquals(RangedActorDiskProof.Result.QUARANTINED,RangedActorDiskProof.verify(directory,expected()));assertArrayEquals(before,Files.readAllBytes(file()));
    }
    @Test void malformedJournalNeverBecomesReadyThroughPermissiveNumericNbtCoercion(){
        for(String key:new String[]{"schema","revision"}){
            var raw=expected().encode();raw.putDouble(key,1);assertTrue(RangedActorJournal.decode(owner,raw).isEmpty());
        }
        var extension=expected().encode();extension.putBoolean("ready_override",true);assertTrue(RangedActorJournal.decode(owner,extension).isEmpty());
        assertThrows(IllegalStateException.class,()->new RangedActorJournal.Saved(owner,Long.MAX_VALUE,RangedActorJournal.Phase.PENDING,"a".repeat(64),"b".repeat(64)).next(RangedActorJournal.Phase.READY));
    }
}
