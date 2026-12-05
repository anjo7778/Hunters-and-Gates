package com.huntersandgates.dungeon.suppression;

import com.huntersandgates.country.CountryServer;
import java.nio.file.Files;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** Original overworld SavedData owns the optional policy; inspecting never adopts it. */
public final class SuppressionGateSettings {
    public record Status(boolean adopted, boolean healthy, long revision, boolean enabled, String message) {}
    private static final SavedData.Factory<SuppressionGateSavedData> FACTORY = new SavedData.Factory<>(
            SuppressionGateSavedData::unreadable, SuppressionGateSavedData::load, null);
    private SuppressionGateSettings() {}
    private static SuppressionGateSavedData read(MinecraftServer server) {
        CountryServer.requireThread(server);
        var saved = server.overworld().getDataStorage().get(FACTORY, SuppressionGateSavedData.NAME);
        if (saved == null && !Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data")
                .resolve(SuppressionGateSavedData.NAME + ".dat"))) return SuppressionGateSavedData.unreadable();
        return saved;
    }
    public static Status status(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null)
            return new Status(false, false, 0, false, "Original server context is unavailable.");
        var saved = read(server);
        if (saved == null) return new Status(false, true, 0, false, "Suppression Gates have not been adopted; new Ashglass admission is disabled.");
        if (!saved.healthy(server.overworld().getSeed())) return new Status(true, false, 0, false,
                "Suppression policy is unreadable, unsupported or belongs to another world; original bytes are preserved and new entry is unavailable.");
        var policy = saved.policy();
        return new Status(true, true, policy.revision(), policy.enabled(), policy.enabled()
                ? "New Ashglass selection and admission are enabled; original native entry rules still apply."
                : "New Ashglass selection and admission are paused. Existing native rooms keep their rules until actual exit or original cleanup.");
    }
    public static boolean canEdit(CommandSourceStack source) {
        if (source == null || source.getServer() == null) return false;
        if (source.getServer().isDedicatedServer()) return source.hasPermission(4);
        return source.getEntity() instanceof ServerPlayer player && CountryServer.canEdit(player)
                && source.getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }
    public static Status change(CommandSourceStack source, boolean enabled) {
        if (!canEdit(source)) throw new IllegalArgumentException("Only the actual world owner or a level-four dedicated operator can change suppression Gate policy.");
        var server = source.getServer(); CountryServer.requireThread(server); var saved = read(server);
        if (saved == null) {
            if (!enabled) return status(server);
            saved = SuppressionGateSavedData.adopt(server.overworld().getSeed());
            server.overworld().getDataStorage().set(SuppressionGateSavedData.NAME, saved);
        } else {
            if (!saved.healthy(server.overworld().getSeed())) return status(server);
            saved.change(saved.policy(), enabled);
        }
        return status(server);
    }
}
