package com.huntersandgates.history;

import com.huntersandgates.country.CountryServer;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import static com.huntersandgates.history.HistoryArchiveView.*;

/** Authenticated, read-only public archive projection. */
public final class HistoryArchiveService {
    private HistoryArchiveService() {}

    public static View read(ServerPlayer player, Query query) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread() ||
                !ModList.get().isLoaded("hunter_society"))
            return unavailable(Status.UNAVAILABLE, query.filter());
        var server = player.getServer();
        var state = NativeChronicleRuntime.snapshot(server);
        if (state.status() == ChronicleStorage.Status.ABSENT)
            return unavailable(Status.NOT_CONFIGURED, query.filter());
        if (state.status() != ChronicleStorage.Status.CONFIGURED)
            return unavailable(Status.UNAVAILABLE, query.filter());

        var history = state.chronicle();
        var countries = CountryServer.data(server);
        var names = new HashMap<UUID, String>();
        boolean incomplete = !countries.healthy() || NativeChronicleRuntime.monsterImportBlocked(history);
        if (countries.healthy()) {
            var countryState = countries.state();
            incomplete |= countryState.diplomaticHistoryOverflow() > 0 || countryState.seed() != history.seed();
            if (countryState.seed() == history.seed()) {
                for (var country : countryState.countries())
                    names.put(CivicChronicleSource.countryRegion(countryState.seed(), country.id()), country.name());
            }
        }
        return HistoryArchiveProjection.page(history, names, query, incomplete);
    }
}
