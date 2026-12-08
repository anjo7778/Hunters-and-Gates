package com.huntersandgates.society;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.raid.RaidDebriefLedger;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportCodec;
import com.mojang.logging.LogUtils;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** No truncated UTF strings, partial domain loads, or replacement of future data. */
public final class SocietyServicesStorage {
    public static final String TAG_KEY = "huntersgates_society_services";
    public static final int SCHEMA = 3;
    public static final int MAX_DOMAIN_BYTES = 512 * 1024 * 1024;
    private SocietyServicesStorage() {}

    public static void read(SocietyServicesCarrier owner, CompoundTag nativeRoot) {
        Tag original = nativeRoot.get(TAG_KEY);
        owner.hg$setServices(null);
        owner.hg$setQuarantinedServices(null);
        if (original == null) return;
        try {
            if (!(original instanceof CompoundTag tag) || !tag.contains("schema", Tag.TAG_INT)
                    || (tag.getInt("schema") < 1 || tag.getInt("schema") > SCHEMA) || !tag.contains("policy_revision", Tag.TAG_LONG)
                    || tag.getLong("policy_revision") < 0 || !tag.contains("commerce", Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Unsupported society services schema");
            var expected=tag.getInt("schema")==1?java.util.Set.of("schema","policy_revision","life","civic","commerce")
                    :java.util.Set.of("schema","policy_revision","life","civic","commerce","citylife","transport");
            // Schema 1 was also used by the founding lane with optional known policies and debriefs.
            // Schema 2 is the original city envelope; schema 3 unifies both domains.
            var allowed=new java.util.HashSet<>(expected);
            if(tag.getInt("schema")!=2)allowed.addAll(java.util.Set.of("autonomous_summits","autonomous_tactics","raid_debriefs"));
            if(!tag.getAllKeys().containsAll(expected)||!allowed.containsAll(tag.getAllKeys()))
                throw new IllegalArgumentException("Missing or unknown society service fields");
            // Decode every module before exposing any mutable state.
            LifeState life = LifeState.fromJson(readJson(tag, "life"));
            CivicState civic = CivicState.fromJson(readJson(tag, "civic"));
            CommerceState commerce = CommerceState.fromTag(tag.getCompound("commerce"));
            CityLifeState cityLife;
            TransportState transport;
            if(tag.getInt("schema")==1){
                if(tag.contains("citylife")||tag.contains("transport"))throw new IllegalArgumentException("Ambiguous legacy city services");
                cityLife=new CityLifeState();transport=new TransportState();
            }else{
                cityLife=CityLifeCodec.decode(readJson(tag,"citylife"));
                if(!tag.contains("transport",Tag.TAG_COMPOUND))throw new IllegalArgumentException("Missing native transport state");
                transport=TransportCodec.decode(tag.getCompound("transport"));
            }
            if (tag.contains("autonomous_summits") && (!tag.contains("autonomous_summits", Tag.TAG_BYTE)
                    || tag.getByte("autonomous_summits") != 0 && tag.getByte("autonomous_summits") != 1))
                throw new IllegalArgumentException("Invalid autonomous summit policy");
            if (tag.contains("autonomous_tactics") && (!tag.contains("autonomous_tactics", Tag.TAG_BYTE)
                    || tag.getByte("autonomous_tactics") != 0 && tag.getByte("autonomous_tactics") != 1))
                throw new IllegalArgumentException("Invalid autonomous tactics policy");
            if(tag.contains("raid_debriefs")&&!tag.contains("raid_debriefs",Tag.TAG_BYTE_ARRAY))
                throw new IllegalArgumentException("Invalid native raid debrief record");
            var debriefs=tag.contains("raid_debriefs")?RaidDebriefLedger.decode(tag.getByteArray("raid_debriefs")):new RaidDebriefLedger();
            owner.hg$setServices(new SocietyServicesState(life,commerce,civic,tag.getLong("policy_revision"),
                    tag.getBoolean("autonomous_summits"),tag.getBoolean("autonomous_tactics"),debriefs,cityLife,transport));
        } catch (RuntimeException invalid) {
            owner.hg$setQuarantinedServices(original.copy());
            LogUtils.getLogger().error("Hunters & Gates preserved unreadable society services: {}", invalid.getMessage());
        }
    }

    /** Decode the exact primary native Society envelope in a detached carrier.
     * A schema-1 owner has no city checkpoint; an invalid sibling domain
     * must not be bypassed by decoding just the city's receipt. */
    public static java.util.Optional<CityLifeState> readPrimaryCity(java.nio.file.Path primary){
        return readPrimaryServices(primary).map(SocietyServicesState::cityLife);
    }

    /** City receipts and original Transport tickets are decoded from the same
     * completed native checkpoint. Neither sibling may be bypassed. */
    public static java.util.Optional<SocietyServicesState> readPrimaryServices(java.nio.file.Path primary){
        var root=com.huntersandgates.integration.PrimarySavedDataCheckpoint.read(primary,768L*1024*1024);
        if(root.isEmpty()||!root.get().contains(TAG_KEY,Tag.TAG_COMPOUND))return java.util.Optional.empty();
        var envelope=root.get().getCompound(TAG_KEY);
        if(!envelope.contains("schema",Tag.TAG_INT)||envelope.getInt("schema")<2)return java.util.Optional.empty();
        var detached=new DetachedServices();
        read(detached,root.get());
        return detached.hg$getServices()==null||detached.hg$getQuarantinedServices()!=null
                ?java.util.Optional.empty():java.util.Optional.of(detached.hg$getServices());
    }

    private static final class DetachedServices implements SocietyServicesCarrier{
        private SocietyServicesState services;
        private Tag quarantine;
        public SocietyServicesState hg$getServices(){return services;}
        public void hg$setServices(SocietyServicesState state){services=state;}
        public Tag hg$getQuarantinedServices(){return quarantine;}
        public void hg$setQuarantinedServices(Tag original){quarantine=original;}
    }

    public static void write(SocietyServicesCarrier owner, CompoundTag nativeRoot) {
        if (owner.hg$getQuarantinedServices() != null) {
            nativeRoot.put(TAG_KEY, owner.hg$getQuarantinedServices().copy());
            return;
        }
        SocietyServicesState state = owner.hg$getServices();
        if (state == null) return;
        CompoundTag tag = new CompoundTag();
        tag.putInt("schema", SCHEMA);
        tag.putLong("policy_revision", state.policyRevision());
        if(state.autonomousSummits())tag.putBoolean("autonomous_summits",true);
        if(state.autonomousTactics())tag.putBoolean("autonomous_tactics",true);
        if(state.raidDebriefs().size()>0)tag.putByteArray("raid_debriefs",state.raidDebriefs().encode());
        writeJson(tag, "life", state.life().toJson());
        writeJson(tag, "civic", state.civic().toJson());
        tag.put("commerce", state.commerce().toTag());
        writeJson(tag,"citylife",CityLifeCodec.encode(state.cityLife()));
        tag.put("transport",TransportCodec.encode(state.transport()));
        nativeRoot.put(TAG_KEY, tag);
    }

    private static void writeJson(CompoundTag tag, String key, String json) {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > domainLimit(key)) throw new IllegalStateException("Society domain exceeds save budget");
        tag.putByteArray(key, bytes);
    }

    private static String readJson(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_BYTE_ARRAY)) throw new IllegalArgumentException("Missing society domain " + key);
        byte[] bytes = tag.getByteArray(key);
        if (bytes.length == 0 || bytes.length > domainLimit(key)) throw new IllegalArgumentException("Invalid society domain size");
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (java.nio.charset.CharacterCodingException invalid) {
            throw new IllegalArgumentException("Invalid society domain text", invalid);
        }
    }
    private static int domainLimit(String key) { return key.equals("life") ? MAX_DOMAIN_BYTES : key.equals("citylife") ? CityLifeCodec.MAX_BYTES : 64 * 1024 * 1024; }
}
