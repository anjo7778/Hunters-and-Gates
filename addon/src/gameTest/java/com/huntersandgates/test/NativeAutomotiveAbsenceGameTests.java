package com.huntersandgates.test;

import com.huntersandgates.transport.service.NativeVehicleAcquisition;
import com.huntersandgates.transport.vehicle.RoadModelBinding;
import com.huntersandgates.transport.vehicle.RoadVehicleBackends;
import com.huntersandgates.transport.vehicle.RoadVehicleCatalog;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runs with no MTS runtime: missing optional classes must not break existing worlds. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeAutomotiveAbsenceGameTests {
    private NativeAutomotiveAbsenceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 100, batch = "huntersgates_automotive_absence")
    public static void missingMtsLeavesOriginalCustodyUnchangedAndDoesNotLoadItsClasses(GameTestHelper helper) {
        helper.assertTrue(!ModList.get().isLoaded("mts"), "This absence fixture must run without the engine");
        helper.assertTrue(NativeVehicleAcquisition.model(new ItemStack(Items.MINECART)) == null
                        && RoadVehicleCatalog.NATIVE.stream().allMatch(entry -> RoadVehicleBackends.forModel(entry.model()) == null),
                "Original-item admission and native catalog metadata stay safe when optional native classes are absent");
        String model = RoadModelBinding.mtsModelId("missing:test#variant");
        helper.assertTrue(RoadVehicleBackends.forModel(model) == null,
                "A saved MTS model never falls back to an available legacy provider");
        var cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null && RoadVehicleBackends.forEntity(cow) == null
                        && RoadVehicleBackends.INSTANCE.rootVehicle(cow) == null,
                "Ordinary native entities remain outside provider dispatch with MTS absent");
        var saved = new CompoundTag();
        var metadata = new CompoundTag();
        metadata.putString(RoadVehicleBackends.PROVIDER_TAG, "mts");
        metadata.putString(RoadVehicleBackends.MODEL_TAG, model);
        saved.put("NeoForgeData", metadata);
        saved.putString("native_cargo_sentinel", "preserve exact unavailable payload");
        var before = saved.copy();
        UUID identity = UUID.randomUUID();
        boolean refused = false;
        try {
            RoadVehicleBackends.INSTANCE.restoreForModel(helper.getLevel(), identity, model, saved,
                    Vec3.atBottomCenterOf(helper.absolutePos(net.minecraft.core.BlockPos.ZERO)), false);
        } catch (IllegalArgumentException expected) {
            refused = true;
        }
        helper.assertTrue(refused && saved.equals(before) && helper.getLevel().getEntity(identity) == null,
                "Unavailable provider refuses restoration before native creation and preserves original escrow");
        helper.succeed();
    }
}
