package com.huntersandgates.society.raid;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.guild.GuildSavedData;
import static com.huntersandgates.society.raid.RaidDebriefLedger.*;

/** Only observations of actual native commits; no reward, medical, deployment or presence mutation. */
public final class NativeRaidDebriefs {
    private NativeRaidDebriefs() {}
    /** Invocation-only evidence. A load replaces the native profile even when the ID and day match. */
    public record Before(UUID hunter, UUID guild, Counters counters, long cycle, int threat,
                         SocietyHunterProfile source) {
        // Keep the old constructor linkable. Unbound counters cannot prove a new settlement.
        public Before(UUID hunter, UUID guild, Counters counters) {
            this(hunter, guild, counters, -1, -1, null);
        }
    }
    public record View(UUID hunter, String name, long cycle, int threat, Outcome outcome, Condition condition,
                       long restUntil, boolean resting) {}

    private static SocietyServicesState owner(HunterSocietySavedData data) {
        if (!NativeTacticalReadiness.enabled(ServerLifecycleHooks.getCurrentServer(),data)) return null;
        return ((SocietyServicesCarrier)(Object)data).hg$getServices();
    }
    private static Counters counters(SocietyHunterProfile profile) {
        if (profile == null || profile.raids < 0 || profile.wins < 0 || profile.losses < 0) return null;
        return new Counters(profile.raids,profile.wins,profile.losses);
    }
    public static List<Before> begin(HunterSocietySavedData data, Iterable<UUID> participants, int threat) {
        if (owner(data)==null || participants==null || threat<1 || threat>9) return List.of();
        long cycle=data.getSimulationCycle();
        if(cycle<0)return List.of();
        var seen=new HashSet<UUID>();var result=new ArrayList<Before>();int visited=0;
        for(UUID id:participants){
            if(++visited>64)return List.of(); // do not pretend a partial unknown-size group was captured
            if(id==null||!seen.add(id))continue;
            var profile=data.getHunterProfile(id);var counts=counters(profile);
            if(counts!=null&&id.equals(profile.hunterId))result.add(new Before(id,profile.slrGuildId,counts,cycle,threat,profile));
        }
        return List.copyOf(result);
    }
    public static void committed(HunterSocietySavedData data,List<Before> before,int threat,boolean success) {
        if(before.isEmpty())return;
        var services=owner(data);if(services==null||threat<1||threat>9||data.getSimulationCycle()<0)return;
        boolean changed=false;
        for(var entry:before){
            var profile=data.getHunterProfile(entry.hunter());var counts=counters(profile);
            if(entry.cycle()!=data.getSimulationCycle()||entry.threat()!=threat||entry.source()!=profile
                    ||counts==null||!entry.hunter().equals(profile.hunterId)||profile.status==null
                    ||profile.combatFatigue<0||profile.combatFatigue>100||profile.injuryDaysRemaining<0)continue;
            Condition condition=switch(profile.status){
                case ACTIVE -> Condition.ACTIVE;
                case INJURED -> Condition.INJURED;
                case DEAD -> Condition.DECEASED;
                default -> Condition.OTHER;
            };
            changed|=services.raidDebriefs().record(entry.hunter(),entry.guild(),entry.cycle(),entry.threat(),
                    success?Outcome.SUCCESS:Outcome.FAILURE,entry.counters(),counts,condition,
                    profile.combatFatigue,profile.injuryDaysRemaining);
        }
        if(changed)data.setDirty();
    }
    /** Applies to prospective autonomous raids only; no native status/timer is overwritten. */
    public static boolean resting(HunterSocietySavedData data,SocietyHunterProfile profile) {
        if(profile==null)return false;
        var services=owner(data);if(services==null)return false;
        var record=services.raidDebriefs().last(profile.hunterId);
        return record!=null&&record.raidCounter()==profile.raids&&record.needsRest(data.getSimulationCycle());
    }
    /** Private current-roster debriefs. Never expose departed or concealed identities or raw power/fatigue. */
    public static List<View> views(ServerPlayer viewer,HunterSocietySavedData data,SocietyServicesState services) {
        var server=viewer.getServer();
        if(server==null||!server.isSameThread()||data!=HunterSocietySavedData.get(server.overworld())
                ||services!=((SocietyServicesCarrier)(Object)data).hg$getServices())return List.of();
        var guild=GuildSavedData.get(server.overworld()).getGuildForPlayer(viewer.getUUID());
        if(guild==null||!guild.canOperate(viewer.getUUID())||guild.hunters.size()>50)return List.of();
        var result=new ArrayList<View>();var seen=new HashSet<UUID>();
        for(var member:guild.hunters){
            if(member==null||member.id==null||!seen.add(member.id))continue;
            var profile=data.getHunterProfile(member.id);var record=services.raidDebriefs().last(member.id);
            var registration=services.civic().registration(member.id);
            if(profile==null||record==null||!record.reportableTo(guild.id,profile.hunterId,profile.slrGuildId,
                    data.getSimulationCycle(),profile.raids)||registration!=null&&registration.concealed())continue;
            result.add(new View(member.id,profile.name,record.cycle(),record.threat(),record.outcome(),record.condition(),
                    record.restUntil(),resting(data,profile)));
        }
        return result.stream().sorted(Comparator.comparingLong(View::cycle).reversed().thenComparing(View::hunter)).limit(12).toList();
    }
}
