package com.huntersandgates.society.gate;

import com.huntersandgates.society.civic.GateRightsState.GateKey;
import java.util.*;
import net.minecraft.nbt.*;

/** Decode the native occupied roster as a whole. Dropping an unknown row could change clearance. */
record OccupiedRaid(UUID party, UUID npcGuild, List<Row> members) {
    enum Kind { PLAYER, INDEPENDENT_HUNTER, GUILD_HUNTER }
    record Row(UUID id,Kind kind) {}
    OccupiedRaid { members=List.copyOf(members); }

    static OccupiedRaid read(CompoundTag t) {
        if(!t.contains("hs_raid_occupied",Tag.TAG_BYTE) || !t.getBoolean("hs_raid_occupied")
                || !t.hasUUID("hs_raid_party_id") || t.getUUID("hs_raid_party_id").equals(new UUID(0,0)))return null;
        UUID guild=null;
        if ("NPC_GUILD".equals(t.getString("hs_raid_party_type"))) {
            if (t.getByte("hs_raid_occupied")!=1 || !t.hasUUID("hs_raid_party_guild")) return null;
            guild=t.getUUID("hs_raid_party_guild");
            if (guild.equals(new UUID(0,0))) return null;
        }
        var rows=t.getList("hs_raid_party_members",Tag.TAG_COMPOUND);
        if(rows.isEmpty())return null;
        var ids=new HashSet<UUID>();
        var result=new ArrayList<Row>();
        for(var item:rows) {
            var row=(CompoundTag)item;
            if(!row.hasUUID("id") || row.getUUID("id").equals(new UUID(0,0)) || !ids.add(row.getUUID("id")))return null;
            Kind kind;
            try { kind=Kind.valueOf(row.getString("kind")); }
            catch (IllegalArgumentException unknown) {return null;}
            result.add(new Row(row.getUUID("id"),kind));
        }
        return new OccupiedRaid(t.getUUID("hs_raid_party_id"),guild,result);
    }
    /** A delayed confirmation for this Gate may belong to a different party. */
    static boolean confirmsPlayer(UUID gate, UUID player, CompoundTag session, CompoundTag occupancy) {
        if (!session.contains("hs_active_gate_entered",Tag.TAG_BYTE) || session.getByte("hs_active_gate_entered")!=1
                || !session.hasUUID("hs_active_gate") || !session.getUUID("hs_active_gate").equals(gate)
                || !session.hasUUID("hs_active_gate_party_id") || occupancy.getByte("hs_raid_occupied")!=1) return false;
        var raid=read(occupancy);
        return raid!=null && raid.party().equals(session.getUUID("hs_active_gate_party_id"))
                && raid.registered(player);
    }

    /**
     * Compare a trusted dispatch snapshot with the Gate's current, unreinforced NPC guild raid.
     * The caller supplies the actual Gate key alongside its tag. Neither an access grant nor
     * the current master identifies the winning guild. This cannot book a raid or prove a clear.
     */
    static boolean confirmsGuild(GateKey current, CompoundTag occupancy, GateKey dispatched,
                                 UUID party, UUID guild, Collection<UUID> roster) {
        if (current==null || !current.equals(dispatched) || current.gateId().equals(new UUID(0,0))
                || occupancy==null || !occupancy.contains("hs_live_npc_raid",Tag.TAG_BYTE)
                || occupancy.getByte("hs_live_npc_raid")!=1 || guild==null || roster==null) return false;
        var raid=read(occupancy);
        if (raid==null || !guild.equals(raid.npcGuild()) || !raid.party().equals(party)
                || raid.members().size()!=roster.size()) return false;
        var expected=new HashSet<>(roster);
        return expected.size()==roster.size() && raid.members().stream()
                .allMatch(row -> row.kind()==Kind.GUILD_HUNTER && expected.contains(row.id()));
    }

    boolean registered(UUID applicant) {
        return members.stream().anyMatch(row -> row.kind==Kind.PLAYER && row.id.equals(applicant));
    }
}
