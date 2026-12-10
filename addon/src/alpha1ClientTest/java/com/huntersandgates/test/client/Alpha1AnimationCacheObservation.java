package com.huntersandgates.test.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.client.NativeSlrAnimationRepair;
import com.huntersandgates.release.Alpha1Profile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.ModList;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.loading.FileLoader;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Read-only proof after the real startup reload. Diagnostic parses never enter the native cache.
 * This observes loader/cache correctness, not creature animation, combat, or human acceptance. */
final class Alpha1AnimationCacheObservation {
    private static final List<String> CHANNELS = List.of("rotation", "position", "scale");
    private static final JsonElement INVALID = JsonParser.parseString("{\"vector\":[\"linear\",\"linear\",\"linear\"]}");

    private Alpha1AnimationCacheObservation() {}

    static Map<String, Object> observe(ResourceManager resources) throws IOException {
        require(Alpha1Profile.enabled(), "Native animation observation requires the production Alpha profile");
        require(version("sololeveling").equals("1.3.3") && version("geckolib").equals("4.9.5"),
                "Native animation provider versions changed");
        var cache = GeckoLibCache.getBakedAnimations();
        ResourceLocation donorId = ResourceLocation.parse(NativeSlrAnimationRepair.BERU_DONOR_RESOURCE);
        String donorText = original(resources, donorId, NativeSlrAnimationRepair.BERU_DONOR_SHA256);
        JsonObject donor = JsonParser.parseString(donorText).getAsJsonObject();
        String donorLoaded = FileLoader.getFileContents(donorId, resources);
        require(donorText.equals(donorLoaded), "The unrelated authored donor must load byte-for-byte unchanged");
        BakedAnimations donorControl = bake(donor);
        sameAnimations(cache.get(donorId), donorControl, "Unchanged authored donor");
        require(donorControl.animations().size() == 11, "Original authored donor sequence inventory changed");

        List<Map<String, Object>> targets = List.of(
                target(resources, cache, NativeSlrAnimationRepair.BERU_RESOURCE,
                        NativeSlrAnimationRepair.BERU_INPUT_SHA256, donor, donorControl, true),
                target(resources, cache, NativeSlrAnimationRepair.NECROMANCER_RESOURCE,
                        NativeSlrAnimationRepair.NECROMANCER_INPUT_SHA256, donor, donorControl, false));
        var receipt = new LinkedHashMap<String, Object>();
        receipt.put("schema", 1);
        receipt.put("method", "actual FileLoader contents and existing GeckoLib cache");
        receipt.put("sololeveling_version", version("sololeveling"));
        receipt.put("geckolib_version", version("geckolib"));
        receipt.put("resources", targets);
        receipt.put("control", Map.of("id", donorId.toString(), "source_sha256", sha(donorText),
                "loaded_sha256", sha(donorLoaded), "cached_sequence_names", names(donorControl),
                "native_cache_equal", true, "resource_unchanged", true));
        receipt.put("fixture_cache_writes", 0);
        receipt.put("fixture_resource_writes", 0);
        receipt.put("combat_visual_acceptance", "not_claimed");
        return receipt;
    }

    private static Map<String, Object> target(ResourceManager resources, Map<ResourceLocation, BakedAnimations> cache,
            String name, String sourceHash, JsonObject donor, BakedAnimations donorBaked, boolean beru) throws IOException {
        ResourceLocation id = ResourceLocation.parse(name);
        String raw = original(resources, id, sourceHash);
        JsonObject source = JsonParser.parseString(raw).getAsJsonObject();
        JsonObject permitted = source.deepCopy(), unchangedControl = source.deepCopy();
        var invalidPaths = new ArrayList<Channel>();
        var preservedPaths = new ArrayList<Channel>();
        int keyed = 0;
        for (var animation : source.getAsJsonObject("animations").entrySet()) {
            JsonObject animatedBones = animation.getValue().getAsJsonObject().getAsJsonObject("bones");
            // Authored empty sequences still participate in the complete cache and metadata checks below.
            if (animatedBones == null) continue;
            for (var bone : animatedBones.entrySet()) {
                for (var track : bone.getValue().getAsJsonObject().entrySet()) {
                    require(CHANNELS.contains(track.getKey()), "Unexpected original bone channel " + track.getKey());
                    Channel path = new Channel(animation.getKey(), bone.getKey(), track.getKey());
                    if (INVALID.equals(track.getValue())) {
                        invalidPaths.add(path);
                        bone(unchangedControl, path).remove(path.channel());
                        if (beru) bone(permitted, path).add(path.channel(), bone(donor, path).get(path.channel()).deepCopy());
                        else bone(permitted, path).remove(path.channel());
                    } else {
                        preservedPaths.add(path);
                        if (track.getValue().isJsonObject() && !track.getValue().getAsJsonObject().has("vector")) keyed++;
                    }
                }
            }
        }
        require(invalidPaths.size() == (beru ? 65 : 9) && preservedPaths.size() == (beru ? 232 : 156)
                && keyed == (beru ? 215 : 156), "Original animation channel inventory changed: " + name);

        // Inspect the actual hooked native resource path, independently of the production repair helper.
        String loaded = FileLoader.getFileContents(id, resources);
        require(permitted.equals(JsonParser.parseString(loaded)), "Native loader changed an unapproved animation field: " + name);
        require(!raw.equals(loaded), "The actual native loader returned unrepaired target bytes: " + name);
        BakedAnimations actual = cache.get(id);
        BakedAnimations expected = bake(permitted);
        BakedAnimations preservedControl = bake(unchangedControl);
        List<String> originalNames = source.getAsJsonObject("animations").keySet().stream().sorted().toList();
        require(originalNames.size() == (beru ? 12 : 11), "Original sequence inventory changed: " + name);
        require(actual != null && names(actual).equals(originalNames) && names(expected).equals(originalNames)
                && names(preservedControl).equals(originalNames), "Native cache omitted an original sequence: " + name);
        sameAnimations(actual, expected, name);
        for (Channel path : preservedPaths) sameTrack(track(actual, path), track(preservedControl, path), "Preserved " + path);
        for (Channel path : invalidPaths) {
            if (beru) sameTrack(track(actual, path), track(donorBaked, path), "Authored recovery " + path);
            else require(empty(track(actual, path)), "Omitted malformed static channel was replaced by invented motion: " + path);
        }
        var receipt = new LinkedHashMap<String, Object>();
        receipt.put("id", name);
        receipt.put("source_sha256", sha(raw));
        receipt.put("loaded_sha256", sha(loaded));
        receipt.put("source_sequence_names", originalNames);
        receipt.put("cached_sequence_names", names(actual));
        receipt.put("restored_static_channels", beru ? invalidPaths.size() : 0);
        receipt.put("omitted_static_channels", beru ? 0 : invalidPaths.size());
        receipt.put("preserved_channels", preservedPaths.size());
        receipt.put("preserved_keyed_channels", keyed);
        receipt.put("provenance", beru ? "same pinned SLR authored beru_final channels" : "malformed static channel omission; native bind pose");
        receipt.put("native_resource_policy_equal", true);
        receipt.put("native_cache_equal", true);
        receipt.put("native_preserved_channels_equal", true);
        receipt.put("native_restored_channels_equal", true);
        receipt.put("native_omitted_channels_empty", true);
        return receipt;
    }

    private record Channel(String animation, String bone, String channel) {}

    private static JsonObject bone(JsonObject document, Channel path) {
        return document.getAsJsonObject("animations").getAsJsonObject(path.animation())
                .getAsJsonObject("bones").getAsJsonObject(path.bone());
    }

    private static BakedAnimations bake(JsonObject document) {
        return KeyFramesAdapter.GEO_GSON.fromJson(document.getAsJsonObject("animations"), BakedAnimations.class);
    }

    private static List<String> names(BakedAnimations animations) { return animations.animations().keySet().stream().sorted().toList(); }

    private static Map<String, BoneAnimation> bones(Animation animation) {
        Map<String, BoneAnimation> bones = new TreeMap<>();
        for (BoneAnimation bone : animation.boneAnimations()) {
            require(bones.put(bone.boneName(), bone) == null, "Duplicate native bone animation");
        }
        return bones;
    }

    private static KeyframeStack<Keyframe<MathValue>> track(BakedAnimations animations, Channel path) {
        require(animations.getAnimation(path.animation()) != null, "Missing original animation " + path.animation());
        BoneAnimation bone = bones(animations.getAnimation(path.animation())).get(path.bone());
        require(bone != null, "Missing original animated bone " + path);
        return track(bone, path.channel());
    }

    private static KeyframeStack<Keyframe<MathValue>> track(BoneAnimation bone, String channel) {
        return switch (channel) {
            case "rotation" -> bone.rotationKeyFrames();
            case "position" -> bone.positionKeyFrames();
            case "scale" -> bone.scaleKeyFrames();
            default -> throw new IllegalStateException("Unknown native channel " + channel);
        };
    }

    private static void sameAnimations(BakedAnimations actual, BakedAnimations control, String label) {
        require(actual != null && names(actual).equals(names(control)), "Wrong native sequence cache: " + label);
        for (String name : names(control)) {
            Animation a = actual.getAnimation(name), b = control.getAnimation(name);
            require(a.name().equals(b.name()) && Double.compare(a.length(), b.length()) == 0 && a.loopType() == b.loopType(),
                    "Native sequence metadata changed: " + label + "/" + name);
            require(Arrays.equals(a.keyFrames().sounds(), b.keyFrames().sounds())
                    && Arrays.equals(a.keyFrames().particles(), b.keyFrames().particles())
                    && Arrays.equals(a.keyFrames().customInstructions(), b.keyFrames().customInstructions()),
                    "Native event keyframes changed: " + label + "/" + name);
            Map<String, BoneAnimation> actualBones = bones(a), controlBones = bones(b);
            require(actualBones.keySet().equals(controlBones.keySet()), "Native bone inventory changed: " + label + "/" + name);
            for (String bone : controlBones.keySet()) {
                for (String channel : CHANNELS) sameTrack(track(actualBones.get(bone), channel),
                        track(controlBones.get(bone), channel), label + "/" + name + "/" + bone + "/" + channel);
            }
        }
    }

    private static boolean empty(KeyframeStack<Keyframe<MathValue>> value) {
        return value.xKeyframes().isEmpty() && value.yKeyframes().isEmpty() && value.zKeyframes().isEmpty();
    }

    private static void sameTrack(KeyframeStack<Keyframe<MathValue>> actual, KeyframeStack<Keyframe<MathValue>> control, String label) {
        sameAxis(actual.xKeyframes(), control.xKeyframes(), label + "/x");
        sameAxis(actual.yKeyframes(), control.yKeyframes(), label + "/y");
        sameAxis(actual.zKeyframes(), control.zKeyframes(), label + "/z");
    }

    private static void sameAxis(List<Keyframe<MathValue>> actual, List<Keyframe<MathValue>> control, String label) {
        require(actual.size() == control.size(), "Native keyframe count changed: " + label);
        // GeckoLib's Keyframe.equals compares hashCode only; inspect every native field instead.
        for (int i = 0; i < actual.size(); i++) {
            Keyframe<MathValue> a = actual.get(i), b = control.get(i);
            require(Double.compare(a.length(), b.length()) == 0 && a.easingType() == b.easingType()
                    && a.easingArgs().size() == b.easingArgs().size(), "Native frame timing or interpolation changed: " + label);
            sameValue(a.startValue(), b.startValue(), label);
            sameValue(a.endValue(), b.endValue(), label);
            for (int j = 0; j < a.easingArgs().size(); j++) sameValue(a.easingArgs().get(j), b.easingArgs().get(j), label);
        }
    }

    private static void sameValue(MathValue actual, MathValue control, String label) {
        require(!actual.isMutable() && !control.isMutable() && Double.isFinite(actual.get()) && Double.isFinite(control.get())
                && Double.compare(actual.get(), control.get()) == 0, "Native authored coordinate changed: " + label);
    }

    private static String original(ResourceManager resources, ResourceLocation id, String expectedHash) throws IOException {
        try (var input = resources.getResourceOrThrow(id).open()) {
            byte[] raw = input.readNBytes(262_145);
            require(raw.length <= 262_144, "Oversized native animation resource: " + id);
            String contents = new String(raw, StandardCharsets.UTF_8);
            require(sha(contents).equals(expectedHash), "Original pinned animation resource changed: " + id);
            return contents;
        }
    }

    private static String version(String id) { return ModList.get().getModContainerById(id).orElseThrow().getModInfo().getVersion().toString(); }

    private static String sha(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
