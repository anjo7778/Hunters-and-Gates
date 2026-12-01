package com.huntersandgates.platform;

import net.minecraft.core.particles.*;
import org.joml.Vector3f;

/** Native particle primitives complement licensed meshes without copying game art. */
public final class FamilyParticles {
    private FamilyParticles() {}
    public static ParticleOptions ambient(String family){
        return switch(FamilyVisuals.get(family).shape()){
            case "flame"->ParticleTypes.FLAME;
            case "water"->ParticleTypes.SPLASH;
            case "storm"->ParticleTypes.ELECTRIC_SPARK;
            case "void"->ParticleTypes.REVERSE_PORTAL;
            case "soul"->ParticleTypes.SOUL;
            case "leaf"->ParticleTypes.HAPPY_VILLAGER;
            default->tint(family);
        };
    }
    public static ParticleOptions tint(String family){
        int color=FamilyVisuals.get(family).primary();
        return new DustParticleOptions(new Vector3f(((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f),1.2f);
    }
}
