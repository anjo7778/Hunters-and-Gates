package com.huntersandgates.society;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Adds public progression metadata only to the native service's authorized outgoing NPC rows. */
public final class NativeSocietyHubProgressionBridge {
    private static final int MAX_ROWS = 4096;

    private NativeSocietyHubProgressionBridge() {}

    /**
     * Called after the existing presentation adapter has copied the authorized snapshot.
     * Annotate only that outgoing copy; no native profile, integer level, action or player field is rewritten.
     */
    public static CompoundTag annotateProjectedSnapshot(ServerPlayer viewer, CompoundTag snapshot) {
        if (viewer == null || snapshot == null || viewer.getServer() == null
                || !viewer.getServer().isSameThread() || !snapshot.contains("view", Tag.TAG_COMPOUND)) return snapshot;
        CompoundTag view = snapshot.getCompound("view");
        switch (snapshot.getString("tab")) {
            case "hunter_profile" -> {
                if (view.getBoolean("found")) annotateRow(viewer.getServer(), view);
            }
            case "my_guild", "hunters" -> annotateRows(viewer.getServer(), view, "hunters");
            case "recruitment" -> annotateRows(viewer.getServer(), view, "rows");
            default -> { }
        }
        return snapshot;
    }

    private static void annotateRows(MinecraftServer server, CompoundTag view, String key) {
        var rows = view.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(rows.size(), MAX_ROWS); i++) annotateRow(server, rows.getCompound(i));
    }

    private static void annotateRow(MinecraftServer server, CompoundTag row) {
        if (row.getBoolean("player") || !row.contains("key", Tag.TAG_STRING)
                || !row.contains("rank", Tag.TAG_STRING) || !row.contains("class", Tag.TAG_STRING)
                || !row.contains("level", Tag.TAG_INT)) return;
        String raw = row.getString("key");
        if (raw.length() != 36) return;
        final UUID id;
        try { id = UUID.fromString(raw); }
        catch (IllegalArgumentException invalid) { return; }
        if (!raw.equals(id.toString())) return;
        row.remove(NpcHubProgressionText.LABEL_KEY);
        row.remove(NpcHubProgressionText.SHORT_KEY);
        String label = NativeSocietyPresentationBridge.publicProgressionLabel(server, id);
        String shortLabel = NpcHubProgressionText.shortLabel(label);
        if (shortLabel.isEmpty()) return;
        row.putString(NpcHubProgressionText.LABEL_KEY, label);
        row.putString(NpcHubProgressionText.SHORT_KEY, shortLabel);
    }
}
