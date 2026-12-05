package com.huntersandgates.power;

import com.huntersandgates.HuntersGates;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;

/** Scoped verification of named addon consumers of original SLR MP; never another mana owner. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class NativeManaPayments {
    private static final int MAX_DEPTH = 16, MAX_STATUS = 256;
    private static final ThreadLocal<Deque<QuoteCapture>> QUOTES = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Deque<Scope>> SCOPES = ThreadLocal.withInitial(ArrayDeque::new);
    private static final Map<ServerPlayer, Observation> STATUS = new WeakHashMap<>();
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private static final class QuoteCapture { int count; double rounded; }
    private record Observation(NativeManaArithmetic.Limit limit, long tick, long shown, Object connection) {}
    public record Payment(boolean paid, double before, double after) {}

    /** Original identity only. This snapshot grants no resource write or independent cast permission. */
    static final class Owner {
        private final ServerPlayer player;
        private final Object connection, level;
        private final SololevelingModVariables.PlayerVariables state;
        private Owner(ServerPlayer player, SololevelingModVariables.PlayerVariables state) {
            this.player = player; this.connection = player.connection; this.level = player.level(); this.state = state;
        }
        private boolean matches(Entity actor, SololevelingModVariables.PlayerVariables current) {
            return actor == player && current == state && player.connection == connection && player.level() == level;
        }
    }

    /** Invalidity observed in a nested same-actor call also retires matching open parent invocations. */
    public static final class Scope implements AutoCloseable {
        private final Entity actor;
        private final Owner owner;
        private final Runnable invalidated;
        private boolean closed, retired;
        private Scope(Entity actor, Owner owner, Runnable invalidated) { this.actor = actor; this.owner = owner; this.invalidated = invalidated; }
        @Override public void close() {
            if (closed) return;
            var scopes = SCOPES.get();
            if (scopes.peek() != this) throw new IllegalStateException("Native mana scopes closed out of order");
            scopes.pop(); if (scopes.isEmpty()) SCOPES.remove(); closed = true;
        }
    }

    static Scope observeInvalidity(Entity actor, Owner owner, Runnable invalidated) {
        var scopes = SCOPES.get();
        if (scopes.size() >= MAX_DEPTH) throw new IllegalStateException("Native mana scope depth exceeded");
        var scope = new Scope(actor, owner, invalidated); scopes.push(scope);
        try { sameOwner(actor, owner); return scope; }
        catch (RuntimeException | Error failure) { scope.close(); throw failure; }
    }

    static Owner captureOwner(Entity actor) {
        var current = state(actor);
        if (current == null) { reject(actor, NativeManaArithmetic.Limit.OWNER_CHANGED); return null; }
        return new Owner((ServerPlayer) actor, current);
    }

    static boolean sameOwner(Entity actor, Owner owner) {
        var current = state(actor);
        if (owner == null || current == null || !owner.matches(actor, current)) {
            reject(actor, NativeManaArithmetic.Limit.OWNER_CHANGED); return false;
        }
        return true;
    }

    /** Even a nested noncontributed entry may actually observe an open payer's changed identity. */
    static void observeOpenOwners(Entity actor) {
        if (SCOPES.get().stream().anyMatch(scope -> scope.actor == actor && !scope.closed) && state(actor) == null)
            reject(actor, NativeManaArithmetic.Limit.OWNER_CHANGED);
    }

    /** Called only from the pinned costFor's actual Math.ceil operation; its original value is returned unchanged. */
    public static void roundedNativeQuote(double rounded) {
        var capture = QUOTES.get().peek();
        if (capture == null) return;
        boolean nativeBoundary = WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getDeclaringClass)
                .dropWhile(type -> type == NativeManaPayments.class).findFirst()
                .map(type -> type.getName().equals("net.solocraft.util.ManaRules")).orElse(false));
        if (!nativeBoundary) throw new IllegalStateException("Original native mana quote boundary required");
        capture.count = Math.min(2, capture.count + 1); capture.rounded = rounded;
    }

    /** Uses actual native parameters supplied by the original caller; no stage/target substitution. */
    public static NativeManaArithmetic.Quote inspectQuote(Entity actor, IntSupplier original) {
        var owner = actor instanceof ServerPlayer ? captureOwner(actor) : null;
        if (HunterMana.isFree(actor)) {
            int value = original.getAsInt();
            return checkedQuoteOwner(actor, owner, new NativeManaArithmetic.Quote(value, 0, NativeManaArithmetic.Limit.NONE));
        }
        var captures = QUOTES.get();
        if (captures.size() >= MAX_DEPTH) {
            int value = original.getAsInt();
            return checkedQuoteOwner(actor, owner, new NativeManaArithmetic.Quote(value, Double.NaN, NativeManaArithmetic.Limit.QUOTE_OBSERVATION));
        }
        var capture = new QuoteCapture(); captures.push(capture); int value;
        try { value = original.getAsInt(); }
        finally {
            if (captures.peek() != capture) throw new IllegalStateException("Native mana quotes closed out of order");
            captures.pop(); if (captures.isEmpty()) QUOTES.remove();
        }
        var quote = capture.count == 1 ? NativeManaArithmetic.quote(capture.rounded, value)
                : new NativeManaArithmetic.Quote(value, Double.NaN, NativeManaArithmetic.Limit.QUOTE_OBSERVATION);
        return checkedQuoteOwner(actor, owner, quote);
    }

    private static NativeManaArithmetic.Quote checkedQuoteOwner(Entity actor, Owner owner, NativeManaArithmetic.Quote quote) {
        return actor instanceof ServerPlayer && !sameOwner(actor, owner)
                ? new NativeManaArithmetic.Quote(quote.amount(), quote.rounded(), NativeManaArithmetic.Limit.OWNER_CHANGED) : quote;
    }

    /** An unsupported quote is -1 only to our own checked admission/preview consumers, never a native free-price token. */
    public static int quote(Entity actor, AbilityCost band) {
        var quote = inspectQuote(actor, () -> HunterMana.cost(actor, band));
        if (!quote.supported()) reject(actor, quote.limit());
        return quote.supported() ? quote.amount() : -1;
    }

    public static boolean ready(Entity actor, int amount) {
        return admission(actor, amount, false);
    }

    /** Ordinary insufficient funds still reach the original native affordability/message branch. */
    public static boolean admissible(Entity actor, int amount) {
        return admission(actor, amount, true);
    }

    private static boolean admission(Entity actor, int amount, boolean originalInsufficientBranch) {
        var owner = captureOwner(actor);
        if (owner == null) return false;
        if (HunterMana.isFree(actor)) return sameOwner(actor, owner);
        double maximum = HunterMana.maximum(actor);
        if (!sameOwner(actor, owner)) return false;
        if (!Double.isFinite(maximum) || maximum <= 0) { reject(actor, NativeManaArithmetic.Limit.INVALID_INPUT); return false; }
        var debit = NativeManaArithmetic.debit(owner.state.MP, amount);
        if (!debit.supported()) reject(actor, debit.limit());
        return debit.supported() || originalInsufficientBranch && debit.limit() == NativeManaArithmetic.Limit.INSUFFICIENT;
    }

    /** Named addon sources keep their original native call; unsupported positive payment runs no call. */
    public static boolean spend(Entity actor, int amount) {
        return spend(actor, amount, () -> HunterMana.spend(actor, amount));
    }

    /** Exact native Operation/BooleanSupplier executes at most once and remains the only debit writer. */
    public static boolean spend(Entity actor, int amount, BooleanSupplier original) {
        return payment(actor, amount, original).paid();
    }

    /** Read-only original before/after evidence is returned only by this actual synchronous payment. */
    public static Payment payment(Entity actor, int amount, BooleanSupplier original) {
        if (amount < 0) { reject(actor, NativeManaArithmetic.Limit.QUOTE_RANGE); return unpaid(); }
        var owner = actor instanceof ServerPlayer ? captureOwner(actor) : null;
        if (actor instanceof ServerPlayer && owner == null) return unpaid();
        if (HunterMana.isFree(actor) || amount == 0) {
            boolean returned = original.getAsBoolean();
            return actor instanceof ServerPlayer && !sameOwner(actor, owner) ? unpaid()
                    : new Payment(returned, Double.NaN, Double.NaN);
        }
        if (owner == null) { reject(actor, NativeManaArithmetic.Limit.OWNER_CHANGED); return unpaid(); }
        if (!ready(actor, amount)) return unpaid();
        if (!sameOwner(actor, owner)) return unpaid();
        double before = owner.state.MP;
        var debit = NativeManaArithmetic.debit(before, amount);
        if (!debit.supported()) { reject(actor, debit.limit()); return unpaid(); }
        boolean paid = original.getAsBoolean();
        if (!sameOwner(actor, owner)) return unpaid();
        if (!paid) return unpaid();
        if (!NativeManaArithmetic.paid(debit, owner.state.MP)) {
            reject(actor, NativeManaArithmetic.Limit.PAYMENT_CHANGED); return unpaid();
        }
        return new Payment(true, before, owner.state.MP);
    }

    private static Payment unpaid() { return new Payment(false, Double.NaN, Double.NaN); }

    public static void reject(Entity actor, NativeManaArithmetic.Limit limit) {
        if (!limit.unsupported()) return;
        // A different, unaffordable/unsupported quote is not corruption of this
        // actor's other live cast. Actual invalid carriers/changed ownership or
        // payment do retire every matching open invocation, including parents.
        if (limit == NativeManaArithmetic.Limit.INVALID_INPUT || limit == NativeManaArithmetic.Limit.OWNER_CHANGED
                || limit == NativeManaArithmetic.Limit.PAYMENT_CHANGED)
            for (var scope : SCOPES.get()) if (scope.actor == actor && !scope.closed && !scope.retired) {
                scope.retired = true; scope.invalidated.run();
            }
        if (!(actor instanceof ServerPlayer player) || !player.server.isSameThread()) return;
        long now = player.server.overworld().getGameTime(); var old = STATUS.get(player);
        if (old == null && STATUS.size() >= MAX_STATUS) {
            var oldest = STATUS.entrySet().stream().min(java.util.Comparator.comparingLong(e -> e.getValue().tick())).orElse(null);
            if (oldest != null) STATUS.remove(oldest.getKey());
        }
        boolean show = old == null || old.limit() != limit || old.connection() != player.connection
                || now < old.shown() || now - old.shown() >= 200;
        STATUS.put(player, new Observation(limit, now, show ? now : old.shown(), player.connection));
        if (show && player.server.getPlayerList().getPlayer(player.getUUID()) == player)
            player.displayClientMessage(Component.literal(message(limit)), true);
    }

    public static String status(ServerPlayer player) {
        var observation = STATUS.get(player);
        if (observation == null || observation.connection() != player.connection
                || player.server.getPlayerList().getPlayer(player.getUUID()) != player) return "";
        long now = player.server.overworld().getGameTime();
        return now < observation.tick() || now - observation.tick() > 1200 ? "" : "Recent mana refusal: " + message(observation.limit());
    }

    private static String message(NativeManaArithmetic.Limit limit) {
        return switch (limit) {
            case QUOTE_RANGE -> "This native mana price exceeds the supported integer payment range. No substitute price is charged.";
            case UNREPRESENTABLE_DEBIT -> "The original mana balance cannot represent this exact payment. No rounded payment is authorized.";
            case QUOTE_OBSERVATION, QUOTE_CHANGED -> "The original mana quote could not be verified. This supported cast is unavailable.";
            case OWNER_CHANGED, PAYMENT_CHANGED -> "The original mana payment changed during its native call. No paid receipt is issued.";
            default -> "The original mana values are outside the supported finite payment range.";
        };
    }

    private static SololevelingModVariables.PlayerVariables state(Entity actor) {
        SololevelingModVariables.PlayerVariables current = null;
        if (actor instanceof ServerPlayer player && player.server.isSameThread() && player.connection != null
                && player.server.getPlayerList().getPlayer(player.getUUID()) == player) {
            var capability = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
            current = capability == null ? null : capability.orElse(null);
        }
        for (var scope : SCOPES.get()) if (scope.actor == actor && !scope.closed
                && (scope.retired || scope.owner == null || !scope.owner.matches(actor, current))) {
            reject(actor, NativeManaArithmetic.Limit.OWNER_CHANGED); return null;
        }
        return current;
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) STATUS.remove(player);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        STATUS.keySet().removeIf(player -> player.server == event.getServer()); QUOTES.remove(); SCOPES.remove();
    }

    private NativeManaPayments() {}
}
