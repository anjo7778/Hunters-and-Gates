package com.huntersandgates.phone;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/** Connection-instance scoped, single-use, server-thread-only leases. Never saved or reused after reconnect. */
final class PhoneBankSessions {
    private static final Map<ServerPlayer, PhoneBank.Lease> LEASES = new WeakHashMap<>();
    private PhoneBankSessions() {}
    static void invalidate(ServerPlayer player) { LEASES.remove(player); }
    static UUID issue(ServerPlayer player, PhoneBank.Quote quote) {
        invalidate(player);
        if (quote.receipts().isEmpty()) return null;
        UUID token = UUID.randomUUID();
        LEASES.put(player, new PhoneBank.Lease(player.getUUID(), token, player.server.overworld().getGameTime(), quote));
        return token;
    }
    static PhoneBank.Lease consume(ServerPlayer player, UUID token) {
        return consume(LEASES, player, token);
    }

    static <C> PhoneBank.Lease consume(Map<C, PhoneBank.Lease> sessions, C connection, UUID token) {
        var lease = sessions.get(connection);
        return lease != null && lease.token().equals(token) && sessions.remove(connection, lease) ? lease : null;
    }
}
