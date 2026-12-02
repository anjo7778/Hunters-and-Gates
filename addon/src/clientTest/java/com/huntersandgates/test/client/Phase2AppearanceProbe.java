package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.LocalAvatarSkins;
import com.huntersandgates.appearance.SkinPngRules;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;

/**
 * Synthetic UV fixture in a disposable integrated world. Captures real framebuffers
 * and installed texture selection, NOT subjective mesh or combat-animation approval.
 * The existing native client smoke continues unchanged after equipment restoration.
 */
final class Phase2AppearanceProbe {
    private static final Map<String, Object> report = new LinkedHashMap<>();
    private static final List<Double> frames = new ArrayList<>();
    private static final EnumMap<EquipmentSlot, ItemStack> original = new EnumMap<>(EquipmentSlot.class);
    private static CameraType originalCamera;
    private static long previousFrame, importNanos;
    private static int expected;
    private static boolean slim;
    private static String beforeDisconnect;

    private Phase2AppearanceProbe() {}

    static void auditControls(Minecraft mc) {
        var groups = new TreeMap<String, List<String>>();
        var entries = new ArrayList<Map<String, String>>();
        for (var key : mc.options.keyMappings) {
            String binding = key.saveString();
            entries.add(Map.of("name", key.getName(), "category", key.getCategory(), "binding", binding));
            if (!key.isUnbound()) groups.computeIfAbsent(binding, k -> new ArrayList<>()).add(key.getName());
        }
        groups.entrySet().removeIf(entry -> entry.getValue().size() < 2);
        report.put("key_mappings", entries);
        report.put("shared_keys_for_context_review", groups);
        report.put("key_audit_scope", "Recorded bindings; shared keys require context/input testing.");
    }

    static void equip(ServerPlayer p) {
        var gear = Map.of(EquipmentSlot.HEAD, Items.IRON_HELMET, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE,
                EquipmentSlot.LEGS, Items.IRON_LEGGINGS, EquipmentSlot.FEET, Items.IRON_BOOTS,
                EquipmentSlot.MAINHAND, Items.IRON_SWORD, EquipmentSlot.OFFHAND, Items.SHIELD);
        gear.forEach((slot,item) -> {
            original.put(slot,p.getItemBySlot(slot).copy());
            p.setItemSlot(slot,new ItemStack(item));
        });
    }

    static void restore(ServerPlayer p) {
        original.forEach(p::setItemSlot);
        original.clear();
    }

    static void camera(Minecraft mc, boolean first) {
        mc.options.setCameraType(first ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
        frames.clear();
        previousFrame = 0;
    }

    static void install(Minecraft mc, Path output, int size, boolean useSlim) {
        try {
            if (originalCamera == null) originalCamera = mc.options.getCameraType();
            Files.createDirectories(output);
            Path source = output.resolve("phase2_fixture_" + size + ".png");
            if (!Files.exists(source)) {
                int s = size / 64;
                // Original high-contrast grid, no personal skin or external artwork.
                try (NativeImage png = new NativeImage(size, size, true)) {
                    png.fillRect(0, 0, 32*s, 16*s, 0xff2878cc);
                    png.fillRect(0, 16*s, 56*s, 16*s, 0xff79b845);
                    png.fillRect(16*s, 48*s, 32*s, 16*s, 0xff8a38a4);
                    png.fillRect(8*s, 8*s, 8*s, 8*s, 0xff47b9ed);
                    png.fillRect(20*s, 20*s, 8*s, 12*s, 0xffb36932);
                    png.fillRect(40*s, 8*s, 4*s, 2*s, 0xffcc44cc);
                    png.writeToFile(source);
                }
            }
            long start = System.nanoTime();
            LocalAvatarSkins.importSkin(mc, source, useSlim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE);
            importNanos = System.nanoTime() - start;
            expected = size;
            slim = useSlim;
            verify(mc);
            camera(mc, false);
        } catch (Exception ex) { throw new IllegalStateException("Phase 2 texture import " + size, ex); }
    }

    private static void verify(Minecraft mc) {
        if (!matches(mc)) throw new IllegalStateException("Native skin texture/model did not adopt imported selection");
    }

    private static boolean matches(Minecraft mc) {
        return mc.player != null && LocalAvatarSkins.size() == expected && LocalAvatarSkins.texture() != null
                && LocalAvatarSkins.texture().equals(mc.player.getSkin().texture())
                && mc.player.getSkin().model() == (slim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE);
    }

    static void beforeDisconnect() {
        if (LocalAvatarSkins.texture()==null) throw new IllegalStateException("Missing saved texture before disconnect");
        beforeDisconnect=LocalAvatarSkins.texture().toString();
        frames.clear();
        previousFrame=0;
    }

    static boolean rejoined(Minecraft mc) {
        if (!matches(mc) || beforeDisconnect==null || beforeDisconnect.equals(LocalAvatarSkins.texture().toString())) return false;
        if (!report.containsKey("fresh_texture_after_rejoin")) {
            report.put("fresh_texture_after_rejoin", true);
            frames.clear();
            previousFrame=0;
        }
        return true;
    }

    static void frame() {
        if (expected == 0 || frames.size() >= 600) return;
        long now = System.nanoTime();
        if (previousFrame != 0) frames.add((now-previousFrame)/1e6);
        previousFrame = now;
    }

    static void capture(Minecraft mc, Path output, String name) {
        verify(mc);
        if (frames.size() < 2) throw new IllegalStateException("Insufficient actual appearance frames");
        try {
            Path file = output.resolve(name + ".png");
            try (NativeImage screenshot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                screenshot.writeToFile(file);
            }
            var sorted = frames.stream().sorted().toList();
            var entry = new LinkedHashMap<String,Object>();
            entry.put("resolution", expected);
            entry.put("model", slim ? "slim" : "classic");
            entry.put("decoded_rgba_bytes", SkinPngRules.decodedBytes(expected));
            entry.put("import_ms", importNanos / 1e6);
            entry.put("camera", mc.options.getCameraType().name());
            entry.put("frame_samples", sorted.size());
            entry.put("frame_mean_ms", sorted.stream().mapToDouble(Double::doubleValue).average().orElseThrow());
            entry.put("frame_p95_ms", sorted.get((int)((sorted.size()-1)*.95)));
            entry.put("file", file.getFileName().toString());
            entry.put("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            report.put(name,entry);
            frames.clear();
            previousFrame=0;
        } catch (Exception ex) { throw new IllegalStateException("Phase 2 framebuffer capture",ex); }
    }

    static void rejectMalformed(Minecraft mc, Path output) {
        try {
            Path malformed = output.resolve("phase2_invalid_fixture.png");
            Files.write(malformed,new byte[]{1,2,3});
            var before = LocalAvatarSkins.texture();
            boolean rejected = false;
            try { LocalAvatarSkins.importSkin(mc,malformed,PlayerSkin.Model.WIDE); }
            catch (IllegalArgumentException | java.io.IOException expected) { rejected=true; }
            if (!rejected || !before.equals(LocalAvatarSkins.texture())) throw new IllegalStateException("Invalid PNG altered previous texture");
            verify(mc);
            report.put("invalid_import_preserved_selection",true);
        } catch (java.io.IOException ex) { throw new IllegalStateException(ex); }
    }

    static void reset(Minecraft mc) {
        try {
            LocalAvatarSkins.reset(mc);
            if (LocalAvatarSkins.texture()!=null || LocalAvatarSkins.size()!=0) throw new IllegalStateException("Reset did not release local texture");
            if (originalCamera != null) mc.options.setCameraType(originalCamera);
            expected=0;
            previousFrame=0;
            frames.clear();
            report.put("account_fallback_restored",true);
        } catch (java.io.IOException ex) { throw new IllegalStateException(ex); }
    }

    static Map<String,Object> evidence() { return Map.copyOf(report); }
}
