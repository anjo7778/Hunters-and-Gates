package com.huntersandgates.citylife;

import com.google.gson.Gson;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.CityLifeState.Property;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One reviewed district in the importer's private, pinned manifest. Contains no save data.
 * A route ends at the interaction cell beside a usable counter or inside a furnished unit.
 * Shared lobbies may appear in several routes. Only the destination is exclusive.
 */
public final class ImportedPremises {
    private static final Gson JSON = new Gson();
    private static final int MAX_BYTES = 1_048_576;
    private static final Set<FacilityKind> KINDS = Set.of(FacilityKind.APARTMENT, FacilityKind.HOUSE,
            FacilityKind.HOTEL, FacilityKind.SHOP, FacilityKind.RESTAURANT, FacilityKind.HOSPITAL,
            FacilityKind.ASSOCIATION, FacilityKind.GUILD_HQ, FacilityKind.WORKSHOP, FacilityKind.DEALERSHIP);

    public record Site(String building, String unit, FacilityKind kind, String address,
                       Position entrance, List<Position> route) {
        public Site {
            checkKey(building);
            checkKey(unit);
            CityLifeState.text(address, 160);
            if (!KINDS.contains(kind)) throw new IllegalArgumentException("Unsupported premises");
            route = List.copyOf(route);
            int door = route.indexOf(entrance);
            if (route.size() > 128 || door < 1 || door >= route.size() - 1
                    || new HashSet<>(route).size() != route.size())
                throw new IllegalArgumentException("Expected a simple sidewalk to interior route");
            Position previous = null;
            for (var cell : route) {
                if (cell.y() < -63 || cell.y() > 318 || previous != null &&
                        (Math.abs(cell.x() - previous.x()) + Math.abs(cell.z() - previous.z()) > 1
                        || Math.abs(cell.y() - previous.y()) > 1))
                    throw new IllegalArgumentException("Broken route");
                previous = cell;
            }
        }
        public Position destination() { return route.getLast(); }

        /** Geometry only. Service owners check availability before returning this segment. */
        List<Position> entranceRoute() {
            return List.copyOf(route.subList(0,route.indexOf(entrance)+1));
        }
    }

    /** A cell's Y is the first whole block above its support. */
    public enum Step {
        BLOCKED, SIDEWALK, LOWER_SIDEWALK, FLOOR, LOWER_FLOOR, DOOR,
        UP_NORTH, UP_SOUTH, UP_EAST, UP_WEST, LADDER;
        // Surface at the shared edge in half-block units. Sideways stair entry is unsafe.
        int edge(Position cell, Position neighbor) {
            int delta = switch (this) {
                case UP_NORTH -> cell.z() - neighbor.z();
                case UP_SOUTH -> neighbor.z() - cell.z();
                case UP_EAST -> neighbor.x() - cell.x();
                case UP_WEST -> cell.x() - neighbor.x();
                default -> 1;
            };
            return delta == 0 ? Integer.MIN_VALUE : height(cell) - (delta < 0 ? 1 : 0);
        }
        boolean connects(Position cell, Step next, Position neighbor) {
            boolean vertical = cell.x() == neighbor.x() && cell.z() == neighbor.z();
            if (vertical) return this == LADDER && next == LADDER && Math.abs(cell.y()-neighbor.y()) == 1;
            if (this == LADDER || next == LADDER)
                return cell.y() == neighbor.y() && (this == LADDER ? next == FLOOR : this == FLOOR);
            int from = edge(cell,neighbor), to = next.edge(neighbor,cell);
            if (from == Integer.MIN_VALUE || to == Integer.MIN_VALUE)
                return this == next && cell.y() == neighbor.y(); // same-height parallel straight treads
            return Math.abs(from-to) <= 1;
        }
        int height(Position cell) {
            return 2 * cell.y() - (this == LOWER_SIDEWALK || this == LOWER_FLOOR ? 1 : 0);
        }
    }

    /** Server/closed-save authority only. Unknown, unloaded, wet, protected, hazardous,
     * unsupported, locked or insufficiently clear swept volumes must return BLOCKED.
     * DOOR requires an operable two-block opening. Never load chunks to answer a query. */
    public interface Survey {
        /** Offline surveys are trusted inputs. Live surveys must match their installed district. */
        default boolean accepts(ImportedPremises index) { return true; }
        Step step(Position cell);
        boolean usable(Site site);
        default ImportedRoom room(Site site) { return null; }
        default Position counter(Site site) { return null; }
    }

    private record District(int schema, String infrastructure, String city, String district,
                            int legacyCountry, int legacyCity, List<Site> sites) {}
    private final District district;
    private final Map<String,Site> sites;

    public ImportedPremises(String infrastructure, String city, String district,
                            int legacyCountry, int legacyCity, List<Site> sites) {
        if (infrastructure == null || city == null || !infrastructure.matches("[a-f0-9]{64}") || !city.matches("[a-z0-9_.-]{1,16}:[a-z0-9_.-]{1,24}")
                || sites.isEmpty() || sites.size() > 256)
            throw new IllegalArgumentException("Invalid district binding");
        checkKey(district);
        CityLifeState.geography(legacyCountry, legacyCity);
        this.district = new District(1, infrastructure, city, district, legacyCountry, legacyCity, List.copyOf(sites));
        var byId = new LinkedHashMap<String,Site>();
        var destinations = new HashSet<Position>();
        for (var site : this.district.sites()) {
            // Prefix the unit so a numeric label never triggers the legacy HOUSE /1 household rule.
            String id = CityLifeState.key(city + "/" + district + "/" + site.building() + "/u-" + site.unit());
            if (byId.putIfAbsent(id, site) != null || !destinations.add(site.destination()))
                throw new IllegalArgumentException("Duplicate premises or destination");
        }
        for (var site : this.district.sites())
            for (var cell : site.route().subList(0, site.route().size() - 1))
                if (destinations.contains(cell)) throw new IllegalArgumentException("Route crosses another premises");
        this.sites = Map.copyOf(byId);
        encode(); // Reject an unsavable index before commissioning any site.
    }

    private static void checkKey(String key) {
        if (key == null || !key.matches("[a-z0-9][a-z0-9_.-]{0,23}")) throw new IllegalArgumentException("Invalid premises key");
    }

    public Map<String,Site> sites() { return sites; }
    String cityKey() { return district.city(); }
    int countryId() { return district.legacyCountry(); }
    int cityId() { return district.legacyCity(); }
    String infrastructure() { return district.infrastructure(); }
    String districtId() { return district.city() + "/" + district.district(); }
    boolean sameIndex(ImportedPremises other) { return district.equals(other.district); }

    /** Arrival, directions and transactions must agree on exactly one facility for a desk. */
    String uniqueCounter(Survey survey, Position clicked) {
        if (clicked == null) return null;
        String found = null;
        for (var entry : sites.entrySet()) {
            var site = entry.getValue();
            if (!clicked.equals(survey.counter(site))) continue;
            if (found != null || !ImportedRoom.adjacent(site.destination(),clicked)) return null;
            found = entry.getKey();
        }
        return found;
    }

    /** Reproduce a single-site review without changing either geographic identity. */
    ImportedPremises singleSite(String id) {
        return new ImportedPremises(district.infrastructure(),district.city(),district.district(),
                district.legacyCountry(),district.legacyCity(),List.of(sites.get(id)));
    }

    public String encode() {
        String json = JSON.toJson(district);
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new IllegalArgumentException("District too large");
        return json;
    }

    /** The digest must come from the approved install receipt, never from the candidate file. */
    public static ImportedPremises reopen(String json, String expectedSha256) {
        if (json.length() > MAX_BYTES) throw new IllegalArgumentException("District too large");
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        try {
            if (bytes.length > MAX_BYTES || !HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(bytes)).equals(expectedSha256))
                throw new IllegalArgumentException("District receipt mismatch");
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
        District d = JSON.fromJson(json, District.class);
        if (d == null || d.schema() != 1) throw new IllegalArgumentException("Unknown district schema");
        var index = new ImportedPremises(d.infrastructure(), d.city(), d.district(), d.legacyCountry(), d.legacyCity(), d.sites());
        if (!index.encode().equals(json)) throw new IllegalArgumentException("Noncanonical district");
        return index;
    }

    private static boolean staffedBusiness(FacilityKind kind) {
        return kind == FacilityKind.WORKSHOP || kind == FacilityKind.DEALERSHIP;
    }

    /** Reuse the surveyed route without creating a second deed under the import id. */
    boolean institutionApproach(Site site, Survey survey, FacilityKind kind, int country, int city) {
        return (kind == FacilityKind.ASSOCIATION || kind == FacilityKind.GUILD_HQ || staffedBusiness(kind))
                && site.kind() == kind && district.legacyCountry() == country
                && district.legacyCity() == city && sites.containsValue(site) && accessible(site,survey);
    }

    private boolean accessible(Site site, Survey survey) {
        if (!survey.accepts(this)) return false;
        Step last = null;
        Position previous = null;
        for (int i = 0; i < site.route().size(); i++) {
            Position cell = site.route().get(i);
            Step step = survey.step(cell);
            if (step == null || step == Step.BLOCKED
                    || i == 0 && step != Step.SIDEWALK && step != Step.LOWER_SIDEWALK
                    || cell.equals(site.entrance()) && step != Step.DOOR
                    || cell.equals(site.destination()) && step != Step.FLOOR) return false;
            if (last != null) {
                if (!last.connects(previous,step,cell)) return false;
                if (last == Step.LADDER && step != Step.LADDER
                        && (i < 2 || site.route().get(i-2).y() == previous.y())) return false;
            }
            last = step;
            previous = cell;
        }
        var room = survey.room(site);
        if (room != null && (!room.fits(site) || survey.step(room.door()) != Step.DOOR)) return false;
        return survey.usable(site);
    }

    private boolean matches(CityLifeState state, Site site, Property property) {
        return property != null && property.kind().equals(site.kind().name())
                && property.country() == district.legacyCountry() && property.city() == district.legacyCity()
                && property.address().equals(site.address()) && (!site.kind().residential() || property.locked())
                && (!CityLifeState.BUSINESS.contains(property.kind()) || state.business(property.id()) != null)
                && !state.retailBusinessMismatch(property.id());
    }

    /** Per-site staged install. No world writes, implicit binding, or restoration of missing businesses. */
    public boolean commission(CityLifeState state, String id, Survey survey) {
        Site site = id == null ? null : sites.get(id);
        // These surveyed counters are routes to the original staffed businesses.
        if (site == null || staffedBusiness(site.kind()) || state == null || survey == null
                || !district.infrastructure().equals(state.infrastructureFingerprint()) || !accessible(site, survey)) return false;
        if (state.property(id) != null) return matches(state, site, state.property(id));
        String kind = site.kind().name();
        if (state.properties.size() >= CityLifeState.MAX_PROPERTIES || state.business(id) != null
                || CityLifeState.BUSINESS.contains(kind) && state.businesses.size() >= CityLifeState.MAX_BUSINESSES)
            return false;
        if (site.kind() == FacilityKind.APARTMENT) {
            // A single vacant deed, never the legacy twelve-household building. Require an
            // existing municipal account. Only the ordinary facility owner may initialize it.
            if (!state.publicFunds.containsKey(district.legacyCountry())) return false;
            var deed = new Property(id, kind, site.address(), district.legacyCountry(), district.legacyCity(),
                    CityLifeState.price(kind), CityLifeState.rent(kind));
            state.properties.put(id, deed);
            state.changed();
            return true;
        }
        if (!state.registerFacility(id, kind, district.legacyCountry(), district.legacyCity(), site.address()))
            return false;
        // The imported destination is a guest room. The lobby is outside the private endpoint.
        if (site.kind() == FacilityKind.HOTEL) state.property(id).locked = true;
        return true;
    }

    public boolean ready(CityLifeState state, String id, Survey survey) {
        Site site = id == null ? null : sites.get(id);
        if (site == null || staffedBusiness(site.kind()) || state == null || survey == null
                || !district.infrastructure().equals(state.infrastructureFingerprint())) return false;
        // An intact approach does not clear a second unfinished local repair.
        // Keep the live route and Gate survey authoritative after completion.
        if (state.ordinaryRetailRepairPending(id)) return false;
        if ((site.kind() == FacilityKind.HOSPITAL || CityLifeState.RESIDENTIAL.contains(site.kind().name()))
                && state.repairs().stream().anyMatch(job -> id.equals(job.facility()) && !job.complete()))
            return false;
        return matches(state,site,state.property(id)) && accessible(site,survey);
    }

    public enum Boundary { OUTSIDE, ALLOW, DENY }

    /** Check BOTH the clicked door block and the destination of a movement. Callers must
     * permit egress to the public lobby. A missing deed, closed room or ambiguous overlap
     * cannot turn a reviewed private volume into a public passage. */
    public Boundary boundary(CityLifeState state, Survey survey, Position cell, UUID actor, long cycle) {
        if (survey == null || !survey.accepts(this) || cell == null || actor == null || cycle < 0) return Boundary.DENY;
        String match = null;
        for (var entry : sites.entrySet()) {
            Site site = entry.getValue();
            if (!site.kind().residential()) continue;
            var room = survey.room(site);
            if (room == null || !room.protects(cell)) continue;
            if (match != null || !room.fits(site)) return Boundary.DENY;
            match = entry.getKey();
        }
        if (match == null) return Boundary.OUTSIDE;
        return ready(state,match,survey) && state.property(match).mayEnter(actor,cycle)
                ? Boundary.ALLOW : Boundary.DENY;
    }

    /** Called with the authoritative Overworld position and society cycle. No radius through walls. */
    public boolean atService(CityLifeState state, String id, Survey survey, Position feet, UUID actor, long cycle) {
        Site site = id == null ? null : sites.get(id);
        return site != null && site.destination().equals(feet) && actor != null && cycle >= 0
                && ready(state, id, survey) && state.property(id).mayEnter(actor, cycle);
    }

    private boolean publicShop(CityLifeState state, String id, Survey survey, Position counter) {
        var site = id == null ? null : sites.get(id);
        if (site == null || site.kind() != FacilityKind.SHOP || survey == null
                || !id.equals(uniqueCounter(survey, counter))) return false;
        var deed = state.property(id);
        return !deed.locked() && deed.owner().kind() == CityLifeState.OwnerKind.PUBLIC
                && deed.renter() == null && !state.hasPendingRepair(id);
    }

    private static boolean onShift(CityLifeState state, String id, CityLifeState.Civilian clerk) {
        if (clerk == null || state.civilian(clerk.id()) != clerk || clerk.health() <= 0
                || clerk.routine() != CityLifeState.Routine.WORKING || !id.equals(clerk.workplace())
                || !id.equals(clerk.location()) || clerk.trip() != null || !clerk.destination().isEmpty()) return false;
        var business = state.business(id);
        return business != null && business.job() == clerk.job() && business.employees().contains(clerk.id());
    }

    /** Observed in this tick only. A saved position is never proof of a loaded employee. */
    record ClerkView(UUID id, int health, double x, double y, double z) {
        boolean at(CityLifeState.Civilian clerk, Position counter) {
            if (clerk == null || counter == null || !clerk.id().equals(id) || health != clerk.health()
                    || !Double.isFinite(y) || Math.floor(y) != counter.y()) return false;
            double dx = x - (counter.x() + 0.5), dy = y - counter.y(), dz = z - (counter.z() + 0.5);
            return dx*dx + dy*dy + dz*dz <= 2.5 * 2.5;
        }
    }

    /** Exact commissioned workplace. This is not a point to spawn a worker or a customer's access permit. */
    Position shopWorkplace(CityLifeState state, String id, Survey survey, CityLifeState.Civilian clerk) {
        if (state == null || id == null || !onShift(state, id, clerk)) return null;
        var site = sites.get(id);
        if (site == null || site.kind() != FacilityKind.SHOP || !ready(state, id, survey)) return null;
        var counter = survey.counter(site);
        return publicShop(state, id, survey, counter) ? counter : null;
    }

    boolean retainsShopClerk(CityLifeState state, String id, Survey survey, Position counter,
                             CityLifeState.Civilian clerk, ClerkView body) {
        return body != null && body.at(clerk, counter) && counter.equals(shopWorkplace(state, id, survey, clerk));
    }

    /** Context for market directions only. A clerk can explain how to list, never buy on the visitor's behalf. */
    boolean staffedShop(CityLifeState state, String id, Survey survey, Position counter, Position feet,
                        UUID visitor, long cycle, java.util.function.Predicate<CityLifeState.Civilian> present) {
        if (present == null || !atService(state, id, survey, feet, visitor, cycle)
                || !publicShop(state, id, survey, counter)) return false;
        for (var employee : state.business(id).employees()) {
            var clerk = state.civilian(employee);
            if (!employee.equals(visitor) && onShift(state, id, clerk) && present.test(clerk)) return true;
        }
        return false;
    }
}
