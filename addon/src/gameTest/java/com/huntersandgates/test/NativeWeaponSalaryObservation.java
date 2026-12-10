package com.huntersandgates.test;

import java.util.Map;
import java.util.function.LongSupplier;
import net.minecraft.server.MinecraftServer;

/** A single exact fixture owns this passive test-only listener. Native salary
 * writes never depend on its result, and no native game object is modified. */
public final class NativeWeaponSalaryObservation {
    private static Session active;

    public static final class Session {
        private final MinecraftServer server;
        private final Object data, profile;
        private final NativeSalaryCreditWitness witness;
        private LongSupplier pendingWallet;

        private Session(MinecraftServer server, Object data, Object profile, long tick, long cycle) {
            this.server = server;
            this.data = data;
            this.profile = profile;
            witness = new NativeSalaryCreditWitness(server, data, profile, tick, cycle, 980, 2466);
        }

        public Map<String, Object> evidence() { return witness.evidence(); }

        public boolean verifiesBalances(double sellerGold, long buyerGold) {
            return witness.verifiesBalances(sellerGold, buyerGold);
        }
    }

    public static Session begin(MinecraftServer server, Object data, Object profile, long tick, long cycle) {
        if (server == null || !server.isSameThread() || active != null)
            throw new IllegalStateException("Native salary observation is already owned or off-thread");
        var session = new Session(server, data, profile, tick, cycle);
        active = session;
        return session;
    }

    public static void end(Session session) {
        if (session == null) return;
        if (!session.server.isSameThread()) return;
        if (active != session) {
            session.witness.unavailable("observation_owner_replaced");
            return;
        }
        active = null;
        session.pendingWallet = null;
        session.witness.close();
    }

    /** Fast rejection prevents allocation for all unrelated native profiles. */
    public static boolean tracks(MinecraftServer server, Object profile) {
        if (server == null || !server.isSameThread()) return false;
        var session = active;
        return session != null && session.server == server && session.profile == profile;
    }

    public static void enter(MinecraftServer server, long cycle) {
        if (server == null || !server.isSameThread()) return;
        var session = active;
        if (session == null || session.server != server) return;
        try { session.witness.enter(server, cycle, server.overworld().getGameTime()); }
        catch (RuntimeException | Error failure) { unavailable(server, "native_head", failure); }
    }

    public static void before(MinecraftServer server, NativeSalaryCreditWitness.Before value,
                              LongSupplier originalWallet) {
        if (server == null || !server.isSameThread()) return;
        var session = active;
        if (session == null || session.server != server || value.profile() != session.profile) return;
        try {
            if (session.pendingWallet != null) session.witness.unavailable("overlapping_salary_field");
            session.pendingWallet = originalWallet;
            session.witness.before(NativeSalaryCreditWitness.Site.SALARY, value);
        } catch (RuntimeException | Error failure) { unavailable(server, "salary_before", failure); }
    }

    /** The native profile/income locals end immediately after PUTFIELD.
     * Read the exact original profile captured before that instruction instead. */
    public static void after(MinecraftServer server, long cycle) {
        if (server == null || !server.isSameThread()) return;
        var session = active;
        if (session == null || session.server != server || session.pendingWallet == null) return;
        var wallet = session.pendingWallet;
        session.pendingWallet = null;
        try { session.witness.after(server, cycle, server.overworld().getGameTime(), wallet.getAsLong()); }
        catch (RuntimeException | Error failure) { unavailable(server, "salary_after", failure); }
    }

    public static void leave(MinecraftServer server, long cycle) {
        if (server == null || !server.isSameThread()) return;
        var session = active;
        if (session == null || session.server != server) return;
        try { session.witness.leave(server, cycle, server.overworld().getGameTime()); }
        catch (RuntimeException | Error failure) { unavailable(server, "native_return", failure); }
    }

    public static void unavailable(MinecraftServer server, String boundary, Throwable failure) {
        if (server == null || !server.isSameThread()) return;
        var session = active;
        if (session == null || session.server != server) return;
        // Only bounded observer state changes. The original native callback
        // continues; even an observation error cannot cancel its financial write.
        session.witness.unavailable(boundary + ":" + failure.getClass().getName());
    }

    private NativeWeaponSalaryObservation() {}
}
