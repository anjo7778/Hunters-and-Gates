package com.huntersandgates.society.raid;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;

/** Invocation-local rescue selection. Native resolver remains the only incident, result and reward owner. */
public final class NativeEmergencyTactics {
    private record Context(MinecraftServer server,HunterSocietySavedData data,UUID origin,int threat) {}
    private static final ThreadLocal<Context> CURRENT = new ThreadLocal<>();
    private NativeEmergencyTactics() {}

    /** Scope the actual native chooser to the incident it is already resolving. */
    public static void resolve(MinecraftServer server,GuildSavedData guilds,HunterSocietySavedData data,
                               GuildOperationRecord incident,long cycle,boolean notifyPlayers,Operation<Void> original) {
        var previous = CURRENT.get();
        try {
            if(NativeTacticalReadiness.enabled(server,data)&&incident!=null&&incident.guildId!=null
                    &&"EMERGENCY_OPEN".equals(incident.note)&&incident.gateRank>=1&&incident.gateRank<=9)
                CURRENT.set(new Context(server,data,incident.guildId,incident.gateRank));
            else CURRENT.remove();
            original.call(server,guilds,data,incident,cycle,notifyPlayers);
        } finally {
            if(previous==null)CURRENT.remove();else CURRENT.set(previous);
        }
    }

    /** Called only at the previously verified native lawful-candidate collection seam. */
    public static Collection<GuildData> prefer(Collection<GuildData> lawful,UUID excludedGuild) {
        var context=CURRENT.get();
        if(context==null||!Objects.equals(context.origin(),excludedGuild)
                ||!NativeTacticalReadiness.enabled(context.server(),context.data())
                ||lawful==null||lawful.size()>EmergencyResponderPolicy.MAX_CANDIDATES) return lawful;
        var candidates=new ArrayList<EmergencyResponderPolicy.Candidate>();
        var ids=new HashSet<UUID>();
        for(var guild:lawful) {
            if(guild==null||guild.id==null||!ids.add(guild.id))return lawful;
            // The native chooser excludes the incident's own guild. Never let
            // that guild's readiness trigger filtering of possible responders.
            var readiness=guild.id.equals(excludedGuild)?EmergencyResponderPolicy.Readiness.UNKNOWN:
                    NativeTacticalReadiness.emergencyReadiness(guild,context.data(),context.threat());
            candidates.add(new EmergencyResponderPolicy.Candidate(guild.id,readiness));
        }
        var preferred=new HashSet<>(EmergencyResponderPolicy.prefer(candidates));
        if(preferred.size()==ids.size())return lawful;
        return lawful.stream().filter(guild->preferred.contains(guild.id)).toList();
    }
}
