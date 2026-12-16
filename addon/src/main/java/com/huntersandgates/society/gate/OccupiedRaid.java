package com.huntersandgates.society.gate;

import java.util.*;
import net.minecraft.nbt.*;

/** Decode the native occupied roster as a whole. Dropping an unknown row could change clearance. */
record OccupiedRaid(UUID party, List<Row> members) {
    enum Kind { PLAYER, INDEPENDENT_HUNTER, GUILD_HUNTER }
    record Row(UUID id,Kind kind) {}
    OccupiedRaid { members=List.copyOf(members); }

    static OccupiedRaid read(CompoundTag t) {
        if(!t.contains("hs_raid_occupied",Tag.TAG_BYTE) || !t.getBoolean("hs_raid_occupied")
                || !t.hasUUID("hs_raid_party_id") || t.getUUID("hs_raid_party_id").equals(new UUID(0,0)))return null;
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
        return new OccupiedRaid(t.getUUID("hs_raid_party_id"),result);
    }
    boolean registered(UUID applicant) {
        return members.stream().anyMatch(row -> row.kind==Kind.PLAYER && row.id.equals(applicant));
    }
}
