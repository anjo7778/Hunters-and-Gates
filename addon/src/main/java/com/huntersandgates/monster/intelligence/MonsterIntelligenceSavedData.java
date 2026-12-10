package com.huntersandgates.monster.intelligence;

import com.huntersandgates.monster.intelligence.model.*;
import java.io.*;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent cognition only. Native entities and Monster Society still own bodies and populations. */
public final class MonsterIntelligenceSavedData extends SavedData {
    public static final String NAME = "huntersgates_monster_intelligence";
    public static final int MAX_BYTES = 32_000_000, MAX_MIND_BYTES = MonsterMind.MAX_SERIALIZED_BYTES;
    public static final int MAX_IDENTITIES=8192,MAX_DORMANT_BYTES=256;
    private final long seed;
    private final LinkedHashMap<UUID, MonsterMind> minds = new LinkedHashMap<>();
    private final LinkedHashMap<UUID, byte[]> dormant = new LinkedHashMap<>();
    private final Map<UUID, Integer> sizes = new HashMap<>();
    private final Map<UUID, Long> lastEncounter = new HashMap<>();
    private IntelligenceSettings settings = IntelligenceSettings.defaults();
    private CompoundTag quarantine;
    private boolean unreadable, enabled = true;
    private int bytes, rejectedAdmissions, expiryCursor;

    public MonsterIntelligenceSavedData(long seed) { this.seed = seed; }
    public static MonsterIntelligenceSavedData unreadable() {
        var result = new MonsterIntelligenceSavedData(0); result.unreadable = true; return result;
    }
    public boolean healthy(long expectedSeed) { return !unreadable && quarantine == null && seed == expectedSeed; }
    public IntelligenceSettings settings() { return settings; }
    public boolean enabled() { return enabled && !unreadable && quarantine == null; }
    public void enabled(boolean value) { writable(); if (enabled != value) { enabled=value; setDirty(); } }
    public void settings(IntelligenceSettings value) {
        writable(); settings=Objects.requireNonNull(value); setDirty();
        // Existing identities/receipts survive a lower admission limit. New work uses the new policy.
    }
    public int size() { return minds.size(); }
    public int dormantCount() { return dormant.size(); }
    public int encodedBytes() { return bytes; }
    public int rejectedAdmissions() { return rejectedAdmissions; }
    public Optional<MonsterMind> find(UUID identity) { return Optional.ofNullable(minds.get(identity)); }
    public Optional<MonsterMind> getOrCreate(UUID identity, String species, boolean exceptional, long now) {
        writable(); Objects.requireNonNull(identity); if(now<0)throw new IllegalArgumentException("Negative observation time");
        var existing=minds.get(identity);
        if(existing!=null)return Optional.of(existing);
        if(minds.size()>=settings.maxMinds()) { reject(); return Optional.empty(); }
        byte[] archived=dormant.get(identity);
        if(archived==null&&minds.size()+dormant.size()>=MAX_IDENTITIES){reject();return Optional.empty();}
        var mind=archived==null?new MonsterMind(identity,CognitionTraits.forSpecies(species,identity,exceptional)):decode(archived);
        if(now<mind.clock()){reject();return Optional.empty();}
        int size=encode(mind).length;
        int prior=archived==null?0:archived.length;
        if((long)bytes-prior+size>MAX_BYTES) { reject(); return Optional.empty(); }
        dormant.remove(identity);minds.put(identity,mind);sizes.put(identity,size);
        lastEncounter.put(identity,Math.max(now,lastEncounter.getOrDefault(identity,0L)));bytes+=size-prior;setDirty();
        return Optional.of(mind);
    }
    /** Failed capacity admission rolls back this one mind, preserving all earlier observations. */
    public boolean observe(UUID identity, Observation observation, long now) {
        writable(); var mind=minds.get(identity); if(mind==null)return false;
        byte[] before=encode(mind);
        if(!mind.observe(observation,now,settings))return false;
        byte[] after=encode(mind); int previous=sizes.getOrDefault(identity,before.length);
        if((long)bytes-previous+after.length>MAX_BYTES) {
            minds.put(identity,decode(before));bytes+=before.length-previous;sizes.put(identity,before.length);reject();return false;
        }
        bytes+=after.length-previous; sizes.put(identity,after.length); lastEncounter.put(identity,now); setDirty(); return true;
    }
    public boolean refreshTarget(UUID identity,MonsterMind.TargetMemory target,long now) {
        writable();var mind=minds.get(identity);if(mind==null)return false;
        byte[] before=encode(mind);
        if(!mind.refreshTarget(target,now,settings))return false;
        byte[] after=encode(mind);int previous=sizes.getOrDefault(identity,before.length);
        if((long)bytes-previous+after.length>MAX_BYTES){minds.put(identity,decode(before));bytes+=before.length-previous;sizes.put(identity,before.length);reject();return false;}
        bytes+=after.length-previous;sizes.put(identity,after.length);lastEncounter.put(identity,now);setDirty();return true;
    }
    public void touch(UUID identity,long now) {
        writable();if(now<0||!minds.containsKey(identity))return;
        var mind=minds.get(identity);int size=encode(mind).length,prior=sizes.getOrDefault(identity,0);
        if((long)bytes-prior+size>MAX_BYTES)throw new IllegalStateException("Unaccounted cognition mutation exceeds byte budget");
        if(size!=prior){bytes+=size-prior;sizes.put(identity,size);setDirty();}
        long previous=lastEncounter.getOrDefault(identity,0L);
        if(now>previous) { lastEncounter.put(identity,now); setDirty(); }
    }
    public void retire(UUID identity) {
        writable();boolean changed=minds.remove(identity)!=null;
        if(changed){bytes-=sizes.getOrDefault(identity,0);sizes.remove(identity);}
        var archived=dormant.remove(identity);if(archived!=null){bytes-=archived.length;changed=true;}
        if(changed){lastEncounter.remove(identity);setDirty();}
    }
    /** Expired encounter facts become compact development records. Living identities and their experience are never evicted. */
    public int expire(long now,Set<UUID> loaded,int budget) {
        writable(); if(settings.retention()==IntelligenceSettings.Retention.LIFETIME||budget<=0)return 0;
        int removed=0;var identities=new ArrayList<>(minds.keySet());int checked=Math.min(budget,identities.size());
        for(int index=0;index<checked;index++) {
            UUID id=identities.get(Math.floorMod(expiryCursor+index,identities.size()));
            if(!loaded.contains(id)&&settings.retention().expired(lastEncounter.getOrDefault(id,now),now)) {
                var mind=minds.get(id);if(now<mind.clock())continue;
                byte[] archived=encode(mind.dormantCopy(now));
                if(archived.length>MAX_DORMANT_BYTES)throw new IllegalStateException("Dormant cognition exceeds compact budget");
                dormant.put(id,archived);minds.remove(id);bytes+=archived.length-sizes.getOrDefault(id,0);sizes.remove(id);removed++;
            }
        }
        expiryCursor=minds.isEmpty()?0:Math.floorMod(expiryCursor+checked,minds.size());
        if(checked>0)setDirty(); return removed;
    }
    private void reject() { rejectedAdmissions=Math.min(Integer.MAX_VALUE-1,rejectedAdmissions)+1; }
    private void writable() { if(unreadable||quarantine!=null)throw new IllegalStateException("Intelligence save is read-only"); }
    private static byte[] encode(MonsterMind mind) {
        try {
            var bytes=new ByteArrayOutputStream();try(var out=new DataOutputStream(bytes)){mind.write(out);}
            if(bytes.size()>MAX_MIND_BYTES)throw new IllegalStateException("Cognition record exceeds byte budget");
            return bytes.toByteArray();
        } catch(IOException error) { throw new IllegalStateException("Cannot encode cognition",error); }
    }
    private static MonsterMind decode(byte[] bytes) {
        if(bytes.length==0||bytes.length>MAX_MIND_BYTES)throw new IllegalArgumentException("Invalid cognition byte count");
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))) {
            var mind=MonsterMind.read(in);if(in.available()!=0)throw new IllegalArgumentException("Trailing cognition data");return mind;
        }catch(IOException invalid){throw new IllegalArgumentException("Invalid cognition record",invalid);}
    }
    public static MonsterIntelligenceSavedData load(CompoundTag tag,HolderLookup.Provider registries) {
        try {
            if(!tag.contains("schema",Tag.TAG_INT)||(tag.getInt("schema")!=1&&tag.getInt("schema")!=2)||!tag.contains("seed",Tag.TAG_LONG)
                    ||!tag.contains("enabled",Tag.TAG_BYTE)||!tag.contains("expiry_cursor",Tag.TAG_INT)
                    ||!tag.contains("settings",Tag.TAG_COMPOUND)||!tag.contains("minds",Tag.TAG_LIST))
                throw new IllegalArgumentException("Unknown intelligence checkpoint");
            int schema=tag.getInt("schema");
            if(tag.getByte("enabled")<0||tag.getByte("enabled")>1||schema==2&&!tag.contains("dormant",Tag.TAG_LIST)
                    ||schema==1&&tag.contains("dormant"))throw new IllegalArgumentException("Malformed cognition version or flags");
            var result=new MonsterIntelligenceSavedData(tag.getLong("seed"));result.enabled=tag.getBoolean("enabled");
            result.expiryCursor=tag.getInt("expiry_cursor");
            if(result.expiryCursor<0||result.expiryCursor>=MAX_IDENTITIES)throw new IllegalArgumentException("Invalid cognition expiry cursor");
            var config=tag.getCompound("settings");
            for(String key:List.of("opponents","cues","receipts","decisions","interval","minds","reports"))
                if(!config.contains(key,Tag.TAG_INT))throw new IllegalArgumentException("Missing intelligence setting");
            result.settings=new IntelligenceSettings(IntelligenceSettings.Sophistication.valueOf(config.getString("sophistication")),
                    IntelligenceSettings.Retention.valueOf(config.getString("retention")),config.getInt("opponents"),config.getInt("cues"),
                    config.getInt("receipts"),config.getInt("decisions"),config.getInt("interval"),config.getInt("minds"),config.getInt("reports"));
            var entries=tag.getList("minds",Tag.TAG_COMPOUND);
            if(entries.size()>MAX_IDENTITIES||((ListTag)tag.get("minds")).size()!=entries.size())throw new IllegalArgumentException("Invalid cognition list");
            for(Tag raw:entries) {
                var entry=(CompoundTag)raw;
                if(!entry.hasUUID("id")||!entry.contains("state",Tag.TAG_BYTE_ARRAY)||!entry.contains("encounter",Tag.TAG_LONG)
                        ||entry.getLong("encounter")<0)throw new IllegalArgumentException("Malformed cognition entry");
                byte[] data=entry.getByteArray("state");
                if((long)result.bytes+data.length>MAX_BYTES)throw new IllegalArgumentException("Intelligence checkpoint exceeds byte budget");
                UUID id=entry.getUUID("id");var mind=decode(data);
                if(entry.getLong("encounter")<mind.lastActivityTick())throw new IllegalArgumentException("Encounter precedes learned activity");
                if(!id.equals(mind.id())||result.minds.putIfAbsent(id,mind)!=null)throw new IllegalArgumentException("Duplicate or foreign mind identity");
                result.sizes.put(id,data.length);result.lastEncounter.put(id,entry.getLong("encounter"));result.bytes+=data.length;
            }
            if(schema==2){
                var archived=tag.getList("dormant",Tag.TAG_COMPOUND);
                if(archived.size()+result.minds.size()>MAX_IDENTITIES||((ListTag)tag.get("dormant")).size()!=archived.size())
                    throw new IllegalArgumentException("Invalid dormant cognition list");
                for(Tag raw:archived){
                    var entry=(CompoundTag)raw;
                    if(!entry.hasUUID("id")||!entry.contains("state",Tag.TAG_BYTE_ARRAY)||!entry.contains("encounter",Tag.TAG_LONG)
                            ||entry.getLong("encounter")<0)throw new IllegalArgumentException("Malformed dormant cognition entry");
                    byte[] state=entry.getByteArray("state");UUID id=entry.getUUID("id");
                    if(state.length>MAX_DORMANT_BYTES||(long)result.bytes+state.length>MAX_BYTES)throw new IllegalArgumentException("Dormant cognition exceeds byte budget");
                    var mind=decode(state);
                    if(!mind.id().equals(id)||!mind.isDormantSnapshot()||entry.getLong("encounter")<mind.lastActivityTick()
                            ||result.minds.containsKey(id)||result.dormant.putIfAbsent(id,state.clone())!=null)throw new IllegalArgumentException("Invalid dormant identity or development");
                    result.lastEncounter.put(id,entry.getLong("encounter"));result.bytes+=state.length;
                }
            }
            return result;
        }catch(RuntimeException invalid) {
            var result=unreadable();result.quarantine=tag.copy();
            com.mojang.logging.LogUtils.getLogger().error("Preserved invalid monster intelligence checkpoint: {}",invalid.getMessage());return result;
        }
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries) {
        if(quarantine!=null)return quarantine.copy();writable();
        tag.putInt("schema",2);tag.putLong("seed",seed);tag.putBoolean("enabled",enabled);tag.putInt("expiry_cursor",expiryCursor);
        var config=new CompoundTag();config.putString("sophistication",settings.sophistication().name());config.putString("retention",settings.retention().name());
        config.putInt("opponents",settings.maxOpponents());config.putInt("cues",settings.maxCuesPerOpponent());config.putInt("receipts",settings.maxReceipts());
        config.putInt("decisions",settings.decisionsPerTick());config.putInt("interval",settings.decisionIntervalTicks());
        config.putInt("minds",settings.maxMinds());config.putInt("reports",settings.maxReports());tag.put("settings",config);
        var entries=new ListTag();int written=0;
        for(var entry:minds.entrySet()) {
            byte[] state=encode(entry.getValue());written+=state.length;
            if(written>MAX_BYTES)throw new IllegalStateException("Intelligence checkpoint exceeds byte budget");
            var value=new CompoundTag();value.putUUID("id",entry.getKey());value.putByteArray("state",state);
            value.putLong("encounter",lastEncounter.getOrDefault(entry.getKey(),0L));entries.add(value);
            sizes.put(entry.getKey(),state.length);
        }
        tag.put("minds",entries);var archives=new ListTag();
        for(var entry:dormant.entrySet()){
            byte[] state=entry.getValue();written+=state.length;if(written>MAX_BYTES)throw new IllegalStateException("Intelligence checkpoint exceeds byte budget");
            var value=new CompoundTag();value.putUUID("id",entry.getKey());value.putByteArray("state",state.clone());
            value.putLong("encounter",lastEncounter.getOrDefault(entry.getKey(),0L));archives.add(value);
        }
        tag.put("dormant",archives);bytes=written;return tag;
    }
}
