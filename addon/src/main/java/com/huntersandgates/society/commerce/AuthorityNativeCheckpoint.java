package com.huntersandgates.society.commerce;

import com.huntersandgates.mixin.AuthorityLevelStorageAccess;
import com.huntersandgates.mixin.AuthorityPlayerSaveAccess;
import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.mojang.logging.LogUtils;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;

/** Ordered native saves and exact readback, without assuming atomicity between distinct save owners. */
public final class AuthorityNativeCheckpoint {
    private AuthorityNativeCheckpoint() {}

    public static boolean player(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()
                || player.getServer().getPlayerList().getPlayer(player.getUUID()) != player || player.connection == null)
            return false;
        var server = player.getServer();
        try {
            var expected = player.saveWithoutId(new CompoundTag());
            ((AuthorityPlayerSaveAccess) (Object) server.getPlayerList()).huntersgates$saveAuthorityOwner(player);
            IOUtilities.waitUntilIOWorkerComplete();
            var path = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getStringUUID() + ".dat");
            if (!force(path) || !matchesPlayer(NbtIo.readCompressed(path, NbtAccounter.create(64L * 1024 * 1024)), expected))
                return false;
            if (server.isSingleplayerOwner(player.getGameProfile())) {
                var nativePlayer = server.getPlayerList().getSingleplayerData();
                if (!matchesPlayer(nativePlayer, expected)) return false;
                ((AuthorityLevelStorageAccess) (Object) server).huntersgates$authorityLevelStorage()
                        .saveDataTag(server.registryAccess(), server.getWorldData(), nativePlayer);
                IOUtilities.waitUntilIOWorkerComplete();
                var level = server.getWorldPath(LevelResource.ROOT).resolve("level.dat");
                if (!force(level)) return false;
                var data = NbtIo.readCompressed(level, NbtAccounter.create(128L * 1024 * 1024));
                if (data == null || !data.contains("Data", Tag.TAG_COMPOUND)
                        || !matchesPlayer(data.getCompound("Data").getCompound("Player"), expected)) return false;
            }
            return matchesPlayer(player.saveWithoutId(new CompoundTag()), expected);
        } catch (Exception | LinkageError failure) {
            if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
            LogUtils.getLogger().warn("Authority native player checkpoint denied: {}", failure.toString());
            return false;
        }
    }

    public static boolean commerce(MinecraftServer server, CommerceState state) {
        if (server == null || !server.isSameThread() || state == null) return false;
        try {
            var services = SocietyServices.state(server);
            if (services == null || services.commerce() != state) return false;
            var data = SocietyServices.nativeData(server);
            var storage = (WorkshopDataStorageAccessor) (Object) server.overworld().getDataStorage();
            var names = storage.huntersgates$cachedData().entrySet().stream()
                    .filter(entry -> entry.getValue() == data).map(java.util.Map.Entry::getKey).toList();
            if (names.size() != 1) return false;
            var path = storage.huntersgates$dataFile(names.getFirst()).toPath();
            var expected = state.toTag();
            data.setDirty(); data.save(path.toFile(), server.registryAccess());
            IOUtilities.waitUntilIOWorkerComplete();
            if (data.isDirty() || !force(path)) return false;
            var disk = NbtIo.readCompressed(path, NbtAccounter.create(768L * 1024 * 1024));
            boolean matches = WorkshopSaveCheckpoint.matchesCommerce(disk, expected) && expected.equals(state.toTag());
            if (!matches) data.setDirty();
            return matches;
        } catch (Exception | LinkageError failure) {
            if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
            SocietyServices.changed(server);
            LogUtils.getLogger().warn("Authority native Commerce checkpoint denied: {}", failure.toString());
            return false;
        }
    }

    static boolean matchesPlayer(CompoundTag actual, CompoundTag expected) {
        if (actual == null || expected == null || !actual.hasUUID("UUID") || !expected.hasUUID("UUID")
                || !actual.getUUID("UUID").equals(expected.getUUID("UUID"))
                || !actual.contains("Inventory", Tag.TAG_LIST) || !expected.contains("Inventory", Tag.TAG_LIST)
                || !actual.get("Inventory").equals(expected.get("Inventory"))) return false;
        var a = actual.getCompound("NeoForgeData"); var b = expected.getCompound("NeoForgeData");
        return a.contains(AuthorityFragmentCustody.PLAYER_RECEIPTS, Tag.TAG_COMPOUND)
                && b.contains(AuthorityFragmentCustody.PLAYER_RECEIPTS, Tag.TAG_COMPOUND)
                && a.get(AuthorityFragmentCustody.PLAYER_RECEIPTS).equals(b.get(AuthorityFragmentCustody.PLAYER_RECEIPTS));
    }

    private static boolean force(Path path) throws java.io.IOException {
        if (!Files.isRegularFile(path)) return false;
        try (var channel = FileChannel.open(path, StandardOpenOption.WRITE)) { channel.force(true); }
        return true;
    }
}
