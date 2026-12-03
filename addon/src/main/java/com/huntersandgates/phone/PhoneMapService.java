package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import java.util.ArrayList;
import net.minecraft.server.level.ServerPlayer;

/** Reads the same saved public geography used by Countries, without loading or generating any chunks. */
final class PhoneMapService {
    private PhoneMapService() {}
    static PhoneMap.View snapshot(ServerPlayer viewer) {
        CountryServer.requireThread(viewer.getServer());
        var saved = CountryServer.data(viewer.getServer());
        if (!saved.healthy()) return PhoneMap.unavailable();
        var sites = new ArrayList<PhoneMap.Site>();
        for (var country : saved.state().countries()) for (var city : country.cities())
            sites.add(new PhoneMap.Site(country.id(), city.id(),
                    PhoneInbox.clean(country.name(), PhoneMap.MAX_LABEL), PhoneInbox.clean(city.name(), PhoneMap.MAX_LABEL),
                    city.x(), city.z(), city.capital()));
        return PhoneMap.directory(sites);
    }
}
