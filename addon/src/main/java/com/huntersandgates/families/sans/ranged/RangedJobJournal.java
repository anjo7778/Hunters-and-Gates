package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.integration.SaveCheckpointGuard;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/** Server-owned replacement trial custody. Actor tags, old chamber certificates
 * and diagnostics are never imported. Native asynchronous saves must be read
 * back before travel, checkpoint continuation or a native claim is authorized. */
final class RangedJobJournal extends SavedData {
    static final String NAME="huntersgates_sans_ranged_job";
    private static final int MAX_OWNERS=4096,MAX_BYTES=4*1024*1024;
    record Return(String dimension,Vec3 position,float yaw,float pitch){
        Return{
            if(!"minecraft:overworld".equals(dimension)||position==null||!Double.isFinite(position.lengthSqr())
                    ||Math.abs(position.x)>29_999_000||Math.abs(position.z)>29_999_000||Math.abs(position.y)>30_000_000
                    ||!Float.isFinite(yaw)||!Float.isFinite(pitch))throw new IllegalArgumentException("Original finite Overworld return required");
        }
        static Return capture(ServerPlayer p){return new Return(p.level().dimension().location().toString(),p.position(),p.getYRot(),p.getXRot());}
    }
    /** Immutable readout, not a certificate constructor or a reward API. */
    static final class Checkpoint {
        private final UUID owner,attempt;
        private final int completed;
        private final Return home;
        private final boolean pendingReturn;
        private final RangedTrialSkills.Loan loan;
        private Checkpoint(UUID owner,UUID attempt,int completed,Return home,boolean pendingReturn,RangedTrialSkills.Loan loan){
            this.owner=Objects.requireNonNull(owner);this.attempt=Objects.requireNonNull(attempt);this.completed=completed;this.home=Objects.requireNonNull(home);this.pendingReturn=pendingReturn;
            this.loan=loan;
            if(completed<0||completed>RangedJobAttempt.Chamber.values().length)throw new IllegalArgumentException("Invalid chamber checkpoint");
        }
        UUID owner(){return owner;} UUID attempt(){return attempt;} int completed(){return completed;}
        Return home(){return home;} boolean pendingReturn(){return pendingReturn;}
        RangedTrialSkills.Loan loan(){return loan;}
    }
    private final Map<UUID,Checkpoint> owners=new HashMap<>();
    private int schema=1;
    private long revision;
    private long durableRevision=-1;
    private CompoundTag quarantined;
    private boolean unreadable;
    private Path storageDirectory;
    private RangedJobJournal(){}
    boolean healthy(){return !unreadable&&quarantined==null&&revision<Long.MAX_VALUE;}
    Checkpoint read(UUID owner){return healthy()?owners.get(owner):null;}
    boolean matches(Checkpoint checkpoint){return healthy()&&checkpoint!=null&&owners.get(checkpoint.owner)==checkpoint;}
    boolean durable(){return healthy()&&durableRevision==revision;}
    void confirm(DiskProof original){if(healthy()&&original.expected.equals(save(new CompoundTag(),null)))durableRevision=revision;}
    Checkpoint enter(ServerPlayer owner){
        if(!healthy())return null;var old=owners.get(owner.getUUID());
        if(old!=null&&(old.pendingReturn||old.completed==6)||old==null&&owners.size()>=MAX_OWNERS)return null;
        var loan=RangedTrialSkills.capture(owner).orElse(null);if(loan==null)return null;
        var next=new Checkpoint(owner.getUUID(),old==null?UUID.randomUUID():old.attempt,old==null?0:old.completed,Return.capture(owner),true,loan);
        var proposed=new ArrayList<>(owners.values());if(old!=null)proposed.remove(old);proposed.add(next);
        // Test the exact next native payload before changing any original
        // owner, revision or dirty flag. The actual disk proof keeps its same
        // four-MiB parser budget; a long original selected name cannot make a
        // successful reservation unreadable at the following native restart.
        var candidate=encode(new CompoundTag(),proposed,revision+1,schema);
        if(!withinReadBudget(candidate))return null;
        owners.put(owner.getUUID(),next);schema=candidate.getInt("schema");revision++;setDirty();return next;
    }
    Checkpoint checkpoint(Checkpoint expected,RangedJobAttempt actual){
        if(!matches(expected)||!expected.pendingReturn||actual==null||!actual.current()||!actual.id().equals(expected.attempt)
                ||!actual.ownerId().equals(expected.owner)||actual.completed()!=expected.completed+1)return null;
        var next=new Checkpoint(expected.owner,expected.attempt,actual.completed(),expected.home,true,expected.loan);
        owners.put(expected.owner,next);revision++;setDirty();return next;
    }
    Checkpoint returned(Checkpoint expected){
        if(!matches(expected)||!expected.pendingReturn)return null;
        var next=new Checkpoint(expected.owner,expected.attempt,expected.completed,expected.home,false,expected.loan);
        owners.put(expected.owner,next);revision++;setDirty();return next;
    }
    static RangedJobJournal get(MinecraftServer server){
        if(!server.isSameThread())throw new IllegalStateException("Job checkpoint owner requires native server thread");
        var directory=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().resolve("data");
        if(!regularDirectory(directory)||linkedCheckpoint(directory.resolve(NAME+".dat"))||linkedCheckpoint(directory.resolve(NAME+".dat_old")))return blocked();
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<RangedJobJournal>(RangedJobJournal::blocked,RangedJobJournal::load,null);
        var result=storage.get(factory,NAME);if(result!=null){result.storageDirectory=directory;return result;}
        if(SaveCheckpointGuard.mayHaveCheckpoint(directory,NAME))return blocked();
        result=new RangedJobJournal();result.storageDirectory=directory;storage.set(NAME,result);return result;
    }
    private static RangedJobJournal blocked(){var result=new RangedJobJournal();result.unreadable=true;return result;}
    private static boolean regularDirectory(Path directory){
        try{return Files.isDirectory(directory,LinkOption.NOFOLLOW_LINKS)&&directory.toRealPath().equals(directory.toAbsolutePath().normalize());}
        catch(Exception unavailable){return false;}
    }
    private static boolean linkedCheckpoint(Path file){
        if(Files.notExists(file,LinkOption.NOFOLLOW_LINKS))return false;
        try{return !Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||!file.toRealPath().equals(file.toAbsolutePath().normalize());}
        catch(Exception unavailable){return true;}
    }
    private static RangedJobJournal load(CompoundTag root,HolderLookup.Provider ignored){
        try{
            if(!root.getAllKeys().equals(Set.of("schema","revision","owners"))||!root.contains("schema",Tag.TAG_INT)||(root.getInt("schema")!=1&&root.getInt("schema")!=2)
                    ||!root.contains("revision",Tag.TAG_LONG)||root.getLong("revision")<0||!(root.get("owners") instanceof ListTag rows)
                    ||rows.size()>MAX_OWNERS||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Unknown native Job checkpoint");
            var result=new RangedJobJournal();result.revision=root.getLong("revision");result.schema=root.getInt("schema");boolean loans=result.schema==2;
            for(var raw:rows){var row=(CompoundTag)raw;
                var keys=new HashSet<>(Set.of("owner","attempt","completed","dimension","x","y","z","yaw","pitch","return"));if(loans)keys.add("loan");
                if(!row.getAllKeys().equals(keys)||loans&&!row.contains("loan",Tag.TAG_COMPOUND)
                        ||!row.hasUUID("owner")||!row.hasUUID("attempt")||!row.contains("completed",Tag.TAG_INT)||!row.contains("dimension",Tag.TAG_STRING)
                        ||!row.contains("x",Tag.TAG_DOUBLE)||!row.contains("y",Tag.TAG_DOUBLE)||!row.contains("z",Tag.TAG_DOUBLE)
                        ||!row.contains("yaw",Tag.TAG_FLOAT)||!row.contains("pitch",Tag.TAG_FLOAT)||!row.contains("return",Tag.TAG_BYTE)
                        ||row.getByte("return")<0||row.getByte("return")>1)throw new IllegalArgumentException("Invalid native return custody");
                var home=new Return(row.getString("dimension"),new Vec3(row.getDouble("x"),row.getDouble("y"),row.getDouble("z")),row.getFloat("yaw"),row.getFloat("pitch"));
                var loan=loans&&!row.getCompound("loan").isEmpty()?RangedTrialSkills.Loan.decode(row.getCompound("loan")):null;
                var checkpoint=new Checkpoint(row.getUUID("owner"),row.getUUID("attempt"),row.getInt("completed"),home,row.getBoolean("return"),loan);
                if(result.owners.putIfAbsent(checkpoint.owner,checkpoint)!=null)throw new IllegalArgumentException("Duplicate original owner");
            }
            result.durableRevision=result.revision;return result;
        }catch(RuntimeException invalid){var result=new RangedJobJournal();result.quarantined=root.copy();return result;}
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider ignored){
        if(quarantined!=null)return quarantined.copy();if(unreadable)throw new IllegalStateException("Original unreadable Job checkpoint preserved");
        if(storageDirectory!=null&&(!regularDirectory(storageDirectory)||linkedCheckpoint(storageDirectory.resolve(NAME+".dat"))||linkedCheckpoint(storageDirectory.resolve(NAME+".dat_old")))){
            unreadable=true;setDirty(false);throw new IllegalStateException("Original Job checkpoint path changed; cached writes blocked and record retained");
        }
        return encode(root,owners.values(),revision,schema);
    }
    private static CompoundTag encode(CompoundTag root,Collection<Checkpoint> checkpoints,long revision,int schema){
        boolean loans=schema==2||checkpoints.stream().anyMatch(value->value.loan!=null);
        var rows=new ListTag();checkpoints.stream().sorted(Comparator.comparing(Checkpoint::owner)).forEach(value->{
            var row=new CompoundTag();row.putUUID("owner",value.owner);row.putUUID("attempt",value.attempt);row.putInt("completed",value.completed);
            row.putString("dimension",value.home.dimension);row.putDouble("x",value.home.position.x);row.putDouble("y",value.home.position.y);row.putDouble("z",value.home.position.z);
            row.putFloat("yaw",value.home.yaw);row.putFloat("pitch",value.home.pitch);row.putBoolean("return",value.pendingReturn);
            if(loans)row.put("loan",value.loan==null?new CompoundTag():value.loan.encode());rows.add(row);
        });root.putInt("schema",loans?2:1);root.putLong("revision",revision);root.put("owners",rows);return root;
    }
    /** Exact native encoding/readback preflight, not an estimated string/row
     * count and not a larger parser allowance. No actor or journal mutation. */
    private static boolean withinReadBudget(CompoundTag data){
        try{
            var wrapper=new CompoundTag();wrapper.put("data",data.copy());
            NbtUtils.addCurrentDataVersion(wrapper);
            var output=new ByteArrayOutputStream();NbtIo.writeCompressed(wrapper,output);
            if(output.size()<1||output.size()>MAX_BYTES)return false;
            return wrapper.equals(NbtIo.readCompressed(new ByteArrayInputStream(output.toByteArray()),NbtAccounter.create(MAX_BYTES)));
        }catch(Exception invalid){return false;}
    }
    /** Immutable native-save readback input; never access an actor off-thread. */
    record DiskProof(Path directory,CompoundTag expected){
        DiskProof{directory=directory.toAbsolutePath().normalize();expected=expected.copy();}
        boolean matches(){
            try{
                if(!regularDirectory(directory))return false;var file=directory.resolve(NAME+".dat");
                var before=Files.readAttributes(file,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
                if(!before.isRegularFile()||before.isSymbolicLink()||before.size()<1||before.size()>MAX_BYTES||linkedCheckpoint(file))return false;
                CompoundTag actual;
                try(var channel=FileChannel.open(file,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS);var input=Channels.newInputStream(channel)){
                    actual=NbtIo.readCompressed(input,NbtAccounter.create(MAX_BYTES));
                }
                var after=Files.readAttributes(file,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
                return Objects.equals(before.fileKey(),after.fileKey())&&before.size()==after.size()&&before.lastModifiedTime().equals(after.lastModifiedTime())
                        &&actual.contains("data",Tag.TAG_COMPOUND)&&expected.equals(actual.getCompound("data"));
            }catch(Exception unavailable){return false;}
        }
    }
    DiskProof flush(MinecraftServer server){
        if(!server.isSameThread()||!healthy())throw new IllegalStateException("Healthy original native checkpoint required");
        if(get(server)!=this){unreadable=true;setDirty(false);throw new IllegalStateException("Original native Job checkpoint custody changed before saving");}
        var proof=new DiskProof(server.getWorldPath(LevelResource.ROOT).resolve("data"),save(new CompoundTag(),server.registryAccess()));
        server.overworld().getDataStorage().save();return proof;
    }
}
