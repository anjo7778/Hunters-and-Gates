package com.huntersandgates.integration;

import com.huntersandgates.city.infrastructure.ModernGenerationQuarantine;
import com.huntersandgates.city.infrastructure.ModernWorldSavedData;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.service.TransportReadiness;
import com.huntersandgates.worldgen.CityStreetProviders;
import com.huntersandgates.worldgen.WorldCityServer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;

/** On-demand operator diagnostics using the already-published owners.
 * Never call lazy SavedData getters, open a chunk, register a route or repair a save. */
public final class IntegrationDiagnosticCenter {
    private IntegrationDiagnosticCenter() {}

    // Internal mod IDs are the existing runtime/metadata IDs, not JAR names.
    private static final List<String> OBSERVED_MODS = List.of("huntersgates", "minecraft", "neoforge",
            "geckolib", "sololeveling", "hunter_society", "epicfight", "curios", "slrforge",
            "slrdungeons", "lostcities", "cityworld", "tellus", "roads", "automobility", "mtr", "simpleplanes");

    public record RuntimeMod(String id, boolean present, String version) {}

    public static List<RuntimeMod> runtimeMods(MinecraftServer server) {
        CountryServer.requireThread(server);
        var result = new ArrayList<RuntimeMod>();
        for (String id : OBSERVED_MODS) {
            var mod = ModList.get().getModContainerById(id);
            result.add(new RuntimeMod(id, mod.isPresent(),
                    mod.map(c -> c.getModInfo().getVersion().toString()).orElse("")));
        }
        return List.copyOf(result);
    }

    public static IntegrationHealthReport.Report collect(MinecraftServer server) {
        CountryServer.requireThread(server);
        var level = server.overworld();
        var audit = WorldInfrastructureRegistry.audit(level);
        var transport = TransportReadiness.providers(level);
        var metrics = IntegrationPerformance.snapshot(server).orElse(null);
        var directory = server.getWorldPath(LevelResource.ROOT).resolve("data");
        // Disk observations are limited to the known fixed checkpoint paths.
        // A new active world may not have flushed its primary file yet.
        boolean orphan = !audit.modernActive()
                && !SaveCheckpointGuard.mayHaveCheckpoint(directory, ModernWorldSavedData.NAME)
                && SaveCheckpointGuard.hasModernDependents(directory);
        boolean nativeSelected = com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).isPresent();
        boolean nativeBound = com.huntersandgates.worldgen.provider.CityProviderServer.bindingFor(level).isPresent();
        var report = IntegrationHealthReport.classify(new IntegrationHealthReport.Inputs(
                audit.countries() > 0, WorldCityServer.planFor(level).isPresent(),
                nativeSelected ? nativeBound : CityStreetProviders.available(),
                audit.modernActive(), ModernWorldServer.available(), audit.issues(),
                transport.roadProvider(), transport.roadPlan(), TransportReadiness.nativeNetworkState(level),
                SaveCheckpointGuard.mayExist(directory.resolve(ModernGenerationQuarantine.FAILURE_MARKER)),
                orphan, metrics == null ? 0 : metrics.sampledTicks(),
                metrics == null ? 0 : metrics.aboveSoftTarget()));
        var findings = new ArrayList<>(report.findings());
        IntegrationHealthReport.nativeCityServices(nativeSelected, nativeBound, audit.facilities() > 0)
                .ifPresent(findings::add);
        return new IntegrationHealthReport.Report(findings);
    }
}
