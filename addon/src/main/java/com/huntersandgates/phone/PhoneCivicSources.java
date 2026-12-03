package com.huntersandgates.phone;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Stable notices from authoritative records; this class cannot create offers or licenses. */
final class PhoneCivicSources {
    private PhoneCivicSources() {}
    private static UUID key(String scope, UUID id, String discriminator) {
        return UUID.nameUUIDFromBytes(("huntersgates:phone:" + scope + ":" + id + ":" + discriminator)
                .getBytes(StandardCharsets.UTF_8));
    }
    static PhoneInbox.Source license(UUID viewer, UUID owner, String rank, String status,
                                     int country, long evaluatedCycle) {
        if (!viewer.equals(owner) || country < 0 || country > 31 || evaluatedCycle < 0
                || "UNREGISTERED".equals(status)) return null;
        String description = rank + " · " + status + " · country #" + country;
        return new PhoneInbox.Source(owner, new PhoneInbox.Notice(
                key("license", owner, evaluatedCycle + ":" + description), null, PhoneInbox.Kind.ASSOCIATION,
                PhoneInbox.Status.RECORDED, evaluatedCycle, PhoneInbox.clean("Hunter license: " + description, PhoneInbox.MAX_TEXT)));
    }
    static PhoneInbox.Source civic(UUID viewer, UUID subject, UUID event, String topic, String detail,
                                    long cycle, boolean verified) {
        if (!verified || !viewer.equals(subject) || !List.of("REGISTRATION", "REASSESSMENT", "MIGRATION", "RETIREMENT").contains(topic))
            return null;
        return new PhoneInbox.Source(subject, new PhoneInbox.Notice(key("civic", event, ""), null,
                PhoneInbox.Kind.ASSOCIATION, PhoneInbox.Status.RECORDED, cycle,
                PhoneInbox.clean(topic.replace('_', ' ') + ": " + detail, PhoneInbox.MAX_TEXT)));
    }
    static PhoneInbox.Source recruitment(UUID viewer, UUID guildOwner, UUID offer, String guild,
                                          int country, long updated, String nativeStatus, boolean open) {
        if (!viewer.equals(guildOwner) || country < 0 || country > 31 || updated < 0) return null;
        var status = "ACCEPTED".equals(nativeStatus) ? PhoneInbox.Status.ACCEPTED
                : open ? PhoneInbox.Status.PENDING : PhoneInbox.Status.CLOSED;
        return new PhoneInbox.Source(guildOwner, new PhoneInbox.Notice(key("recruitment", offer, ""), null,
                PhoneInbox.Kind.RECRUITMENT, status, updated,
                PhoneInbox.clean(guild + " · office #" + country + " · " + nativeStatus, PhoneInbox.MAX_TEXT)));
    }
}
