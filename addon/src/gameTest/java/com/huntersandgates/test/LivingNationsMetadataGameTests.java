package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.LivingNationsCheckpoint;
import com.huntersandgates.worldgen.LivingNationsMetadataService;
import com.huntersandgates.worldgen.LivingNationsSavedData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Native compressed-NBT disk reopen, not a complete server restart.
 * All writes use an isolated temporary file, never the production metadata slot.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingNationsMetadataGameTests {
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void livingNationsNativeMetadataDiskRoundtrip(GameTestHelper helper) {
        var level = helper.getLevel();
        long seed = level.getSeed();
        var countries = CountryModel.generate(seed, CountryConfig.defaults());
        var fingerprint = CitySitePlan.of(seed, countries).fingerprint();
        var checkpoint = LivingNationsCheckpoint.capture(seed, countries, 3, List.of());
        var data = LivingNationsSavedData.create(checkpoint);
        Path file = null;
        try {
            file = Files.createTempFile("hg-living-nations-", ".dat");
            CompoundTag root = new CompoundTag();
            root.put("data", data.save(new CompoundTag(), level.registryAccess()));
            NbtIo.writeCompressed(root, file);
            var reopenedTag = NbtIo.readCompressed(file, NbtAccounter.create(32L * 1024 * 1024)).getCompound("data");
            var reopened = LivingNationsSavedData.load(reopenedTag, level.registryAccess());
            helper.assertTrue(reopened.envelopeHealthy(), "Native compressed file reopens with valid checksum");
            var restored = reopened.restore(seed, countries);
            helper.assertTrue(Arrays.equals(checkpoint.encode(), restored.encode()), "Exact checkpoint bytes survive native disk roundtrip");
            helper.assertTrue(restored.provinces().size() == 24 && restored.surveyed().isEmpty(),
                    "All province records are retained; unsurveyed districts remain unsurveyed");
            helper.assertTrue(fingerprint.equals(CitySitePlan.of(seed, countries).fingerprint()),
                    "Existing city geometry did not change");
            var broken = reopenedTag.copy();
            broken.putString("sha256", "0".repeat(64));
            root.put("data", broken);
            NbtIo.writeCompressed(root, file);
            var badTag = NbtIo.readCompressed(file, NbtAccounter.create(32L * 1024 * 1024)).getCompound("data");
            var bad = LivingNationsSavedData.load(badTag, level.registryAccess());
            helper.assertTrue(!bad.envelopeHealthy() && broken.equals(bad.save(new CompoundTag(), level.registryAccess())),
                    "Damaged native file is quarantined and preserved without reset");
        } catch (IOException io) {
            throw new IllegalStateException("Living Nations native disk fixture failed", io);
        } finally {
            if (file != null) {
                try { Files.deleteIfExists(file); }
                catch (IOException io) { throw new IllegalStateException("Could not remove test-owned file", io); }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void livingNationsReadOnlyStatusDoesNotActivateOrChangeCountryData(GameTestHelper helper) {
        var level = helper.getLevel().getServer().overworld();
        var root = level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        var path = root.resolve("data").resolve(LivingNationsSavedData.NAME + ".dat");
        var countryFactory = new net.minecraft.world.level.saveddata.SavedData.Factory<CountrySavedData>(
                CountrySavedData::unreadableFile, CountrySavedData::load, null);
        var country = level.getDataStorage().get(countryFactory, CountrySavedData.NAME);
        helper.assertTrue(country != null && country.healthy(), "Test world has actual country authority");
        var before = country.state().save();
        int loaded = level.getChunkSource().getLoadedChunksCount();
        helper.assertTrue(Files.notExists(path), "Default test world starts without Living Nations activation");
        var view = LivingNationsMetadataService.view(level);
        helper.assertTrue(view.checkpoint().isEmpty(), "Reading status does not enable metadata");
        helper.assertTrue(view.countries().equals(country.state().countries()), "Read uses actual country geography");
        helper.assertTrue(before.equals(country.state().save()), "Read does not change the country ledger");
        helper.assertTrue(Files.notExists(path), "Read creates no metadata file");
        helper.assertTrue(loaded == level.getChunkSource().getLoadedChunksCount(), "Read requests no new chunks");
        helper.succeed();
    }
}
