package com.huntersandgates.society.gate;

import java.util.*;
import net.minecraft.nbt.*;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.SoloSClearance.Outcome;

/** Private original-party observation at the native fresh-entry commit. Never infer entrants from survivors. */
final class SoloEntryRecord {
    private static final String KEY="huntersgates:solo_origin_v1";
    private SoloEntryRecord(){}
    static void clear(CompoundTag session){session.remove(KEY);}

    static void capture(UUID player,UUID gate,CompoundTag session,CompoundTag occupancy) {
        clear(session);
        if(GateIncident.marked(session) || !gate.equals(NativeGateCredit.entered(session,6))
                || OccupiedRaid.read(occupancy)==null
                || !session.hasUUID("hs_active_gate_party_id") || !occupancy.hasUUID("hs_raid_party_id")
                || !session.getUUID("hs_active_gate_party_id").equals(occupancy.getUUID("hs_raid_party_id"))
                || !occupancy.hasUUID("hs_raid_party_owner") || !player.equals(occupancy.getUUID("hs_raid_party_owner"))
                || !"SOLO".equals(occupancy.getString("hs_raid_party_type"))
                || !"SOLO".equals(session.getString("hs_active_gate_party_type"))
                || !occupancy.contains("hs_raid_ever_multiplayer",Tag.TAG_BYTE)
                || occupancy.getBoolean("hs_raid_ever_multiplayer"))return;
        var rows=occupancy.getList("hs_raid_party_members",Tag.TAG_COMPOUND);
        if(rows.size()!=1)return;
        var row=rows.getCompound(0);
        if(!row.hasUUID("id") || !player.equals(row.getUUID("id")) || !"PLAYER".equals(row.getString("kind")))return;
        var original=new CompoundTag();
        original.putUUID("entrant",row.getUUID("id"));
        original.putUUID("raid",occupancy.getUUID("hs_raid_party_id"));
        original.putUUID("gate",gate);
        session.put(KEY,original);
    }

    /** Invoked only from the existing native career callback after a verified single increment. */
    static Outcome outcome(UUID hunter,UUID gate,CompoundTag session,boolean nativeSolo,int rank) {
        if(GateIncident.marked(session) || !nativeSolo || rank!=6 || !gate.equals(NativeGateCredit.entered(session,rank))
                || !"SOLO".equals(session.getString("hs_active_gate_party_type"))
                || !session.hasUUID("hs_active_gate_party_id"))return null;
        var original=session.getCompound(KEY);
        if(!original.getAllKeys().equals(Set.of("entrant","raid","gate")) || !original.hasUUID("entrant")
                || !original.hasUUID("raid") || !original.hasUUID("gate")
                || !hunter.equals(original.getUUID("entrant")) || !gate.equals(original.getUUID("gate"))
                || !session.getUUID("hs_active_gate_party_id").equals(original.getUUID("raid"))
                || original.getUUID("raid").equals(new UUID(0,0)))return null;
        return new Outcome(hunter,original.getUUID("raid"),new GateKey(gate,"minecraft:overworld"),rank,
                List.of(original.getUUID("entrant")),true,true,true);
    }
}
