package com.huntersandgates.client.extensions;

import com.huntersandgates.HuntersGates;
import java.util.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Lead-owned client bootstrap for deterministic generated family renderer providers. */
public final class FamilyClientModules {
    private FamilyClientModules(){}
    public static void register(EntityRenderersEvent.RegisterRenderers event){
        var seen=new HashSet<String>();
        for(var module:GeneratedFamilyClientModules.create()){
            String family=module.familyId();if(!seen.add(family))throw new IllegalArgumentException("Duplicate family client module");
            module.register(new FamilyClientModule.Registrar(){
                @Override public <T extends Entity> void renderer(DeferredHolder<EntityType<?>,EntityType<T>> type,EntityRendererProvider<T> provider){
                    var id=type.getId();if(!id.getNamespace().equals(HuntersGates.ID)||!id.getPath().startsWith("families/"+family+"/"))throw new IllegalArgumentException("A family renderer cannot replace another family's registration");
                    event.registerEntityRenderer(type.get(),provider);
                }
            });
        }
    }
}
