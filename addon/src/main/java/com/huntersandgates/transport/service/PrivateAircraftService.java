package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.aircraft.SimplePlanesAdapter;
import com.huntersandgates.transport.service.TransportState.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import xyz.przemyk.simpleplanes.entities.PlaneEntity;
import xyz.przemyk.simpleplanes.setup.SimplePlanesRegistries;
import xyz.przemyk.simpleplanes.setup.SimplePlanesUpgrades;

/** Private pilotable aircraft use the existing registration, keys, native
 * society wallet and cargo record. There is no private-flight scheduler. */
public final class PrivateAircraftService {
    public record Offer(String model, String label, long price, int seats) {}
    public record Status(boolean available, String message, String facility, int condition, String engine, int fuelItems, int burnTicks) {}
    public static final List<Offer> OFFERS = List.of(new Offer(SimplePlanesAdapter.PLANE, "Private utility plane", 12_800, 3),
            new Offer(SimplePlanesAdapter.HELICOPTER, "Private helicopter", 18_000, 3));
    private static final Set<UUID> REMOVING = new HashSet<>();
    private record Generation(String source, long value) {}
    private static final Map<UUID, Generation> GENERATIONS = new HashMap<>();
    private static final String SALVAGED = "huntersgates_air_salvaged";
    private PrivateAircraftService() {}
    public static boolean supported(String model) { return SimplePlanesAdapter.PLANE.equals(model) || SimplePlanesAdapter.HELICOPTER.equals(model); }
    public static boolean enabled() { return ModList.get().isLoaded("simpleplanes") && ModList.get().isLoaded("hunter_society"); }
    public static List<Offer> offers() { return enabled() ? OFFERS : List.of(); }
    public static boolean supports(String model, InfrastructurePlan.Facility facility) {
        return supported(model) && (facility.kind() == FacilityKind.AIRPORT
                || model.equals(SimplePlanesAdapter.PLANE) && facility.kind() == FacilityKind.HANGAR
                || model.equals(SimplePlanesAdapter.HELICOPTER) && (facility.kind() == FacilityKind.HELIPAD || facility.kind() == FacilityKind.ISLAND_ESTATE));
    }
    public static List<InfrastructurePlan.Facility> facilities(ServerPlayer player, String model) {
        CountryServer.requireThread(player.server); var plan = InfrastructureServer.planFor(player.serverLevel()).orElse(null);
        if (plan == null || !enabled() || !supported(model)) return List.of();
        return plan.facilities().stream().filter(f -> supports(model, f) && mayUseFacility(player, f))
                .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f) -> player.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).limit(32).toList();
    }
    public static Vec3 collectionPosition(InfrastructurePlan.Facility facility) {
        var box = facility.footprint();
        if (facility.kind() == FacilityKind.AIRPORT) return new Vec3(box.minX() + 112.5, facility.groundY() + 1, box.minZ() + 24.5);
        if (facility.kind() == FacilityKind.ISLAND_ESTATE) return new Vec3(box.minX()+32.5,facility.groundY()+1,box.minZ()+50.5);
        return new Vec3((box.minX() + box.maxX() + 1) / 2.0, facility.groundY() + 1, (box.minZ() + box.maxZ() + 1) / 2.0);
    }
    public static float collectionYaw(InfrastructurePlan.Facility facility) { return facility.kind() == FacilityKind.AIRPORT ? -90 : facility.facing().toYRot(); }
    public static boolean mayUseFacility(ServerPlayer player, InfrastructurePlan.Facility facility) {
        if (!InfrastructureServer.isReady(player.serverLevel(), facility.id())) return false;
        var life = CityLifeService.state(player.server); var property = life == null ? null : life.property(facility.id());
        return property != null && property.mayEnter(player.getUUID(), Math.max(0, SocietyServices.nativeData(player.server).getSimulationCycle()));
    }
    public static TransportService.TripResult purchase(ServerPlayer player, String facility, String model, long expectedPrice) {
        return purchase(player, new Actor(ActorKind.PLAYER, player.getUUID()), facility, model, expectedPrice);
    }
    public static TransportService.TripResult purchaseGuild(ServerPlayer player, UUID guild, String facility, String model, long expectedPrice) {
        if (!VehicleOwnershipService.managedGuilds(player).contains(guild)) return fail("Only the native guild owner may purchase its aircraft.");
        return purchase(player, new Actor(ActorKind.GUILD, guild), facility, model, expectedPrice);
    }
    private static TransportService.TripResult purchase(ServerPlayer player, Actor owner, String facilityId, String model, long expectedPrice) {
        CountryServer.requireThread(player.server); if (!enabled()) return fail("The native private aircraft service is unavailable.");
        var state = TransportService.state(player.server); var offer = OFFERS.stream().filter(o -> o.model().equals(model)).findFirst().orElse(null);
        var facility = InfrastructureServer.facility(player.serverLevel(), facilityId).orElse(null);
        if (state == null || offer == null || expectedPrice != offer.price() || facility == null || !supports(model, facility)
                || !mayUseFacility(player, facility) || !atFacility(player, facility))
            return fail("Review the exact aircraft price at a completed authorized hangar, helipad or airport.");
        if (state.vehicles().size() >= TransportState.MAX_VEHICLES || state.changes() > Long.MAX_VALUE - 3
                || state.revenue(facility.countryId()) > TransportState.MAX_MONEY - offer.price()) return fail("The aircraft registry cannot accept another purchase.");
        UUID id = UUID.randomUUID(), nativeId = UUID.nameUUIDFromBytes(("vehicle:" + id).getBytes(StandardCharsets.UTF_8));
        var vehicle = new Vehicle(id, owner, model, facility.id(), VehicleStatus.STORED, nativeId, null, null, -1,
                offer.price(), true, Set.of(), 0, 100, "");
        if (!TransportService.spend(player.server, owner, offer.price())) return fail("The shared owner account needs " + offer.price() + " " + WorldCredits.unitLabel(player) + ".");
        state.registerVehicle(vehicle); state.revenue.merge(facility.countryId(), offer.price(), Math::addExact); state.changed(); SocietyServices.changed(player.server);
        return ok("Aircraft registered for " + offer.price() + " " + WorldCredits.unitLabel(player) + ". Collect it here with its native engine, sixteen coal, passenger seats and chest installed.", id);
    }
    public static TransportService.TripResult collect(ServerPlayer player, UUID id) {
        CountryServer.requireThread(player.server); if (!enabled()) return fail("The native private aircraft service is unavailable.");
        var level = player.serverLevel(); var state = TransportService.state(player.server); var vehicle = state == null ? null : state.vehicle(id);
        var site = vehicle == null ? null : InfrastructureServer.facility(level, vehicle.garage()).orElse(null);
        if (vehicle == null || !supported(vehicle.model()) || !VehicleOwnershipService.mayUse(player, vehicle)
                || vehicle.status() != VehicleStatus.STORED || vehicle.trip() != null || site == null || !supports(vehicle.model(), site)
                || !mayUseFacility(player, site) || !atFacility(player, site)) return fail("Collect a stored aircraft at its authorized hangar, helipad or airport.");
        if (level.getEntity(vehicle.entityId()) != null) return fail("The registered native aircraft already has a physical body.");
        Vec3 position = collectionPosition(site);
        if (!SimplePlanesAdapter.clear(level, position, vehicle.model().equals(SimplePlanesAdapter.HELICOPTER), null))
            return fail("The aircraft's reserved collection space is occupied, obstructed or unloaded.");
        try {
            CompoundTag stored = vehicle.nativeData().isEmpty() ? null : TagParser.parseTag(vehicle.nativeData());
            PlaneEntity plane = stored == null ? SimplePlanesAdapter.create(level, vehicle.entityId(), vehicle.model(), position, collectionYaw(site))
                    : SimplePlanesAdapter.restore(level, vehicle.entityId(), vehicle.model(), stored, position, collectionYaw(site));
            long generation = stored == null ? 1 : Math.addExact(stored.getCompound("NeoForgeData").getLong(SimplePlanesAdapter.GENERATION), 1);
            if (generation < 1 || plane.getHealth() <= 0) return fail("Repair the registered aircraft before collection.");
            plane.getPersistentData().putUUID(SimplePlanesAdapter.VEHICLE_TAG, id); plane.getPersistentData().putLong(SimplePlanesAdapter.GENERATION, generation);
            plane.getPersistentData().putDouble(SimplePlanesAdapter.DISTANCE, vehicle.odometer());
            plane.setCustomName(Component.literal(OFFERS.stream().filter(o -> o.model().equals(vehicle.model())).findFirst().orElseThrow().label()));
            var active = copy(vehicle, vehicle.garage(), VehicleStatus.PARKED, SimplePlanesAdapter.capture(plane).toString(), vehicle.odometer(), SimplePlanesAdapter.condition(plane));
            state.registerVehicle(active);
            if (!level.addFreshEntity(plane)) { state.registerVehicle(vehicle); return fail("The native aircraft could not join; its original stored record is preserved."); }
            SocietyServices.changed(player.server);
            return ok("Your native aircraft is ready. Use its own throttle, flight controls and inventory; fuel and cargo stay with this registration.", id);
        } catch (Exception unavailable) {
            if (level.getEntity(vehicle.entityId()) == null && state.vehicle(id) != vehicle) state.registerVehicle(vehicle);
            SocietyServices.changed(player.server);
            return fail("The saved native aircraft cannot be restored safely; its original parts and contents remain preserved.");
        }
    }
    /** Read-only admission for the native storage action, shared by the
     * phone and physical store operation. Never capture or publish a new body. */
    public static boolean canStore(ServerPlayer player, UUID id, String facilityId) {
        CountryServer.requireThread(player.server);
        if(!enabled()||player.serverLevel()!=player.server.overworld())return false;
        var level=player.serverLevel();var state=TransportService.state(player.server);
        var vehicle=state==null?null:state.vehicle(id);
        var facility=InfrastructureServer.facility(level,facilityId).orElse(null);
        if(vehicle==null||!supported(vehicle.model())||!VehicleOwnershipService.mayManage(player,vehicle)
                ||vehicle.trip()!=null||vehicle.status()!=VehicleStatus.PARKED&&vehicle.status()!=VehicleStatus.RENTED
                ||facility==null||!supports(vehicle.model(),facility)||!mayUseFacility(player,facility)
                ||vehicle.renter()!=null&&!facilityId.equals(vehicle.garage()))return false;
        var raw=level.getEntity(vehicle.entityId());
        return raw instanceof PlaneEntity plane&&managed(plane)&&current(level,plane,vehicle)
                &&(player.distanceToSqr(plane)<=16*16||atFacility(player,facility))
                &&plane.getPassengers().isEmpty()&&SimplePlanesAdapter.stoppedOnGround(plane)
                &&plane.position().distanceToSqr(collectionPosition(facility))<=12*12;
    }
    public static TransportService.TripResult store(ServerPlayer player, UUID id, String facilityId) {
        CountryServer.requireThread(player.server); if (!enabled()) return fail("The native private aircraft service is unavailable.");
        var level = player.serverLevel(); var state = TransportService.state(player.server); var vehicle = state == null ? null : state.vehicle(id);
        var facility = InfrastructureServer.facility(level, facilityId).orElse(null);
        if(!canStore(player,id,facilityId))return fail("Land at the authorized collection apron, stop the native engine and let every passenger leave before storage.");
        var plane=(PlaneEntity)level.getEntity(vehicle.entityId());
        String nativeData = SimplePlanesAdapter.capture(plane).toString();
        var stored = copy(vehicle, facilityId, VehicleStatus.STORED, nativeData, distance(plane, vehicle), SimplePlanesAdapter.condition(plane));
        state.registerVehicle(stored); discard(plane); SocietyServices.changed(player.server);
        return ok("Aircraft, native fuel, installed upgrades and chest contents stored together.", id);
    }
    private static long repairCost(Vehicle vehicle,CompoundTag data){
        int maximum=data.getInt("max_health"),health=data.getInt("health");
        if(maximum<1||maximum>1000||health<1||health>maximum)return -1;
        if(health==maximum)return 0;
        int condition=Math.clamp(Math.round(100F*health/maximum),0,100);
        return Math.max(1,vehicle.purchasePrice()*(100-condition)/500);
    }
    public static long repairQuote(ServerPlayer player,UUID id){
        CountryServer.requireThread(player.server);
        if(!enabled()||player.serverLevel()!=player.server.overworld())return -1;
        var state=TransportService.state(player.server);var vehicle=state==null?null:state.vehicle(id);
        var facility=vehicle==null?null:InfrastructureServer.facility(player.serverLevel(),vehicle.garage()).orElse(null);
        if(vehicle==null||!supported(vehicle.model())||!VehicleOwnershipService.mayManage(player,vehicle)
                ||vehicle.status()!=VehicleStatus.STORED||vehicle.trip()!=null||vehicle.renter()!=null
                ||facility==null||!supports(vehicle.model(),facility)||!mayUseFacility(player,facility)||!atFacility(player,facility))return -1;
        try{return vehicle.nativeData().isEmpty()?0:repairCost(vehicle,TagParser.parseTag(vehicle.nativeData()));}
        catch(Exception malformed){return -1;}
    }
    public static TransportService.TripResult repairQuoted(ServerPlayer player,UUID id,long expected){
        if(expected<1||repairQuote(player,id)!=expected)return fail("The exact aircraft repair quote changed; no charge.");
        return repair(player,id);
    }
    public static TransportService.TripResult repair(ServerPlayer player, UUID id) {
        CountryServer.requireThread(player.server); if (!enabled()) return fail("The native private aircraft service is unavailable.");
        var state = TransportService.state(player.server); var vehicle = state == null ? null : state.vehicle(id);
        var facility = vehicle == null ? null : InfrastructureServer.facility(player.serverLevel(), vehicle.garage()).orElse(null);
        if (vehicle == null || !supported(vehicle.model()) || !VehicleOwnershipService.mayManage(player, vehicle)
                || vehicle.status() != VehicleStatus.STORED || vehicle.trip() != null || vehicle.renter() != null
                || facility == null || !mayUseFacility(player, facility) || !atFacility(player, facility))
            return fail("Repair a stored owned aircraft at its authorized air facility; a salvaged wreck cannot recreate its lost parts.");
        if (vehicle.nativeData().isEmpty()) return ok("This new aircraft is already in full native condition.", id);
        try {
            var data = TagParser.parseTag(vehicle.nativeData());
            long fee=repairCost(vehicle,data);
            if(fee<0)return fail("The saved native health record cannot be repaired safely.");
            if(fee==0)return ok("The aircraft is already in full native condition.",id);
            data.putInt("health",data.getInt("max_health"));
            var repaired = copy(vehicle, vehicle.garage(), VehicleStatus.STORED, data.toString(), vehicle.odometer(), 100);
            if (state.changes() > Long.MAX_VALUE - 3 || state.revenue(facility.countryId()) > TransportState.MAX_MONEY - fee
                    || !TransportService.spend(player.server, vehicle.owner(), fee)) return fail("The native aircraft repair costs " + fee + " " + WorldCredits.unitLabel(player) + " from the registered owner account.");
            state.registerVehicle(repaired); state.revenue.merge(facility.countryId(), fee, Math::addExact); state.changed(); SocietyServices.changed(player.server);
            return ok("Repaired native aircraft health for " + fee + " " + WorldCredits.unitLabel(player) + "; fuel, installed upgrades and cargo are unchanged.", id);
        } catch (Exception malformed) { return fail("The original native aircraft record is preserved; its health could not be repaired safely."); }
    }
    public static Status status(ServerPlayer player, UUID id) {
        CountryServer.requireThread(player.server); var state = TransportService.state(player.server); var vehicle = state == null ? null : state.vehicle(id);
        if (vehicle == null || !supported(vehicle.model()) || !VehicleOwnershipService.mayUse(player, vehicle)) return new Status(false, "No authorized aircraft registration.", "", 0, "", 0, 0);
        try {
            CompoundTag data = vehicle.nativeData().isEmpty() ? null : TagParser.parseTag(vehicle.nativeData());
            if (enabled() && player.serverLevel().getEntity(vehicle.entityId()) instanceof PlaneEntity plane && current(player.serverLevel(), plane, vehicle)) data = SimplePlanesAdapter.capture(plane);
            CompoundTag fuel = data == null ? new CompoundTag() : data.getCompound("upgrades").getCompound("simpleplanes:furnace_engine");
            int items = fuel.getCompound("item").getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND).stream().mapToInt(t -> ((CompoundTag)t).getInt("count")).sum();
            int health = data == null ? vehicle.condition() : Math.clamp(Math.round(100F * data.getInt("health") / Math.max(1, data.getInt("max_health"))), 0, 100);
            return new Status(true, vehicle.status().name().toLowerCase(Locale.ROOT) + "; native fuel and flight controls", vehicle.garage(), health,
                    data == null ? "furnace engine on first collection" : "native installed engine", items, fuel.getInt("burnTime"));
        } catch (Exception invalid) { return new Status(false, "Stored native data is preserved for inspection.", vehicle.garage(), vehicle.condition(), "unavailable", 0, 0); }
    }
    public static boolean managed(Entity entity) { return entity instanceof PlaneEntity && entity.getPersistentData().hasUUID(SimplePlanesAdapter.VEHICLE_TAG); }
    public static boolean mayInteract(ServerPlayer player, Entity entity) {
        if (!managed(entity)) return true;
        var state = TransportService.state(player.server); var vehicle = state == null ? null : state.vehicle(entity.getPersistentData().getUUID(SimplePlanesAdapter.VEHICLE_TAG));
        return vehicle != null && current(player.serverLevel(), (PlaneEntity)entity, vehicle) && VehicleOwnershipService.mayUse(player, vehicle);
    }
    public static boolean mayManageParts(ServerPlayer player, PlaneEntity plane) {
        if (!managed(plane)) return true;
        var state = TransportService.state(player.server); var vehicle = state == null ? null : state.vehicle(plane.getPersistentData().getUUID(SimplePlanesAdapter.VEHICLE_TAG));
        return vehicle != null && current(player.serverLevel(), plane, vehicle) && VehicleOwnershipService.mayManage(player, vehicle);
    }
    public static boolean mayMount(Entity passenger, Entity vehicle) {
        if (!managed(vehicle)) return true;
        return passenger instanceof ServerPlayer player && mayInteract(player, vehicle);
    }
    public static boolean packetAllowed(Player player, boolean control) {
        if (!(player instanceof ServerPlayer server) || !(player.getVehicle() instanceof PlaneEntity plane) || !managed(plane)) return true;
        return mayInteract(server, plane) && (!control || plane.getControllingPassenger() == player);
    }
    public static boolean joined(ServerLevel level, Entity entity) {
        if (!managed(entity)) return true;
        var state = TransportService.state(level.getServer()); var vehicle = state == null ? null : state.vehicle(entity.getPersistentData().getUUID(SimplePlanesAdapter.VEHICLE_TAG));
        return vehicle != null && current(level, (PlaneEntity)entity, vehicle);
    }
    public static void left(ServerLevel level, Entity entity) {
        if (!managed(entity) || REMOVING.contains(entity.getUUID())) return;
        var state = TransportService.state(level.getServer()); var vehicle = state == null ? null : state.vehicle(entity.getPersistentData().getUUID(SimplePlanesAdapter.VEHICLE_TAG));
        if (vehicle == null || !current(level, (PlaneEntity)entity, vehicle)) return;
        boolean destroyed = entity.getRemovalReason() != null && entity.getRemovalReason().shouldDestroy();
        var plane = (PlaneEntity)entity;
        state.captureVehicle(vehicle.id(), destroyed ? "" : SimplePlanesAdapter.capture(plane).toString(), distance(plane, vehicle),
                destroyed ? 0 : SimplePlanesAdapter.condition(plane), destroyed ? VehicleStatus.WRECKED : vehicle.status());
        SocietyServices.changed(level.getServer());
    }
    private static boolean current(ServerLevel level, PlaneEntity plane, Vehicle vehicle) {
        if (plane.level() != level || !supported(vehicle.model()) || !vehicle.entityId().equals(plane.getUUID()) || !SimplePlanesAdapter.matches(plane, vehicle.model())
                || vehicle.status() != VehicleStatus.PARKED && vehicle.status() != VehicleStatus.RENTED
                || plane.upgrades.containsKey(SimplePlanesRegistries.UPGRADE_TYPE.getKey(SimplePlanesUpgrades.FOLDING.get()))) return false;
        return generation(vehicle) == plane.getPersistentData().getLong(SimplePlanesAdapter.GENERATION)
                && plane.getPersistentData().getLong(SimplePlanesAdapter.GENERATION) > 0;
    }
    private static long generation(Vehicle vehicle) {
        var cached = GENERATIONS.get(vehicle.id());
        if (cached != null && cached.source() == vehicle.nativeData()) return cached.value();
        long value = -1;
        try { if (!vehicle.nativeData().isEmpty()) value = TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData").getLong(SimplePlanesAdapter.GENERATION); }
        catch (Exception invalid) { /* Preserve malformed records; never infer a new generation. */ }
        if (GENERATIONS.size() >= TransportState.MAX_VEHICLES) GENERATIONS.clear();
        GENERATIONS.put(vehicle.id(), new Generation(vehicle.nativeData(), value)); return value;
    }
    /** Identity/keys only. The native tick still owns every physical force. */
    public static void beforeNativeTick(PlaneEntity plane) {
        if (plane.level().isClientSide || !managed(plane) || !(plane.getControllingPassenger() instanceof ServerPlayer player) || mayInteract(player, plane)) return;
        plane.setThrottle(0); plane.setPitchUp((byte)0); plane.setYawRight((byte)0); player.zza = 0; player.xxa = 0;
        if (plane instanceof xyz.przemyk.simpleplanes.entities.HelicopterEntity heli) heli.setMoveUp(false);
        if (plane.onGround()) player.stopRiding();
    }
    public static void afterNativeTick(PlaneEntity plane, Vec3 before) {
        if (plane.level().isClientSide || !managed(plane)) return;
        double step = plane.position().distanceTo(before), total = plane.getPersistentData().getDouble(SimplePlanesAdapter.DISTANCE);
        if (Double.isFinite(step) && step >= 0 && step <= 8 && Double.isFinite(total) && total >= 0 && total < 1e15)
            plane.getPersistentData().putDouble(SimplePlanesAdapter.DISTANCE, total + step);
    }
    /** A registered wreck salvages native components once; it cannot also
     * produce an unregistered whole aircraft carrying a second identity. */
    public static void salvage(PlaneEntity plane) {
        if (plane.level().isClientSide || !managed(plane) || plane.getPersistentData().getBoolean(SALVAGED)) return;
        plane.getPersistentData().putBoolean(SALVAGED, true);
        for (var upgrade : List.copyOf(plane.upgrades.values())) { upgrade.onRemoved(); var part = upgrade.getItemStack(); if (!part.isEmpty()) plane.spawnAtLocation(part); }
    }
    private static long distance(PlaneEntity plane, Vehicle vehicle) { double value = plane.getPersistentData().getDouble(SimplePlanesAdapter.DISTANCE); return Double.isFinite(value) && value >= vehicle.odometer() && value < 1e15 ? (long)value : vehicle.odometer(); }
    public static boolean atFacility(ServerPlayer player, InfrastructurePlan.Facility facility) {
        return player.distanceToSqr(Vec3.atCenterOf(facility.entrance())) <= 24 * 24
                || facility.footprint().contains(player.getBlockX(), player.getBlockZ()) && Math.abs(player.getY() - facility.groundY()) <= 18;
    }
    private static Vehicle copy(Vehicle vehicle, String facility, VehicleStatus status, String data, long odometer, int condition) {
        return new Vehicle(vehicle.id(), vehicle.owner(), vehicle.model(), facility, status, vehicle.entityId(), vehicle.trip(), vehicle.renter(), vehicle.rentalUntil(),
                vehicle.purchasePrice(), vehicle.locked(), vehicle.keys(), odometer, condition, data);
    }
    private static void discard(PlaneEntity plane) { REMOVING.add(plane.getUUID()); try { plane.discard(); } finally { REMOVING.remove(plane.getUUID()); } }
    private static TransportService.TripResult fail(String message) { return new TransportService.TripResult(false, message, null); }
    private static TransportService.TripResult ok(String message, UUID id) { return new TransportService.TripResult(true, message, id); }
}
