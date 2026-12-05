package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import minecrafttransportsimulator.items.components.AItemPack;
import minecrafttransportsimulator.items.instances.ItemVehicle;
import minecrafttransportsimulator.packloading.PackParser;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Enumerates actual parsed registry variants; neither file-path counts nor driving approval. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMtsRegistryGameTests {
    private NativeMtsRegistryGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200, batch = "huntersgates_native_mts_registry")
    public static void actualRegistryVariantsResolveExactlyAndEmitNativeDiscovery(GameTestHelper helper) throws Exception {
        String cohort = System.getProperty("huntersgates.automotiveCohort", "none");
        helper.assertTrue(cohort.equals("core") || cohort.equals("all"), "Native MTS discovery needs an explicit pinned runtime cohort");
        helper.assertTrue(ModList.get().isLoaded("mts"), "Actual MTS engine is loaded by NeoForge");
        var expectedPackIds = new HashSet<>(Set.of("mts", "mtsofficialpack", "oamp", "blue_seoul_vehicles",
                "gtcraft", "gtcraft_bodykit", "gtcraft_exterior", "gtcraft_interior", "gtcraft_parts", "gtcraft_rims",
                "iv_tcp_v3_civil", "iv_tcp_v3_parts", "iv_tcp_v3_service", "iv_tcp_v3_txs", "iv_tcp_v3_utility",
                "iv_tpp", "iv_tpp_v4_tests", "unucivil", "unucustom", "unudecor", "unuparts"));
        if (cohort.equals("all")) expectedPackIds.addAll(Set.of("hypermotors", "blockyrageaftermarket",
                "blockyragecivil", "blockyrageother", "blockyragestock"));
        var actualPackIds = PackParser.getAllPackIDs();
        helper.assertTrue(actualPackIds.equals(expectedPackIds),
                "Actual native pack discovery exactly matches the selected pinned cohort even when every JAR is cached: "
                        + actualPackIds);
        List<ItemVehicle> vehicles = PackParser.getAllPackItems().stream()
                .filter(ItemVehicle.class::isInstance).map(ItemVehicle.class::cast)
                .sorted(Comparator.comparing((ItemVehicle item) -> item.definition.packID)
                        .thenComparing(item -> item.definition.systemName)
                        .thenComparing(item -> item.subDefinition.subName)).toList();
        helper.assertTrue(!vehicles.isEmpty(), "MTS native parser exposes actual registered vehicle variants");
        var identities = new HashSet<List<String>>();
        var entries = new JsonArray();
        int roadCandidates = 0;
        for (ItemVehicle item : vehicles) {
            var definition = item.definition;
            String subName = item.subDefinition.subName;
            helper.assertTrue(definition.packID != null && definition.systemName != null && subName != null,
                    "A registered vehicle has the exact complete provider identity tuple");
            helper.assertTrue(identities.add(List.of(definition.packID, definition.systemName, subName)),
                    "Native registry cannot expose duplicate vehicle identity tuples");
            AItemPack<?> resolved = PackParser.getItem(definition.packID, definition.systemName, subName);
            helper.assertTrue(resolved == item,
                    "Every native vehicle resolves by its exact pack/model/variant tuple");
            boolean roadCandidate = definition.motorized != null && !definition.motorized.isAircraft
                    && !definition.motorized.isBlimp && !definition.motorized.isTrailer;
            if (roadCandidate) roadCandidates++;
            var entry = new JsonObject();
            entry.addProperty("pack_id", definition.packID);
            entry.addProperty("system_name", definition.systemName);
            entry.addProperty("sub_name", subName);
            entry.addProperty("registration_name", item.getRegistrationName());
            entry.addProperty("display_name", item.subDefinition.name);
            entry.addProperty("road_candidate", roadCandidate);
            entry.addProperty("native_driving_qualified", false);
            var slots = new JsonArray();
            if (definition.parts != null) for (var part : definition.parts) {
                var slot = new JsonObject();
                slot.addProperty("controller", part.isController);
                slot.addProperty("default_part", part.defaultPart);
                var types = new JsonArray();
                if (part.types != null) part.types.forEach(types::add);
                slot.add("types", types);
                var validSubNames = new JsonArray();
                if (part.validSubNames != null) part.validSubNames.forEach(validSubNames::add);
                slot.add("valid_sub_names", validSubNames);
                slots.add(slot);
            }
            entry.add("part_slots", slots);
            entries.add(entry);
        }
        helper.assertTrue(roadCandidates > 0, "The actual cohort includes parsed road candidates");
        var report = new JsonObject();
        report.addProperty("schema", 2);
        report.addProperty("scope", "native_registry_discovery_not_driving_qualification");
        report.addProperty("cohort", cohort);
        report.addProperty("cohort_isolation_verified", true);
        report.addProperty("source", System.getProperty("huntersgates.automotiveSource", "unknown"));
        report.addProperty("engine_sha256", "1d2f7512604636265703b29fdf13d7f8ef2323694b6435f4392973da6e78d251");
        report.addProperty("engine_size", 6131756);
        report.addProperty("vehicle_variant_count", vehicles.size());
        report.addProperty("road_candidate_count", roadCandidates);
        var packIds = new JsonArray();
        PackParser.getAllPackIDs().stream().sorted().forEach(packIds::add);
        report.add("native_pack_ids", packIds);
        report.add("vehicles", entries);
        var faults = new JsonObject();
        PackParser.faultMap.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(entry -> {
            var details = new JsonArray();
            entry.getValue().forEach(details::add);
            faults.add(entry.getKey(), details);
        });
        // In exact MTS 24.0.0 this map records declared dependency lists when
        // at least one dependency is present. It does not count parse errors.
        report.add("native_pack_fault_map_raw", faults);
        report.addProperty("native_pack_fault_map_semantics",
                "Declared dependency lists with at least one dependency present; not parser error counts");
        Path destination = Path.of("mts-native-registry.json");
        Path temporary = Path.of("mts-native-registry.json.tmp");
        Files.writeString(temporary, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n");
        Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        helper.succeed();
    }
}
