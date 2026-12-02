package com.huntersandgates.phone;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicService;
import net.minecraft.server.level.ServerPlayer;

/** Optional Society dependency is only linked after its mod is confirmed loaded. */
final class PhoneSociety {
    private PhoneSociety() {}
    static PhoneFeed.Snapshot publicFeed(ServerPlayer viewer) {
        var services = SocietyServices.state(viewer.server);
        if (services == null) return PhoneFeed.unavailable();
        var snapshot = CivicService.snapshot(viewer, services.civic());
        return PhoneFeed.project(snapshot.news().stream().map(n -> new PhoneFeed.Source(
                n.id(), n.topic().name().replace('_', ' '), n.name(), n.detail(),
                n.country(), n.cycle(), n.anonymous(), n.verified())).toList());
    }
}
