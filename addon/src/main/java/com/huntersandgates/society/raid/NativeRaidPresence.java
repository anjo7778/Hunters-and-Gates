package com.huntersandgates.society.raid;

import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.solocraft.entity.HunterEntity;

/** Observe actual native physical presence; do not copy simulated state into a body or pay outcomes. */
public final class NativeRaidPresence {
    public static final String KEY = "huntersgates_raid_presence_epoch";
    private NativeRaidPresence() {}

    private static long decode(Tag tag) {
        if (tag == null) return 0;
        return tag instanceof LongTag value && value.getAsLong() >= 0
                ? value.getAsLong() : RaidPresenceEpoch.INVALID;
    }

    public static long epoch(SocietyHunterProfile profile) {
        return (Object) profile instanceof RaidPresenceCarrier carrier
                ? decode(carrier.hg$getRaidPresenceEvidence()) : RaidPresenceEpoch.INVALID;
    }

    public static void read(SocietyHunterProfile profile, CompoundTag saved) {
        var carrier = (RaidPresenceCarrier) (Object) profile;
        Tag value = saved.get(KEY);
        carrier.hg$setRaidPresenceEvidence(value == null ? null : value.copy());
    }

    public static void write(SocietyHunterProfile profile, CompoundTag saved) {
        Tag value = ((RaidPresenceCarrier) (Object) profile).hg$getRaidPresenceEvidence();
        if (value != null) saved.put(KEY, value.copy());
    }

    public static void preserve(SocietyHunterProfile existing, SocietyHunterProfile incoming) {
        if (existing == null || incoming == null || existing.hunterId == null
                || !existing.hunterId.equals(incoming.hunterId)) return;
        var from = (RaidPresenceCarrier) (Object) existing;
        var to = (RaidPresenceCarrier) (Object) incoming;
        Tag a = from.hg$getRaidPresenceEvidence(), b = to.hg$getRaidPresenceEvidence();
        long old = decode(a), replacement = decode(b);
        long merged = RaidPresenceEpoch.merge(old,replacement);
        // Keep exact unreadable bytes, never repair them by synthesizing zero.
        if (old < 0 || replacement >= 0 && merged == old)
            to.hg$setRaidPresenceEvidence(a == null ? null : a.copy());
    }

    public static void observe(Entity entity) { observe(entity,null); }

    /** Native save/discard and entity join/leave are conservative physical evidence.
     * A staging or later cancelled body may forfeit the optional forecast, but
     * it cannot produce health, loot, a death, a clear or a new native raid. */
    public static void observe(Entity entity,SocietyHunterProfile expected) {
        if (!(entity instanceof HunterEntity hunter) || !(hunter.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || level.getServer().overworld() == null
                || !HunterPresenceManager.isSocietyCombatant(hunter)) return;
        var server = level.getServer();
        var data = HunterSocietySavedData.get(server.overworld());
        var profile = HunterPresenceManager.profileFor(data,hunter);
        if (profile == null || profile.hunterId == null || expected != null && expected != profile
                || data.getHunterProfile(profile.hunterId) != profile
                || data.getPlayerProfile(profile.hunterId) != null
                || server.getPlayerList().getPlayer(profile.hunterId) != null
                || profile.operationalState != HunterOperationalState.RAIDING && !profile.hasIndependentWorldActivity()) return;
        long old = epoch(profile);
        if (!RaidPresenceEpoch.usable(old)) return;
        ((RaidPresenceCarrier) (Object) profile).hg$setRaidPresenceEvidence(LongTag.valueOf(RaidPresenceEpoch.observed(old)));
        data.setDirty();
    }

    /** Freeze exact physical evidence into each occupied Hunter row.
     * Native pointer/time changes also invalidate the snapshot. Never load chunks. */
    static boolean capture(MinecraftServer server,SocietyHunterProfile profile,CompoundTag row) {
        long stamp = epoch(profile);
        if (!RaidPresenceEpoch.usable(stamp)) return false;
        if (profile.presenceEntityId != null) {
            for (var level : server.getAllLevels())
                if (level.getEntity(profile.presenceEntityId) != null) return false;
            row.putUUID("presence_body",profile.presenceEntityId);
        }
        row.putLong("physical_epoch",stamp);
        row.putLong("presence_seen",profile.presenceLastSeenTick);
        return true;
    }
}
