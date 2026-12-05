package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Reuses the exact same public standing and known-crisis boundaries as the Society portal. */
final class PhonePublicService {
    private PhonePublicService() {}
    static PhonePublic.Snapshot snapshot(ServerPlayer viewer, SocietyServicesState services) {
        var server = viewer.getServer();
        var countries = CountryServer.data(server);
        var ranks = new ArrayList<PhonePublic.Rank>();
        var rising = new ArrayList<PhonePublic.TrendStatus>();
        if (countries.healthy()) {
            var state = countries.state();
            addScope(viewer, services, -1, "International", ranks, rising);
            var citizen = state.citizen(viewer.getUUID());
            if (citizen != null && citizen.residence() >= 0 && citizen.residence() < state.countries().size())
                addScope(viewer, services, citizen.residence(), state.country(citizen.residence()).name(), ranks, rising);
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
        return new PhonePublic.Snapshot(countries.healthy(), MonsterSocietyServer.existingData(server) != null,
                ranks, PhonePublic.crises(crises), rising);
    }
    private static void addScope(ServerPlayer viewer, SocietyServicesState services, int country, String scope,
            List<PhonePublic.Rank> ranks, List<PhonePublic.TrendStatus> rising) {
        var board = CivicService.leaderboardView(viewer.getServer(), services.civic(), country, 3);
        ranks.addAll(PhonePublic.ranks(scope, board.entries().stream()
                .map(r -> new PhonePublic.RankSource(r.id(), r.category(), r.name(), r.score(), r.title(), r.source())).toList()));
        var trend = board.rising();
        rising.add(new PhonePublic.TrendStatus(scope, trend.available(), trend.notice(), trend.windowDescription()));
    }
}
