package com.huntersandgates.test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Test-only accounting protocol. It observes an original native field write;
 * it never reads or changes a game object, account, clock or native instruction. */
public final class NativeSalaryCreditWitness {
    public enum Site { SALARY, WALLET_INITIALIZATION }

    public record Before(Object server, Object data, Object profile, long tick, long cycle,
                         long wallet, long income, long cap, long salary, boolean canonical,
                         boolean currentCycle, boolean active, boolean customizedSalary,
                         String rank, int level, int potential, String role) {}

    private final Object server, data, profile;
    private final long started, initialCycle, originalRemainder, originalSalary;
    private long invocation, invocationCycle = -1, invocationTick = -1;
    private boolean invocationOpen, closed;
    private Before pending;
    private Map<String, Object> credit = Map.of();
    private Map<String, Object> firstAttempt = Map.of(), lastAttempt = Map.of();
    private int attempts;
    private String failure = "";

    public NativeSalaryCreditWitness(Object server, Object data, Object profile, long started,
                                     long initialCycle, long originalRemainder, long originalSalary) {
        this.server = Objects.requireNonNull(server);
        this.data = Objects.requireNonNull(data);
        this.profile = Objects.requireNonNull(profile);
        if (started < 0 || initialCycle < 0 || originalRemainder <= 0 || originalSalary <= 0)
            throw new IllegalArgumentException("Invalid declared salary observation boundary");
        this.started = started;
        this.initialCycle = initialCycle;
        this.originalRemainder = originalRemainder;
        this.originalSalary = originalSalary;
    }

    public boolean enter(Object actualServer, long cycle, long tick) {
        if (!usable()) return false;
        if (actualServer != server) return reject("wrong_server");
        if (invocationOpen) return reject("overlapping_native_invocation");
        if (!withinWindow(tick)) return reject("outside_original_observation_window");
        invocationOpen = true;
        invocation++;
        invocationCycle = cycle;
        invocationTick = tick;
        return true;
    }

    public boolean before(Site site, Before value) {
        if (!usable()) return false;
        attempts++;
        lastAttempt = attempted(site, value);
        if (firstAttempt.isEmpty()) firstAttempt = lastAttempt;
        if (site != Site.SALARY) return reject("wallet_initialization_is_not_salary");
        if (value == null || value.server() != server || value.data() != data || value.profile() != profile)
            return reject("wrong_native_owner");
        if (!invocationOpen || pending != null) return reject("missing_or_overlapping_before_boundary");
        if (!credit.isEmpty()) return reject("duplicate_salary_credit");
        if (value.tick() != invocationTick || !withinWindow(value.tick())
                || value.cycle() != invocationCycle || initialCycle == Long.MAX_VALUE
                || value.cycle() != initialCycle + 1)
            return reject("wrong_native_cycle_or_tick");
        if (!value.canonical() || !value.currentCycle() || !value.active() || value.customizedSalary()
                || !"S".equals(value.rank()) || value.level() != 100 || value.potential() != 50
                || !"Tanker".equals(value.role())) return reject("changed_original_profile");
        if (value.wallet() != originalRemainder || value.wallet() <= 0
                || value.income() != originalSalary || value.salary() != originalSalary)
            return reject("unexplained_wallet_or_income");
        long expected;
        try { expected = Math.addExact(value.wallet(), value.income()); }
        catch (ArithmeticException overflow) { return reject("salary_addition_overflow"); }
        if (value.cap() < expected) return reject("capped_native_credit");
        pending = value;
        return true;
    }

    public boolean after(Object actualServer, long cycle, long tick, long actualWallet) {
        if (!usable()) return false;
        if (actualServer != server || !invocationOpen || pending == null)
            return reject("missing_exact_before_boundary");
        if (cycle != invocationCycle || tick != invocationTick || !withinWindow(tick))
            return reject("changed_after_cycle_or_tick");
        long expected;
        try { expected = Math.addExact(pending.wallet(), pending.income()); }
        catch (ArithmeticException overflow) { return reject("salary_addition_overflow"); }
        if (actualWallet != expected) return reject("native_write_did_not_match_original_income");
        credit = Map.of("invocation", invocation, "cycle", cycle, "tick", tick,
                "before", pending.wallet(), "after", actualWallet,
                "native_income", pending.income(), "native_cap", pending.cap());
        pending = null;
        return true;
    }

    public boolean leave(Object actualServer, long cycle, long tick) {
        if (!usable()) return false;
        if (actualServer != server || !invocationOpen || cycle != invocationCycle || tick != invocationTick)
            return reject("missing_or_changed_native_return");
        if (pending != null) return reject("missing_exact_after_boundary");
        invocationOpen = false;
        return true;
    }

    public void unavailable(String boundary) { reject("observer_unavailable:" + boundary); }

    public void close() {
        if (closed) return;
        if (invocationOpen || pending != null) reject("native_observation_incomplete_at_close");
        closed = true;
    }

    public boolean valid() { return failure.isEmpty() && !invocationOpen && pending == null; }

    public long verifiedIncome() {
        if (!valid()) throw new IllegalStateException("Incomplete native salary witness: " + failure);
        return credit.isEmpty() ? 0 : originalSalary;
    }

    /** Zero events never explain an increased wallet; all other unexplained
     * credits and debits remain failures even with one genuine salary event. */
    public boolean verifiesBalances(double sellerGold, long buyerGold) {
        if (!valid() || sellerGold != 20.0) return false;
        try { return buyerGold == Math.addExact(originalRemainder, verifiedIncome()); }
        catch (ArithmeticException overflow) { return false; }
    }

    public Map<String, Object> evidence() {
        var result = new LinkedHashMap<String, Object>();
        result.put("scope", "Passive salary-instruction witness; current original assertion unchanged");
        result.put("site", "HunterMarketManager.runDaily:marketGold:PUTFIELD:ordinal1");
        result.put("declared_start_tick", started);
        result.put("declared_initial_cycle", initialCycle);
        result.put("declared_buyer_remainder", originalRemainder);
        result.put("declared_native_salary", originalSalary);
        result.put("owner_server_identity", identity(server));
        result.put("owner_data_identity", identity(data));
        result.put("owner_profile_identity", identity(profile));
        result.put("native_invocations", invocation);
        result.put("invocation_open", invocationOpen);
        result.put("before_pending", pending != null);
        result.put("closed", closed);
        result.put("valid", valid());
        result.put("failure", failure);
        result.put("credit", credit);
        result.put("salary_field_attempts", attempts);
        result.put("first_salary_field_attempt", firstAttempt);
        result.put("last_salary_field_attempt", lastAttempt);
        result.put("verified_income", valid() ? verifiedIncome() : 0);
        return Map.copyOf(result);
    }

    private boolean usable() {
        if (closed) return reject("observer_already_closed");
        return failure.isEmpty();
    }

    private boolean withinWindow(long tick) { return tick >= started && tick - started < 700; }

    private static Map<String, Object> attempted(Site site, Before value) {
        if (value == null) return Map.of("site", String.valueOf(site), "frame_present", false);
        var row = new LinkedHashMap<String, Object>();
        row.put("site", String.valueOf(site));
        row.put("frame_present", true);
        row.put("server_identity", identity(value.server()));
        row.put("data_identity", identity(value.data()));
        row.put("profile_identity", identity(value.profile()));
        row.put("tick", value.tick()); row.put("cycle", value.cycle());
        row.put("wallet", value.wallet()); row.put("income", value.income());
        row.put("cap", value.cap()); row.put("salary", value.salary());
        row.put("canonical", value.canonical()); row.put("current_cycle", value.currentCycle());
        row.put("active", value.active()); row.put("customized_salary", value.customizedSalary());
        row.put("rank", String.valueOf(value.rank())); row.put("level", value.level());
        row.put("potential", value.potential()); row.put("role", String.valueOf(value.role()));
        return Map.copyOf(row);
    }

    private static String identity(Object object) {
        return object == null ? "absent" : Integer.toUnsignedString(System.identityHashCode(object));
    }

    private boolean reject(String reason) {
        if (failure.isEmpty()) failure = reason;
        return false;
    }
}
