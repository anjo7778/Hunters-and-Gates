package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Reuses the exact same public standing and known-crisis boundaries as the Society portal. */
final class PhonePublicService {
    private PhonePublicService() {}
    static PhonePublic.Snapshot snapshot(ServerPlayer viewer, SocietyServicesState services) {
        if (!SocietyServices.currentPhoneViewer(viewer, services)) return PhonePublic.unavailable();
        var server = viewer.getServer();
        var countries = CountryServer.data(server);
        var ranks = new ArrayList<PhonePublic.Rank>();
        if (countries.healthy()) {
            var state = countries.state();
            ranks.addAll(PhonePublic.ranks("International", sources(viewer, services, -1)));
            var citizen = state.citizen(viewer.getUUID());
            if (citizen != null && citizen.residence() >= 0 && citizen.residence() < state.countries().size())
                ranks.addAll(PhonePublic.ranks(state.country(citizen.residence()).name(),
                        sources(viewer, services, citizen.residence())));
        }
        // No generation, discovery, forced chunk loads or calls into raw incident state.
        var reports = MonsterSocietyServer.crisisReports(viewer);
        var crises = new ArrayList<PhonePublic.CrisisSource>();
        for (var report : reports) {
            String region = "Unassigned region";
            if (countries.healthy()) {
                var state = countries.state();
                int country = state.countryAt(report.x(), report.z());
                if (country >= 0) region = state.country(country).name();
            }
            crises.add(new PhonePublic.CrisisSource(report.id(), report.name(), report.phase().name(), region,
                    report.reportedDay(), report.advisory()));
        }
        if (!SocietyServices.currentPhoneViewer(viewer, services)) return PhonePublic.unavailable();
        return new PhonePublic.Snapshot(countries.healthy(), MonsterSocietyServer.existingData(server) != null,
                ranks, PhonePublic.crises(crises));
    }
    private static List<PhonePublic.RankSource> sources(ServerPlayer viewer, SocietyServicesState services, int scope) {
        return CivicService.leaderboards(viewer.getServer(), services.civic(), scope, 3).stream()
                .map(r -> new PhonePublic.RankSource(r.id(), r.category(), r.name(), r.score(), r.title(), r.source())).toList();
    }
}
