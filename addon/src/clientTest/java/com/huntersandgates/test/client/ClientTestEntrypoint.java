package com.huntersandgates.test.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** Selects one explicitly isolated fixture; never ships in the production addon. */
@Mod(value = "huntersgates_client_test", dist = Dist.CLIENT)
public final class ClientTestEntrypoint {
    public ClientTestEntrypoint() {
        boolean powers = Boolean.getBoolean("huntersgates.clientSmoke");
        boolean cities = Boolean.getBoolean("huntersgates.citySmoke");
        if (powers == cities) throw new IllegalStateException("Select exactly one isolated client test profile.");
        if (cities) new RenderedCitySmoke(); else new RenderedClientSmoke();
    }
}
