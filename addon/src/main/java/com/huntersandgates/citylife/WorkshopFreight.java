package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Ordered workshop addresses for the existing freight owner. Save both complete
 * endpoints with the original lot. Never infer either address from a country,
 * a display name, the current player location or an inventory owner.
 * This value cannot authorize a sale, reserve transit or settle a payment.
 */
public record WorkshopFreight(Endpoint source, Endpoint destination) {
    public record Endpoint(String infrastructure, String cityKey, int countryId, int cityId,
                           String site, String office, String physicalDigest, long deedVersion) {
        public Endpoint {
            CityLifeState.geography(countryId,cityId);
            if (infrastructure == null || !infrastructure.matches("[0-9a-f]{64}")
                    || cityKey == null || !cityKey.matches("[a-z0-9_.-]{1,16}:[a-z0-9_.-]{1,24}")
                    || site == null || !site.startsWith(cityKey + "/") || site.length() > 128
                    || office == null || office.isBlank() || office.length() > 96
                    || physicalDigest == null || !physicalDigest.matches("[0-9a-f]{64}") || deedVersion < 0)
                throw new IllegalArgumentException("Incomplete workshop address");
        }
    }

    private record Location(int country, int city) {}

    // Multiple districts in one city are valid. Aliases and split identities are not.
    static boolean uniqueCities(List<ImportedPremises> districts) {
        var names = new HashMap<String,Location>();
        var ids = new HashMap<Location,String>();
        for (var index : districts) {
            var location = new Location(index.countryId(),index.cityId());
            if (!location.equals(names.computeIfAbsent(index.cityKey(),k -> location))
                    || !index.cityKey().equals(ids.computeIfAbsent(location,k -> index.cityKey()))) return false;
        }
        return !names.isEmpty();
    }

    static Optional<Endpoint> address(ImportedPremises index, InstalledInstitutions.Binding binding,
                                      CityLifeState city, String planAddress, int country, int localCity) {
        var site = index.sites().get(binding.site());
        var office = binding.office();
        if (site == null || binding.kind() != FacilityKind.WORKSHOP || site.kind() != binding.kind()
                || index.countryId() != country || index.cityId() != localCity
                || !WorkshopCounterPolicy.available(city,index.infrastructure(),office,country,localCity))
            return Optional.empty();
        var deed = city.property(office);
        if (!office.equals(deed.id()) || !deed.address().equals(planAddress)) return Optional.empty();
        return Optional.of(new Endpoint(index.infrastructure(),index.cityKey(),country,localCity,
                binding.site(),office,binding.physicalDigest(),deed.version()));
    }

    public WorkshopFreight {
        Objects.requireNonNull(source);
        Objects.requireNonNull(destination);
        if (!source.infrastructure().equals(destination.infrastructure())
                || source.office().equals(destination.office()) || source.site().equals(destination.site())
                || source.cityKey().equals(destination.cityKey())
                || (source.countryId() == destination.countryId() && source.cityId() == destination.cityId()))
            throw new IllegalArgumentException("Expected two distinct cities in the same installation");
    }

    static Optional<WorkshopFreight> pair(Optional<Endpoint> from, Optional<Endpoint> to) {
        if (from.isEmpty() || to.isEmpty()) return Optional.empty();
        try { return Optional.of(new WorkshopFreight(from.get(),to.get())); }
        catch (IllegalArgumentException invalid) { return Optional.empty(); }
    }
}
