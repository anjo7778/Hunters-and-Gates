package com.huntersandgates.client.epic;

import net.solocraft.init.SololevelingModEntities;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;

/** Loaded only on the physical client after the optional Epic Fight presence check. */
public final class NativeNpcLocomotionClient {
    private static boolean installed;

    private NativeNpcLocomotionClient() {}

    public static synchronized void install() {
        if (installed) return;
        EpicFightClientEventHooks.Registry.ADD_PATCHED_ENTITY.registerEvent(event -> {
            var context = event.getContext();
            event.addPatchedEntityRenderer(SololevelingModEntities.HUNTER.get(),
                    type -> new NativeHumanLocomotionRenderer<>(context, type).initLayerLast(context, type));
            event.addPatchedEntityRenderer(SololevelingModEntities.SECRETARY.get(),
                    type -> new NativeHumanLocomotionRenderer<>(context, type).initLayerLast(context, type));
        }, "huntersgates:native_human_locomotion");
        installed = true;
    }
}
