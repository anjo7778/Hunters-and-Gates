package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.CityLifeState.Property;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** One staffed approach to an existing dealership. Personal new vehicle sales
 * only. The transport owner handles price, funds, registration and collection. */
public final class ImportedDealership extends ImportedInstitution {
    private static final long QUOTE_TICKS = 1200;
    public record Quote(UUID token, TransportService.Offer offer, String garage, String collectionAddress) {}

    // Property identity also changes on codec reload. Never store a player or level in the value.
    private record Visit(UUID installation, UUID actor, Position click, UUID clerk, long cycle,
                         Property dealer, long dealerVersion, Property garage, long garageVersion,
                         InfrastructurePlan.Facility collection) {}
    private record Pending(Quote quote, Visit visit, long issued) {}
    private static final Map<ServerPlayer,Pending> PENDING = new WeakHashMap<>();

    ImportedDealership(ServerLevel level, ImportedPremises index, Survey survey, String importedId,
                       String facility, PremisesProof proof, String approvedDigest) {
        super(level,index,survey,importedId,facility,proof,approvedDigest,FacilityKind.DEALERSHIP);
    }

    /** Use the server-observed click and the personal vehicle_buy selection.
     * Only the opaque token should come back with confirmation. */
    public Optional<Quote> quote(ServerPlayer player, Position clicked, String garage, String model) {
        CountryServer.requireThread(player.server);
        PENDING.remove(player);
        var offer = TransportService.OFFERS.stream().filter(o -> o.model().equals(model)).findFirst().orElse(null);
        if (offer == null || offer.price() <= 0) return Optional.empty();
        var visit = current(player,clicked,garage);
        if (visit == null) return Optional.empty();
        var quote = new Quote(UUID.randomUUID(),offer,garage,visit.garage().address());
        PENDING.put(player,new Pending(quote,visit,player.serverLevel().getGameTime()));
        return Optional.of(quote);
    }

    /** Invalidate on disconnect, account change, movement away or menu dismissal. */
    public static void dismiss(ServerPlayer player) {
        CountryServer.requireThread(player.server);
        PENDING.remove(player);
    }

    /** Consume before delegating. No resubmission on refusal or interruption.
     * The transaction owner must reconcile ambiguous results by request token. */
    public TransportService.TripResult purchasePersonal(ServerPlayer player, Position clicked, UUID token) {
        CountryServer.requireThread(player.server);
        var pending = PENDING.get(player);
        if (pending == null || !pending.quote().token().equals(token))
            return denied("Choose a current personal vehicle offer at this dealership.");
        PENDING.remove(player);
        var quote = pending.quote();
        long now = player.serverLevel().getGameTime();
        if (pending.issued() < 0 || now < pending.issued() || now-pending.issued() > QUOTE_TICKS
                || !pending.visit().equals(current(player,clicked,quote.garage()))
                || !TransportService.OFFERS.contains(quote.offer()))
            return denied("The counter, clerk, vehicle or collection site changed. Request a new offer.");
        return TransportService.purchaseVehicle(player,facility(),quote.garage(),quote.offer().model());
    }

    /** Owner-only directions for a stored personal purchase, independent of showroom hours.
     * Use the registration and garage from the confirmed server-side sale. The parking
     * owner rechecks the approved approach and clear exit using loaded cells only.
     * This never collects, relocates or reserves the vehicle. */
    public static Optional<Position> collectionEntrance(ServerPlayer player, UUID registration,
            String quotedGarage, Predicate<InfrastructurePlan.Facility> clearNow) {
        if (player == null || registration == null || quotedGarage == null || clearNow == null)
            return Optional.empty();
        CountryServer.requireThread(player.server);
        var level = player.serverLevel();
        if (level != player.server.overworld() || player.server.getPlayerList().getPlayer(player.getUUID()) != player
                || !player.isAlive() || player.isRemoved() || player.isSpectator() || player.isPassenger()
                || !ModernWorldServer.enabled(level) || !ModList.get().isLoaded("automobility")) return Optional.empty();
        var transport = TransportService.state(player.server);
        var vehicle = transport == null ? null : transport.vehicle(registration);
        if (vehicle == null || !registration.equals(vehicle.id()) || !quotedGarage.equals(vehicle.garage())
                || vehicle.owner().kind() != TransportState.ActorKind.PLAYER || !player.getUUID().equals(vehicle.owner().id())
                || vehicle.status() != TransportState.VehicleStatus.STORED || vehicle.trip() != null
                || TransportService.OFFERS.stream().noneMatch(o -> o.model().equals(vehicle.model())))
            return Optional.empty();

        var city = CityLifeService.state(player.server);
        var plan = InfrastructureServer.planFor(level).orElse(null);
        if (city == null || plan == null || !plan.fingerprint().equals(city.infrastructureFingerprint())
                || CityLifeService.cycle(player.server) < 0) return Optional.empty();
        var storage = plan.facility(vehicle.garage()).orElse(null);
        if (!availableStorage(player,city,storage) || !level.hasChunkAt(storage.entrance())
                || !level.hasChunkAt(storage.terminal()) || !level.getBlockState(storage.terminal()).is(Blocks.LECTERN)
                || !clearNow.test(storage)) return Optional.empty();
        var entrance = storage.entrance();
        return Optional.of(new Position(entrance.getX(),entrance.getY(),entrance.getZ()));
    }

    private static boolean availableStorage(ServerPlayer player, CityLifeState city, InfrastructurePlan.Facility storage) {
        return storage != null && (storage.kind() == FacilityKind.GARAGE || storage.kind() == FacilityKind.PARKING)
                && matches(city.property(storage.id()),storage) && CityLifeService.canUseGarage(player,storage.id())
                && city.repairs().stream().noneMatch(job -> !job.complete() && storage.id().equals(job.facility()));
    }

    boolean showroomOpen(ServerPlayer player, InfrastructurePlan plan, InfrastructurePlan.Facility dealer,
                         CityLifeState city, long day) {
        return ModList.get().isLoaded("automobility") && plan.fingerprint().equals(city.infrastructureFingerprint())
                && player.serverLevel().hasChunkAt(dealer.entrance()) && clerk(player,dealer,city,day,false) != null;
    }

    private Visit current(ServerPlayer player, Position clicked, String garage) {
        if (garage == null || garage.isBlank() || !present(player)) return null;
        var level = player.serverLevel();
        if (!ModernWorldServer.enabled(level) || !ModList.get().isLoaded("hunter_society")
                || !ModList.get().isLoaded("automobility")) return null;
        var plan = InfrastructureServer.planFor(level).orElse(null);
        var dealer = plan == null ? null : plan.facility(facility()).orElse(null);
        var storage = plan == null ? null : plan.facility(garage).orElse(null);
        if (dealer == null || storage == null || !dealer.site().equals(storage.site())
                || !InfrastructureServer.isReady(level,facility()) || !level.hasChunkAt(dealer.entrance())
                || !level.hasChunkAt(dealer.terminal()) || !level.getBlockState(dealer.terminal()).is(Blocks.LECTERN)
                || player.distanceToSqr(Vec3.atCenterOf(dealer.entrance())) > 24*24
                || !matches(player,clicked,plan,dealer)) return null;

        var city = CityLifeService.state(player.server);
        if (city == null || !plan.fingerprint().equals(city.infrastructureFingerprint())
                || !availableStorage(player,city,storage)) return null;
        long day = CityLifeService.cycle(player.server);
        var employee = clerk(player,dealer,city,day,true);
        if (employee == null) return null;
        var office = city.property(facility());
        var parking = city.property(garage);
        return new Visit(installation(),player.getUUID(),clicked,employee,day,
                office,office.version(),parking,parking.version(),storage);
    }

    private UUID clerk(ServerPlayer player, InfrastructurePlan.Facility dealer, CityLifeState city,
                       long day, boolean atDesk) {
        var level = player.serverLevel();
        var office = city.property(facility());
        var business = city.business(facility());
        if (day < 0 || !matches(office,dealer)
                || office.owner().kind() != CityLifeState.OwnerKind.PUBLIC || office.listed()
                || office.locked() || office.renter() != null || !office.mayEnter(player.getUUID(),day)
                || business == null || business.job() != CityLifeState.Job.CLERK
                || business.country() != office.country() || !business.facility().equals(facility())
                || city.repairs().stream().anyMatch(job -> !job.complete() && facility().equals(job.facility()))) return null;

        for (var employee : business.employees().stream().sorted().toList()) {
            if (!WorkshopCounterPolicy.onDuty(city,facility(),employee)
                    || city.civilian(employee).city() != office.city()) continue;
            var clerk = CityLifeService.transitBody(level,employee);
            if (clerk == null || clerk.isPassenger() || !level.hasChunkAt(clerk.blockPosition())
                    || clerk.distanceToSqr(Vec3.atCenterOf(dealer.terminal())) > 4*4
                    || atDesk && !clerk.hasLineOfSight(player)) continue;
            return employee;
        }
        return null;
    }

    private static boolean matches(Property property, InfrastructurePlan.Facility site) {
        return property != null && property.id().equals(site.id()) && property.kind().equals(site.kind().name())
                && property.country() == site.countryId() && property.city() == site.cityId()
                && property.address().equals(site.address());
    }

    private static TransportService.TripResult denied(String reason) {
        return new TransportService.TripResult(false,reason,null);
    }
}
