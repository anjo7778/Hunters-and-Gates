package com.huntersandgates.society;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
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
    public static final int MAX_DOMAIN_BYTES = 512 * 1024 * 1024;
    private SocietyServicesStorage() {}

    public static void read(SocietyServicesCarrier owner, CompoundTag nativeRoot) {
        Tag original = nativeRoot.get(TAG_KEY);
        owner.hg$setServices(null);
        owner.hg$setQuarantinedServices(null);
        if (original == null) return;
        try {
            if (!(original instanceof CompoundTag tag) || !tag.contains("schema", Tag.TAG_INT)
                    || (tag.getInt("schema") != 1 && tag.getInt("schema") != 2) || !tag.contains("policy_revision", Tag.TAG_LONG)
                    || tag.getLong("policy_revision") < 0 || !tag.contains("commerce", Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Unsupported society services schema");
            var expected=tag.getInt("schema")==1?java.util.Set.of("schema","policy_revision","life","civic","commerce")
                    :java.util.Set.of("schema","policy_revision","life","civic","commerce","citylife","transport");
            if(!tag.getAllKeys().equals(expected))throw new IllegalArgumentException("Unknown society service fields");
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
            owner.hg$setServices(new SocietyServicesState(life, commerce, civic, tag.getLong("policy_revision"),cityLife,transport));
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
        tag.putInt("schema", 2);
        tag.putLong("policy_revision", state.policyRevision());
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
