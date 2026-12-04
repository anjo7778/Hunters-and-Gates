package com.huntersandgates.client.settings;

import com.huntersandgates.society.generation.NewWorldSocietyHandoff;
import com.huntersandgates.society.generation.OriginalSocietyExperimental;
import com.huntersandgates.society.generation.SocietyGenerationDraft;
import com.huntersandgates.society.generation.SocietyGenerationSettings.EventIntensity;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.fml.ModList;

/** Local creation draft only; no native mod classes are linked on the client. */
final class SocietyCreationClient {
    private static final Map<CreateWorldScreen, SocietyGenerationDraft> DRAFTS = new WeakHashMap<>();
    private SocietyCreationClient() {}

    static boolean available() {
        return OriginalSocietyExperimental.enabled() && ModList.get().isLoaded("hunter_society");
    }

    static void open(CreateWorldScreen parent) {
        if (!available()) return;
        var draft = DRAFTS.getOrDefault(parent, new SocietyGenerationDraft(Mode.ORIGINAL, null, Era.DEVELOPING,
                Population.NORMAL, true, true, true, EventIntensity.NORMAL, true));
        Minecraft.getInstance().setScreen(new SocietyCreationScreen(parent, draft, next -> DRAFTS.put(parent, next)));
    }

    static void stage(CreateWorldScreen world, LevelStorageSource.LevelStorageAccess access) {
        var draft = DRAFTS.remove(world);
        if (draft != null && available())
            NewWorldSocietyHandoff.stage(access.getLevelPath(LevelResource.ROOT),
                    Minecraft.getInstance().getGameProfile().getId(), draft);
    }

    static void cancel(CreateWorldScreen world) {
        DRAFTS.remove(world);
        NewWorldSocietyHandoff.cancel();
    }
}
