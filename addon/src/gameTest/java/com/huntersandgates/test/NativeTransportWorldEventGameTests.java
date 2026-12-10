package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import io.github.foundationgames.automobility.entity.HitboxEntity;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native collision hitboxes and the existing cargo/road/payment recovery owners. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportWorldEventGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void passiveObserverIsolationCannotProtectOtherActorsHazardsOrPaidCustomerState(GameTestHelper helper) {
        var active=new java.util.concurrent.atomic.AtomicBoolean(true);
        com.huntersandgates.test.client.ModernObserverProtection guard;
        String property="huntersgates.modernSmoke",previous=System.getProperty(property);
        // Construct the same test-only registered handler in a headless native
        // fixture; restore the selection property before any damage observation.
        try {System.setProperty(property,"true");guard=new com.huntersandgates.test.client.ModernObserverProtection(active::get);}
        finally {if(previous==null)System.clearProperty(property);else System.setProperty(property,previous);}
        try(var observer=TestHunters.unawakened(helper);var other=TestHunters.unawakened(helper)) {
            var player=observer.player;var mob=EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(mob!=null,"Original native mob source is required");
            guard.begin(player,com.huntersandgates.test.client.ModernObserverProtection.Phase.MUNICIPAL_INITIAL);
            float health=player.getHealth();
            var incoming=new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(player.damageSources().mobAttack(mob),2));
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(incoming);
            helper.assertTrue(incoming.isCanceled()&&((Number)guard.snapshot().get("cancelled_mob_damage_events")).longValue()==1,
                    "The real registered filter must isolate exactly its noncombat observer");
            // Exercise the same callback with native events directly so other
            // integrations' legitimate cancellations are not attributed to it.
            var foreign=new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(other.player,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(player.damageSources().mobAttack(mob),2));
            guard.incoming(foreign);helper.assertTrue(!foreign.isCanceled(),"Another native actor is never protected");
            var worker=EntityType.VILLAGER.create(helper.getLevel());helper.assertTrue(worker!=null,"A native NPC is required");
            var npc=new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(worker,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(player.damageSources().mobAttack(mob),2));
            guard.incoming(npc);helper.assertTrue(!npc.isCanceled(),"Native employees remain outside observer isolation");
            for(var source:List.of(player.damageSources().fall(),player.damageSources().drown(),
                    player.damageSources().generic(),player.damageSources().playerAttack(other.player))) {
                var event=new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(source,2));
                guard.incoming(event);helper.assertTrue(!event.isCanceled(),"World hazards and player damage remain authoritative");
            }
            helper.assertTrue(player.getHealth()==health&&!player.isInvulnerable()&&!player.getAbilities().invulnerable
                    &&!player.isCreative()&&!player.isSpectator(),"Isolation must not heal or grant native abilities");
            guard.end(player);
            var after=new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(player.damageSources().mobAttack(mob),2));
            guard.incoming(after);helper.assertTrue(!after.isCanceled()&&!guard.activeFor(player),"Paid customer state is outside the guard");
            guard.begin(player,com.huntersandgates.test.client.ModernObserverProtection.Phase.MUNICIPAL_BEFORE_GROCERY);
            active.set(false);
            var expired=new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(player.damageSources().mobAttack(mob),2));
            guard.incoming(expired);helper.assertTrue(!expired.isCanceled(),"The original fixture deadline immediately disables isolation");
            helper.assertTrue(((List<?>)guard.snapshot().get("completed_phases")).size()==1,
                    "The original completed municipal phase and its attack receipts remain retained");
        } finally {active.set(false);guard.abandon();}
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "huntersgates_native_incident_clearance")
    public static void storedOriginalIncidentReleasesOnlyItsClosureWithoutCivicFacilities(GameTestHelper helper) throws Exception {
        var f = new NativeTransportRecoveryGameTests.Fixture(helper); var level = f.level; var life = f.society.state;
        try {
            var plan = InfrastructureServer.planFor(level).orElseThrow();
            var process = CityLifeService.class.getDeclaredMethod("processIncidents", net.minecraft.server.MinecraftServer.class,
                    CityLifeState.class, long.class, InfrastructurePlan.class, int.class);
            process.setAccessible(true);
            int[] ticks = {0}, published = {-1}; boolean[] done = {false};
            helper.onEachTick(() -> {
                if (done[0]) return;
                try {
                    if (++ticks[0] > 2300) helper.fail("Stored-original clearance fixture did not finish: " + f.chunkReadinessObservation());
                    var state = TransportService.state(level.getServer());
                    if (published[0] < 0) {
                        if (!f.entityChunksReady()) return;
                        // Supply one explicit initial registration; the decisive post-incident storage below uses the real owner API.
                        state.registerVehicle(new Vehicle(f.vehicle, new Actor(ActorKind.PLAYER, f.owner.player.getUUID()),
                                "huntersgates:delivery_van", f.garage.id(), VehicleStatus.STORED, f.entity,
                                null, null, -1, 2400, true, Set.of(), 1234, 47, ""));
                        f.owner.player.setPos(Vec3.atBottomCenterOf(f.garage.entrance()));
                        f.intruder.player.setPos(f.owner.player.position().add(1, 0, 0));
                        helper.assertTrue(RoadTrafficServer.collect(f.owner.player, f.vehicle).ok(),
                                "The authorized owner collects the one registered native vehicle at its real completed garage");
                        f.original = (AutomobileEntity) level.getEntity(f.entity);
                        helper.assertTrue(f.original != null && !f.original.isRemoved(), "The production collector published the original native UUID");
                        f.original.setRearAttachment(io.github.foundationgames.automobility.automobile.attachment.RearAttachmentType.CHEST);
                        ((Container) f.original.getRearAttachment()).setItem(0, f.cargo.copy());
                        f.assertCargo(helper, f.original); published[0] = ticks[0]; return;
                    }
                    if (ticks[0] < published[0] + 12) return;
                    helper.assertTrue(life.properties().stream().noneMatch(p -> Set.of("SCHOOL", "GOVERNMENT", "HOTEL",
                                    "HOSPITAL", "CLINIC", "POLICE").contains(p.kind())),
                            "The valid parking-only city has no published shelter, medical or police facility");
                    // This is a supplied native component event, not a claim about the earlier rendered journey's cause.
                    actualCollision(helper, f);
                    UUID incidentId = f.original.getPersistentData().getUUID(CityDisasterService.ACCIDENT);
                    var incident = life.incident(incidentId);
                    helper.assertTrue(incident != null && incident.source().equals("native-vehicle:" + f.vehicle)
                                    && incident.status() == IncidentStatus.REPORTED && !incident.nativeResolved(),
                            "The actual native collision belongs to the same original registration and remains unresolved");
                    long cycle = CityLifeService.cycle(level.getServer());
                    long ownerFunds = PlayerGuildFunds.balance(f.owner.player), intruderFunds = PlayerGuildFunds.balance(f.intruder.player);
                    long cityFunds = life.totalGold(), transportFunds = state.revenue(f.garage.countryId());
                    process.invoke(null, level.getServer(), life, cycle, plan, 2);
                    Set<String> own = rawIncidentClosures(state);
                    String ownPrefix = "incident/" + incidentId + "/";
                    helper.assertTrue(!own.isEmpty() && own.stream().allMatch(s -> s.startsWith(ownPrefix))
                                    && !incident.nativeResolved() && level.getEntity(f.entity) == f.original
                                    && state.vehicle(f.vehicle).status() == VehicleStatus.PARKED,
                            "Missing civic facilities cannot resolve or remove the still-loaded original vehicle");
                    String cell = RoadVehicleRoute.cell(f.original.getBlockX(), f.original.getBlockZ());
                    Set<String> independent = Set.of("manual/" + cell, "incident/" + UUID.randomUUID() + "/" + cell);
                    independent.forEach(s -> state.closeRoad(s, true));
                    Set<String> all = new HashSet<>(own); all.addAll(independent);
                    helper.assertTrue(rawIncidentClosures(state).equals(all), "The exact independent raw closure owners coexist with this incident");
                    helper.assertTrue(!RoadTrafficServer.store(f.intruder.player, f.vehicle).ok()
                                    && level.getEntity(f.entity) == f.original && !incident.nativeResolved(),
                            "An unauthorized person cannot manufacture the native clearance predicate");
                    f.assertCargo(helper, f.original);
                    long generation = f.original.getPersistentData().getLong("huntersgates_generation");
                    CompoundTag originalContents = AutomobilityAdapter.capture(f.original);
                    helper.assertTrue(RoadTrafficServer.store(f.owner.player, f.vehicle).ok(),
                            "The real authorized storage path captures and removes the post-incident original without a position reset");
                    var stored = state.vehicle(f.vehicle); var savedBody = TagParser.parseTag(stored.nativeData());
                    helper.assertTrue(stored.status() == VehicleStatus.STORED && stored.entityId().equals(f.entity)
                                    && savedBody.equals(originalContents) && savedBody.hasUUID("UUID") && savedBody.getUUID("UUID").equals(f.entity)
                                    && savedBody.getCompound("NeoForgeData").getUUID(AutomobilityAdapter.VEHICLE_TAG).equals(f.vehicle)
                                    && generation >= 1 && savedBody.getCompound("NeoForgeData").getLong("huntersgates_generation") == generation
                                    && level.getEntity(f.entity) == null && f.original.isRemoved() && !savedBody.contains("HuntersGatesRecovery"),
                            "Actual garage storage retains the exact UUID, registration, native generation, complete cargo and components, with no paid-tow substitute");
                    f.assertNoDrops(helper);
                    process.invoke(null, level.getServer(), life, cycle, plan, 2);
                    helper.assertTrue(incident.status() == IncidentStatus.REPORTED && incident.shelter().isEmpty()
                                    && incident.hospital().isEmpty() && incident.responder().isEmpty()
                                    && incident.workers().isEmpty() && incident.affected().isEmpty()
                                    && rawIncidentClosures(state).containsAll(independent)
                                    && PlayerGuildFunds.balance(f.owner.player) == ownerFunds && PlayerGuildFunds.balance(f.intruder.player) == intruderFunds
                                    && life.totalGold() == cityFunds && state.revenue(f.garage.countryId()) == transportFunds,
                            "The stored-original resolution check neither invents civic care nor changes funds or independent closure owners");
                    System.out.println("HG_NATIVE_INCIDENT_CLEARANCE stored_original=true body_absent=true generation=" + generation
                            + " native_resolved=" + incident.nativeResolved() + " civic_status=" + incident.status()
                            + " shelter_empty=" + incident.shelter().isEmpty() + " hospital_empty=" + incident.hospital().isEmpty()
                            + " responder_empty=" + incident.responder().isEmpty() + " raw_own_before=" + own.size()
                            + " raw_after=" + rawIncidentClosures(state).size() + " funds_unchanged=true independent_owners_preserved=true");
                    helper.assertTrue(incident.nativeResolved(),
                            "The existing native-clearance predicate must resolve the genuinely stored original despite missing civic facilities");
                    helper.assertTrue(rawIncidentClosures(state).equals(independent),
                            "Native resolution releases only its exact raw closure prefix while civic care remains pending and every independent owner remains");
                    long revision = state.changes();
                    process.invoke(null, level.getServer(), life, cycle, plan, 2);
                    helper.assertTrue(state.changes() == revision && state.vehicle(f.vehicle) == stored
                                    && rawIncidentClosures(state).equals(independent) && level.getEntity(f.entity) == null
                                    && PlayerGuildFunds.balance(f.owner.player) == ownerFunds && PlayerGuildFunds.balance(f.intruder.player) == intruderFunds
                                    && life.totalGold() == cityFunds && state.revenue(f.garage.countryId()) == transportFunds,
                            "Repeated ordinary incident processing cannot recreate the car, change stored cargo, spend funds or release another owner's closure");
                    done[0] = true; f.close(); helper.succeed();
                } catch (Exception | Error failure) { done[0] = true; f.close(); rethrow(failure); }
            });
        } catch (Exception | Error failure) { f.close(); rethrow(failure); }
    }

    @SuppressWarnings("unchecked")
    private static Set<String> rawIncidentClosures(TransportState state) throws ReflectiveOperationException {
        var field = TransportState.class.getDeclaredField("closedRoadEdges"); field.setAccessible(true);
        return Set.copyOf((Set<String>) field.get(state));
    }
    @GameTest(template = "empty", timeoutTicks = 2400, batch = "huntersgates_native_incident_private")
    public static void nativeCollisionCreatesOneIncidentAndAuthorizedNpcRecoveryPreservesCargoAndOtherClosures(GameTestHelper helper) throws Exception {
        var f = new NativeTransportRecoveryGameTests.Fixture(helper); prepareCollisionScene(f); var life = f.society.state; var level = f.level;
        life.registerFacility("incident/households", "APARTMENT", f.garage.countryId(), f.garage.cityId(), "Native incident fixture residents");
        var citizen = life.civilians().stream().filter(c -> c.job() != Job.STUDENT).findFirst().orElseThrow();
        Actor account = new Actor(ActorKind.CIVILIAN, citizen.id());
        UUID[] incidentId = {null}; int[] ticks = {0}, published = {-1}, accepted = {-1}; boolean[] done = {false}; long[] paid = {0};
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                if (++ticks[0] > 2300) helper.fail("Native incident recovery did not reach its real stored outcome");
                if (published[0] < 0) {
                    if (!f.entityChunksReady()) return;
                    f.publish(helper, "huntersgates:delivery_van", account); published[0] = ticks[0]; return;
                }
                var state = TransportService.state(level.getServer());
                if (incidentId[0] == null && ticks[0] >= published[0] + 12) {
                    actualCollision(helper, f); incidentId[0] = f.original.getPersistentData().getUUID(CityDisasterService.ACCIDENT);
                    helper.assertTrue(life.incidents().size() == 1 && life.incident(incidentId[0]).source().equals("native-vehicle:" + f.vehicle),
                            "The native foreign-hitbox collision creates one persistent incident tied to the registered vehicle");
                    return;
                }
                if (incidentId[0] == null) return;
                if (accepted[0] < 0) {
                    AutomobilityAdapter.halt(f.original);
                    if (Math.abs(f.original.getHSpeed()) > .02 || f.original.getDeltaMovement().horizontalDistanceSqr() > .0004) return;
                    helper.assertTrue(f.original.getPassengers().isEmpty(), "The native NPC collision scene has no unrelated unbooked occupant: " + f.original.getPassengers());
                    String cell = RoadVehicleRoute.cell(f.garage.entrance().getX(), f.garage.entrance().getZ());
                    String own = "incident/" + incidentId[0] + "/" + cell, another = "incident/" + UUID.randomUUID() + "/" + cell;
                    state.closeRoad(own, true);
                    var quote = VehicleRecoveryService.quoteIncidentRecovery(level, account, f.vehicle, f.garage.id(), incidentId[0]);
                    helper.assertTrue(quote.available(), "The authenticated recovery can enter its own incident perimeter: " + quote.message());
                    state.closeRoad(another, true);
                    helper.assertTrue(!VehicleRecoveryService.quoteIncidentRecovery(level, account, f.vehicle, f.garage.id(), incidentId[0]).available(),
                            "A different incident on the same road remains closed to this tow");
                    state.closeRoad(another, false); state.closeRoad(cell, true);
                    helper.assertTrue(!VehicleRecoveryService.quoteIncidentRecovery(level, account, f.vehicle, f.garage.id(), incidentId[0]).available(),
                            "A manual closure cannot be bypassed by presenting a legitimate incident identity");
                    state.closeRoad(cell, false);
                    helper.assertTrue(!VehicleRecoveryService.requestIncidentRecovery(level, new Actor(ActorKind.CIVILIAN, UUID.randomUUID()),
                                    f.vehicle, f.garage.id(), incidentId[0], quote.fare()).ok(), "A forged NPC cannot spend or tow the real owner's vehicle");
                    long balance = citizen.gold(); paid[0] = quote.fare();
                    helper.assertTrue(VehicleRecoveryService.requestIncidentRecovery(level, account, f.vehicle, f.garage.id(), incidentId[0], quote.fare()).ok()
                                    && citizen.gold() == balance - quote.fare() && state.vehicle(f.vehicle).status() == VehicleStatus.RECOVERING
                                    && level.getEntity(f.entity) == null && f.original.isRemoved(),
                            "One native pickup charges the existing finite civilian balance and escrows the exact loaded automobile");
                    helper.assertTrue(!state.closedRoadEdges().contains(cell), "Only the dispatched incident closure is cleared after actual native pickup");
                    CityDisasterService.advance(level, life, life.incident(incidentId[0]));
                    helper.assertTrue(!life.incident(incidentId[0]).nativeResolved(), "A pending paid tow is not falsely reported as a completed garage recovery");
                    f.assertNoDrops(helper);
                    var copy = (SocietyServicesCarrier) (Object) NativeSocietyCityLifeGameTests.load(
                            f.society.data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                    helper.assertTrue(copy.hg$getServices().transport().vehicle(f.vehicle).nativeData().equals(state.vehicle(f.vehicle).nativeData())
                                    && copy.hg$getServices().cityLife().incident(incidentId[0]).source().equals("native-vehicle:" + f.vehicle),
                            "Native save/load preserves the same incident, native cargo data and recovery context");
                    accepted[0] = ticks[0]; return;
                }
                if (state.vehicle(f.vehicle).status() == VehicleStatus.STORED) {
                    CityDisasterService.advance(level, life, life.incident(incidentId[0]));
                    helper.assertTrue(life.incident(incidentId[0]).nativeResolved() && state.vehicle(f.vehicle).entityId().equals(f.entity)
                                    && level.getEntity(f.entity) == null && citizen.gold() == 200 - paid[0],
                            "Actual native storage clears the incident without another fee or a duplicate world body");
                    var stored = AutomobilityAdapter.restore(level, f.entity, TagParser.parseTag(state.vehicle(f.vehicle).nativeData()),
                            Vec3.atBottomCenterOf(f.garage.entrance()));
                    f.assertCargo(helper, stored); stored.discard(); f.assertNoDrops(helper);
                    done[0] = true; f.close(); helper.succeed();
                }
            } catch (Exception | Error failure) { done[0] = true; f.close(); rethrow(failure); }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 2400, batch = "huntersgates_native_incident_public")
    public static void realPublicBusCrashRequiresPaidAttendedRecoveryAndRefundsPassengersBesideOriginalVehicle(GameTestHelper helper) throws Exception {
        var f = new NativeTransportRecoveryGameTests.Fixture(helper); prepareCollisionScene(f); var level = f.level; var life = f.society.state;
        var plan = InfrastructureServer.planFor(level).orElseThrow();
        var police = plan.facilities().stream().filter(p -> p.kind() == FacilityKind.POLICE && p.countryId() == f.garage.countryId() && p.cityId() == f.garage.cityId()).findFirst().orElseThrow();
        var workshop = plan.facilities().stream().filter(p -> p.kind() == FacilityKind.WORKSHOP && p.countryId() == f.garage.countryId() && p.cityId() == f.garage.cityId()).findFirst().orElseThrow();
        life.registerFacility("incident/public_households", "APARTMENT", f.garage.countryId(), f.garage.cityId(), "Public incident fixture residents");
        life.registerFacility(police.id(), police.kind().name(), police.countryId(), police.cityId(), police.address());
        life.registerFacility(workshop.id(), workshop.kind().name(), workshop.countryId(), workshop.cityId(), workshop.address());
        var responder = life.civilians().stream().filter(c -> c.job() != Job.STUDENT).findFirst().orElseThrow();
        var waiting = life.civilians().stream().filter(c -> !c.id().equals(responder.id())).findFirst().orElseThrow();
        helper.assertTrue(life.employ(responder.id(), police.id()), "The public response uses a real employed police identity");
        int[] ticks = {0}, stage = {0}, published = {-1}; boolean[] done = {false}; UUID[] incidentId = {null}, first = {null}, second = {null}, waitingTicket = {null};
        Vec3 waitingAnchor = Vec3.atBottomCenterOf(f.garage.entrance()).add(0, 0, -4);
        TestHunters[] waitingObserver = {null}; Villager[] waitingView = {null}, responderView = {null};
        long[] funds = {0}, workshopCash = {0}, conserved = {0}, paid = {0};
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                var state = TransportService.state(level.getServer()); long clock = TransportService.clock(level.getServer());
                if (++ticks[0] > 2300) helper.fail("Attended public crash fixture did not finish: stage=" + stage[0]
                        + ", responder=" + level.getEntity(responder.id()) + ", routine=" + responder.routine() + ", personTrip=" + responder.trip()
                        + ", public=" + life.publicBalance(f.garage.countryId()) + ", vehicle=" + state.vehicle(f.vehicle).status()
                        + ", quote=" + (incidentId[0] == null ? "no incident" : VehicleRecoveryService.quoteIncidentRecovery(level,
                                state.vehicle(f.vehicle).owner(), f.vehicle, f.garage.id(), incidentId[0]).message()));
                if (published[0] < 0) {
                    if (!f.entityChunksReady()) return;
                    level.addNewPlayer(f.owner.player); level.addNewPlayer(f.intruder.player);
                    f.publish(helper, "huntersgates:city_bus", new Actor(ActorKind.PUBLIC, new UUID(0, 1))); published[0] = ticks[0]; return;
                }
                if (stage[0] == 0 && ticks[0] >= published[0] + 12) {
                    var roads = RoadConstructionServer.planFor(level).orElseThrow();
                    var path = new RoadVehicleRoute(roads).route(new Point((int)Math.floor(f.pickup.x), (int)Math.floor(f.pickup.z)),
                            new Point(f.garage.entrance().getX(), f.garage.entrance().getZ())).orElseThrow();
                    Route route = new Route("incident/public_bus", "incident/boarding", f.garage.id(), Mode.BUS, f.garage.countryId(), path.distance(),
                            17, 60, 1, ServiceStatus.READY, path.fingerprint(), path.references()); state.register(route);
                    for (var player : List.of(f.owner.player, f.intruder.player)) {
                        Actor account = new Actor(ActorKind.PLAYER, player.getUUID());
                        helper.assertTrue(TransportService.spend(level.getServer(), account, route.fare()), "Each real native passenger pays the original ticket fare");
                        UUID trip = UUID.randomUUID(); state.book(trip, account, Purpose.PERSONAL, List.of(route), clock, "");
                        helper.assertTrue(state.materialize(trip, f.vehicle, clock) && player.startRiding(f.original, true),
                                "Both original passenger identities hold real materialized tickets and native bus seats");
                        if (first[0] == null) first[0] = trip; else second[0] = trip;
                    }
                    Actor waitingAccount = new Actor(ActorKind.CIVILIAN, waiting.id());
                    helper.assertTrue(TransportService.spend(level.getServer(), waitingAccount, route.fare()), "The existing waiting civilian pays from their finite balance");
                    waitingTicket[0] = UUID.randomUUID(); state.book(waitingTicket[0], waitingAccount, Purpose.COMMUTE, List.of(route), clock, "");
                    helper.assertTrue(state.materialize(waitingTicket[0], f.vehicle, clock), "The waiting civilian owns a reserved real bus ticket before physical boarding");
                    set(waiting, "trip", waitingTicket[0]); set(waiting, "destination", f.garage.id());
                    set(waiting, "position", new Position((int)Math.floor(waitingAnchor.x), (int)Math.floor(waitingAnchor.y), (int)Math.floor(waitingAnchor.z)));
                    Villager approaching = EntityType.VILLAGER.create(level); helper.assertTrue(approaching != null, "The waiting civilian has a real native view");
                    approaching.setUUID(waiting.id()); approaching.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
                    approaching.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG, waitingTicket[0]);
                    approaching.setPos(waitingAnchor); approaching.setNoAi(true); approaching.setNoGravity(true);
                    helper.assertTrue(level.addFreshEntity(approaching) && level.getEntity(waiting.id()) == approaching, "The original waiting view exists at its real boarding approach, outside the bus");
                    waitingView[0] = approaching;
                    // Wallet registration alone is not a world observer. Keep this
                    // genuinely visible boarding approach loaded through evacuation.
                    waitingObserver[0] = TestHunters.unawakened(helper);
                    waitingObserver[0].player.setPos(waitingAnchor.add(3, 0, 0));
                    waitingObserver[0].player.getAbilities().invulnerable = true;
                    level.addNewPlayer(waitingObserver[0].player); f.society.registerPlayer(waitingObserver[0].player);
                    actualCollision(helper, f); incidentId[0] = f.original.getPersistentData().getUUID(CityDisasterService.ACCIDENT);
                    installDrive(level, f.entity, first[0], f.vehicle, path); stage[0] = 1; return;
                }
                if (stage[0] == 1) {
                    RoadTrafficServer.tick(level);
                    CityDisasterService.advance(level, life, life.incident(incidentId[0]));
                    if (state.vehicle(f.vehicle).status() != VehicleStatus.PARKED) return;
                    helper.assertTrue(level.getEntity(f.entity) == f.original && state.trip(first[0]).status() == Status.CANCELLED
                                    && state.trip(second[0]).status() == Status.CANCELLED && !f.owner.player.isPassenger() && !f.intruder.player.isPassenger()
                                    && PlayerGuildFunds.balance(f.owner.player) == 10_000 && PlayerGuildFunds.balance(f.intruder.player) == 10_000,
                            "Safe native local evacuation cancels both real tickets and refunds their original wallets before a tow can be funded");
                    helper.assertTrue(f.owner.player.position().distanceToSqr(f.pickup) <= 20 * 20
                                    && f.intruder.player.position().distanceToSqr(f.pickup) <= 20 * 20
                                    && f.owner.player.distanceToSqr(f.intruder.player) > .5,
                            "The same passengers disembark into distinct safe local spaces beside the crash, without reaching their remote destination");
                    helper.assertTrue(!life.incident(incidentId[0]).nativeResolved(), "The parked crashed bus remains a real unresolved incident without an attending recovery responder");
                    var waitingBody = level.getEntity(waiting.id());
                    helper.assertTrue(state.trip(waitingTicket[0]).status() == Status.CANCELLED && waiting.gold() == 200 && waiting.trip() == null
                                    && waitingBody == waitingView[0] && waitingBody.position().distanceToSqr(waitingAnchor) < .01,
                            "The reserved but unboarded civilian receives its exact refund and retains the same original physical anchor instead of being moved to the crash: ticket="
                                    + state.trip(waitingTicket[0]).status() + ", gold=" + waiting.gold() + ", personTrip=" + waiting.trip()
                                    + ", body=" + waitingBody + ", originalRemoved=" + waitingView[0].isRemoved() + ", anchor=" + waitingAnchor
                                    + ", actual=" + (waitingBody == null ? null : waitingBody.position()) + ", saved=" + waiting.position());
                    var incident = life.incident(incidentId[0]);
                    set(responder, "routine", Routine.RESPONDING); set(responder, "location", police.id());
                    set(incident, "responder", police.id()); mutableWorkers(incident).add(responder.id());
                    Villager actual = EntityType.VILLAGER.create(level); helper.assertTrue(actual != null, "Native police body factory exists");
                    actual.setUUID(responder.id()); actual.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
                    actual.setPos(f.original.position().add(0, 0, 8)); actual.setNoAi(true); actual.setNoGravity(true);
                    helper.assertTrue(level.addFreshEntity(actual) && level.getEntity(responder.id()) == actual, "The existing assigned police identity actually attends beside the bus");
                    responderView[0] = actual;
                    funds[0] = life.publicBalance(incident.country()); workshopCash[0] = life.business(workshop.id()).cash();
                    String cell = RoadVehicleRoute.cell(f.garage.entrance().getX(), f.garage.entrance().getZ());
                    String own = "incident/" + incidentId[0] + "/" + cell, unrelated = "incident/" + UUID.randomUUID() + "/" + cell;
                    state.closeRoad(own, true);
                    Actor publicAccount = state.vehicle(f.vehicle).owner();
                    var quote = VehicleRecoveryService.quoteIncidentRecovery(level, publicAccount, f.vehicle, f.garage.id(), incidentId[0]);
                    helper.assertTrue(quote.available(), "The exact stopped public bus obtains a real timed native route: " + quote.message());
                    state.closeRoad(unrelated, true);
                    helper.assertTrue(!VehicleRecoveryService.quoteIncidentRecovery(level, publicAccount, f.vehicle, f.garage.id(), incidentId[0]).available(),
                            "A public recovery cannot cross another incident closure");
                    state.closeRoad(unrelated, false); state.closeRoad(cell, true);
                    helper.assertTrue(!VehicleRecoveryService.quoteIncidentRecovery(level, publicAccount, f.vehicle, f.garage.id(), incidentId[0]).available(),
                            "A public recovery cannot cross a manual road closure");
                    state.closeRoad(cell, false);
                    helper.assertTrue(life.spendPublic(incident.country(), funds[0]), "Fixture exhausts the finite city recovery budget through its existing account");
                    CityDisasterService.advance(level, life, incident);
                    helper.assertTrue(level.getEntity(f.entity) == f.original && state.vehicle(f.vehicle).status() == VehicleStatus.PARKED
                                    && life.business(workshop.id()).cash() == workshopCash[0], "Attendance cannot create money or recover an unfunded bus");
                    helper.assertTrue(life.creditPublic(incident.country(), funds[0]), "Fixture restores the explicitly funded city balance");
                    conserved[0] = life.totalGold(); stage[0] = 2; return;
                }
                if (stage[0] == 2 && level.getGameTime() % 20 == 0) {
                    helper.assertTrue(level.getEntity(responder.id()) == responderView[0] && responderView[0].isAlive(),
                            "The same visible scene responder survives ordinary civic processing independently of the remote station chunk: stationLoaded="
                                    + level.hasChunkAt(police.entrance()));
                    CityDisasterService.advance(level, life, life.incident(incidentId[0]));
                    if (state.vehicle(f.vehicle).status() == VehicleStatus.PARKED) return;
                    helper.assertTrue(state.vehicle(f.vehicle).status() == VehicleStatus.RECOVERING && !life.incident(incidentId[0]).nativeResolved(),
                            "Funded public pickup begins the real saved timed recovery; it cannot create immediate garage storage or clear the incident early");
                    paid[0] = funds[0] - life.publicBalance(f.garage.countryId());
                    helper.assertTrue(paid[0] > 0 && life.business(workshop.id()).cash() == workshopCash[0] + paid[0] && life.totalGold() == conserved[0],
                            "Actual attended pickup transfers one finite public fee to the existing recovery business without minting city money");
                    helper.assertTrue(state.trip(first[0]).status() == Status.CANCELLED && state.trip(second[0]).status() == Status.CANCELLED
                                    && PlayerGuildFunds.balance(f.owner.player) == 10_000 && PlayerGuildFunds.balance(f.intruder.player) == 10_000,
                            "Both actual passenger tickets cancel together and each original native wallet receives exactly its unfinished fare");
                    helper.assertTrue(f.original.isRemoved() && level.getEntity(f.entity) == null && state.vehicle(f.vehicle).entityId().equals(f.entity),
                            "The one original bus is retired only after exact native recovery escrow and refunds commit");
                    f.assertNoDrops(helper); stage[0] = 3; return;
                }
                if (stage[0] == 3 && state.vehicle(f.vehicle).status() == VehicleStatus.STORED) {
                    var recovered = AutomobilityAdapter.restore(level, f.entity, TagParser.parseTag(state.vehicle(f.vehicle).nativeData()), Vec3.atBottomCenterOf(f.garage.entrance()));
                    f.assertCargo(helper, recovered); recovered.discard(); f.assertNoDrops(helper);
                    CityDisasterService.advance(level, life, life.incident(incidentId[0]));
                    helper.assertTrue(life.incident(incidentId[0]).nativeResolved(), "The incident resolves only after the original native bus reaches successful storage");
                    RoadTrafficServer.tick(level);
                    helper.assertTrue(life.publicBalance(f.garage.countryId()) == funds[0] - paid[0] && PlayerGuildFunds.balance(f.owner.player) == 10_000,
                            "A repeated native tick cannot repay fare or charge recovery twice");
                    done[0] = true; if (waitingObserver[0] != null) waitingObserver[0].close(); f.close(); helper.succeed();
                }
            } catch (Exception | Error failure) { done[0] = true; if (waitingObserver[0] != null) waitingObserver[0].close(); f.close(); rethrow(failure); }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 2800, batch = "huntersgates_native_incident_freight")
    public static void crashedNativeFreightRetainsExactParcelUntilTimedRecoveryAndReturnsOnlyAtTheActualGarage(GameTestHelper helper) throws Exception {
        var f = new NativeTransportRecoveryGameTests.Fixture(helper);
        try {
            prepareCollisionScene(f);
            var level = f.level; var life = f.society.state; var plan = InfrastructureServer.planFor(level).orElseThrow();
            var garage = plan.facilities().stream().filter(p -> p.kind() == FacilityKind.GARAGE && p.countryId() == f.garage.countryId()
                    && p.cityId() == f.garage.cityId()).findFirst().orElseThrow();
            completeRoadTo(f, garage);
            var workshop = plan.facilities().stream().filter(p -> p.kind() == FacilityKind.WORKSHOP && p.countryId() == garage.countryId()
                    && p.cityId() == garage.cityId()).findFirst().orElseThrow();
            var police = plan.facilities().stream().filter(p -> p.kind() == FacilityKind.POLICE && p.countryId() == garage.countryId()
                    && p.cityId() == garage.cityId()).findFirst().orElseThrow();
            for (var facility : List.of(garage, workshop, police)) life.registerFacility(facility.id(), facility.kind().name(), facility.countryId(), facility.cityId(), facility.address());
            life.registerFacility("incident/freight_households", "APARTMENT", garage.countryId(), garage.cityId(), "Freight response fixture residents");
            var responder = life.civilians().stream().filter(c -> c.job() != Job.STUDENT).findFirst().orElseThrow();
            helper.assertTrue(life.employ(responder.id(), police.id()), "Freight recovery uses an actual existing police employee");
            ItemStack parcelItem = new ItemStack(Items.DIAMOND_SWORD); parcelItem.setDamageValue(37);
            CompoundTag serial = new CompoundTag(); serial.putString("serial", UUID.randomUUID().toString());
            parcelItem.set(DataComponents.CUSTOM_DATA, CustomData.of(serial));
            int[] ticks = {0}, stage = {0}, published = {-1}; boolean[] done = {false};
            UUID[] parcelId = {null}, tripId = {null}, incidentId = {null}; long[] fee = {0}, funds = {0};
            long[] acceptedClock = {-1}, quotedSeconds = {-1}; int[] acceptedTick = {-1};
            helper.onEachTick(() -> {
                if (done[0]) return;
                try {
                    var state = TransportService.state(level.getServer());
                    if (++ticks[0] > 2700) helper.fail("Native parcel recovery did not complete: stage=" + stage[0]
                            + ", fixtureTick=" + ticks[0] + ", publishedTick=" + published[0] + ", acceptedTick=" + acceptedTick[0]
                            + ", acceptedClock=" + acceptedClock[0] + ", quotedSeconds=" + quotedSeconds[0] + ", "
                            + freightRecoveryState(f, tripId[0], incidentId[0], parcelId[0]) + ", " + recoveryEvidence(f));
                    if (published[0] < 0) {
                        if (!f.entityChunksReady()) return;
                        level.addNewPlayer(f.owner.player); level.addNewPlayer(f.intruder.player);
                        f.publish(helper, "huntersgates:freight_truck", new Actor(ActorKind.PUBLIC, new UUID(0, 2)));
                        published[0] = ticks[0]; return;
                    }
                    if (stage[0] == 0 && ticks[0] >= published[0] + 12) {
                        var roads = RoadConstructionServer.planFor(level).orElseThrow();
                        var routePath = new RoadVehicleRoute(roads).route(new Point(f.garage.entrance().getX(), f.garage.entrance().getZ()),
                                new Point(garage.entrance().getX(), garage.entrance().getZ())).orElseThrow();
                        helper.assertTrue(RoadConstructionServer.isReady(level, routePath.points()), "The native freight itinerary has real completed physical road sections");
                        Route route = new Route("incident/freight_carrier", f.garage.id(), garage.id(), Mode.FREIGHT_ROAD, garage.countryId(),
                                routePath.distance(), 7, 90, 1, ServiceStatus.READY, routePath.fingerprint(), routePath.references()); state.register(route);
                        f.owner.player.setPos(Vec3.atBottomCenterOf(f.garage.entrance())); f.owner.player.setItemSlot(EquipmentSlot.MAINHAND, parcelItem.copy());
                        var sent = CityFreightService.send(f.owner.player, f.garage.id(), garage.id(), f.intruder.player.getUUID(), 20);
                        helper.assertTrue(sent.ok(), "Normal native freight booking admits the constructed route: " + sent.message());
                        parcelId[0] = UUID.fromString(sent.id()); tripId[0] = life.parcel(parcelId[0]).trip();
                        long charged = state.trip(tripId[0]).paid();
                        helper.assertTrue(f.owner.player.getMainHandItem().isEmpty() && charged > 0 && charged <= 20
                                        && PlayerGuildFunds.balance(f.owner.player) == 10_000 - charged,
                                "Normal native freight booking escrows exactly the original sword and charges precisely its selected native route ticket");
                        helper.assertTrue(state.materialize(tripId[0], f.vehicle, TransportService.clock(level.getServer())),
                                "The original exact parcel ticket binds to its one real native freight carrier");
                        f.original.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG, tripId[0]);
                        actualCollision(helper, f); incidentId[0] = f.original.getPersistentData().getUUID(CityDisasterService.ACCIDENT);
                        stage[0] = 1; return;
                    }
                    if (stage[0] == 1) {
                        if (!RoadTrafficServer.preparePublicIncidentRecovery(level, f.vehicle, incidentId[0])) return;
                        var parcel = life.parcel(parcelId[0]);
                        helper.assertTrue(state.vehicle(f.vehicle).status() == VehicleStatus.PARKED && !f.original.isRemoved()
                                        && state.trip(tripId[0]).status() == Status.CANCELLED && PlayerGuildFunds.balance(f.owner.player) == 10_000
                                        && parcel.status() == ParcelStatus.IN_TRANSIT && parcel.recovering(),
                                "A real freight crash safely stops/refunds its original ticket while exact parcel escrow stays unclaimable with the original parked carrier");
                        helper.assertTrue(!CityFreightService.claim(f.owner.player, parcelId[0]).ok(), "Cancelled physical cargo cannot be collected instantly at its remote original terminal");
                        f.intruder.player.setPos(Vec3.atBottomCenterOf(garage.entrance()));
                        helper.assertTrue(!CityFreightService.claim(f.intruder.player, parcelId[0]).ok(), "The original recipient cannot collect a crash-held parcel early");
                        var pending = (SocietyServicesCarrier) (Object) NativeSocietyCityLifeGameTests.load(
                                f.society.data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                        helper.assertTrue(pending.hg$getServices().cityLife().parcel(parcelId[0]).recovering(),
                                "Native Society save/load retains the pending exact parcel-to-incident/vehicle/generation attachment");
                        var incident = life.incident(incidentId[0]);
                        set(responder, "routine", Routine.RESPONDING); set(responder, "location", police.id()); set(incident, "responder", police.id()); mutableWorkers(incident).add(responder.id());
                        Villager actual = EntityType.VILLAGER.create(level); helper.assertTrue(actual != null, "Native freight responder factory exists");
                        actual.setUUID(responder.id()); actual.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
                        actual.setPos(f.original.position().add(0, 0, 8)); actual.setNoAi(true); actual.setNoGravity(true);
                        helper.assertTrue(level.addFreshEntity(actual) && level.getEntity(responder.id()) == actual, "The assigned freight responder physically attends the original scene");
                        var quote = VehicleRecoveryService.quoteIncidentRecovery(level, state.vehicle(f.vehicle).owner(), f.vehicle, garage.id(), incidentId[0]);
                        helper.assertTrue(quote.available(), "The exact stopped freight carrier has a physical timed route to the other garage: " + quote.message());
                        funds[0] = life.publicBalance(garage.countryId()); fee[0] = quote.fare();
                        helper.assertTrue(VehicleRecoveryService.requestIncidentRecovery(level, state.vehicle(f.vehicle).owner(), f.vehicle, garage.id(), incidentId[0], quote.fare()).ok(),
                                "Attended public funding commits the original carrier to a real timed recovery");
                        helper.assertTrue(state.vehicle(f.vehicle).status() == VehicleStatus.RECOVERING && level.getEntity(f.entity) == null
                                        && life.publicBalance(garage.countryId()) == funds[0] - fee[0],
                                "Only native pickup retires the body; the paid job remains RECOVERING before any cargo return");
                        acceptedClock[0] = TransportService.clock(level.getServer()); acceptedTick[0] = ticks[0]; quotedSeconds[0] = quote.seconds();
                        var recovery = VehicleRecoveryService.status(level, f.vehicle);
                        helper.assertTrue(recovery.recovering() && recovery.destination().equals(garage.id())
                                        && recovery.duration() == quotedSeconds[0] && recovery.elapsed() == 0,
                                "The paid native tow retains the exact quoted destination and zero initial elapsed time: " + recovery);
                        CityFreightService.advance(level.getServer(), life, CityLifeService.cycle(level.getServer()), 8);
                        helper.assertTrue(parcel.status() == ParcelStatus.IN_TRANSIT && !CityFreightService.claim(f.owner.player, parcelId[0]).ok(),
                                "The parcel cannot become returned while the native tow is still travelling");
                        stage[0] = 2; return;
                    }
                    if (stage[0] == 2 && state.vehicle(f.vehicle).status() == VehicleStatus.STORED) {
                        var recovery = VehicleRecoveryService.status(level, f.vehicle);
                        helper.assertTrue(!recovery.recovering() && recovery.destination().equals(garage.id())
                                        && recovery.duration() == quotedSeconds[0] && recovery.elapsed() == quotedSeconds[0],
                                "The same native tow has completed its entire quoted duration before releasing parcel custody: " + recovery);
                        CityFreightService.advance(level.getServer(), life, CityLifeService.cycle(level.getServer()), 8);
                        var parcel = life.parcel(parcelId[0]);
                        helper.assertTrue(parcel.status() == ParcelStatus.RETURNED && parcel.collectionFacility().equals(garage.id())
                                        && !garage.id().equals(parcel.origin()) && level.getEntity(f.entity) == null,
                                "An exact completed native tow returns the original cargo at the actual other garage, never at an invented remote origin");
                        helper.assertTrue(!CityFreightService.claim(f.owner.player, parcelId[0]).ok() && !CityFreightService.claim(f.intruder.player, parcelId[0]).ok(),
                                "Neither the sender at the old origin nor the previous recipient at the new garage can claim the wrong return scope");
                        var saved = (SocietyServicesCarrier) (Object) NativeSocietyCityLifeGameTests.load(
                                f.society.data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                        helper.assertTrue(saved.hg$getServices().cityLife().parcel(parcelId[0]).collectionFacility().equals(garage.id()),
                                "The real return terminal survives the native checkpoint before collection");
                        f.owner.player.setPos(Vec3.atBottomCenterOf(garage.entrance()));
                        helper.assertTrue(CityFreightService.claim(f.owner.player, parcelId[0]).ok() && ItemStack.matches(parcelItem, f.owner.player.getMainHandItem()),
                                "Only the sender at the real returned-cargo garage obtains the exact original native stack, wear and custom serial once");
                        helper.assertTrue(!CityFreightService.claim(f.owner.player, parcelId[0]).ok() && state.trip(tripId[0]) == null
                                        && PlayerGuildFunds.balance(f.owner.player) == 10_000 && life.publicBalance(garage.countryId()) == funds[0] - fee[0],
                                "The native claim tombstone prevents item/fare replay and retires only its matching original ticket");
                        var nativeBody = AutomobilityAdapter.restore(level, f.entity, TagParser.parseTag(state.vehicle(f.vehicle).nativeData()), Vec3.atBottomCenterOf(garage.entrance()));
                        f.assertCargo(helper, nativeBody); nativeBody.discard(); f.assertNoDrops(helper);
                        CityDisasterService.advance(level, life, life.incident(incidentId[0]));
                        helper.assertTrue(life.incident(incidentId[0]).nativeResolved(), "Stored original carrier and exact delivered recovery resolve the real road incident");
                        done[0] = true; f.close(); helper.succeed();
                    }
                } catch (Exception | Error failure) { done[0] = true; f.close(); rethrow(failure); }
            });
        } catch (Exception | Error failure) { f.close(); rethrow(failure); }
    }

    /** Authored native restore regression, not a generated-city delivery claim.
     * The exhausted counter/generation reproduce the original saved taxi. */
    @GameTest(template="empty", timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+500, batch="huntersgates_native_retired_taxi_resume")
    public static void retiredNativeTaxiResumesAfterAnExhaustedPreviousDriverEpisode(GameTestHelper helper) throws Exception {
        var f=new NativeTransportRecoveryGameTests.Fixture(helper);var level=f.level;var life=f.society.state;
        var origin=InfrastructureServer.planFor(level).orElseThrow().facilities().stream()
                .filter(v->v.kind()==FacilityKind.BUS_TERMINAL&&v.countryId()==f.garage.countryId()&&v.cityId()==f.garage.cityId()).findFirst().orElseThrow();
        completeRoadTo(f,origin);
        var road=RoadConstructionServer.planFor(level).orElseThrow();
        var path=new RoadVehicleRoute(road).route(new Point(origin.entrance().getX(),origin.entrance().getZ()),
                new Point(f.garage.entrance().getX(),f.garage.entrance().getZ())).orElseThrow();
        helper.assertTrue(path.distance()>=48,"The resume regression retains a real road departure and measurable travel");
        life.registerFacility("resume/original_household","APARTMENT",f.garage.countryId(),f.garage.cityId(),"Explicit restore fixture household");
        var person=life.civilians().stream().filter(v->v.job()!=Job.STUDENT&&v.health()>0).findFirst().orElseThrow();
        UUID tripId=UUID.randomUUID();
        UUID fleetId=UUID.nameUUIDFromBytes(("fleet:"+tripId+":0").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        UUID entityId=UUID.nameUUIDFromBytes(("native:"+fleetId).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var initial=path.sample(0,2);Vec3 start=new Vec3(initial.x(),initial.y(),initial.z());
        var pad=BlockPos.containing(start.add(12,0,12));var oldPad=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            var at=pad.offset(dx,-1,dz);oldPad.put(at,level.getBlockState(at));level.setBlock(at,Blocks.SMOOTH_STONE.defaultBlockState(),2);
        }
        boolean[] prepared={false},closed={false},done={false};int[] ticks={0},observed={0};long[] gold={0};
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;
            var passenger=level.getEntity(person.id());if(passenger!=null){passenger.stopRiding();passenger.discard();}
            if(level.getEntity(entityId) instanceof AutomobileEntity auto){auto.hitboxes.forEach(Entity::discard);auto.discard();}
            oldPad.forEach((at,state)->level.setBlock(at,state,2));f.close();
        };
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener(){
            @Override public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info){}
            @Override public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo original,net.minecraft.gametest.framework.GameTestInfo retry,net.minecraft.gametest.framework.GameTestRunner runner){cleanup.run();}
        });
        NativeFixtureReadiness.run(helper,"retired_taxi_original_counter",f::entityChunksReady,400,()->{
            if(done[0])return;
            try{
                var state=TransportService.state(level.getServer());long now=TransportService.clock(level.getServer());
                if(!prepared[0]){
                    level.addNewPlayer(f.owner.player);f.owner.player.setPos(Vec3.atBottomCenterOf(pad));
                    var route=new Route("resume/"+tripId,origin.id(),f.garage.id(),Mode.TAXI,origin.countryId(),path.distance(),4,
                            Math.max(1,path.distance()/8),1,ServiceStatus.READY,path.fingerprint(),path.references());state.register(route);
                    var account=new Actor(ActorKind.CIVILIAN,person.id());long before=person.gold();
                    helper.assertTrue(TransportService.spend(level.getServer(),account,route.fare())&&person.gold()==before-4,
                            "The original civilian pays one finite original fare before the stored-car resume");
                    helper.assertTrue(state.book(tripId,account,Purpose.COMMUTE,List.of(route),now,"").id().equals(tripId),"The transport owner accepts the paid pending journey");
                    gold[0]=person.gold();set(person,"trip",tripId);set(person,"location",origin.id());set(person,"destination",f.garage.id());
                    set(person,"routine",Routine.COMMUTING);set(person,"position",new Position(origin.entrance().getX(),origin.entrance().getY(),origin.entrance().getZ()));
                    var passenger=EntityType.VILLAGER.create(level);helper.assertTrue(passenger!=null,"Native original passenger can be created in this authored fixture");
                    passenger.setUUID(person.id());passenger.setPos(Vec3.atBottomCenterOf(origin.entrance()));passenger.setNoAi(true);
                    passenger.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);passenger.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,tripId);
                    helper.assertTrue(level.addFreshEntity(passenger),"One original UUID owns the actual native passenger");
                    var retired=AutomobilityAdapter.create(level,entityId,"huntersgates:city_taxi",start,0,true);
                    retired.getPersistentData().putLong("huntersgates_generation",218);retired.getPersistentData().putInt("huntersgates_stuck",1200);
                    var nativeData=AutomobilityAdapter.capture(retired);
                    helper.assertTrue(nativeData.getCompound("NeoForgeData").getInt("huntersgates_stuck")==1200,"The actual saved counter is exhausted before production restore");
                    state.registerVehicle(new Vehicle(fleetId,new Actor(ActorKind.PUBLIC,new UUID(0,origin.countryId()+1)),"huntersgates:city_taxi",origin.id(),
                            VehicleStatus.STORED,entityId,null,null,-1,0,true,Set.of(),1234,47,nativeData.toString()));
                    prepared[0]=true;return;
                }
                ticks[0]++;var trip=state.trip(tripId);var registered=state.vehicle(fleetId);var raw=level.getEntity(entityId);
                if(trip!=null&&trip.materialized()&&raw instanceof AutomobileEntity auto){
                    observed[0]++;
                    helper.assertTrue(auto.getPersistentData().getLong("huntersgates_generation")==219,
                            "One restored native generation must survive rather than publishing another zero-progress taxi every retry");
                    helper.assertTrue(registered.odometer()==1234&&registered.condition()==47&&person.gold()==gold[0]
                                    &&trip.paid()==4&&state.trips().stream().filter(t->t.actor().id().equals(person.id())).count()==1,
                            "Resume preserves the original paid ticket, money, wear, mileage and single passenger identity");
                    if(observed[0]>=12&&auto.position().distanceToSqr(start)>4&&auto.getPersistentData().getDouble("huntersgates_progress")>2){
                        helper.assertTrue(auto.getPassengers().stream().anyMatch(v->v.getUUID().equals(person.id())),"The same real civilian travels in the native resumed body");
                        System.out.println("HG_RETIRED_TAXI_RESUME_PASSED previous_generation=218 previous_stuck=1200 generation=219 ticks="+ticks[0]
                                +" distance="+auto.position().distanceTo(start)+" paid=4 gold="+gold[0]+" trip="+tripId+" entity="+entityId);
                        done[0]=true;cleanup.run();helper.succeed();return;
                    }
                }
                if(ticks[0]>=240)helper.fail("Original stored taxi did not regain genuine native movement: observed="+observed[0]
                        +" trip="+trip+" native="+(registered==null?"absent":registered.nativeData()));
            }catch(Throwable failure){done[0]=true;cleanup.run();rethrow(failure);}
        },cleanup,()->"trip="+TransportService.state(level.getServer()).trip(tripId)+"/entity="+level.getEntity(entityId));
    }

    private static void prepareCollisionScene(NativeTransportRecoveryGameTests.Fixture f) throws Exception {
        try {
            var roads = RoadConstructionServer.planFor(f.level).orElseThrow();
            var active = f.roads.get(f.level); var accessor = active.getClass().getDeclaredMethod("data"); accessor.setAccessible(true);
            var receipt = (RoadConstructionSavedData) accessor.invoke(active);
            var center = new ChunkPos(BlockPos.containing(f.pickup));
            // Native collision impulses may cross the route's narrow set of
            // chunks. A real, bounded scene apron keeps physics running until
            // the original body stops; no velocity or incident state is faked.
            for (int cx = center.x - 2; cx <= center.x + 2; cx++) for (int cz = center.z - 2; cz <= center.z + 2; cz++) {
                long key = ChunkPos.asLong(cx, cz); if (!f.chunks.add(key)) continue;
                var position = new ChunkPos(key); f.level.setChunkForced(cx, cz, true); f.level.getChunk(cx, cz);
                var chunk = RoadFurnitureGameTests.chunk(f.level, position);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                    for (int y = 64; y < 70; y++) chunk.setBlockState(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), false);
                RoadConstruction.build(chunk, roads);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++) {
                    var surface = roads.surface(x, z); if (surface.isEmpty()) continue;
                    for (int y = 64; y <= Math.ceil(surface.get().surfaceY()) + 12; y++) {
                        var at = new BlockPos(x, y, z); f.level.setBlock(at, chunk.getBlockState(at), 2);
                        var source = chunk.getBlockEntity(at); var live = f.level.getBlockEntity(at);
                        if (source != null && live != null) live.loadWithComponents(source.saveWithFullMetadata(f.level.registryAccess()), f.level.registryAccess());
                    }
                }
                if (roads.reservesChunk(cx, cz)) { receipt.markComplete(cx, cz, roads); f.level.getChunk(cx, cz).setData(RoadConstructionServer.CHUNK_PROOF, roads.fingerprint()); }
            }
        } catch (Exception | Error failure) { f.close(); throw failure; }
    }

    /** Failure-only inspection; does not tick, change closures, load chunks, or settle cargo.
     * Read the saved recovery clock separately from the cancelled carrier ticket's clock. */
    private static String recoveryEvidence(NativeTransportRecoveryGameTests.Fixture f) {
        try {
            var level = f.level; var state = TransportService.state(level.getServer());
            var vehicle = state == null ? null : state.vehicle(f.vehicle);
            if (vehicle == null) return "recoveryProof=missing vehicle";
            var status = VehicleRecoveryService.status(level, f.vehicle);
            var nativeData = TagParser.parseTag(vehicle.nativeData());
            if (!nativeData.contains("HuntersGatesRecovery", Tag.TAG_COMPOUND))
                return "recoveryProof=missing saved job, status=" + status;
            var job = nativeData.getCompound("HuntersGatesRecovery");
            var refs = new ArrayList<String>();
            for (Tag ref : job.getList("references", Tag.TAG_STRING)) refs.add(ref.getAsString());
            var road = RoadConstructionServer.planFor(level).orElse(null);
            boolean roadMatches = road != null && road.fingerprint().equals(job.getString("road"));
            var path = roadMatches ? new RoadVehicleRoute(road).restore(refs).orElse(null) : null;
            boolean routeReady = path != null && RoadConstructionServer.isReady(level, path.points());
            var closed = state.closedRoadEdges();
            long blockedCells = refs.stream().filter(ref -> ref.startsWith("cell/") && closed.contains(ref)).count();
            return "recoveryStatus=" + status + ", jobSchema=" + job.getInt("schema")
                    + ", jobLast=" + job.getLong("last") + ", jobElapsed=" + job.getLong("elapsed")
                    + ", jobDuration=" + job.getLong("duration") + ", jobNow=" + TransportService.clock(level.getServer())
                    + ", jobIdentity=" + (job.hasUUID("vehicle") && f.vehicle.equals(job.getUUID("vehicle")))
                    + ", jobGarageMatches=" + vehicle.garage().equals(job.getString("destination"))
                    + ", jobGenerationMatches=" + (job.getLong("generation") == nativeData.getCompound("NeoForgeData").getLong("huntersgates_generation"))
                    + ", roadMatches=" + roadMatches + ", routeRestored=" + (path != null)
                    + ", routeDistance=" + (path == null ? -1 : path.distance()) + ", routeReady=" + routeReady
                    + ", destinationReady=" + InfrastructureServer.isReady(level, vehicle.garage())
                    + ", blockedCells=" + blockedCells + ", originalPresent=" + (level.getEntity(vehicle.entityId()) != null)
                    + ", transportRevision=" + state.changes();
        } catch (Exception invalid) {
            return "recoveryProofInspectionFailed=" + invalid.getClass().getSimpleName() + ": " + invalid.getMessage();
        }
    }

    private static String freightRecoveryState(NativeTransportRecoveryGameTests.Fixture f, UUID tripId, UUID incidentId, UUID parcelId) {
        var transport = TransportService.state(f.level.getServer()); var vehicle = transport.vehicle(f.vehicle);
        var trip = tripId == null ? null : transport.trip(tripId); var route = trip == null ? null : transport.route(trip.currentRoute());
        var incident = incidentId == null ? null : f.society.state.incident(incidentId);
        var parcel = parcelId == null ? null : f.society.state.parcel(parcelId);
        String savedGeneration;
        try { savedGeneration = vehicle == null ? "none" : Long.toString(TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData").getLong("huntersgates_generation")); }
        catch (Exception invalid) { savedGeneration = "invalid:" + invalid.getClass().getSimpleName(); }
        return "vehicle=" + (vehicle == null ? null : vehicle.status() + "/sameTrip=" + Objects.equals(vehicle.trip(), tripId))
                + ", trip=" + (trip == null ? null : trip.status() + "/" + trip.materialized() + "/" + trip.purpose() + "/sameVehicle=" + f.vehicle.equals(trip.vehicle()))
                + ", route=" + (route == null ? null : route.mode())
                + ", original=" + (f.original != null && f.level.getEntity(f.entity) == f.original) + ", speed=" + (f.original == null ? null : f.original.getHSpeed())
                + ", movement=" + (f.original == null ? null : f.original.getDeltaMovement())
                + ", engineTicks=" + (f.original == null ? 0 : f.original.tickCount)
                + ", position=" + (f.original == null ? null : f.original.position())
                + ", nativePassengers=" + (f.original == null ? null : f.original.getPassengers().size())
                + ", ticketCount=" + transport.passengers(f.vehicle).size()
                + ", savedGeneration=" + savedGeneration + ", nativeBytes=" + (vehicle == null ? 0 : vehicle.nativeData().length())
                + ", lastCycle=" + (trip == null ? null : trip.lastCycle()) + ", now=" + TransportService.clock(f.level.getServer())
                + ", nativeGeneration=" + (f.original == null ? 0 : f.original.getPersistentData().getLong("huntersgates_generation"))
                + ", incidentTag=" + (f.original != null && incidentId != null && f.original.getPersistentData().hasUUID(CityDisasterService.ACCIDENT)
                        && incidentId.equals(f.original.getPersistentData().getUUID(CityDisasterService.ACCIDENT)))
                + ", incident=" + (incident == null ? null : incident.status() + "/" + incident.nativeResolved() + "/source=" + incident.source().equals("native-vehicle:" + f.vehicle))
                + ", parcel=" + (parcel == null ? null : parcel.status() + "/" + parcel.recovery())
                + ", authenticatedCargo=" + CityFreightService.carriesParcel(f.level.getServer(), trip);
    }

    private static void completeRoadTo(NativeTransportRecoveryGameTests.Fixture f, InfrastructurePlan.Facility destination) throws Exception {
        var plan = InfrastructureServer.planFor(f.level).orElseThrow(); var roads = RoadConstructionServer.planFor(f.level).orElseThrow();
        var path = new RoadVehicleRoute(roads).route(new Point((int)Math.floor(f.pickup.x), (int)Math.floor(f.pickup.z)),
                new Point(destination.entrance().getX(), destination.entrance().getZ())).orElseThrow();
        Set<Long> chunks = new TreeSet<>(RoadConstructionServer.requiredChunks(path.points()));
        for (int x = destination.footprint().minX() >> 4; x <= destination.footprint().maxX() >> 4; x++)
            for (int z = destination.footprint().minZ() >> 4; z <= destination.footprint().maxZ() >> 4; z++) chunks.add(ChunkPos.asLong(x, z));
        var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class); constructor.setAccessible(true);
        var only = (InfrastructurePlan) constructor.newInstance(plan.seed(), plan.geometryFingerprint(), plan.roadFingerprint(), List.of(destination), List.of(), List.of());
        var active = f.roads.get(f.level); var accessor = active.getClass().getDeclaredMethod("data"); accessor.setAccessible(true);
        var receipt = (RoadConstructionSavedData) accessor.invoke(active);
        for (long key : chunks) {
            var position = new ChunkPos(key); f.chunks.add(key); f.level.setChunkForced(position.x, position.z, true); f.level.getChunk(position.x, position.z);
            var chunk = RoadFurnitureGameTests.chunk(f.level, position);
            for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                for (int y = 64; y < 70; y++) chunk.setBlockState(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), false);
            RoadConstruction.build(chunk, roads); InfrastructureGeneration.build(chunk, only);
            for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                if (roads.surface(x, z).isPresent() || destination.footprint().contains(x, z)) for (int y = 64; y <= destination.maximumY(); y++) {
                    var at = new BlockPos(x, y, z); f.level.setBlock(at, chunk.getBlockState(at), 2);
                    var source = chunk.getBlockEntity(at); var live = f.level.getBlockEntity(at);
                    if (source != null && live != null) live.loadWithComponents(source.saveWithFullMetadata(f.level.registryAccess()), f.level.registryAccess());
                }
            if (roads.reservesChunk(position.x, position.z)) { receipt.markComplete(position.x, position.z, roads); f.level.getChunk(position.x, position.z).setData(RoadConstructionServer.CHUNK_PROOF, roads.fingerprint()); }
            if (only.reservesChunk(position.x, position.z)) f.society.active.get(f.level).markComplete(position.x, position.z);
        }
    }

    private static void actualCollision(GameTestHelper helper, NativeTransportRecoveryGameTests.Fixture f) {
        var body = f.original;
        var other = AutomobilityAdapter.create(f.level, UUID.randomUUID(), "huntersgates:city_car", body.position().add(.4, 0, 0), 0, false);
        helper.assertTrue(f.level.addFreshEntity(other), "A separate native vehicle supplies actual foreign collision hitboxes");
        try {
            // A freshly constructed native automobile has a zero-height
            // displacement history. Its actual first engine tick initializes
            // that history; ticking just child hitboxes would leave them at Y=0.
            other.tick();
            body.verifyHitboxesFor(body.getFrame()); other.verifyHitboxesFor(other.getFrame());
            body.hitboxes.forEach(Entity::tick); other.hitboxes.forEach(Entity::tick);
            var contact = alignContact(body, other);
            var ownContact = contact.getFirst(); var otherContact = contact.getLast();
            helper.assertTrue(ownContact.automobile() == body && otherContact.automobile() == other
                            && ownContact.getBoundingBox().intersects(otherContact.getBoundingBox()),
                    "The actual native hitboxes resolve their distinct owners and physically overlap: own=" + ownContact.getBoundingBox()
                            + " other=" + otherContact.getBoundingBox() + " owners=" + ownContact.automobile() + "/" + otherContact.automobile());
            // Both are parked before contact: body collision detection alone is
            // deliberately insufficient to turn ordinary traffic into disasters.
            setMeasured(body, body.position()); setMeasured(other, other.position()); body.receiveVehicleCollisions();
            helper.assertTrue(collisionCounter(body) == 12, "The parked control has real native foreign-hitbox contact; counter=" + collisionCounter(body)
                    + " ownBoxes=" + body.hitboxes.size() + " otherBoxes=" + other.hitboxes.size());
            helper.assertTrue(!body.getPersistentData().hasUUID(CityDisasterService.ACCIDENT), "Stationary/low-speed native contact creates no accident");
            other.moveTo(body.getX() + 12, body.getY(), body.getZ(), 0, 0); other.hitboxes.forEach(Entity::tick);
            for (int n = 0; n < 13; n++) body.receiveVehicleCollisions();
            setMeasured(body, body.position()); body.move(MoverType.SELF, new Vec3(.6, 0, 0));
            body.hitboxes.forEach(Entity::tick); other.moveTo(body.getX() + .4, body.getY(), body.getZ(), 0, 0); other.hitboxes.forEach(Entity::tick);
            alignContact(body, other);
            setMeasured(other, other.position()); // The struck vehicle is parked; fixture placement is not physical velocity.
            double measured = body.getMeasuredMovement().horizontalDistance(); int before = collisionCounter(body);
            body.receiveVehicleCollisions();
            double nearest = InfrastructureServer.planFor(f.level).orElseThrow().facilities().stream()
                    .filter(place -> InfrastructureServer.isReady(f.level, place.id())).mapToDouble(place -> place.entrance().distSqr(body.blockPosition())).min().orElse(-1);
            helper.assertTrue(body.getPersistentData().hasUUID(CityDisasterService.ACCIDENT), "Actual measured displacement plus a native foreign-vehicle collision reports the incident; speed="
                    + measured + " ticks=" + body.tickCount + " collision=" + before + "->" + collisionCounter(body)
                    + " nearestReady=" + Math.sqrt(nearest) + " registered=" + body.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG));
            UUID incident = body.getPersistentData().getUUID(CityDisasterService.ACCIDENT); body.receiveVehicleCollisions();
            helper.assertTrue(body.getPersistentData().getUUID(CityDisasterService.ACCIDENT).equals(incident), "The same native collision cannot create duplicate incidents");
        } finally { other.hitboxes.forEach(Entity::discard); other.discard(); }
    }

    private static void setMeasured(AutomobileEntity body, Vec3 value) {
        try { set(body, "lastMeasuredPos", value); } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static List<HitboxEntity> alignContact(AutomobileEntity body, AutomobileEntity other) {
        // Native suspension/displacement makes the visible frame and its boxes
        // differ from the raw entity origin. Place the second real vehicle by
        // its actual contact geometry, never by rewriting a box/counter/event.
        // A shallow corner impact is normal contact; overlaying whole hitboxes
        // would inject an artificial penetration impulse proportional to depth².
        var own = body.hitboxes.stream().max(Comparator.comparingDouble(box -> box.getBoundingBox().maxZ)).orElseThrow();
        var foreign = other.hitboxes.stream().min(Comparator.comparingDouble(box -> box.getBoundingBox().minZ)).orElseThrow();
        var a = own.getBoundingBox(); var b = foreign.getBoundingBox();
        other.setPos(other.position().add(a.maxX - .1 - b.minX, 0, a.maxZ - .1 - b.minZ));
        other.hitboxes.forEach(Entity::tick); return List.of(own, foreign);
    }
    private static int collisionCounter(AutomobileEntity body) {
        try { Field field = AutomobileEntity.class.getDeclaredField("hadVehicleCollision"); field.setAccessible(true); return field.getInt(body); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    @SuppressWarnings("unchecked") private static void installDrive(ServerLevel level, UUID entity, UUID trip, UUID vehicle, RoadVehicleRoute.Path path) throws ReflectiveOperationException {
        Field field = RoadTrafficServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
        var active = (Map<ServerLevel, Map<UUID, Object>>) field.get(null);
        var type = Class.forName(RoadTrafficServer.class.getName() + "$Drive");
        var ctor = type.getDeclaredConstructor(UUID.class, UUID.class, RoadVehicleRoute.Path.class, AutomobileEntity.class); ctor.setAccessible(true);
        active.computeIfAbsent(level, ignored -> new HashMap<>()).put(entity, ctor.newInstance(trip, vehicle, path, (AutomobileEntity)level.getEntity(entity)));
    }
    @SuppressWarnings("unchecked") private static Set<UUID> mutableWorkers(Incident incident) throws ReflectiveOperationException {
        Field field = Incident.class.getDeclaredField("workers"); field.setAccessible(true); return (Set<UUID>) field.get(incident);
    }
    private static void set(Object owner, String name, Object value) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); field.set(owner, value);
    }
    private static void rethrow(Throwable failure) {
        if (failure instanceof RuntimeException runtime) throw runtime;
        if (failure instanceof Error error) throw error;
        throw new AssertionError(failure);
    }
}
