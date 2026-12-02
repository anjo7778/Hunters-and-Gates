package com.huntersandgates.families.sans;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.progression.PowerMasteryEvents;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.HunterMana;
import static com.huntersandgates.families.sans.SansAdvancedTechniqueRules.*;

/** Server-owned finite healing channel; the native registry remains the sole payment owner. */
public final class SansReconstruction {
    private static final int MAX_CHANNELS = 256;
    private static final Map<ServerPlayer, ChannelState> ACTIVE = new IdentityHashMap<>();
    private SansReconstruction() {}
    private static final class ChannelState {
        final ServerLevel level;
        final PowerEngine.StepLease lease;
        final Vec3 origin;
        final long start;
        long previous;
        float health;
        PowerEffectEntity visual;
        ChannelState(ServerPlayer player, PowerEngine.StepLease lease) {
            this.level = player.serverLevel(); this.lease = lease;
            this.origin = player.position(); this.start = this.previous = level.getGameTime();
            this.health = player.getHealth();
        }
    }
    public static boolean request(LivingEntity actor, PowerEngine.StepLease lease) {
        if (!(actor instanceof ServerPlayer player) || lease == null || !RECONSTRUCTION.equals(lease.abilityId())
                || lease.step().type() != PowerCatalog.Operator.HEAL || !lease.valid(actor)
                || ACTIVE.containsKey(player) || ACTIVE.size() >= MAX_CHANNELS || HunterMana.isFree(player)
                || player.swinging || player.isUsingItem() || player.isPassenger()
                || reconstruction(player.getHealth(), player.getMaxHealth()) <= 0) return false;
        return NativeCastCommits.afterCommit(player, lease, receipt -> {
            if (receipt.paymentKind() != NativeCastCommits.PaymentKind.PLAYER_MANA || receipt.paidAmount() <= 0
                    || receipt.borrowed() || !RECONSTRUCTION.equals(receipt.abilityId()) || !lease.valid(player)
                    || ACTIVE.containsKey(player) || ACTIVE.size() >= MAX_CHANNELS
                    || reconstruction(player.getHealth(), player.getMaxHealth()) <= 0) return;
            var state = new ChannelState(player, lease);
            ACTIVE.put(player, state);
            var visual = PowerEffectEntity.spawn(player, RECONSTRUCTION, PowerEffectEntity.SIGIL,
                    player.position(), player.position().add(0, 1, 0), 1.5f, RECONSTRUCTION_TICKS);
            if (ACTIVE.get(player) != state) { if (visual != null) visual.discard(); return; }
            state.visual = visual;
            if (visual != null) visual.follow().mode("skeletal_reconstruction");
        });
    }
    public static void clear(LivingEntity actor) {
        if (!(actor instanceof ServerPlayer player)) return;
        var state = ACTIVE.remove(player);
        if (state != null && state.visual != null) state.visual.discard();
    }
    /** Any subsequent useful Sans cast interrupts the channel; no second resource ledger. */
    public static void otherCast(LivingEntity actor, PowerCatalog.Ability ability) {
        if (ability != null && !RECONSTRUCTION.equals(ability.id())) clear(actor);
    }
    @SubscribeEvent public static void damage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0) clear(player);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        for (var entry : List.copyOf(ACTIVE.entrySet())) {
            var player = entry.getKey(); var state = entry.getValue();
            if (state.level.getServer() != event.getServer() || ACTIVE.get(player) != state) continue;
            long now = state.level.getGameTime();
            boolean valid = player.level() == state.level && state.lease.valid(player) && !PowerOperations.suppressed(player);
            boolean interrupted = player.swinging || player.isUsingItem() || player.isPassenger();
            var decision = channel(state.start, state.previous, now, valid, interrupted,
                    player.position().distanceToSqr(state.origin), player.getHealth(), state.health);
            if (decision == Channel.INTERRUPT) { clear(player); continue; }
            if (decision == Channel.WAIT) { state.previous = now; state.health = player.getHealth(); continue; }
            clear(player);
            if (!state.lease.valid(player) || !player.isAlive()) continue;
            float before = player.getHealth();
            float heal = reconstruction(before, player.getMaxHealth());
            if (heal <= 0) continue;
            player.heal(heal);
            PowerMasteryEvents.healed(player, player, RECONSTRUCTION, player.getHealth() - before);
            PowerEffectEntity.spawn(player, RECONSTRUCTION, PowerEffectEntity.BURST,
                    player.position().add(0, 1, 0), player.getEyePosition(), 2, 25);
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        for (var entry : List.copyOf(ACTIVE.entrySet()))
            if (entry.getValue().level.getServer() == event.getServer()) clear(entry.getKey());
    }
}
