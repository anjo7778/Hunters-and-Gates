package com.huntersandgates.appearance;

import com.huntersandgates.HuntersGates;
import net.minecraft.resources.ResourceLocation;

/** Stable neutral effect texture locations. No required shader or model dependency. */
public enum SansEffectTexture {
    CHARGE("charge"), EYE_FLARE("eye_flare"), BEAM_PROFILE("beam_profile"),
    AURA("aura"), TRAIL("trail"), SOUL("soul"), SPARK("spark"), IMPACT_RING("impact_ring");

    private final ResourceLocation location;
    SansEffectTexture(String name) {
        location = ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,
                "textures/appearance/sans/" + name + ".png");
    }

    public ResourceLocation location() { return location; }
}
