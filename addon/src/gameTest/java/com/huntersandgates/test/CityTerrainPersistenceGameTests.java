package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.CityTerrainSurvey.Decision;
import com.huntersandgates.worldgen.CityTerrainSurvey.Heights;
import com.huntersandgates.worldgen.CityTerrainSurvey.Outcome;
import com.huntersandgates.worldgen.WorldCitySavedData;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native compressed checkpoints; no optional mod or live-world state mutation is needed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CityTerrainPersistenceGameTests {
    private static final String BATCH = "huntersgates_city_terrain_persistence";
    private static final long SEED = 971;
    private static final CountryConfig CONFIG = new CountryConfig(1, 8192, 2);

    private CityTerrainPersistenceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void compressedSurveyRetainsMovedReadyAndRejectedSitesWithoutResampling(GameTestHelper helper) throws Exception {
        Fixture fixture = fixture();
        helper.assertTrue(fixture.terrain().decisions().get(0).outcome() == Outcome.RELOCATED
                        && fixture.terrain().decisions().get(1).outcome() == Outcome.UNSUITABLE
                        && fixture.terrain().decisions().get(2).outcome() == Outcome.READY,
                "The persistence fixture must exercise all supported admission outcomes");
        var countries = new CountryState(SEED, CONFIG);
        helper.assertTrue(countries.applyInitialCitySites(fixture.terrain().countries()),
                "The staged survey moves the capital once before saving the country ledger");
        var countryTag = new CountrySavedData(countries).save(new CompoundTag(), helper.getLevel().registryAccess());
        var restoredCountries = CountrySavedData.load(compressed(countryTag), helper.getLevel().registryAccess());
        var checkpoint = WorldCitySavedData.createSurvey(fixture.plan(), fixture.terrain());
        helper.assertTrue(checkpoint.isDirty(), "New terrain decisions enter the normal SavedData save lifecycle");
        CompoundTag original = encode(helper, checkpoint);
        int samplesBefore = fixture.calls().get();
        var restored = WorldCitySavedData.load(compressed(original), helper.getLevel().registryAccess());
        var decisions = restored.restoreSurvey(SEED, restoredCountries.state().countries());
        helper.assertTrue(restored.healthy() && restored.enabled() && restored.hasTerrainSurvey()
                        && restored.schema() == 2 && restored.matches(fixture.plan()) && !restored.isDirty(),
                "Native compressed NBT restores the enabled schema-2 checkpoint without marking it edited");
        helper.assertTrue(decisions.decisions().equals(fixture.terrain().decisions())
                        && decisions.countries().equals(fixture.terrain().countries())
                        && decisions.fingerprint().equals(fixture.terrain().fingerprint())
                        && decisions.admitted(0, 0) && !decisions.admitted(0, 1) && decisions.admitted(0, 2),
                "Reload preserves exact selected geometry and the rejected regional site cannot regain physical admission");
        helper.assertTrue(fixture.calls().get() == samplesBefore && !fixture.samplingAllowed().get()
                        && original.equals(encode(helper, restored)) && countryTag.equals(
                        restoredCountries.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Restoration reads only saved decisions; the sealed sampler is never called and both ledgers round-trip exactly");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void compressedUnsupportedSurveyRetainsIdentitiesAndNeverAdmitsFallbackSites(GameTestHelper helper) throws Exception {
        var countries = CountryModel.generate(SEED, CONFIG);
        var terrain = CityTerrainSurvey.unsupported(SEED, countries);
        var plan = CitySitePlan.of(SEED, countries);
        CompoundTag original = encode(helper, WorldCitySavedData.createSurvey(plan, terrain));
        var saved = WorldCitySavedData.load(compressed(original), helper.getLevel().registryAccess());
        var restored = saved.restoreSurvey(SEED, countries);
        helper.assertTrue(saved.healthy() && saved.enabled() && saved.hasTerrainSurvey() && saved.matches(plan),
                "Unsupported terrain is a durable opted-in checkpoint, rather than an unreadable or missing decision");
        helper.assertTrue(restored.admittedSiteCount() == 0 && restored.sampledCoordinates() == 0
                        && restored.countries().equals(countries) && restored.decisions().equals(terrain.decisions())
                        && restored.decisions().stream().allMatch(d -> d.outcome() == Outcome.UNSUPPORTED
                        && d.samples().isEmpty() && d.candidateIndex() == -1 && !d.admitted()),
                "Every logical identity survives while all physical sites remain denied with zero fabricated samples");
        helper.assertTrue(!saved.isDirty() && original.equals(encode(helper, saved)),
                "Loading an unsupported checkpoint cannot turn it into a legacy all-site marker");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void malformedTerrainNbtIsQuarantinedWithExactOriginalTypesAndValues(GameTestHelper helper) throws Exception {
        Fixture fixture = fixture();
        CompoundTag valid = encode(helper, WorldCitySavedData.createSurvey(fixture.plan(), fixture.terrain()));
        List<Mutation> mutations = List.of(
                new Mutation("missing decisions", tag -> tag.remove("terrain_decisions")),
                new Mutation("empty decisions", tag -> tag.put("terrain_decisions", new ListTag())),
                new Mutation("wrong decision-list type", tag -> tag.putString("terrain_decisions", "retain this string")),
                new Mutation("missing first identity", tag -> entries(tag).remove(0)),
                new Mutation("missing middle identity", tag -> entries(tag).remove(1)),
                new Mutation("duplicate identity", tag -> entries(tag).getCompound(1).putInt("city", 0)),
                new Mutation("wrong identity type", tag -> entries(tag).getCompound(0).putLong("country", 0)),
                new Mutation("missing identity field", tag -> entries(tag).getCompound(0).remove("city")),
                new Mutation("unknown outcome", tag -> entries(tag).getCompound(0).putString("outcome", "FUTURE_OUTCOME")),
                new Mutation("impossible accounting", tag -> entries(tag).getCompound(0).putInt("sampled_coordinates", Integer.MAX_VALUE)),
                new Mutation("wrong sample-list type", tag -> entries(tag).getCompound(0).putString("samples", "not a list")),
                new Mutation("inverted height pair", tag -> points(tag).getCompound(0).putInt("floor", 66)),
                new Mutation("duplicate sample", tag -> points(tag).set(0, points(tag).get(1).copy())),
                new Mutation("excess samples", tag -> points(tag).add(points(tag).get(0).copy())),
                new Mutation("missing policy", tag -> tag.remove("terrain_policy")),
                new Mutation("wrong seed type", tag -> tag.putInt("terrain_seed", (int) SEED)),
                new Mutation("changed valid-length digest", tag -> tag.putString("terrain_fingerprint", "0".repeat(64))),
                new Mutation("malformed geometry digest", tag -> tag.putString("geometry", "z".repeat(64)))
        );
        for (Mutation mutation : mutations) {
            CompoundTag malformed = valid.copy(); mutation.edit().accept(malformed);
            assertQuarantine(helper, malformed, fixture.plan(), mutation.label());
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void structurallyValidDigestsCannotHideMissingSitesOrIncorrectTopologyAccounting(GameTestHelper helper) throws Exception {
        Fixture fixture = fixture();
        CompoundTag valid = encode(helper, WorldCitySavedData.createSurvey(fixture.plan(), fixture.terrain()));
        var fewer = new ArrayList<>(fixture.terrain().decisions()); fewer.removeLast();
        CompoundTag incomplete = valid.copy(); entries(incomplete).remove(entries(incomplete).size() - 1);
        incomplete.putString("terrain_fingerprint", CityTerrainSurvey.fingerprint(SEED, fewer));
        var missingSite = WorldCitySavedData.load(compressed(incomplete), helper.getLevel().registryAccess());
        helper.assertTrue(missingSite.healthy() && missingSite.matches(fixture.plan()),
                "A contiguous prefix with a matching digest requires country binding to detect its missing last site");
        expectRejected(helper, () -> missingSite.restoreSurvey(SEED, fixture.terrain().countries()),
                "A valid digest cannot excuse a missing logical identity during restoration");

        Decision moved = fixture.terrain().decisions().getFirst();
        var undercount = new Decision(moved.countryId(), moved.cityId(), moved.originX(), moved.originZ(),
                moved.selectedX(), moved.selectedZ(), moved.radius(), moved.candidateIndex(), moved.sampledCoordinates() - 1,
                moved.outcome(), moved.reason(), moved.samples());
        var wrongCounts = new ArrayList<>(fixture.terrain().decisions()); wrongCounts.set(0, undercount);
        CompoundTag inconsistent = valid.copy();
        entries(inconsistent).getCompound(0).putInt("sampled_coordinates", undercount.sampledCoordinates());
        inconsistent.putString("terrain_fingerprint", CityTerrainSurvey.fingerprint(SEED, wrongCounts));
        var wrongTopology = WorldCitySavedData.load(compressed(inconsistent), helper.getLevel().registryAccess());
        helper.assertTrue(wrongTopology.healthy(), "Only exact country topology can validate this otherwise well-formed count");
        expectRejected(helper, () -> wrongTopology.restoreSurvey(SEED, fixture.terrain().countries()),
                "Restoration reconstructs bounded candidate accounting and rejects a one-coordinate undercount");
        expectRejected(helper, () -> wrongTopology.restoreSurvey(SEED + 1, fixture.terrain().countries()),
                "A terrain decision list is bound to its saved world seed");
        helper.assertTrue(!missingSite.isDirty() && !wrongTopology.isDirty()
                        && incomplete.equals(encode(helper, missingSite)) && inconsistent.equals(encode(helper, wrongTopology)),
                "Failed country binding preserves both original checkpoints without rebinding or resampling them");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void splitCountryAndCitySavesFailClosedInBothDirections(GameTestHelper helper) throws Exception {
        Fixture fixture = fixture();
        var oldState = new CountryState(SEED, CONFIG);
        CompoundTag oldCountryTag = new CountrySavedData(oldState).save(new CompoundTag(), helper.getLevel().registryAccess());
        var newState = new CountryState(SEED, CONFIG); newState.applyInitialCitySites(fixture.terrain().countries());
        CompoundTag newCountryTag = new CountrySavedData(newState).save(new CompoundTag(), helper.getLevel().registryAccess());
        var oldCountries = CountrySavedData.load(compressed(oldCountryTag), helper.getLevel().registryAccess());
        var newCountries = CountrySavedData.load(compressed(newCountryTag), helper.getLevel().registryAccess());
        var oldPlan = CitySitePlan.of(SEED, oldCountries.state().countries());
        var oldSurvey = CityTerrainSurvey.survey(SEED, oldCountries.state().countries(), (x, z) -> new Heights(65, 65));
        CompoundTag oldCityTag = encode(helper, WorldCitySavedData.createSurvey(oldPlan, oldSurvey));
        CompoundTag newCityTag = encode(helper, WorldCitySavedData.createSurvey(fixture.plan(), fixture.terrain()));
        var oldCities = WorldCitySavedData.load(compressed(oldCityTag), helper.getLevel().registryAccess());
        var newCities = WorldCitySavedData.load(compressed(newCityTag), helper.getLevel().registryAccess());
        helper.assertTrue(!newCities.matches(oldPlan) && !oldCities.matches(fixture.plan()),
                "Neither half of a split two-file save authorizes the other ledger's physical geometry");
        expectRejected(helper, () -> newCities.restoreSurvey(SEED, oldCountries.state().countries()),
                "New relocated decisions cannot be applied to the old logical country geometry");
        expectRejected(helper, () -> oldCities.restoreSurvey(SEED, newCountries.state().countries()),
                "Old original-site decisions cannot be applied to the relocated country geometry");
        CompoundTag mixedIdentity = newCityTag.copy(); mixedIdentity.putString("geometry", oldPlan.fingerprint());
        var mixed = WorldCitySavedData.load(compressed(mixedIdentity), helper.getLevel().registryAccess());
        helper.assertTrue(mixed.healthy() && mixed.matches(oldPlan),
                "A syntactically valid geometry field still requires exact decision-to-country binding");
        expectRejected(helper, () -> mixed.restoreSurvey(SEED, oldCountries.state().countries()),
                "Changing only the geometry digest cannot make relocated decisions fit the old ledger");
        expectRejected(helper, () -> mixed.restoreSurvey(SEED, newCountries.state().countries()),
                "Matching decision coordinates cannot bypass a different saved geometry fingerprint");
        helper.assertTrue(oldCityTag.equals(encode(helper, oldCities)) && newCityTag.equals(encode(helper, newCities))
                        && mixedIdentity.equals(encode(helper, mixed))
                        && oldCountryTag.equals(oldCountries.save(new CompoundTag(), helper.getLevel().registryAccess()))
                        && newCountryTag.equals(newCountries.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Split-save detection leaves both native compressed ledgers recoverable and unchanged");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void initialCountryBatchValidatesEverythingBeforeOneAtomicChange(GameTestHelper helper) {
        var countries = new CountryState(113, new CountryConfig(2, 8192, 1));
        var before = countries.save();
        var proposed = new ArrayList<>(countries.countries());
        City capital = proposed.getFirst().cities().getFirst();
        proposed.set(0, proposed.getFirst().withSite(new City(capital.id(), capital.name(), capital.x() + 16,
                capital.z(), capital.radius(), capital.capital())));
        Country second = proposed.get(1);
        proposed.set(1, second.edited("Identity changed", second.cities().getFirst().name(), second.policy()));
        expectRejected(helper, () -> countries.applyInitialCitySites(proposed),
                "A later invalid identity must reject an otherwise valid earlier country relocation");
        helper.assertTrue(before.equals(countries.save()) && countries.revision() == 0 && countries.changes() == 0,
                "Validation cannot partially apply the first country's proposed move");
        proposed.set(1, second);
        helper.assertTrue(countries.validateInitialCitySites(proposed).equals(proposed) && before.equals(countries.save()),
                "Validating a complete proposal is read-only");
        helper.assertTrue(countries.applyInitialCitySites(proposed) && countries.revision() == 1 && countries.changes() == 1
                        && countries.countries().equals(proposed),
                "A complete initial proposal applies as one revision and one change");
        var after = countries.save();
        expectRejected(helper, () -> countries.applyInitialCitySites(proposed),
                "Already changed geography cannot run initial placement a second time");
        helper.assertTrue(after.equals(countries.save()), "Rejected repeat application leaves the committed batch unchanged");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void legacySchemaOneRetainsItsExistingActivationWithoutIntroducingASurvey(GameTestHelper helper) throws Exception {
        Fixture fixture = fixture();
        for (boolean enabled : new boolean[]{true, false}) {
            CompoundTag original = encode(helper, WorldCitySavedData.create(enabled, fixture.plan()));
            var saved = WorldCitySavedData.load(compressed(original), helper.getLevel().registryAccess());
            helper.assertTrue(saved.healthy() && saved.schema() == 1 && saved.enabled() == enabled
                            && saved.matches(fixture.plan()) == enabled && !saved.hasTerrainSurvey()
                            && saved.terrainFingerprint().isEmpty() && !saved.isDirty(),
                    "Legacy enabled and disabled worlds keep their old activation and never gain inferred terrain decisions");
            expectRejected(helper, () -> saved.restoreSurvey(SEED, fixture.terrain().countries()),
                    "A legacy checkpoint cannot be silently converted to a new survey during reload");
            helper.assertTrue(original.equals(encode(helper, saved)),
                    "The legacy checkpoint saves back with its exact schema-1 representation");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void unknownFieldsFutureVersionsAndMixedLegacyDataArePreservedUnderQuarantine(GameTestHelper helper) throws Exception {
        Fixture fixture = fixture();
        CompoundTag valid = encode(helper, WorldCitySavedData.createSurvey(fixture.plan(), fixture.terrain()));
        var payload = new CompoundTag(); payload.putString("note", "opaque future state");
        payload.putLongArray("future_ids", new long[]{Long.MIN_VALUE, 17, Long.MAX_VALUE});
        payload.putByteArray("future_bytes", new byte[]{0, -1, 63, 127}); payload.putDouble("future_value", .125);
        var futureSchema = valid.copy(); futureSchema.putInt("schema", 99); futureSchema.put("future_payload", payload.copy());
        assertQuarantine(helper, futureSchema, fixture.plan(), "future schema and typed opaque payload");
        var futurePolicy = valid.copy(); futurePolicy.putInt("terrain_policy", CityTerrainSurvey.POLICY_VERSION + 1);
        futurePolicy.put("future_payload", payload.copy());
        assertQuarantine(helper, futurePolicy, fixture.plan(), "future terrain policy");
        var unknownRoot = valid.copy(); unknownRoot.put("future_payload", payload.copy());
        assertQuarantine(helper, unknownRoot, fixture.plan(), "unknown schema-2 root field");
        var unknownDecision = valid.copy(); entries(unknownDecision).getCompound(0).put("future_payload", payload.copy());
        assertQuarantine(helper, unknownDecision, fixture.plan(), "unknown decision field");
        var unknownSample = valid.copy(); points(unknownSample).getCompound(0).put("future_payload", payload.copy());
        assertQuarantine(helper, unknownSample, fixture.plan(), "unknown sample field");
        var mixedLegacy = valid.copy(); mixedLegacy.putInt("schema", 1);
        assertQuarantine(helper, mixedLegacy, fixture.plan(), "schema-1 activation carrying schema-2 terrain decisions");
        var unknownLegacy = encode(helper, WorldCitySavedData.create(true, fixture.plan()));
        unknownLegacy.put("future_payload", payload.copy());
        assertQuarantine(helper, unknownLegacy, fixture.plan(), "unknown legacy field");
        helper.succeed();
    }

    private record Fixture(List<Country> original, CityTerrainSurvey.Result terrain, CitySitePlan plan,
                           AtomicInteger calls, AtomicBoolean samplingAllowed) {}

    /** Synthetic admission inputs isolate persistence; native-noise calibration has separate tests. */
    private static Fixture fixture() {
        var countries = CountryModel.generate(SEED, CONFIG);
        City capital = countries.getFirst().cities().getFirst(), wetRegion = countries.getFirst().cities().get(1);
        AtomicInteger calls = new AtomicInteger(); AtomicBoolean samplingAllowed = new AtomicBoolean(true);
        var terrain = CityTerrainSurvey.survey(SEED, countries, (x, z) -> {
            if (!samplingAllowed.get()) throw new AssertionError("Checkpoint restoration tried to resample terrain");
            calls.incrementAndGet();
            boolean wet = x == capital.x() - capital.radius() && z == capital.z() - capital.radius()
                    || Math.abs((long) x - wetRegion.x()) <= wetRegion.radius() * 2L
                    && Math.abs((long) z - wetRegion.z()) <= wetRegion.radius() * 2L;
            return wet ? new Heights(60, 65) : new Heights(65, 65);
        });
        samplingAllowed.set(false);
        return new Fixture(countries, terrain, CitySitePlan.of(SEED, terrain.countries()), calls, samplingAllowed);
    }

    private record Mutation(String label, Consumer<CompoundTag> edit) {}
    private static ListTag entries(CompoundTag tag) { return tag.getList("terrain_decisions", Tag.TAG_COMPOUND); }
    private static ListTag points(CompoundTag tag) { return entries(tag).getCompound(0).getList("samples", Tag.TAG_COMPOUND); }
    private static CompoundTag encode(GameTestHelper helper, WorldCitySavedData saved) {
        return saved.save(new CompoundTag(), helper.getLevel().registryAccess());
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
    private static void assertQuarantine(GameTestHelper helper, CompoundTag input, CitySitePlan plan, String label) throws Exception {
        CompoundTag expected = input.copy();
        CompoundTag decoded = compressed(input);
        var saved = WorldCitySavedData.load(decoded, helper.getLevel().registryAccess());
        decoded.putString("changed_after_load", "must not affect the preserved record");
        CompoundTag first = encode(helper, saved);
        helper.assertTrue(!saved.healthy() && !saved.enabled() && !saved.hasTerrainSurvey() && !saved.matches(plan)
                        && !saved.isDirty() && expected.equals(first),
                label + ": unsupported content is preserved exactly while denying generation");
        first.putString("changed_after_save", "must not affect the preserved record");
        if (first.contains("future_payload", Tag.TAG_COMPOUND)) first.getCompound("future_payload").putString("note", "mutated");
        helper.assertTrue(expected.equals(encode(helper, saved)),
                label + ": input and output tags cannot mutate the quarantined copy");
    }
}
