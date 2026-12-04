package com.huntersandgates.command;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.WorldInfrastructureRegistry;
import com.huntersandgates.integration.IntegrationDiagnosticCenter;
import com.huntersandgates.integration.IntegrationHealthReport;
import com.huntersandgates.integration.IntegrationPerformance;
import com.huntersandgates.integration.IntegrationTickMetrics;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.TransportReadiness;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator-only, non-mutating integration diagnostics. Never attempts repair. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class IntegrationCommands {
    private IntegrationCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hgintegration")
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> status(ctx.getSource()))
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())))
                .then(Commands.literal("report").executes(ctx -> report(ctx.getSource(), false))
                        .then(Commands.literal("issues").executes(ctx -> report(ctx.getSource(), true))))
                .then(Commands.literal("mods").executes(ctx -> mods(ctx.getSource())))
                .then(Commands.literal("ui").executes(ctx -> openUi(ctx.getSource())))
                .then(Commands.literal("transport").executes(ctx -> transport(ctx.getSource())))
                .then(Commands.literal("trip").then(Commands.argument("id", net.minecraft.commands.arguments.UuidArgument.uuid())
                        .executes(ctx -> trip(ctx.getSource(), net.minecraft.commands.arguments.UuidArgument.getUuid(ctx, "id")))))
                .then(nativeStreetArguments())
                .then(Commands.literal("clock").executes(ctx -> clock(ctx.getSource())))
                .then(Commands.literal("performance").executes(ctx -> performance(ctx.getSource())))
                .then(Commands.literal("city")
                        .then(Commands.argument("country", IntegerArgumentType.integer(0, 31))
                                .then(Commands.argument("city", IntegerArgumentType.integer(0, 8))
                                        .executes(ctx -> city(ctx.getSource(), new SiteKey(
                                                IntegerArgumentType.getInteger(ctx, "country"),
                                                IntegerArgumentType.getInteger(ctx, "city")))))))
                .then(Commands.literal("facility")
                        .then(Commands.argument("id", StringArgumentType.greedyString())
                                .executes(ctx -> facility(ctx.getSource(), StringArgumentType.getString(ctx, "id"))))));
    }

    private static int report(CommandSourceStack source, boolean issuesOnly) {
        var report = IntegrationDiagnosticCenter.collect(source.getServer());
        info(source, "Integration Diagnostic Center — " + report.overall());
        var findings = issuesOnly ? report.problems() : report.findings();
        for (var finding : findings) {
            String message = "[" + finding.level() + "] " + finding.code() + ": " + finding.detail();
            if (finding.level() == IntegrationHealthReport.Level.BLOCKED)
                source.sendFailure(Component.literal(message));
            else info(source, message);
        }
        if (findings.isEmpty()) info(source, "No issues in the checked scope.");
        info(source, "Read-only partial observations; not full modpack, save, or gameplay acceptance.");
        info(source, "Graphical view: /hgintegration ui. Details: mods, status, transport, trip, clock, performance, city, facility.");
        return report.overall() == IntegrationHealthReport.Overall.BLOCKED ? 0 : 1;
    }

    private static int mods(CommandSourceStack source) {
        info(source, "Observed loaded runtime versions (not complete dependency-lock validation):");
        for (var mod : IntegrationDiagnosticCenter.runtimeMods(source.getServer()))
            info(source, mod.id() + ": " + (mod.present() ? mod.version() : "absent"));
        return 1;
    }

    private static int openUi(CommandSourceStack source) {
        if (!(source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player))
            return fail(source, "The graphical diagnostic view requires an in-game player. Use /hgintegration report from the console.");
        return com.huntersandgates.integration.IntegrationDiagnosticsNetwork.open(player) ? 1
                : fail(source, "Diagnostic requests are limited; wait briefly before opening another view.");
    }

    private static int trip(CommandSourceStack source, java.util.UUID id) {
        if (!net.neoforged.fml.ModList.get().isLoaded("hunter_society")) return fail(source, "The Society transport owner is absent.");
        var found = com.huntersandgates.society.SocietyServices.publishedTripDiagnostics(source.getServer(), id);
        if (found.isEmpty()) return fail(source, "No healthy published journey with that saved identity.");
        var view = found.get();
        info(source, view.id() + " " + view.purpose() + " / " + view.status() + "; actor kind=" + view.actor());
        info(source, view.origin() + " → " + view.destination() + "; current route=" + view.route() + " / " + view.mode());
        info(source, "Physical=" + view.materialized() + "; medical dispatch=" + view.medical() + "; vehicle=" + view.vehicle()
                + "; recorded refundable funds=" + view.refundable());
        info(source, "Recorded route/vehicle references present=" + view.referencesPresent()
                + ". Live boarding, access and settlement remain with the existing owners.");
        return view.referencesPresent() ? 1 : 0;
    }

    private static int status(CommandSourceStack source) {
        var audit = WorldInfrastructureRegistry.audit(source.getServer().overworld());
        info(source, "Infrastructure identity audit (not gameplay acceptance): modern=" + audit.modernActive()
                + ", countries=" + audit.countries() + ", logical cities=" + audit.logicalCities()
                + ", published city sites=" + audit.physicalSites() + ", reserved facilities=" + audit.facilities()
                + ", planned road edges=" + audit.roadEdges());
        if (!audit.issues().isEmpty()) {
            audit.issues().forEach(issue -> source.sendFailure(Component.literal(issue.name())));
            return 0;
        }
        info(source, audit.modernActive() ? "Published plan identities agree; native service checks are separate."
                : "No inconsistent published links detected. Full modern infrastructure is not active.");
        return 1;
    }

    private static int performance(CommandSourceStack source) {
        var observed = IntegrationPerformance.snapshot(source.getServer());
        if (observed.isEmpty() || observed.get().sampledTicks() == 0)
            return fail(source, "No completed integration work samples in the current window.");
        var metrics = observed.get();
        info(source, "Integration work only (not whole-server MSPT/TPS): " + metrics.sampledTicks()
                + "/" + IntegrationTickMetrics.WINDOW_TICKS + " observed ticks; latest=" + metrics.latestTick()
                + "; mean=" + millis(metrics.meanNanos()) + " ms; max=" + millis(metrics.maxNanos()) + " ms");
        info(source, "Ticks above advisory 10 ms observation target: " + metrics.aboveSoftTarget()
                + ". No automatic throttling.");
        for (var domain : metrics.domains())
            info(source, domain.domain() + ": " + domain.sampledTicks() + " ticks, " + domain.calls()
                    + " calls, mean=" + millis(domain.meanNanos()) + " ms, max=" + millis(domain.maxNanos()) + " ms");
        return 1;
    }
    private static String millis(long nanos) {
        return String.format(java.util.Locale.ROOT, "%.3f", nanos / 1_000_000.0);
    }

    private static int clock(CommandSourceStack source) {
        var level = source.getServer().overworld();
        var published = com.huntersandgates.evolution.time.LivingTimeServer.publishedObservation(source.getServer());
        var time = com.huntersandgates.integration.WorldClockDomains.routines(level.getGameTime(), level.getDayTime());
        int minute = time.solar().civilMinute();
        info(source, "Elapsed native ticks=" + time.elapsed().ticks() + ", transport seconds="
                + time.elapsed().transportSeconds() + ", routine poll slot=" + time.pollSlot());
        info(source, "Native solar time=" + time.solar().dayTime() + ", solar routine part=" + time.dayPart()
                + ", dial minute of day=" + minute);
        if (published.isEmpty()) {
            info(source, "Living Time has not been observed by its owner yet. No calendar save was loaded for this diagnostic.");
            info(source, "Society chronology, calendar dates and historical receipts retain their own source units.");
            return 1;
        }
        var clock = published.get().status(); var samples = published.get().clocks();
        info(source, "Living Time=" + (clock.healthy() ? clock.paused() ? "paused" : clock.enabled() ? "enabled" : "disabled" : "read-only recovery")
                + ", settings revision=" + clock.settingsRevision() + ", native rate=" + level.getDayTimePerTick()
                + ", native fraction=" + level.getDayTimeFraction());
        samples.calendar().ifPresent(value -> info(source, "Calendar epoch=" + value.epoch()
                + ", civil day=" + value.position().civilDay() + ", phase=" + value.position().phase()));
        info(source, "Ecology day=" + samples.ecology().map(value -> Long.toString(value.day())).orElse("unavailable"));
        info(source, clock.notice());
        info(source, "Society chronology, calendar dates and historical receipts retain their own source units.");
        return 1;
    }

    private static int transport(CommandSourceStack source) {
        var status = TransportReadiness.providers(source.getServer().overworld());
        info(source, "Road provider=" + status.roadProvider() + ", construction plan=" + status.roadPlan());
        info(source, "Native rail/ferry/air provider=" + status.nativeProvider() + ", network ready=" + status.nativeReady());
        info(source, status.nativeStatus());
        info(source, "Provider status is not a route, seat, boarding or arrival guarantee.");
        var binding = com.huntersandgates.worldgen.provider.CityProviderServer.bindingFor(source.getLevel());
        binding.ifPresent(value -> info(source, "Admitted native city provider=" + value.provider()
                + " " + value.version() + "; source="
                + com.huntersandgates.transport.service.NativeRoadNavigation.providerFingerprint(value)));
        return 1;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> nativeStreetArguments() {
        return Commands.literal("street")
                .then(Commands.argument("from_x", IntegerArgumentType.integer(-2_000_000, 2_000_000))
                .then(Commands.argument("from_z", IntegerArgumentType.integer(-2_000_000, 2_000_000))
                .then(Commands.argument("to_x", IntegerArgumentType.integer(-2_000_000, 2_000_000))
                .then(Commands.argument("to_z", IntegerArgumentType.integer(-2_000_000, 2_000_000))
                .then(Commands.argument("half_width", IntegerArgumentType.integer(1, 3))
                .executes(ctx -> nativeStreet(ctx.getSource(),
                        new com.huntersandgates.transport.RoadNetworkPlan.Point(
                                IntegerArgumentType.getInteger(ctx, "from_x"), IntegerArgumentType.getInteger(ctx, "from_z")),
                        new com.huntersandgates.transport.RoadNetworkPlan.Point(
                                IntegerArgumentType.getInteger(ctx, "to_x"), IntegerArgumentType.getInteger(ctx, "to_z")),
                        IntegerArgumentType.getInteger(ctx, "half_width"))))))));
    }

    private static int nativeStreet(CommandSourceStack source,
                                    com.huntersandgates.transport.RoadNetworkPlan.Point from,
                                    com.huntersandgates.transport.RoadNetworkPlan.Point to, int halfWidth) {
        try {
            var observation = com.huntersandgates.transport.roads.RoadConstructionServer
                    .discoverNativeCorridor(source.getLevel(), from, to, halfWidth).orElse(null);
            if (observation == null) return fail(source, "No admitted native city provider in this dimension.");
            var result = observation.result();
            info(source, "Native street query=" + result.status() + "; expanded=" + result.expanded()
                    + "; observed columns=" + result.inspected());
            if (!result.found()) return fail(source, "No complete route within the loaded pavement and bounded search. No service was registered.");
            var path = com.huntersandgates.transport.service.RoadVehicleRoute.observed(
                    com.huntersandgates.transport.service.NativeRoadNavigation.providerFingerprint(observation.provider()),
                    result.evidence(), halfWidth).orElseThrow();
            info(source, "Measured distance=" + path.distance() + "; width=" + (halfWidth * 2 + 1)
                    + "; source=" + path.fingerprint() + "; corners=" + path.points());
            info(source, "Physical observation only. Facility admission, access, commissioning and live vehicle clearance remain separate.");
            return 1;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            return fail(source, "Native street query refused: " + invalid.getMessage());
        }
    }

    private static int city(CommandSourceStack source, SiteKey id) {
        var city = WorldInfrastructureRegistry.city(source.getServer().overworld(), id);
        if (city.isEmpty()) return fail(source, "No published country record for this city ID.");
        var c = city.get();
        info(source, c.id().countryId() + ":" + c.id().cityId() + " " + c.name() + " "
                + c.x() + "," + c.z() + " radius=" + c.radius() + " " + c.admission());
        return 1;
    }

    private static int facility(CommandSourceStack source, String id) {
        var view = WorldInfrastructureRegistry.facility(source.getServer().overworld(), id);
        if (view.isEmpty()) return fail(source, "No facility with that saved ID.");
        var f = view.get().facility();
        info(source, f.id() + " " + f.kind().label() + " " + f.identity()
                + " entrance=" + f.entrance().toShortString() + " " + view.get().readiness());
        info(source, "Commissioned means historical construction proof, not live safety or entry permission.");
        return 1;
    }

    private static void info(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }
    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }
}
