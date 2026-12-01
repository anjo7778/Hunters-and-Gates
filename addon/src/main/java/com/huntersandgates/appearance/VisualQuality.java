package com.huntersandgates.appearance;

import java.util.Locale;

/** Local render detail, never a power stat. Every preset retains two core ribbons. */
public enum VisualQuality {
    LOW(0, 0), BALANCED(2, 0), HIGH(3, 1), CINEMATIC(4, 2);

    private final int glowPlanes, auraPlanes;
    VisualQuality(int glowPlanes, int auraPlanes) {
        this.glowPlanes = glowPlanes;
        this.auraPlanes = auraPlanes;
    }
    public int corePlanes() { return 2; }
    public int glowPlanes() { return glowPlanes; }
    public int auraPlanes() { return auraPlanes; }
    public int beamQuads() { return corePlanes() + glowPlanes + auraPlanes; }
    public int trailSegments() { return switch(this) { case LOW -> 4; case BALANCED -> 8; case HIGH -> 12; case CINEMATIC -> 16; }; }
    public int impactLayers() { return this==LOW?1:this==CINEMATIC?3:2; }
    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String label() { return id().substring(0,1).toUpperCase(Locale.ROOT)+id().substring(1); }
    public VisualQuality next() { return values()[(ordinal()+1)%values().length]; }
    public static VisualQuality fromId(String id) {
        for (VisualQuality quality : values()) if (quality.id().equals(id)) return quality;
        throw new IllegalArgumentException("Choose low, balanced, high or cinematic.");
    }
}
