package com.huntersandgates.citylife;

import com.huntersandgates.country.CountryServer;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;

/** Optional site maintenance after departure. No tick handler or interaction grant. */
public final class HotelDeparture {
    private HotelDeparture() {}

    /**
     * The installing owner must first approve both halves under current protection
     * rules. Pass that exact lower block, the departing identity and its deed version.
     * A failed attempt never grants the next tenancy. Recheck roomClear at commit.
     */
    public static boolean close(ServerLevel level, InstalledCounters sites, CityLifeState state, String id,
                                long cycle, UUID departing, long version, BlockPos approvedLower) {
        CountryServer.requireThread(level.getServer());
        if (approvedLower == null || departing == null || cycle < 0 || version < 0 || sites == null
                || !sites.vacatedDoor(level, id, state, approvedLower)) return false;
        var deed = state.property(id);
        if (deed.version() != version || !departing.equals(deed.renter()) || cycle < deed.rentalUntil()
                || deed.owner().kind() != CityLifeState.OwnerKind.PUBLIC || !deed.guests().isEmpty()
                || deed.mayEnter(departing, cycle)) return false;
        var block = level.getBlockState(approvedLower);
        if (!(block.getBlock() instanceof DoorBlock door)) return false;
        door.setOpen(null, level, block, approvedLower, false);
        return sites.roomClear(id, state);
    }
}
