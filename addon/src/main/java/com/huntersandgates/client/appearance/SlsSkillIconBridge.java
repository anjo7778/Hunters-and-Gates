package com.huntersandgates.client.appearance;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/**
 * Narrow optional integration with the inspected SLS 1.2.2 client.
 * Do not change names, learned skills, native progression or other icons.
 */
public final class SlsSkillIconBridge {
    private SlsSkillIconBridge(){}
    private static final class PinnedVersion {
        static final boolean SUPPORTED=ModList.get().getModContainerById("sls")
                .map(container->"1.2.2".equals(container.getModInfo().getVersion().toString()))
                .orElse(false);
    }
    public static Optional<ResourceLocation> replacement(String nativeName){
        if(!PinnedVersion.SUPPORTED)return Optional.empty();
        var location=SystemIcons.nativeSkillTexture(nativeName);
        // The resource manager is authoritative after any pack reload.
        // Missing custom artwork leaves the original resolver in control.
        return location.filter(id->Minecraft.getInstance().getResourceManager().getResource(id).isPresent());
    }
}
