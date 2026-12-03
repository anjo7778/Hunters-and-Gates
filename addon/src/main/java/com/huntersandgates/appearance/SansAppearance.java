package com.huntersandgates.appearance;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Immutable cosmetic-only Sans palette. Safe to snapshot at cast creation.
 * No gameplay state, dependency on Minecraft, or client-global tint.
 */
public record SansAppearance(double intensity, Map<Channel, Integer> colors) {
    public static final String POWER_ID = "huntersgates:sans";
    public static final int SEMANTIC_BLUE = 0x32ADFF;
    public static final int MAX_ENCODED_LENGTH = 128;

    public enum Channel {
        SKULL("skull"),
        EYE("eye"),
        CHARGE("charge"),
        BEAM_CORE("beam_core"),
        BEAM_GLOW("beam_glow"),
        AURA("aura"),
        BONE("bone"),
        BONE_GLOW("bone_glow"),
        SOUL("soul"),
        SHORTCUT("shortcut");

        private final String id;
        Channel(String id) { this.id = id; }
        public String id() { return id; }
        public static List<String> ids() {
            return Stream.of(values()).map(Channel::id).toList();
        }
        public static Channel byId(String id) {
            for (Channel channel : values()) if (channel.id.equals(id)) return channel;
            throw new IllegalArgumentException("Unknown color channel: " + id);
        }
    }

    private static final Map<String, SansAppearance> PRESETS = createPresets();
    public static final SansAppearance CLASSIC = PRESETS.get("classic");

    public SansAppearance {
        if (!Double.isFinite(intensity) || intensity < .1 || intensity > 1.0) {
            throw new IllegalArgumentException("Intensity must be between 10 and 100 percent.");
        }
        if (colors == null || colors.size() != Channel.values().length) {
            throw new IllegalArgumentException("All ten color channels are required.");
        }
        EnumMap<Channel, Integer> copy = new EnumMap<>(Channel.class);
        for (Channel channel : Channel.values()) {
            Integer rgb = colors.get(channel);
            if (rgb == null || rgb < 0 || rgb > 0xFFFFFF) {
                throw new IllegalArgumentException("Invalid RGB value for " + channel.id());
            }
            copy.put(channel, rgb);
        }
        colors = Collections.unmodifiableMap(copy);
    }

    private static Map<String, SansAppearance> createPresets() {
        Map<String, SansAppearance> presets = new LinkedHashMap<>();
        presets.put("classic", new SansAppearance(0.85, palette(0xE4E6EF, 0x55E4FF, 0xACF6FF, 0xFFFFFF, 0x5DDFFF, 0x253A59, 0xE8EBF4, 0xE7F5FF, 0x5FC4FF, 0xA9E9FF)));
        presets.put("crimson", new SansAppearance(0.9, palette(0x27212B, 0xFF303D, 0xFF4555, 0xFFE3E5, 0xFF152E, 0x10070C, 0x35252D, 0xFF354A, 0xFD284D, 0xBC1636)));
        presets.put("void", new SansAppearance(0.85, palette(0x292032, 0xB988FF, 0xD6B8FF, 0xF3DCFF, 0x9F4FFF, 0x100919, 0x36284B, 0xBA7AFF, 0xAF69FF, 0x8147CC)));
        presets.put("divine", new SansAppearance(0.8, palette(0xF6EAD5, 0xFFD76C, 0xFFE9A4, 0xFFFCED, 0xFFCB4A, 0x594324, 0xFFF0D5, 0xFFD875, 0xFFD75B, 0xFFE6A0)));
        presets.put("frost", new SansAppearance(0.8, palette(0xB4D7E8, 0xA5F2FF, 0xD6F8FF, 0xF8FEFF, 0x75BFFF, 0x1A3553, 0xD5E9F5, 0xACEAFF, 0x8ACBFF, 0xC6F5FF)));
        return Collections.unmodifiableMap(presets);
    }

    private static Map<Channel, Integer> palette(int... rgb) {
        if (rgb.length != Channel.values().length) throw new IllegalArgumentException("Wrong palette length");
        EnumMap<Channel, Integer> map = new EnumMap<>(Channel.class);
        for (Channel channel : Channel.values()) map.put(channel, rgb[channel.ordinal()]);
        return map;
    }

    public static List<String> presetIds() { return List.copyOf(PRESETS.keySet()); }

    public static SansAppearance preset(String id) {
        SansAppearance result = PRESETS.get(id);
        if (result == null) throw new IllegalArgumentException("Unknown preset: " + id);
        return result;
    }

    public String presetId() {
        return PRESETS.entrySet().stream().filter(entry -> entry.getValue().equals(this))
                .map(Map.Entry::getKey).findFirst().orElse("custom");
    }

    public int rgb(Channel channel) { return colors.get(channel); }

    public int opaqueArgb(Channel channel) { return 0xFF000000 | rgb(channel); }

    /** For optional cosmetic translucent layers, not mandatory hit/charge warnings. */
    public int glowArgb(Channel channel) {
        return ((int) Math.round(intensity * 255) << 24) | rgb(channel);
    }

    /** A dark selected beam core stays readable without requiring a shader or bloom. */
    public int readableBeamCoreArgb() {
        int value = rgb(Channel.BEAM_CORE);
        int r = value >> 16 & 255, g = value >> 8 & 255, b = value & 255;
        double luma = .2126 * r + .7152 * g + .0722 * b;
        double mix = luma >= 145 ? 0 : (145 - luma) / (255 - luma);
        int rr = (int) Math.ceil(r + (255 - r) * mix);
        int gg = (int) Math.ceil(g + (255 - g) * mix);
        int bb = (int) Math.ceil(b + (255 - b) * mix);
        return 0xFF000000 | rr << 16 | gg << 8 | bb;
    }

    public SansAppearance withColor(Channel channel, int rgb) {
        EnumMap<Channel, Integer> copy = new EnumMap<>(colors);
        copy.put(channel, rgb);
        return new SansAppearance(intensity, copy);
    }

    public SansAppearance withIntensity(double value) {
        return new SansAppearance(value, colors);
    }

    public static int parseRgb(String text) {
        if (text == null || !text.matches("#?[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("Use six RGB hex digits, for example FF303D or quoted \"#FF303D\".");
        }
        return Integer.parseInt(text.startsWith("#") ? text.substring(1) : text, 16);
    }

    public static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    /** Stable bounded attachment/cast snapshot encoding, separate from portable editor JSON. */
    public String encode() {
        return "1:" + Double.toString(intensity) + ":" + Stream.of(Channel.values())
                .map(channel -> hex(rgb(channel)).substring(1)).collect(Collectors.joining(","));
    }

    public static Optional<SansAppearance> decode(String stored) {
        if (stored == null || stored.isEmpty() || stored.length() > MAX_ENCODED_LENGTH) return Optional.empty();
        String[] parts = stored.split(":", -1);
        if (parts.length != 3 || !parts[0].equals("1")) return Optional.empty();
        String[] rgb = parts[2].split(",", -1);
        if (rgb.length != Channel.values().length) return Optional.empty();
        try {
            EnumMap<Channel, Integer> result = new EnumMap<>(Channel.class);
            for (Channel channel : Channel.values()) {
                String value = rgb[channel.ordinal()];
                if (!value.matches("[0-9a-fA-F]{6}")) return Optional.empty();
                result.put(channel, parseRgb(value));
            }
            // Reject NaN, infinities and exotic encodings while retaining the full intensity range.
            if (!parts[1].matches("[0-9]+(?:\\.[0-9]+)?")) return Optional.empty();
            return Optional.of(new SansAppearance(Double.parseDouble(parts[1]), result));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }
}
