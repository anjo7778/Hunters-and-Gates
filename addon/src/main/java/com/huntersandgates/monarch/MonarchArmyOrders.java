package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerProfiles;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Saved formation choices for earned dragon/beast commands; never a summon, grant or resource transaction. */
public final class MonarchArmyOrders {
    private record Snapshot(CompoundTag original, MonarchArmyOrderState state) {}
    private MonarchArmyOrders() {}

    private static Optional<Snapshot> read(ServerPlayer player, String monarch) {
        if (!player.hasData(PowerProfiles.MONARCH_ARMY_ORDERS))
            return Optional.of(new Snapshot(null, MonarchArmyOrderState.initial(player.getUUID(), monarch)));
        var original = player.getData(PowerProfiles.MONARCH_ARMY_ORDERS);
        try {
            var state = MonarchArmyOrderState.decode(original);
            return state.owner().equals(player.getUUID()) && state.monarch().equals(monarch)
                    ? Optional.of(new Snapshot(original.copy(), state)) : Optional.empty();
        } catch (IllegalArgumentException unreadable) {
            return Optional.empty(); // Preserve foreign, malformed and future-schema metadata exactly.
        }
    }

    private static boolean current(ServerPlayer player, Snapshot expected) {
        return expected.original() == null ? !player.hasData(PowerProfiles.MONARCH_ARMY_ORDERS)
                : player.hasData(PowerProfiles.MONARCH_ARMY_ORDERS)
                    && expected.original().equals(player.getData(PowerProfiles.MONARCH_ARMY_ORDERS));
    }

    private static boolean commandLearned(LivingEntity actor, String monarch) {
        return MonarchLineages.has(actor, monarch.equals("destruction")
                ? MonarchLineages.DRAGON_COMMAND : MonarchLineages.PACK_COMMAND);
    }

    /** Empty means an unreadable saved player order must not influence or admit a deployment. */
    public static Optional<Boolean> defensive(LivingEntity actor) {
        if (actor == null || actor.getServer() == null || !actor.getServer().isSameThread()
                || !actor.isAlive() || actor.isRemoved() || !PowerPolicyServer.healthy(actor.getServer())) return Optional.empty();
        var monarch = MonarchNativeAccess.identity(actor).orElse("");
        if (!Set.of("destruction", "evolution").contains(monarch)) return Optional.empty();
        if (!(actor instanceof ServerPlayer player))
            return Optional.of(MonarchFormationRules.defensive(false, false, actor.getHealth(), actor.getMaxHealth()));
        var snapshot = read(player, monarch);
        if (snapshot.isEmpty()) return Optional.empty();
        var selected = commandLearned(player, monarch) ? snapshot.get().state().formation() : MonarchArmyOrderState.Formation.AUTO;
        return Optional.of(selected.defensive(player.isShiftKeyDown()));
    }

    /** An explanation denotes refusal; absence denotes a successful metadata-only change. */
    public static Optional<String> select(ServerPlayer player, MonarchArmyOrderState.Formation formation) {
        if (player == null || !player.server.isSameThread() || !player.isAlive() || player.isRemoved()
                || player.isSpectator() || !PowerPolicyServer.healthy(player.server) || formation == null)
            return Optional.of("Army orders are unavailable for this character or world.");
        var monarch = MonarchNativeAccess.identity(player).orElse("");
        if (!Set.of("destruction", "evolution").contains(monarch))
            return Optional.of("These formations require an earned Destruction or Evolution identity. Shadow uses its native army controls.");
        if (!commandLearned(player, monarch))
            return Optional.of("Earn all three lineage specializations and the Command certificate before selecting an army formation.");
        var read = read(player, monarch);
        if (read.isEmpty()) return Optional.of("Saved army orders cannot be read for this owner and lineage. They are preserved; changes and deployment are paused.");
        var snapshot = read.get();
        try {
            var next = snapshot.state().select(formation);
            if (!current(player, snapshot)) return Optional.of("Army orders changed while this request was being handled. Try again.");
            if (next != snapshot.state() || snapshot.original() == null)
                player.setData(PowerProfiles.MONARCH_ARMY_ORDERS, next.encode());
            return Optional.empty();
        } catch (IllegalStateException exhausted) {
            return Optional.of(exhausted.getMessage());
        }
    }

    public static List<String> describe(LivingEntity actor) {
        var monarch = MonarchNativeAccess.identity(actor).orElse("");
        if (monarch.equals("shadow")) return List.of(actor instanceof ServerPlayer
                ? "Your Shadow army uses its native extraction, deployment and command controls."
                : "This Hunter commands its own earned Shadow army. Use /huntermonarch inspect to see its general, service and recovery.");
        if (!Set.of("destruction", "evolution").contains(monarch))
            return List.of("Earned dragon and beast formations are available to Destruction and Evolution Monarchs.");
        var roster = MonarchLineages.deployments(actor, monarch, MonarchFormationRules.ROSTER_LIMIT);
        var lines = new ArrayList<String>();
        if (actor instanceof ServerPlayer player) {
            var snapshot = read(player, monarch);
            if (snapshot.isEmpty()) return List.of("Saved army orders cannot be read for this owner and lineage. They are preserved; changes and deployment are paused.");
            lines.add("Army formation: " + snapshot.get().state().formation().id()
                    + (commandLearned(player, monarch) ? "." : " (automatic until Command is learned)."));
        } else lines.add("This Hunter chooses guard at half health or lower and assault while healthy.");
        lines.add("Earned reserve: " + roster.size() + " members; maximum " + MonarchFormationRules.ACTIVE_LIMIT + " active bodies.");
        for (var unit : roster) lines.add(unit.name() + " — " + unit.role().name().toLowerCase(java.util.Locale.ROOT));
        if (!commandLearned(actor, monarch)) lines.add("Command requires all three lineage specializations, then 12 useful paid summon outcomes across four targets and three encounters.");
        if (actor instanceof ServerPlayer)
            lines.add("Use /huntermonarch army formation <auto|assault|guard>. Auto uses crouching to choose guard. Orders apply to the next paid summon cast.");
        lines.add("Assault trades health for damage and speed; guard stays near its owner. Each reserve replaces one standard member within the same native cost and lifetime.");
        return List.copyOf(lines);
    }
}
