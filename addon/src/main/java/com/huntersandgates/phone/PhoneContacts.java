package com.huntersandgates.phone;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

final class PhoneContacts {
    record Known(UUID id, long cycle, String disclosedName, String connection) {}
    private PhoneContacts() {}
    static List<PhoneInbox.Contact> project(List<Known> candidates) {
        var seen = new HashSet<UUID>();
        return candidates.stream().filter(k -> k.cycle() >= 0 && !k.disclosedName().isBlank())
                .sorted(Comparator.comparingLong(Known::cycle).reversed().thenComparing(Known::id)
                        .thenComparing(Known::connection))
                .filter(k -> seen.add(k.id())).limit(PhoneInbox.MAX_CONTACTS)
                .map(k -> new PhoneInbox.Contact(PhoneInbox.clean(k.disclosedName(), PhoneInbox.MAX_NAME),
                        PhoneInbox.clean(k.connection(), PhoneInbox.MAX_NAME))).toList();
    }
}
