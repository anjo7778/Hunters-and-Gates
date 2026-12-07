package com.huntersandgates.integration;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.WorldCityServer;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Server-thread query facade over the existing authoritative world owners.
 * No second saved registry, global caches, chunk requests, owner mutations,
 * or implied access rights. Legacy readiness is historical construction proof;
 * native parking requires its typed commissioning receipt and loaded observations.
 */
public final class WorldInfrastructureRegistry {
    public static final int CONTRACT_VERSION = 1;
    private WorldInfrastructureRegistry() {}

    public enum SiteAdmission { NOT_PUBLISHED, LEGACY_UNVERIFIED, ADMITTED, REJECTED }
    public enum FacilityReadiness { RESERVED, COMMISSIONED }

    public record CityView(SiteKey id, String name, int x, int z, int radius,
                           boolean capital, SiteAdmission admission) {}
    public record FacilityView(InfrastructurePlan.Facility facility, FacilityReadiness readiness) {
        public FacilityView {
            Objects.requireNonNull(facility);
            Objects.requireNonNull(readiness);
        }
        public boolean commissioned() { return readiness == FacilityReadiness.COMMISSIONED; }
        public boolean matchesCommissioned(InfrastructurePlan.Facility expected) {
            return commissioned() && facility.equals(expected);
        }
    }
    public record Audit(boolean modernActive, int countries, int logicalCities, int physicalSites,
                        int facilities, int roadEdges, List<WorldPlanAudit.Issue> issues) {
        public Audit { issues = List.copyOf(issues); }
    }

    /** Reads the current logical identity even when physical generation is disabled. */
    public static Optional<CityView> city(ServerLevel level, SiteKey id) {
        requireOverworld(level);
        Objects.requireNonNull(id);
        return CountryServer.publishedCountries(level.getServer()).stream().flatMap(List::stream)
                .filter(c -> c.id() == id.countryId()).flatMap(c -> c.cities().stream())
                .filter(c -> c.id() == id.cityId()).findFirst().map(c -> {
                    var plan = WorldCityServer.planFor(level);
                    boolean published = plan.isPresent() && plan.get().sites().stream().anyMatch(
                            s -> s.countryId() == id.countryId() && s.cityId() == id.cityId());
                    var terrain = WorldCityServer.terrainFor(level);
                    SiteAdmission admission = !published ? SiteAdmission.NOT_PUBLISHED :
                            terrain.isEmpty() ? SiteAdmission.LEGACY_UNVERIFIED :
                            terrain.get().admitted(id.countryId(), id.cityId()) ?
                                    SiteAdmission.ADMITTED : SiteAdmission.REJECTED;
                    return new CityView(id, c.name(), c.x(), c.z(), c.radius(), c.capital(), admission);
                });
    }

    public static Optional<FacilityView> facility(ServerLevel level, String id) {
        requireOverworld(level);
        if (id == null || id.length() > 96) return Optional.empty();
        return describeFacility(InfrastructureServer.facility(level, id),
                facilityId -> InfrastructureServer.isReady(level, facilityId));
    }

    static Optional<FacilityView> describeFacility(Optional<InfrastructurePlan.Facility> facility,
                                                    Predicate<String> proof) {
        return facility.map(f -> new FacilityView(f, proof.test(f.id()) ?
                FacilityReadiness.COMMISSIONED : FacilityReadiness.RESERVED));
    }

    /** On-demand bounded identity audit, not a gameplay or live navigation test. */
    public static Audit audit(ServerLevel level) {
        requireOverworld(level);
        var countries = CountryServer.publishedCountries(level.getServer());
        var cities = WorldCityServer.planFor(level);
        var terrain = WorldCityServer.terrainFor(level);
        var roads = RoadNetworkServer.planFor(level);
        var facilities = InfrastructureServer.planFor(level);
        var construction = RoadConstructionServer.planFor(level);
        if(facilities.filter(InfrastructurePlan::nativePlan).isPresent()){
            var nativePlan=facilities.orElseThrow();var issues=new java.util.ArrayList<WorldPlanAudit.Issue>();
            if(nativePlan.nativeBinding().filter(binding->com.huntersandgates.worldgen.provider.CityProviderServer.bindingFor(level).filter(binding::equals).isPresent()).isEmpty())
                issues.add(WorldPlanAudit.Issue.NATIVE_FACILITY_PROVIDER);
            if(countries.isEmpty()||!nativePlan.geometryFingerprint().equals(CitySitePlan.of(level.getSeed(),countries.orElseThrow()).fingerprint()))
                issues.add(WorldPlanAudit.Issue.NATIVE_FACILITY_COUNTRY_GEOMETRY);
            if(ModernWorldServer.enabled(level)||cities.isPresent()||terrain.isPresent()||roads.isPresent()||construction.isPresent())
                issues.add(WorldPlanAudit.Issue.NATIVE_FACILITY_LEGACY_CONFLICT);
            return new Audit(false,countries.map(List::size).orElse(0),countries.map(list->list.stream().mapToInt(c->c.cities().size()).sum()).orElse(0),
                    0,nativePlan.facilities().size(),0,List.copyOf(issues));
        }
        String countryGeometry = null;
        if (cities.isPresent() && countries.isPresent()) {
            try { countryGeometry = CitySitePlan.of(level.getSeed(), countries.get()).fingerprint(); }
            catch (IllegalArgumentException invalid) { /* Unmatched authoritative geography is reported below. */ }
        }
        var roadBinding = roads.map(r -> new WorldPlanAudit.RoadBinding(r.fingerprint(),
                r.snapshot().geometryFingerprint(), r.snapshot().terrainFingerprint())).orElse(null);
        var facilityBinding = facilities.map(f -> new WorldPlanAudit.FacilityBinding(f.fingerprint(),
                f.geometryFingerprint(), f.roadFingerprint())).orElse(null);
        var constructionBinding = construction.map(c -> new WorldPlanAudit.ConstructionBinding(c.fingerprint(),
                c.snapshot().geometry(), c.snapshot().graph(), c.snapshot().terrain())).orElse(null);
        boolean modern = ModernWorldServer.enabled(level);
        var inputs = new WorldPlanAudit.Inputs(modern, countryGeometry,
                cities.map(CitySitePlan::fingerprint).orElse(null),
                terrain.map(t -> t.fingerprint()).orElse(null), roadBinding, facilityBinding, constructionBinding);
        return new Audit(modern, countries.map(List::size).orElse(0),
                countries.map(list -> list.stream().mapToInt(c -> c.cities().size()).sum()).orElse(0),
                cities.map(CitySitePlan::siteCount).orElse(0),
                facilities.map(f -> f.facilities().size()).orElse(0),
                roads.map(r -> r.edges().size()).orElse(0), WorldPlanAudit.check(inputs));
    }

    private static void requireOverworld(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        if (!Level.OVERWORLD.equals(level.dimension()))
            throw new IllegalArgumentException("Infrastructure registry is Overworld-only");
    }
}
