package com.huntersandgates.families.sans.ranged;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** File transaction controls with synthetic historical payloads only. These
 * are not real native captures, actor readiness or earned progression proof. */
class RangedLegacyArchiveTest {
    @TempDir Path directory;
    private static final UUID OWNER=UUID.fromString("29c7b4d0-68ef-411d-a238-a550f1dec6bc");
    private CompoundTag payload(){
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putUUID("owner",OWNER);tag.putString("world","minecraft:overworld");
        tag.putLong("captured_game_time",120);tag.putString("catalogue","a".repeat(64));tag.putInt("observed_legacy_roots",71);
        var cap=new CompoundTag();cap.putString("Plist","opaque original list; preserve duplicate and unrelated names");
        cap.putDouble("SP",6_000_000_003d);tag.put("native_snapshot",cap);
        var entity=new CompoundTag();entity.putUUID("UUID",OWNER);entity.putByteArray("opaque_custody",new byte[]{3,7,2});
        tag.put("entity_snapshot",entity);return tag;
    }
    @Test void createOnlyNativeNbtRoundTripPreservesTheCompleteProvidedPayload()throws Exception{
        var destination=directory.resolve("archive.dat");var original=payload();original.putLong("unrelated_history",9_000_000_001L);
        var result=RangedLegacyArchive.persistRecord(destination,OWNER,original);
        assertEquals(RangedLegacyArchive.Status.WRITTEN,result.status());
        assertEquals(original,NbtIo.readCompressed(destination,NbtAccounter.create(16*1024*1024)));
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(destination))),result.fileSha256());
    }
    @Test void laterStateCannotOverwriteTheFirstHistoricalArchive()throws Exception{
        var destination=directory.resolve("archive.dat");
        assertEquals(RangedLegacyArchive.Status.WRITTEN,RangedLegacyArchive.persistRecord(destination,OWNER,payload()).status());
        byte[] original=Files.readAllBytes(destination);var changed=payload();changed.putLong("captured_game_time",9999);
        changed.getCompound("native_snapshot").putDouble("SP",0);
        assertEquals(RangedLegacyArchive.Status.EXISTING,RangedLegacyArchive.persistRecord(destination,OWNER,changed).status());
        assertArrayEquals(original,Files.readAllBytes(destination));
    }
    @Test void unknownSchemaForeignOwnerAndWrongPhysicalIdentityAreRetainedExactly()throws Exception{
        for(int variant=0;variant<3;variant++){
            var destination=directory.resolve("unknown-"+variant+".dat");var unknown=payload();
            if(variant==0)unknown.putInt("schema",99);
            else if(variant==1)unknown.putUUID("owner",UUID.randomUUID());
            else unknown.getCompound("entity_snapshot").putUUID("UUID",UUID.randomUUID());
            NbtIo.writeCompressed(unknown,destination);byte[] before=Files.readAllBytes(destination);
            assertEquals(RangedLegacyArchive.Status.QUARANTINED,RangedLegacyArchive.persistRecord(destination,OWNER,payload()).status());
            assertArrayEquals(before,Files.readAllBytes(destination));
        }
    }
    @Test void invalidNewPayloadDoesNotCreateOrReplaceAnyFile()throws Exception{
        var destination=directory.resolve("archive.dat");var invalid=payload();invalid.remove("entity_snapshot");
        assertEquals(RangedLegacyArchive.Status.QUARANTINED,RangedLegacyArchive.persistRecord(destination,OWNER,invalid).status());
        assertFalse(Files.exists(destination));
    }
    @Test void evenAnExistingTruncatedFileIsPreservedInsteadOfBeingReset()throws Exception{
        var destination=directory.resolve("archive.dat");byte[] partial={1,2,3};Files.write(destination,partial);
        assertEquals(RangedLegacyArchive.Status.QUARANTINED,RangedLegacyArchive.persistRecord(destination,OWNER,payload()).status());
        assertArrayEquals(partial,Files.readAllBytes(destination));
    }
}
