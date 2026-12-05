package com.huntersandgates.monster.trial;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Bounded, ephemeral consent. It is never a saved admission or a generation entitlement. */
final class AdaptiveTrialConsents {
    static final int MAX_GATES = 32;
    static final long CONSENT_TICKS = 200;
    record Offer(UUID gate, String profileSha256, List<AdaptiveTrialAdmission.Member> members) {
        Offer {
            if (gate == null) throw new IllegalArgumentException("Missing original native gate");
            AdaptiveTrialAdmission.requireDigest(profileSha256);
            members = AdaptiveTrialAdmission.requireMembers(members);
        }
    }
    private record Consent(Object nativeSession, long issued, long expires) {
        boolean current(Object actualSession, long now) {
            return nativeSession == actualSession && now >= issued && now <= expires;
        }
    }
    private static final class Gate {
        final Offer offer;
        final Map<UUID, Consent> players = new HashMap<>();
        Gate(Offer offer) { this.offer = offer; }
    }
    private final Map<UUID, Gate> gates = new LinkedHashMap<>();

    String consent(Offer offer, UUID caller, Object canonicalNativeSession, long now) {
        if (offer == null || caller == null || canonicalNativeSession == null || now < 0 || now > Long.MAX_VALUE - CONSENT_TICKS)
            return "Native consent context is unavailable";
        if (offer.members().stream().noneMatch(member -> member.player().equals(caller)))
            return "The caller is outside the native party roster";
        expire(now);
        var previous = gates.get(offer.gate());
        if (previous == null && gates.size() >= MAX_GATES) return "The bounded native trial consent queue is full";
        var priorConsent = previous == null ? null : previous.players.get(caller);
        if (previous == null || !previous.offer.equals(offer)
                || priorConsent != null && priorConsent.nativeSession() != canonicalNativeSession) {
            previous = new Gate(offer); gates.put(offer.gate(), previous);
        }
        previous.players.put(caller, new Consent(canonicalNativeSession, now, now + CONSENT_TICKS));
        return "";
    }

    String blocker(Offer offer, Map<UUID, ?> canonicalNativeSessions, long now) {
        if (offer == null) return "Native consent context is unavailable";
        if (canonicalNativeSessions == null || now < 0) {
            revoke(offer.gate()); return "Native consent context is unavailable";
        }
        expire(now); var gate = gates.get(offer.gate());
        if (gate == null) return "The gate, roster, rules, or native levels require fresh consent";
        if (!gate.offer.equals(offer)) {
            revoke(offer.gate()); return "The gate, roster, rules, or native levels require fresh consent";
        }
        if (canonicalNativeSessions.size() != offer.members().size()) {
            revoke(offer.gate()); return "The current native party roster changed";
        }
        boolean incomplete = false;
        for (var member : offer.members()) {
            var current = canonicalNativeSessions.get(member.player()); var consent = gate.players.get(member.player());
            if (current == null || consent != null && consent.nativeSession() != current) {
                revoke(offer.gate()); return "The current native participant session changed";
            }
            if (consent == null || !consent.current(current, now)) incomplete = true;
        }
        return incomplete ? "Every current native participant must consent to this exact trial" : "";
    }

    /** Called only after native delayed entry has revalidated, immediately before native generation. */
    boolean consume(Offer offer, Map<UUID, ?> canonicalNativeSessions, long now) {
        if (!blocker(offer, canonicalNativeSessions, now).isEmpty()) return false;
        gates.remove(offer.gate()); return true;
    }
    void revoke(UUID gate) { gates.remove(gate); }
    void clear() { gates.clear(); }
    int size() { return gates.size(); }

    private void expire(long now) {
        gates.values().removeIf(gate -> {
            gate.players.values().removeIf(consent -> now < consent.issued() || now > consent.expires());
            return gate.players.isEmpty();
        });
    }
}
