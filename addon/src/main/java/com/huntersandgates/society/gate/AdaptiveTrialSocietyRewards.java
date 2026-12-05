package com.huntersandgates.society.gate;

import com.huntersandgates.monster.trial.AdaptiveTrialCarrier;
import com.huntersandgates.monster.trial.AdaptiveTrialRaidExclusion;
import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateWorldRuntime;
import com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;

/** Optional native Society adapter. No replacement raid, mining, payment, permit or completion owner. */
public final class AdaptiveTrialSocietyRewards {
    public static final String OPERATIONS_BLOCKED = "Adaptive Practice v1 admits consenting players only; NPC deployments and mining claims are unavailable";
    private static final StackWalker CALLER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    public static boolean practice(Entity gate) {
        return gate instanceof DatapackGateEntity original && AdaptiveTrialRuntime.isTrial(original);
    }

    /** Read before bind mutates an unbound gate. Existing paid or reserved work keeps its original identity. */
    public static boolean hasOriginalOperation(DatapackGateEntity gate) {
        if (gate == null || gate.getServer() == null || !gate.getServer().isSameThread()
                || !gate.level().dimension().equals(Level.OVERWORLD)) return true;
        var overworld = gate.getServer().overworld();
        // isOwnedGate also synchronizes fields from the mining owner; read its two original inputs without that write.
        return gate.getPersistentData().getBoolean("hs_gate_owned")
                || HunterSocietySavedData.get(overworld).getGateMiningOperation(gate.getUUID()) != null
                || GateEntryManager.isOccupied(gate) || GateWorldRuntime.isLiveNpcRaid(gate)
                || IndependentHunterWorldRuntime.isLiveIndependentRaid(gate)
                || GuildGateHelper.isGateReserved(gate) || GuildGateHelper.isGateInteracted(gate)
                || DungeonExpansionCompatibility.reservationHolder(gate) != null
                || GuildGateHelper.findGuildRaidingGate(GuildSavedData.get(overworld), gate.getUUID().toString()) != null;
    }

    /** Called only after the native confirmation has allocated its actual party UUID and entered-at timestamp. */
    public static void confirmed(ServerPlayer player, Entity rawGate) {
        if (!canonical(player) || !(rawGate instanceof DatapackGateEntity gate) || !practice(gate)
                || !CALLER.walk(frames -> frames.limit(20).anyMatch(frame -> frame.getDeclaringClass() == GateEntryManager.class
                        && frame.getMethodName().equals("confirmActiveEntry")))) return;
        var instance = AdaptiveTrialRuntime.boundInstance(player).orElse(null);
        if (instance == null || !AdaptiveTrialRuntime.reentryBlocker(player.serverLevel(), gate, instance, player).isEmpty()
                || !instance.participants().contains(player.getUUID())
                || !instance.id().toString().equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))) return;
        var admission = ((AdaptiveTrialCarrier) (Object) instance).hg$adaptiveTrial().admission();
        var nativeTag = player.getPersistentData();
        if (!nativeTag.hasUUID("hs_active_gate") || !gate.getUUID().equals(nativeTag.getUUID("hs_active_gate"))
                || !nativeTag.hasUUID("hs_active_gate_party_id") || !nativeTag.getBoolean("hs_active_gate_entered")
                || !nativeTag.contains("hs_active_gate_started", Tag.TAG_LONG)
                || !nativeTag.contains("hs_active_gate_entered_at", Tag.TAG_LONG)
                || !nativeTag.contains("hs_active_gate_helpers", Tag.TAG_LIST)
                || !nativeTag.getList("hs_active_gate_helpers", Tag.TAG_COMPOUND).isEmpty()
                || nativeTag.getLong("hs_active_gate_started") < 0
                || nativeTag.getLong("hs_active_gate_entered_at") < nativeTag.getLong("hs_active_gate_started")
                || nativeTag.getLong("hs_active_gate_entered_at") > player.serverLevel().getGameTime()) return;
        var record = new AdaptiveTrialRaidExclusion(player.getUUID(), gate.getUUID(), admission.instance(),
                nativeTag.getUUID("hs_active_gate_party_id"), nativeTag.getLong("hs_active_gate_started"),
                nativeTag.getLong("hs_active_gate_entered_at"));
        nativeTag.put(AdaptiveTrialRaidExclusion.KEY, record.encode());
    }

    /** Survives the original Instance pruning before finishRaid, but cannot match a different native session. */
    public static boolean excludesCurrentClear(ServerPlayer player) {
        if (!canonical(player)) return false;
        var tag = player.getPersistentData();
        AdaptiveTrialRaidExclusion record;
        try { record = AdaptiveTrialRaidExclusion.decode(tag.get(AdaptiveTrialRaidExclusion.KEY)); }
        catch (IllegalArgumentException invalid) { return false; }
        if (!record.matchesNativeSession(player.getUUID(), tag)) return false;
        var gate = GuildGateHelper.findGate(player.getServer().overworld(), record.gate());
        return gate == null || gate instanceof DatapackGateEntity original
                && record.matchesNativeBinding(original.getUUID(), DatapackDungeonGateHandler.binding(original)
                    .map(Object::toString).orElse(""), original.getPersistentData().getString("slr_datapack_gate_instance"));
    }

    /** Exact tag identity prevents an outer cleanup from retiring a newly confirmed nested session. */
    public static Tag captureExclusion(ServerPlayer player) {
        return player == null ? null : player.getPersistentData().get(AdaptiveTrialRaidExclusion.KEY);
    }
    public static void afterOriginalCleanup(ServerPlayer player, Tag captured) {
        if (player == null || captured == null) return;
        var tag = player.getPersistentData();
        if (tag.get(AdaptiveTrialRaidExclusion.KEY) != captured) return;
        try {
            var record = AdaptiveTrialRaidExclusion.decode(captured);
            if (!record.matchesNativeSession(player.getUUID(), tag)) tag.remove(AdaptiveTrialRaidExclusion.KEY);
        } catch (IllegalArgumentException invalid) {
            // Unknown or malformed original bytes are not silently rewritten by this denial adapter.
        }
    }
    private static boolean canonical(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread()
                && player.getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }
    private AdaptiveTrialSocietyRewards() {}
}
