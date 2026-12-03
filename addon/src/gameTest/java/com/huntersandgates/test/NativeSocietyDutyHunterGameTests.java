package com.huntersandgates.test;

import com.huntersandgates.immersion.DutyItemProjection;
import com.huntersandgates.immersion.NativeTaczDuty;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.DutyArmamentService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/** Controlled paid-lot boundary with a real loaded native Hunter. Native draw,
 * sheath and equipment ticks run unchanged outside the exact duty hand views.
 * Procurement and actual ammunition use are covered by separate native tests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDutyHunterGameTests {
    private static final String GUN_VIEW = "huntersgates:duty_armament_view";
    private static final String SUPPLY_VIEW = "huntersgates:duty_supply_view";

    @GameTest(template="empty", batch="huntersgates_native_duty_hunter", timeoutTicks=300)
    public static void nativeHunterDutyHandsSurviveDrawAndSheathUntilAuthorityEnds(GameTestHelper helper) throws Exception {
        if (!ModList.get().isLoaded("tacz")) {
            helper.assertTrue(!Boolean.getBoolean("huntersgates.requireTacz"),
                    "Explicit optional trial must load its actual dependency");
            helper.succeed();
            return;
        }
        helper.assertTrue(NativeTaczDuty.supplyReady(), "Actual native duty item and finite inventory APIs link");
        Fixture fixture = new Fixture(helper, nativePair(helper));
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.close(); }
        });
        helper.onEachTick(() -> {
            if (fixture.closed) return;
            try {
                if (fixture.tick()) {
                    fixture.close();
                    helper.succeed();
                }
            } catch (RuntimeException | Error failure) {
                fixture.close();
                throw failure;
            }
        });
    }

    private record NativePair(ItemStack gun, ItemStack supply) {}

    private static NativePair nativePair(GameTestHelper helper) throws Exception {
        var api = Class.forName("com.tacz.guns.api.TimelessAPI");
        var gunBuilder = Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
        var ammoBuilder = Class.forName("com.tacz.guns.api.item.builder.AmmoItemBuilder");
        var supplies = new ArrayList<ItemStack>();
        for (Object entry : (java.util.Set<?>) api.getMethod("getAllCommonAmmoIndex").invoke(null)) {
            if (!(entry instanceof Map.Entry<?, ?> row) || !(row.getKey() instanceof ResourceLocation id)) continue;
            Object builder = ammoBuilder.getMethod("create").invoke(null);
            ammoBuilder.getMethod("setId", ResourceLocation.class).invoke(builder, id);
            ItemStack item = (ItemStack) ammoBuilder.getMethod("build").invoke(builder);
            if (item.getMaxStackSize() >= 3 && NativeTaczDuty.supplyAccepted(item)) supplies.add(item.copyWithCount(3));
        }
        var ids = new ArrayList<ResourceLocation>();
        for (Object entry : (java.util.Set<?>) api.getMethod("getAllCommonGunIndex").invoke(null))
            if (entry instanceof Map.Entry<?, ?> row && row.getKey() instanceof ResourceLocation id) ids.add(id);
        ids.sort(Comparator.comparing(ResourceLocation::toString));
        for (var id : ids) {
            Object builder = gunBuilder.getMethod("create").invoke(null);
            gunBuilder.getMethod("setId", ResourceLocation.class).invoke(builder, id);
            // Already loaded finite fixture stock prevents unrelated reload timing
            // from obscuring the native hand-arbitration regression.
            gunBuilder.getMethod("setAmmoCount", int.class).invoke(builder, 1);
            gunBuilder.getMethod("setAmmoInBarrel", boolean.class).invoke(builder, true);
            ItemStack gun = (ItemStack) gunBuilder.getMethod("build").invoke(builder);
            if (!NativeTaczDuty.accepted(gun)) continue;
            for (ItemStack supply : supplies) if (NativeTaczDuty.compatibleSupply(gun, supply)) {
                gun.set(DataComponents.CUSTOM_NAME, Component.literal("Exact Hunter duty fixture gun"));
                supply.set(DataComponents.CUSTOM_NAME, Component.literal("Exact Hunter duty fixture supply"));
                return new NativePair(gun, supply);
            }
        }
        helper.fail("The actual optional registry must provide a compatible finite gun and supply pair");
        throw new IllegalStateException("No native duty pair");
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, CommerceState.Lot> fixtureLots(CommerceState state) throws Exception {
        var field = CommerceState.class.getDeclaredField("lots");
        field.setAccessible(true);
        return (Map<UUID, CommerceState.Lot>) field.get(state);
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final HunterSocietySavedData data;
        final SocietyServicesCarrier carrier;
        final SocietyServicesState previous;
        final Tag quarantine;
        final SocietyServicesState services;
        final SocietyHunterProfile profile;
        final TestHunters observer;
        final HunterEntity body;
        final CommerceState.Lot gunLot;
        final CommerceState.Lot supplyLot;
        final NativePair original;
        final ItemStack armor = new ItemStack(Items.IRON_HELMET);
        int stage;
        int observedTicks;
        int idleTicks;
        int combatTicks;
        boolean closed;

        Fixture(GameTestHelper helper, NativePair original) throws Exception {
            this.helper = helper;
            this.original = original;
            var level = helper.getLevel();
            var server = level.getServer();
            data = HunterSocietySavedData.get(server.overworld());
            carrier = (SocietyServicesCarrier) (Object) data;
            previous = carrier.hg$getServices();
            quarantine = carrier.hg$getQuarantinedServices();
            services = new SocietyServicesState();
            carrier.hg$setServices(services);
            carrier.hg$setQuarantinedServices(null);
            services.life().settings(false, true);
            long cycle = Math.max(0, data.getSimulationCycle());
            profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Native duty equipment fixture", "E", "Fighter");
            profile.level = 1; profile.potential = 50; profile.awakeningPower = 100; profile.powerCeiling = 500;
            profile.markIndependent(); HunterProgressionRules.recalculatePower(profile);
            profile.weaponLoadoutAssigned = true; profile.weaponStyle = "SWORD_SHIELD";
            profile.mainWeaponId = "minecraft:iron_sword"; profile.offWeaponId = "minecraft:shield";
            data.putHunterProfile(profile);
            services.life().enroll(profile.hunterId, LifeState.Career.POLICE_OFFICER, LifeState.Specialty.GENERAL,
                    "Public duty", false, 25, false, cycle, 0, 0);
            services.life().observe(profile.hunterId, cycle, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
            services.civic().observe(profile.hunterId, false, profile.name, 0, "E", CivicState.LicenseStatus.ACTIVE, cycle);
            // SLHS reconciliation retains an anchored presence only beside an
            // actual non-spectator level player. Its own materializer establishes
            // the anchor, group, native body identity and initial physical state.
            observer = TestHunters.unawakened(helper);
            observer.player.setGameMode(GameType.CREATIVE);
            observer.player.setNoGravity(true);
            BlockPos position = helper.absolutePos(new BlockPos(1, 8, 1));
            observer.player.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
            level.addNewPlayer(observer.player);
            var materialized = HunterPresenceManager.materializeNearPlayer(observer.player, profile);
            helper.assertTrue(materialized.success() && profile.presenceEntityId != null
                            && level.getEntity(profile.presenceEntityId) instanceof HunterEntity,
                    "The actual native presence owner materializes the fixture Hunter: " + materialized.message());
            body = (HunterEntity) level.getEntity(profile.presenceEntityId);
            body.setNoGravity(true); body.setInvulnerable(true);
            body.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            helper.assertTrue(profile.presenceAnchored && !profile.presenceAmbient
                            && level.players().contains(observer.player) && !observer.player.isSpectator(),
                    "The native anchored presence has an actual nearby observer in the level player list");
            body.setItemSlot(EquipmentSlot.HEAD, armor.copy());
            var owner = CommerceState.Owner.hunter(profile.hunterId);
            gunLot = new CommerceState.Lot(UUID.randomUUID(), owner, (CompoundTag) original.gun().save(level.registryAccess()),
                    "Controlled paid Hunter duty gun", cycle);
            gunLot.dutyArmament = true;
            supplyLot = new CommerceState.Lot(UUID.randomUUID(), owner, (CompoundTag) original.supply().save(level.registryAccess()),
                    "Controlled paid Hunter duty supply", cycle);
            supplyLot.dutyArmament = true; supplyLot.dutySupply = true;
            var lots = fixtureLots(services.commerce());
            lots.put(gunLot.id, gunLot); lots.put(supplyLot.id, supplyLot);
            resetNativeHands();
        }

        boolean projected() {
            return DutyItemProjection.matches(body.getMainHandItem(), gunLot.id)
                    && DutyItemProjection.matches(body.getOffhandItem(), supplyLot.id);
        }

        boolean tick() {
            helper.assertTrue(body.isAlive() && !body.isRemoved() && !body.isNoAi()
                            && helper.getLevel().getEntity(body.getUUID()) == body
                            && body.getUUID().equals(profile.presenceEntityId) && profile.presenceAnchored
                            && helper.getLevel().players().contains(observer.player)
                            && body.distanceToSqr(observer.player) <= 160 * 160,
                    "A live native Hunter with active AI remains authoritative and observed throughout the duty test"
                            + "; stage=" + stage + " bodyTicks=" + body.tickCount + " alive=" + body.isAlive()
                            + " removed=" + body.isRemoved() + " removalReason=" + body.getRemovalReason()
                            + " noAi=" + body.isNoAi() + " loaded=" + (helper.getLevel().getEntity(body.getUUID()) == body)
                            + " presenceMatches=" + body.getUUID().equals(profile.presenceEntityId)
                            + " anchored=" + profile.presenceAnchored + " observerLoaded=" + helper.getLevel().players().contains(observer.player)
                            + " observerDistance=" + body.distanceToSqr(observer.player));
            DutyArmamentService.tick(body);
            if (stage == 0 || stage >= 3) {
                if (!projected()) return false;
                assertViews("Actual duty ticks project both original warehouse lots");
                if (stage == 0) { stage = 1; observedTicks = 0; }
                else if (stage == 3) {
                    profile.presenceEntityId = UUID.randomUUID();
                    HunterEquipmentManager.triggerCombat(body);
                    assertNativeFallback("A stale body cannot retain or rewrite the current owner's duty stock");
                    profile.presenceEntityId = body.getUUID();
                    resetNativeHands(); stage = 4; return false;
                } else if (stage == 4) {
                    var owner = gunLot.owner;
                    var transferred = CommerceState.Owner.hunter(UUID.randomUUID());
                    gunLot.owner = transferred;
                    HunterEquipmentManager.triggerCombat(body);
                    assertNativeFallback("A transferred lot cannot remain projected on its former owner's body");
                    helper.assertTrue(gunLot.owner.equals(transferred), "Native fallback preserves the new recorded lot owner");
                    gunLot.owner = owner;
                    resetNativeHands(); stage = 5; return false;
                } else {
                    HunterEquipmentManager.setRaidReady(body, profile);
                    assertNativeFallback("The actual native raid-ready drawer takes precedence over public duty");
                    com.mojang.logging.LogUtils.getLogger().info(
                            "HG_NATIVE_DUTY_HUNTER idleEquipmentTicks={} combatEquipmentTicks={} exactGun=true exactSupply=true roleRevocation=true staleBody=true transferredLot=true raidPriority=true armorUnchanged=true",
                            idleTicks, combatTicks);
                    return true;
                }
            }
            if (stage == 1) {
                body.setTarget(null);
                body.getPersistentData().remove(HunterEquipmentManager.TAG_COMBAT_UNTIL);
                HunterEquipmentManager.tickEntity(body);
                assertViews("Actual native idle sheath preserves only the authorized gun and finite supply views");
                idleTicks++;
                if (++observedTicks == 8) { stage = 2; observedTicks = 0; }
            } else if (stage == 2) {
                HunterEquipmentManager.triggerCombat(body);
                HunterEquipmentManager.tickEntity(body);
                assertViews("Actual native combat draw cannot replace either exact duty view");
                combatTicks++;
                if (++observedTicks == 8) {
                    services.civic().conceal(profile.hunterId, true);
                    HunterEquipmentManager.triggerCombat(body);
                    assertNativeFallback("Loss of public duty eligibility releases stock and allows the native loadout");
                    services.civic().conceal(profile.hunterId, false);
                    resetNativeHands(); stage = 3;
                }
            }
            return false;
        }

        void assertViews(String reason) {
            helper.assertTrue(projected() && NativeTaczDuty.nativeInventoryOwnsView(body, body.getOffhandItem())
                            && ItemStack.matches(original.gun(), DutyItemProjection.detach(body.getMainHandItem(), gunLot.id))
                            && ItemStack.matches(original.supply(), DutyItemProjection.detach(body.getOffhandItem(), supplyLot.id))
                            && ItemStack.matches(armor, body.getItemBySlot(EquipmentSlot.HEAD)), reason);
            assertEscrow();
        }

        void assertNativeFallback(String reason) {
            helper.assertTrue(!body.getPersistentData().hasUUID(GUN_VIEW) && !body.getPersistentData().hasUUID(SUPPLY_VIEW)
                            && body.getMainHandItem().is(Items.IRON_SWORD) && body.getOffhandItem().is(Items.SHIELD)
                            && !DutyItemProjection.marked(body.getMainHandItem()) && !DutyItemProjection.marked(body.getOffhandItem())
                            && ItemStack.matches(armor, body.getItemBySlot(EquipmentSlot.HEAD)), reason);
            assertEscrow();
        }

        void assertEscrow() {
            helper.assertTrue(gunLot.status == CommerceState.LotStatus.STORED && supplyLot.status == CommerceState.LotStatus.STORED
                            && ItemStack.matches(original.gun(), ItemStack.parseOptional(helper.getLevel().registryAccess(), gunLot.stack))
                            && ItemStack.matches(original.supply(), ItemStack.parseOptional(helper.getLevel().registryAccess(), supplyLot.stack)),
                    "Native hand arbitration preserves each sole original stored item, count and components");
        }

        void resetNativeHands() {
            body.getPersistentData().remove(HunterEquipmentManager.TAG_RAID_READY);
            body.getPersistentData().remove(HunterEquipmentManager.TAG_COMBAT_UNTIL);
            HunterEquipmentManager.clearHands(body);
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            DutyArmamentService.release(body);
            body.discard();
            observer.close();
            data.allHunterProfiles().remove(profile);
            carrier.hg$setServices(previous);
            carrier.hg$setQuarantinedServices(quarantine);
            data.setDirty();
        }
    }
}
