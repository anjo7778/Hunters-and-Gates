package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/** Cell guards around the native camp writer; native planning and restoration remain authoritative. */
public final class NativeCampProtection {
    private static final ThreadLocal<ServerLevel> CAMP_REWARD = new ThreadLocal<>();

    private NativeCampProtection() {}

    public static boolean protectedProperty(ServerLevel level, BlockPos position) {
        // Inventory protection remains available with the expansion alone. Do not
        // resolve the optional Society authority when that runtime is absent.
        if (!ModList.get().isLoaded("hunter_society")) return false;
        var plan = InfrastructureServer.planFor(level).orElse(null);
        if (plan == null) return false;
        var facility = plan.at(position.getX(), position.getY(), position.getZ()).orElse(null);
        if (facility == null) return false;
        var state = CityLifeService.state(level.getServer());
        if (state == null || !state.infrastructureFingerprint().equals(plan.fingerprint())) return true;
        // A quarantined or not yet registered planned property cannot prove that
        // its cells are public. No replacement ownership record is created here.
        var property = state.property(facility.id());
        return property == null || property.owner().kind() != CityLifeState.OwnerKind.PUBLIC
                || property.renter() != null;
    }

    /** Called only for a loaded native candidate; its original terrain rules still apply. */
    public static boolean mayPlace(ServerLevel level, BlockPos position) {
        return !protectedProperty(level, position) && level.getBlockEntity(position) == null;
    }

    /** Reject before native Clearable.tryClear, not after its inventory has been erased. */
    public static boolean mayRestore(ServerLevel level, BlockPos position, BlockState placed) {
        if (protectedProperty(level, position) || !level.getBlockState(position).equals(placed)) return false;
        BlockEntity blockEntity = level.getBlockEntity(position);
        // The pinned native layout's only block entity is a campfire. Preserve
        // other block entities conservatively, including unknown inventories.
        return blockEntity == null || blockEntity instanceof CampfireBlockEntity campfire
                && campfire.getItems().stream().allMatch(ItemStack::isEmpty);
    }

    public static <T> T duringCampReward(ServerLevel level, Supplier<T> operation) {
        ServerLevel previous = CAMP_REWARD.get();
        CAMP_REWARD.set(level);
        try {
            return operation.get();
        } finally {
            if (previous == null) CAMP_REWARD.remove(); else CAMP_REWARD.set(previous);
        }
    }

    public static boolean maySelectRewardCell(ServerLevel level, BlockPos position) {
        return CAMP_REWARD.get() != level || mayPlace(level, position);
    }
}
