package com.huntersandgates.country;

import java.util.List;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;

/** Fresh native geography only. A proposed city still has to pass the ordinary
 * terrain survey, admission and physical construction after this step. */
public final class StartingRegionPlacement {
    private StartingRegionPlacement() {}

    public static List<Country> propose(CountryConfig config, List<Country> original) {
        if (!config.settlementLayout().modern() || config.regionalCities() < 2) return original;
        int x = config.originX(), z = config.originZ();
        Country owner = null;
        for (Country candidate : original) {
            if (candidate.geography() == null || !candidate.contains(x, z)) continue;
            if (owner != null) return original; // ambiguous border
            owner = candidate;
        }
        if (owner == null) return original;
        // Keep the original capital, all identities and the last (coastal) proposal.
        City regional = owner.cities().get(1);
        City capital = owner.cities().getFirst();
        int radius = regional.radius();
        // Leave an entire regional radius plus the transition apron on the
        // spawn side even if the terrain owner moves the city one radius back.
        int offset = 3 * radius + 64;
        for (City current : owner.cities()) {
            if (Math.hypot(current.x()-x, current.z()-z) <= offset + 2*radius) return original;
        }
        var geography = owner.geography();
        var projection = geography.projection();
        int component = geography.region().componentContaining(projection.longitude(x), projection.latitude(z));
        if (component < 0) return original;
        int dx = capital.x()-x, dz = capital.z()-z;
        // Prefer the way toward the capital. Reject detached islands and
        // reserve all nine possible survey footprints without loading chunks.
        int ax = Math.abs(dx) > Math.abs(dz) ? Integer.signum(dx) : 0;
        int az = ax == 0 ? Integer.signum(dz) : 0;
        for (int turn = 0; turn < 4; turn++) {
            int px = x + ax*offset, pz = z + az*offset;
            int next = -az; az = ax; ax = next;
            if (!owner.containsRectangle(Math.min(x,px),Math.min(z,pz),Math.max(x,px),Math.max(z,pz))
                    || !owner.containsFootprint(px,pz,2*radius)
                    || geography.region().componentContaining(projection.longitude(px),projection.latitude(pz)) != component)
                continue;
            boolean clear = true;
            for (City other : owner.cities()) {
                if (other.id() == regional.id()) continue;
                int clearance = 2*(other.radius()+radius);
                if (Math.abs(px-other.x()) <= clearance && Math.abs(pz-other.z()) <= clearance) {
                    clear = false;
                    break;
                }
            }
            if (!clear) continue;
            Country updated = owner.withSite(new City(regional.id(),regional.name(),px,pz,radius,false));
            return original.stream().map(country -> country.id()==updated.id() ? updated : country).toList();
        }
        return original;
    }
}
