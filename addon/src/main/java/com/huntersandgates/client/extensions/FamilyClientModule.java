package com.huntersandgates.client.extensions;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Client-only family registration. Common modules must not load client implementation classes. */
public interface FamilyClientModule {
    String familyId();
    void register(Registrar registrar);
    interface Registrar {
        <T extends Entity> void renderer(DeferredHolder<EntityType<?>,EntityType<T>> type,EntityRendererProvider<T> provider);
    }
}
