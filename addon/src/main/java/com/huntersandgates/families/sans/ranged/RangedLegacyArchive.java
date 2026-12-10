package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** Create-only historical archive. Never load its entity NBT onto a player,
 * infer learned/new Authority from a file, or treat its receipt as migration
 * readiness. Full offline backup and actual original custody owners remain
 * required. This staged class has no registered runtime caller. */
public final class RangedLegacyArchive {
    public enum Status { WRITTEN,EXISTING,QUARANTINED,IO_FAILURE }
    public static final class Receipt {
        private final Status status;
        private final Path path;
        private final String sha;
        private Receipt(Status status,Path path,String sha){this.status=status;this.path=path;this.sha=sha;}
        public Status status(){return status;}
        public Path path(){return path;}
        public String fileSha256(){return sha;}
    }
    /** Immutable serialized input only; no actor/world access on the IO worker.
     * Once complete, a future coordinator must revalidate its actual native
     * owner and custody, not reuse an old capture as effect permission. */
    public static final class WriteIntent {
        private final Path destination;
        private final UUID owner;
        private final CompoundTag payload;
        private WriteIntent(Path destination,UUID owner,CompoundTag payload){
            this.destination=destination;this.owner=owner;this.payload=payload.copy();
        }
        public Receipt persist(){return persistRecord(destination,owner,payload);}
    }
    private static final int LIMIT=16*1024*1024;
    private RangedLegacyArchive(){}
    /** Re-open only an already validated historical record on an IO worker.
     * Matching it to a live actor remains a separate native-thread check. */
    static Receipt reopen(Path data,UUID owner,String expectedSha){
        Path file=data.resolve("huntersgates_sans_legacy_"+owner+".dat");
        try{
            regularDirectory(data);read(file,owner);String actual=sha(file);
            return new Receipt(actual.equals(expectedSha)?Status.EXISTING:Status.QUARANTINED,file,actual);
        }catch(Exception invalid){return new Receipt(Status.QUARANTINED,file,"");}
    }
    /** A historical receipt is only a prerequisite for retiring old sources.
     * It is never accepted as actor readiness or new progression authority. */
    static boolean canBeginCleanup(ServerPlayer owner,Receipt receipt){
        if(owner==null||receipt==null||!owner.server.isSameThread()
                ||owner.server.getPlayerList().getPlayer(owner.getUUID())!=owner
                ||owner.serverLevel().getEntity(owner.getUUID())!=owner||!owner.isAlive()||owner.isRemoved()
                ||!PowerPolicyServer.healthy(owner.server)||PowerPolicyServer.sansRangedVersion(owner.server)!=1
                ||PowerCombat.familyAdmissionOpen(owner,PowerFamily.SANS)
                ||receipt.status!=Status.WRITTEN&&receipt.status!=Status.EXISTING
                ||!receipt.sha.matches("[0-9a-f]{64}"))return false;
        try{return receipt.path.equals(owner.server.getWorldPath(LevelResource.ROOT).toRealPath().resolve("data")
                    .resolve("huntersgates_sans_legacy_"+owner.getUUID()+".dat"));}
        catch(Exception unavailable){return false;}
    }
    public static Optional<WriteIntent> prepare(ServerPlayer owner,RangedNativeSkillSnapshot.Snapshot snapshot){
        if(owner==null||snapshot==null||!snapshot.currentForArchive(owner)
                ||!PowerPolicyServer.healthy(owner.server)||PowerPolicyServer.sansRangedVersion(owner.server)!=1
                ||PowerCombat.familyAdmissionOpen(owner,PowerFamily.SANS))return Optional.empty();
        try{
            Path world=owner.server.getWorldPath(LevelResource.ROOT).toRealPath();Path data=world.resolve("data");
            regularDirectory(data);Path destination=data.resolve("huntersgates_sans_legacy_"+owner.getUUID()+".dat");
            if(!destination.normalize().getParent().equals(data))return Optional.empty();
            var payload=new CompoundTag();payload.putInt("schema",1);payload.putUUID("owner",snapshot.owner());
            payload.putString("world",snapshot.world());payload.putLong("captured_game_time",snapshot.tick());
            payload.putString("catalogue",snapshot.catalogueFingerprint());
            payload.put("native_snapshot",snapshot.nativeArchive());payload.put("entity_snapshot",snapshot.entityArchive());
            payload.putInt("observed_legacy_roots",snapshot.roots().size());
            if(payload.sizeInBytes()<0||payload.sizeInBytes()>LIMIT)return Optional.empty();
            return Optional.of(new WriteIntent(destination,owner.getUUID(),payload));
        }catch(Exception invalid){return Optional.empty();}
    }
    private static void regularDirectory(Path directory)throws Exception{
        if(!Files.isDirectory(directory,LinkOption.NOFOLLOW_LINKS)
                ||!directory.toRealPath().equals(directory.toAbsolutePath().normalize()))
            throw new IllegalArgumentException("Original unlinked world data directory required");
    }
    private static CompoundTag read(Path file,UUID owner)throws Exception{
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)
                ||!file.toRealPath().equals(file.toAbsolutePath().normalize())||Files.size(file)>LIMIT)
            throw new IllegalArgumentException("Original archive is not a bounded unlinked native file");
        var payload=NbtIo.readCompressed(file,NbtAccounter.create(LIMIT));validate(payload,owner);return payload;
    }
    private static void validate(CompoundTag payload,UUID owner){
        if(!payload.contains("schema",Tag.TAG_INT)||payload.getInt("schema")!=1||!payload.hasUUID("owner")
                ||!payload.getUUID("owner").equals(owner)||!payload.contains("world",Tag.TAG_STRING)
                ||ResourceLocation.tryParse(payload.getString("world"))==null
                ||!payload.contains("captured_game_time",Tag.TAG_LONG)||payload.getLong("captured_game_time")<0
                ||!payload.contains("catalogue",Tag.TAG_STRING)||!payload.getString("catalogue").matches("[0-9a-f]{64}")
                ||!payload.contains("native_snapshot",Tag.TAG_COMPOUND)||!payload.contains("entity_snapshot",Tag.TAG_COMPOUND)
                ||!payload.contains("observed_legacy_roots",Tag.TAG_INT)||payload.getInt("observed_legacy_roots")!=71
                ||!payload.getCompound("entity_snapshot").hasUUID("UUID")
                ||!payload.getCompound("entity_snapshot").getUUID("UUID").equals(owner))
            throw new IllegalArgumentException("Unknown, foreign or malformed historical archive retained");
    }
    private static String sha(Path file)throws Exception{
        try(var input=Files.newInputStream(file)){
            var digest=MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[65536];int read;
            while((read=input.read(buffer))!=-1)digest.update(buffer,0,read);return HexFormat.of().formatHex(digest.digest());
        }
    }
    /** Package-private IO transaction supports focused file tests. It issues
     * no native entitlement, and never replaces an existing historical file. */
    static Receipt persistRecord(Path destination,UUID owner,CompoundTag payload){
        try{
            regularDirectory(destination.getParent());
            if(Files.exists(destination,LinkOption.NOFOLLOW_LINKS)){
                read(destination,owner);return new Receipt(Status.EXISTING,destination,sha(destination));
            }
            validate(payload,owner);
            if(payload.sizeInBytes()<0||payload.sizeInBytes()>LIMIT)return new Receipt(Status.QUARANTINED,destination,"");
            var encoded=new ByteArrayOutputStream();NbtIo.writeCompressed(payload,encoded);byte[] bytes=encoded.toByteArray();
            if(bytes.length>LIMIT)return new Receipt(Status.QUARANTINED,destination,"");
            try(var output=FileChannel.open(destination,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
                var buffer=ByteBuffer.wrap(bytes);while(buffer.hasRemaining())output.write(buffer);output.force(true);
            }catch(FileAlreadyExistsException raced){
                read(destination,owner);return new Receipt(Status.EXISTING,destination,sha(destination));
            }
            if(!payload.equals(read(destination,owner)))return new Receipt(Status.QUARANTINED,destination,"");
            return new Receipt(Status.WRITTEN,destination,sha(destination));
        }catch(IllegalArgumentException invalid){
            return new Receipt(Status.QUARANTINED,destination,"");
        }catch(Exception invalid){
            // Preserve even our own failed/partial archive. A failed receipt
            // cannot authorize cleanup; an existing unknown file is not reset.
            return new Receipt(Files.exists(destination,LinkOption.NOFOLLOW_LINKS)?Status.QUARANTINED:Status.IO_FAILURE,destination,"");
        }
    }
}
