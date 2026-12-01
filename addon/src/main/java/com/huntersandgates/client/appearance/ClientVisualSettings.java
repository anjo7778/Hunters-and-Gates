package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.VisualQuality;
import com.huntersandgates.appearance.VisualQualityStore;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;

/** Client-thread local preference. No server packet, progression or cast changes. */
public final class ClientVisualSettings {
    private static VisualQuality current;
    private ClientVisualSettings() {}

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/huntersgates-visual-quality.txt");
    }

    public static VisualQuality quality() {
        if(current==null)current=VisualQualityStore.load(file());
        return current;
    }

    public static boolean set(VisualQuality next) {
        try {
            VisualQualityStore.save(file(),next);
            current=next;
            return true;
        } catch(IOException error) {
            return false;
        }
    }
}
