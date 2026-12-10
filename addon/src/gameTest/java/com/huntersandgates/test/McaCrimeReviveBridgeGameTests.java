package com.huntersandgates.test;

import com.huntersandgates.integration.revive.McaCrimeReviveBridge;
import com.huntersandgates.integration.revive.McaCrimeRevivePins;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native API component tests; not proof of lethal-damage, rescue, or save/reopen gameplay. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class McaCrimeReviveBridgeGameTests {
    private McaCrimeReviveBridgeGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void archiveGateRejectsSameVersionChangedBytes(GameTestHelper helper) throws Exception {
        helper.assertTrue(!McaCrimeRevivePins.reviewed("unknown", "0.7.9", null), "Unknown integration fails closed");
        for (String id : McaCrimeRevivePins.IDS) {
            if (!ModList.get().isLoaded(id)) {
                helper.assertTrue(!McaCrimeRevivePins.reviewed(id, "", null), "Absent archive cannot enable transformation");
                continue;
            }
            String version = ModList.get().getModContainerById(id).orElseThrow().getModInfo().getVersion().toString();
            var original = ModList.get().getModFileById(id).getFile().getFilePath();
            helper.assertTrue(McaCrimeRevivePins.reviewed(id, version, original), "The loaded native archive matches the exact pin");
            helper.assertTrue(!McaCrimeRevivePins.reviewed(id, "unreviewed", original), "Matching bytes with a different version stay inactive");
            var directory = Files.createTempDirectory("hg-revive-pin-control-");
            var changed = directory.resolve(original.getFileName());
            try {
                byte[] bytes = Files.readAllBytes(original);
                bytes[bytes.length - 1] ^= 1;
                Files.write(changed, bytes);
                helper.assertTrue(!McaCrimeRevivePins.reviewed(id, version, changed),
                        "Same filename, size and version with changed bytes cannot enable the mixin");
            } finally {
                Files.deleteIfExists(changed);
                Files.deleteIfExists(directory);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void optionalReviveReadPreservesUntouchedNativePlayer(GameTestHelper helper) throws Exception {
        try (var fixture = TestHunters.unawakened(helper)) {
            var player = fixture.player;
            Snapshot before = snapshot(fixture, null);
            if (!providersPresent()) {
                helper.assertTrue(!McaCrimeReviveBridge.available(), "An absent provider is not reported as available");
                helper.assertTrue(McaCrimeReviveBridge.readExistingDowned(player).isEmpty(),
                        "Absent providers preserve the original adapter result without loading their classes");
                helper.assertTrue(snapshot(fixture, null).equals(before), "Absent-provider lookup does not mutate native player state");
            } else {
                helper.assertTrue(McaCrimeReviveBridge.available(), "The bridge binds both exact reviewed archives and the native read API");
                AttachmentType<?> type = bleedingType();
                helper.assertTrue(!player.hasData(type), "A new unregistered survival fixture has no native bleeding attachment");
                for (int repeat = 0; repeat < 8; repeat++) {
                    helper.assertTrue(McaCrimeReviveBridge.readExistingDowned(player).orElseThrow().equals(false),
                            "An unattached player is not downed");
                    helper.assertTrue(!(Boolean) crimeReader().invoke(null, player),
                            "The real optional adapter wrapper reads the same unattached state");
                }
                helper.assertTrue(!player.hasData(type), "Repeated bridge and native-wrapper reads create no attachment");
                helper.assertTrue(snapshot(fixture, null).equals(before), "Read-only detection changes no health, inventory, resources or rank");
            }
            helper.assertTrue(McaCrimeReviveBridge.readExistingDowned(null).isEmpty(), "Null entities preserve upstream behavior");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void crimeDownedQueryUsesActualNativeBleedingWithoutChangingIt(GameTestHelper helper) throws Exception {
        if (!providersPresent()) {
            helper.assertTrue(!McaCrimeReviveBridge.available(), "Optional baseline truthfully has no revive bridge");
            helper.succeed();
            return;
        }
        helper.assertTrue(McaCrimeReviveBridge.available(), "Both exact reviewed provider archives bind");
        Class<?> crimeConfig = Class.forName("dev.otectus.mcacrime.McaCrimeConfig");
        Object common = crimeConfig.getField("COMMON").get(null);
        Object adapters = common.getClass().getField("optionalAdaptersEnabled").get(common);
        helper.assertTrue(Boolean.TRUE.equals(adapters.getClass().getMethod("get").invoke(adapters)),
                "The ordinary MCA Crime optional-adapter gate is enabled; the fixture does not override it");
        Class<?> revive = Class.forName("team.creative.playerrevive.server.PlayerReviveServer");
        Method nativeReader = revive.getMethod("isBleeding", Player.class);
        Method nativeAttach = revive.getMethod("getBleeding", Player.class);
        Method nativeStart = revive.getMethod("startBleeding", Player.class, DamageSource.class);
        Method nativeRevive = revive.getMethod("revive", Player.class);
        Class<?> crime = Class.forName("dev.otectus.mcacrime.compat.ReviveCompat");
        Object originalProbeStatus = crime.getMethod("status").invoke(null);
        try (var fixture = TestHunters.unawakened(helper)) {
            ServerPlayer player = fixture.player;
            Class<?> worldData = Class.forName("dev.otectus.mcacrime.state.world.CrimeWorldData");
            Object data = worldData.getMethod("get", MinecraftServer.class).invoke(null, player.server);
            // Only the real upstream API creates and transitions fixture state.
            Object bleeding = nativeAttach.invoke(null, player);
            assertReadOnlyState(helper, fixture, bleeding, nativeReader, false);
            assertNativeCaller(helper, fixture, bleeding, data, common, false);
            nativeStart.invoke(null, player, player.damageSources().generic());
            assertReadOnlyState(helper, fixture, bleeding, nativeReader, true);
            assertNativeCaller(helper, fixture, bleeding, data, common, true);

            nativeRevive.invoke(null, player);
            assertReadOnlyState(helper, fixture, bleeding, nativeReader, false);
            helper.assertTrue(crime.getMethod("status").invoke(null).equals(originalProbeStatus),
                    "The bridge does not suppress or rewrite the donor's probe diagnostics");
        }
        helper.succeed();
    }

    private static boolean providersPresent() {
        return ModList.get().isLoaded("mcacrime") && ModList.get().isLoaded("playerrevive");
    }

    private static Method crimeReader() throws ReflectiveOperationException {
        return Class.forName("dev.otectus.mcacrime.compat.ReviveCompat").getMethod("downed", LivingEntity.class);
    }

    private static AttachmentType<?> bleedingType() throws ReflectiveOperationException {
        return (AttachmentType<?>) ((Supplier<?>) Class.forName("team.creative.playerrevive.PlayerRevive")
                .getField("BLEEDING").get(null)).get();
    }

    private static void assertNativeCaller(GameTestHelper helper, TestHunters fixture, Object bleeding,
                                           Object data, Object common, boolean expected) throws Exception {
        var player = fixture.player;
        Object threshold = common.getClass().getField("lowHealthFraction").get(common);
        double fraction = ((Number) threshold.getClass().getMethod("get").invoke(threshold)).doubleValue();
        helper.assertTrue(player.getHealth() > player.getMaxHealth() * fraction,
                "Native API setup retains high health, so low-health fallback cannot mask broken downed detection");
        Method vulnerability = Class.forName("dev.otectus.mcacrime.restraint.RestraintService")
                .getMethod("vulnerability", LivingEntity.class, data.getClass());
        Snapshot beforePlayer = snapshot(fixture, bleeding);
        Method save = data.getClass().getMethod("save", CompoundTag.class, HolderLookup.Provider.class);
        CompoundTag beforeCrime = ((CompoundTag) save.invoke(data, new CompoundTag(), player.registryAccess())).copy();
        Object dirty = data.getClass().getMethod("isDirty").invoke(data);
        helper.assertTrue(data.getClass().getMethod("getCustody", UUID.class).invoke(data, player.getUUID()) == null
                        && data.getClass().getMethod("physicalRestraint", UUID.class).invoke(data, player.getUUID()) == null,
                "The native fixture has no custody or restraint records");
        Object context = vulnerability.invoke(null, player, data);
        helper.assertTrue(Boolean.valueOf(expected).equals(context.getClass().getMethod("lowHealth").invoke(context)),
                "The unchanged native restraint query receives actual downed state despite high health");
        helper.assertTrue(snapshot(fixture, bleeding).equals(beforePlayer), "The native caller leaves player and bleeding state unchanged");
        helper.assertTrue(beforeCrime.equals(save.invoke(data, new CompoundTag(), player.registryAccess()))
                        && dirty.equals(data.getClass().getMethod("isDirty").invoke(data)),
                "The native caller leaves actual CrimeWorldData and its dirty flag unchanged");
    }

    private static void assertReadOnlyState(GameTestHelper helper, TestHunters fixture, Object bleeding,
                                          Method nativeReader, boolean expected) throws Exception {
        helper.assertTrue(fixture.player.hasData(bleedingType()), "Only upstream fixture setup created the bleeding attachment");
        Snapshot before = snapshot(fixture, bleeding);
        for (int repeat = 0; repeat < 8; repeat++) {
            helper.assertTrue(Boolean.valueOf(expected).equals(nativeReader.invoke(null, fixture.player)),
                    "The real PlayerRevive API supplies the expected fixture state");
            helper.assertTrue(McaCrimeReviveBridge.readExistingDowned(fixture.player).orElseThrow() == expected,
                    "The bridge returns the actual existing provider value");
            helper.assertTrue(Boolean.valueOf(expected).equals(crimeReader().invoke(null, fixture.player)),
                    "The unchanged MCA Crime wrapper reaches the injected read adapter");
        }
        helper.assertTrue(snapshot(fixture, bleeding).equals(before),
                "Reads preserve native bleeding timers, helpers, health, inventory, effects and rank");
    }

    private record Snapshot(float health, float absorption, boolean alive, int level, int xp, float progress,
                            int food, float saturation, String rank, double hunterLevel, CompoundTag persistent,
                            ListTag inventory, String effects, BleedingSnapshot bleeding) {}

    private record BleedingSnapshot(CompoundTag persisted, Object downedTime, List<?> revivingPlayers,
                                    Object trackerClone) {}

    private static Snapshot snapshot(TestHunters fixture, Object bleeding) throws Exception {
        var p = fixture.player;
        BleedingSnapshot data = bleeding == null ? null : new BleedingSnapshot(
                ((CompoundTag) bleeding.getClass().getMethod("serializeNBT", HolderLookup.Provider.class)
                        .invoke(bleeding, p.registryAccess())).copy(),
                bleeding.getClass().getMethod("downedTime").invoke(bleeding),
                List.copyOf((List<?>) bleeding.getClass().getMethod("revivingPlayers").invoke(bleeding)),
                bleeding.getClass().getMethod("getTrackerClone").invoke(bleeding));
        return new Snapshot(p.getHealth(), p.getAbsorptionAmount(), p.isAlive(), p.experienceLevel,
                p.totalExperience, p.experienceProgress, p.getFoodData().getFoodLevel(), p.getFoodData().getSaturationLevel(),
                fixture.state().ranking, fixture.state().Level, p.getPersistentData().copy(),
                p.getInventory().save(new ListTag()).copy(), p.getActiveEffects().toString(), data);
    }
}
