package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.Outcome;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.country.CountryServer;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-side dispatch for a single installed district. The world owner supplies the
 * saved receipt and a loaded-only survey, never client geometry or a client position.
 * No global installation, second wallet, alternative shop inventory or readiness cache.
 */
public final class ImportedServiceAccess {
    private final ServerLevel level;
    private final ImportedPremises district;
    private final ImportedPremises.Survey survey;
    private final BiPredicate<String,CityLifeState> roomClear;
    private final BiPredicate<String,CityLifeState> apartmentClear;

    ImportedServiceAccess(ServerLevel level, String index, String installedSha256,
                          ImportedPremises.Survey survey) {
        this(level, ImportedPremises.reopen(index,installedSha256), survey);
    }

    ImportedServiceAccess(ServerLevel level, ImportedPremises index, ImportedPremises.Survey survey) {
        this(level,index,survey,null,null);
    }

    private ImportedServiceAccess(ServerLevel level, ImportedPremises index, ImportedPremises.Survey survey,
                                  BiPredicate<String,CityLifeState> roomClear,
                                  BiPredicate<String,CityLifeState> apartmentClear) {
        CountryServer.requireThread(level.getServer());
        if (level != level.getServer().overworld()) throw new IllegalArgumentException("Expected the shared Overworld");
        this.level = level;
        this.district = Objects.requireNonNull(index);
        this.survey = Objects.requireNonNull(survey);
        this.roomClear = roomClear;
        this.apartmentClear = apartmentClear;
        if (!survey.accepts(district)) throw new IllegalArgumentException("District survey mismatch");
    }

    /** Bind the installed room owner's live vacancy check on this server. It must verify
     * the same room, both closed door halves, empty interior and clear threshold.
     * Never bind a client flag or a previously observed result. */
    public ImportedServiceAccess withHotelVacancy(BiPredicate<String,CityLifeState> roomClear) {
        return new ImportedServiceAccess(level,district,survey,Objects.requireNonNull(roomClear),apartmentClear);
    }

    /** At turnover check the actual room, both closed door halves, clear threshold
     * and protected contents. An occupied room never blocks an existing right of exit. */
    public ImportedServiceAccess withApartmentVacancy(BiPredicate<String,CityLifeState> clear) {
        return new ImportedServiceAccess(level,district,survey,roomClear,Objects.requireNonNull(clear));
    }

    /** Resolve from an approved server-side unit id. Geometry alone grants no access. */
    public Optional<ApartmentAccess> apartment(String id) {
        CountryServer.requireThread(level.getServer());
        var site = id == null ? null : district.sites().get(id);
        if (site == null || site.kind() != FacilityKind.APARTMENT) return Optional.empty();
        var room = survey.room(site);
        return room == null || !room.fits(site) ? Optional.empty()
                : Optional.of(new ApartmentAccess(this,district,survey,id,site,room));
    }

    /** Read-only eligibility for one installed site, including during player replacement.
     * Use a server-authenticated identity and a loaded-only check of the intended standing
     * volume, hazards, border, occupancy and claims. Recheck immediately before placement. */
    public Optional<Position> arrival(ServiceArrival purpose, UUID player, String id, Predicate<Position> safeNow) {
        CountryServer.requireThread(level.getServer());
        if (purpose == null || player == null || id == null || safeNow == null) return Optional.empty();
        var state = CityLifeService.state(level.getServer());
        return state == null ? Optional.empty() : purpose.candidate(district,survey,state,id,player,
                CityLifeService.cycle(level.getServer()),safeNow);
    }

    /** Last walking segment for a server-selected restaurant, hospital or new stay.
     * Join the street route at the first sidewalk cell. Stop at the public entrance.
     * A result neither reserves service nor authorizes entry. Recheck on arrival. */
    public Optional<List<Position>> entranceRoute(ServerPlayer player, String id) {
        if (id == null || !present(player)) return Optional.empty();
        var site = district.sites().get(id);
        if (site == null || site.kind() != FacilityKind.RESTAURANT && site.kind() != FacilityKind.HOSPITAL
                && site.kind() != FacilityKind.HOTEL) return Optional.empty();
        var state = CityLifeService.state(player.server);
        long cycle = CityLifeService.cycle(player.server);
        if (state == null || cycle < 0) return Optional.empty();
        var deed = state.property(id);
        if (deed == null) return Optional.empty();
        if (site.kind() == FacilityKind.HOTEL) {
            if (deed.owner().kind() != CityLifeState.OwnerKind.PUBLIC || deed.nightlyRent() < 1
                    || deed.renter() != null && deed.rentalUntil() > cycle
                    || !housing(player,id,state)) return Optional.empty();
        } else {
            if (deed.locked() || !district.ready(state,id,survey)
                    || !id.equals(district.uniqueCounter(survey,survey.counter(site)))) return Optional.empty();
            if (site.kind() == FacilityKind.RESTAURANT && CityLifeService.shopOffers(player.server,id)
                    .stream().noneMatch(o -> o.id().equals("bread") && o.available() > 0))
                return Optional.empty();
        }
        return publicApproach(id,site);
    }

    /** Return to a current stay by saved property ID. Vacancy is only for new stays.
     * The public route grants no right to cross the private threshold. */
    public Optional<List<Position>> hotelReturnRoute(ServerPlayer player, String id) {
        if (id == null || !present(player)) return Optional.empty();
        var site = district.sites().get(id);
        if (site == null || site.kind() != FacilityKind.HOTEL) return Optional.empty();
        var state = CityLifeService.state(player.server);
        long cycle = CityLifeService.cycle(player.server);
        if (state == null || cycle < 0 || !HotelStay.active(state,id,player.getUUID(),cycle)
                || !district.ready(state,id,survey)) return Optional.empty();
        return publicApproach(id,site);
    }

    private Optional<List<Position>> publicApproach(String id, ImportedPremises.Site site) {
        if (site.kind() == FacilityKind.HOTEL) {
            var room = survey.room(site);
            if (room == null || room.door().equals(site.entrance())
                    || !id.equals(uniqueHotel(room.door()))) return Optional.empty();
        }
        return Optional.of(site.entranceRoute());
    }

    boolean present(ServerPlayer player) {
        CountryServer.requireThread(level.getServer());
        return player != null && player.serverLevel() == level && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && level.getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }

    /** Recheck at action time. Residential entry still depends on the saved deed. */
    public boolean atService(ServerPlayer player, String id) {
        if (id == null || !present(player)) return false;
        var site = district.sites().get(id);
        if (site == null) return false;
        var target = site.destination();
        if (target.x() != player.getBlockX() || target.y() != player.getBlockY() || target.z() != player.getBlockZ())
            return false;
        var state = CityLifeService.state(player.server);
        return state != null && district.atService(state, id, survey, target,
                player.getUUID(), CityLifeService.cycle(player.server));
    }

    /** Used by the shared movement and interaction owner. OUTSIDE grants no extra privileges. */
    public ImportedPremises.Boundary boundary(ServerPlayer player, CityLifeState.Position cell) {
        if (!present(player)) return ImportedPremises.Boundary.DENY;
        return district.boundary(CityLifeService.state(player.server), survey, cell,
                player.getUUID(), CityLifeService.cycle(player.server));
    }

    /** Pre-move veto for one on-foot cell crossing. Resolve every affected room on the
     * server and sweep the full player bounds. Native collision and claim checks still apply. */
    public HotelStay.Movement hotelStep(ServerPlayer player, String id, Position destination) {
        if (!present(player) || player.isPassenger()) return HotelStay.Movement.DENY;
        return HotelStay.movement(district,survey,CityLifeService.state(player.server),id,player.getUUID(),
                CityLifeService.cycle(player.server),feet(player),destination);
    }

    /** Recheck before opening and on every transfer, using server-held storage metadata. */
    public boolean hotelStorage(ServerPlayer player, String id, Position target, UUID owner, long version) {
        return present(player) && !player.isPassenger()
                && HotelStay.storage(district,survey,CityLifeService.state(player.server),id,player.getUUID(),
                        CityLifeService.cycle(player.server),feet(player),target,owner,version);
    }

    static Position feet(ServerPlayer player) {
        try {
            return new Position(player.getBlockX(),player.getBlockY(),player.getBlockZ());
        } catch (IllegalArgumentException outsideDistrict) {
            return null;
        }
    }

    boolean housing(ServerPlayer player, String id, CityLifeState state) {
        if (id == null || !present(player) || state == null) return false;
        var site = district.sites().get(id);
        if (site == null || !site.kind().residential()) return false;
        if (site.kind() == FacilityKind.APARTMENT) {
            if (apartmentClear == null || !apartment(id).map(unit -> unit.atThreshold(player)).orElse(false)
                    || !district.ready(state,id,survey) || state.property(id).version() == Long.MAX_VALUE
                    || CityLifeService.cycle(player.server) < 0) return false;
            return apartmentClear.test(id,state);
        }
        boolean ready = site.kind() == FacilityKind.HOTEL
                ? HotelStay.vacant(district,survey,state,id,roomClear)
                : district.ready(state,id,survey);
        return ready && state.property(id).version() < Long.MAX_VALUE;
    }

    public Outcome purchase(ServerPlayer player, String id, long version) {
        return CityLifeService.purchase(player, id, version, this);
    }

    /** Imported hotel stays use ImportedCounterOrders.selectStay and confirm so
     * a pending purchase cannot be bypassed through the general lease path. */
    public Outcome rent(ServerPlayer player, String id, int days, long version) {
        var site = id == null ? null : district.sites().get(id);
        if (site != null && site.kind() == FacilityKind.HOTEL)
            return CityLifeService.fail("Confirm the stay at the room door.");
        return CityLifeService.rent(player, id, days, version, this);
    }

    /** Match the observed lower door from the reviewed public hall. */
    CityLifeState.Property hotelAt(ServerPlayer player, Position clicked, CityLifeState state) {
        if (clicked == null || !present(player) || player.isPassenger() || state == null) return null;
        String found = uniqueHotel(clicked);
        if (found == null) return null;
        var route = district.sites().get(found).route();
        return route.get(route.indexOf(clicked)-1).equals(feet(player)) && housing(player,found,state)
                ? state.property(found) : null;
    }

    private String uniqueHotel(Position clicked) {
        String found = null;
        for (var entry : district.sites().entrySet()) {
            var site = entry.getValue();
            if (site.kind() != FacilityKind.HOTEL) continue;
            var room = survey.room(site);
            if (room == null || !clicked.equals(room.door())) continue;
            if (found != null || !room.fits(site)) return null;
            var hall = site.route().get(site.route().indexOf(clicked)-1);
            if (!ImportedRoom.adjacent(hall,clicked)) return null;
            found = entry.getKey();
        }
        return found;
    }

    public Outcome sell(ServerPlayer player, String id, long version) {
        return CityLifeService.sell(player, id, version, this);
    }

    public Outcome buyGoods(ServerPlayer player, String id, String offer, int count) {
        if (offer == null) return CityLifeService.fail("Choose an advertised shop item.");
        var site = id == null ? null : district.sites().get(id);
        if (site == null || !present(player)) return CityLifeService.fail("Visit an available shop.");
        if (site.kind() == FacilityKind.RESTAURANT) {
            // Direct food purchases share the counter's on-foot and opening checks.
            // Permission to enter a locked building does not open it for sales.
            if (!id.equals(counterAt(player,survey.counter(site))) || CityLifeService.state(player.server).property(id).locked())
                return CityLifeService.fail("Visit an open restaurant counter on foot.");
        }
        return CityLifeService.buyGoods(player, id, offer, count, this);
    }

    /** Resolve only a unique server-observed desk and require the original service floor. */
    String counterAt(ServerPlayer player, Position clicked) {
        if (clicked == null || !present(player) || player.isPassenger()) return null;
        String found = district.uniqueCounter(survey,clicked);
        return found != null && atService(player,found) ? found : null;
    }

    public Outcome medicalCareAt(ServerPlayer player, Position clicked) {
        return treatAtCounter(player,clicked,null);
    }

    public Outcome medicalCare(ServerPlayer player, String id) {
        if (!present(player) || player.isPassenger())
            return CityLifeService.fail("Visit the hospital counter on foot.");
        var site = id == null ? null : district.sites().get(id);
        if (site == null || site.kind() != FacilityKind.HOSPITAL)
            return CityLifeService.fail("Visit an available hospital counter.");
        return treatAtCounter(player,survey.counter(site),id);
    }

    private Outcome treatAtCounter(ServerPlayer player, Position clicked, String expected) {
        String found = counterAt(player,clicked);
        if (found == null || expected != null && !expected.equals(found)
                || district.sites().get(found).kind() != FacilityKind.HOSPITAL)
            return CityLifeService.fail("Visit an available hospital counter.");
        return CityLifeService.medicalCare(player,found,this);
    }
}
