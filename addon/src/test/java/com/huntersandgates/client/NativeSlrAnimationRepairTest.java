package com.huntersandgates.client;

import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.client.NativeSlrAnimationRepair.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Actual pinned authored data supplies the positive cases; no fabricated animation fixtures. */
class NativeSlrAnimationRepairTest {
    private static String beru, donor, necromancer;

    @BeforeAll static void originalPinnedResources() throws Exception {
        Path jar = Path.of(".runtime-libs/SLR1.3.3.jar");
        assertEquals("06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar))));
        try (var archive = new ZipFile(jar.toFile())) {
            beru = read(archive, "beru_lucid.animation.json");
            donor = read(archive, "beru_final.animation.json");
            necromancer = read(archive, "nocsy_skeleton_necromancer.animation.json");
        }
    }

    @Test void beruRecoversOnlyTheOriginalAuthoredStaticChannelsAndRetainsLucidFlight() {
        var result = repair(true, BERU_RESOURCE, beru, () -> donor);
        assertTrue(result.changed());
        assertEquals(65, result.restoredChannels());
        assertEquals(0, result.omittedChannels());
        assertEquals(232, result.preservedChannels());
        assertEquals(BERU_INPUT_SHA256, result.inputSha256());
        assertEquals(BERU_DONOR_SHA256, result.donorSha256());
        JsonObject before = object(beru), after = object(result.contents()), authored = object(donor);
        assertEquals(before.keySet(), after.keySet());
        assertEquals(before.get("format_version"), after.get("format_version"));
        assertEquals(before.get("geckolib_format_version"), after.get("geckolib_format_version"));
        var originalAnimations = before.getAsJsonObject("animations");
        var recoveredAnimations = after.getAsJsonObject("animations");
        assertEquals(originalAnimations.keySet(), recoveredAnimations.keySet());
        for (String untouched : List.of("idle", "flying", "special_attack", "scream", "start_flying", "dead", "flyattack"))
            assertEquals(originalAnimations.get(untouched), recoveredAnimations.get(untouched), untouched);
        int recovered = 0, preserved = 0;
        for (var animation : originalAnimations.entrySet()) {
            var originalAnimation = animation.getValue().getAsJsonObject();
            var recoveredAnimation = recoveredAnimations.getAsJsonObject(animation.getKey());
            assertEquals(originalAnimation.keySet(), recoveredAnimation.keySet());
            for (String key : originalAnimation.keySet()) if (!key.equals("bones"))
                assertEquals(originalAnimation.get(key), recoveredAnimation.get(key));
            if (!originalAnimation.has("bones")) continue;
            var bones = originalAnimation.getAsJsonObject("bones");
            assertEquals(bones.keySet(), recoveredAnimation.getAsJsonObject("bones").keySet());
            for (var bone : bones.entrySet()) {
                var recoveredBone = recoveredAnimation.getAsJsonObject("bones").getAsJsonObject(bone.getKey());
                assertEquals(bone.getValue().getAsJsonObject().keySet(), recoveredBone.keySet());
                for (var channel : bone.getValue().getAsJsonObject().entrySet()) {
                    JsonElement value = channel.getValue();
                    if (value.equals(object("{\"vector\":[\"linear\",\"linear\",\"linear\"]}"))) {
                        assertEquals(authored.getAsJsonObject("animations").getAsJsonObject(animation.getKey())
                                .getAsJsonObject("bones").getAsJsonObject(bone.getKey()).get(channel.getKey()),
                                recoveredBone.get(channel.getKey()));
                        recovered++;
                    } else {
                        assertEquals(value, recoveredBone.get(channel.getKey()), animation.getKey() + "/" + bone.getKey());
                        preserved++;
                    }
                }
            }
        }
        assertEquals(65, recovered); assertEquals(232, preserved);
    }

    @Test void necromancerOmitsExactlyNineKnownInvalidStaticChannelsWithoutReplacingAnyPose() {
        var result = repair(true, NECROMANCER_RESOURCE, necromancer, () -> { throw new AssertionError("Unneeded donor"); });
        assertTrue(result.changed());
        assertEquals(0, result.restoredChannels()); assertEquals(9, result.omittedChannels());
        assertEquals(156, result.preservedChannels()); assertEquals("", result.donorSha256());
        JsonObject expected = object(necromancer);
        for (String path : List.of("idle/iliac", "idle/left_mid_arm", "projectile/iliac", "teleport/iliac",
                "teleport/right_drap", "teleport/left_drap", "teleport/back_drap", "teleport/front_drap", "death/right_mid_arm")) {
            String[] parts = path.split("/");
            var bone = expected.getAsJsonObject("animations").getAsJsonObject(parts[0]).getAsJsonObject("bones").getAsJsonObject(parts[1]);
            assertEquals(object("{\"vector\":[\"linear\",\"linear\",\"linear\"]}"), bone.remove("rotation"));
        }
        assertEquals(expected, object(result.contents()));
        assertEquals(11, object(result.contents()).getAsJsonObject("animations").size());
    }

    @Test void disabledOtherNamespaceAndNearMatchPathsNeverReadADonorOrChangeBytes() {
        var forbidden = (DonorContents) () -> { throw new AssertionError("Donor must not be read"); };
        assertSame(beru, repair(false, BERU_RESOURCE, beru, forbidden).contents());
        assertSame(necromancer, repair(false, NECROMANCER_RESOURCE, necromancer, forbidden).contents());
        for (String id : List.of("other:animations/beru_lucid.animation.json", BERU_DONOR_RESOURCE,
                BERU_RESOURCE + ".backup", "sololeveling:animations/BERU_LUCID.animation.json")) {
            assertFalse(repair(true, id, beru, forbidden).changed());
            assertSame(beru, repair(true, id, beru, forbidden).contents());
        }
    }

    @Test void alteredCustomAndAlreadyCorrectedResourcesArePassedThroughVerbatim() {
        var forbidden = (DonorContents) () -> { throw new AssertionError("Unqualified input must not read donor"); };
        for (String changed : List.of(beru + "\n", beru.replaceFirst("linear", "unknown_expression"), "invalid JSON")) {
            assertFalse(repair(true, BERU_RESOURCE, changed, forbidden).changed());
            assertSame(changed, repair(true, BERU_RESOURCE, changed, forbidden).contents());
        }
        var once = repair(true, BERU_RESOURCE, beru, () -> donor).contents();
        assertSame(once, repair(true, BERU_RESOURCE, once, forbidden).contents());
        var originalNecro = necromancer + "\n";
        assertSame(originalNecro, repair(true, NECROMANCER_RESOURCE, originalNecro, forbidden).contents());
    }

    @Test void absentChangedOrUnreadableDonorCannotInventBeruValues() {
        for (DonorContents source : List.<DonorContents>of(() -> null, () -> donor + "\n", () -> "{}",
                () -> { throw new IOException("missing original resource"); })) {
            var result = repair(true, BERU_RESOURCE, beru, source);
            assertFalse(result.changed()); assertSame(beru, result.contents());
        }
        assertSame(beru, repair(true, BERU_RESOURCE, beru, null).contents());
    }

    @Test void unrelatedProgrammingFailuresAreNotSuppressedAndReloadsRemainDeterministic() {
        var unexpected = new IllegalStateException("not a missing resource");
        assertSame(unexpected, assertThrows(IllegalStateException.class,
                () -> repair(true, BERU_RESOURCE, beru, () -> { throw unexpected; })));
        assertEquals(repair(true, BERU_RESOURCE, beru, () -> donor), repair(true, BERU_RESOURCE, beru, () -> donor));
        assertEquals(repair(true, NECROMANCER_RESOURCE, necromancer, null), repair(true, NECROMANCER_RESOURCE, necromancer, null));
    }

    private static JsonObject object(String value) { return JsonParser.parseString(value).getAsJsonObject(); }
    private static String read(ZipFile archive, String name) throws IOException {
        try (var input = archive.getInputStream(archive.getEntry("assets/sololeveling/animations/" + name))) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
