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
        boolean modern = Boolean.getBoolean("huntersgates.modernSmoke");
        boolean calendar = Boolean.getBoolean("huntersgates.calendarClient");
        boolean clash = Boolean.getBoolean("huntersgates.clashFeedbackClient");
        boolean talent = Boolean.getBoolean("huntersgates.talentClient");
        if ((powers ? 1 : 0) + (cities ? 1 : 0) + (terrain ? 1 : 0) + (modern ? 1 : 0) + (calendar ? 1 : 0) + (clash ? 1 : 0) + (talent ? 1 : 0) != 1)
            throw new IllegalStateException("Select exactly one isolated client test profile.");
        if (talent) new RenderedTalentClient();
        else if (clash) new RenderedClashFeedbackClient();
        else if (calendar) new RenderedCalendarClient();
        else if (modern) new RenderedModernWorldSmoke();
        else if (terrain) new RenderedCityTerrainAudit();
        else if (cities) new RenderedCitySmoke(); else new RenderedClientSmoke();
    }
}
