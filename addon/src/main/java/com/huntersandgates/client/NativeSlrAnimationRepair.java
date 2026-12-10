package com.huntersandgates.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Set;

/** A bounded compatibility correction for two exact original SLR 1.3.3 resources.
 * Native resource selection, animation baking, controllers and other errors remain owned by GeckoLib. */
public final class NativeSlrAnimationRepair {
    public static final String BERU_RESOURCE = "sololeveling:animations/beru_lucid.animation.json";
    public static final String BERU_DONOR_RESOURCE = "sololeveling:animations/beru_final.animation.json";
    public static final String NECROMANCER_RESOURCE = "sololeveling:animations/nocsy_skeleton_necromancer.animation.json";
    public static final String BERU_INPUT_SHA256 = "9074f14303dc74dfd46deb1af1015fa395c8340b3e0649e713d88e31b65d0189";
    public static final String BERU_DONOR_SHA256 = "7f434472cbd56985efb2fc6e083cdbe7a363e8b2785cb7a726c57bd5d4eb085f";
    public static final String NECROMANCER_INPUT_SHA256 = "fb2b960ff10a59d8f713b7a24b084ac308f16763d225712a2ff710e6625b3396";
    private static final Set<String> CHANNELS = Set.of("rotation", "position", "scale");

    private NativeSlrAnimationRepair() {}

    @FunctionalInterface public interface DonorContents { String load() throws IOException; }

    public record Result(String contents, int restoredChannels, int omittedChannels,
                         int preservedChannels, String inputSha256, String outputSha256,
                         String donorSha256) {
        public boolean changed() { return restoredChannels + omittedChannels > 0; }
    }

    public static boolean isTarget(String resource) {
        return BERU_RESOURCE.equals(resource) || NECROMANCER_RESOURCE.equals(resource);
    }

    /** Unknown, disabled and resource-pack replacement inputs are returned verbatim.
     * The donor is read only after both the target identity and original bytes qualify. */
    public static Result repair(boolean alpha1, String resource, String original, DonorContents donor) {
        if (!alpha1 || !isTarget(resource)) return unchanged(original);
        boolean beru = BERU_RESOURCE.equals(resource);
        String expected = beru ? BERU_INPUT_SHA256 : NECROMANCER_INPUT_SHA256;
        if (!expected.equals(sha256(original))) return unchanged(original);

        JsonObject authored = null;
        if (beru) {
            if (donor == null) return unchanged(original);
            String source;
            try { source = donor.load(); }
            catch (IOException unavailable) { return unchanged(original); }
            if (source == null || !BERU_DONOR_SHA256.equals(sha256(source))) return unchanged(original);
            authored = JsonParser.parseString(source).getAsJsonObject().getAsJsonObject("animations");
        }

        JsonObject corrected = JsonParser.parseString(original).getAsJsonObject();
        int changed = 0, channels = 0;
        for (var animation : corrected.getAsJsonObject("animations").entrySet()) {
            JsonObject bones = animation.getValue().getAsJsonObject().getAsJsonObject("bones");
            if (bones == null) continue;
            for (var boneEntry : bones.entrySet()) {
                JsonObject bone = boneEntry.getValue().getAsJsonObject();
                for (String channel : new ArrayList<>(bone.keySet())) {
                    channels++;
                    if (!CHANNELS.contains(channel) || !invalidStaticChannel(bone.get(channel))) continue;
                    if (beru) {
                        JsonObject replacement = authored.getAsJsonObject(animation.getKey())
                                .getAsJsonObject("bones").getAsJsonObject(boneEntry.getKey()).getAsJsonObject(channel);
                        if (!finiteAuthoredChannel(replacement)) return unchanged(original);
                        bone.add(channel, replacement.deepCopy());
                    } else {
                        // The reviewed original resource contains no numeric values for this channel.
                        // Leave this one channel to the native unset-channel/bind-pose reset behavior;
                        // every valid native channel and the whole named animation remain intact.
                        bone.remove(channel);
                    }
                    changed++;
                }
            }
        }
        if (changed != (beru ? 65 : 9) || channels != (beru ? 297 : 165)) return unchanged(original);
        String contents = corrected.toString();
        return new Result(contents, beru ? changed : 0, beru ? 0 : changed, channels - changed,
                expected, sha256(contents), beru ? BERU_DONOR_SHA256 : "");
    }

    private static boolean invalidStaticChannel(JsonElement value) {
        if (!value.isJsonObject()) return false;
        JsonObject channel = value.getAsJsonObject();
        if (channel.size() != 1 || !channel.has("vector") || !channel.get("vector").isJsonArray()) return false;
        var vector = channel.getAsJsonArray("vector");
        if (vector.size() != 3) return false;
        for (JsonElement axis : vector) {
            if (!axis.isJsonPrimitive() || !axis.getAsJsonPrimitive().isString()
                    || !"linear".equals(axis.getAsString())) return false;
        }
        return true;
    }

    private static boolean finiteAuthoredChannel(JsonObject channel) {
        if (channel == null || !channel.keySet().equals(Set.of("vector", "easing"))
                || !"linear".equals(channel.get("easing").getAsString())
                || !channel.get("vector").isJsonArray()) return false;
        var vector = channel.getAsJsonArray("vector");
        if (vector.size() != 3) return false;
        for (JsonElement axis : vector) {
            if (!axis.isJsonPrimitive() || !axis.getAsJsonPrimitive().isNumber()
                    || !Double.isFinite(axis.getAsDouble())) return false;
        }
        return true;
    }

    private static Result unchanged(String original) { return new Result(original, 0, 0, 0, "", "", ""); }

    private static String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
