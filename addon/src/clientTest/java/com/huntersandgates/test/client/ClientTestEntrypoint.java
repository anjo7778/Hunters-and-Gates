package com.huntersandgates.test.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** Selects one explicitly isolated fixture; never ships in the production addon. */
@Mod(value = "huntersgates_client_test", dist = Dist.CLIENT)
public final class ClientTestEntrypoint {
    public ClientTestEntrypoint() {
        boolean powers = Boolean.getBoolean("huntersgates.clientSmoke");
        boolean cities = Boolean.getBoolean("huntersgates.citySmoke");
        boolean terrain = Boolean.getBoolean("huntersgates.cityAudit");
        boolean story = Boolean.getBoolean("huntersgates.storySmoke");
        boolean era = Boolean.getBoolean("huntersgates.eraSmoke");
        boolean modern = Boolean.getBoolean("huntersgates.modernSmoke");
        if ((powers ? 1 : 0) + (cities ? 1 : 0) + (terrain ? 1 : 0) + (modern ? 1 : 0) + (story ? 1 : 0) + (era ? 1 : 0) != 1)
            throw new IllegalStateException("Select exactly one isolated client test profile.");
        if (era) new RenderedEraFoundingSmoke();
        else if (story) new RenderedStorySmoke();
        else if (modern) new RenderedModernWorldSmoke();
        else if (terrain) new RenderedCityTerrainAudit();
        else if (cities) new RenderedCitySmoke(); else new RenderedClientSmoke();
    }
}
