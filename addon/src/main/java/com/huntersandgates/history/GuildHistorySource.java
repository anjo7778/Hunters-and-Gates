package com.huntersandgates.history;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;

/** Only a committed change between two distinct native guild leaders is succession. */
public final class GuildHistorySource {
    private GuildHistorySource() {}

    public static Optional<Event> succession(UUID guild, UUID former, UUID successor,
                                              UUID region, long cycle, boolean sameNativeOwner,
                                              boolean discloseBoth) {
        Objects.requireNonNull(guild);
        Objects.requireNonNull(region);
        if (cycle < 0 || !sameNativeOwner || former == null || successor == null ||
                former.equals(successor) || guild.equals(former) || guild.equals(successor))
            return Optional.empty();
        UUID id = UUID.nameUUIDFromBytes(("huntersgates:history:guild-succession:v1:" +
                guild + ":" + former + ":" + successor + ":" + cycle).getBytes(StandardCharsets.UTF_8));
        return Optional.of(new Event(id, cycle, region,
                discloseBoth ? Kind.SUCCESSION : Kind.GUILD_LEADERSHIP_REPORTED,
                Origin.COMMITTED, Visibility.PUBLIC,
                discloseBoth ? List.of(guild, former, successor) : List.of(), List.of()));
    }
}
