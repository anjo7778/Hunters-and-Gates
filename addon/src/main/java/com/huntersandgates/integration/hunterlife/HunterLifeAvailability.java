package com.huntersandgates.integration.hunterlife;

import net.neoforged.fml.ModList;

/** Safe optional facade: no HunterLife or Hunter Society types are linked here. */
public final class HunterLifeAvailability {
    private static Boolean supported;
    private HunterLifeAvailability() {}
    public static synchronized boolean supported() {
        if (supported != null) return supported;
        var mods = ModList.get();
        if (mods == null) return false;
        supported = HunterLifePins.IDS.stream().allMatch(id -> mods.isLoaded(id)
                && HunterLifePins.reviewed(id, mods.getModContainerById(id).orElseThrow().getModInfo().getVersion().toString(),
                        mods.getModFileById(id).getFile().getFilePath()));
        return supported;
    }
}
