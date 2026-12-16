package com.huntersandgates.society.gate;

import java.util.*;
import net.minecraft.nbt.*;
import com.huntersandgates.society.civic.CivicState;

/** A denied application has no entry intent. Record only an explicitly requested, physically committed crossing. */
final class GateIncident {
    private static final String KEY="huntersgates:trespass_v1";
    private GateIncident(){}
    /** Scope ends at the pending transition. Never serializes a permission. */
    static final class Intent {
        private final GateClearance.Plan original;
        private final int site;
        private boolean started,bound;
        Intent(GateClearance.Plan original,int site){ this.original=original;this.site=site; }
        boolean start(GateClearance.Plan current,int country) {
            if(started || country<0 || country>=32 || country!=site || !original.equals(current)
                    || current.route()!=GateClearance.Route.SOLO || current.members().size()!=1
                    || current.assessed()==com.huntersandgates.society.raid.GateRaidRoster.Gate.S)return false;
            var m=current.members().getFirst();
            if(!m.player() || !m.hunter().id().equals(current.leader()) || !m.hunter().issues().isEmpty()
                    || m.registered()<0 || m.evaluated()<m.registered())return false;
            started=true;
            return true;
        }
        void pending(CompoundTag session,UUID actor,UUID gate,long cycle) {
            if(!started || bound || !original.leader().equals(actor) || !original.gate().equals(gate))return;
            bound=true;
            bind(session,actor,gate,site,cycle);
        }
    }
    static void bind(CompoundTag session,UUID actor,UUID gate,int site,long cycle) {
        var intent=new CompoundTag();
        intent.putUUID("applicant",actor); intent.putUUID("gate",gate);
        intent.putInt("site",site); intent.putLong("cycle",cycle);
        intent.putLong("start",session.getLong("hs_active_gate_started"));
        session.put(KEY,intent);
    }
    static boolean marked(CompoundTag session) {return session.contains(KEY);}
    static void clear(CompoundTag session) {session.remove(KEY);}

    // The Gate itself is the source of verified entry telemetry. No invented witness or victim.
    static boolean commit(CivicState civic,UUID actor,UUID gate,CompoundTag session,CompoundTag occupation) {
        var t=session.getCompound(KEY);
        if(!session.contains("hs_active_gate_entered",Tag.TAG_BYTE) || !t.hasUUID("applicant") || !actor.equals(t.getUUID("applicant")) || !t.hasUUID("gate") ||
                !gate.equals(t.getUUID("gate")) || !t.contains("site",Tag.TAG_INT) || !t.contains("cycle",Tag.TAG_LONG)
                || t.getLong("cycle")<0 || !t.contains("start",Tag.TAG_LONG)
                || !session.contains("hs_active_gate_started",Tag.TAG_LONG)
                || session.getLong("hs_active_gate_started")!=t.getLong("start")
                || !session.hasUUID("hs_active_gate") || !gate.equals(session.getUUID("hs_active_gate"))
                || !session.getBoolean("hs_active_gate_entered") || !session.hasUUID("hs_active_gate_party_id")
                || !"SOLO".equals(session.getString("hs_active_gate_party_type"))
                || !occupation.contains("hs_raid_ever_multiplayer",Tag.TAG_BYTE) || occupation.getBoolean("hs_raid_ever_multiplayer")
                || !"SOLO".equals(occupation.getString("hs_raid_party_type"))
                || !occupation.hasUUID("hs_raid_party_owner") || !actor.equals(occupation.getUUID("hs_raid_party_owner")))return false;
        var party=OccupiedRaid.read(occupation);
        if(party==null || !party.party().equals(session.getUUID("hs_active_gate_party_id"))
                || party.members().size()!=1 || !party.registered(actor))return false;
        int site=t.getInt("site");
        if(site<0 || site>=32 || actor.equals(gate))return false;
        UUID event=UUID.nameUUIDFromBytes(("gate-trespass/"+party.party()+"/"+actor)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if(civic.investigation(event)!=null)return false;
        return civic.report(event,actor,site,CivicState.Offense.ILLEGAL_GATE_ENTRY,gate,
                CivicState.Source.VERIFIED,t.getLong("cycle"));
    }
}
