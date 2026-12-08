package com.huntersandgates.test;

import com.huntersandgates.currency.CreditsLedger;
import com.huntersandgates.currency.WorldCreditsSavedData;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.economy.FoodEconomy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual owner loaders and native disk saves, isolated from the running world's money and stock. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class IntegrationEconomyCheckpointGameTests {
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeCurrencyRecoveryCannotSelectAReplacementAuthority(GameTestHelper helper) throws IOException {
        Path directory = Files.createTempDirectory("hg-credits-checkpoint-");
        try {
            var registries = helper.getLevel().registryAccess();
            helper.assertTrue(WorldCreditsSavedData.readExisting(storage(directory, registries), directory) == null,
                    "Only established absence allows the existing fresh-world currency selection path");
            var owner = UUID.randomUUID();
            for (var backend : CreditsLedger.Backend.values()) {
                Path backendDirectory = Files.createDirectory(directory.resolve(backend.id()));
                var saved = new WorldCreditsSavedData(backend);
                if (backend == CreditsLedger.Backend.BUILTIN)
                    helper.assertTrue(saved.ledger().add(owner, 123), "The original built-in wallet contains real retained money");
                if (backend != CreditsLedger.Backend.LEGACY)
                    helper.assertTrue(saved.ledger().record(new CreditsLedger.Receipt("guild_disband:" + UUID.randomUUID(),
                            owner, 9, "Retained native treasury", false)), "The original Credits owner retains an unpaid claim");
                var expected = saved.save(new CompoundTag(), registries);
                var writer = storage(backendDirectory, registries);
                writer.set(WorldCreditsSavedData.NAME, saved); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
                var loaded = WorldCreditsSavedData.readExisting(storage(backendDirectory, registries), backendDirectory);
                helper.assertTrue(loaded != null && loaded.healthy() && !loaded.isDirty()
                                && loaded.ledger().backend() == backend && expected.equals(loaded.save(new CompoundTag(), registries)),
                        "Native reload preserves each selected currency, wallet and receipt without choosing another backend");
                unreadableCopiesStayIntact(helper, backendDirectory, registries, WorldCreditsSavedData.NAME,
                        WorldCreditsSavedData::readExisting, WorldCreditsSavedData::healthy);
            }
        } finally { clean(directory); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeFoodRecoveryCannotReseedOrEnableTheEconomy(GameTestHelper helper) throws IOException {
        Path directory = Files.createTempDirectory("hg-food-checkpoint-");
        try {
            var registries = helper.getLevel().registryAccess();
            helper.assertTrue(FoodSavedData.readExisting(storage(directory, registries), directory) == null
                            && !new FoodSavedData().settings().enabled(),
                    "Established absence retains the existing disabled fresh-world food default");
            var saved = new FoodSavedData();
            saved.settings(new FoodSettings(true, FoodSettings.Hunger.NORMAL));
            var position = new FoodEconomy.Position("minecraft:overworld", 0, 64, 0);
            var customer = UUID.randomUUID();
            saved.economy().addCitizen(customer, "Recorded customer", FoodEconomy.CitizenKind.PLAYER, position, 73);
            saved.economy().addBusiness("market", FoodEconomy.BusinessKind.SUPERMARKET, "Recorded market", position, 250, 128, 0);
            helper.assertTrue(saved.economy().importStock("market", "minecraft:bread", 7), "The original food owner contains finite native stock");
            var expected = saved.economy().toJson();
            var writer = storage(directory, registries);
            writer.set(FoodSavedData.NAME, saved); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            var loaded = FoodSavedData.readExisting(storage(directory, registries), directory);
            helper.assertTrue(loaded != null && loaded.healthy() && !loaded.isDirty() && loaded.settings().equals(saved.settings())
                            && expected.equals(loaded.economy().toJson()),
                    "Actual native reload preserves the complete stock, customer wallet and saved opt-in settings");
            unreadableCopiesStayIntact(helper, directory, registries, FoodSavedData.NAME,
                    FoodSavedData::readExisting, FoodSavedData::healthy);
            var blocked = FoodSavedData.readExisting(storage(directory, registries), directory);
            boolean refused = false;
            try { blocked.settings(new FoodSettings(true, FoodSettings.Hunger.RELAXED)); }
            catch (IllegalStateException expectedFailure) { refused = true; }
            helper.assertTrue(refused, "Unreadable food cannot accept a fresh enable or settings request");
        } finally { clean(directory); }
        helper.succeed();
    }

    private static <T extends SavedData> void unreadableCopiesStayIntact(GameTestHelper helper, Path directory,
            HolderLookup.Provider registries, String name, BiFunction<DimensionDataStorage, Path, T> read,
            Predicate<T> healthy) throws IOException {
        Path primary = directory.resolve(name + ".dat"), recovery = directory.resolve(name + ".dat_old");
        // A successful native read queues NeoForge's asynchronous temporary-file
        // cleanup. Let that real scan finish before renaming the primary file;
        // otherwise its directory walk can fail and poison subsequent native saves.
        IOUtilities.waitUntilIOWorkerComplete();
        Files.move(primary, recovery);
        byte[] original = Files.readAllBytes(recovery), corrupt = new byte[]{0x13, 0x37, 0x42};
        for (int mode = 0; mode < 2; mode++) {
            if (mode == 1) Files.write(primary, corrupt);
            var reader = storage(directory, registries);
            var blocked = read.apply(reader, directory);
            helper.assertTrue(blocked != null && !healthy.test(blocked) && !blocked.isDirty()
                            && blocked == read.apply(reader, directory),
                    "Recovery-only and unreadable primaries publish one clean read-only owner, never a fresh economy");
            reader.save(); IOUtilities.waitUntilIOWorkerComplete();
            blocked.setDirty();
            boolean refused = false;
            try { reader.save(); }
            catch (IllegalStateException expected) { refused = true; }
            IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(refused, "Even a forced dirty native save cannot serialize an unreadable owner's replacement");
            helper.assertTrue(Arrays.equals(original, Files.readAllBytes(recovery))
                            && (mode == 0 ? !Files.exists(primary) : Arrays.equals(corrupt, Files.readAllBytes(primary))),
                    "Normal and forced native saves preserve every original recovery and unreadable primary byte");
        }
    }

    private static DimensionDataStorage storage(Path directory, HolderLookup.Provider registries) {
        return new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
    }
    private static void clean(Path directory) throws IOException {
        IOUtilities.waitUntilIOWorkerComplete();
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }
}
