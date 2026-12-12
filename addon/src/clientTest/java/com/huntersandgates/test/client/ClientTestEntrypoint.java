package com.huntersandgates.test.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** Selects one explicitly isolated fixture; never ships in the production addon. */
@Mod(value = "huntersgates_client_test", dist = Dist.CLIENT)
public final class ClientTestEntrypoint {
    public ClientTestEntrypoint() {
        boolean sans = Boolean.getBoolean("huntersgates.sansRangedClient");
        boolean powers = Boolean.getBoolean("huntersgates.clientSmoke");
        boolean cities = Boolean.getBoolean("huntersgates.citySmoke");
        boolean terrain = Boolean.getBoolean("huntersgates.cityAudit");
        boolean locomotion = Boolean.getBoolean("huntersgates.npcLocomotionSmoke");
        boolean modern = Boolean.getBoolean("huntersgates.modernSmoke");
        boolean food = Boolean.getBoolean("huntersgates.foodSmoke");
        if ((sans ? 1 : 0) + (powers ? 1 : 0) + (cities ? 1 : 0) + (terrain ? 1 : 0) + (modern ? 1 : 0) + (food ? 1 : 0) + (locomotion ? 1 : 0) != 1)
            throw new IllegalStateException("Select exactly one isolated client test profile.");
        if (sans) {
            if ("levitation".equals(System.getProperty("huntersgates.sansRangedClientVariant"))) new SansLevitationClientProof();
            else new SansRangedClientProof();
        }
        else if (modern) new RenderedModernWorldSmoke();
        else if (locomotion) new RenderedNpcLocomotionSmoke();
        else if (food) new FoodClientSmoke();
        else if (terrain) new RenderedCityTerrainAudit();
        else if (cities) new RenderedCitySmoke(); else new RenderedClientSmoke();
    }
}
