package com.huntersandgates.policy;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;

/** Trusted server-side bridge to the same world ownership ledger. No packet exposes journal mutation. */
public final class AuthorityTransactions {
    private AuthorityTransactions() {}
    private static PowerPolicySavedData owner(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()
                || !player.isAlive() || player.isRemoved() || player.isSpectator()
                || !PowerCombat.eligible(player, PowerFamily.SANS)) return null;
        var saved = PowerPolicyServer.data(player.getServer());
        if (!saved.healthy()) return null;
        var holder = PowerHolder.player(player.getUUID());
        // Index an existing legitimate native family through the original migration seam.
        PowerPolicyServer.observeExisting(player.getServer(), holder, "sans");
        return saved.ownership().families(holder).contains("sans") ? saved : null;
    }
    public static boolean available(ServerPlayer player) { return owner(player) != null; }
    public static Optional<AuthorityLedger.Fragment> reward(ServerPlayer player) {
        var saved = owner(player); return saved == null ? Optional.empty() : saved.authority().reward(PowerHolder.player(player.getUUID()));
    }
    public static Optional<AuthorityLedger.Fragment> attuned(ServerPlayer player) {
        var saved = owner(player); return saved == null ? Optional.empty() : saved.authority().attuned(PowerHolder.player(player.getUUID()));
    }
    public static List<AuthorityLedger.Fragment> held(ServerPlayer player) {
        var saved = owner(player); return saved == null ? List.of() : saved.authority().held(PowerHolder.player(player.getUUID()));
    }
    public static Optional<AuthorityLedger.Fragment> fragment(ServerPlayer player, UUID instance) {
        var saved = owner(player); return saved == null ? Optional.empty() : saved.authority().fragment(instance);
    }
    private static boolean mutate(ServerPlayer player, Predicate<AuthorityLedger> operation) {
        var saved = owner(player); if (saved == null || saved.revision() == Long.MAX_VALUE) return false;
        return saved.authorityTransaction(operation);
    }
    /** Called only by the live completed-trial owner after validating its opaque attempt proof. */
    public static boolean issue(ServerPlayer player, UUID attempt) {
        return mutate(player, ledger -> ledger.issue(PowerHolder.player(player.getUUID()), attempt, UUID.randomUUID()));
    }
    public static boolean delivered(ServerPlayer player, UUID instance) {
        return mutate(player, ledger -> ledger.delivered(PowerHolder.player(player.getUUID()), instance));
    }
    public static boolean recoverItem(ServerPlayer player, UUID instance) {
        return mutate(player, ledger -> ledger.recoverItem(PowerHolder.player(player.getUUID()), instance, UUID.randomUUID()));
    }
    public static boolean attune(ServerPlayer player, UUID instance) {
        return mutate(player, ledger -> ledger.attune(PowerHolder.player(player.getUUID()), instance, UUID.randomUUID()));
    }
    public static boolean claim(ServerPlayer player, UUID attempt, boolean ascension) {
        return mutate(player, ledger -> ledger.claim(PowerHolder.player(player.getUUID()), attempt, ascension));
    }
    public static boolean transfer(ServerPlayer source, ServerPlayer destination, UUID instance) {
        if (source == destination || destination == null || source.getServer() != destination.getServer()
                || owner(destination) == null) return false;
        return mutate(source, ledger -> ledger.transfer(PowerHolder.player(source.getUUID()),
                PowerHolder.player(destination.getUUID()), instance));
    }
    public static Optional<String> quest(ServerPlayer player) {
        var saved = owner(player); return saved == null ? Optional.empty() : Optional.of(saved.authority().quest(PowerHolder.player(player.getUUID())));
    }
    public static boolean compareQuest(ServerPlayer player, String expected, String next) {
        return mutate(player, ledger -> ledger.compareQuest(PowerHolder.player(player.getUUID()), expected, next));
    }
}
