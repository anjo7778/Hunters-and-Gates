package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.immersion.DutyItemProjection;
import com.huntersandgates.immersion.NativeTaczDuty;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.DutyArmamentService;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Controlled post-procurement fixture for the actual native inventory and
 * authoritative commerce capture/retirement path. No market purchase,
 * native reload, physical duty, or whole-server restart is simulated as passed.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDutyStockGameTests {
    private static final String VIEW = "huntersgates:duty_supply_view";


    // Native tests run in their own named module. Access only the two fixture
    // mutations through reflection so production and tests never share a package.
    @SuppressWarnings("unchecked")
    private static Map<UUID, Lot> fixtureLots(CommerceState state) {
        try {
            var field = CommerceState.class.getDeclaredField("lots");
            field.setAccessible(true);
            return (Map<UUID, Lot>) field.get(state);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native duty stock fixture access failed", error);
        }
    }

    private static void fixtureChanged(CommerceState state) {
        try {
            var method = CommerceState.class.getDeclaredMethod("changed");
            method.setAccessible(true);
            method.invoke(state);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native duty stock fixture cleanup failed", error);
        }
    }

    @GameTest(template="empty", batch="huntersgates_manhwa_immersion", timeoutTicks=80)
    public static void nativeDutyStockReconcilesRetiresAndSerializes(GameTestHelper helper) throws Exception {
        if (!ModList.get().isLoaded("tacz")) {
            helper.assertTrue(!Boolean.getBoolean("huntersgates.requireTacz"),
                    "Explicit optional trial must load its actual dependency");
            helper.succeed();
            return;
        }
        helper.assertTrue(NativeTaczDuty.supplyReady(), "Native optional supply ABI links");
        var api = Class.forName("com.tacz.guns.api.TimelessAPI");
        var builder = Class.forName("com.tacz.guns.api.item.builder.AmmoItemBuilder");
        var indexes = (java.util.Set<?>) api.getMethod("getAllCommonAmmoIndex").invoke(null);
        ItemStack original = ItemStack.EMPTY;
        for (Object entry : indexes) {
            if (!(entry instanceof java.util.Map.Entry<?,?> row)
                    || !(row.getKey() instanceof ResourceLocation id)) continue;
            Object b = builder.getMethod("create").invoke(null);
            builder.getMethod("setId", ResourceLocation.class).invoke(b, id);
            ItemStack candidate = (ItemStack) builder.getMethod("build").invoke(b);
            if (candidate.getMaxStackSize() >= 3 && NativeTaczDuty.supplyAccepted(candidate)) {
                original = candidate.copyWithCount(3);
                break;
            }
        }
        helper.assertTrue(!original.isEmpty(), "Actual registered supply stack exists");
        var level = helper.getLevel();
        var server = level.getServer();
        var services = SocietyServices.state(server);
        helper.assertTrue(services != null, "Real native Society commerce carrier is available");
        var state = services.commerce();
        var body = EntityType.VILLAGER.create(level);
        helper.assertTrue(body != null, "Actual native civilian body can be created");
        UUID lotId = UUID.randomUUID();
        var owner = Owner.civilian(body.getUUID());
        var lot = new Lot(lotId, owner, (CompoundTag) original.save(level.registryAccess()),
                "Controlled native duty supply fixture", 0);
        lot.dutyArmament = true;
        lot.dutySupply = true;
        helper.assertTrue(state.lots().size() < MAX_LOTS, "Fixture must not overflow commerce capacity");
        fixtureLots(state).put(lotId, lot);
        try {
            // Seed only a previously purchased lot and its temporary view;
            // the real production capture/release implementation owns reconciliation.
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
            body.getPersistentData().putUUID(VIEW, lotId);
            body.setItemSlot(EquipmentSlot.OFFHAND, DutyItemProjection.attach(original, lotId));
            var unrelated = new ItemStack(Items.PAPER, 1);
            body.setItemSlot(EquipmentSlot.MAINHAND, unrelated.copy());
            var inventory = body.getCapability(Capabilities.ItemHandler.ENTITY, null);
            helper.assertTrue(inventory != null && NativeTaczDuty.nativeInventoryOwnsView(body, body.getOffhandItem()),
                    "Actual native entity inventory exposes the exact paid view");
            int slot = -1;
            for (int i = 0; i < inventory.getSlots(); i++) {
                if (ItemStack.matches(inventory.getStackInSlot(i), body.getOffhandItem())) {
                    slot = i; break;
                }
            }
            helper.assertTrue(slot >= 0, "Actual inventory identifies the view slot");
            helper.assertTrue(inventory.extractItem(slot, 1, false).getCount() == 1,
                    "Native inventory extraction reduces the controlled finite stock");
            DutyArmamentService.release(body);
            var remaining = ItemStack.parseOptional(level.registryAccess(), lot.stack);
            helper.assertTrue(lot.status == LotStatus.STORED && remaining.getCount() == 2
                    && ItemStack.isSameItemSameComponents(original, remaining)
                    && !DutyItemProjection.marked(remaining),
                    "Production release reconciles exactly two remaining units to the original owner");
            helper.assertTrue(body.getOffhandItem().isEmpty() && !body.getPersistentData().hasUUID(VIEW)
                    && ItemStack.matches(body.getMainHandItem(), unrelated),
                    "Retirement clears only the temporary view and preserves unrelated equipment");

            var restored = CommerceState.fromTag(state.toTag()).lot(lotId);
            helper.assertTrue(restored != null && restored.owner.equals(owner)
                    && restored.dutySupply && restored.dutyArmament
                    && ItemStack.matches(ItemStack.parseOptional(level.registryAccess(), restored.stack), remaining),
                    "Commerce serialization retains owner, exact components and reduced count");

            var foreignBody = EntityType.VILLAGER.create(level);
            helper.assertTrue(foreignBody != null, "A distinct native civilian body can be created");
            foreignBody.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
            foreignBody.getPersistentData().putUUID(VIEW, lotId);
            foreignBody.setItemSlot(EquipmentSlot.OFFHAND, DutyItemProjection.attach(original, lotId));
            DutyArmamentService.release(foreignBody);
            helper.assertTrue(foreignBody.getOffhandItem().isEmpty()
                    && !foreignBody.getPersistentData().hasUUID(VIEW)
                    && lot.owner.equals(owner) && lot.status == LotStatus.STORED
                    && ItemStack.matches(ItemStack.parseOptional(level.registryAccess(), lot.stack), remaining),
                    "Another body's stale view cannot claim ownership or overwrite the reduced stock");
            foreignBody.discard();

            // A stale body save must never overwrite the authoritative smaller lot.
            body.getPersistentData().putUUID(VIEW, lotId);
            body.setItemSlot(EquipmentSlot.OFFHAND, DutyItemProjection.attach(original, lotId));
            DutyArmamentService.discardStaleView(body);
            helper.assertTrue(body.getOffhandItem().isEmpty()
                    && ItemStack.matches(ItemStack.parseOptional(level.registryAccess(), lot.stack), remaining),
                    "Stale three-unit body view cannot resurrect the already consumed unit");

            // Re-admit only the exact remaining amount and exhaust it through native inventory.
            body.getPersistentData().putUUID(VIEW, lotId);
            body.setItemSlot(EquipmentSlot.OFFHAND, DutyItemProjection.attach(remaining, lotId));
            helper.assertTrue(inventory.extractItem(slot, 2, false).getCount() == 2,
                    "The remaining two units can be consumed exactly once");
            DutyArmamentService.release(body);
            helper.assertTrue(lot.status == LotStatus.CLAIMED && lot.stack.isEmpty()
                    && body.getOffhandItem().isEmpty()
                    && inventory.extractItem(slot, 1, false).isEmpty(),
                    "Exhaustion retires the ledger lot; there is no replacement stock");
            var exhausted = CommerceState.fromTag(state.toTag()).lot(lotId);
            helper.assertTrue(exhausted != null && exhausted.status == LotStatus.CLAIMED
                    && exhausted.stack.isEmpty() && exhausted.owner.equals(owner),
                    "Exhausted lot remains retired across commerce serialization");

            // A foreign/unmarked replacement is not owned by a stale projection marker.
            body.getPersistentData().putUUID(VIEW, lotId);
            body.setItemSlot(EquipmentSlot.OFFHAND, unrelated.copy());
            DutyArmamentService.discardStaleView(body);
            helper.assertTrue(ItemStack.matches(body.getOffhandItem(), unrelated)
                    && !body.getPersistentData().hasUUID(VIEW),
                    "Stale marker cleanup never erases unrelated offhand equipment");
        } finally {
            DutyArmamentService.discardStaleView(body);
            fixtureLots(state).remove(lotId);
            fixtureChanged(state);
            SocietyServices.changed(server);
            body.discard();
        }
        helper.succeed();
    }
}
