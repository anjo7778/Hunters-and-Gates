package com.huntersandgates.society.gate;

import java.util.*;
import java.util.function.Predicate;

/** One Gate's application. A reservation never substitutes for current raid clearance. */
record IndependentReservation(UUID group, String digest, UUID gate, List<UUID> party) {
    IndependentReservation {
        Objects.requireNonNull(group);
        Objects.requireNonNull(gate);
        if (!digest.matches("[0-9a-f]{64}") || party.size()!=3 || new HashSet<>(party).size()!=3)
            throw new IllegalArgumentException("Invalid E party reservation");
        party=party.stream().sorted().toList();
    }

    String legacy() { return group+"/"+digest; }
    String encode() { return legacy()+"/"+gate+"/"+party.get(0)+"/"+party.get(1)+"/"+party.get(2); }

    /** Pre-upgrade pins may finish the same fully revalidated trip. Never infer their cancelled roster. */
    boolean matches(String value) { return encode().equals(value) || legacy().equals(value); }

    static Optional<IndependentReservation> read(String value) {
        if (value==null || value.length()!=249) return Optional.empty();
        var parts=value.split("/",-1);
        if (parts.length!=6) return Optional.empty();
        try {
            var pin=new IndependentReservation(UUID.fromString(parts[0]),parts[1],UUID.fromString(parts[2]),
                    List.of(UUID.fromString(parts[3]),UUID.fromString(parts[4]),UUID.fromString(parts[5])));
            if (pin.encode().equals(value)) return Optional.of(pin);
        } catch (IllegalArgumentException malformed) {
            // Unknown or damaged records remain reserved.
        }
        return Optional.empty();
    }

    boolean replaceable(UUID site, UUID nextGroup, Predicate<IndependentReservation> confirmed) {
        return gate.equals(site) && nextGroup!=null && !group.equals(nextGroup)
                && confirmed.test(this);
    }
}
