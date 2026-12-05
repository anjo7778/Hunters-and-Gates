package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.time.*;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit road/funds prerequisites; actual native ticket, clock, vehicle physics, files and refunds. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportCalendarGameTests {
    @GameTest(template = "empty", batch = "huntersgates_transport_calendar_journey", timeoutTicks = 3200)
    public static void actualPublicTicketSurvivesCalendarClosingAndNativeReopenUntilPhysicalArrival(GameTestHelper helper) throws Exception {
        start(helper, true);
    }

    @GameTest(template = "empty", batch = "huntersgates_transport_calendar_refund", timeoutTicks = 1200)
    public static void closedCalendarRejectsFreshPublicBookingsAndPreservesExactNativeRefunds(GameTestHelper helper) throws Exception {
        start(helper, false);
    }

    private static void start(GameTestHelper helper, boolean journey) throws Exception {
        helper.assertTrue(ModList.get().isLoaded("automobility") && ModList.get().isLoaded("mtr")
                        && ModList.get().isLoaded("lostcities") && ModList.get().isLoaded("hunter_society"),
                "Actual city, transport and original Society providers are required");
        var run = new Run(helper, journey);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { run.close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { run.close(); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { run.close(); }
        });
        helper.onEachTick(() -> {
            if (run.closed) return;
            try { run.observe(); }
            catch (Exception | Error failure) {
                run.failure(failure); run.close();
                if (failure instanceof RuntimeException runtime) throw runtime;
                if (failure instanceof Error error) throw error;
                throw new IllegalStateException("Native calendar transport observation failed", failure);
            }
        });
    }

    private static final class Run implements AutoCloseable {
        final GameTestHelper helper;
        final boolean journey;
        final Fixture f;
        final Path directory;
        final Map<String, Object> report = new LinkedHashMap<>(), phases = new LinkedHashMap<>();
        final List<Map<String, Object>> motion = new ArrayList<>();
        UUID ticket;
        Route route;
        AutomobileEntity body;
        Vec3 firstPosition, previousPosition;
        long bookedAt, closedAt, boardAt, finishedAt, fare;
        double distanceMoved, maximumStep;
        int phase, ticks, attempts;
        boolean closed;

        Run(GameTestHelper helper, boolean journey) throws Exception {
            this.helper = helper; this.journey = journey; f = new Fixture(helper, journey);
            try {
                directory = f.server.getWorldPath(LevelResource.ROOT).resolve("transport-calendar-evidence")
                        .resolve(journey ? "physical-journey" : "closed-refund");
                Files.createDirectories(directory.getParent()); Files.createDirectory(directory);
                report.put("schema", 1); report.put("status", "running"); report.put("case", journey ? "physical-journey" : "closed-refund");
                report.put("scope", "Actual original ticket, native calendar closing, native vehicle or exact refund, and original file reopen; no cold-JVM restart");
                report.put("prerequisites", "Controlled original road/facility kernel and bounded stone substrate below both original facility minima inside real country0; actual original owner calendar edits, logged-in travelers and native wallet1000 before measurement. The secondary traveler uses the existing distinct-name awakened login helper; class is not a booking requirement. No transport clock, body, velocity, progress or arrival is supplied.");
                report.put("origin", f.origin.id()); report.put("destination", f.destination.id()); report.put("country", f.origin.countryId());
                report.put("owner", f.owner.player.getUUID().toString()); report.put("other", f.other.player.getUUID().toString());
                report.put("initial_wallet", 1000L); report.put("forced_chunk_prerequisite", f.forced.size());
                report.put("native_phases", phases); report.put("motion", motion);
                var geometry = new CompoundTag(); geometry.put("infrastructure", f.infrastructure.save(new CompoundTag(), f.level.registryAccess()));
                geometry.put("roads", f.roadData.save(new CompoundTag(), f.level.registryAccess()));
                NbtIo.writeCompressed(geometry, directory.resolve("controlled-native-geometry.nbt"));
                report.put("geometry_sha256", sha(directory.resolve("controlled-native-geometry.nbt"))); write();
            } catch (Exception | Error failure) { f.close(); throw failure; }
        }

        void observe() throws Exception {
            ticks++; f.owner.acknowledgeNativeTeleports(); f.other.acknowledgeNativeTeleports();
            check(ticks < (journey ? 3160 : 1160), "Bounded native calendar journey: phase=" + phase + " state=" + stateDescription());
            if (phase == 0) {
                if (!f.ready()) { check(ticks < 240, "Original operation chunks become entity-ticking before admission"); return; }
                f.positionTravelers();
                var originalQuote = TransportService.quote(f.server, f.origin.id(), f.destination.id(), 1000, Set.of(Mode.TAXI));
                check(originalQuote.available() && originalQuote.legs().size() == 1, "The original completed road offers one native taxi: " + originalQuote.message());
                route = originalQuote.legs().getFirst(); fare = route.fare();
                check(route.status() == ServiceStatus.READY && fare > 0 && route.distance() >= 80,
                        "Finite native fare and actual commissioned route are established before calendar admission");
                report.put("route", route.id()); report.put("fare", fare); report.put("route_distance", route.distance());
                f.hours(false); checkDenied(); ownerControls(); unavailableControl();
                snapshot("closed-before-booking");
                // This actual local minute is an explicit opening-time prerequisite. Closing is subsequently observed from native ticks.
                int minute = CalendarLocalTime.at(LivingTimeServer.status(f.server).position(), 0).minute();
                f.policy.hours(0, CalendarPreferences.Service.PUBLIC_TRANSPORT,
                        new CalendarPreferences.OpeningWindow(127, minute, (minute + 1) % 1440));
                check(open(), "The owner-selected opening contains the actual current local minute");
                var staleFare = TransportService.requestRegisteredPassengerTrip(f.owner.player, List.of(route), fare + 1);
                check(!staleFare.ok() && PlayerGuildFunds.balance(f.owner.player) == 1000, "A changed exact fare cannot charge a native wallet");
                var booked = TransportService.requestRegisteredPassengerTrip(f.owner.player, List.of(route), fare);
                check(booked.ok() && booked.tripId() != null, "Actual registered public ticket is funded while open: " + booked.message());
                ticket = booked.tripId(); bookedAt = now(); report.put("ticket", ticket.toString());
                check(PlayerGuildFunds.balance(f.owner.player) == 1000 - fare && trip().status() == Status.WAITING
                                && trip().paid() == fare && trip().refundable() == fare,
                        "Exactly one original ticket and native wallet debit establish unused paid custody");
                snapshot("booked"); reopen("booked");
                check(!TransportService.requestRegisteredPassengerTrip(f.owner.player, List.of(route), fare).ok()
                                && PlayerGuildFunds.balance(f.owner.player) == 1000 - fare,
                        "The original active-ticket guard survives a native file factory reopen");
                phase = 1; return;
            }
            if (phase == 1) {
                if (open()) return;
                closedAt = now();
                check(closedAt > bookedAt && LivingTimeServer.status(f.server).enabled() && !LivingTimeServer.status(f.server).paused(),
                        "Actual native clock progression crosses the selected closing minute without a clock or policy rewrite");
                checkDenied();
                check(trip().status() == Status.WAITING && !trip().materialized() && trip().elapsed() == 0
                                && trip().paid() == fare && trip().refundable() == fare,
                        "Closing does not advance, cancel or consume the original accepted ticket");
                snapshot("closed-with-ticket");
                if (!journey) { refund(); return; }
                phase = 2;
            }
            if (phase == 2) {
                var boarded = TransportService.board(f.owner.player, ticket);
                if (!boarded.ok()) { check(++attempts <= 100, "Original boarding remains physically eligible after closing: " + boarded.message()); return; }
                check(!open() && trip().materialized() && f.owner.player.getVehicle() instanceof AutomobileEntity,
                        "The original boarding owner admits the already paid ticket while new purchases stay closed");
                body = (AutomobileEntity) f.owner.player.getVehicle();
                var registration = state().vehicle(trip().vehicle());
                check(registration != null && registration.entityId().equals(body.getUUID())
                                && registration.owner().kind() == ActorKind.PUBLIC && body.isAlive() && !body.isRemoved(),
                        "The original public fleet creates and owns exactly the actually boarded automobile");
                firstPosition = previousPosition = body.position(); boardAt = now();
                report.put("vehicle", registration.id().toString()); report.put("body", body.getUUID().toString());
                snapshot("boarded-after-closing"); phase = 3; return;
            }
            if (phase == 3) {
                Vec3 current = body.position(); double step = current.distanceTo(previousPosition);
                maximumStep = Math.max(maximumStep, step); distanceMoved += step; previousPosition = current;
                check(step <= 4 && Double.isFinite(step), "The same original automobile moves through native physics without a travel teleport");
                if (ticks % 5 == 0 || trip().terminal()) {
                    var sample = new LinkedHashMap<String, Object>(); sample.put("game_time", now()); sample.put("body", body.getUUID().toString());
                    sample.put("position", List.of(current.x, current.y, current.z)); sample.put("speed", body.getHSpeed());
                    sample.put("ticket_status", trip().status().name()); sample.put("calendar_open", open());
                    sample.put("passenger", f.owner.player.getVehicle() == body); motion.add(sample);
                    check(motion.size() <= 640, "Physical observation evidence remains bounded");
                }
                check(!open() && PlayerGuildFunds.balance(f.owner.player) == 1000 - fare,
                        "The calendar remains closed throughout paid native movement without another debit");
                if (trip().status() != Status.ARRIVED) {
                    check(!trip().terminal() && !body.isRemoved() && f.owner.player.getVehicle() == body,
                            "The original traveler stays on the same vehicle until actual native arrival");
                    if (now() - boardAt > 20 && !phases.containsKey("moving") && firstPosition.distanceToSqr(current) > 64)
                        snapshot("moving");
                    return;
                }
                finishedAt = now();
                check(phases.containsKey("moving") && finishedAt > boardAt && firstPosition.distanceToSqr(current) > 32 * 32
                                && distanceMoved > 32 && trip().refundable() == 0 && !trip().materialized()
                                && f.owner.player.getVehicle() == null && f.owner.player.distanceToSqr(Vec3.atBottomCenterOf(f.destination.entrance())) < 9,
                        "Actual original vehicle movement reaches the destination and the native owner alone commits arrival and local dismount");
                snapshot("arrived"); reopen("arrived");
                check(!TransportService.cancelTrip(f.server, f.owner.player.getUUID(), ticket).ok()
                                && !TransportService.board(f.owner.player, ticket).ok() && PlayerGuildFunds.balance(f.owner.player) == 1000 - fare,
                        "Reopened completed travel cannot board, refund or charge a second time");
                snapshot("arrival-replayed"); finish();
            }
        }

        void refund() throws Exception {
            var disabled = CalendarPreferencesServer.clockEnabled(f.owner.player.createCommandSourceStack(),
                    LivingTimeServer.status(f.server).settingsRevision(), false);
            check(disabled.accepted() && !LivingTimeServer.status(f.server).enabled(), "Original owner disables only the Living Time clock for the admission control");
            checkDenied();
            var cancelled = TransportService.cancelTrip(f.server, f.owner.player.getUUID(), ticket);
            check(cancelled.ok() && trip().status() == Status.CANCELLED && trip().refundable() == 0
                            && state().refund(trip().actor()) == 0 && PlayerGuildFunds.balance(f.owner.player) == 1000,
                    "Closed and clock-disabled admission cannot withhold the exact original unused fare refund");
            snapshot("refunded"); reopen("refunded");
            check(!TransportService.cancelTrip(f.server, f.owner.player.getUUID(), ticket).ok()
                            && !TransportService.board(f.owner.player, ticket).ok() && PlayerGuildFunds.balance(f.owner.player) == 1000,
                    "The actual native file retains a terminal cancellation and once-only native refund");
            checkDenied(); snapshot("refund-replayed"); finishedAt = now(); finish();
        }

        void checkDenied() {
            long ownerGold = PlayerGuildFunds.balance(f.owner.player), otherGold = PlayerGuildFunds.balance(f.other.player);
            var before = TransportCodec.encode(state());
            check(!TransportService.quoteRegisteredPassenger(f.other.player, List.of(route)).available()
                            && !TransportService.requestRegisteredPassengerTrip(f.other.player, List.of(route), fare).ok()
                            && !TransportService.requestPassengerTrip(f.other.player, f.origin.id(), f.destination.id(), Set.of(Mode.TAXI), 1000).ok(),
                    "Both exact registered and shared public purchase paths defer while the original departure-country calendar is closed");
            check(before.equals(TransportCodec.encode(state())) && ownerGold == PlayerGuildFunds.balance(f.owner.player)
                            && otherGold == PlayerGuildFunds.balance(f.other.player),
                    "Refused public admission creates no ticket, fare, escrow, refund, vehicle or elapsed progress");
        }

        void ownerControls() {
            var before = CalendarPreferencesServer.status(f.server).preferences();
            var foreign = CalendarPhone.act(f.other.player, "calendar_transport", "transport:" + before.revision() + ":0", "off");
            var stale = CalendarPhone.act(f.owner.player, "calendar_transport", "transport:" + (before.revision() - 1) + ":0", "off");
            check(!foreign.accepted() && !stale.accepted() && before.equals(CalendarPreferencesServer.status(f.server).preferences()),
                    "A foreign actor or stale displayed revision cannot remove the original owner's public ticket window");
            var view = SocietyPortal.handle(f.owner.player, new SocietyNetwork.Request(1, 0, SocietyView.Page.SETTINGS, 0,
                    "browse", "calendar_settings", ""));
            var row = view.rows().stream().filter(item -> item.id().startsWith("transport:") && item.id().endsWith(":0")).findFirst().orElseThrow();
            check(row.lines().size() <= 5 && row.actions().stream().anyMatch(action -> action.verb().equals("calendar_transport")),
                    "The actual bounded owner Settings card exposes the separate public ticket hours action");
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), f.level.registryAccess());
            try {
                var packet = new SocietyNetwork.Reply(1, view); SocietyNetwork.Reply.CODEC.encode(buffer, packet);
                check(packet.equals(SocietyNetwork.Reply.CODEC.decode(buffer)), "The original typed phone packet retains the bounded calendar card");
            } finally { buffer.release(); }
        }

        @SuppressWarnings("unchecked") void unavailableControl() throws Exception {
            var field = CalendarPreferencesServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            var cache = (Map<MinecraftServer, CalendarPreferencesSavedData>) field.get(null);
            var current = cache.get(f.server); check(current != null && current.healthy(), "The real selected calendar has an existing native owner");
            var future = current.save(new CompoundTag(), f.level.registryAccess()); future.putInt("schema", 99);
            var quarantined = CalendarPreferencesSavedData.load(future, f.level.registryAccess());
            try {
                cache.put(f.server, quarantined); checkDenied();
                check(!CalendarPreferencesServer.hours(f.owner.player.createCommandSourceStack(), 0, 0,
                                CalendarPreferences.Service.PUBLIC_TRANSPORT, null).accepted()
                                && future.equals(quarantined.save(new CompoundTag(), f.level.registryAccess())),
                        "A disclosed future-format policy denies new public tickets and preserves its exact raw owner without read-time reset");
            } finally { cache.put(f.server, current); }
            report.put("quarantine_control", "Detached future-format native loader result temporarily installed for refusal only; no current file is overwritten");
        }

        void snapshot(String name) throws Exception {
            f.society.data.setDirty(); f.server.saveEverything(false, true, true); IOUtilities.waitUntilIOWorkerComplete();
            var root = f.server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize(); var target = directory.resolve(name); Files.createDirectory(target);
            var files = new LinkedHashMap<String, String>();
            for (String relative : List.of("level.dat", "data/hunter_society.dat", "data/" + CalendarPreferencesSavedData.NAME + ".dat",
                    "data/" + LivingTimeSavedData.NAME + ".dat", "data/huntersgates_countries.dat",
                    "playerdata/" + f.owner.player.getUUID() + ".dat", "playerdata/" + f.other.player.getUUID() + ".dat")) {
                var original = root.resolve(relative); check(Files.isRegularFile(original), "Original native owner file exists: " + relative);
                var copy = target.resolve(relative); Files.createDirectories(copy.getParent()); Files.copy(original, copy, StandardCopyOption.COPY_ATTRIBUTES); files.put(relative, sha(copy));
            }
            if (body != null) {
                // Original entity serialization is an observation of this already-created live body; it is never loaded into gameplay.
                var nativeBody = new CompoundTag(); body.saveWithoutId(nativeBody);
                nativeBody.putString("id", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString());
                NbtIo.writeCompressed(nativeBody, target.resolve("observed-native-body.nbt")); files.put("observed-native-body.nbt", sha(target.resolve("observed-native-body.nbt")));
            }
            var clock = LivingTimeServer.status(f.server); var local = CalendarLocalTime.at(clock.position(), 0);
            var row = new LinkedHashMap<String, Object>(); row.put("game_time", now()); row.put("native_cycle", f.society.data.getSimulationCycle());
            row.put("local_day", local.civilDay()); row.put("local_minute", local.minute()); row.put("calendar_open", open());
            row.put("clock_enabled", clock.enabled()); row.put("files", files); phases.put(name, row); write();
        }

        @SuppressWarnings("unchecked") void reopen(String name) throws Exception {
            var reader = new DimensionDataStorage(directory.resolve(name).resolve("data").toFile(), DataFixers.getDataFixer(), f.level.registryAccess());
            var field = HunterSocietySavedData.class.getDeclaredField("FACTORY"); field.setAccessible(true);
            var factory = (SavedData.Factory<HunterSocietySavedData>) field.get(null);
            var nativeData = reader.get(factory, "hunter_society");
            var calendar = reader.get(new SavedData.Factory<>(CalendarPreferencesSavedData::unreadableFile, CalendarPreferencesSavedData::load, null), CalendarPreferencesSavedData.NAME);
            var restored = nativeData == null ? null : (SocietyServicesCarrier) (Object) nativeData;
            check(restored != null && restored.hg$getQuarantinedServices() == null && restored.hg$getServices() != null
                            && TransportCodec.encode(state()).equals(TransportCodec.encode(restored.hg$getServices().transport()))
                            && calendar != null && calendar.healthy(f.level.getSeed())
                            && calendar.state().equals(CalendarPreferencesServer.status(f.server).preferences()),
                    "Fresh original SavedData factories reopen exact paid ticket and country-calendar owners from their native files");
            f.society.carrier.hg$setServices(restored.hg$getServices());
            check(state().trip(ticket).equals(restored.hg$getServices().transport().trip(ticket)), "The next real native work pass uses the reopened original ticket owner");
        }

        void finish() throws Exception {
            report.put("status", "pass"); report.put("booked_at", bookedAt); report.put("closed_at", closedAt);
            report.put("boarded_at", boardAt); report.put("finished_at", finishedAt); report.put("observed_native_ticks", ticks);
            report.put("physical_distance_moved", distanceMoved); report.put("maximum_native_step", maximumStep);
            report.put("final_wallet", PlayerGuildFunds.balance(f.owner.player)); report.put("final_ticket_status", trip().status().name());
            write(); System.out.println("HG_TRANSPORT_CALENDAR_NATIVE case=" + report.get("case") + " status=pass ticket=" + ticket
                    + " fare=" + fare + " ticks=" + ticks + " native_distance=" + distanceMoved + " phases=" + phases.keySet());
            close(); helper.succeed();
        }
        boolean open() { return TransportCalendar.atDeparture(f.server, f.origin.id()).open(); }
        long now() { return f.level.getGameTime(); }
        TransportState state() { return TransportService.state(f.server); }
        Trip trip() { return state().trip(ticket); }
        void check(boolean condition, String message) { helper.assertTrue(condition, message); }
        String stateDescription() { return "time=" + now() + " ticket=" + (ticket == null ? null : trip()) + " open=" + open()
                + " body=" + (body == null ? null : body.position()) + " player=" + f.owner.player.position(); }
        void write() throws Exception { Files.writeString(directory.resolve("result.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n"); }
        void failure(Throwable failure) { try { report.put("status", "failed"); report.put("failure", failure.toString()); report.put("last_state", stateDescription()); write(); } catch (Exception ignored) {} }
        @Override public void close() { if (closed) return; closed = true; f.close(); }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture society;
        final ServerLevel level;
        final MinecraftServer server;
        final List<Long> forced = new ArrayList<>();
        final Set<Long> chunks = new TreeSet<>();
        TestHunters owner, other;
        NativeSocietyCalendarGameTests.OwnerPolicy policy;
        InfrastructurePlan.Facility origin, destination;
        InfrastructureSavedData infrastructure;
        RoadConstructionSavedData roadData;
        RoadConstructionPlan roadPlan;
        RoadVehicleRoute.Path physicalPath;
        Map<ServerLevel, Object> roads, signals;
        Object previousRoads, previousSignals;
        boolean closed;

        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper, boolean journey) throws Exception {
            this.helper = helper; society = new NativeSocietyCityLifeGameTests.Fixture(helper, false); level = society.level; server = level.getServer();
            try {
                var countries = CountryServer.data(server);
                check(countries.healthy() && countries.state().seed() == level.getSeed(), "The original native country owner is healthy and belongs to this world");
                var country = countries.state().country(0); var bounds = country.bounds();
                int x = (bounds.minX() + bounds.maxX()) / 2 + (journey ? -128 : 128), z = (bounds.minZ() + bounds.maxZ()) / 2;
                var generated = RoadFurnitureGameTests.fixture(level.getSeed(), x, z);
                var router = new RoadVehicleRoute(generated.road()); RoadVehicleRoute.Path selected = null;
                var candidates = generated.infrastructure().facilities().stream().filter(f -> f.kind().outdoor()
                        && country.bounds().contains(f.entrance().getX(), f.entrance().getZ())).sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).toList();
                for (var from : candidates) for (var to : candidates) {
                    if (from == to || from.entrance().distSqr(to.entrance()) < 48 * 48) continue;
                    var path = router.route(new Point(from.entrance().getX(), from.entrance().getZ()),
                            new Point(to.entrance().getX(), to.entrance().getZ())).orElse(null);
                    if (path != null && path.distance() >= 80 && path.distance() <= 512 && (selected == null || path.distance() < selected.distance())) {
                        origin = from; destination = to; selected = path;
                    }
                }
                check(selected != null, "The original fixture road kernel supplies two physical public endpoints inside one actual country");
                var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class); constructor.setAccessible(true);
                var plan = (InfrastructurePlan) constructor.newInstance(level.getSeed(), generated.cities().fingerprint(), generated.graph().fingerprint(),
                        List.of(origin, destination), List.of(), List.of());
                roadPlan = generated.road(); physicalPath = selected;
                var furniture = RoadFurniturePlan.create(roadPlan, plan, generated.graph(), generated.countries());
                infrastructure = InfrastructureSavedData.create(plan); roadData = RoadConstructionSavedData.create(roadPlan, furniture);
                chunks.addAll(RoadConstructionServer.requiredChunks(selected.points()));
                for (var facility : List.of(origin, destination)) for (int cx = facility.footprint().minX() >> 4; cx <= facility.footprint().maxX() >> 4; cx++)
                    for (int cz = facility.footprint().minZ() >> 4; cz <= facility.footprint().maxZ() >> 4; cz++) chunks.add(ChunkPos.asLong(cx, cz));
                var pathPoints = selected.points();
                for (var signal : furniture.snapshot().signals()) if (pathPoints.stream().anyMatch(p ->
                        Math.abs(p.x() - signal.junction().x()) <= 32 && Math.abs(p.z() - signal.junction().z()) <= 32))
                    for (var head : signal.heads()) chunks.add(ChunkPos.asLong(head.point().x() >> 4, head.point().z() >> 4));
                check(chunks.size() <= 96, "The explicit native road fixture has a bounded loaded footprint");
                int substrateMinimum = Math.min(64, Math.min(origin.minimumY(), destination.minimumY()) - 1);
                int substrateMaximum = 70;
                check(substrateMinimum > level.getMinBuildHeight() && substrateMaximum < level.getMaxBuildHeight()
                                && substrateMaximum - substrateMinimum < 16,
                        "The disclosed terrain substrate stays within sixteen native block layers");
                System.out.println("HG_TRANSPORT_CALENDAR_FOUNDATION case=" + (journey ? "physical-journey" : "closed-refund")
                        + " substrate_min=" + substrateMinimum + " substrate_max=" + substrateMaximum
                        + " origin=" + origin.id() + " origin_min=" + origin.minimumY()
                        + " destination=" + destination.id() + " destination_min=" + destination.minimumY());
                for (long key : chunks) {
                    var position = new ChunkPos(key);
                    if (!level.getForcedChunks().contains(key)) { level.setChunkForced(position.x, position.z, true); forced.add(key); }
                    var proto = RoadFurnitureGameTests.chunk(level, position);
                    // The road-only helper supplies one Y70 layer. Facilities extend below it;
                    // provide declared fixture terrain before either original writer runs.
                    for (int bx = position.getMinBlockX(); bx <= position.getMaxBlockX(); bx++) for (int bz = position.getMinBlockZ(); bz <= position.getMaxBlockZ(); bz++)
                        for (int by = substrateMinimum; by < substrateMaximum; by++)
                            proto.setBlockState(new BlockPos(bx, by, bz), Blocks.STONE.defaultBlockState(), false);
                    RoadConstruction.build(proto, generated.road());
                    for (var facility : plan.atChunk(position.x, position.z)) {
                        var footprint = facility.footprint();
                        for (int bx = Math.max(footprint.minX(), position.getMinBlockX()); bx <= Math.min(footprint.maxX(), position.getMaxBlockX()); bx++)
                            for (int bz = Math.max(footprint.minZ(), position.getMinBlockZ()); bz <= Math.min(footprint.maxZ(), position.getMaxBlockZ()); bz++) {
                                var anchor = new BlockPos(bx, facility.minimumY() - 1, bz); var state = proto.getBlockState(anchor);
                                check(state.isSolidRender(proto, anchor) && state.getFluidState().isEmpty() && !state.hasBlockEntity(),
                                        "Original facility preflight has a real solid fixture anchor at " + anchor);
                            }
                    }
                    InfrastructureGeneration.build(proto, plan); RoadFurnitureGeneration.build(proto, generated.road(), furniture, level.registryAccess());
                    if (plan.reservesChunk(position.x, position.z)) check(proto.hasData(InfrastructureServer.CHUNK_PROOF)
                                    && plan.fingerprint().equals(proto.getData(InfrastructureServer.CHUNK_PROOF)),
                            "The unchanged original facility writer commits its own exact generation proof");
                    int highest = Math.max(86, Math.max(origin.maximumY(), destination.maximumY()) + 2);
                    for (int bx = position.getMinBlockX(); bx <= position.getMaxBlockX(); bx++) for (int bz = position.getMinBlockZ(); bz <= position.getMaxBlockZ(); bz++)
                        for (int by = substrateMinimum; by <= highest; by++) {
                            var at = new BlockPos(bx, by, bz); level.setBlock(at, proto.getBlockState(at), 2);
                            var source = proto.getBlockEntity(at); var live = level.getBlockEntity(at);
                            if (source != null && live != null) live.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                        }
                    if (generated.road().reservesChunk(position.x, position.z)) {
                        roadData.markComplete(position.x, position.z, generated.road()); level.getChunk(position.x, position.z).setData(RoadConstructionServer.CHUNK_PROOF, generated.road().fingerprint());
                    }
                    if (plan.reservesChunk(position.x, position.z)) infrastructure.markComplete(position.x, position.z);
                }
                for (var facility : List.of(origin, destination)) {
                    var anchor = new BlockPos(facility.entrance().getX(), facility.minimumY() - 1, facility.entrance().getZ());
                    var floor = facility.entrance().below(); var terminal = facility.terminal();
                    boolean supported = level.getBlockState(anchor).isSolidRender(level, anchor);
                    boolean placed = level.getBlockState(floor).equals(ModernFacilityTemplates.block(facility, floor.getX(), floor.getY(), floor.getZ()))
                            && level.getBlockState(terminal).equals(ModernFacilityTemplates.block(facility, terminal.getX(), terminal.getY(), terminal.getZ()));
                    System.out.println("HG_TRANSPORT_CALENDAR_FOUNDATION facility=" + facility.id() + " minimum_y=" + facility.minimumY()
                            + " anchor=" + anchor + " solid=" + supported + " original_placement=" + placed + " complete=" + infrastructure.ready(facility.id()));
                    check(supported && placed && infrastructure.ready(facility.id()),
                            "Actual original foundation, public floor and terminal exist before any ticket or clock observation");
                }
                society.active.put(level, infrastructure); society.state.bind(plan.fingerprint());
                for (var facility : plan.facilities()) society.state.registerFacility(facility.id(), facility.kind().name(), facility.countryId(), facility.cityId(), facility.address());
                var field = RoadConstructionServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true); roads = (Map<ServerLevel, Object>) field.get(null); previousRoads = roads.get(level);
                var active = Class.forName(RoadConstructionServer.class.getName() + "$Active").getDeclaredConstructor(RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class); active.setAccessible(true);
                roads.put(level, active.newInstance(generated.road(), roadData, new RoadConstructionServer.Diagnostics(true, 0, 0)));
                field = RoadFurnitureServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true); signals = (Map<ServerLevel, Object>) field.get(null); previousSignals = signals.get(level);
                RoadFurnitureServer.initialize(level, generated.road(), furniture);
                for (long key : chunks) RoadFurnitureServer.loadedChunk(level, ChunkPos.getX(key), ChunkPos.getZ(key));
                owner = TestHunters.unawakened(helper); other = TestHunters.opposing(helper);
                for (var actor : List.of(owner, other)) {
                    actor.observeNativePresences(); actor.observeNativePlayerTicks(); actor.player.setGameMode(GameType.SURVIVAL); actor.state().golds = 1000;
                }
                policy = new NativeSocietyCalendarGameTests.OwnerPolicy(owner.player); policy.offset(0, 0);
            } catch (Exception | Error failure) { close(); throw failure; }
        }

        void positionTravelers() {
            var waiting = new ArrayList<Vec3>();
            var initial = physicalPath.sample(0, 2); var nativePickup = new Vec3(initial.x(), initial.y(), initial.z());
            // A bounded actual collision/road survey chooses disclosed waiting positions before any ticket or vehicle exists.
            for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
                int x = origin.entrance().getX() + dx, z = origin.entrance().getZ() + dz;
                var surface = roadPlan.surface(x, z).orElse(null); if (surface == null) continue;
                var candidate = new Vec3(x + .5, surface.surfaceY(), z + .5);
                var box = new net.minecraft.world.phys.AABB(candidate.x - .3, candidate.y, candidate.z - .3,
                        candidate.x + .3, candidate.y + 1.8, candidate.z + .3);
                if (candidate.distanceToSqr(nativePickup) < 25 || candidate.distanceToSqr(nativePickup) > 10 * 10
                        || candidate.distanceToSqr(Vec3.atCenterOf(origin.entrance())) > 20 * 20
                        || candidate.distanceToSqr(Vec3.atCenterOf(origin.terminal())) > 20 * 20 || !level.noCollision(box)
                        || level.getBlockState(BlockPos.containing(candidate.x, candidate.y - .05, candidate.z)).getCollisionShape(level,
                                BlockPos.containing(candidate.x, candidate.y - .05, candidate.z)).isEmpty()) continue;
                if (waiting.stream().noneMatch(existing -> existing.distanceToSqr(candidate) < 9)) waiting.add(candidate);
            }
            check(waiting.size() >= 2, "The original physical road has two safe nearby waiting positions outside the native vehicle pickup volume");
            for (int i = 0; i < 2; i++) {
                var actor = i == 0 ? owner : other; var at = waiting.get(i);
                actor.player.connection.teleport(at.x, at.y, at.z, 0, 0); actor.acknowledgeNativeTeleports();
                check(server.getPlayerList().getPlayer(actor.player.getUUID()) == actor.player
                                && actor.player.distanceToSqr(Vec3.atCenterOf(origin.entrance())) < 24 * 24
                                && server.getConnection().getConnections().stream().anyMatch(connection -> connection.getPacketListener() == actor.player.connection),
                        "Actual logged-in native connection and emitted teleport acknowledgement locate the canonical traveler");
            }
        }
        void hours(boolean open) {
            int minute = CalendarLocalTime.at(LivingTimeServer.status(server).position(), 0).minute(); var before = LivingTimeServer.status(server); long elapsed = level.getGameTime();
            policy.hours(0, CalendarPreferences.Service.PUBLIC_TRANSPORT,
                    new CalendarPreferences.OpeningWindow(127, (minute + (open ? 0 : 600)) % 1440, (minute + (open ? 300 : 660)) % 1440));
            check(elapsed == level.getGameTime() && before.equals(LivingTimeServer.status(server)), "Only admission policy changes; no original elapsed or solar clock field is advanced");
        }
        boolean ready() { return chunks.stream().allMatch(key -> level.areEntitiesLoaded(key)
                && level.isPositionEntityTicking(new BlockPos(ChunkPos.getX(key) * 16 + 8, origin.groundY() + 1, ChunkPos.getZ(key) * 16 + 8))); }
        void check(boolean condition, String message) { helper.assertTrue(condition, message); }
        @Override public void close() {
            if (closed) return; closed = true;
            try {
                var state = TransportService.state(server);
                if (state != null) for (var registration : List.copyOf(state.vehicles())) {
                    var entity = level.getEntity(registration.entityId());
                    if (entity instanceof AutomobileEntity auto) { auto.ejectPassengers(); auto.hitboxes.forEach(Entity::discard); auto.discard(); }
                }
                if (policy != null) policy.close();
            } finally {
                if (owner != null) owner.close(); if (other != null) other.close();
                if (roads != null) { if (previousRoads == null) roads.remove(level); else roads.put(level, previousRoads); }
                if (signals != null) { if (previousSignals == null) signals.remove(level); else signals.put(level, previousSignals); }
                for (long key : forced) level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false);
                TransportService.stopped(server); society.close();
            }
        }
    }

    private static String sha(Path path) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
    }
    private NativeTransportCalendarGameTests() {}
}
