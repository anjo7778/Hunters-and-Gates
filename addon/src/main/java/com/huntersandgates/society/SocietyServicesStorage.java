package com.huntersandgates.society;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.raid.RaidDebriefLedger;
import com.mojang.logging.LogUtils;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** No truncated UTF strings, partial domain loads, or replacement of future data. */
public final class SocietyServicesStorage {
    public static final String TAG_KEY = "huntersgates_society_services";
    public static final int MAX_DOMAIN_BYTES = 512 * 1024 * 1024;
    private SocietyServicesStorage() {}

    public static void read(SocietyServicesCarrier owner, CompoundTag nativeRoot) {
        Tag original = nativeRoot.get(TAG_KEY);
        owner.hg$setServices(null);
        owner.hg$setQuarantinedServices(null);
        if (original == null) return;
        try {
            if (!(original instanceof CompoundTag tag) || !tag.contains("schema", Tag.TAG_INT)
                    || tag.getInt("schema") != 1 || !tag.contains("policy_revision", Tag.TAG_LONG)
                    || tag.getLong("policy_revision") < 0 || !tag.contains("commerce", Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Unsupported society services schema");
            // Decode every module before exposing any mutable state.
            LifeState life = LifeState.fromJson(readJson(tag, "life"));
            CivicState civic = CivicState.fromJson(readJson(tag, "civic"));
            CommerceState commerce = CommerceState.fromTag(tag.getCompound("commerce"));
            if (tag.contains("autonomous_summits") && (!tag.contains("autonomous_summits", Tag.TAG_BYTE)
                    || tag.getByte("autonomous_summits") != 0 && tag.getByte("autonomous_summits") != 1))
                throw new IllegalArgumentException("Invalid autonomous summit policy");
            if (tag.contains("autonomous_tactics") && (!tag.contains("autonomous_tactics", Tag.TAG_BYTE)
                    || tag.getByte("autonomous_tactics") != 0 && tag.getByte("autonomous_tactics") != 1))
                throw new IllegalArgumentException("Invalid autonomous tactics policy");
            if(tag.contains("raid_debriefs")&&!tag.contains("raid_debriefs",Tag.TAG_BYTE_ARRAY))
                throw new IllegalArgumentException("Invalid native raid debrief record");
            var debriefs=tag.contains("raid_debriefs")?RaidDebriefLedger.decode(tag.getByteArray("raid_debriefs")):new RaidDebriefLedger();
            owner.hg$setServices(new SocietyServicesState(life, commerce, civic, tag.getLong("policy_revision"),
                    tag.getBoolean("autonomous_summits"),tag.getBoolean("autonomous_tactics"),debriefs));
        } catch (RuntimeException invalid) {
            owner.hg$setQuarantinedServices(original.copy());
            LogUtils.getLogger().error("Hunters & Gates preserved unreadable society services: {}", invalid.getMessage());
        }
    }

    public static void write(SocietyServicesCarrier owner, CompoundTag nativeRoot) {
        if (owner.hg$getQuarantinedServices() != null) {
            nativeRoot.put(TAG_KEY, owner.hg$getQuarantinedServices().copy());
            return;
        }
        SocietyServicesState state = owner.hg$getServices();
        if (state == null) return;
        CompoundTag tag = new CompoundTag();
        tag.putInt("schema", 1);
        tag.putLong("policy_revision", state.policyRevision());
        if (state.autonomousSummits()) tag.putBoolean("autonomous_summits", true);
        if (state.autonomousTactics()) tag.putBoolean("autonomous_tactics",true);
        if (state.raidDebriefs().size()>0) tag.putByteArray("raid_debriefs",state.raidDebriefs().encode());
        writeJson(tag, "life", state.life().toJson());
        writeJson(tag, "civic", state.civic().toJson());
        tag.put("commerce", state.commerce().toTag());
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
    private static int domainLimit(String key) { return key.equals("life") ? MAX_DOMAIN_BYTES : 64 * 1024 * 1024; }
}
