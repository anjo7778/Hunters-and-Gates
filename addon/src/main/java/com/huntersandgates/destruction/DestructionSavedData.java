package com.huntersandgates.destruction;

import com.mojang.logging.LogUtils;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Damage, incident provenance, exclusions and local collapse cursors share one checkpoint. */
public final class DestructionSavedData extends SavedData {
    public static final String NAME="huntersgates_destruction";
    public static final int SCHEMA=2;
    private static final UUID PUBLIC_FUNDER=new UUID(0,0);
    public static final int MAX_ZONES=128,MAX_SECTIONS=64,MAX_SECTION_BLOCKS=4096;
    public record Zone(UUID id,String dimension,int x,int z,int radius) {
        public Zone {
            if(id==null||dimension==null||!dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    ||Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000||radius<1||radius>128)
                throw new IllegalArgumentException("Invalid protected property area");
        }
        public boolean contains(String dim,BlockPos pos) {
            return dimension.equals(dim)&&Math.abs((long)pos.getX()-x)<=radius&&Math.abs((long)pos.getZ()-z)<=radius;
        }
    }
    public static final class Section {
        public final UUID id;
        public final String dimension;
        public final BlockPos min,max;
        public final Set<Long> supports;
        public final Set<Long> lost=new LinkedHashSet<>();
        public UUID incident,actor;
        public DestructionPolicy.Source source=DestructionPolicy.Source.PLAYER;
        public int cursor;
        public boolean triggered,cancelled;
        public Section(UUID id,String dimension,BlockPos first,BlockPos second,Set<Long> supports) {
            this.id=java.util.Objects.requireNonNull(id);this.dimension=dimension;
            min=new BlockPos(Math.min(first.getX(),second.getX()),Math.min(first.getY(),second.getY()),Math.min(first.getZ(),second.getZ()));
            max=new BlockPos(Math.max(first.getX(),second.getX()),Math.max(first.getY(),second.getY()),Math.max(first.getZ(),second.getZ()));
            if(dimension==null||!dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    ||!DestructionGeometry.valid(net.minecraft.world.phys.Vec3.atCenterOf(min))
                    ||!DestructionGeometry.valid(net.minecraft.world.phys.Vec3.atCenterOf(max))
                    ||(long)max.getX()-min.getX()>31||(long)max.getY()-min.getY()>31||(long)max.getZ()-min.getZ()>31
                    ||volume()>MAX_SECTION_BLOCKS||supports.size()<2||supports.size()>16)
                throw new IllegalArgumentException("A section needs 2–16 actual supports, sides up to 32 blocks and at most 4096 blocks");
            this.supports=Set.copyOf(supports);
            for(long support:supports)if(!contains(BlockPos.of(support)))throw new IllegalArgumentException("Support outside section");
        }
        public int volume() {
            return Math.toIntExact(Math.multiplyExact(Math.multiplyExact((long)max.getX()-min.getX()+1,(long)max.getY()-min.getY()+1),(long)max.getZ()-min.getZ()+1));
        }
        public boolean contains(BlockPos pos) {
            return pos.getX()>=min.getX()&&pos.getX()<=max.getX()&&pos.getY()>=min.getY()
                    &&pos.getY()<=max.getY()&&pos.getZ()>=min.getZ()&&pos.getZ()<=max.getZ();
        }
        public BlockPos position(int index) {
            int sx=max.getX()-min.getX()+1,sz=max.getZ()-min.getZ()+1;
            return new BlockPos(min.getX()+index%sx,max.getY()-index/(sx*sz),min.getZ()+(index/sx)%sz);
        }
        public void rearm(){triggered=false;cancelled=false;cursor=0;lost.clear();incident=actor=null;}
    }
    private final long seed;
    private final DestructionLedger ledger;
    private final CompoundTag quarantine;
    private final Map<UUID,Zone> zones=new LinkedHashMap<>();
    private final Map<UUID,Section> sections=new LinkedHashMap<>();
    private final Set<UUID> gateIncidents=new LinkedHashSet<>();
    private final Map<UUID,DestructionFunding.PublicQuote> publicRefundOrigins=new LinkedHashMap<>();
    public DestructionSavedData(long seed){this(seed,new DestructionLedger(DestructionPolicy.defaults()),null);setDirty();}
    private DestructionSavedData(long seed,DestructionLedger ledger,CompoundTag quarantine){this.seed=seed;this.ledger=ledger;this.quarantine=quarantine;}
    public static DestructionSavedData unreadable(){return new DestructionSavedData(0,null,null);}
    public boolean healthy(long expectedSeed){return ledger!=null&&seed==expectedSeed;}
    public DestructionLedger ledger(){if(ledger==null)throw new IllegalStateException("Saved destruction data is preserved read-only");return ledger;}
    public List<Zone> zones(){return List.copyOf(zones.values());}
    public List<Section> sections(){return List.copyOf(sections.values());}
    public boolean isGateIncident(UUID incident){return gateIncidents.contains(incident);}
    public boolean markGateIncident(UUID incident) {
        if(ledger==null||incident==null)return false;
        if(gateIncidents.contains(incident))return true;
        if(gateIncidents.size()>=DestructionLedger.MAX_ENTRIES)return false;
        gateIncidents.add(incident);setDirty();return true;
    }
    /** Reserve one actual workshop/country origin before its native debit. */
    public boolean putPublicRefundOrigin(UUID jobId,DestructionFunding.PublicQuote quote) {
        if(ledger==null||jobId==null||quote==null)return false;
        var job=ledger.job(jobId).orElse(null);
        if(job==null||job.closed()||!PUBLIC_FUNDER.equals(job.funder())
                ||!job.incident().equals(quote.journalId())||job.available()!=0
                ||!publicRefundOrigins.containsKey(jobId)&&publicRefundOrigins.size()>=DestructionLedger.MAX_JOBS)return false;
        if(ledger.activeEntry(new DestructionLedger.Key(quote.dimension(),quote.position()))
                .filter(entry->entry.status()==DestructionLedger.Status.DAMAGED&&entry.incident().equals(job.incident())).isEmpty())return false;
        publicRefundOrigins.put(jobId,quote);setDirty();return true;
    }
    public Optional<DestructionFunding.PublicQuote> publicRefundOrigin(UUID jobId) {
        return Optional.ofNullable(publicRefundOrigins.get(jobId));
    }
    /** Never discard the origin of native money that has not been spent or returned. */
    public boolean clearPublicRefundOrigin(UUID jobId) {
        if(ledger==null||jobId==null||ledger.job(jobId).filter(job->job.available()==0).isEmpty()
                ||publicRefundOrigins.remove(jobId)==null)return false;
        setDirty();return true;
    }
    public boolean acknowledge(UUID incident) {
        if(ledger==null||!ledger.acknowledgeIncident(incident))return false;
        publicRefundOrigins.entrySet().removeIf(entry->entry.getValue().journalId().equals(incident));
        gateIncidents.remove(incident);setDirty();return true;
    }
    public boolean protect(Zone zone) {
        if(ledger==null||zones.size()>=MAX_ZONES||zones.putIfAbsent(zone.id(),zone)!=null)return false;
        setDirty();return true;
    }
    public boolean unprotect(UUID id){if(ledger==null||zones.remove(id)==null)return false;setDirty();return true;}
    public boolean register(Section section) {
        if(ledger==null||sections.size()>=MAX_SECTIONS||sections.containsKey(section.id))return false;
        for(Section old:sections.values())if(old.dimension.equals(section.dimension)
                &&old.min.getX()<=section.max.getX()&&old.max.getX()>=section.min.getX()
                &&old.min.getY()<=section.max.getY()&&old.max.getY()>=section.min.getY()
                &&old.min.getZ()<=section.max.getZ()&&old.max.getZ()>=section.min.getZ())return false;
        sections.put(section.id,section);setDirty();return true;
    }
    public static DestructionSavedData load(CompoundTag tag,HolderLookup.Provider registries) {
        try {
            if(!tag.contains("schema",Tag.TAG_INT)||(tag.getInt("schema")!=1&&tag.getInt("schema")!=SCHEMA)||!tag.contains("seed",Tag.TAG_LONG)
                    ||!tag.contains("ledger",Tag.TAG_BYTE_ARRAY)||!tag.contains("zones",Tag.TAG_LIST)
                    ||!tag.contains("sections",Tag.TAG_LIST)||!tag.contains("gate_incidents",Tag.TAG_LIST))
                throw new IllegalArgumentException("Unknown destruction schema");
            var result=new DestructionSavedData(tag.getLong("seed"),DestructionLedger.decode(tag.getByteArray("ledger")),null);
            ListTag zones=compounds(tag,"zones",MAX_ZONES),sections=compounds(tag,"sections",MAX_SECTIONS);
            for(Tag value:compounds(tag,"gate_incidents",DestructionLedger.MAX_ENTRIES))
                if(!result.gateIncidents.add(((CompoundTag)value).getUUID("id")))throw new IllegalArgumentException("Duplicate gate provenance");
            for(Tag value:zones) {
                CompoundTag t=(CompoundTag)value;
                if(!t.contains("x",Tag.TAG_INT)||!t.contains("z",Tag.TAG_INT)||!t.contains("radius",Tag.TAG_INT)
                        ||!result.protect(new Zone(t.getUUID("id"),t.getString("dimension"),t.getInt("x"),t.getInt("z"),t.getInt("radius"))))
                    throw new IllegalArgumentException("Invalid or duplicate property protection");
            }
            for(Tag value:sections) {
                CompoundTag t=(CompoundTag)value;Set<Long> supports=new LinkedHashSet<>();
                if(!t.contains("supports",Tag.TAG_LONG_ARRAY)||!t.contains("lost",Tag.TAG_LONG_ARRAY)
                        ||!t.contains("min",Tag.TAG_LONG)||!t.contains("max",Tag.TAG_LONG)||!t.contains("cursor",Tag.TAG_INT))
                    throw new IllegalArgumentException("Incomplete collapse record");
                for(long pos:t.getLongArray("supports"))if(!supports.add(pos))throw new IllegalArgumentException("Duplicate support");
                var section=new Section(t.getUUID("id"),t.getString("dimension"),BlockPos.of(t.getLong("min")),BlockPos.of(t.getLong("max")),supports);
                for(long pos:t.getLongArray("lost"))if(!supports.contains(pos)||!section.lost.add(pos))throw new IllegalArgumentException("Unknown lost support");
                section.triggered=t.getBoolean("triggered");section.cancelled=t.getBoolean("cancelled");section.cursor=t.getInt("cursor");
                if(section.cursor<0||section.cursor>section.volume())throw new IllegalArgumentException("Invalid collapse cursor");
                if(section.triggered) {
                    section.incident=t.getUUID("incident");section.actor=t.getUUID("actor");
                    section.source=DestructionPolicy.Source.valueOf(t.getString("source"));
                }else if(section.cursor!=0||section.cancelled)throw new IllegalArgumentException("Untriggered collapse state");
                if(!result.register(section))throw new IllegalArgumentException("Duplicate or overlapping section");
            }
            if(tag.getInt("schema")==SCHEMA&&!tag.contains("public_refunds",Tag.TAG_LIST))
                throw new IllegalArgumentException("Missing public refund origins");
            if(tag.contains("public_refunds"))for(Tag value:compounds(tag,"public_refunds",DestructionLedger.MAX_JOBS)) {
                CompoundTag t=(CompoundTag)value;
                if(!t.contains("dimension",Tag.TAG_STRING)||!t.contains("position",Tag.TAG_LONG)
                        ||!t.contains("facility",Tag.TAG_STRING)||!t.contains("workshop",Tag.TAG_STRING)
                        ||!t.contains("country",Tag.TAG_INT)||!t.contains("property_version",Tag.TAG_LONG)
                        ||!t.contains("fee",Tag.TAG_LONG)||!t.contains("quoted_tick",Tag.TAG_LONG))
                    throw new IllegalArgumentException("Incomplete public refund origin");
                UUID jobId=t.getUUID("job");
                var quote=new DestructionFunding.PublicQuote(t.getUUID("incident"),t.getString("dimension"),
                        t.getLong("position"),t.getString("facility"),t.getString("workshop"),t.getInt("country"),
                        t.getLong("property_version"),t.getLong("fee"),t.getLong("quoted_tick"));
                var job=result.ledger.job(jobId).orElseThrow(()->new IllegalArgumentException("Unknown public repair job"));
                if(!quote.dimension().matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                        ||!DestructionGeometry.valid(net.minecraft.world.phys.Vec3.atCenterOf(BlockPos.of(quote.position())))
                        ||!PUBLIC_FUNDER.equals(job.funder())||!job.incident().equals(quote.journalId())
                        ||job.available()>quote.fee()||result.publicRefundOrigins.putIfAbsent(jobId,quote)!=null)
                    throw new IllegalArgumentException("Invalid or duplicate public refund origin");
            }
            // Schema 1 is safe to migrate only when no unresolved public debit needs a missing origin.
            for(var job:result.ledger.jobs())if(PUBLIC_FUNDER.equals(job.funder())&&job.available()>0) {
                var origin=result.publicRefundOrigins.get(job.id());
                var entry=result.ledger.entry(job.cursor()).orElse(null);
                if(origin==null||!job.closed()||entry==null||!entry.incident().equals(job.incident())
                        ||!entry.key().dimension().equals(origin.dimension())||entry.key().position()!=origin.position())
                    throw new IllegalArgumentException("Unresolved public repair has no matching closed refund origin");
            }
            result.setDirty(false);return result;
        }catch(RuntimeException invalid) {
            LogUtils.getLogger().error("Hunters & Gates preserved invalid destruction data: {}",invalid.getMessage());
            return new DestructionSavedData(0,null,tag.copy());
        }
    }
    private static ListTag compounds(CompoundTag tag,String key,int max) {
        if(!(tag.get(key) instanceof ListTag list)||list.size()>max||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid destruction collection");
        return list;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries) {
        if(quarantine!=null)return quarantine.copy();
        if(ledger==null)throw new IllegalStateException("Cannot overwrite unreadable destruction data");
        tag.putInt("schema",SCHEMA);tag.putLong("seed",seed);tag.putByteArray("ledger",ledger.encode());
        var origins=new ListTag();
        for(UUID incident:gateIncidents.stream().sorted().toList()){var t=new CompoundTag();t.putUUID("id",incident);origins.add(t);}
        tag.put("gate_incidents",origins);var zoneTags=new ListTag();
        for(Zone zone:zones.values()) {
            var t=new CompoundTag();t.putUUID("id",zone.id());t.putString("dimension",zone.dimension());
            t.putInt("x",zone.x());t.putInt("z",zone.z());t.putInt("radius",zone.radius());zoneTags.add(t);
        }
        tag.put("zones",zoneTags);var sectionTags=new ListTag();
        for(Section section:sections.values()) {
            var t=new CompoundTag();t.putUUID("id",section.id);t.putString("dimension",section.dimension);
            t.putLong("min",section.min.asLong());t.putLong("max",section.max.asLong());
            t.putLongArray("supports",section.supports.stream().sorted().mapToLong(Long::longValue).toArray());
            t.putLongArray("lost",section.lost.stream().sorted().mapToLong(Long::longValue).toArray());
            t.putBoolean("triggered",section.triggered);t.putBoolean("cancelled",section.cancelled);t.putInt("cursor",section.cursor);
            if(section.triggered){t.putUUID("incident",section.incident);t.putUUID("actor",section.actor);t.putString("source",section.source.name());}
            sectionTags.add(t);
        }
        tag.put("sections",sectionTags);
        var publicOrigins=new ListTag();
        for(var entry:publicRefundOrigins.entrySet()) {
            var quote=entry.getValue();var t=new CompoundTag();t.putUUID("job",entry.getKey());
            t.putUUID("incident",quote.journalId());t.putString("dimension",quote.dimension());t.putLong("position",quote.position());
            t.putString("facility",quote.facilityId());t.putString("workshop",quote.workshopId());t.putInt("country",quote.country());
            t.putLong("property_version",quote.propertyVersion());t.putLong("fee",quote.fee());t.putLong("quoted_tick",quote.quotedTick());
            publicOrigins.add(t);
        }
        tag.put("public_refunds",publicOrigins);
        return tag;
    }
}
