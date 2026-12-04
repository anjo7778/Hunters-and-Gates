package com.huntersandgates.story.quest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Recovery is always available, even when a quest ledger is unreadable. Unknown return records stay intact. */
final class QuestReturn {
    private QuestReturn() {}
    static boolean journal(ServerPlayer player) {
        if (player.hasData(CampaignQuestService.RETURN) || player.level().dimension().equals(CampaignQuestService.DIMENSION)
                || player.isPassenger() || !safe(player.serverLevel(), player, player.position())) return false;
        var saved = new CompoundTag(); saved.putInt("schema", 1); saved.putUUID("owner", player.getUUID());
        saved.putString("dimension", player.level().dimension().location().toString());
        saved.putDouble("x", player.getX()); saved.putDouble("y", player.getY()); saved.putDouble("z", player.getZ());
        saved.putFloat("yaw", player.getYRot()); saved.putFloat("pitch", player.getXRot());
        player.setData(CampaignQuestService.RETURN, saved); return true;
    }
    static boolean pending(ServerPlayer player) { return player.hasData(CampaignQuestService.RETURN); }
    static boolean recover(ServerPlayer player) {
        if (player.getServer() == null || !player.getServer().isSameThread() || !player.isAlive()) return false;
        boolean present = pending(player);
        CompoundTag saved = present ? player.getData(CampaignQuestService.RETURN) : null;
        boolean valid = valid(saved, player);
        if (!player.level().dimension().equals(CampaignQuestService.DIMENSION)) {
            if (valid) player.removeData(CampaignQuestService.RETURN);
            return !present || valid; // Preserve malformed/future records, including after a native respawn.
        }
        ServerLevel destination = null; Vec3 position = null; float yaw = 0, pitch = 0;
        if (valid) {
            try {
                var key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(saved.getString("dimension")));
                destination = player.server.getLevel(key);
                var at = new Vec3(saved.getDouble("x"), saved.getDouble("y"), saved.getDouble("z"));
                if (destination != null && !key.equals(CampaignQuestService.DIMENSION) && safe(destination, player, at)) {
                    position = at; yaw = saved.getFloat("yaw"); pitch = saved.getFloat("pitch");
                }
            } catch (RuntimeException ignored) { position = null; }
        }
        if (position == null) {
            destination = player.server.overworld(); var spawn = destination.getSharedSpawnPos();
            for (int dy = 0; dy <= 12 && position == null; dy++) for (int dx = -3; dx <= 3 && position == null; dx++)
                for (int dz = -3; dz <= 3 && position == null; dz++) {
                    var at = new Vec3(spawn.getX() + dx + .5, spawn.getY() + dy, spawn.getZ() + dz + .5);
                    if (safe(destination, player, at)) position = at;
                }
        }
        if (position == null) return false;
        player.stopRiding(); player.teleportTo(destination, position.x, position.y, position.z, yaw, pitch);
        if (player.level() != destination) return false;
        player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        if (valid) player.removeData(CampaignQuestService.RETURN);
        return true;
    }
    static boolean valid(CompoundTag tag, ServerPlayer player) {
        return tag != null && tag.getAllKeys().equals(java.util.Set.of("schema", "owner", "dimension", "x", "y", "z", "yaw", "pitch"))
                && tag.contains("schema", Tag.TAG_INT) && tag.getInt("schema") == 1 && tag.hasUUID("owner") && tag.getUUID("owner").equals(player.getUUID())
                && tag.contains("dimension", Tag.TAG_STRING) && tag.contains("x", Tag.TAG_DOUBLE) && tag.contains("y", Tag.TAG_DOUBLE)
                && tag.contains("z", Tag.TAG_DOUBLE) && tag.contains("yaw", Tag.TAG_FLOAT) && tag.contains("pitch", Tag.TAG_FLOAT)
                && Float.isFinite(tag.getFloat("yaw")) && Float.isFinite(tag.getFloat("pitch"));
    }
    static boolean safe(ServerLevel level, ServerPlayer player, Vec3 at) {
        if (!Double.isFinite(at.lengthSqr()) || Math.abs(at.x) > 29_999_000 || Math.abs(at.z) > 29_999_000
                || at.y < level.getMinBuildHeight() + 1 || at.y > level.getMaxBuildHeight() - 3) return false;
        var feet = BlockPos.containing(at);
        if (!level.getWorldBorder().isWithinBounds(feet)) return false;
        level.getChunkAt(feet);
        var box = player.getBoundingBox().move(at.subtract(player.position()));
        return level.noCollision(player, box) && !level.containsAnyLiquid(box)
                && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP);
    }
}
