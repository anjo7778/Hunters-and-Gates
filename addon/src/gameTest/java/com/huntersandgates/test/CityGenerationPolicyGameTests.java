package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.worldgen.CityGenerationDomains;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCitySavedData;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Checks explicit policy selection and preservation of existing worlds through native compressed NBT. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CityGenerationPolicyGameTests {
    private static final String BATCH = "huntersgates_city_generation_policy";
    private CityGenerationPolicyGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void compressedNewPolicyRestoresExactDomainsWithoutChangingTerrain(GameTestHelper helper) throws Exception {
        var fixture = fixture();
        var saved = WorldCitySavedData.createCoordinatedSurvey(fixture.plan(), fixture.terrain());
        var original = saved.save(new CompoundTag(), helper.getLevel().registryAccess());
        var restored = WorldCitySavedData.load(compressed(original), helper.getLevel().registryAccess());
        var terrain = restored.restoreSurvey(fixture.terrain().seed(), fixture.terrain().countries());
        helper.assertTrue(saved.isDirty() && restored.healthy() && restored.schema() == 3
                        && restored.usesCoordinatedGeneration() && !restored.isDirty(),
                "Only the explicit new checkpoint factory selects the coordinated native policy");
        helper.assertTrue(restored.restoreGenerationDomains(fixture.plan(), terrain)
                        .equals(CityGenerationDomains.create(fixture.plan(), fixture.terrain()))
                        && terrain.decisions().equals(fixture.terrain().decisions())
                        && original.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Native compressed storage preserves exact geometry, admission and dependency identity without sampling");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void loadingLegacyWorldsNeverSelectsTheNewGenerationPolicy(GameTestHelper helper) throws Exception {
        var fixture = fixture();
        for (var legacy : List.of(WorldCitySavedData.create(false, fixture.plan()), WorldCitySavedData.create(true, fixture.plan()),
                WorldCitySavedData.createSurvey(fixture.plan(), fixture.terrain()))) {
            var original = legacy.save(new CompoundTag(), helper.getLevel().registryAccess());
            var restored = WorldCitySavedData.load(compressed(original), helper.getLevel().registryAccess());
            helper.assertTrue(restored.healthy() && !restored.usesCoordinatedGeneration() && !restored.isDirty()
                            && original.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                    "Existing disabled, schema-1 and schema-2 worlds retain their original checkpoint and generation behavior");
            expectRejected(helper, () -> restored.restoreGenerationDomains(fixture.plan(), fixture.terrain()),
                    "Legacy terrain decisions cannot implicitly authorize native regeneration");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void unsupportedPolicyRecordsArePreservedAndWrongGeometryIsNeverPublished(GameTestHelper helper) throws Exception {
        var fixture = fixture();
        var valid = WorldCitySavedData.createCoordinatedSurvey(fixture.plan(), fixture.terrain())
                .save(new CompoundTag(), helper.getLevel().registryAccess());
        List<Consumer<CompoundTag>> corruptions = List.of(tag -> tag.putString("generation_policy", "future-policy"),
                tag -> tag.putInt("generation_policy", 1), tag -> tag.remove("generation_fingerprint"),
                tag -> tag.putString("generation_fingerprint", "wrong"), tag -> tag.putString("extra", "preserve me"));
        for (var corruption : corruptions) {
            var tag = valid.copy(); corruption.accept(tag);
            var restored = WorldCitySavedData.load(compressed(tag), helper.getLevel().registryAccess());
            helper.assertTrue(!restored.healthy() && !restored.enabled() && !restored.usesCoordinatedGeneration()
                            && !restored.isDirty() && tag.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                    "Unrecognized policy records deny new generation and retain their original types and values");
        }
        var stale = valid.copy(); stale.putString("generation_fingerprint", "f".repeat(64));
        var restored = WorldCitySavedData.load(compressed(stale), helper.getLevel().registryAccess());
        expectRejected(helper, () -> restored.restoreGenerationDomains(fixture.plan(), fixture.terrain()),
                "A syntactically valid identity must still match the reconstructed dependency geometry");
        helper.assertTrue(!restored.isDirty() && stale.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Rejecting a stale dependency identity cannot overwrite it with new geometry");
        helper.succeed();
    }

    private record Fixture(CitySitePlan plan, CityTerrainSurvey.Result terrain) {}
    private static Fixture fixture() {
        var countries = CountryModel.generate(17, new CountryConfig(1, 1024, 2));
        var terrain = CityTerrainSurvey.survey(17, countries, (x, z) -> new CityTerrainSurvey.Heights(65, 65));
        return new Fixture(CitySitePlan.of(17, terrain.countries()), terrain);
    }
    private static CompoundTag compressed(CompoundTag input) throws Exception {
        var bytes = new ByteArrayOutputStream(); NbtIo.writeCompressed(input, bytes);
        return NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
    }
    private static void expectRejected(GameTestHelper helper, Runnable action, String message) {
        boolean rejected = false;
        try { action.run(); } catch (IllegalArgumentException | IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, message);
    }
}
