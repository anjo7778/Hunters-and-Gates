package com.huntersandgates.progression;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/** Offline migration of the existing power-policy record only. The original
 * world_backup tool creates the full backup; this helper independently verifies
 * that backup and the still-locked source before an atomic metadata-only write.
 * Never call it on production saves without separate operator authorization. */
public final class SharedProgressionAdoption {
    private static void requireReadablePolicy(CompoundTag data) {
        if(!com.huntersandgates.policy.PowerPolicySavedData.load(data.copy(),null).healthy())
            throw new IllegalArgumentException("Original power policy is quarantined; retain it without adoption");
    }

    private static final String VERSION="shared_progression_version";
    private static final String POLICY="huntersgates_world_powers.dat";
    private static final long NBT_LIMIT=16L*1024*1024;
    private SharedProgressionAdoption() {}

    public static void main(String[] args) throws Exception {
        var options=new TreeMap<String,String>();
        boolean apply=false;
        for(int i=0;i<args.length;i++) {
            if(args[i].equals("--apply")) { if(apply) throw new IllegalArgumentException("Duplicate apply flag"); apply=true; }
            else {
                String key=args[i];
                if(!Set.of("--world","--backup").contains(key) || ++i>=args.length || options.put(key,args[i])!=null)
                    throw new IllegalArgumentException("Expected --world, optional --backup, and explicit --apply");
            }
        }
        if(!options.containsKey("--world")) throw new IllegalArgumentException("A closed disposable or explicitly authorized world is required");
        Path world=Path.of(options.get("--world")).toRealPath();
        Path backup=options.containsKey("--backup")?Path.of(options.get("--backup")).toRealPath():null;
        System.out.println("HG_SHARED_PROGRESSION_ADOPTION "+migrate(world,backup,apply));
    }

    public static JsonObject migrate(Path world,Path backup,boolean apply) throws Exception {
        world=world.toRealPath();
        Path lock=world.resolve("session.lock");
        regular(lock);
        if(!Files.isRegularFile(world.resolve("level.dat"),LinkOption.NOFOLLOW_LINKS)
                && !Files.isRegularFile(world.resolve("level.dat_old"),LinkOption.NOFOLLOW_LINKS))
            throw new IllegalArgumentException("Expected an existing Minecraft world");
        try(var channel=FileChannel.open(lock,StandardOpenOption.READ,StandardOpenOption.WRITE);
            var held=channel.tryLock()) {
            if(held==null) throw new IllegalStateException("World is open; close Minecraft and external editors first");
            Path policy=world.resolve("data").resolve(POLICY);
            regular(policy);
            if(Files.size(policy)>NBT_LIMIT) throw new IllegalArgumentException("Power policy exceeds migration byte bound");
            byte[] original=Files.readAllBytes(policy);
            CompoundTag root=NbtIo.readCompressed(policy,NbtAccounter.create(NBT_LIMIT));
            if(!root.contains("data",Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Missing native SavedData payload");
            CompoundTag data=root.getCompound("data");
            if(!data.contains("schema",Tag.TAG_INT) || data.getInt("schema")!=1
                    || !data.contains("revision",Tag.TAG_LONG) || data.getLong("revision")<0
                    || !data.contains("policy_json",Tag.TAG_STRING) || !data.contains("holdings",Tag.TAG_LIST))
                throw new IllegalArgumentException("Unrecognized world power policy; preserve it without migration");
            com.huntersandgates.policy.PowerPolicyCodec.read(data.getString("policy_json"));
            if(!data.contains("legacy_unique_blocked",Tag.TAG_BYTE)
                    || (data.getByte("legacy_unique_blocked")!=0 && data.getByte("legacy_unique_blocked")!=1))
                throw new IllegalArgumentException("Malformed existing ownership metadata");
            var holdings=(net.minecraft.nbt.ListTag)data.get("holdings");
            if(holdings.size()>com.huntersandgates.policy.PowerOwnership.MAX_HOLDERS
                    || (!holdings.isEmpty() && holdings.getElementType()!=Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Malformed existing ownership list");
            var owners=new com.huntersandgates.policy.PowerOwnership();
            var seen=new java.util.HashSet<com.huntersandgates.policy.PowerHolder>();
            for(Tag raw:holdings) {
                var entry=(CompoundTag)raw;
                if(!entry.contains("holder",Tag.TAG_STRING) || !entry.contains("families",Tag.TAG_LIST))
                    throw new IllegalArgumentException("Malformed existing owner");
                var holder=com.huntersandgates.policy.PowerHolder.parse(entry.getString("holder"));
                if(!seen.add(holder)) throw new IllegalArgumentException("Duplicate existing owner");
                var families=(net.minecraft.nbt.ListTag)entry.get("families");
                if(families.isEmpty() || families.size()>com.huntersandgates.policy.PowerOwnership.MAX_FAMILIES_PER_HOLDER
                        || families.getElementType()!=Tag.TAG_STRING)
                    throw new IllegalArgumentException("Malformed existing family archive");
                for(Tag family:families) if(!owners.observe(holder,family.getAsString()))
                    throw new IllegalArgumentException("Duplicate existing family history");
            }
            // Check the unmodified revision first. Incrementing it can mask
            // an invalid ledger one generation ahead of its native owner.
            requireReadablePolicy(data);
            int prior=version(data);
            var result=new JsonObject();
            result.addProperty("schema",1); result.addProperty("previous_version",prior);
            result.addProperty("target_version",1); result.addProperty("policy_before_sha256",sha(original));
            if(prior==1) { result.addProperty("status","ALREADY_ADOPTED"); return result; }
            if(!apply) { result.addProperty("status","PREFLIGHT_ONLY"); return result; }
            if(data.getLong("revision")==Long.MAX_VALUE) throw new IllegalArgumentException("Policy revision exhausted");
            if(backup==null) throw new IllegalArgumentException("A complete independently verified offline backup is required");
            backup=backup.toRealPath();
            if(backup.startsWith(world) || world.startsWith(backup))
                throw new IllegalArgumentException("Backup must be separate from the source world");
            Path manifest=backup.resolve("manifest.json"); regular(manifest);
            if(Files.size(manifest)>64L*1024*1024) throw new IllegalArgumentException("Backup manifest too large");
            var expected=JsonParser.parseString(Files.readString(manifest)).getAsJsonObject();
            if(!expected.equals(inventory(backup.resolve("world"),false))
                    || !expected.equals(inventory(world,true)))
                throw new IllegalStateException("Backup or source inventory changed; no policy write permitted");
            CompoundTag before=root.copy();
            data.putInt(VERSION,1);
            data.putLong("revision",data.getLong("revision")+1);
            requireReadablePolicy(data);
            // Prove the in-memory change is confined to the version and existing revision.
            var restored=root.copy();
            if(before.getCompound("data").contains(VERSION)) restored.getCompound("data").putInt(VERSION,prior);
            else restored.getCompound("data").remove(VERSION);
            restored.getCompound("data").putLong("revision",before.getCompound("data").getLong("revision"));
            if(!restored.equals(before)) throw new IllegalStateException("Unexpected migration mutation");
            Path temporary=policy.resolveSibling(POLICY+".progression-"+UUID.randomUUID()+".tmp");
            try {
                Files.createFile(temporary);
                NbtIo.writeCompressed(root,temporary);
                if(!NbtIo.readCompressed(temporary,NbtAccounter.create(NBT_LIMIT)).equals(root))
                    throw new IllegalStateException("Native NBT round trip failed");
                if(!MessageDigest.isEqual(original,Files.readAllBytes(policy)))
                    throw new IllegalStateException("Policy changed concurrently; preserve the original and backup");
                try(var output=FileChannel.open(temporary,StandardOpenOption.WRITE)) { output.force(true); }
                Files.move(temporary,policy,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temporary); }
            result.addProperty("status","ADOPTED_FOR_NEXT_START");
            result.addProperty("policy_after_sha256",sha(Files.readAllBytes(policy)));
            result.addProperty("backup_manifest_sha256",sha(Files.readAllBytes(manifest)));
            result.addProperty("raw_player_or_npc_files_modified",false);
            return result;
        }
    }

    /** Separate explicit offline ranged-world adoption. Existing shared-mode
     * CLI/migrate behavior is unchanged. Uses the SAME original full inventory,
     * path/link checks and lock; changes only policy schema, ranged version and
     * revision. Actor custody and all earned stages remain independent gates. */
    public static JsonObject migrateRanged(Path world,Path backup,boolean apply) throws Exception {
        world=world.toRealPath();Path lock=world.resolve("session.lock");regular(lock);
        if(!Files.isRegularFile(world.resolve("level.dat"),LinkOption.NOFOLLOW_LINKS)
                &&!Files.isRegularFile(world.resolve("level.dat_old"),LinkOption.NOFOLLOW_LINKS))
            throw new IllegalArgumentException("Expected an existing Minecraft world");
        try(var channel=FileChannel.open(lock,StandardOpenOption.READ,StandardOpenOption.WRITE);var held=channel.tryLock()){
            if(held==null)throw new IllegalStateException("World is open; close Minecraft and external editors first");
            Path policy=world.resolve("data").resolve(POLICY);regular(policy);
            if(Files.size(policy)>NBT_LIMIT)throw new IllegalArgumentException("Power policy exceeds migration byte bound");
            byte[] original=Files.readAllBytes(policy);
            CompoundTag root=NbtIo.readCompressed(policy,NbtAccounter.create(NBT_LIMIT));
            if(!root.contains("data",Tag.TAG_COMPOUND))throw new IllegalArgumentException("Missing native SavedData payload");
            CompoundTag data=root.getCompound("data");
            int prior=com.huntersandgates.families.sans.ranged.RangedWorldVersion.read(data);
            if(version(data)!=1)throw new IllegalArgumentException("Ranged adoption requires existing persisted shared progression1");
            requireReadablePolicy(data);
            var result=new JsonObject();result.addProperty("schema",1);
            result.addProperty("scope","sans-ranged-world-metadata-only");result.addProperty("previous_version",prior);
            result.addProperty("target_version",1);result.addProperty("policy_before_sha256",sha(original));
            result.addProperty("actor_custody_or_authority_granted",false);
            if(prior==1){result.addProperty("status","ALREADY_ADOPTED");return result;}
            if(!apply){result.addProperty("status","PREFLIGHT_ONLY");return result;}
            if(data.getLong("revision")==Long.MAX_VALUE)throw new IllegalArgumentException("Policy revision exhausted");
            if(backup==null)throw new IllegalArgumentException("A complete independently verified offline backup is required");
            backup=backup.toRealPath();
            if(backup.startsWith(world)||world.startsWith(backup))throw new IllegalArgumentException("Backup must be separate from the source world");
            Path manifest=backup.resolve("manifest.json");regular(manifest);
            if(Files.size(manifest)>64L*1024*1024)throw new IllegalArgumentException("Backup manifest too large");
            var expected=JsonParser.parseString(Files.readString(manifest)).getAsJsonObject();
            if(!expected.equals(inventory(backup.resolve("world"),false))||!expected.equals(inventory(world,true)))
                throw new IllegalStateException("Backup or source inventory changed; no policy write permitted");
            CompoundTag before=root.copy();String ranged=com.huntersandgates.families.sans.ranged.RangedWorldVersion.KEY;
            data.putInt("schema",com.huntersandgates.families.sans.ranged.RangedWorldVersion.RANGED_POLICY_SCHEMA);
            data.putInt(ranged,com.huntersandgates.families.sans.ranged.RangedWorldVersion.VERSION);
            data.putLong("revision",data.getLong("revision")+1);
            requireReadablePolicy(data);
            var restored=root.copy();var originalData=before.getCompound("data");
            restored.getCompound("data").putInt("schema",originalData.getInt("schema"));
            if(originalData.contains(ranged))restored.getCompound("data").putInt(ranged,prior);
            else restored.getCompound("data").remove(ranged);
            restored.getCompound("data").putLong("revision",originalData.getLong("revision"));
            if(!restored.equals(before))throw new IllegalStateException("Unexpected ranged adoption mutation");
            Path temporary=policy.resolveSibling(POLICY+".ranged-"+UUID.randomUUID()+".tmp");
            try{
                Files.createFile(temporary);NbtIo.writeCompressed(root,temporary);
                if(!NbtIo.readCompressed(temporary,NbtAccounter.create(NBT_LIMIT)).equals(root))throw new IllegalStateException("Native NBT round trip failed");
                if(!MessageDigest.isEqual(original,Files.readAllBytes(policy)))throw new IllegalStateException("Policy changed concurrently; preserve original and backup");
                try(var output=FileChannel.open(temporary,StandardOpenOption.WRITE)){output.force(true);}
                Files.move(temporary,policy,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }finally{Files.deleteIfExists(temporary);}
            result.addProperty("status","ADOPTED_FOR_NEXT_START");result.addProperty("policy_after_sha256",sha(Files.readAllBytes(policy)));
            result.addProperty("backup_manifest_sha256",sha(Files.readAllBytes(manifest)));
            result.addProperty("raw_player_or_npc_files_modified",false);return result;
        }
    }

    public static int version(CompoundTag data) {
        if(!data.contains(VERSION)) return 0;
        if(!data.contains(VERSION,Tag.TAG_INT) || data.getInt(VERSION)<0 || data.getInt(VERSION)>1)
            throw new IllegalArgumentException("Unknown or malformed shared progression adoption version");
        return data.getInt(VERSION);
    }

    private static void regular(Path path) throws Exception {
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)
                || !path.toRealPath().equals(path.toAbsolutePath().normalize()))
            throw new IllegalArgumentException("Expected an unlinked regular file: "+path);
    }

    private static String sha(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static JsonObject inventory(Path root,boolean source) throws Exception {
        root=root.toRealPath();
        var result=new JsonObject(); result.addProperty("schema",1);
        var directories=new TreeSet<String>(); var files=new TreeMap<String,JsonObject>();
        try(var stream=Files.walk(root)) {
            var iterator=stream.iterator();
            while(iterator.hasNext()) {
                Path path=iterator.next();
                if(path.equals(root)) continue;
                String relative=root.relativize(path).toString().replace('\\','/');
                if(source && relative.equals("session.lock")) continue;
                if(!path.toRealPath().equals(path.toAbsolutePath().normalize()))
                    throw new IllegalArgumentException("Backup/source links are not permitted");
                if(Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)) directories.add(relative);
                else {
                    regular(path);
                    var digest=MessageDigest.getInstance("SHA-256"); long count=0;
                    try(InputStream input=Files.newInputStream(path)) {
                        byte[] block=new byte[1024*1024]; int n;
                        while((n=input.read(block))!=-1) { digest.update(block,0,n); count+=n; }
                    }
                    var item=new JsonObject(); item.addProperty("size",count);
                    item.addProperty("sha256",HexFormat.of().formatHex(digest.digest())); files.put(relative,item);
                }
                if(directories.size()+files.size()>500_000) throw new IllegalArgumentException("World backup inventory exceeds bounded migration work");
            }
        }
        var dirs=new com.google.gson.JsonArray(); directories.forEach(dirs::add); result.add("directories",dirs);
        var entries=new JsonObject(); files.forEach(entries::add); result.add("files",entries);
        return result;
    }
}
