package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.*;
import com.huntersandgates.transport.RoadNetworkSavedData;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real NBT/lifecycle contracts, also exercised when optional city and Society mods are absent. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class RoadNetworkPersistenceGameTests {
    private static final String NATIVE = "ab".repeat(32);
    private record Fixture(long seed, List<Country> countries, CitySitePlan geometry,
                           CityTerrainSurvey.Result terrain, RoadNetworkPlan plan) {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void compressedRoadCheckpointRestoresExactGraphAndOriginWithoutReplanningNativeStreets(GameTestHelper helper) throws Exception {
        var fixture = fixture(9, 4, 3, true);
        var from = new SiteKey(0, 0); var to = new SiteKey(3, 3);
        for (var origin : RoadNetworkSavedData.Origin.values()) {
            var saved = RoadNetworkSavedData.create(fixture.plan(), NATIVE, origin);
            helper.assertTrue(saved.isDirty(), "New planning metadata must use Minecraft's normal SavedData lifecycle");
            var tag = saved.save(new CompoundTag(), helper.getLevel().registryAccess());
            var bytes = new ByteArrayOutputStream(); NbtIo.writeCompressed(tag, bytes);
            var decoded = NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
            var loaded = RoadNetworkSavedData.load(decoded, helper.getLevel().registryAccess());
            var plan = loaded.restore(fixture.countries(), fixture.geometry(), fixture.terrain(), NATIVE);
            helper.assertTrue(loaded.healthy() && !loaded.isDirty() && loaded.origin() == origin
                            && loaded.nativeStreetFingerprint().equals(NATIVE)
                            && plan != fixture.plan() && plan.snapshot().equals(fixture.plan().snapshot())
                            && plan.plannedRoute(from, to).equals(fixture.plan().plannedRoute(from, to))
                            && plan.operationalRoute(from, to).isEmpty()
                            && tag.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())),
                    "Actual compressed NBT must retain every saved anchor/edge/route and keep travel unavailable");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void countryNamesLawsAndIterationOrderDoNotRerollRoadsButChangedBindingsAreRefused(GameTestHelper helper) {
        var fixture = fixture(91, 4, 2, true);
        var tag = tag(helper, fixture);
        var loaded = RoadNetworkSavedData.load(tag, helper.getLevel().registryAccess());
        var edited = new ArrayList<Country>();
        for (Country country : fixture.countries()) edited.add(country.edited("Country " + country.id(),
                "Capital " + country.id(), new Policy(BorderPolicy.RESIDENTS, false, false)));
        Collections.reverse(edited);
        var editedGeometry = CitySitePlan.of(fixture.seed(), edited);
        var editedTerrain = CityTerrainSurvey.restore(fixture.seed(), edited, fixture.terrain().decisions());
        helper.assertTrue(loaded.restore(edited, editedGeometry, editedTerrain, NATIVE).snapshot().equals(fixture.plan().snapshot()),
                "Political edits and reordered country records must not reroll physical planning identity");
        refuse(helper, () -> loaded.restore(fixture.countries(), fixture.geometry(), fixture.terrain(), "cd".repeat(32)));
        var otherWorld = CitySitePlan.of(fixture.seed() + 1, fixture.countries());
        refuse(helper, () -> loaded.restore(fixture.countries(), otherWorld, fixture.terrain(), NATIVE));
        var moved = new ArrayList<>(fixture.countries());
        var first = moved.getFirst(); var capital = first.cities().getFirst();
        moved.set(0, first.withSite(new City(0, capital.name(), capital.x() + 16, capital.z(), capital.radius(), true)));
        refuse(helper, () -> loaded.restore(moved, CitySitePlan.of(fixture.seed(), moved), null, NATIVE));
        helper.assertTrue(!loaded.isDirty() && tag.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "A mismatch preserves the original checkpoint instead of rebinding or repairing it");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void malformedFutureOrOversizedRoadDataIsPreservedByValue(GameTestHelper helper) {
        var valid = tag(helper, fixture(17, 2, 1, true));
        var changed = valid.copy(); changed.putInt("schema", 2); quarantine(helper, changed);
        changed = valid.copy(); changed.putInt("policy", 2); quarantine(helper, changed);
        changed = valid.copy(); changed.putString("dimension", "minecraft:the_nether"); quarantine(helper, changed);
        changed = valid.copy(); changed.putString("origin", "RETROFIT_APPROVED"); quarantine(helper, changed);
        changed = valid.copy(); changed.putLong("schema", 1); quarantine(helper, changed);
        changed = valid.copy(); changed.remove("nodes"); quarantine(helper, changed);
        changed = valid.copy(); changed.putString("geometry", "g".repeat(64)); quarantine(helper, changed);
        changed = valid.copy(); changed.putString("native_streets", "a".repeat(63)); quarantine(helper, changed);
        changed = valid.copy(); changed.put("unexpected", new CompoundTag()); quarantine(helper, changed);
        changed = valid.copy(); changed.getList("nodes", Tag.TAG_COMPOUND).getCompound(0).putByte("native_candidate", (byte) 2); quarantine(helper, changed);
        changed = valid.copy(); changed.getList("nodes", Tag.TAG_COMPOUND).getCompound(0).putLong("country", 0); quarantine(helper, changed);
        changed = valid.copy(); changed.getList("nodes", Tag.TAG_COMPOUND).getCompound(0).putString("id", "x".repeat(RoadNetworkPlan.MAX_ID_LENGTH + 1)); quarantine(helper, changed);
        changed = valid.copy(); changed.getList("edges", Tag.TAG_COMPOUND).getCompound(0).putString("state", "DRIVEABLE"); quarantine(helper, changed);
        changed = valid.copy();
        var wrongElements = new ListTag(); wrongElements.add(StringTag.valueOf("not a road node")); changed.put("nodes", wrongElements); quarantine(helper, changed);
        changed = valid.copy();
        var tooMany = new ListTag();
        for (int i = 0; i <= RoadNetworkPlan.MAX_SITES; i++) tooMany.add(valid.getList("anchors", Tag.TAG_COMPOUND).getCompound(0).copy());
        changed.put("anchors", tooMany); quarantine(helper, changed);
        quarantine(helper, new CompoundTag());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void selfConsistentDigestCannotAuthorizeAChangedTopology(GameTestHelper helper) {
        var fixture = fixture(51, 2, 2, true);
        var original = fixture.plan().snapshot();
        var edges = new ArrayList<>(original.edges()); var first = edges.getFirst();
        edges.set(0, new Edge(first.id(), first.kind(), first.from(), first.to(), first.waypoints(), !first.alternative(), first.state()));
        var forged = new Snapshot(original.policy(), original.seed(), original.geometryFingerprint(), original.terrainFingerprint(),
                original.anchors(), original.nodes(), edges, "");
        var tag = tag(helper, fixture);
        tag.getList("edges", Tag.TAG_COMPOUND).getCompound(0).putBoolean("alternative", !first.alternative());
        tag.putString("fingerprint", RoadNetworkPlan.fingerprint(forged));
        var loaded = RoadNetworkSavedData.load(tag, helper.getLevel().registryAccess());
        helper.assertTrue(loaded.healthy(), "The negative control has an internally consistent digest and bounded structure");
        refuse(helper, () -> loaded.restore(fixture.countries(), fixture.geometry(), fixture.terrain(), NATIVE));
        helper.assertTrue(!loaded.isDirty() && tag.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Canonical world binding must refuse forged topology and preserve its original bytes");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void legacyPlanningAndRejectedTerrainNeverBecomeOperationalRoads(GameTestHelper helper) {
        var legacy = fixture(21, 2, 2, false);
        var saved = RoadNetworkSavedData.create(legacy.plan(), NATIVE, RoadNetworkSavedData.Origin.EXISTING_WORLD_PLAN_ONLY);
        var loaded = RoadNetworkSavedData.load(saved.save(new CompoundTag(), helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        var restored = loaded.restore(legacy.countries(), legacy.geometry(), null, NATIVE);
        helper.assertTrue(restored.nodes().stream().filter(node -> node.cityId() >= 0)
                        .allMatch(node -> node.admission() == Admission.LEGACY_UNVERIFIED)
                        && loaded.origin() == RoadNetworkSavedData.Origin.EXISTING_WORLD_PLAN_ONLY,
                "Legacy worlds receive explicit unverified planning metadata, never retrofit authorization");
        var unsupported = CityTerrainSurvey.unsupported(legacy.seed(), legacy.countries());
        var unavailable = RoadNetworkPlan.create(legacy.seed(), legacy.countries(), legacy.geometry(), unsupported);
        helper.assertTrue(unavailable.nodes().stream().filter(node -> node.cityId() >= 0)
                        .allMatch(node -> node.admission() == Admission.UNSUPPORTED && !node.nativeStreetCandidate())
                        && unavailable.plannedRoute(new SiteKey(0, 0), new SiteKey(1, 2)).isPresent()
                        && unavailable.operationalRoute(new SiteKey(0, 0), new SiteKey(1, 2)).isEmpty(),
                "Logical obligations retain rejected cities while making no physical or operational claim");
        refuse(helper, () -> loaded.restore(legacy.countries(), legacy.geometry(), unsupported, NATIVE));
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void unreadableRoadCheckpointCannotBeOverwritten(GameTestHelper helper) {
        var saved = RoadNetworkSavedData.unreadableFile();
        helper.assertTrue(!saved.healthy() && !saved.isDirty(), "Unreadable road data remains read-only");
        refuse(helper, () -> saved.save(new CompoundTag(), helper.getLevel().registryAccess()));
        refuse(helper, saved::snapshot);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void maximumCountryGraphFitsBoundedNativeSaveAndAllCitiesRemainReachable(GameTestHelper helper) throws Exception {
        var fixture = fixture(71, 32, 8, true);
        var root = new SiteKey(0, 0);
        helper.assertTrue(fixture.plan().sites().size() == 288 && fixture.plan().nodes().size() <= RoadNetworkPlan.MAX_NODES
                        && fixture.plan().edges().size() <= RoadNetworkPlan.MAX_EDGES,
                "Maximum supported national geography must fit the published graph bounds");
        for (var site : fixture.plan().sites()) helper.assertTrue(fixture.plan().plannedRoute(root, site).isPresent(),
                "Every maximum-size logical city must join the planned network");
        var tag = tag(helper, fixture);
        var bytes = new ByteArrayOutputStream(); NbtIo.write(tag, new DataOutputStream(bytes));
        helper.assertTrue(bytes.size() < 64 * 1024 * 1024, "Maximum graph must fit a bounded native save without per-block route expansion");
        var restored = RoadNetworkSavedData.load(tag, helper.getLevel().registryAccess())
                .restore(fixture.countries(), fixture.geometry(), fixture.terrain(), NATIVE);
        helper.assertTrue(restored.snapshot().equals(fixture.plan().snapshot()), "The largest supported graph must restore exactly");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void publicRoadCommandsDoNotRequireOperatorOrActivateADisabledWorld(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var server = level.getServer();
        var source = server.createCommandSourceStack().withPermission(0).withSuppressedOutput();
        var dispatcher = server.getCommands().getDispatcher();
        helper.assertTrue(dispatcher.getRoot().getChild("hunterroads") != null
                        && dispatcher.execute("hunterroads help", source) == 1,
                "Read-only road command discovery must work at permission zero in optional-absent runtimes too");
        var before = RoadNetworkServer.planFor(level);
        int result = dispatcher.execute("hunterroads status", source);
        helper.assertTrue(result == (before.isPresent() ? 1 : 0) && RoadNetworkServer.planFor(level).equals(before),
                "A status query must never initialize, repair, or activate world planning metadata");
        helper.succeed();
    }

    private static Fixture fixture(long seed, int countries, int regionalCities, boolean surveyed) {
        var records = CountryModel.generate(seed, new CountryConfig(countries, 4096, regionalCities));
        var survey = surveyed ? CityTerrainSurvey.survey(seed, records, (x, z) -> new CityTerrainSurvey.Heights(64, 64)) : null;
        if (survey != null) records = survey.countries();
        var geometry = CitySitePlan.of(seed, records);
        return new Fixture(seed, records, geometry, survey, RoadNetworkPlan.create(seed, records, geometry, survey));
    }
    private static CompoundTag tag(GameTestHelper helper, Fixture fixture) {
        return RoadNetworkSavedData.create(fixture.plan(), NATIVE, RoadNetworkSavedData.Origin.NEW_CITY_WORLD)
                .save(new CompoundTag(), helper.getLevel().registryAccess());
    }
    private static void quarantine(GameTestHelper helper, CompoundTag input) {
        var expected = input.copy();
        var loaded = RoadNetworkSavedData.load(input, helper.getLevel().registryAccess());
        input.putString("caller_mutation", "must remain outside the checkpoint");
        var first = loaded.save(new CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(!loaded.healthy() && !loaded.isDirty() && expected.equals(first),
                "Malformed or future road data must be preserved by value and deny activation");
        first.putString("save_mutation", "must remain outside the checkpoint");
        helper.assertTrue(expected.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Returned tags cannot mutate quarantined data");
    }
    private static void refuse(GameTestHelper helper, Runnable action) {
        boolean denied = false;
        try { action.run(); } catch (IllegalArgumentException | IllegalStateException expected) { denied = true; }
        helper.assertTrue(denied, "Invalid, mismatched or unreadable road data must be refused");
    }
}
