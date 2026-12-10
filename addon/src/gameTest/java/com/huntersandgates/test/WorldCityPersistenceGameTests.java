package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.WorldCitySavedData;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Common checkpoint contracts; these also run without Lost Cities or Hunter Society. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class WorldCityPersistenceGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void compressedCheckpointRetainsActivationAndExactGeometry(GameTestHelper helper) throws Exception {
        CitySitePlan plan = plan();
        for (boolean enabled : new boolean[]{true, false}) {
            var saved = WorldCitySavedData.create(enabled, plan);
            helper.assertTrue(saved.isDirty(), "A new activation decision must enter the normal saved-data lifecycle");
            CompoundTag original = saved.save(new CompoundTag(), helper.getLevel().registryAccess());
            var bytes = new ByteArrayOutputStream(); NbtIo.writeCompressed(original, bytes);
            CompoundTag decoded = NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
            var restored = WorldCitySavedData.load(decoded, helper.getLevel().registryAccess());
            helper.assertTrue(restored.healthy() && !restored.isDirty() && restored.enabled() == enabled,
                    "Real compressed NBT retains the exact enabled or disabled decision without making an edit");
            helper.assertTrue(restored.matches(plan) == enabled
                            && restored.fingerprint().equals(enabled ? plan.fingerprint() : "")
                            && original.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                    "Only an enabled checkpoint with the original geometry authorizes generation after reload");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void publicEditsKeepBindingButChangedGeographyCannotReuseActivation(GameTestHelper helper) {
        long seed = 971;
        CountryState countries = new CountryState(seed, new CountryConfig(4, 4096, 3));
        CitySitePlan originalPlan = CitySitePlan.of(seed, countries.countries());
        CompoundTag original = WorldCitySavedData.create(true, originalPlan).save(new CompoundTag(), helper.getLevel().registryAccess());
        var saved = WorldCitySavedData.load(original, helper.getLevel().registryAccess());
        for (Country country : countries.countries()) countries.edit(country.id(), "Renamed " + country.id(),
                "New capital " + country.id(), new Policy(BorderPolicy.RESIDENTS, false, false));
        var reordered = new ArrayList<>(countries.countries()); Collections.reverse(reordered);
        CitySitePlan renamed = CitySitePlan.of(seed, reordered);
        helper.assertTrue(saved.matches(renamed) && originalPlan.sites().equals(renamed.sites()),
                "Public names, laws and record iteration order cannot reroll approved physical city geometry");
        City capital = countries.country(0).cities().getFirst();
        countries.relocateSite(0, new City(0, capital.name(), capital.x() + 16, capital.z(), capital.radius(), true));
        CitySitePlan relocated = CitySitePlan.of(seed, countries.countries());
        CitySitePlan anotherWorld = CitySitePlan.of(seed + 1, reordered);
        helper.assertTrue(!saved.matches(relocated) && !saved.matches(anotherWorld),
                "An old enabled marker grants no permission for a relocated footprint or another world seed");
        helper.assertTrue(saved.matches(originalPlan) && !saved.isDirty()
                        && original.equals(saved.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "A geometry mismatch must leave the original checkpoint intact instead of silently rebinding it");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void futureAndMalformedCityCheckpointsArePreservedWithoutEnablingGeneration(GameTestHelper helper) {
        CompoundTag valid = WorldCitySavedData.create(true, plan()).save(new CompoundTag(), helper.getLevel().registryAccess());
        var future = valid.copy(); future.putInt("schema", 2);
        var futurePayload = new CompoundTag(); futurePayload.putString("unknown_geometry", "retain exactly");
        future.put("future_payload", futurePayload); assertQuarantine(helper, future);
        var missingSchema = valid.copy(); missingSchema.remove("schema"); assertQuarantine(helper, missingSchema);
        var wrongSchemaType = valid.copy(); wrongSchemaType.putLong("schema", 1); assertQuarantine(helper, wrongSchemaType);
        var missingEnabled = valid.copy(); missingEnabled.remove("enabled"); assertQuarantine(helper, missingEnabled);
        var wrongEnabledType = valid.copy(); wrongEnabledType.putInt("enabled", 1); assertQuarantine(helper, wrongEnabledType);
        var nonBoolean = valid.copy(); nonBoolean.putByte("enabled", (byte) 2); assertQuarantine(helper, nonBoolean);
        var missingGeometry = valid.copy(); missingGeometry.remove("geometry"); assertQuarantine(helper, missingGeometry);
        var wrongGeometryType = valid.copy(); wrongGeometryType.putInt("geometry", 1); assertQuarantine(helper, wrongGeometryType);
        var malformedHash = valid.copy(); malformedHash.putString("geometry", "z".repeat(64)); assertQuarantine(helper, malformedHash);
        var shortHash = valid.copy(); shortHash.putString("geometry", "a".repeat(63)); assertQuarantine(helper, shortHash);
        var emptyEnabled = valid.copy(); emptyEnabled.putString("geometry", ""); assertQuarantine(helper, emptyEnabled);
        var disabledWithGeometry = valid.copy(); disabledWithGeometry.putBoolean("enabled", false); assertQuarantine(helper, disabledWithGeometry);
        assertQuarantine(helper, new CompoundTag());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unreadableCityFileCannotBeReplacedByADefaultCheckpoint(GameTestHelper helper) {
        var unreadable = WorldCitySavedData.unreadableFile(); boolean refused = false;
        try { unreadable.save(new CompoundTag(), helper.getLevel().registryAccess()); }
        catch (IllegalStateException expected) { refused = true; }
        helper.assertTrue(refused && !unreadable.healthy() && !unreadable.enabled()
                        && !unreadable.matches(plan()) && !unreadable.isDirty(),
                "An unreadable compressed file cannot enable cities or be overwritten with a new default decision");
        helper.succeed();
    }

    private static void assertQuarantine(GameTestHelper helper, CompoundTag input) {
        CompoundTag expected = input.copy();
        var restored = WorldCitySavedData.load(input, helper.getLevel().registryAccess());
        input.putString("mutated_after_load", "must not affect preserved bytes");
        CompoundTag firstSave = restored.save(new CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(!restored.healthy() && !restored.enabled() && !restored.matches(plan()) && !restored.isDirty()
                        && expected.equals(firstSave),
                "Unknown or malformed checkpoints are retained by value and deny physical city generation");
        firstSave.putString("mutated_after_save", "must not affect preserved bytes");
        helper.assertTrue(expected.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "A caller cannot mutate the quarantined record through the returned save tag");
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void nativeProviderCheckpointKeepsItsDistinctPolicyWithoutCoordinatedUpgrade(GameTestHelper helper)throws Exception{
        long seed=971;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,1));
        var terrain=com.huntersandgates.worldgen.CityTerrainSurvey.survey(seed,countries,(x,z)->new com.huntersandgates.worldgen.CityTerrainSurvey.Heights(72,72));
        var plan=CitySitePlan.of(seed,terrain.countries());
        String policy="huntersgates:country-aligned-cityworld/v1/native-7.3.1+hg.civilization.1";
        var original=WorldCitySavedData.createProviderSurvey(plan,terrain,policy).save(new CompoundTag(),helper.getLevel().registryAccess());
        var bytes=new ByteArrayOutputStream();NbtIo.writeCompressed(original,bytes);
        var decoded=NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()),NbtAccounter.unlimitedHeap());
        var saved=WorldCitySavedData.load(decoded,helper.getLevel().registryAccess());
        helper.assertTrue(saved.usesNativeProvider()&&saved.schema()==4&&saved.hasTerrainSurvey()&&!saved.usesCoordinatedGeneration()
                &&saved.providerPolicy().equals(policy)&&saved.restoreSurvey(seed,terrain.countries()).fingerprint().equals(terrain.fingerprint())
                &&original.equals(saved.save(new CompoundTag(),helper.getLevel().registryAccess())),"Native provider policy and exact original survey must survive compressed NBT without a legacy upgrade");
        var missing=original.copy();missing.remove("provider_policy");assertQuarantine(helper,missing);
        var mixed=original.copy();mixed.putString("generation_policy","legacy");assertQuarantine(helper,mixed);
        var downgraded=original.copy();downgraded.putInt("schema",3);assertQuarantine(helper,downgraded);
        helper.succeed();
    }

    private static CitySitePlan plan() {
        return CitySitePlan.of(971, CountryModel.generate(971, new CountryConfig(4, 4096, 3)));
    }
}
